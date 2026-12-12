package com.Fynsh.gtai.runtime;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;

import net.minecraft.world.item.ItemStack;

import com.Fynsh.gtai.blockentity.MatrixMonitorBlockEntity;
import com.Fynsh.gtai.config.GtaiConfig;

/**
 * 矩阵对 AE 暴露的样板供应器。
 *
 * <p>只把 {@link MatrixMonitorBlockEntity#executablePatternSlots()} 里的样板交给 AE；
 * 不可执行（缺处理核心、超净间类型不符、电压不足、配方不匹配）以及因频道不足被过载的
 * 样板槽都不会出现在 {@link #getAvailablePatterns()} 中。</p>
 *
 * <p>AE 在调用 {@link #pushPattern} 之前已经从网络扣除了输入；本类只负责校验、
 * 找到对应样板槽并创建任务。返回 {@code false} 时 AE 会自行把输入退回。</p>
 *
 * <p>两个缓存都按 {@link MatrixMonitorBlockEntity#patternStatusVersion()} 失效：
 * 样板定义到槽位的索引（避免每次 push 线性扫描并重建 AEItemKey），以及槽位的执行计划
 * （避免每次 push 重新解码样板、查询配方、重算 EU/时长）。</p>
 */
public final class MatrixCraftingProvider implements ICraftingProvider {

    private final MatrixMonitorBlockEntity monitor;

    private List<IPatternDetails> cachedPatterns;
    private int cachedVersion = -1;

    /** 构建缓存时的可暴露容量。频道数变化不改变样板状态版本，但会改变暴露范围。 */
    private int cachedCapacity = -1;

    /** 样板定义 → 绝对槽位；与 {@link #cachedPatterns} 同批构建，push 时只做一次哈希查找。 */
    private Map<AEItemKey, Integer> slotByPattern = Map.of();

    /** 槽位 → 执行计划。计划只依赖样板与配方，结构变化时样板状态版本号必然变化。 */
    private final Map<Integer, CachedPlan> plans = new HashMap<>();

    public MatrixCraftingProvider(MatrixMonitorBlockEntity monitor) {
        this.monitor = monitor;
    }

    /** 样板可执行性/库存变化后使缓存失效。 */
    public void invalidate() {
        cachedPatterns = null;
        cachedVersion = -1;
        cachedCapacity = -1;
        slotByPattern = Map.of();
        plans.clear();
    }

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        // 不要依赖 isAeNetworkOperational()：它包含 framePorts/linkedChannels 的统计，
        // 在 AE 刚索引 provider 时可能还没更新；provider 节点本身处于活动网络即可。
        if (!GtaiConfig.runtimeEnabled() || !monitor.isFormed() || monitor.getActiveGrid() == null) {
            return List.of();
        }
        int version = monitor.patternStatusVersion();
        // 频道不足会缩小可暴露的样板范围，但不会改变任何样板的状态版本号，
        // 因此容量也必须参与缓存键，否则 AE 会一直看到缩容/扩容前的旧列表。
        int capacity = monitor.availablePatternCapacity();
        if (cachedPatterns != null && cachedVersion == version && cachedCapacity == capacity) {
            return cachedPatterns;
        }

        List<IPatternDetails> patterns = new ArrayList<>();
        Map<AEItemKey, Integer> byPattern = new HashMap<>();
        for (int slot : monitor.executablePatternSlots()) {
            ItemStack stack = monitor.getPatternStack(slot);
            if (stack.isEmpty()) {
                continue;
            }
            try {
                IPatternDetails details = PatternDetailsHelper.decodePattern(stack, monitor.getLevel());
                if (details != null && details.getOutputs() != null) {
                    patterns.add(details);
                    AEItemKey definition = details.getDefinition();
                    if (definition != null) {
                        // 同一样板出现在多个槽位时只认第一个，与原先线性查找的结果一致
                        byPattern.putIfAbsent(definition, slot);
                    }
                }
            } catch (RuntimeException ignored) {
                // 单条样板解码失败不影响其它样板
            }
        }
        cachedPatterns = List.copyOf(patterns);
        slotByPattern = Map.copyOf(byPattern);
        // 构建过程中 ensurePatternStatuses 可能刚递增版本；以构建后的版本为准，
        // 否则下一次查询会白白重建一次。
        cachedVersion = monitor.patternStatusVersion();
        cachedCapacity = monitor.availablePatternCapacity();
        return cachedPatterns;
    }

    @Override
    public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) {
        // 产物按 GT 实际配方结算（含概率副产物）；保底批次样板把概率副产物包装成
        // “N 次配方 → 1 个必得目标”的确定性契约，因此 AE 侧仍可精确算料与完工判定。
        if (!GtaiConfig.runtimeEnabled() || !monitor.isFormed() || monitor.getActiveGrid() == null) {
            return false;
        }
        if (pattern == null || inputs == null) {
            return false;
        }

        // 槽位索引来自上面的缓存；缓存刚失效时先重建一次（命中时只是一次引用比较）。
        getAvailablePatterns();
        int slot = findSlot(pattern);
        if (slot < 0) {
            return false;
        }

        MatrixPatternPlan plan = planFor(slot);
        if (plan == null || !plan.executable()) {
            return false;
        }

        // 输入已由 AE 在调用前从网络扣除，这里只建任务；返回 false 时 AE 会退回输入。
        return monitor.runtime().startTask(plan);
    }

    @Override
    public boolean isBusy() {
        return monitor.runtime().taskCount() >= GtaiConfig.maxConcurrentTasks();
    }

    /**
     * 取该槽位的执行计划，按样板状态版本缓存。
     *
     * <p>不可执行的计划不缓存（它可能只是因为暂时缺核心/配方表尚未就绪），
     * 这样状态恢复后不需要额外的失效动作。</p>
     */
    @Nullable
    private MatrixPatternPlan planFor(int slot) {
        int version = monitor.patternStatusVersion();
        CachedPlan cached = plans.get(slot);
        if (cached != null && cached.version() == version) {
            return cached.plan();
        }
        MatrixPatternPlan plan = MatrixPatternPlan.create(monitor.getLevel(), monitor.structureInfo(), slot,
                monitor.getPatternStack(slot));
        if (plan.executable()) {
            plans.put(slot, new CachedPlan(version, plan));
        }
        return plan;
    }

    private int findSlot(IPatternDetails pattern) {
        AEItemKey definition = pattern.getDefinition();
        if (definition == null) {
            return -1;
        }
        Integer slot = slotByPattern.get(definition);
        return slot == null ? -1 : slot;
    }

    /** 一条缓存的执行计划；版本号不匹配即视为失效。 */
    private record CachedPlan(int version, MatrixPatternPlan plan) {
    }
}
