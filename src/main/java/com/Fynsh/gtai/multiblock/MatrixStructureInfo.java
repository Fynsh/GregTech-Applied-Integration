package com.Fynsh.gtai.multiblock;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import com.Fynsh.gtai.block.MatrixBlock;
import com.Fynsh.gtai.block.MatrixBlockKind;
import com.Fynsh.gtai.block.MatrixBlockRole;
import com.Fynsh.gtai.block.MatrixFamily;
import com.Fynsh.gtai.block.MatrixLevel;
import com.Fynsh.gtai.block.MatrixProcess;
import com.Fynsh.gtai.block.MatrixVoltage;
import com.Fynsh.gtai.config.GtaiConfig;
import com.Fynsh.gtai.util.EnumLookup;
import com.Fynsh.gtai.util.IdEnum;

/**
 * 一个已成型矩阵的多方块信息快照。
 *
 * <p>本类只负责“成型判定成功之后”的信息收集与 NBT 存取，不参与成型判定。
 * 信息由 {@link #collect(BlockGetter, MatrixStructureMatch)} 扫描结构得到，随后由
 * {@code MatrixMonitorBlockEntity} 写入唯一矩阵监控器的 BlockEntity NBT。</p>
 *
 * <p><b>NBT 结构</b>（根键 {@value #TAG_ROOT}）：</p>
 * <pre>
 * gtai_multiblock: {
 *   version: 3,
 *   shell_type: "assembly",                 // MatrixFamily id
 *   monitor_level: "basic",                 // 监控器核心携带的矩阵等级
 *   matrix_level: "basic",                  // 实际生效等级：min(能源仓等级, 监控器等级)
 *   energy_voltage: "lv",                   // 能源仓电压等级；无法识别时省略
 *   monitor_extended: 0b,                   // 矩阵监控器是否扩展
 *   pattern_provider_count: 3,              // 样板供应器等价数量
 *   speed_cores: [ {voltage:"lv", count:2}, ... ],       // 按电压等级排序
 *   processing_cores: [ {process:"assembly", voltage:"lv", count:4}, ... ],
 *   transformers: [ "lv", "active" ],       // 只写 K，不写数量
 *   cleanroom: 1b,                          // 内部是否有集成超净间
 *   cleanroom_usable: 0b,                   // 写入阶段判定的超净间是否可用
 *   filter_type: "mixed",                   // none / cleanroom / sterile / mixed
 *   filter_count: 4,                        // 过滤器方块总数
 *   cleanroom_filter_count: 3,              // 超净过滤器数量
 *   sterile_filter_count: 1                 // 无菌过滤器数量
 * }
 * </pre>
 *
 * <p>信息收集规则：空核心不写入；样板供应器/速度核心/处理核心按扩展等价配置加权并合并；
 * 变压器只记录类型；超净间在写入阶段记录是否存在、两种过滤器的实际数量，以及是否可用。
 * 过滤器类型与可用性由数量派生：只有一种过滤器时可用，两种混用或完全没有过滤器时不可用。
 * 写入监控器时，电压高于有效矩阵等级的速度核心/处理核心会被过滤掉。</p>
 */
public record MatrixStructureInfo(
        MatrixFamily shellType,
        /** 监控器核心携带的矩阵等级；外壳不再带等级。 */
        MatrixLevel monitorLevel,
        /** 实际生效的矩阵等级：min(能源仓反映射等级, 监控器等级)。 */
        MatrixLevel matrixLevel,
        @Nullable String energyVoltage,
        boolean monitorExtended,
        int patternProviderCount,
        List<SpeedCoreEntry> speedCores,
        List<ProcessingCoreEntry> processingCores,
        List<TransformerEntry> transformers,
        /** 内部是否存在集成超净间。 */
        boolean cleanroom,
        /** 监控器写入阶段判定的超净间是否可用；GUI 只读取该结果。 */
        boolean cleanroomUsable,
        /** 超净过滤器机械方块数量。 */
        int cleanroomFilterCount,
        /** 无菌过滤器机械方块数量。 */
        int sterileFilterCount) {

    /** 监控器 BlockEntity NBT 中的根键。 */
    public static final String TAG_ROOT = "gtai_multiblock";

    private static final int VERSION = 3;
    private static final String TAG_VERSION = "version";
    private static final String TAG_SHELL_TYPE = "shell_type";
    private static final String TAG_MONITOR_LEVEL = "monitor_level";
    /** v2 及更早版本把等级写在外壳上；读取时作为 monitor_level 的兼容回退。 */
    private static final String TAG_LEGACY_SHELL_LEVEL = "shell_level";
    private static final String TAG_MATRIX_LEVEL = "matrix_level";
    private static final String TAG_ENERGY_VOLTAGE = "energy_voltage";
    private static final String TAG_MONITOR_EXTENDED = "monitor_extended";
    private static final String TAG_PATTERN_PROVIDER_COUNT = "pattern_provider_count";
    private static final String TAG_SPEED_CORES = "speed_cores";
    private static final String TAG_PROCESSING_CORES = "processing_cores";
    private static final String TAG_TRANSFORMERS = "transformers";
    private static final String TAG_CLEANROOM = "cleanroom";
    private static final String TAG_CLEANROOM_USABLE = "cleanroom_usable";
    private static final String TAG_FILTER_TYPE = "filter_type";
    private static final String TAG_FILTER_COUNT = "filter_count";
    private static final String TAG_CLEANROOM_FILTER_COUNT = "cleanroom_filter_count";
    private static final String TAG_STERILE_FILTER_COUNT = "sterile_filter_count";
    private static final String TAG_VOLTAGE = "voltage";
    private static final String TAG_COUNT = "count";
    private static final String TAG_PROCESS = "process";

    private static final Comparator<SpeedCoreEntry> SPEED_CORE_ORDER = Comparator
            .comparing(SpeedCoreEntry::voltage);

    private static final Comparator<ProcessingCoreEntry> PROCESSING_CORE_ORDER = Comparator
            .comparing(ProcessingCoreEntry::process)
            .thenComparing(ProcessingCoreEntry::voltage)
            .thenComparingInt(ProcessingCoreEntry::count);

    private static final Comparator<TransformerEntry> TRANSFORMER_ORDER = Comparator
            .comparingInt((TransformerEntry entry) -> entry.active() ? Integer.MAX_VALUE
                    : entry.voltage().ordinal());

    public MatrixStructureInfo {
        Objects.requireNonNull(shellType, "shellType");
        Objects.requireNonNull(monitorLevel, "monitorLevel");
        Objects.requireNonNull(matrixLevel, "matrixLevel");
        if (energyVoltage != null && energyVoltage.isBlank()) {
            energyVoltage = null;
        }
        if (patternProviderCount < 0) {
            patternProviderCount = 0;
        }
        // 记录类型自身保证排序不变式，避免外部构造出乱序的 NBT
        speedCores = speedCores.stream().sorted(SPEED_CORE_ORDER).toList();
        processingCores = processingCores.stream().sorted(PROCESSING_CORE_ORDER).toList();
        transformers = transformers.stream().distinct().sorted(TRANSFORMER_ORDER).toList();
        if (!cleanroom) {
            // 没有超净间时过滤器数量与可用性都没有意义；即使外壳上放了过滤器也不写入
            cleanroomUsable = false;
            cleanroomFilterCount = 0;
            sterileFilterCount = 0;
        } else {
            cleanroomFilterCount = Math.max(0, cleanroomFilterCount);
            sterileFilterCount = Math.max(0, sterileFilterCount);
            // 完全没有过滤器时不可能可用；其余情况以写入阶段传入的判定为准
            if (cleanroomFilterCount <= 0 && sterileFilterCount <= 0) {
                cleanroomUsable = false;
            }
        }
    }

    /** 过滤器机械方块总数；没有超净间时为 0。 */
    public int filterCount() {
        return cleanroom ? cleanroomFilterCount + sterileFilterCount : 0;
    }

    /**
     * 超净间过滤器类型。
     *
     * <p>由两种过滤器的实际数量派生：只有超净过滤器时为 {@link FilterType#CLEANROOM}，
     * 只有无菌过滤器时为 {@link FilterType#STERILE}，两种混用时为 {@link FilterType#MIXED}；
     * 没有超净间或没有任何过滤器时为 {@link FilterType#NONE}。</p>
     */
    public FilterType filterType() {
        if (!cleanroom) {
            return FilterType.NONE;
        }
        if (cleanroomFilterCount > 0 && sterileFilterCount > 0) {
            return FilterType.MIXED;
        }
        if (cleanroomFilterCount > 0) {
            return FilterType.CLEANROOM;
        }
        if (sterileFilterCount > 0) {
            return FilterType.STERILE;
        }
        return FilterType.NONE;
    }

    /**
     * 当前结构应占用的 AE 频道数。
     *
     * <p>公式集中在这里，避免监控器、后续执行器和界面各自复制一份：
     * {@code base + perPatternProviderCore * 样板供应器等价数量}。
     * 默认值（1 + 数量）与历史实现完全一致；需要改变容量/频道耦合规则时只改配置或本方法。</p>
     */
    public int requiredChannels() {
        long required = (long) GtaiConfig.channelBase()
                + (long) patternProviderCount * GtaiConfig.channelPerPatternProvider();
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, required));
    }

    /**
     * 扫描一个已成型结构，收集本阶段要求写入的全部信息。
     *
     * <p>该方法在成型判定成功之后调用；它不修改方块、不修改结构状态。
     * 外壳族与能源仓位置来自 {@link MatrixStructureMatch}，监控器等级从监控器方块读取，
     * 内容方块与过滤器则通过验证阶段建立的 {@link MatrixStructureLayout} 按角色取坐标后回读，
     * 不再重复遍历整个结构。有效矩阵等级之外的核心不会写入结果。</p>
     *
     * @return 信息快照；监控器等级缺失（监控器不是矩阵监控器核心）时返回 {@code null}
     */
    @Nullable
    public static MatrixStructureInfo collect(BlockGetter level, MatrixStructureMatch match) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(match, "match");

        MatrixStructureLayout layout = match.layout();
        MatrixFamily shellType = match.definition().family();

        // 外壳不再带等级：矩阵等级完全由内部唯一的监控器核心决定。
        MatrixBlockKind monitorKind = kindAt(level, match.monitorPos(), MatrixBlockRole.MONITOR);
        MatrixLevel monitorLevel = monitorKind == null ? null : monitorKind.level();
        if (monitorLevel == null) {
            return null;
        }
        boolean monitorExtended = monitorKind.extended();

        String energyVoltage = null;
        if (!match.energyHatches().isEmpty()) {
            BlockState hatchState = level.getBlockState(match.energyHatches().get(0));
            energyVoltage = MatrixEnergyHatch.voltageId(hatchState);
        }

        int structureTier = MatrixVoltageTier.of(monitorLevel);
        int hatchTier = MatrixVoltageTier.byId(energyVoltage);
        MatrixLevel matrixLevel = MatrixVoltageTier.matrixLevel(Math.min(structureTier, hatchTier));
        if (matrixLevel == null) {
            // 成型验证器已经拒绝低于 HV 的能源仓；这里再做一次防御
            return null;
        }
        int matrixTier = MatrixVoltageTier.of(matrixLevel);

        int patternProviders = 0;
        EnumMap<MatrixVoltage, Integer> speedCounts = new EnumMap<>(MatrixVoltage.class);
        Map<ProcessingKey, Integer> processingCounts = new LinkedHashMap<>();
        Set<TransformerEntry> transformers = new TreeSet<>(TRANSFORMER_ORDER);

        // 以下数据全部来自验证阶段建立的布局快照；这里只对少量关键坐标回读方块状态，
        // 不再重复遍历整个结构。结构在验证与收集之间不会发生变化（同一 tick、同一调用链）。
        boolean cleanroom = layout.has(MatrixBlockRole.CLEANROOM);
        int cleanroomFilters = layout.positions(MatrixBlockRole.FILTER).size();
        int sterileFilters = layout.positions(MatrixBlockRole.STERILE_FILTER).size();

        for (BlockPos pos : layout.positions(MatrixBlockRole.PATTERN_CORE)) {
            MatrixBlockKind kind = kindAt(level, pos, MatrixBlockRole.PATTERN_CORE);
            if (kind != null) {
                patternProviders += weight(kind.extended(), GtaiConfig.patternProviderExtendedEquivalent());
            }
        }

        for (BlockPos pos : layout.positions(MatrixBlockRole.SPEED_CORE)) {
            MatrixBlockKind kind = kindAt(level, pos, MatrixBlockRole.SPEED_CORE);
            if (kind != null && kind.voltage() != null
                    && MatrixVoltageTier.of(kind.voltage()) <= matrixTier) {
                speedCounts.merge(kind.voltage(),
                        weight(kind.extended(), GtaiConfig.speedCoreExtendedEquivalent()), Integer::sum);
            }
        }

        for (BlockPos pos : layout.positions(MatrixBlockRole.PROCESSING_CORE)) {
            MatrixBlockKind kind = kindAt(level, pos, MatrixBlockRole.PROCESSING_CORE);
            if (kind != null && kind.process() != null && kind.voltage() != null
                    && MatrixVoltageTier.of(kind.voltage()) <= matrixTier) {
                processingCounts.merge(new ProcessingKey(kind.process(), kind.voltage()),
                        weight(kind.extended(), GtaiConfig.processingCoreExtendedEquivalent()), Integer::sum);
            }
        }

        for (BlockPos pos : layout.positions(MatrixBlockRole.TRANSFORMER)) {
            MatrixBlockKind kind = kindAt(level, pos, MatrixBlockRole.TRANSFORMER);
            if (kind != null && kind.voltage() != null) {
                transformers.add(TransformerEntry.ofVoltage(kind.voltage()));
            }
        }
        if (!layout.positions(MatrixBlockRole.ACTIVE_TRANSFORMER).isEmpty()) {
            transformers.add(TransformerEntry.ofActive());
        }

        List<SpeedCoreEntry> speedCores = new ArrayList<>();
        for (MatrixVoltage voltage : MatrixVoltage.values()) {
            Integer count = speedCounts.get(voltage);
            if (count != null && count > 0) {
                speedCores.add(new SpeedCoreEntry(voltage, count));
            }
        }
        speedCores.sort(SPEED_CORE_ORDER);

        List<ProcessingCoreEntry> processingCores = new ArrayList<>();
        processingCounts.forEach((key, count) -> processingCores
                .add(new ProcessingCoreEntry(key.process(), key.voltage(), count)));
        processingCores.sort(PROCESSING_CORE_ORDER);

        // 超净间的原始数据全部写入：是否存在、两种过滤器各自的数量。
        // 过滤器类型由数量派生；可用性在写入阶段判定并随记录/NBT 保存，避免“混用”被折叠后丢失信息。
        int cleanroomFilterCount = cleanroom ? cleanroomFilters : 0;
        int sterileFilterCount = cleanroom ? sterileFilters : 0;
        // 写入阶段判定：恰好只有一种过滤器时可用；混用或没有过滤器时不可用
        boolean cleanroomUsable = cleanroom && ((cleanroomFilterCount > 0) != (sterileFilterCount > 0));

        return new MatrixStructureInfo(shellType, monitorLevel, matrixLevel, energyVoltage, monitorExtended,
                patternProviders, speedCores, processingCores, new ArrayList<>(transformers), cleanroom,
                cleanroomUsable, cleanroomFilterCount, sterileFilterCount);
    }

    /** 序列化为 BlockEntity NBT 中的 {@value #TAG_ROOT} 子标签。 */
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt(TAG_VERSION, VERSION);
        tag.putString(TAG_SHELL_TYPE, shellType.id());
        tag.putString(TAG_MONITOR_LEVEL, monitorLevel.id());
        tag.putString(TAG_MATRIX_LEVEL, matrixLevel.id());
        if (energyVoltage != null) {
            tag.putString(TAG_ENERGY_VOLTAGE, energyVoltage);
        }
        tag.putBoolean(TAG_MONITOR_EXTENDED, monitorExtended);
        tag.putInt(TAG_PATTERN_PROVIDER_COUNT, patternProviderCount);

        ListTag speedList = new ListTag();
        for (SpeedCoreEntry entry : speedCores) {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putString(TAG_VOLTAGE, entry.voltage().id());
            entryTag.putInt(TAG_COUNT, entry.count());
            speedList.add(entryTag);
        }
        tag.put(TAG_SPEED_CORES, speedList);

        ListTag processingList = new ListTag();
        for (ProcessingCoreEntry entry : processingCores) {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putString(TAG_PROCESS, entry.process().id());
            entryTag.putString(TAG_VOLTAGE, entry.voltage().id());
            entryTag.putInt(TAG_COUNT, entry.count());
            processingList.add(entryTag);
        }
        tag.put(TAG_PROCESSING_CORES, processingList);

        ListTag transformerList = new ListTag();
        for (TransformerEntry entry : transformers) {
            transformerList.add(StringTag.valueOf(entry.key()));
        }
        tag.put(TAG_TRANSFORMERS, transformerList);

        tag.putBoolean(TAG_CLEANROOM, cleanroom);
        tag.putBoolean(TAG_CLEANROOM_USABLE, cleanroomUsable);
        tag.putString(TAG_FILTER_TYPE, filterType().id());
        tag.putInt(TAG_FILTER_COUNT, filterCount());
        tag.putInt(TAG_CLEANROOM_FILTER_COUNT, cleanroomFilterCount);
        tag.putInt(TAG_STERILE_FILTER_COUNT, sterileFilterCount);
        return tag;
    }

    /**
     * 从 {@value #TAG_ROOT} 子标签读取信息。
     *
     * <p>缺少外壳族/监控器等级等必需字段时返回 {@code null}，调用方应视为没有成型信息；
     * 单条速度/处理核心/变压器数据损坏时只跳过该条，不影响其余信息。</p>
     */
    @Nullable
    public static MatrixStructureInfo load(CompoundTag tag) {
        MatrixFamily shellType = MatrixFamily.byIdOrNull(tag.getString(TAG_SHELL_TYPE));
        MatrixLevel monitorLevel = MatrixLevel.byIdOrNull(tag.getString(TAG_MONITOR_LEVEL));
        if (monitorLevel == null) {
            // v2 兼容：旧存档把等级写在外壳上（shell_level），语义等价于监控器等级
            monitorLevel = MatrixLevel.byIdOrNull(tag.getString(TAG_LEGACY_SHELL_LEVEL));
        }
        if (shellType == null || monitorLevel == null) {
            return null;
        }
        MatrixLevel matrixLevel = MatrixLevel.byIdOrNull(tag.getString(TAG_MATRIX_LEVEL));
        if (matrixLevel == null) {
            // 兼容旧存档：没有 matrix_level 时退回监控器等级
            matrixLevel = monitorLevel;
        }

        String energyVoltage = tag.contains(TAG_ENERGY_VOLTAGE, Tag.TAG_STRING)
                ? tag.getString(TAG_ENERGY_VOLTAGE)
                : null;
        boolean monitorExtended = tag.getBoolean(TAG_MONITOR_EXTENDED);
        int patternProviderCount = Math.max(0, tag.getInt(TAG_PATTERN_PROVIDER_COUNT));

        List<SpeedCoreEntry> speedCores = new ArrayList<>();
        ListTag speedList = tag.getList(TAG_SPEED_CORES, Tag.TAG_COMPOUND);
        for (int i = 0; i < speedList.size(); i++) {
            CompoundTag entryTag = speedList.getCompound(i);
            MatrixVoltage voltage = MatrixVoltage.byIdOrNull(entryTag.getString(TAG_VOLTAGE));
            int count = entryTag.getInt(TAG_COUNT);
            if (voltage != null && count > 0) {
                speedCores.add(new SpeedCoreEntry(voltage, count));
            }
        }
        speedCores.sort(SPEED_CORE_ORDER);

        List<ProcessingCoreEntry> processingCores = new ArrayList<>();
        ListTag processingList = tag.getList(TAG_PROCESSING_CORES, Tag.TAG_COMPOUND);
        for (int i = 0; i < processingList.size(); i++) {
            CompoundTag entryTag = processingList.getCompound(i);
            MatrixProcess process = MatrixProcess.byIdOrNull(entryTag.getString(TAG_PROCESS));
            MatrixVoltage voltage = MatrixVoltage.byIdOrNull(entryTag.getString(TAG_VOLTAGE));
            int count = entryTag.getInt(TAG_COUNT);
            if (process != null && voltage != null && count > 0) {
                processingCores.add(new ProcessingCoreEntry(process, voltage, count));
            }
        }
        processingCores.sort(PROCESSING_CORE_ORDER);

        List<TransformerEntry> transformers = new ArrayList<>();
        ListTag transformerList = tag.getList(TAG_TRANSFORMERS, Tag.TAG_STRING);
        for (int i = 0; i < transformerList.size(); i++) {
            TransformerEntry entry = TransformerEntry.parse(transformerList.getString(i));
            if (entry != null && !transformers.contains(entry)) {
                transformers.add(entry);
            }
        }
        transformers.sort(TRANSFORMER_ORDER);

        boolean cleanroom = tag.getBoolean(TAG_CLEANROOM);
        int cleanroomFilterCount;
        int sterileFilterCount;
        if (tag.contains(TAG_CLEANROOM_FILTER_COUNT, Tag.TAG_INT)
                || tag.contains(TAG_STERILE_FILTER_COUNT, Tag.TAG_INT)) {
            cleanroomFilterCount = Math.max(0, tag.getInt(TAG_CLEANROOM_FILTER_COUNT));
            sterileFilterCount = Math.max(0, tag.getInt(TAG_STERILE_FILTER_COUNT));
        } else {
            // v1 只保存“有效”的过滤器类型与数量；混用/缺失被折叠成 NONE/0，无法恢复原始数量。
            FilterType legacyType = FilterType.byIdOrNull(tag.getString(TAG_FILTER_TYPE));
            int legacyCount = Math.max(0, tag.getInt(TAG_FILTER_COUNT));
            cleanroomFilterCount = legacyType == FilterType.CLEANROOM ? legacyCount : 0;
            sterileFilterCount = legacyType == FilterType.STERILE ? legacyCount : 0;
        }

        boolean cleanroomUsable;
        if (tag.contains(TAG_CLEANROOM_USABLE, Tag.TAG_BYTE)) {
            cleanroomUsable = tag.getBoolean(TAG_CLEANROOM_USABLE);
        } else {
            // v1 没有独立的可用性字段：按当时的规则（恰好一种过滤器）补算
            cleanroomUsable = cleanroom && ((cleanroomFilterCount > 0) != (sterileFilterCount > 0));
        }

        return new MatrixStructureInfo(shellType, monitorLevel, matrixLevel, energyVoltage, monitorExtended,
                patternProviderCount, speedCores, processingCores, transformers, cleanroom,
                cleanroomUsable, cleanroomFilterCount, sterileFilterCount);
    }

    private static int weight(boolean extended, int extendedEquivalent) {
        return extended ? Math.max(1, extendedEquivalent) : 1;
    }

    @Nullable
    private static MatrixBlockKind kindOf(BlockState state) {
        return state.getBlock() instanceof MatrixBlock block ? block.kind() : null;
    }

    /** 读取指定位置，并确认它仍然是期望的角色；方块在收集期间被替换时返回 {@code null}。 */
    @Nullable
    private static MatrixBlockKind kindAt(BlockGetter level, BlockPos pos, MatrixBlockRole expectedRole) {
        MatrixBlockKind kind = kindOf(level.getBlockState(pos));
        return kind != null && kind.role() == expectedRole ? kind : null;
    }

    /** 同处理类型 + 同电压的处理核心合并键。 */
    private record ProcessingKey(MatrixProcess process, MatrixVoltage voltage) {
    }

    /** 一条速度核心信息：电压等级与等价数量。 */
    public record SpeedCoreEntry(MatrixVoltage voltage, int count) {

        public SpeedCoreEntry {
            Objects.requireNonNull(voltage, "voltage");
            if (count <= 0) {
                throw new IllegalArgumentException("Speed core count must be positive");
            }
        }
    }

    /** 一条处理核心信息：处理类型、电压等级与等价数量。 */
    public record ProcessingCoreEntry(MatrixProcess process, MatrixVoltage voltage, int count) {

        public ProcessingCoreEntry {
            Objects.requireNonNull(process, "process");
            Objects.requireNonNull(voltage, "voltage");
            if (count <= 0) {
                throw new IllegalArgumentException("Processing core count must be positive");
            }
        }
    }

    /**
     * 一条集成变压器信息：电压等级或有源标记，不记录数量。
     *
     * <p>{@code active == true} 时 {@code voltage == null}；否则 {@code voltage != null}。</p>
     */
    public record TransformerEntry(@Nullable MatrixVoltage voltage, boolean active) {

        private static final String KEY_ACTIVE = "active";

        public TransformerEntry {
            if (active == (voltage != null)) {
                throw new IllegalArgumentException(
                        "Transformer must be either active or have exactly one voltage tier");
            }
        }

        public static TransformerEntry ofVoltage(MatrixVoltage voltage) {
            return new TransformerEntry(Objects.requireNonNull(voltage, "voltage"), false);
        }

        public static TransformerEntry ofActive() {
            return new TransformerEntry(null, true);
        }

        @Nullable
        public static TransformerEntry parse(String key) {
            if (KEY_ACTIVE.equals(key)) {
                return ofActive();
            }
            MatrixVoltage voltage = MatrixVoltage.byIdOrNull(key);
            return voltage == null ? null : ofVoltage(voltage);
        }

        /** NBT/展示用 K 值：电压等级 id 或 {@code active}。 */
        public String key() {
            return active ? KEY_ACTIVE : voltage.id();
        }
    }

    /** 集成过滤器类型。 */
    public enum FilterType implements IdEnum {

        /** 没有超净间，或超净间内没有过滤器。 */
        NONE("none"),

        /** 只有超净过滤器；只满足 {@code CleanroomType.CLEANROOM} 配方。 */
        CLEANROOM("cleanroom"),

        /** 只有无菌过滤器；只满足 {@code CleanroomType.STERILE_CLEANROOM} 配方。 */
        STERILE("sterile"),

        /** 超净过滤器与无菌过滤器混用，监控器判定为不可用。 */
        MIXED("mixed");

        private final String id;

        FilterType(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        @Nullable
        public static FilterType byIdOrNull(String id) {
            return EnumLookup.byIdOrNull(values(), id);
        }
    }
}
