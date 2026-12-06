package com.Fynsh.gtai.recipe;

import java.util.function.Consumer;

import net.minecraft.data.recipes.FinishedRecipe;

import com.gregtechceu.gtceu.api.addon.GTAddon;
import com.gregtechceu.gtceu.api.addon.IGTAddon;
import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;

import com.Fynsh.gtai.GTAIMod;

/**
 * GTCEu 附加配方入口：GT 会在自身数据加载阶段调用 {@link #addRecipes(Consumer)}，
 * 这里把全部矩阵配方交给 GT 的运行时配方表。
 */
@GTAddon
public final class GtaiGtAddon implements IGTAddon {

    @Override
    public GTRegistrate getRegistrate() {
        return GTRegistrate.create(GTAIMod.MODID);
    }

    @Override
    public void initializeAddon() {
        // 没有额外的注册表/材料需要初始化
    }

    @Override
    public String addonModId() {
        return GTAIMod.MODID;
    }

    @Override
    public void addRecipes(Consumer<FinishedRecipe> provider) {
        java.util.concurrent.atomic.AtomicInteger count = new java.util.concurrent.atomic.AtomicInteger();
        GtaiRecipes.register(recipe -> {
            count.incrementAndGet();
            provider.accept(recipe);
        });
        com.mojang.logging.LogUtils.getLogger().info("GregTech - Applied Integration registered {} recipes", count.get());
    }
}
