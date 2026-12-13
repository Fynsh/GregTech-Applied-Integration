package com.Fynsh.gtai.block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import appeng.block.AEBaseBlockItem;

import com.Fynsh.gtai.GTAIMod;

/**
 * 本模组全部矩阵方块的注册表。
 *
 * <p>方块由 {@link #buildSpecs()} 按维度枚举生成，而不是维护一张手写表：
 * 注册名本身携带全部语义（见 {@link MatrixBlockKind#parse(String)}），因此
 * “族 × 等级 × 电压 × 处理类型 × 扩展”的组合就是完整集合（等级只存在于监控器核心）。
 * 这样新增一个电压/处理类型只需要改枚举，不会再出现“表里漏了一行”的问题。</p>
 *
 * <p>每个方块同时注册一个 AE2 的 {@link AEBaseBlockItem}，并统一收进创造模式标签页
 * {@code gtai:blocks}；本阶段不提供合成表。矩阵监控器核心带有
 * {@link com.Fynsh.gtai.blockentity.MatrixMonitorBlockEntity}，矩阵框架带有 AE 接入端口方块实体；
 * 其余方块保持轻量结构件。</p>
 *
 * <p>贴图与模型不在这里：层叠关系见 {@code assets/gtai/models/block/<id>.json}，
 * 渲染类型由方块角色推导，见 {@link MatrixRenderKind#forRole(MatrixBlockRole)}。</p>
 */
public final class MatrixBlocks {

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS,
            GTAIMod.MODID);

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS,
            GTAIMod.MODID);

    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister
            .create(Registries.CREATIVE_MODE_TAB, GTAIMod.MODID);

    /** 全部方块定义，顺序决定创造模式标签页与注册顺序。 */
    private static final List<MatrixBlockSpec> SPECS = buildSpecs();

    private static final Map<String, RegistryObject<MatrixBlock>> BLOCKS_BY_ID = new LinkedHashMap<>();

    private static final Map<String, RegistryObject<Item>> ITEMS_BY_ID = new LinkedHashMap<>();

    static {
        for (MatrixBlockSpec spec : SPECS) {
            RegistryObject<MatrixBlock> block = BLOCKS.register(spec.id(), () -> switch (spec.kind().role()) {
                case MONITOR -> new MatrixMonitorBlock(spec, properties(spec));
                case FRAME -> new MatrixFrameBlock(spec, properties(spec));
                default -> new MatrixBlock(spec, properties(spec));
            });
            RegistryObject<Item> item = ITEMS.register(spec.id(),
                    () -> new AEBaseBlockItem(block.get(), new Item.Properties()));
            BLOCKS_BY_ID.put(spec.id(), block);
            ITEMS_BY_ID.put(spec.id(), item);
        }
    }

    private MatrixBlocks() {
    }

    /**
     * 生成全部 129 个方块定义。
     *
     * <p>顺序按“框架 → 玻璃 → 样板供应器 → 处理核心 → 速度核心 → 监控器 → 变压器 → 其它”
     * 分组。框架有 2 个无族通用件 + 8 个族件；样板供应器与速度核心已去族；监控器只按等级区分。</p>
     */
    private static List<MatrixBlockSpec> buildSpecs() {
        List<MatrixBlockSpec> specs = new ArrayList<>(129);

        // 顺序决定 Forge 的数字注册 ID；调整分组会让旧存档做一次 “Fixed id mismatch” 重映射。
        // 通用框架（无族，用于染色前的中间件）→ 族框架（普通）→ 族框架（超净）
        specs.add(spec("matrix_frame"));
        specs.add(spec("matrix_cleanroom_frame"));
        for (MatrixFamily family : MatrixFamily.values()) {
            specs.add(spec(family.id() + "_matrix_frame"));
        }
        for (MatrixFamily family : MatrixFamily.values()) {
            specs.add(spec(family.id() + "_matrix_cleanroom_frame"));
        }

        // 玻璃：普通 → 超净（玻璃只表达外观，没有族与等级）
        specs.add(spec("matrix_glass"));
        specs.add(spec("matrix_cleanroom_glass"));

        // 样板供应器：普通 → 扩展（已去族）
        specs.add(spec("matrix_pattern_provider_core"));
        specs.add(spec("matrix_pattern_provider_core_extend"));

        // 处理核心：普通（电压优先）→ 扩展（电压优先）
        addProcessingCores(specs, false);
        addProcessingCores(specs, true);

        // 速度核心：普通（电压优先）→ 扩展（电压优先），已去族
        addSpeedCores(specs, false);
        addSpeedCores(specs, true);

        // 监控器：只按等级（等级只存在于监控器上，监控器不带族），普通（等级优先）→ 扩展（等级优先）
        addMonitors(specs, false);
        addMonitors(specs, true);

        // 6 个电压变压器
        for (MatrixVoltage voltage : MatrixVoltage.values()) {
            specs.add(spec(voltage.id() + "_matrix_transformer"));
        }

        // 5 个没有维度变量的独立方块
        specs.add(spec("matrix_cleanroom"));
        specs.add(spec("matrix_filter_casing"));
        specs.add(spec("matrix_sterile_filter_casing"));
        specs.add(spec("matrix_active_transformer"));
        specs.add(spec("empty_matrix_core"));

        return List.copyOf(specs);
    }

    private static void addProcessingCores(List<MatrixBlockSpec> specs, boolean extended) {
        for (MatrixVoltage voltage : MatrixVoltage.values()) {
            for (MatrixProcess process : MatrixProcess.values()) {
                specs.add(spec(voltage.id() + "_" + process.id()
                        + "_matrix_processing_core" + extensionSuffix(extended)));
            }
        }
    }

    private static void addSpeedCores(List<MatrixBlockSpec> specs, boolean extended) {
        for (MatrixVoltage voltage : MatrixVoltage.values()) {
            specs.add(spec(voltage.id() + "_matrix_speed_core" + extensionSuffix(extended)));
        }
    }

    private static void addMonitors(List<MatrixBlockSpec> specs, boolean extended) {
        for (MatrixLevel level : MatrixLevel.values()) {
            specs.add(spec(level.id() + "_matrix_monitor_core" + extensionSuffix(extended)));
        }
    }

    private static String extensionSuffix(boolean extended) {
        return extended ? "_extend" : "";
    }

    /** 由注册名解析出完整定义；注册名不符合命名规则时在类初始化阶段直接失败。 */
    private static MatrixBlockSpec spec(String id) {
        return new MatrixBlockSpec(id, MatrixBlockKind.parse(id));
    }

    /** 创造模式标签页，收纳三个非方块物品与全部矩阵方块。 */
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("blocks",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.gtai.blocks"))
                    .icon(() -> new ItemStack(BLOCKS_BY_ID.get("matrix_frame").get()))
                    .displayItems((parameters, output) -> {
                        // 物品置顶
                        output.accept(com.Fynsh.gtai.item.GtaiItems.INTEGRATION_COMPONENT.get());
                        output.accept(com.Fynsh.gtai.item.GtaiItems.EXTENSION_UPGRADE.get());
                        output.accept(com.Fynsh.gtai.item.GtaiItems.GUIDE.get());
                        BLOCKS_BY_ID.values().forEach(block -> output.accept(block.get()));
                    })
                    .build());

    /** 注册到模组事件总线。 */
    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        TABS.register(modEventBus);
    }

    /** 注册名 → 方块。 */
    public static Map<String, RegistryObject<MatrixBlock>> blocks() {
        return Collections.unmodifiableMap(BLOCKS_BY_ID);
    }

    /**
     * 全部矩阵监控器方块。
     *
     * <p>监控器核心保存结构状态与详情；该方法在方块实体类型注册阶段使用。</p>
     */
    public static Block[] monitorBlocks() {
        return BLOCKS_BY_ID.values().stream()
                .map(RegistryObject::get)
                .filter(block -> block.spec().kind().role() == MatrixBlockRole.MONITOR)
                .toArray(Block[]::new);
    }

    /**
     * 全部矩阵框架方块。
     *
     * <p>只有框架需要 AE 接入端口方块实体；玻璃、过滤器、核心保持轻量结构件，
     * 因此 AE 线缆/总线无法连接它们。</p>
     */
    public static Block[] frameBlocks() {
        return BLOCKS_BY_ID.values().stream()
                .map(RegistryObject::get)
                .filter(block -> block.spec().kind().role() == MatrixBlockRole.FRAME)
                .toArray(Block[]::new);
    }

    /** 按注册名取方块；不存在时返回 {@code null}。 */
    public static MatrixBlock get(String id) {
        RegistryObject<MatrixBlock> holder = BLOCKS_BY_ID.get(id);
        return holder != null && holder.isPresent() ? holder.get() : null;
    }

    /**
     * 方块属性：参考格雷机械外壳的手感，除玻璃族外完全一致。
     *
     * <p>玻璃族的底图是"带透明孔洞的窗格"，必须 {@code noOcclusion()}，否则相邻方块的
     * 贴合面会被剔除，透过孔洞会看到空洞。</p>
     */
    private static BlockBehaviour.Properties properties(MatrixBlockSpec spec) {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.0F, 6.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops();
        if (spec.renderKind() == MatrixRenderKind.CUTOUT_WINDOW) {
            properties.noOcclusion();
        }
        return properties;
    }
}
