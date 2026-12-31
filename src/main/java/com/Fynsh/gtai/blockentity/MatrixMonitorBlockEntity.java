package com.Fynsh.gtai.blockentity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.registries.ForgeRegistries;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.blockentity.AEBaseBlockEntity;

import com.Fynsh.gtai.block.MatrixFamily;
import com.Fynsh.gtai.config.GtaiConfig;
import com.Fynsh.gtai.menu.MatrixMenu;
import com.Fynsh.gtai.multiblock.MatrixEnergyHatch;
import com.Fynsh.gtai.multiblock.MatrixFormationExplosion;
import com.Fynsh.gtai.multiblock.MatrixMultiblockDefinition;
import com.Fynsh.gtai.multiblock.MatrixMultiblocks;
import com.Fynsh.gtai.multiblock.MatrixInfoView;
import com.Fynsh.gtai.multiblock.MatrixStructureInfo;
import com.Fynsh.gtai.multiblock.MatrixStructureMatch;
import com.Fynsh.gtai.pattern.MatrixPatternIssue;
import com.Fynsh.gtai.pattern.MatrixPatternRules;
import com.Fynsh.gtai.pattern.MatrixPatternStatus;
import com.Fynsh.gtai.runtime.MatrixCraftingProvider;
import com.Fynsh.gtai.runtime.MatrixRuntime;
import com.Fynsh.gtai.util.TickTaskQueue;

/**
 * 矩阵监控器核心的方块实体。
 *
 * <p>本类只做三件事：</p>
 * <ol>
 *   <li>结构状态机——重扫、成型/失效、信息收集、成型音效与爆炸、延迟清理；</li>
 *   <li>把结构详情持久化到 NBT，并向客户端同步 BER 需要的少量渲染信息；</li>
 *   <li>作为 GUI/网络/执行器的门面，把样板、频道、运行时的具体逻辑委托给协作者。</li>
 * </ol>
 *
 * <p><b>协作者：</b>{@link MatrixChannelNetwork}（AE 频道节点与框架端口）、
 * {@link MatrixPatternStore}（样板库存与可执行性）、{@link MatrixRuntime}（任务执行）、
 * {@link MatrixCraftingProvider}（对 AE 暴露样板）。</p>
 *
 * <p><b>状态分层：</b>AE2 侧只使用 {@link #isFormed()} 这个“是否成型”布尔状态；
 * 外壳族、监控器等级、能源仓电压、内容方块与过滤器等详细信息保存在
 * {@link MatrixStructureInfo} 中，并以 {@value MatrixStructureInfo#TAG_ROOT} 子标签写入
 * 本方块实体的 NBT。</p>
 */
public class MatrixMonitorBlockEntity extends AEBaseBlockEntity implements MenuProvider {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final String TAG_FORMED = "gtai_formed";
    private static final String TAG_FRAME = "gtai_frame";
    private static final String TAG_HATCHES = "gtai_hatches";
    private static final String TAG_OVERVOLTAGE_HATCH = "gtai_overvoltage_hatch";

    /** 重进世界时结构判定的最大重试次数，避免区块加载顺序造成误判。 */
    private static final int MAX_INITIAL_VALIDATION_RETRIES = 3;

    /** AE2 侧使用的成型状态：只表示结构是否成型，详细信息在 {@link #structureInfo} / NBT 中。 */
    private boolean formed;

    @Nullable
    private MatrixStructureMatch match;
    @Nullable
    private BlockState frameState;
    private List<BlockPos> energyHatches = List.of();

    /** 成型详情快照；结构失效后仍会保留一段时间。 */
    @Nullable
    private MatrixStructureInfo structureInfo;

    /** 延迟清理时间点；-1 表示没有待清理数据。 */
    private long dataClearAt = -1L;

    /** 成型时电压过高但电量为 0 的能源仓；接电后立即爆炸。 */
    @Nullable
    private BlockPos pendingOvervoltageHatch;

    /** 本次数据是否从存档读取，用于进入世界后的首次存储值/实际值校验。 */
    private boolean infoLoadedFromDisk;

    private boolean initialRefreshDone;

    /** 重进世界时区块可能尚未全部加载；先延迟判定，避免把仍然完好的结构误判为失效。 */
    private boolean initialValidationPending;
    private int initialValidationRetries;
    private boolean initialValidationRetryScheduled;

    /** 结构判定因周围区块未加载而推迟时，避免重复排队。 */
    private boolean structureRetryScheduled;

    /** 严格按 gameTime 执行的任务队列；TickTask 在服务端有空闲时间时可能提前执行。 */
    private final TickTaskQueue scheduledTasks = new TickTaskQueue();

    /** AE 连接层：频道节点、框架端口与实际链接数。 */
    private final MatrixChannelNetwork channels = new MatrixChannelNetwork(this);

    /**
     * 从存档/区块恢复时的首次判定不播放声音，避免每次加载世界都响一次。
     * 玩家实际完成结构（方块变化触发判定）时不抑制。
     */
    private boolean suppressFormationSound;

    /** 读档后的首次有效成型不触发爆炸/音效；等结构判定稳定后清除。 */
    private boolean suppressFormationEffects;

    /** 样板库存与可执行性缓存；结构信息或配方表变化时按需重建。 */
    private final MatrixPatternStore patternStore = new MatrixPatternStore(this);

    /** 配方执行器运行时：任务、速度核心占用、并行额度与离线产物缓存。 */
    private final MatrixRuntime runtime = new MatrixRuntime(this);

    /** 暴露给 AE 的样板供应器；只广告可执行样板。 */
    private final MatrixCraftingProvider craftingProvider = new MatrixCraftingProvider(this);

    /** 每次重建样板状态表时递增，供 AE 样板缓存失效。 */
    private int patternStatusVersion;

    /** 已排队一次“让 AE 重读样板”的延迟通知，避免在 AE 回调栈里同步重入。 */
    private boolean craftingUpdateScheduled;

    /**
     * 信息页快照缓存。
     *
     * <p>菜单每 tick 都会读取快照；结构/库存/频道变化时 {@link #setChanged()} 递增版本，
     * 无变化时同一份快照最多复用 10 tick（运行状态本来就按此频率刷新），
     * 避免每 tick 重建列表与映射。</p>
     */
    private int infoRevision;
    @Nullable
    private MatrixInfoView cachedInfoView;
    private int cachedInfoRevision = -1;
    private long cachedInfoTick = Long.MIN_VALUE;

    public MatrixMonitorBlockEntity(BlockPos pos, BlockState state) {
        super(MatrixBlockEntities.MATRIX_MONITOR.get(), pos, state);
    }

    /**
     * 方块实体加入世界时立即登记到监控器索引。
     *
     * <p>不能只依赖 {@link #onReady()}：本方块继承 {@code AEBaseBlock}（而不是 AE 的
     * {@code AEBaseEntityBlock}），AE2 不会自动为它排队 ready 回调。旧实现因此在区块加载后
     * 从未登记，{@code refreshNear} 找不到任何监控器，方块变化（成型、换过滤器）都不会触发重扫。</p>
     */
    @Override
    public void setLevel(net.minecraft.world.level.Level level) {
        super.setLevel(level);
        if (level instanceof ServerLevel) {
            MonitorIndex.add(this);
            channels.requestRevalidate();
            // 补上 AE 的首次 tick 回调（端口重连/初始校验），与 setLevel 登记互补。
            scheduleInit();
        }
    }

    @Override
    public void onReady() {
        super.onReady();
        MonitorIndex.add(this);
        initialRefreshDone = true;
        // 加载后线缆可能先于/后于本监控器加载，强制重新检查一次框架端口与容量
        channels.requestRevalidate();
        if ((formed || structureInfo != null) && !initialValidationPending) {
            initialValidationPending = true;
            initialValidationRetries = 0;
            initialValidationRetryScheduled = false;
        }
        if (formed || structureInfo != null) {
            suppressFormationEffects = true;
        }
        patternStore.invalidate();
        refreshFormed();

        // 结构可能跨越尚未完成加载的区块，下一 tick 再核对一次存储值与实际结构
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.getServer().execute(() -> {
                if (!isRemoved() && level != null) {
                    channels.requestRevalidate();
                    refreshFormed();
                }
            });
        }
    }

    @Override
    public void loadTag(CompoundTag data) {
        super.loadTag(data);

        // 客户端收到的是 getUpdateTag 的同步数据；服务端收到的是存档数据。
        // 两边都先恢复状态；服务端随后重新判定，判定失败会清空全部成型信息。
        readSyncState(data);
        readPersistentState(data);
        readRuntimeData(data);

        if (level == null || level.isClientSide) {
            return;
        }

        if (level instanceof ServerLevel) {
            // 刚读档时相邻区块/框架可能还没加载；只有确实存过成型数据时才延迟判定。
            initialValidationPending = formed || structureInfo != null;
            initialValidationRetries = 0;
            initialValidationRetryScheduled = false;
            suppressFormationSound = true;
            suppressFormationEffects = formed || structureInfo != null;
            try {
                refreshFormed();
            } finally {
                suppressFormationSound = false;
            }
        }
    }

    @Override
    public void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeSyncState(tag);
        writePersistentState(tag);
        writeRuntimeData(tag);
    }

    /**
     * 通知一个位置附近已加载的监控器重新判定。
     *
     * <p>矩阵方块没有方块实体，只能由改动点反查监控器。具体查找交给
     * {@link MonitorIndex}：它按维度保存已加载监控器，避免扫描附近区块里的所有方块实体。</p>
     */
    public static void refreshNear(Level level, BlockPos changed) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int radius = Math.max(1, GtaiConfig.maxSize());
        MonitorIndex.forEachNear(serverLevel, changed, radius, monitor -> monitor.refreshFormed(changed));
    }

    /**
     * 重新执行成型判定，并在成功后把详细信息写入唯一矩阵监控器。
     *
     * <p>入口与监控器解耦：这里只是调用
     * {@link MatrixMultiblocks#findMatchAt(Level, BlockPos)}。
     * 成型/失效时调用预留回调，后续阶段可以在回调里接入交互逻辑。</p>
     *
     * <p>信息收集失败不会推翻成型判定：只要几何/方块校验成功，{@link #isFormed()}
     * 仍为 {@code true}；此时只记录一条警告，不写入详情。</p>
     */
    public boolean refreshFormed() {
        return refreshFormed(null);
    }

    /**
     * 监控器周围一个最大结构范围内的区块是否都已加载。
     *
     * <p>用 {@link ServerLevel#isLoaded(BlockPos)} 只查询、不加载区块。</p>
     */
    private boolean structureChunksLoaded(ServerLevel level) {
        int radius = Math.max(1, GtaiConfig.maxSize());
        int minChunkX = (worldPosition.getX() - radius) >> 4;
        int maxChunkX = (worldPosition.getX() + radius) >> 4;
        int minChunkZ = (worldPosition.getZ() - radius) >> 4;
        int maxChunkZ = (worldPosition.getZ() + radius) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!level.isLoaded(new BlockPos(chunkX << 4, worldPosition.getY(), chunkZ << 4))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** 区块尚未加载时延后重试；同一时间只排一个。 */
    private void scheduleStructureRetry() {
        if (structureRetryScheduled) {
            return;
        }
        structureRetryScheduled = true;
        scheduleTask(20, () -> {
            structureRetryScheduled = false;
            if (!isRemoved()) {
                refreshFormed();
            }
        });
    }

    /**
     * 重新执行成型判定。
     *
     * @param changedPos 触发本次刷新的方块位置；{@code null} 表示强制重扫（读档、延迟重试等）。
     *                   已知位置时，远离当前结构边界的改动可以直接跳过：它不可能与外壳相邻，
     *                   也就不可能改变扫描边界或内部方块。
     */
    public boolean refreshFormed(@Nullable BlockPos changedPos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return formed;
        }

        if (changedPos != null && formed && match != null && !initialValidationPending
                && !match.bounds().isWithinExpanded(changedPos, 1)) {
            return formed;
        }

        // 结构可能跨区块：只要周围有区块未加载，就先不做判定。扫描会触发区块加载，
        // 在玩家离开/关服时会造成“卸载→被扫描拉回→再卸载”的循环。
        if (!structureChunksLoaded(serverLevel)) {
            scheduleStructureRetry();
            return formed;
        }

        boolean wasFormed = formed;
        boolean forceRevalidate = channels.needsRevalidate();
        boolean suppressEffects = suppressFormationEffects;
        MatrixStructureMatch next = MatrixMultiblocks.findMatchAt(serverLevel, worldPosition).orElse(null);

        if (next == null && initialValidationPending) {
            if (initialValidationRetries < MAX_INITIAL_VALIDATION_RETRIES && !initialValidationRetryScheduled) {
                initialValidationRetryScheduled = true;
                initialValidationRetries++;
                scheduleTask(20, () -> {
                    initialValidationRetryScheduled = false;
                    if (!isRemoved()) {
                        refreshFormed();
                    }
                });
                return formed;
            }
            initialValidationPending = false;
        } else if (next != null) {
            initialValidationPending = false;
            initialValidationRetries = 0;
            initialValidationRetryScheduled = false;
        }

        // 只有成型判定成功后才尝试收集详细信息
        MatrixStructureInfo nextInfo = null;
        if (next != null) {
            try {
                nextInfo = MatrixStructureInfo.collect(serverLevel, next);
            } catch (RuntimeException e) {
                // 详情收集属于“成型后的附加信息”，失败不应推翻已经成立的成型判定
                LOGGER.error("Failed to collect matrix structure info at {}", worldPosition, e);
            }
            if (nextInfo == null) {
                LOGGER.warn("No matrix structure info available at {}", worldPosition);
            }
        }

        boolean changed = !Objects.equals(match, next);
        match = next;
        formed = next != null;
        frameState = next == null ? null : next.frameState();
        energyHatches = next == null ? List.of() : next.energyHatches();
        // 只有结构真的变化时才需要重算样板可执行性；相邻方块引起的一次无变化重扫不再触发整表重建
        if (changed) {
            patternStore.invalidate();
        }

        // 接入/断开 AE：频道数 = 1 + 样板供应器等价数量
        if (next != null) {
            dataClearAt = -1L;
            if (changed) {
                // 结构形状/类型发生变化时，旧的延迟恢复任务不再适用于新结构
                channels.onStructureChanged();
            }
            if (!wasFormed) {
                channels.resetReconnect();
            }
            // 进入世界/结构变化后，用实际扫描值校正存档里的旧快照；
            // 若实际扫描失败则保留旧数据，绝不因一次失败清空。
            updateStructureInfo(serverLevel, next, nextInfo);
            updateOvervoltagePending(serverLevel, next, nextInfo);

            MatrixStructureInfo effectiveInfo = nextInfo != null ? nextInfo : structureInfo;
            int required = effectiveInfo == null ? GtaiConfig.channelBase() : effectiveInfo.requiredChannels();
            // 不再因容量不足拒绝接入：按结构需求建好全部频道节点，由 AE 决定实际链接多少。
            channels.update(required);
            channels.syncFrames(next);
            if (changed || forceRevalidate) {
                channels.scheduleLinkedRefresh(20);
            }

            // 成型/重载后，让整个外壳向周围发送方块更新：
            // 已存在的 AE 线缆会重新查询框架端口，避免“先放线缆后建矩阵”或重进世界后频道为 0。
            if (changed || forceRevalidate) {
                channels.scheduleShellNeighborUpdates(next.layout());
                channels.scheduleRecovery();
                // syncFrames 可能在本 tick 内才建立端口连接；只在结构状态变化时再 repath
                channels.repath();
            }

            if (!wasFormed && !suppressFormationSound && !suppressEffects && nextInfo != null) {
                List<BlockPos> explosionTargets = MatrixFormationExplosion.findTargets(serverLevel, next, nextInfo);
                if (!explosionTargets.isEmpty()) {
                    scheduleTask(1, () -> {
                        if (!isRemoved() && level instanceof ServerLevel currentLevel) {
                            MatrixFormationExplosion.destroy(currentLevel, explosionTargets);
                            refreshFormed();
                        }
                    });
                }
            }
        } else {
            // 结构失效只断开 AE 和端口，数据保留到延迟清理时间
            setPendingOvervoltageHatch(null);
            channels.clear();
            scheduleDataClear();
        }

        if (next != null || !initialValidationPending) {
            suppressFormationEffects = false;
        }

        if (changed) {
            if (formed) {
                // 只在“从未成型到成型”时播放；结构类型切换（已经成型）不重复播放
                if (!wasFormed && !suppressFormationSound && !suppressEffects) {
                    serverLevel.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP,
                            SoundSource.PLAYERS, 1.0F, 1.0F);
                }
                onStructureFormed(next.definition());
            } else {
                onStructureInvalid();
            }
            setChanged();
            markForUpdate();
        }
        return formed;
    }


    /**
     * 用实际扫描值校正监控器详情。
     *
     * <p>结构失效时由调用方保留旧数据，本方法不会被调用；结构正常成型但扫描失败时
     * 也直接返回，避免用 {@code null} 覆盖存档数据。</p>
     *
     * <p>正常情况下 {@code match.monitorPos()} 就是当前方块；保留分支是为了让
     * 未来从能源仓等锚点触发判定时也能写到正确的监控器。</p>
     */
    private void updateStructureInfo(ServerLevel level, MatrixStructureMatch match,
            @Nullable MatrixStructureInfo info) {
        if (info == null) {
            return;
        }

        if (infoLoadedFromDisk) {
            if (structureInfo != null && !structureInfo.equals(info)) {
                LOGGER.info("Monitor structure data at {} differed from the saved value; using actual structure values",
                        worldPosition);
            }
            infoLoadedFromDisk = false;
        }

        if (match.monitorPos().equals(worldPosition)) {
            setStructureInfo(info);
            return;
        }

        if (!level.isLoaded(match.monitorPos())) {
            LOGGER.warn("Matrix monitor at {} is not loaded; structure info was not written", match.monitorPos());
            return;
        }
        if (level.getBlockEntity(match.monitorPos()) instanceof MatrixMonitorBlockEntity monitor) {
            monitor.setStructureInfo(info);
        } else {
            LOGGER.warn("Matrix monitor at {} is not loaded; structure info was not written", match.monitorPos());
        }
    }

    /** 结构失效后延迟清理监控器数据；已经排定清理时不重复延后。 */
    private void scheduleDataClear() {
        if (structureInfo == null || !(level instanceof ServerLevel serverLevel)) {
            dataClearAt = -1L;
            return;
        }
        if (dataClearAt < 0L) {
            dataClearAt = serverLevel.getGameTime() + GtaiConfig.monitorDataRetentionTicks();
        }
    }

    /** 真正删除监控器数据；结构重新成型时会取消该清理。 */
    private void clearStoredData() {
        // 样板属于玩家物品：清理前先掉落到监控器位置，避免数据保留期结束后凭空消失
        dropStoredPatterns();
        if (structureInfo != null) {
            setStructureInfo(null);
        }
        // 后续若增加材料缓存等持久数据，也必须在这里一起清理
        dataClearAt = -1L;
        infoLoadedFromDisk = false;
        patternStore.invalidate();
        setPendingOvervoltageHatch(null);
        onStructureDataCleared();
    }

    private void updateOvervoltagePending(ServerLevel serverLevel, MatrixStructureMatch match,
            @Nullable MatrixStructureInfo info) {
        if (info == null) {
            return;
        }
        if (MatrixFormationExplosion.isOvervoltage(match, info)) {
            BlockPos hatch = match.energyHatches().get(0);
            if (MatrixFormationExplosion.storedEnergy(serverLevel, hatch) <= 0L) {
                // 成型时无电：先打标记，后续接电由 checkPendingOvervoltage 处理
                setPendingOvervoltageHatch(hatch);
            }
            // 已有电量时不在这里清除旧标记：重进世界后可能由 checkPendingOvervoltage 引爆
        } else {
            setPendingOvervoltageHatch(null);
        }
    }

    private void setPendingOvervoltageHatch(@Nullable BlockPos pos) {
        BlockPos next = pos == null ? null : pos.immutable();
        if (Objects.equals(pendingOvervoltageHatch, next)) {
            return;
        }
        pendingOvervoltageHatch = next;
        setChanged();
        // 过压标记只影响服务端逻辑，不再触发方块更新包
    }

    /** 成型时因电量为 0 未爆炸的过压能源仓，一旦接电就立即引爆。 */
    private void checkPendingOvervoltage(ServerLevel serverLevel) {
        if (pendingOvervoltageHatch == null || !formed || match == null) {
            return;
        }
        BlockPos hatchPos = pendingOvervoltageHatch;
        if (!serverLevel.isLoaded(hatchPos)) {
            return;
        }
        if (!MatrixEnergyHatch.isEnergyHatch(serverLevel.getBlockState(hatchPos))) {
            setPendingOvervoltageHatch(null);
            return;
        }
        if (!match.energyHatches().contains(hatchPos)) {
            setPendingOvervoltageHatch(null);
            return;
        }
        if (MatrixFormationExplosion.storedEnergy(serverLevel, hatchPos) <= 0L) {
            return;
        }
        setPendingOvervoltageHatch(null);
        MatrixFormationExplosion.destroy(serverLevel, List.of(hatchPos));
        refreshFormed();
    }

    void scheduleTask(int delay, Runnable action) {
        if (level instanceof ServerLevel serverLevel) {
            scheduledTasks.schedule(serverLevel.getGameTime(), delay, action);
        }
    }

    /** 服务端 tick：执行延迟清理。由 {@code MatrixMonitorBlock} 的 ticker 调用。 */
    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        scheduledTasks.runDue(serverLevel.getGameTime());
        // 结构/样板/配方表变化后重建可执行性；未变化时只是一次引用比较。
        ensurePatternStatuses();
        // 推进配方任务、能量与离线产物缓存
        runtime.tick(serverLevel);
        // 每秒兜底刷新一次实际链接数：频道被其他机器抢占、路径重算等未必每次都触发节点回调。
        if (formed && serverLevel.getGameTime() % 20L == 0L) {
            channels.refreshLinkedChannels();
        }
        checkPendingOvervoltage(serverLevel);
        if (!initialRefreshDone) {
            initialRefreshDone = true;
            // 有些加载路径不会调用 onReady；保证进入世界后下一 tick 主动成型一次
            scheduleTask(1, () -> {
                if (!isRemoved()) {
                    refreshFormed();
                }
            });
        }
        if (dataClearAt >= 0L && serverLevel.getGameTime() >= dataClearAt) {
            dataClearAt = -1L;
            if (!formed) {
                clearStoredData();
            }
        }
    }

    private void setStructureInfo(@Nullable MatrixStructureInfo info) {
        if (Objects.equals(structureInfo, info)) {
            return;
        }
        structureInfo = info;
        patternStore.invalidate();
        setChanged();
        // 结构详情只保存在存档中，客户端渲染不依赖它；后续 GUI 应使用菜单数据同步
    }


    /** 当前结构要求的频道数；未成型时为 0。 */
    public int requiredChannels() {
        return channels.requiredChannels();
    }

    /** 当前 AE 实际分配给矩阵的频道数。 */
    public int linkedChannels() {
        return channels.linkedChannels();
    }

    /** 样板可执行性版本号；变化时 AE 样板缓存需要重建。 */
    public int patternStatusVersion() {
        return patternStatusVersion;
    }

    /** 第一个已入网的频道节点的网格；没有可用节点时返回 {@code null}。 */
    @Nullable
    public IGrid getActiveGrid() {
        return channels.activeGrid();
    }

    /** 配方执行器运行时。 */
    public MatrixRuntime runtime() {
        return runtime;
    }

    /** 当前已创建的频道节点数量；正常情况下等于 {@link #requiredChannels()}。 */
    public int channelNodeCount() {
        return channels.nodeCount();
    }

    /** 当前已接入的框架端口数量，用于界面/运行状态判断。 */
    public int framePortCount() {
        return channels.portCount();
    }

    /**
     * AE 侧是否已经真正接入并可用：结构成型、至少一个框架端口已接入，
     * 且需要频道时 AE 已经分配到频道。
     *
     * <p>框架端口为 0 表示没有任何线缆/总线真正接到矩阵上，此时即使历史上残留了
     * 频道计数也必须视为“未接入”，否则界面会错误显示绿色状态。</p>
     *
     * <p>配方运行逻辑应以此为启动条件；刚重进世界时 {@link #isFormed()} 可能已经为 true，
     * 但端口/路径还未恢复，不能立刻开始发配方。</p>
     */
    public boolean isAeNetworkOperational() {
        return channels.isOperational();
    }

    /** 重进世界后的初次结构判定是否仍在重试。 */
    public boolean isStructureValidationPending() {
        return initialValidationPending;
    }

    /** 当前是否成型。这是 AE2 侧唯一使用的多方块状态。 */
    public boolean isFormed() {
        return formed;
    }

    // ------------------------------------------------------------------
    // 框架端口回调（由 MatrixFrameBlockEntity 调用）
    // ------------------------------------------------------------------

    void attachFramePort(MatrixFrameBlockEntity frame, IGridNode port) {
        channels.attachFramePort(frame, port);
    }

    void detachFramePort(IGridNode port) {
        channels.detachFramePort(port);
    }

    void onFramePortConnectionChanged() {
        channels.onFramePortConnectionChanged();
    }

    void requestChannelRecheck() {
        channels.requestChannelRecheck();
    }

    /** 供频道层/运行时使用的服务端世界；客户端或已卸载时返回 {@code null}。 */
    @Nullable
    ServerLevel serverLevel() {
        return level instanceof ServerLevel serverLevel ? serverLevel : null;
    }

    /** 频道节点 0 挂载的样板供应器。 */
    MatrixCraftingProvider craftingProvider() {
        return craftingProvider;
    }

    /**
     * 当前成型详情快照；结构失效后仍会保留到延迟清理时间，因此可能不为 {@code null}。
     *
     * <p>这是服务端交互逻辑（样板槽、并行数、速度、能量等）的只读入口。
     * 结构详情不进入 {@link #getUpdateTag()}；客户端需要展示时应通过菜单数据同步，
     * 不要假设这里在客户端也有值。</p>
     */
    @Nullable
    public MatrixStructureInfo structureInfo() {
        return structureInfo;
    }


    /**
     * 从结构中的任意矩阵方块定位到唯一监控器。
     *
     * <p>框架与玻璃都可能被右击；玻璃没有方块实体，因此统一从成型判定结果里取
     * {@code monitorPos}，再回读监控器方块实体。只有结构已成型时才返回。</p>
     */
    @Nullable
    public static MatrixMonitorBlockEntity findFromStructure(Level level, BlockPos pos) {
        return MatrixMultiblocks.findMatchAt(level, pos)
                .filter(match -> level.isLoaded(match.monitorPos()))
                .map(match -> level.getBlockEntity(match.monitorPos()))
                .filter(MatrixMonitorBlockEntity.class::isInstance)
                .map(MatrixMonitorBlockEntity.class::cast)
                .filter(MatrixMonitorBlockEntity::isFormed)
                .orElse(null);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.gtai.matrix");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new MatrixMenu(containerId, playerInventory, this);
    }

    /**
     * 当前矩阵族；服务端优先使用成型详情，其次使用结构定义。
     *
     * <p>客户端不接收成型详情，因此这里在客户端通常返回 {@code null}；GUI 的族限制
     * 使用菜单数据槽同步的族值，不依赖本方法。</p>
     */
    @Nullable
    public MatrixFamily matrixFamily() {
        if (structureInfo != null) {
            return structureInfo.shellType();
        }
        return match == null ? null : match.definition().family();
    }

    /**
     * 当前实际可用的样板供应器核心数（供后续配方执行器/状态展示使用）。
     *
     * <p>由 AE 实际分配到的频道数反推：
     * {@code max(0, linkedChannels - channels.base) / channels.perPatternProviderCore}。
     * 超出实际链接数的核心视为被过载，不计入可用核心；结果不会超过结构里真实的
     * 等价核心数。</p>
     *
     * <p>注意：样板 GUI 的存储容量按结构中“已存储的等价样板供应器数量”计算，
     * 不随频道链接数缩减；频道不足只影响后续运行/状态，不会让已有样板槽消失。</p>
     */
    public int effectivePatternProviderCount() {
        MatrixStructureInfo info = structureInfo;
        if (!formed || info == null) {
            return 0;
        }
        int structureProviders = info.patternProviderCount();
        int perProvider = GtaiConfig.channelPerPatternProvider();
        int base = GtaiConfig.channelBase();
        int linked = channels.linkedChannels();
        if (perProvider <= 0) {
            // 核心不占频道时，只要基础频道链接成功就全部可用。
            return linked >= base ? structureProviders : 0;
        }
        int providerChannels = Math.max(0, linked - base);
        return Math.min(structureProviders, providerChannels / perProvider);
    }

    /**
     * 构造信息 GUI 使用的只读快照。
     *
     * <p>结构详情不进入方块更新包，信息页所需的全部数据由菜单打开包与
     * {@code MatrixInfoPacket} 走网络同步；客户端不需要也不应该读取本方块实体。</p>
     *
     * <p>其中“可用样板容量”按实际链接频道折算，不包含被过载的样板供应器；
     * 样板页使用的 {@link #patternCapacity()} 仍是结构总容量，两者含义不同。</p>
     */
    public MatrixInfoView createInfoView() {
        ServerLevel serverLevel = serverLevel();
        if (serverLevel == null) {
            return buildInfoView();
        }
        long now = serverLevel.getGameTime();
        if (cachedInfoView != null && cachedInfoRevision == infoRevision && now - cachedInfoTick < 10L) {
            return cachedInfoView;
        }
        cachedInfoView = buildInfoView();
        cachedInfoRevision = infoRevision;
        cachedInfoTick = now;
        return cachedInfoView;
    }

    private MatrixInfoView buildInfoView() {
        ensurePatternStatuses();
        MatrixStructureInfo info = structureInfo;
        if (info == null) {
            return MatrixInfoView.empty(matrixFamily());
        }
        // GUI 每 tick 都会构造快照：这里重新按实际活跃频道统计，断电/断线能立即反映到界面，
        // 而不是等待 serverTick 的 20 tick 周期兜底刷新。
        channels.refreshLinkedChannels();
        // 与“样板过载”判定保持同一口径：AE 链路还没就绪时不算过载，避免界面整片红灯
        boolean overloadJudged = channels.isOperational();
        int availableProviders = overloadJudged ? effectivePatternProviderCount() : info.patternProviderCount();
        int availableCapacity = overloadJudged ? availablePatternCapacity() : patternCapacity();

        Map<Integer, MatrixPatternIssue> blockedPatterns = patternStore.blocked();

        return new MatrixInfoView(
                info.monitorExtended(),
                info.shellType(),
                info.patternProviderCount(),
                availableProviders,
                availableCapacity,
                usedPatternCount(),
                isAeNetworkOperational(),
                linkedChannels(),
                requiredChannels(),
                channelNodeCount(),
                framePortCount(),
                info.speedCores(),
                info.processingCores(),
                info.transformers(),
                info.cleanroom(),
                info.cleanroomUsable(),
                info.filterType(),
                info.filterCount(),
                blockedPatterns,
                runtime.createView());
    }

    /**
     * 样板总容量：{@code 每份等价样板供应器的槽数 × 结构中已存储的等价样板供应器数量}。
     *
     * <p>这是存储容量定义，与 AE 当前是否链接到足够频道无关；频道不足不会缩减样板槽，
     * 只影响“能给 AE 暴露多少槽”（见 {@link #availablePatternCapacity()}）。</p>
     */
    public int patternCapacity() {
        MatrixStructureInfo info = structureInfo;
        if (!formed || info == null) {
            return 0;
        }
        long capacity = (long) info.patternProviderCount() * GtaiConfig.patternSlotsPerProvider();
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, capacity));
    }

    /**
     * 当前可以对 AE 暴露的样板槽上限：{@code 可用等价样板供应器数量 × 每核心槽数}。
     *
     * <p>频道不足时，超出可用容量的样板槽不再暴露给 AE（因此无法下单），但样板仍保存在
     * 库存里、不会丢失；频道恢复后可用数量回升，样板会自动重新暴露。这样“频道不足”
     * 就真正体现为产能下降，而不是只改一行界面文字。</p>
     */
    public int availablePatternCapacity() {
        long capacity = (long) effectivePatternProviderCount() * GtaiConfig.patternSlotsPerProvider();
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, capacity));
    }

    /**
     * 从哪个绝对槽位开始算“被频道过载”。
     *
     * <p>只有 AE 链路真正建立后才判定过载：重进世界、重接线或频道路径重算时
     * {@code linkedChannels} 会短暂为 0，若此时直接按可用容量计算，会把整个矩阵判成
     * 全部过载（样板页整片标红且无法下单）。链路未就绪时返回结构总容量，即“不判定过载”；
     * 此时 AE 本来也无法下单，等频道恢复后下一次 {@code ensure} 会重新判定。</p>
     */
    int patternOverloadBoundary() {
        return channels.isOperational() ? availablePatternCapacity() : patternCapacity();
    }

    /**
     * 读取绝对槽位上的样板；没有时返回 {@link ItemStack#EMPTY}。
     *
     * <p>这是 GUI 与调试读取用的底层访问器。AE 侧不要用它枚举库存——请使用
     * {@link #executablePatternSlots()}，否则会把不可执行的样板暴露给 AE。</p>
     */
    public ItemStack getPatternStack(int index) {
        return patternStore.get(index);
    }

    /**
     * 写入绝对槽位的样板。
     *
     * <p>这是底层存储，不校验容量/族；槽位交互与网络包在写入前分别通过
     * {@link #mayPlacePattern(int, ItemStack)} 校验。样板固定只保存 1 个。</p>
     */
    public void setPatternStack(int index, ItemStack stack) {
        patternStore.set(index, stack);
    }

    /** 该绝对槽位当前是否允许放入这份样板。 */
    public boolean mayPlacePattern(int index, ItemStack stack) {
        if (index < 0 || index >= patternCapacity()) {
            return false;
        }
        MatrixFamily family = matrixFamily();
        return family != null && MatrixPatternRules.accepts(family, stack);
    }

    /** 当前库存中的样板条目数（包含容量缩小后暂时隐藏的条目）。 */
    public int usedPatternCount() {
        return patternStore.count();
    }

    /**
     * 按需重建样板可执行性表，并在状态变化后让 AE 的样板缓存失效。
     *
     * <p>触发条件：样板槽变化、结构信息变化、数据包重载（配方表实例变化）。
     * 具体重建策略（整表/单槽增量）在 {@link MatrixPatternStore} 内。</p>
     */
    private void ensurePatternStatuses() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!patternStore.ensure(serverLevel, formed, structureInfo, patternCapacity(), patternOverloadBoundary())) {
            return;
        }
        // 必须在状态表填完之后再通知，否则 AE 可能在重建中途同步回调
        // getAvailablePatterns()，把空表缓存到新版本号上。
        patternStatusVersion++;
        craftingProvider.invalidate();
        requestCraftingUpdateDeferred();
        // 可执行性变化会影响信息页的“不可执行样板”列表
        infoRevision++;
    }

    /**
     * 延后到下一 tick 再让 AE 重读样板列表。
     *
     * <p>{@code ICraftingProvider#requestUpdate} 可能同步回调本矩阵的
     * {@code getAvailablePatterns()}。而本方法通常在“正在构建状态表”或“AE 正在查询样板”
     * 的调用栈里触发，同步通知会造成重入；延后一 tick 还能把同一 tick 内的多次变化
     * 合并成一次刷新。</p>
     */
    void requestCraftingUpdateDeferred() {
        if (craftingUpdateScheduled || !(level instanceof ServerLevel)) {
            return;
        }
        craftingUpdateScheduled = true;
        scheduleTask(1, () -> {
            craftingUpdateScheduled = false;
            if (!isRemoved()) {
                channels.requestCraftingUpdate();
            }
        });
    }

    /**
     * 当前可以对 AE 暴露的样板槽位。
     *
     * <p>这是 AE 暴露白名单的唯一入口：任何读取矩阵样板的 AE 侧代码都应使用它，
     * 而不是直接遍历库存，否则会把不可执行的样板暴露给 AE。</p>
     *
     * <p>被频道过载的槽位由 {@link MatrixPatternStore} 标记为
     * {@link MatrixPatternStatus#OVERLOADED}，因此这里只按结构总容量过滤，
     * 过载的“部分”不会连带影响其它样板。</p>
     */
    public List<Integer> executablePatternSlots() {
        ensurePatternStatuses();
        return patternStore.executableSlots(patternCapacity());
    }

    /**
     * 把库存中的全部样板掉落到监控器位置并清空库存。
     *
     * <p>监控器被破坏或结构数据保留期结束时调用，避免样板随方块实体消失而丢失。</p>
     */
    public void dropStoredPatterns() {
        if (level instanceof ServerLevel serverLevel) {
            patternStore.drop(serverLevel, worldPosition);
        }
    }

    /** 本次结构实际使用的框架方块状态；仅成型时有值。 */
    @Nullable
    public BlockState frameState() {
        return frameState;
    }

    /** 能源仓位置（通常只有一个）；仅成型时有值。 */
    public List<BlockPos> energyHatches() {
        return energyHatches;
    }

    @Override
    public void setRemoved() {
        MonitorIndex.remove(this);
        onStructureUnloaded();
        resetTransientState();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        MonitorIndex.remove(this);
        onStructureUnloaded();
        resetTransientState();
        super.onChunkUnloaded();
    }

    /** 方块实体移除/区块卸载时的统一收尾：断开 AE 连接并丢弃未执行的延迟任务。 */
    private void resetTransientState() {
        suppressFormationEffects = false;
        channels.clear();
        scheduledTasks.clear();
        initialRefreshDone = false;
        initialValidationPending = false;
        initialValidationRetryScheduled = false;
        structureRetryScheduled = false;
        dataClearAt = -1L;
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(Math.max(1, GtaiConfig.maxSize()));
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        // 客户端只需要渲染信息；结构详情与过压标记不进入方块更新包，避免同步体积
        // 随结构内容增长（后续样板库存/运行状态也应走菜单数据同步，而不是这里）。
        writeSyncState(tag);
        return tag;
    }

    /**
     * 写入客户端同步需要的状态：是否成型、框架外观、能源仓位置。
     *
     * <p>存档与同步共用这些键；但结构详情、过压标记等只走 {@link #saveAdditional}。</p>
     */
    private void writeSyncState(CompoundTag tag) {
        tag.putBoolean(TAG_FORMED, formed);

        if (frameState != null) {
            ResourceLocation frameId = ForgeRegistries.BLOCKS.getKey(frameState.getBlock());
            if (frameId != null) {
                tag.putString(TAG_FRAME, frameId.toString());
            } else {
                tag.remove(TAG_FRAME);
            }
        } else {
            tag.remove(TAG_FRAME);
        }

        ListTag hatches = new ListTag();
        for (BlockPos pos : energyHatches) {
            CompoundTag entry = new CompoundTag();
            entry.putInt("x", pos.getX());
            entry.putInt("y", pos.getY());
            entry.putInt("z", pos.getZ());
            hatches.add(entry);
        }
        tag.put(TAG_HATCHES, hatches);
    }

    /** 写入只应存在于存档中的持久状态：结构详情与待引爆的过压能源仓。 */
    private void writePersistentState(CompoundTag tag) {
        if (pendingOvervoltageHatch != null) {
            tag.putLong(TAG_OVERVOLTAGE_HATCH, pendingOvervoltageHatch.asLong());
        } else {
            tag.remove(TAG_OVERVOLTAGE_HATCH);
        }

        if (structureInfo != null) {
            // 结构失效期间也保留数据，避免退出/重进时吞掉材料或缓存
            tag.put(MatrixStructureInfo.TAG_ROOT, structureInfo.save());
        } else {
            tag.remove(MatrixStructureInfo.TAG_ROOT);
        }

        patternStore.save(tag);
    }

    /** 从存档或客户端同步 NBT 恢复渲染状态；不触发成型判定。 */
    private void readSyncState(CompoundTag data) {
        formed = data.getBoolean(TAG_FORMED);
        frameState = null;
        if (data.contains(TAG_FRAME, Tag.TAG_STRING)) {
            ResourceLocation frameId = ResourceLocation.tryParse(data.getString(TAG_FRAME));
            Block block = frameId == null ? null : ForgeRegistries.BLOCKS.getValue(frameId);
            if (block != null) {
                frameState = block.defaultBlockState();
            }
        }

        List<BlockPos> hatches = new ArrayList<>();
        ListTag list = data.getList(TAG_HATCHES, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            hatches.add(new BlockPos(entry.getInt("x"), entry.getInt("y"), entry.getInt("z")));
        }
        energyHatches = List.copyOf(hatches);
    }

    /**
     * 从存档恢复持久状态；客户端同步包里没有这些键，因此客户端会得到空值。
     * 结构失效期间数据仍然保留，真正的清理由 {@link #clearStoredData()} 负责。
     */
    private void readPersistentState(CompoundTag data) {
        boolean clientSide = level != null && level.isClientSide;

        structureInfo = null;
        infoLoadedFromDisk = false;
        if (!clientSide) {
            if (data.contains(MatrixStructureInfo.TAG_ROOT, Tag.TAG_COMPOUND)) {
                structureInfo = MatrixStructureInfo.load(data.getCompound(MatrixStructureInfo.TAG_ROOT));
                infoLoadedFromDisk = structureInfo != null;
            }
            pendingOvervoltageHatch = data.contains(TAG_OVERVOLTAGE_HATCH, Tag.TAG_LONG)
                    ? BlockPos.of(data.getLong(TAG_OVERVOLTAGE_HATCH))
                    : null;
        } else {
            // 客户端同步包不包含持久数据；结构详情在客户端保持为空，过压标记也没有意义
            pendingOvervoltageHatch = null;
        }

        // 客户端同步包没有库存键，patternStore 只在键存在时重建镜像。
        patternStore.load(data);
    }

    @Override
    public void setChanged() {
        super.setChanged();
        // 任何需要存档的状态变化都可能影响信息页；让快照缓存失效
        infoRevision++;
    }

    /**
     * 只让信息页/网络快照失效，不把区块标记为已修改。
     *
     * <p>频道链接数这类瞬态状态并不写入 NBT；对它调用 {@link #setChanged()} 会让区块在下次
     * 自动存档时重新执行 {@link #saveAdditional(CompoundTag)}，把全部样板
     * （{@code gtai_patterns}）重新序列化一遍，属于纯浪费。</p>
     */
    void markInfoDirty() {
        infoRevision++;
    }

    /**
     * 预留：结构成型后的逻辑入口。
     *
     * <p>后续阶段可在这里建立任务队列、监控器界面等；该回调在重进世界恢复结构时也会触发，
     * 因此实现必须可重复调用，并且不要在 AE 网络尚未就绪时开始发配方——先用
     * {@link #isAeNetworkOperational()} 和 {@link #isStructureValidationPending()} 判断。</p>
     */
    protected void onStructureFormed(MatrixMultiblockDefinition definition) {
        runtime.onStructureFormed();
    }

    /**
     * 预留：结构失效后的逻辑入口。
     *
     * <p>此时 AE 连接已断开，但监控器数据仍在保留期内；后续实现应在这里暂停/中止
     * 运行时任务，不要清空样板槽、材料缓存等持久数据，清理统一走
     * {@link #clearStoredData()}。</p>
     */
    protected void onStructureInvalid() {
        runtime.onStructureInvalid();
    }

    /**
     * 预留：延迟保留期结束、监控器持久数据真正被删除时调用。
     *
     * <p>后续实现的配方槽、缓存、进度、任务 ID 等必须在这里一并清空，否则重新成型后
     * 会读到已经失效的旧运行状态。</p>
     */
    protected void onStructureDataCleared() {
        runtime.onDataCleared();
    }

    /**
     * 预留：监控器所在区块卸载/方块实体移除时调用。
     *
     * <p>运行时任务应在这里暂停并停止访问世界；可持久化的运行状态仍应写入 NBT，
     * 等重进后由 {@link #onStructureFormed(MatrixMultiblockDefinition)} 重新启动。</p>
     */
    protected void onStructureUnloaded() {
        runtime.onUnloaded();
    }

    /**
     * 预留：把配方运行状态写入存档 NBT。
     *
     * <p>只会在 {@link #saveAdditional(CompoundTag)} 中调用，不会进入客户端同步包；
     * 配方槽、进度、缓存引用等需要跨重进保留的数据应写在这里。</p>
     */
    protected void writeRuntimeData(CompoundTag tag) {
        runtime.save(tag);
    }

    /**
     * 预留：从存档 NBT 恢复配方运行状态。
     *
     * <p>在服务端和客户端加载方块实体时调用；实现必须能处理旧版本/缺失标签，
     * 并在随后的 {@link #onStructureFormed(MatrixMultiblockDefinition)} 中校验结构是否仍匹配。</p>
     */
    protected void readRuntimeData(CompoundTag tag) {
        runtime.load(tag);
    }
}
