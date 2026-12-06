package com.Fynsh.gtai.network;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import com.Fynsh.gtai.GTAIMod;

/** 本模组的网络通道：编码请求、JEI 样板槽写入与信息页快照同步。 */
public final class GtaiNetwork {

    /**
     * 协议版本。
     *
     * <p>v7：{@code MatrixPatternStatus} 新增 {@code OVERLOADED}。信息页快照按 enum ordinal 传输，
     * 新增常量会让 ordinal 位移，因此必须与旧构建断开（Forge 会直接拒绝版本不一致的连接）。</p>
     *
     * <p>v8：外壳去等级、监控器加等级，方块注册名整体调整。网络包结构没有变化，但方块 ID
     * 必须两端一致，因此同样升版本，避免同版本号的新旧构建互相连接。</p>
     *
     * <p>v9：监控器去掉族属性，方块注册名再次调整；同样是为了阻止新旧构建互联。</p>
     *
     * <p>v10：样板供应器/速度核心去族、新增通用框架与两个物品，方块总数变为 129。</p>
     */
    private static final String PROTOCOL_VERSION = "10";

    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(GTAIMod.id("main"))
            .networkProtocolVersion(() -> PROTOCOL_VERSION)
            .clientAcceptedVersions(PROTOCOL_VERSION::equals)
            .serverAcceptedVersions(PROTOCOL_VERSION::equals)
            .simpleChannel();

    private GtaiNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, EncodePatternPacket.class,
                EncodePatternPacket::encode,
                EncodePatternPacket::new,
                EncodePatternPacket::handle);
        CHANNEL.registerMessage(1, SetPatternSlotPacket.class,
                SetPatternSlotPacket::encode,
                SetPatternSlotPacket::new,
                SetPatternSlotPacket::handle);
        CHANNEL.registerMessage(2, MatrixInfoPacket.class,
                MatrixInfoPacket::encode,
                MatrixInfoPacket::new,
                MatrixInfoPacket::handle);
    }

    public static void sendToServer(EncodePatternPacket packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendToServer(SetPatternSlotPacket packet) {
        CHANNEL.sendToServer(packet);
    }

    /** 向指定玩家发送信息页快照；只在服务端调用。 */
    public static void sendToPlayer(Player player, MatrixInfoPacket packet) {
        if (player instanceof ServerPlayer serverPlayer) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> serverPlayer), packet);
        }
    }
}
