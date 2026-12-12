package com.Fynsh.gtai.runtime;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.MEStorage;

import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.capability.IEnergyContainer;

import com.Fynsh.gtai.block.MatrixProcess;
import com.Fynsh.gtai.block.MatrixVoltage;
import com.Fynsh.gtai.blockentity.MatrixMonitorBlockEntity;
import com.Fynsh.gtai.config.GtaiConfig;
import com.Fynsh.gtai.multiblock.MatrixRuntimeView;
import com.Fynsh.gtai.multiblock.MatrixStructureInfo;
import com.Fynsh.gtai.multiblock.MatrixVoltageTier;
import com.Fynsh.gtai.pattern.MatrixChanceOutputs;

/**
 * 矩阵配方执行器的运行时状态。
 *
 * <p>所有任务、速度核心占用、并行额度与离线产物缓存都归监控器所有；本类只在
 * 服务端主线程被调用，不做同步。</p>
 *
 * <p>几个刻意为之的规则：</p>
 * <ul>
 *   <li>结构失效 → 立即取消全部任务并丢弃输入，不退款；缓存产物保留；</li>
 *   <li>断电 → 默认暂停并把进度清零、保留输入与速度核心；配置可改为丢弃输入；</li>
 *   <li>AE 断开 → 任务继续，产物进入缓存，恢复后自动导入；</li>
 *   <li>速度核心按配方电压等级严格匹配，任务开始分配、结束释放。</li>
 * </ul>
 */
public final class MatrixRuntime {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final String TAG_RUNTIME = "gtai_runtime";
    private static final String TAG_TASKS = "tasks";
    private static final String TAG_BUFFER = "buffer";
    private static final String TAG_NEXT_ID = "next_id";

    private final MatrixMonitorBlockEntity monitor;
    private final List<MatrixTask> tasks = new ArrayList<>();
    private final MatrixOutputBuffer outputBuffer = new MatrixOutputBuffer();
    private int nextTaskId = 1;

    /** 并行额度缓存；同一结构信息 + 同一配置只按电压组计算一次。 */
    @Nullable
    private MatrixStructureInfo allocationInfo;
    private Map<MatrixStructureInfo.ProcessingCoreEntry, Integer> allocations = Map.of();
    private int allocationPerCore = -1;
    private int allocationMaxEquivalents = -1;

    public MatrixRuntime(MatrixMonitorBlockEntity monitor) {
        this.monitor = monitor;
    }

    /** 任务数量，供命令/界面使用。 */
    public int taskCount() {
        return tasks.size();
    }

    /**
     * 创建一个任务。
     *
     * <p>输入由 AE 在调用前从网络扣除（调试命令则手动抽取），本方法只负责选核心、
     * 分配速度核心并记下产物。返回 {@code false} 表示并发/并行额度不足，或该配方在当前
     * 能源仓上永远付不起电。</p>
     */
    public boolean startTask(MatrixPatternPlan plan) {
        if (!GtaiConfig.runtimeEnabled() || !monitor.isFormed() || plan == null || !plan.executable()) {
            return false;
        }
        if (tasks.size() >= GtaiConfig.maxConcurrentTasks()) {
            return false;
        }

        // GT 配方电压向下兼容：从最高电压核心开始找第一个还有并行额度的核心，
        // 这样高电压核心会被优先占用（并产生 GT 标准超频）。
        MatrixVoltage coreVoltage = selectCoreVoltage(plan);
        if (coreVoltage == null) {
            return false;
        }

        int freeSpeed = Math.max(0, totalSpeed(coreVoltage) - usedSpeed(coreVoltage));
        int assigned = Math.min(GtaiConfig.maxSpeedCoresPerTask(), freeSpeed);
        // 保底批次按 N 次配方计时；EU/t 与单次相同，总能耗自然变成 N 倍。
        int runs = Math.max(1, plan.batchRuns());
        int durationPerRun = plan.durationFor(coreVoltage, assigned);
        int duration = (int) Math.min(Integer.MAX_VALUE, (long) durationPerRun * runs);
        long euPerTick = plan.euFor(coreVoltage);
        int ocLevel = plan.overclockLevel(coreVoltage);

        // 能源仓输入能力校验：EU/t 超过“输入电压 × 输入电流”的配方永远付不起电。
        // 旧实现会先建出任务、再每 tick 判定付不起并暂停，结果永久占住任务槽与并行额度，
        // 而 AE 已经把输入扣走、无法退回。
        if (!canSupplyPower(euPerTick)) {
            return false;
        }

        // 产物按 GT 实际配方结算（含概率副产物），而不是照抄样板声明的产物。
        List<GenericStack> outputs = rollOutputs(plan, coreVoltage);

        tasks.add(new MatrixTask(nextTaskId++, plan.slot(), plan.recipeId(), plan.process(), coreVoltage,
                ocLevel, assigned, duration, euPerTick, outputs));
        monitor.setChanged();
        return true;
    }

    /**
     * 能源仓的输入能力（{@code 输入电压 × 输入电流}）是否足以支撑该任务的 EU/t。
     *
     * <p>GT 标准超频保证 EU/t 不超过所选核心的电压等级，因此正常配方不会被这条规则拦下；
     * 它针对的是 EU/t 高于自身电压等级的自定义/改档配方——那类配方能建出任务，却永远
     * 付不起电。拿不到输入参数（仓尚未入网等）时不阻塞。</p>
     */
    private boolean canSupplyPower(long euPerTick) {
        if (euPerTick <= 0L) {
            return true;
        }
        if (!(monitor.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        IEnergyContainer container = energyContainer(level);
        if (container == null) {
            return false;
        }
        long capacity;
        try {
            capacity = container.getInputVoltage() * Math.max(1L, container.getInputAmperage());
        } catch (RuntimeException e) {
            return true;
        }
        return capacity <= 0L || euPerTick <= capacity;
    }

    /**
     * 结算本次任务的实际产物。
     *
     * <p>产物以 GT 实际配方为准：主产物与概率副产物都在任务成立时按配方自身的
     * {@code chanceLogic} 与概率加成摇出（见 {@link MatrixChanceOutputs}），
     * 不再直接照抄样板声明的产物。保底批次会跑 N 次并把目标副产物补到至少 1 个。</p>
     *
     * <p>结果随任务写入 NBT，读档后不会重新摇一次，因此玩家看到的“中奖/未中奖”结果是稳定的。</p>
     *
     * <p>只有结算过程本身抛异常（例如配方数据损坏）时才回退到样板声明的产物，
     * 避免因为一次异常让已经扣除输入的任务彻底没有产出。</p>
     */
    private List<GenericStack> rollOutputs(MatrixPatternPlan plan, MatrixVoltage coreVoltage) {
        int runs = Math.max(1, plan.batchRuns());
        try {
            if (runs > 1 && plan.batchTarget() != null) {
                return MatrixChanceOutputs.rollBatch(plan.recipe(), MatrixVoltageTier.of(coreVoltage), runs,
                        plan.batchTarget());
            }
            return MatrixChanceOutputs.roll(plan.recipe(), MatrixVoltageTier.of(coreVoltage));
        } catch (RuntimeException e) {
            LOGGER.warn("Failed to roll GT recipe outputs for {}, falling back to the pattern outputs",
                    plan.recipeId(), e);
            return declaredOutputs(plan);
        }
    }

    /** 样板自身声明的产物快照；只在产物结算失败时作为兜底。 */
    private static List<GenericStack> declaredOutputs(MatrixPatternPlan plan) {
        List<GenericStack> outputs = new ArrayList<>();
        for (GenericStack output : plan.outputs()) {
            if (output != null && output.amount() > 0) {
                outputs.add(output);
            }
        }
        return outputs;
    }

    /**
     * 调试用：从槽位构建计划、从 ME 抽取输入并创建任务。
     *
     * @return 面向命令发送者的结果描述
     */
    public String startDebugTask(int slot) {
        if (!(monitor.getLevel() instanceof ServerLevel level)) {
            return "not a server level";
        }
        if (!monitor.isFormed()) {
            return "matrix is not formed";
        }
        MatrixStructureInfo info = monitor.structureInfo();
        if (info == null) {
            return "matrix info is unavailable";
        }
        MatrixPatternPlan plan = MatrixPatternPlan.create(level, info, slot, monitor.getPatternStack(slot));
        if (!plan.executable()) {
            return "pattern is not executable: " + plan.status().id();
        }
        List<GenericStack> inputs = extractInputs(plan.inputList());
        if (inputs == null) {
            return "not enough inputs in ME network";
        }
        return startTask(plan) ? "task started"
                : "no free parallel slot, or the energy hatch cannot supply this recipe";
    }

    /** 服务端 tick：推进任务、处理断电/完成、刷新离线缓存。 */
    public void tick(ServerLevel level) {
        if (tasks.isEmpty() && outputBuffer.isEmpty()) {
            return;
        }
        if (monitor.isStructureValidationPending()) {
            // 重进世界时区块可能还没加载完；先不动任务，等初步校验结束。
            return;
        }
        if (!monitor.isFormed()) {
            // 正常情况下 onStructureInvalid 已经清理过；这里兜底，避免残留任务在失效结构上继续跑。
            tasks.clear();
            return;
        }

        // 一次 tick 只解析一次能源仓：旧实现每个任务要查 2 次能力，64 个任务就是 128 次，
        // 而且同一 tick 内不同任务看到的储能值还可能互相矛盾。
        IEnergyContainer hatch = energyContainer(level);
        long available = hatch == null ? 0L : Math.max(0L, hatch.getEnergyStored());

        for (Iterator<MatrixTask> iterator = tasks.iterator(); iterator.hasNext();) {
            MatrixTask task = iterator.next();
            if (task.paused) {
                if (available < task.euPerTick) {
                    continue;
                }
                task.paused = false;
            }

            if (available < task.euPerTick) {
                if (GtaiConfig.onPowerLoss() == GtaiConfig.PowerLossPolicy.CONSUME_INPUTS) {
                    iterator.remove();
                } else {
                    task.resetProgress();
                }
                continue;
            }

            if (task.euPerTick > 0L && hatch != null) {
                hatch.removeEnergy(task.euPerTick);
                available = Math.max(0L, available - task.euPerTick);
            }
            task.elapsed++;
            if (task.finished()) {
                iterator.remove();
                List<GenericStack> leftover = insertIntoNetwork(task.outputs);
                outputBuffer.addAll(leftover, level, monitor.getBlockPos());
            }
        }

        if (!outputBuffer.isEmpty() && monitor.isAeNetworkOperational()
                && level.getGameTime() % 20L == 0L) {
            outputBuffer.drainInto(this::insertOne);
        }
    }

    public void onStructureFormed() {
        // 读档/重新成型后任务保持暂停，下一 tick 由能量检查决定是否继续。
    }

    /** 结构失效：立即停止并丢弃任务输入，缓存产物保留。 */
    public void onStructureInvalid() {
        tasks.clear();
    }

    /** 监控器持久数据真正清理：缓存产物掉落到世界。 */
    public void onDataCleared() {
        tasks.clear();
        if (monitor.getLevel() instanceof ServerLevel level) {
            outputBuffer.dropAll(level, monitor.getBlockPos());
        }
    }

    public void onUnloaded() {
        // 任务与缓存随 NBT 持久化，区块卸载时不做清理。
    }

    public void save(CompoundTag root) {
        CompoundTag tag = new CompoundTag();
        ListTag taskList = new ListTag();
        for (MatrixTask task : tasks) {
            taskList.add(task.save());
        }
        tag.put(TAG_TASKS, taskList);
        tag.put(TAG_BUFFER, outputBuffer.save());
        tag.putInt(TAG_NEXT_ID, nextTaskId);
        root.put(TAG_RUNTIME, tag);
    }

    public void load(CompoundTag root) {
        if (!(monitor.getLevel() instanceof ServerLevel)) {
            return;
        }
        tasks.clear();
        outputBuffer.replace(List.of());
        if (!root.contains(TAG_RUNTIME, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag tag = root.getCompound(TAG_RUNTIME);
        ListTag taskList = tag.getList(TAG_TASKS, Tag.TAG_COMPOUND);
        int maxId = 0;
        for (int i = 0; i < taskList.size(); i++) {
            MatrixTask task = MatrixTask.load(taskList.getCompound(i));
            if (task != null) {
                tasks.add(task);
                maxId = Math.max(maxId, task.id);
            }
        }
        outputBuffer.load(tag.getList(TAG_BUFFER, Tag.TAG_COMPOUND));
        nextTaskId = Math.max(tag.getInt(TAG_NEXT_ID), maxId + 1);
    }

    /**
     * 构造信息页“运行状态”快照。
     *
     * <p>运行中的任务按 id 排序并最多发送 8 条；处理核心按“处理类型 + 电压”汇总，
     * 已超限的核心不会出现在并行总额度里，信息页会单独把它们列到“不可用”。</p>
     */
    public MatrixRuntimeView createView() {
        if (!(monitor.getLevel() instanceof ServerLevel level)) {
            return MatrixRuntimeView.EMPTY;
        }

        int running = 0;
        int paused = 0;
        long euPerTick = 0L;
        List<MatrixRuntimeView.TaskRuntime> taskViews = new ArrayList<>();
        List<MatrixTask> ordered = new ArrayList<>(tasks);
        ordered.sort(Comparator.comparing((MatrixTask task) -> task.paused)
                .thenComparingInt(task -> task.id));
        for (MatrixTask task : ordered) {
            if (task.paused) {
                paused++;
            } else {
                running++;
                euPerTick = saturatedAdd(euPerTick, task.euPerTick);
            }
            if (taskViews.size() < 8) {
                taskViews.add(new MatrixRuntimeView.TaskRuntime(task.slot, task.recipeId,
                        task.elapsed, task.duration, task.euPerTick, task.speedCores,
                        task.coreVoltage, task.ocLevel, task.paused));
            }
        }

        IEnergyContainer hatch = energyContainer(level);
        long energyStored = hatch == null ? 0L : hatch.getEnergyStored();
        long energyCapacity = hatch == null ? 0L : hatch.getEnergyCapacity();

        List<MatrixRuntimeView.ProcessRuntime> processes = new ArrayList<>();
        MatrixStructureInfo info = monitor.structureInfo();
        if (info != null) {
            for (MatrixStructureInfo.ProcessingCoreEntry entry : info.processingCores()) {
                int usable = usableEquivalents(info, entry);
                int total = Math.min(GtaiConfig.maxParallelPerVoltage(),
                        usable * GtaiConfig.parallelPerProcessingCore());
                int overloaded = Math.max(0, entry.count() - usable);
                processes.add(new MatrixRuntimeView.ProcessRuntime(entry.process(), entry.voltage(),
                        usedParallel(entry.process(), entry.voltage()), total, overloaded));
            }
        }

        List<MatrixRuntimeView.SpeedRuntime> speeds = new ArrayList<>();
        if (info != null) {
            for (MatrixStructureInfo.SpeedCoreEntry entry : info.speedCores()) {
                speeds.add(new MatrixRuntimeView.SpeedRuntime(entry.voltage(),
                        usedSpeed(entry.voltage()), entry.count()));
            }
        }

        return new MatrixRuntimeView(GtaiConfig.runtimeEnabled(), running, paused,
                GtaiConfig.maxConcurrentTasks(), euPerTick, energyStored, energyCapacity,
                outputBuffer.entryCount(), GtaiConfig.outputBufferEntries(),
                outputBuffer.itemEntries(), outputBuffer.fluidEntries(),
                processes, speeds, taskViews);
    }

    private static long saturatedAdd(long left, long right) {
        try {
            return Math.addExact(left, right);
        } catch (ArithmeticException e) {
            return Long.MAX_VALUE;
        }
    }

    /** 供命令/调试查看的简短状态。 */
    public String describe() {
        StringBuilder builder = new StringBuilder();
        builder.append("tasks=").append(tasks.size())
                .append(" buffered=").append(outputBuffer.entryCount());
        MatrixStructureInfo info = monitor.structureInfo();
        if (info != null) {
            builder.append(" providers=").append(info.patternProviderCount());
        }
        return builder.toString();
    }

    /** 当前已占用的“处理类型 + 电压”并行数。 */
    public int usedParallel(MatrixProcess process, MatrixVoltage voltage) {
        int used = 0;
        for (MatrixTask task : tasks) {
            if (task.process == process && task.coreVoltage == voltage) {
                used++;
            }
        }
        return used;
    }

    /**
     * 某“处理类型 + 电压”的并行总额度。
     *
     * <p>每个电压等级最多 {@code runtime.maxParallelPerVoltage} 并行（该电压下所有
     * 处理类型共享）；超出的核心等价数量不参与运行，并在信息页的“不可用”分区显示。</p>
     */
    public int totalParallel(MatrixProcess process, MatrixVoltage voltage) {
        MatrixStructureInfo info = monitor.structureInfo();
        if (info == null) {
            return 0;
        }
        for (MatrixStructureInfo.ProcessingCoreEntry entry : info.processingCores()) {
            if (entry.process() == process && entry.voltage() == voltage) {
                int perCore = GtaiConfig.parallelPerProcessingCore();
                return Math.min(GtaiConfig.maxParallelPerVoltage(),
                        usableEquivalents(info, entry) * perCore);
            }
        }
        return 0;
    }

    /**
     * 某处理核心条目在“整个电压等级最多 16 并行”约束下可用的等价数量。
     *
     * <p>同一电压下所有处理类型共享 16 并行；额度按各处理类型的核心数量比例分配，
     * 余数按 {@link MatrixStructureInfo#processingCores()} 顺序补齐，避免某一种处理类型
     * 把额度全部吃光。超出部分在信息页列为超限。</p>
     */
    private int usableEquivalents(MatrixStructureInfo info, MatrixStructureInfo.ProcessingCoreEntry target) {
        return allocations(info).getOrDefault(target, 0);
    }

    /**
     * 计算并缓存整个结构的并行额度分配。
     *
     * <p>旧实现每次查询某个处理核心都要重扫同电压的全部条目，信息页一次刷新就是 O(n²)；
     * 这里按电压分组一次性算完，之后每项查询都是 O(1)。结构信息或并行配置变化时重算。</p>
     */
    private Map<MatrixStructureInfo.ProcessingCoreEntry, Integer> allocations(MatrixStructureInfo info) {
        int perCore = GtaiConfig.parallelPerProcessingCore();
        int maxEquivalents = Math.max(1, GtaiConfig.maxParallelPerVoltage() / perCore);
        if (info == allocationInfo && perCore == allocationPerCore && maxEquivalents == allocationMaxEquivalents) {
            return allocations;
        }

        allocations = computeAllocations(info, maxEquivalents);
        allocationInfo = info;
        allocationPerCore = perCore;
        allocationMaxEquivalents = maxEquivalents;
        return allocations;
    }

    private static Map<MatrixStructureInfo.ProcessingCoreEntry, Integer> computeAllocations(MatrixStructureInfo info,
            int maxEquivalents) {
        Map<MatrixStructureInfo.ProcessingCoreEntry, Integer> result = new HashMap<>();
        for (MatrixVoltage voltage : MatrixVoltage.values()) {
            List<MatrixStructureInfo.ProcessingCoreEntry> sameVoltage = new ArrayList<>();
            int demand = 0;
            for (MatrixStructureInfo.ProcessingCoreEntry entry : info.processingCores()) {
                if (entry.voltage() == voltage) {
                    sameVoltage.add(entry);
                    demand += entry.count();
                }
            }
            if (sameVoltage.isEmpty()) {
                continue;
            }
            if (demand <= maxEquivalents) {
                for (MatrixStructureInfo.ProcessingCoreEntry entry : sameVoltage) {
                    result.put(entry, entry.count());
                }
                continue;
            }

            // 同一电压下按核心数量比例分配额度，避免前面的处理类型把额度吃光。
            int[] usable = new int[sameVoltage.size()];
            int assigned = 0;
            for (int i = 0; i < sameVoltage.size(); i++) {
                MatrixStructureInfo.ProcessingCoreEntry entry = sameVoltage.get(i);
                usable[i] = (int) Math.min(entry.count(), (long) maxEquivalents * entry.count() / demand);
                assigned += usable[i];
            }
            int remaining = maxEquivalents - assigned;
            for (int i = 0; i < sameVoltage.size() && remaining > 0; i++) {
                if (usable[i] < sameVoltage.get(i).count()) {
                    usable[i]++;
                    remaining--;
                    // 一轮不够时从头再来，保证剩余额度分完
                    if (i == sameVoltage.size() - 1 && remaining > 0) {
                        i = -1;
                    }
                }
            }
            for (int i = 0; i < sameVoltage.size(); i++) {
                result.put(sameVoltage.get(i), usable[i]);
            }
        }
        return result;
    }

    /** 选择可运行该配方的最高电压核心；没有可用并行时返回 {@code null}。 */
    @Nullable
    private MatrixVoltage selectCoreVoltage(MatrixPatternPlan plan) {
        MatrixVoltage[] values = MatrixVoltage.values();
        for (int i = values.length - 1; i >= 0; i--) {
            MatrixVoltage voltage = values[i];
            if (MatrixVoltageTier.of(voltage) < plan.recipeTier()) {
                continue;
            }
            int total = totalParallel(plan.process(), voltage);
            if (total > 0 && usedParallel(plan.process(), voltage) < total) {
                return voltage;
            }
        }
        return null;
    }

    private int totalSpeed(MatrixVoltage tier) {
        MatrixStructureInfo info = monitor.structureInfo();
        if (info == null) {
            return 0;
        }
        for (MatrixStructureInfo.SpeedCoreEntry entry : info.speedCores()) {
            if (entry.voltage() == tier) {
                return entry.count();
            }
        }
        return 0;
    }

    private int usedSpeed(MatrixVoltage tier) {
        int used = 0;
        for (MatrixTask task : tasks) {
            if (task.coreVoltage == tier) {
                used += task.speedCores;
            }
        }
        return used;
    }

    @Nullable
    private IEnergyContainer energyContainer(ServerLevel level) {
        List<BlockPos> hatches = monitor.energyHatches();
        if (hatches.isEmpty()) {
            return null;
        }
        return GTCapabilityHelper.getEnergyContainer(level, hatches.get(0), null);
    }

    /**
     * 尝试把产物插入 ME；返回未能插入的余量。
     */
    private List<GenericStack> insertIntoNetwork(List<GenericStack> stacks) {
        List<GenericStack> remaining = new ArrayList<>();
        for (GenericStack stack : stacks) {
            if (stack == null || stack.amount() <= 0) {
                continue;
            }
            long inserted = insertOne(stack);
            long left = stack.amount() - inserted;
            if (left > 0) {
                remaining.add(new GenericStack(stack.what(), left));
            }
        }
        return remaining;
    }

    private long insertOne(GenericStack stack) {
        IGrid grid = monitor.getActiveGrid();
        if (grid == null || !monitor.isAeNetworkOperational()) {
            return 0L;
        }
        try {
            var storageService = grid.getStorageService();
            if (storageService == null) {
                return 0L;
            }
            MEStorage storage = storageService.getInventory();
            return Math.max(0L, storage.insert(stack.what(), stack.amount(), Actionable.MODULATE,
                    IActionSource.empty()));
        } catch (RuntimeException e) {
            LOGGER.warn("Failed to insert matrix output {} into AE storage", stack, e);
            return 0L;
        }
    }

    /**
     * 调试用：从 ME 抽取样板声明的输入；先模拟全部，再实际抽取，避免半途失败吞材料。
     */
    @Nullable
    private List<GenericStack> extractInputs(List<GenericStack> wanted) {
        IGrid grid = monitor.getActiveGrid();
        if (grid == null) {
            return null;
        }
        var storageService = grid.getStorageService();
        if (storageService == null) {
            return null;
        }
        MEStorage storage = storageService.getInventory();
        IActionSource source = IActionSource.empty();
        for (GenericStack stack : wanted) {
            if (storage.extract(stack.what(), stack.amount(), Actionable.SIMULATE, source) < stack.amount()) {
                return null;
            }
        }

        List<GenericStack> taken = new ArrayList<>();
        for (GenericStack stack : wanted) {
            long got = storage.extract(stack.what(), stack.amount(), Actionable.MODULATE, source);
            if (got < stack.amount()) {
                // 回滚已经取出的部分
                for (GenericStack previous : taken) {
                    storage.insert(previous.what(), previous.amount(), Actionable.MODULATE, source);
                }
                return null;
            }
            taken.add(new GenericStack(stack.what(), got));
        }
        return taken;
    }
}
