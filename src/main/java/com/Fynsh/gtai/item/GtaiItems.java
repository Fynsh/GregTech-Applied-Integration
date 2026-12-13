package com.Fynsh.gtai.item;

import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import com.Fynsh.gtai.GTAIMod;

/**
 * 本模组的非方块物品：应用集成组件、扩展升级与应用集成指南。
 *
 * <p>前两者是纯合成材料，没有额外行为；指南物品只负责打开 GuideME 指南。三者统一放在
 * {@code gtai:blocks} 创造标签页最前面。</p>
 */
public final class GtaiItems {

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS,
            GTAIMod.MODID);

    /** 应用集成组件（128×128 贴图）。 */
    public static final RegistryObject<Item> INTEGRATION_COMPONENT = ITEMS.register("integration_component",
            () -> new Item(new Item.Properties()));

    /** 扩展升级：把一个基础核心升级为扩展核心。 */
    public static final RegistryObject<Item> EXTENSION_UPGRADE = ITEMS.register("extension_upgrade",
            () -> new Item(new Item.Properties()));

    /** 应用集成指南：右击打开 GuideME 指南（内容见 {@code assets/gtai/ae2guide}）。 */
    public static final RegistryObject<Item> GUIDE = ITEMS.register("guide",
            () -> new GtaiGuideItem(new Item.Properties()));

    private GtaiItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
