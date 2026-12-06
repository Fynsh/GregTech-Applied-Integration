package com.Fynsh.gtai.blockentity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.crafting.ICraftingProvider;

import com.Fynsh.gtai.block.MatrixBlockRole;
import com.Fynsh.gtai.block.MatrixFrameBlock;
import com.Fynsh.gtai.multiblock.MatrixStructureLayout;
import com.Fynsh.gtai.multiblock.MatrixStructureMatch;

/**
 * 矩阵与 AE2 网络的连接层：监控器侧频道节点 + 框架侧端口。
 *
 * <p>从 {@link MatrixMonitorBlockEntity} 中独立出来，使“结构是否成型”和“网络怎么接”分开。
 * 本类只关心端口、频道节点与实际链接数，不读配方、不碰样板。</p>
 *
 * <p><b>频道策略：</b>需求 = {@code channels.base + perPatternProviderCore × 样板供应器等价数量}；
 * 监控器创建同样数量的<b>非世界内</b>节点（各占一个频道），框架为每个贴线缆的面创建一个
 * <b>世界内端口</b>（不占频道），再把频道节点按端口容量分块连接到端口。矩阵不会因容量不足
 * 拒绝连接：AE 实际分配多少频道，就按多少频道计算可用核心。</p>
 *
 * <p><b>实际链接判定：</b>统计 {@code node.isActive()} 而不是 {@code getUsedChannels()} 缓存，
 * 这样断电、离线线缆不会被误判成“已接入”。</p>
 *
 * <p><b>连接由 AE 自己建立：</b>端口是真正的 in-world 节点，由 AE 的
 * {@code InWorldGridNode#findInWorldConnections} 主动扫描邻居建连。这里绝不对端口与线缆
 * 手动调用 {@code GridHelper.createConnection}——那条 API 没有方向参数，建立的是非 in-world
 * 连接，AE 下一次扫描看不到它便会再建一次，直接抛“Connection already exists”。</p>
 */
final class MatrixChannelNetwork {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** 单个框架端口的最大承载频道数（DENSE_CAPACITY 对应 32）。 */
    private static final int FRAME_PORT_CHANNEL_CAPACITY = 32;

    /** 防止异常结构创建过多频道节点；超过时视为频道过载，禁止接入。 */
    private static final int MAX_CHANNEL_NODES = 8192;

    private static final IGridNodeListener<ChannelNodeOwner> NODE_LISTENER = new IGridNodeListener<>() {
        @Override
        public void onSaveChanges(ChannelNodeOwner owner, IGridNode node) {
            // 频道节点完全由结构信息重建，不需要持久化
        }

        @Override
        public void onStateChanged(ChannelNodeOwner owner, IGridNode node, State state) {
            if (state == State.CHANNEL) {
                owner.network().onChannelStateChanged();
            }
        }
    };

    /** 每个频道节点使用独立 owner，避免同一 owner 的多个节点在 AE 统计中被合并。 */
    private record ChannelNodeOwner(MatrixChannelNetwork network, int index) {
    }

    private final MatrixMonitorBlockEntity host;

    /** 监控器侧真正占用频道的节点；数量 = 1 + 样板供应器等价数量。 */
    private final List<IManagedGridNode> channelNodes = new ArrayList<>();

    /** 框架端口与频道节点之间的逻辑连接，重建频道时统一销毁。 */
    private final List<IGridConnection> channelConnections = new ArrayList<>();

    /** 当前已接入的框架端口；只有真正有线缆访问过的框架才会出现在这里。 */
    private final Map<IGridNode, MatrixFrameBlockEntity> framePorts = new LinkedHashMap<>();

    /** 上次成型扫描到的框架位置，用于失效时解绑。 */
    private List<BlockPos> framePositions = List.of();

    /** 当前结构应占用的频道数。 */
    private int requiredChannels;

    /** AE 实际分配到的频道数（= 拿到频道的频道节点数量）。 */
    private int linkedChannels;

    /** 频道节点与端口之间的连接分配已排队，避免成型时每块框架各重建一次。 */
    private boolean channelAssignmentScheduled;

    /** 实际链接数刷新已排队，把同一 tick 内大量 CHANNEL 状态回调合并成一次统计。 */
    private boolean linkedRefreshQueued;

    /** 延迟刷新已排队（20/60/120 tick 的稳定期刷新合并为一次；周期兜底仍在 serverTick）。 */
    private boolean linkedRefreshScheduled;

    /** 区块/方块实体刚加载时，强制让相邻线缆重新查询一次框架端口。 */
    private boolean revalidateFrames;

    /** 防止同一 tick 内重复调度整壳更新。 */
    private boolean shellRevalidationScheduled;

    /** 结构成型后延迟恢复的排定状态；{@link #recoveryToken} 变化时旧任务自动失效。 */
    private boolean recoveryScheduled;
    private boolean reconnectAttempted;
    private int recoveryToken;

    MatrixChannelNetwork(MatrixMonitorBlockEntity host) {
        this.host = host;
    }

    // ------------------------------------------------------------------
    // 查询
    // ------------------------------------------------------------------

    /** 当前结构要求的频道数；未成型时为 0。 */
    int requiredChannels() {
        return requiredChannels;
    }

    /** 当前 AE 实际分配给矩阵的频道数。 */
    int linkedChannels() {
        return linkedChannels;
    }

    /** 当前已创建的频道节点数量；正常情况下等于 {@link #requiredChannels()}。 */
    int nodeCount() {
        return channelNodes.size();
    }

    /** 当前已接入的框架端口数量。 */
    int portCount() {
        return framePorts.size();
    }

    /**
     * AE 侧是否已经真正接入并可用：结构成型、至少一个框架端口已接入，
     * 且需要频道时 AE 已经分配到频道。
     */
    boolean isOperational() {
        if (!host.isFormed() || host.isStructureValidationPending() || framePorts.isEmpty()) {
            return false;
        }
        // 不要求“全部频道节点都拿到频道”：部分链接时矩阵依然可用，只是可用核心数减少。
        return requiredChannels <= 0 || linkedChannels > 0;
    }

    /** 第一个已入网频道节点的网格；没有可用节点时返回 {@code null}。 */
    @Nullable
    IGrid activeGrid() {
        for (IManagedGridNode node : channelNodes) {
            IGridNode gridNode = node.getNode();
            if (gridNode != null && gridNode.getGrid() != null) {
                return gridNode.getGrid();
            }
        }
        return null;
    }

    /** 下次 syncFrames 是否需要强制让线缆重新查询。 */
    boolean needsRevalidate() {
        return revalidateFrames;
    }

    /** 区块加载后请求一次强制重连。 */
    void requestRevalidate() {
        revalidateFrames = true;
    }

    // ------------------------------------------------------------------
    // 结构联动
    // ------------------------------------------------------------------

    /**
     * 按当前结构重建频道节点数量。
     *
     * <p>节点数量严格等于结构需求；具体连到哪些端口由 {@link #assignChannelsToPorts()} 决定。</p>
     */
    void update(int required) {
        int requested = Math.max(0, required);
        int count = Math.min(requested, MAX_CHANNEL_NODES);
        if (requested == requiredChannels && channelNodes.size() == count) {
            return;
        }

        ServerLevel level = host.serverLevel();
        if (level == null || count == 0) {
            clearChannels();
            // clearChannels 会把需求清零；恢复成本次请求值，保持“需求”与“节点数”分离
            requiredChannels = requested;
            return;
        }

        requiredChannels = requested;
        boolean changed = false;

        // 只增删差值、保留已有节点：旧实现每次变化都销毁并重建全部节点，加一个样板供应器
        // 核心就会让整网频道重新分频（界面上表现为 linked 闪断到 0 再回升）。
        if (channelNodes.size() > count) {
            disconnectAllPorts();
            while (channelNodes.size() > count) {
                IManagedGridNode node = channelNodes.remove(channelNodes.size() - 1);
                try {
                    node.destroy();
                } catch (RuntimeException e) {
                    LOGGER.warn("Failed to destroy a surplus matrix channel node at {}", host.getBlockPos(), e);
                }
                changed = true;
            }
        }
        while (channelNodes.size() < count) {
            createChannelNode(level, channelNodes.size());
            changed = true;
        }

        if (changed) {
            scheduleChannelAssignment();
            repath();
        }
    }

    /** 把结构内的框架方块绑定到本监控器；只有位置发生变化时才触发相邻线缆重新扫描。 */
    void syncFrames(MatrixStructureMatch match) {
        ServerLevel serverLevel = host.serverLevel();
        if (serverLevel == null) {
            return;
        }

        boolean forceRevalidate = revalidateFrames;
        revalidateFrames = false;
        List<BlockPos> previous = framePositions;

        // 验证阶段已经记录了框架位置；这里只回读这些位置，不再遍历整个包围盒。
        List<BlockPos> current = new ArrayList<>();
        for (BlockPos pos : match.layout().positions(MatrixBlockRole.FRAME)) {
            if (!serverLevel.isLoaded(pos)) {
                continue;
            }
            if (serverLevel.getBlockState(pos).getBlock() instanceof MatrixFrameBlock) {
                current.add(pos);
            }
        }
        Set<BlockPos> currentSet = new HashSet<>(current);

        for (BlockPos pos : current) {
            if (!serverLevel.isLoaded(pos)) {
                continue;
            }
            BlockState state = serverLevel.getBlockState(pos);
            if (serverLevel.getBlockEntity(pos) instanceof MatrixFrameBlockEntity frame) {
                boolean changed = frame.bindToMonitor(host.getBlockPos());
                if (changed || forceRevalidate) {
                    // 延后到下一 tick，避免在成型判定过程中触发监控器/线缆的递归刷新
                    serverLevel.getServer().execute(() -> {
                        if (!host.isRemoved() && host.getLevel() != null) {
                            host.getLevel().updateNeighborsAt(pos, state.getBlock());
                        }
                    });
                }
            }
        }

        // 结构边界变化后，旧框架不应继续保留端口/频道容量
        for (BlockPos old : previous) {
            if (!currentSet.contains(old) && serverLevel.isLoaded(old)
                    && serverLevel.getBlockEntity(old) instanceof MatrixFrameBlockEntity frame) {
                frame.unbindFromMonitor();
            }
        }
        framePositions = List.copyOf(current);
    }

    /**
     * 让结构的每一个外壳方块在下一 tick 向六个方向发送方块更新。
     *
     * <p>AE 线缆/总线只有在接到邻居更新时才会重新调用框架的 {@code getGridNode}，
     * 因此在成型、重载或端口重建后必须整壳广播一次。</p>
     */
    void scheduleShellNeighborUpdates(MatrixStructureLayout layout) {
        if (shellRevalidationScheduled) {
            return;
        }
        ServerLevel serverLevel = host.serverLevel();
        if (serverLevel == null) {
            return;
        }
        shellRevalidationScheduled = true;

        serverLevel.getServer().execute(() -> {
            shellRevalidationScheduled = false;
            if (host.isRemoved() || !(host.getLevel() instanceof ServerLevel currentLevel)) {
                return;
            }
            for (BlockPos pos : layout.shell()) {
                currentLevel.updateNeighborsAt(pos, currentLevel.getBlockState(pos).getBlock());
            }
        });
    }

    /** 结构形状/类型变化：让旧的延迟恢复任务失效。 */
    void onStructureChanged() {
        recoveryScheduled = false;
        recoveryToken++;
    }

    /** 结构从“未成型”变为成型时，允许重新尝试一次端口恢复。 */
    void resetReconnect() {
        reconnectAttempted = false;
    }

    /** 结构失效或卸载时断开端口并丢弃频道节点。 */
    void clear() {
        channelAssignmentScheduled = false;
        linkedRefreshQueued = false;
        linkedRefreshScheduled = false;
        recoveryScheduled = false;
        reconnectAttempted = false;
        recoveryToken++;
        clearChannels();
        clearFrames();
    }

    /** 结构成型后延迟 repath；若端口仍为 0 频道，再重建一次线缆/端口/频道节点。 */
    void scheduleRecovery() {
        if (!(host.getLevel() instanceof ServerLevel) || recoveryScheduled) {
            return;
        }
        recoveryScheduled = true;
        int token = recoveryToken;
        for (int delay : new int[] { 20, 60, 200 }) {
            host.scheduleTask(delay, () -> {
                if (token != recoveryToken || host.isRemoved()) {
                    return;
                }
                if (delay >= 20) {
                    repath();
                }
                if (delay >= 60) {
                    recoverChannelsIfNeeded();
                }
                if (delay >= 200) {
                    recoveryScheduled = false;
                }
            });
        }
    }

    /** 结构节点在重载后可能已齐全，但 AE 路径尚未重新计算；主动 repath 一次。 */
    void repath() {
        if (channelNodes.isEmpty() && framePorts.isEmpty()) {
            return;
        }
        Set<IGrid> grids = new HashSet<>();
        for (IManagedGridNode managed : channelNodes) {
            IGridNode node = managed.getNode();
            if (node != null && node.getGrid() != null) {
                grids.add(node.getGrid());
            }
        }
        for (IGridNode port : framePorts.keySet()) {
            if (port.getGrid() != null) {
                grids.add(port.getGrid());
            }
        }
        for (IGrid grid : grids) {
            grid.getPathingService().repath();
        }
    }

    /** 让 AE 重新读取本矩阵的样板列表。 */
    void requestCraftingUpdate() {
        for (IManagedGridNode node : channelNodes) {
            if (node.getNode() != null) {
                ICraftingProvider.requestUpdate(node);
            }
        }
    }

    // ------------------------------------------------------------------
    // 框架端口（由 MatrixFrameBlockEntity 调用）
    // ------------------------------------------------------------------

    /** 由框架方块实体在端口建立后调用。 */
    void attachFramePort(MatrixFrameBlockEntity frame, IGridNode port) {
        if (port == null || host.serverLevel() == null) {
            return;
        }

        MatrixFrameBlockEntity previous = framePorts.put(port, frame);
        if (previous == frame) {
            return;
        }

        // 新端口出现后统一重排一次频道分配；同一 tick 的多块框架只排一次。
        scheduleChannelAssignment();
        repath();
    }

    /** 框架端口的线缆连接发生变化后重新测量容量并重排频道。 */
    void onFramePortConnectionChanged() {
        if (host.serverLevel() == null || framePorts.isEmpty()) {
            return;
        }
        scheduleChannelAssignment();
        scheduleLinkedRefresh(20);
    }

    /** 由框架方块实体在拆除/解绑时调用。 */
    void detachFramePort(IGridNode port) {
        if (port == null || framePorts.remove(port) == null) {
            return;
        }
        disconnectPort(port);
        scheduleChannelAssignment();
        scheduleLinkedRefresh(20);
    }

    /** 由框架在邻居变化时调用：线缆可能增删/更换，重排频道连接并刷新实际链接数。 */
    void requestChannelRecheck() {
        if (!host.isFormed()) {
            return;
        }
        scheduleChannelAssignment();
        scheduleLinkedRefresh(20);
    }

    // ------------------------------------------------------------------
    // 频道分配
    // ------------------------------------------------------------------

    /**
     * 把频道节点按端口容量分块连接到端口。
     *
     * <p>第一轮按每个端口的容量填充，避免“所有节点连所有端口”时 AE 生成树把频道全压到
     * 一个入口；容量估算不足时剩余节点继续轮流挂到端口，由 AE 自行裁决。</p>
     */
    private void assignChannelsToPorts() {
        disconnectAllPorts();
        if (!host.isFormed() || channelNodes.isEmpty() || framePorts.isEmpty()) {
            return;
        }

        List<IGridNode> ports = new ArrayList<>(framePorts.keySet());
        ports.sort(Comparator.comparingLong(this::portOrder)
                .thenComparingInt(port -> port.getConnectedSides().stream()
                        .mapToInt(Direction::ordinal).min().orElse(Integer.MAX_VALUE)));

        Set<IGridNode> usedNeighbors = Collections.newSetFromMap(new IdentityHashMap<>());
        int[] capacities = new int[ports.size()];
        for (int i = 0; i < ports.size(); i++) {
            IGridNode neighbor = inWorldNeighbor(ports.get(i));
            if (neighbor == null || !usedNeighbors.add(neighbor)) {
                continue;
            }
            capacities[i] = Math.min(portChannelCapacity(ports.get(i)), nodeChannelCapacity(neighbor));
        }

        int next = 0;
        // 第一轮：按容量分块，尽量让每根线缆刚好承担自己的份额。
        for (int i = 0; i < ports.size() && next < channelNodes.size(); i++) {
            for (int slot = 0; slot < capacities[i] && next < channelNodes.size(); slot++) {
                connectChannel(ports.get(i), next++);
            }
        }
        // 第二轮：容量估算可能偏低/线缆尚未完成入网，剩余节点也挂上去让 AE 自己裁决。
        int cursor = 0;
        while (next < channelNodes.size()) {
            connectChannel(ports.get(cursor % ports.size()), next++);
            cursor++;
        }

        repath();
        // AE 的实际分配要等路径计算完成；多次刷新覆盖控制器启动、分频等延迟。
        scheduleLinkedRefresh(20);
        scheduleLinkedRefresh(60);
        scheduleLinkedRefresh(120);
    }

    private void connectChannel(IGridNode port, int index) {
        if (index < 0 || index >= channelNodes.size()) {
            return;
        }
        IGridNode channel = channelNodes.get(index).getNode();
        if (channel == null) {
            return;
        }
        try {
            channelConnections.add(GridHelper.createConnection(port, channel));
        } catch (RuntimeException e) {
            LOGGER.warn("Failed to connect a matrix channel node at {} to its frame port", host.getBlockPos(), e);
        }
    }

    /** 合并同一 tick 内的多次端口变化，只重建一次频道分配。 */
    private void scheduleChannelAssignment() {
        if (channelAssignmentScheduled || host.serverLevel() == null) {
            return;
        }
        channelAssignmentScheduled = true;
        host.scheduleTask(1, () -> {
            channelAssignmentScheduled = false;
            if (!host.isRemoved() && host.isFormed()) {
                assignChannelsToPorts();
            }
        });
    }

    void scheduleLinkedRefresh(int delay) {
        if (host.serverLevel() == null) {
            return;
        }
        if (delay <= 0) {
            refreshLinkedChannels();
            return;
        }
        if (linkedRefreshScheduled) {
            return;
        }
        linkedRefreshScheduled = true;
        host.scheduleTask(delay, () -> {
            linkedRefreshScheduled = false;
            refreshLinkedChannels();
        });
    }

    /**
     * 统计 AE 实际分配给矩阵的频道数。
     *
     * <p>使用 {@link IGridNode#isActive()} 而不是只读 {@code getUsedChannels()}：后者只是
     * 上一次路径计算的缓存值，线缆/网络断电或尚未完成启动时仍可能大于 0。</p>
     */
    void refreshLinkedChannels() {
        if (host.isRemoved() || !host.isFormed()) {
            return;
        }
        int linked = 0;
        for (IManagedGridNode managed : channelNodes) {
            IGridNode node = managed.getNode();
            if (node != null && node.isActive()) {
                linked++;
            }
        }
        if (linked != linkedChannels) {
            linkedChannels = linked;
            // linkedChannels 不写入 NBT，只影响信息页与“可暴露样板数”，
            // 用 setChanged() 会把区块标脏并在下次存档时重写全部样板。
            host.markInfoDirty();
            // 可用样板供应器数量随频道数变化，AE 必须重读样板列表；延迟一 tick 避免重入。
            host.requestCraftingUpdateDeferred();
        }
    }

    /**
     * 一个外部 AE 节点可向矩阵提供的频道数。
     *
     * <p>节点已入网时直接使用 {@code getMaxChannels()}，它会自动反映密集线缆、频道模式
     * （X2/X3/X4/无限）等规则；节点尚未入网时退回 8/32 的默认值。</p>
     */
    private static int nodeChannelCapacity(IGridNode node) {
        if (node.hasFlag(GridFlags.CANNOT_CARRY)) {
            return 0;
        }
        try {
            int max = node.getMaxChannels();
            if (max > 0) {
                return Math.min(MAX_CHANNEL_NODES, max);
            }
        } catch (RuntimeException ignored) {
            // 节点尚未入网：getMaxChannels 需要 grid，退回端口默认容量
        }
        return node.hasFlag(GridFlags.DENSE_CAPACITY) ? FRAME_PORT_CHANNEL_CAPACITY : 8;
    }

    /** 单个框架端口自身可承载的频道数（密集端口 32，频道模式放大时更高）。 */
    private static int portChannelCapacity(IGridNode port) {
        try {
            int max = port.getMaxChannels();
            if (max > 0) {
                return Math.min(MAX_CHANNEL_NODES, max);
            }
        } catch (RuntimeException ignored) {
            // 端口尚未入网时按密集端口默认值处理
        }
        return FRAME_PORT_CHANNEL_CAPACITY;
    }

    private long portOrder(IGridNode port) {
        Object owner = port.getOwner();
        return owner instanceof MatrixFrameBlockEntity frame ? frame.getBlockPos().asLong() : Long.MAX_VALUE;
    }

    @Nullable
    private static IGridNode inWorldNeighbor(IGridNode port) {
        for (IGridConnection connection : port.getInWorldConnections().values()) {
            IGridNode other = connection.getOtherSide(port);
            if (other != null) {
                return other;
            }
        }
        return null;
    }

    private void createChannelNode(ServerLevel serverLevel, int index) {
        IManagedGridNode node = GridHelper.createManagedNode(new ChannelNodeOwner(this, index), NODE_LISTENER)
                .setInWorldNode(false)
                .setFlags(GridFlags.REQUIRE_CHANNEL)
                .setIdlePowerUsage(0)
                .setTagName("gtai_matrix_channel_" + index)
                .setVisualRepresentation(host.getBlockState().getBlock());
        if (index == 0) {
            // 只把样板供应器挂在主频道节点上，避免 AE 看到重复的 provider。
            node.addService(ICraftingProvider.class, host.craftingProvider());
        }
        node.create(serverLevel, host.getBlockPos());
        channelNodes.add(node);
        if (index == 0 && node.getNode() != null) {
            ICraftingProvider.requestUpdate(node);
        }
    }

    private void clearChannels() {
        disconnectAllPorts();
        for (IManagedGridNode node : channelNodes) {
            node.destroy();
        }
        channelNodes.clear();
        requiredChannels = 0;
        linkedChannels = 0;
    }

    /** 重载后端口存在但 AE 路径没有分配任何频道时，重建一次框架端口。 */
    private void recoverChannelsIfNeeded() {
        if (!host.isFormed() || channelNodes.isEmpty() || framePorts.isEmpty()
                || maxFramePortUsedChannels() > 0 || reconnectAttempted) {
            return;
        }
        reconnectAttempted = true;
        int required = requiredChannels;
        Set<MatrixFrameBlockEntity> frames = new HashSet<>(framePorts.values());
        // 频道节点本身也可能落在旧的断开 grid 中；连同端口一起重建。
        clearChannels();
        update(required);
        for (MatrixFrameBlockEntity frame : frames) {
            frame.recreatePorts();
        }
        repath();
        scheduleLinkedRefresh(20);
    }

    /** 已接入端口上的最大频道占用，用于诊断 AE 重载后的实际频道数。 */
    private int maxFramePortUsedChannels() {
        int max = 0;
        for (IGridNode port : framePorts.keySet()) {
            max = Math.max(max, port.getUsedChannels());
        }
        return max;
    }

    private void disconnectPort(IGridNode port) {
        if (port == null) {
            return;
        }
        for (Iterator<IGridConnection> iterator = channelConnections.iterator(); iterator.hasNext();) {
            IGridConnection connection = iterator.next();
            if (connection.a() == port || connection.b() == port) {
                try {
                    connection.destroy();
                } catch (RuntimeException ignored) {
                    // 节点可能已被区块卸载/网络重建销毁
                }
                iterator.remove();
            }
        }
    }

    private void disconnectAllPorts() {
        for (IGridConnection connection : channelConnections) {
            try {
                connection.destroy();
            } catch (RuntimeException ignored) {
                // 节点可能已被区块卸载/网络重建销毁
            }
        }
        channelConnections.clear();
    }

    private void clearFrames() {
        ServerLevel serverLevel = host.serverLevel();
        if (serverLevel != null) {
            // 端口可能来自尚未写入 framePositions 的框架（例如线缆先于同步查询），
            // 因此以 framePorts 的 owner 为准，避免留下无法回收的端口节点。
            Set<MatrixFrameBlockEntity> frames = new HashSet<>(framePorts.values());
            for (BlockPos pos : framePositions) {
                // 未加载的框架不能通过 getBlockEntity 拉回区块；它会在自己加载时重新绑定。
                if (serverLevel.isLoaded(pos) && serverLevel.getBlockEntity(pos) instanceof MatrixFrameBlockEntity frame) {
                    frames.add(frame);
                }
            }
            for (MatrixFrameBlockEntity frame : frames) {
                frame.unbindFromMonitor();
            }
        }
        framePositions = List.of();
        framePorts.clear();
    }

    private void onChannelStateChanged() {
        // AE 可能在同一 tick 为大量节点回调 CHANNEL 状态；合并到下一 tick 统计一次，
        // 避免 O(N²) 的全量遍历。
        if (linkedRefreshQueued) {
            return;
        }
        linkedRefreshQueued = true;
        host.scheduleTask(1, () -> {
            linkedRefreshQueued = false;
            refreshLinkedChannels();
        });
    }
}
