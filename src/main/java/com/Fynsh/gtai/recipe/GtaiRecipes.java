package com.Fynsh.gtai.recipe;

import java.util.function.Consumer;

import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;

import com.Fynsh.gtai.GTAIMod;

/**
 * 全部生存配方：一个中心件（应用集成组件）驱动框架/玻璃/核心，GT 组装机负责功能件，
 * 工作台只负责染色与扩展升级。
 */
public final class GtaiRecipes {

    private static final String[] FAMILIES = { "assembly", "circuit_assembly", "material", "fluid_material" };
    private static final String[] VOLTAGES = { "lv", "mv", "hv", "ev", "iv", "luv" };
    private static final String[] PROCESSES = { "assembly", "circuit_assembly", "cutting", "pulverizing",
            "forming", "solidifying", "extracting" };
    private static final String[] LEVELS = { "basic", "advanced", "elite", "ultimate" };

    private GtaiRecipes() {
    }

    public static void register(Consumer<FinishedRecipe> provider) {
        component(provider);
        emptyCore(provider);
        frames(provider);
        glass(provider);
        dye(provider);
        providerCore(provider);
        speedCores(provider);
        transformers(provider);
        processingCores(provider);
        monitors(provider);
        extensions(provider);
        misc(provider);
    }

    // ------------------------------------------------------------------
    // 基础件
    // ------------------------------------------------------------------

    private static void component(Consumer<FinishedRecipe> p) {
        assembler("component")
                .inputItems(ae2("calculation_processor"), 1)
                .inputItems(ae2("logic_processor"), 1)
                .inputItems(ae2("engineering_processor"), 1)
                .inputItems(ae2("annihilation_core"), 1)
                .inputItems(ae2("formation_core"), 1)
                .inputItems(ae2("fluix_crystal"), 5)
                .outputItems(item("integration_component"), 5)
                .EUt(30).duration(200)
                .save(p);
    }

    private static void emptyCore(Consumer<FinishedRecipe> p) {
        assembler("empty_core")
                .inputItems(item("integration_component"), 1)
                .inputItems(gt("aluminium_frame"), 1)
                .inputFluids(fluid("polyethylene", 144))
                .outputItems(item("empty_matrix_core"), 2)
                .circuitMeta(1)
                .EUt(30).duration(100)
                .save(p);
    }

    private static void frames(Consumer<FinishedRecipe> p) {
        assembler("matrix_frame_pe")
                .inputItems(item("integration_component"), 1)
                .inputItems(gt("aluminium_frame"), 4)
                .inputFluids(fluid("polyethylene", 1152))
                .outputItems(item("matrix_frame"), 4)
                .circuitMeta(4)
                .EUt(30).duration(200)
                .save(p);
        assembler("matrix_frame_pvc")
                .inputItems(item("integration_component"), 1)
                .inputItems(gt("aluminium_frame"), 4)
                .inputFluids(fluid("polyvinyl_chloride", 912))
                .outputItems(item("matrix_frame"), 4)
                .circuitMeta(4)
                .EUt(30).duration(200)
                .save(p);

        assembler("cleanroom_frame_pe")
                .inputItems(item("integration_component"), 1)
                .inputItems(gt("stainless_steel_frame"), 4)
                .inputItems(gt("polyethylene_foil"), 24)
                .inputFluids(fluid("concrete", 1152))
                .outputItems(item("matrix_cleanroom_frame"), 4)
                .circuitMeta(6)
                .EUt(30).duration(200)
                .save(p);
        assembler("cleanroom_frame_pvc")
                .inputItems(item("integration_component"), 1)
                .inputItems(gt("stainless_steel_frame"), 4)
                .inputItems(gt("polyvinyl_chloride_foil"), 12)
                .inputFluids(fluid("concrete", 1152))
                .outputItems(item("matrix_cleanroom_frame"), 4)
                .circuitMeta(6)
                .EUt(30).duration(200)
                .save(p);
    }

    private static void glass(Consumer<FinishedRecipe> p) {
        assembler("matrix_glass_pe")
                .inputItems(item("integration_component"), 1)
                .inputItems(gt("tempered_glass"), 8)
                .inputFluids(fluid("polyethylene", 1152))
                .outputItems(item("matrix_glass"), 8)
                .EUt(30).duration(200)
                .save(p);
        assembler("matrix_glass_pvc")
                .inputItems(item("integration_component"), 1)
                .inputItems(gt("tempered_glass"), 8)
                .inputFluids(fluid("polyvinyl_chloride", 912))
                .outputItems(item("matrix_glass"), 8)
                .EUt(30).duration(200)
                .save(p);
        assembler("matrix_cleanroom_glass")
                .inputItems(item("integration_component"), 1)
                .inputItems(gt("cleanroom_glass"), 8)
                .outputItems(item("matrix_cleanroom_glass"), 8)
                .EUt(30).duration(200)
                .save(p);
    }

    private static void dye(Consumer<FinishedRecipe> p) {
        String[][] colors = {
                { "assembly", "green" }, { "circuit_assembly", "lime" },
                { "material", "cyan" }, { "fluid_material", "blue" }
        };
        for (String[] entry : colors) {
            String family = entry[0];
            String paint = entry[1] + "_lumen_paint_ball";
            crafting("dye_" + family + "_frame", item(family + "_matrix_frame"),
                    Ingredient.of(item("matrix_frame")), Ingredient.of(ae2(paint)), p);
            crafting("dye_" + family + "_cleanroom_frame", item(family + "_matrix_cleanroom_frame"),
                    Ingredient.of(item("matrix_cleanroom_frame")), Ingredient.of(ae2(paint)), p);
        }
    }

    private static void providerCore(Consumer<FinishedRecipe> p) {
        assembler("pattern_provider_core")
                .inputItems(item("empty_matrix_core"), 1)
                .inputItems(ae2("pattern_provider"), 1)
                .outputItems(item("matrix_pattern_provider_core"), 2)
                .EUt(30).duration(200)
                .save(p);
    }

    private static void speedCores(Consumer<FinishedRecipe> p) {
        for (String voltage : VOLTAGES) {
            assembler(voltage + "_speed_core")
                    .inputItems(item("empty_matrix_core"), 1)
                    .inputItems(ae2("speed_card"), 1)
                    .inputItems(gt(voltage + "_energy_input_hatch"), 1)
                    .outputItems(item(voltage + "_matrix_speed_core"), 2)
                    .EUt(30).duration(200)
                    .save(p);
        }
    }

    private static void transformers(Consumer<FinishedRecipe> p) {
        for (String voltage : VOLTAGES) {
            assembler(voltage + "_transformer")
                    .inputItems(item("empty_matrix_core"), 1)
                    .inputItems(gt(voltage + "_transformer_1a"), 1)
                    .outputItems(item(voltage + "_matrix_transformer"), 1)
                    .EUt(30).duration(200)
                    .save(p);
        }
    }

    private static void processingCores(Consumer<FinishedRecipe> p) {
        for (String voltage : VOLTAGES) {
            singleCore(p, voltage, "assembly", "assembler");
            singleCore(p, voltage, "circuit_assembly", "circuit_assembler");
            singleCore(p, voltage, "extracting", "extractor");
            singleCore(p, voltage, "solidifying", "fluid_solidifier");
            singleCore(p, voltage, "pulverizing", "macerator");

            assembler(voltage + "_forming_core")
                    .inputItems(item("empty_matrix_core"), 1)
                    .inputItems(gt(voltage + "_bender"), 1)
                    .inputItems(gt(voltage + "_extruder"), 1)
                    .inputItems(gt(voltage + "_compressor"), 1)
                    .inputItems(gt(voltage + "_forge_hammer"), 1)
                    .inputItems(gt(voltage + "_forming_press"), 1)
                    .inputItems(gt(voltage + "_packer"), 1)
                    .outputItems(item(voltage + "_forming_matrix_processing_core"), 6)
                    .EUt(30).duration(200)
                    .save(p);

            assembler(voltage + "_cutting_core")
                    .inputItems(item("empty_matrix_core"), 1)
                    .inputItems(gt(voltage + "_cutter"), 1)
                    .inputItems(gt(voltage + "_lathe"), 1)
                    .inputItems(gt(voltage + "_wiremill"), 1)
                    .outputItems(item(voltage + "_cutting_matrix_processing_core"), 3)
                    .EUt(30).duration(200)
                    .save(p);
        }
    }

    private static void singleCore(Consumer<FinishedRecipe> p, String voltage, String process, String machine) {
        assembler(voltage + "_" + process + "_core")
                .inputItems(item("empty_matrix_core"), 1)
                .inputItems(gt(voltage + "_" + machine), 1)
                .outputItems(item(voltage + "_" + process + "_matrix_processing_core"), 1)
                .EUt(30).duration(200)
                .save(p);
    }

    private static void monitors(Consumer<FinishedRecipe> p) {
        String[][] tiers = {
                { "basic", "hv", "stainless_steel_frame" },
                { "advanced", "ev", "titanium_frame" },
                { "elite", "iv", "tungsten_steel_frame" },
                { "ultimate", "luv", "hsss_frame" }
        };
        for (String[] tier : tiers) {
            String level = tier[0];
            String voltage = tier[1];
            assembler(level + "_monitor")
                    .inputItems(item("empty_matrix_core"), 1)
                    .inputItems(gt(tier[2]), 1)
                    .inputItems(item("integration_component"), 1)
                    .inputItems(gt(voltage + "_sensor"), 1)
                    .outputItems(item(level + "_matrix_monitor_core"), 1)
                    .EUt(30).duration(400)
                    .save(p);

            assembler(level + "_monitor_extend")
                    .inputItems(item(level + "_matrix_monitor_core"), 1)
                    .inputItems(ae2("view_cell"), 1)
                    .outputItems(item(level + "_matrix_monitor_core_extend"), 1)
                    .EUt(30).duration(200)
                    .save(p);
        }
    }

    private static void extensions(Consumer<FinishedRecipe> p) {
        crafting("extension_upgrade", item("extension_upgrade"),
                Ingredient.of(ae2("fluix_upgrade_smithing_template")),
                Ingredient.of(item("integration_component")), p);

        assembler("extend_pattern_provider")
                .inputItems(item("extension_upgrade"), 1)
                .inputItems(item("matrix_pattern_provider_core"), 2)
                .outputItems(item("matrix_pattern_provider_core_extend"), 1)
                .EUt(30).duration(200).save(p);

        for (String voltage : VOLTAGES) {
            assembler(voltage + "_speed_core_extend")
                    .inputItems(item("extension_upgrade"), 1)
                    .inputItems(item(voltage + "_matrix_speed_core"), 2)
                    .outputItems(item(voltage + "_matrix_speed_core_extend"), 1)
                    .EUt(30).duration(200).save(p);
        }

        for (String voltage : VOLTAGES) {
            for (String process : PROCESSES) {
                assembler(voltage + "_" + process + "_core_extend")
                        .inputItems(item("extension_upgrade"), 1)
                        .inputItems(item(voltage + "_" + process + "_matrix_processing_core"), 2)
                        .outputItems(item(voltage + "_" + process + "_matrix_processing_core_extend"), 1)
                        .EUt(30).duration(200).save(p);
            }
        }
    }

    private static void misc(Consumer<FinishedRecipe> p) {
        assembler("active_transformer")
                .inputItems(item("integration_component"), 1)
                .inputItems(gt("active_transformer"), 1)
                .outputItems(item("matrix_active_transformer"), 1)
                .EUt(30).duration(200).save(p);

        assembler("cleanroom")
                .inputItems(item("integration_component"), 1)
                .inputItems(gt("cleanroom"), 1)
                .outputItems(item("matrix_cleanroom"), 1)
                .EUt(30).duration(200).save(p);

        assembler("filter_casing")
                .inputItems(item("integration_component"), 1)
                .inputItems(gt("filter_casing"), 1)
                .outputItems(item("matrix_filter_casing"), 1)
                .EUt(30).duration(200).save(p);

        assembler("sterile_filter_casing")
                .inputItems(item("integration_component"), 1)
                .inputItems(gt("sterilizing_filter_casing"), 1)
                .outputItems(item("matrix_sterile_filter_casing"), 1)
                .EUt(30).duration(200).save(p);

        // 指南书：普通工作台一本 + 一个组件，保证生存模式不依赖创造标签页也能拿到
        crafting("guide", item("guide"),
                Ingredient.of(net.minecraft.world.item.Items.BOOK),
                Ingredient.of(item("integration_component")), p);
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private static GTRecipeBuilder assembler(String id) {
        return GTRecipeTypes.ASSEMBLER_RECIPES.recipeBuilder(GTAIMod.id(id));
    }

    private static void crafting(String id, Item output, Ingredient first, Ingredient second,
            Consumer<FinishedRecipe> provider) {
        var builder = ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, output)
                .requires(first)
                .unlockedBy("has_" + id, net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance
                        .hasItems(output));
        if (second != null) {
            builder.requires(second);
        }
        builder.save(provider, GTAIMod.id(id));
    }

    private static Item item(String path) {
        Item value = ForgeRegistries.ITEMS.getValue(GTAIMod.id(path));
        if (value == null) {
            throw new IllegalStateException("Missing gtai item: " + path);
        }
        return value;
    }

    private static Item ae2(String path) {
        Item value = ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath("ae2", path));
        if (value == null) {
            throw new IllegalStateException("Missing AE2 item: " + path);
        }
        return value;
    }

    private static Item gt(String path) {
        Item value = ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath("gtceu", path));
        if (value == null) {
            throw new IllegalStateException("Missing GT item: " + path);
        }
        return value;
    }

    private static FluidStack fluid(String path, int amount) {
        Fluid fluid = ForgeRegistries.FLUIDS.getValue(ResourceLocation.fromNamespaceAndPath("gtceu", path));
        if (fluid == null) {
            throw new IllegalStateException("Missing GT fluid: " + path);
        }
        return new FluidStack(fluid, amount);
    }
}
