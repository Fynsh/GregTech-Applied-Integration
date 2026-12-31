package com.Fynsh.gtai.blockentity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Block;

import com.Fynsh.gtai.multiblock.MatrixStructureInfo;
import com.Fynsh.gtai.pattern.MatrixPatternEligibility;
import com.Fynsh.gtai.pattern.MatrixPatternIssue;
import com.Fynsh.gtai.pattern.MatrixPatternStatus;

/**
 * 监控器的样板库存与“当前矩阵能否执行这条样板”的状态缓存。
 *
 * <p>从 {@link MatrixMonitorBlockEntity} 中独立出来，使“存了哪些样板”和“哪些样板可执行”
 * 这两件事只有一个存放处：监控器只负责把结构信息传进来，GUI 与 AE 供应器都通过本类读取。</p>
 *
 * <p><b>增量重建：</b>样板槽变化只把该槽标记为待判定；结构信息变化（或数据包重载导致
 * {@link RecipeManager} 更换）才整表重建。旧实现每次槽位变化都重算全部样板，结构里
 * 样板越多越慢。</p>
 *
 * <p>判定结果只依赖结构性条件（配方、核心、超净间、电压），不读取电量与频道，因此
 * 不会随每 tick 的运行状态抖动。</p>
 */
final class MatrixPatternStore {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final String TAG_PATTERNS = "gtai_patterns";
    private static final String TAG_SLOT = "slot";
    private static final String TAG_ITEM = "item";

    /** 单个监控器最多持久化的样板条目数，防止损坏/恶意 NBT 造成过大内存占用。 */
    private static final int MAX_SAVED_PATTERNS = 65536;

    private final MatrixMonitorBlockEntity monitor;

    /** 绝对槽位 -> 样板；容量缩小时已存样板不丢弃，只是不可见/不可操作。 */
    private final Map<Integer, ItemStack> stacks = new TreeMap<>();

    /** 绝对槽位 -> 可执行性判定结果（含界面提示所需的细节）。 */
    private final Map<Integer, MatrixPatternIssue> issues = new TreeMap<>();

    /** 只需要重新判定的槽位；{@link #rebuildAll} 为真时忽略。 */
    private final Set<Integer> dirtySlots = new HashSet<>();

    /** 需要整表重建：结构信息变化、数据包重载、库存整体变化。 */
    private boolean rebuildAll = true;

    /** 上次建表使用的配方表；数据包重载会新建实例，据此自动失效。 */
    @Nullable
    private RecipeManager recipeManager;

    /** 上次建表时的样板总容量与可用容量；频道数变化会改变“哪些槽位过载”，需要重算。 */
    private int lastTotalCapacity = -1;
    private int lastAvailableCapacity = -1;

    MatrixPatternStore(MatrixMonitorBlockEntity monitor) {
        this.monitor = monitor;
    }

    // ------------------------------------------------------------------
    // 库存
    // ------------------------------------------------------------------

    /** 读取绝对槽位上的样板；越界或没有时返回 {@link ItemStack#EMPTY}。 */
    ItemStack get(int slot) {
        if (slot < 0) {
            return ItemStack.EMPTY;
        }
        return stacks.getOrDefault(slot, ItemStack.EMPTY);
    }

    /**
     * 写入绝对槽位。样板固定只保存 1 个；只会标记该槽待判定，不做容量/族校验
     * （调用方应先用 {@link MatrixMonitorBlockEntity#mayPlacePattern(int, ItemStack)}）。
     */
    void set(int slot, ItemStack stack) {
        if (slot < 0) {
            return;
        }
        if (stack == null || stack.isEmpty()) {
            if (stacks.remove(slot) != null) {
                dirtySlots.add(slot);
                monitor.setChanged();
            }
            return;
        }
        ItemStack copy = stack.copy();
        copy.setCount(1);
        ItemStack previous = stacks.put(slot, copy);
        if (previous == null || !ItemStack.matches(previous, copy)) {
            dirtySlots.add(slot);
            monitor.setChanged();
        }
    }

    /** 当前库存条目数（包含容量缩小后暂时隐藏的条目）。 */
    int count() {
        return stacks.size();
    }

    /** 全部样板掉落到世界并清空库存。 */
    void drop(ServerLevel level, BlockPos pos) {
        if (stacks.isEmpty()) {
            return;
        }
        for (ItemStack stack : stacks.values()) {
            if (!stack.isEmpty()) {
                Block.popResource(level, pos, stack.copy());
            }
        }
        stacks.clear();
        rebuildAll = true;
        dirtySlots.clear();
        monitor.setChanged();
    }

    // ------------------------------------------------------------------
    // 可执行性
    // ------------------------------------------------------------------

    /** 结构信息变化：下一次 ensure 整表重建。 */
    void invalidate() {
        rebuildAll = true;
        dirtySlots.clear();
    }

    /**
     * 按需重建可执行性表。
     *
     * <p>无变化时只做一次引用比较；结构未成型时把所有已存样板标记为不可用，
     * 而不是保留上一次成型时的旧结论。频道可用容量变化（例如断线导致部分样板供应器
     * 过载）也会触发整表重建，因为“哪些槽位过载”变了、但样板本身没变。</p>
     *
     * @param totalCapacity     结构提供的样板槽总数
     * @param availableCapacity 当前未被频道过载的槽位数；{@code >= totalCapacity} 表示不过载
     * @return 本次调用是否真的改变了状态表（调用方据此通知 AE 缓存失效）
     */
    boolean ensure(ServerLevel level, boolean formed, @Nullable MatrixStructureInfo info, int totalCapacity,
            int availableCapacity) {
        RecipeManager manager = level.getRecipeManager();
        if (lastTotalCapacity != totalCapacity || lastAvailableCapacity != availableCapacity) {
            lastTotalCapacity = totalCapacity;
            lastAvailableCapacity = availableCapacity;
            rebuildAll = true;
        }
        if (!rebuildAll && manager == recipeManager && dirtySlots.isEmpty()) {
            return false;
        }

        boolean fullRebuild = rebuildAll || manager != recipeManager;
        recipeManager = manager;
        rebuildAll = false;

        if (fullRebuild) {
            issues.clear();
            dirtySlots.clear();
            for (Map.Entry<Integer, ItemStack> entry : stacks.entrySet()) {
                issues.put(entry.getKey(), evaluate(level, formed, info, entry.getKey(), entry.getValue(),
                        totalCapacity, availableCapacity));
            }
        } else {
            for (Integer slot : dirtySlots) {
                ItemStack stack = stacks.get(slot);
                if (stack == null || stack.isEmpty()) {
                    issues.remove(slot);
                } else {
                    issues.put(slot, evaluate(level, formed, info, slot, stack, totalCapacity, availableCapacity));
                }
            }
            dirtySlots.clear();
        }

        return true;
    }

    /**
     * 判定单个槽位：先看结构与配方条件，再叠加“频道过载”。
     *
     * <p>过载只覆盖本来可执行的样板：结构性原因（缺核心、配方失效等）更具体、
     * 对玩家更有指导意义，优先展示。</p>
     */
    private static MatrixPatternIssue evaluate(ServerLevel level, boolean formed, @Nullable MatrixStructureInfo info,
            int slot, ItemStack stack, int totalCapacity, int availableCapacity) {
        if (!formed || info == null) {
            return MatrixPatternIssue.of(MatrixPatternStatus.STRUCTURE_UNAVAILABLE);
        }
        MatrixPatternIssue issue;
        try {
            issue = MatrixPatternEligibility.diagnose(level, info, stack);
        } catch (RuntimeException e) {
            // 单条样板/配方的异常不应打断整个监控器的 serverTick
            LOGGER.error("Failed to evaluate matrix pattern {}", stack, e);
            return MatrixPatternIssue.of(MatrixPatternStatus.RECIPE_MISMATCH);
        }
        if (issue.status() != MatrixPatternStatus.OK) {
            return issue;
        }
        // 容量缩小后落在总容量之外的槽位本来就不对外暴露，也不需要标红提示
        if (slot >= totalCapacity) {
            return issue;
        }
        return slot < availableCapacity ? issue : MatrixPatternIssue.of(MatrixPatternStatus.OVERLOADED);
    }

    /** 当前可以对 AE 暴露的样板槽位，按绝对槽位升序。 */
    List<Integer> executableSlots(int totalCapacity) {
        List<Integer> slots = new ArrayList<>();
        for (Integer slot : stacks.keySet()) {
            if (slot == null || slot < 0 || slot >= totalCapacity) {
                continue;
            }
            if (issues.getOrDefault(slot, MatrixPatternIssue.of(MatrixPatternStatus.STRUCTURE_UNAVAILABLE))
                    .status().executable()) {
                slots.add(slot);
            }
        }
        return slots;
    }

    /** 库存中当前不可执行的样板槽位 -> 原因；GUI 用它绘制浅红色滤镜并显示详情。 */
    Map<Integer, MatrixPatternIssue> blocked() {
        Map<Integer, MatrixPatternIssue> blocked = new TreeMap<>();
        for (Map.Entry<Integer, MatrixPatternIssue> entry : issues.entrySet()) {
            if (!entry.getValue().status().executable()) {
                blocked.put(entry.getKey(), entry.getValue());
            }
        }
        return blocked;
    }

    // ------------------------------------------------------------------
    // 存档
    // ------------------------------------------------------------------

    void save(CompoundTag tag) {
        ListTag patterns = new ListTag();
        for (Map.Entry<Integer, ItemStack> entry : stacks.entrySet()) {
            ItemStack stack = entry.getValue();
            if (stack.isEmpty()) {
                continue;
            }
            CompoundTag patternTag = new CompoundTag();
            patternTag.putInt(TAG_SLOT, entry.getKey());
            patternTag.put(TAG_ITEM, stack.save(new CompoundTag()));
            patterns.add(patternTag);
        }
        tag.put(TAG_PATTERNS, patterns);
    }

    /** 客户端同步包不包含库存键，因此只有在键存在时才重建客户端镜像。 */
    void load(CompoundTag data) {
        if (!data.contains(TAG_PATTERNS, Tag.TAG_LIST)) {
            return;
        }
        stacks.clear();
        ListTag patterns = data.getList(TAG_PATTERNS, Tag.TAG_COMPOUND);
        int count = Math.min(patterns.size(), MAX_SAVED_PATTERNS);
        for (int i = 0; i < count; i++) {
            CompoundTag patternTag = patterns.getCompound(i);
            int slot = patternTag.getInt(TAG_SLOT);
            if (slot < 0 || !patternTag.contains(TAG_ITEM, Tag.TAG_COMPOUND)) {
                continue;
            }
            ItemStack stack = ItemStack.of(patternTag.getCompound(TAG_ITEM));
            if (!stack.isEmpty()) {
                stack.setCount(1);
                stacks.put(slot, stack);
            }
        }
        if (patterns.size() > MAX_SAVED_PATTERNS) {
            LOGGER.warn("Matrix monitor at {} has {} saved patterns, above the supported limit {}; the rest were ignored",
                    monitor.getBlockPos(), patterns.size(), MAX_SAVED_PATTERNS);
        }
        rebuildAll = true;
    }
}
