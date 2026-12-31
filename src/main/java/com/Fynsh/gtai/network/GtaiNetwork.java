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
     *
     * <p>v11：产物改为“确定性契约”（普通样板只声明确定产物，概率副产物走保底批次样板），
     * {@code MatrixPatternStatus} 新增 {@link com.Fynsh.gtai.pattern.MatrixPatternStatus#PATTERN_OUTDATED}，
     * 编码包结构也改为“输入 + 保底目标”（产物由服务端推导）。</p>
     *
     * <p>v12：新增“切换保底目标”包（终端右下角图标），去掉 Shift 编码方式。</p>
     *
     * <p>v13：改为 AE 自带“切换主副产物”按钮触发覆写；删除切换图标与对应网络包，
     * 编码包只上传输入。</p>
     *
     * <p>v14：信息页快照的不可执行样板从“只传状态”扩展为携带所需处理类型/电压等级与
     * 当前等级，用于显示“需要…，目前…”的提示。</p>
     */
    private static final String PROTOCOL_VERSION = "14";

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
