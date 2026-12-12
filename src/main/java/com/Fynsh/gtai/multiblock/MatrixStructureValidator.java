package com.Fynsh.gtai.multiblock;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.Fynsh.gtai.block.MatrixBlock;
import com.Fynsh.gtai.block.MatrixBlockKind;
import com.Fynsh.gtai.block.MatrixBlockRole;
import com.Fynsh.gtai.block.MatrixFamily;

/**
 * 矩阵多方块成型判定。
 *
 * <p>判定本身不修改世界、不建立任务/网络/GUI。结构必须</p>
 * <ul>
 *   <li>是轴对齐实心长方体，尺寸含外壳，边长在配置的 3..16 内；</li>
 *   <li>外壳只含框架、玻璃、能源仓、过滤器；顶点只能是框架；棱只能是框架或能源仓；</li>
 *   <li>恰好一个能源仓，且电压等级至少为 HV；</li>
 *   <li>外壳框架必须同族；玻璃只表达外观（普通/超净），不参与族与等级判定；</li>
 *   <li>内部无空气/其它方块，恰好一个监控器，最多一个超净间；</li>
 *   <li>监控器只提供等级、不带族；样板供应器与速度核心不带族，任何族都可使用；
 *       处理核心按映射匹配外壳族。</li>
 * </ul>
 */
public final class MatrixStructureValidator {

    private MatrixStructureValidator() {
    }

    /**
     * 执行完整判定；成功时返回结构边界、框架外观、能源仓位置与唯一监控器位置，失败返回 {@code null}。
     */
    @Nullable
    public static MatrixStructureMatch match(MatrixMultiblockDefinition definition, Level level,
            MatrixStructureBounds bounds) {
        final int minSize = definition.minSize();
        final int maxSize = definition.maxSize();

        if (bounds.sizeX() < minSize || bounds.sizeY() < minSize || bounds.sizeZ() < minSize) {
            return null;
        }
        if (bounds.sizeX() > maxSize || bounds.sizeY() > maxSize || bounds.sizeZ() > maxSize) {
            return null;
        }

        Tracker tracker = new Tracker(definition, bounds, level);
        // 复用同一个可变坐标，避免为每个格子分配 BlockPos
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        // 区块是否加载只取决于 (x, z)：逐格调用 isLoaded 在 16³ 结构上就是 4096 次查询，
        // 这里按区块缓存，一次扫描最多只剩数十次查询。
        final ServerLevel serverLevel = level instanceof ServerLevel server ? server : null;
        int cachedChunkX = Integer.MIN_VALUE;
        int cachedChunkZ = Integer.MIN_VALUE;
        boolean cachedChunkLoaded = true;

        for (int x = bounds.min().getX(); x <= bounds.max().getX(); x++) {
            for (int y = bounds.min().getY(); y <= bounds.max().getY(); y++) {
                for (int z = bounds.min().getZ(); z <= bounds.max().getZ(); z++) {
                    BlockPos pos = cursor.set(x, y, z);
                    // 未加载区块一律视为不匹配，绝不通过读方块触发区块加载
                    if (serverLevel != null) {
                        int chunkX = x >> 4;
                        int chunkZ = z >> 4;
                        if (chunkX != cachedChunkX || chunkZ != cachedChunkZ) {
                            cachedChunkX = chunkX;
                            cachedChunkZ = chunkZ;
                            cachedChunkLoaded = serverLevel.isLoaded(pos);
                        }
                        if (!cachedChunkLoaded) {
                            return null;
                        }
                    }
                    BlockState state = level.getBlockState(pos);

                    boolean energyHatch = MatrixEnergyHatch.isEnergyHatch(state);
                    MatrixBlockKind kind = state.getBlock() instanceof MatrixBlock block ? block.kind() : null;

                    MatrixStructureBounds.ShellPart part = bounds.shellPart(pos);
                    boolean accepted = switch (part) {
                        case VERTEX -> tracker.shellVertex(kind, energyHatch);
                        case EDGE -> tracker.shellEdge(kind, energyHatch);
                        case FACE -> tracker.shellFace(kind, energyHatch);
                        case INTERIOR -> tracker.interior(pos, kind, energyHatch);
                    };

                    if (!accepted) {
                        return null;
                    }


                    if (kind != null && kind.role() == MatrixBlockRole.FRAME) {
                        tracker.recordFrame(state);
                    }
                    tracker.recordPlacement(pos, part, kind, energyHatch);
                }
            }
        }

        return tracker.finish();
    }

    /** 一次扫描的可变状态；避免为每个格子创建对象。 */
    private static final class Tracker {

        private final MatrixMultiblockDefinition definition;
        private final MatrixStructureBounds bounds;
        private final Level level;
        private MatrixFamily frameFamily;
        private BlockState frameState;
        private final List<BlockPos> energyHatches = new ArrayList<>();
        private final List<BlockPos> shellPositions = new ArrayList<>();
        private final EnumMap<MatrixBlockRole, List<BlockPos>> rolePositions = new EnumMap<>(MatrixBlockRole.class);
        private BlockPos monitorPos;
        private int monitors;
        private int cleanrooms;

        private Tracker(MatrixMultiblockDefinition definition, MatrixStructureBounds bounds, Level level) {
            this.definition = definition;
            this.bounds = bounds;
            this.level = level;
        }

        private boolean shellVertex(MatrixBlockKind kind, boolean energyHatch) {
            // 8 个顶点只允许矩阵框架，能源仓/玻璃/过滤器都不行
            return !energyHatch && kind != null && kind.role() == MatrixBlockRole.FRAME && acceptFrame(kind);
        }

        private boolean shellEdge(MatrixBlockKind kind, boolean energyHatch) {
            // 棱的非顶点段只允许框架或能源仓；过滤器/玻璃不可
            if (energyHatch) {
                return true;
            }
            return kind != null && kind.role() == MatrixBlockRole.FRAME && acceptFrame(kind);
        }

        private boolean shellFace(MatrixBlockKind kind, boolean energyHatch) {
            // 普通表面允许框架、玻璃、能源仓、过滤器
            if (energyHatch) {
                return true;
            }
            if (kind == null) {
                return false;
            }
            return switch (kind.role()) {
                case FRAME -> acceptFrame(kind);
                case GLASS -> acceptGlass(kind);
                case FILTER, STERILE_FILTER -> true;
                default -> false;
            };
        }

        private boolean interior(BlockPos pos, MatrixBlockKind kind, boolean energyHatch) {
            // 内部不得为空气/其它方块，也不允许能源仓或任何外壳方块
            if (energyHatch || kind == null) {
                return false;
            }
            return switch (kind.role()) {
                case EMPTY_CORE -> true;
                // 样板供应器与速度核心已去族，任何族的外壳都能使用
                case PATTERN_CORE, SPEED_CORE -> true;
                case PROCESSING_CORE -> kind.process() != null && definition.acceptsProcess(kind.process());
                case MONITOR -> {
                    // 监控器不带族：族由外壳决定，监控器只提供等级，任何族的成型结构都能使用。
                    monitors++;
                    // 结构只允许一个监控器；这里记录位置供成型信息写入使用
                    monitorPos = pos.immutable();
                    yield true;
                }
                case TRANSFORMER, ACTIVE_TRANSFORMER -> true;
                case CLEANROOM -> {
                    cleanrooms++;
                    yield true;
                }
                default -> false;
            };
        }

        private boolean acceptFrame(MatrixBlockKind kind) {
            if (kind.family() == null) {
                return false;
            }
            if (frameFamily == null) {
                frameFamily = kind.family();
                return true;
            }
            return frameFamily == kind.family();
        }

        /** 玻璃只表达外观（普通/超净），没有族与等级需要匹配。 */
        private boolean acceptGlass(MatrixBlockKind kind) {
            return kind.level() == null;
        }

        private void recordFrame(BlockState state) {
            if (frameState == null) {
                frameState = state;
            }
        }

        private void recordEnergyHatch(BlockPos pos) {
            energyHatches.add(pos.immutable());
        }

        /**
         * 记录本次判定已经接受的位置。
         *
         * <p>验证循环本来就要访问每一个格子，这个方法是唯一一处“顺手建索引”的地方：
         * 外壳位置用于后续邻居更新，角色位置用于信息收集、爆炸检查和框架绑定。
         * 这样后续逻辑不再需要重新做整结构扫描。</p>
         */
        private void recordPlacement(BlockPos pos, MatrixStructureBounds.ShellPart part,
                @Nullable MatrixBlockKind kind, boolean energyHatch) {
            BlockPos immutable = pos.immutable();
            if (part != MatrixStructureBounds.ShellPart.INTERIOR) {
                shellPositions.add(immutable);
            }
            if (kind != null) {
                rolePositions.computeIfAbsent(kind.role(), ignored -> new ArrayList<>()).add(immutable);
            }
            if (energyHatch) {
                recordEnergyHatch(pos);
            }
        }

        @Nullable
        private MatrixStructureMatch finish() {
            if (energyHatches.size() != 1 || monitors != 1 || monitorPos == null || cleanrooms > 1) {
                return null;
            }
            // 硬性最低电压门槛：LV/MV 能源仓不允许矩阵成型
            int hatchTier = MatrixEnergyHatch.voltageTier(level.getBlockState(energyHatches.get(0)));
            if (hatchTier < MatrixVoltageTier.HV) {
                return null;
            }
            if (frameFamily == null || frameState == null) {
                return null;
            }
            // 结构类型由框架决定，必须与注册的定义一致
            if (definition.family() != frameFamily) {
                return null;
            }
            MatrixStructureLayout layout = new MatrixStructureLayout(bounds, rolePositions, shellPositions,
                    energyHatches);
            return new MatrixStructureMatch(definition, bounds, frameState, energyHatches, monitorPos, layout);
        }
    }
}
