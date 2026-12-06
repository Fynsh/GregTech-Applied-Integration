package com.Fynsh.gtai.blockentity;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.Fynsh.gtai.GTAIMod;

/**
 * 当前维度已加载监控器的索引。
 *
 * <p>矩阵方块没有方块实体，放置/移除时只能“通知附近的监控器重新判定”。旧实现扫描改动点
 * 周围 3×3 区块的<b>所有</b>方块实体再逐个过滤，结构越密、区块里机器越多越慢；这里改为
 * 只遍历当前维度已加载的监控器（通常个位数），距离过滤仍然保留。</p>
 *
 * <p>监控器在 {@code onReady} 注册、在区块卸载/移除时注销；维度卸载时整表清空，避免
 * 切换世界后残留。</p>
 */
@Mod.EventBusSubscriber(modid = GTAIMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MonitorIndex {

    /** 维度 -> 已加载监控器；只在服务端线程访问。 */
    private static final Map<ServerLevel, Set<MatrixMonitorBlockEntity>> BY_LEVEL = new WeakHashMap<>();

    private MonitorIndex() {
    }

    static void add(MatrixMonitorBlockEntity monitor) {
        ServerLevel level = monitor.serverLevel();
        if (level != null) {
            BY_LEVEL.computeIfAbsent(level, ignored -> new HashSet<>()).add(monitor);
        }
    }

    static void remove(MatrixMonitorBlockEntity monitor) {
        ServerLevel level = monitor.serverLevel();
        if (level == null) {
            return;
        }
        Set<MatrixMonitorBlockEntity> monitors = BY_LEVEL.get(level);
        if (monitors == null) {
            return;
        }
        monitors.remove(monitor);
        if (monitors.isEmpty()) {
            BY_LEVEL.remove(level);
        }
    }

    /**
     * 遍历与给定位置相距不超过 {@code radius}（各轴分别比较）的已加载监控器。
     *
     * <p>遍历前复制一份集合，避免回调里成型判定又触发增删导致并发修改；已被移除的监控器
     * 在遍历时顺手清理。</p>
     */
    static void forEachNear(ServerLevel level, BlockPos pos, int radius, Consumer<MatrixMonitorBlockEntity> action) {
        Set<MatrixMonitorBlockEntity> monitors = BY_LEVEL.get(level);
        if (monitors == null || monitors.isEmpty()) {
            return;
        }
        for (MatrixMonitorBlockEntity monitor : List.copyOf(monitors)) {
            if (monitor.isRemoved()) {
                monitors.remove(monitor);
                continue;
            }
            BlockPos at = monitor.getBlockPos();
            if (Math.abs(at.getX() - pos.getX()) <= radius
                    && Math.abs(at.getY() - pos.getY()) <= radius
                    && Math.abs(at.getZ() - pos.getZ()) <= radius) {
                action.accept(monitor);
            }
        }
    }

    static void clear(ServerLevel level) {
        BY_LEVEL.remove(level);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            clear(level);
        }
    }
}
