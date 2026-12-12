package com.Fynsh.gtai.pattern;

import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.GenericStack;
import appeng.crafting.pattern.AEProcessingPattern;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;

/**
 * 构造“第一样板”与“切换后样板”的纯数据逻辑。
 *
 * <p>第一样板：原配方主产物在前，全部副产物紧随其后，不写批次 NBT（因此无 tooltip）。</p>
 *
 * <p>切换后样板：本次轮询到的概率产物为 AE 主产物（1 份，保底），原配方主产物与其余产物
 * 按 {@code N = ceil(1 / p)} 倍增，并写入批次 NBT 供 tooltip 与执行器使用。</p>
 */
public final class SwitchedPatternBuilder {

    private static final Logger LOGGER = LogUtils.getLogger();

    private SwitchedPatternBuilder() {
    }

    /** 构造第一样板；失败返回 {@code null}。 */
    @Nullable
    public static ItemStack first(Level level, GTRecipe recipe, GtaiPatternKind kind, ResourceLocation recipeType,
            ResourceLocation recipeId, List<GenericStack> baseInputs) {
        List<GenericStack> outputs = MatrixChanceOutputs.firstPatternOutputs(recipe);
        if (outputs.isEmpty() || outputs.size() > AEProcessingPattern.MAX_OUTPUT_SLOTS) {
            return null;
        }
        return encode(level, kind, recipeType, recipeId, baseInputs, baseInputs, outputs, null, null, 0, 0, 0);
    }

    /**
     * 构造切换后样板。
     *
     * @param queue       AE 轮询后的实际产物队列（第一项是新主产物）
     * @param baseInputs  每次配方的基础输入
     * @return 切换后样板；无法切换时返回 {@code null}（调用方保留 AE 原样板）
     */
    @Nullable
    public static ItemStack switched(Level level, GTRecipe recipe, GtaiPatternKind kind, ResourceLocation recipeType,
            ResourceLocation recipeId, List<GenericStack> queue, List<GenericStack> baseInputs) {
        GenericStack firstMain = MatrixChanceOutputs.firstMainStack(recipe);
        GenericStack newMain = queue.isEmpty() ? null : queue.get(0);
        if (firstMain == null || newMain == null || newMain.what() == null) {
            return null;
        }
        // 轮询回到原配方主产物：还原成第一样板（无 tooltip、无批次）
        if (newMain.what().equals(firstMain.what())) {
            return first(level, recipe, kind, recipeType, recipeId, baseInputs);
        }

        int targetAmount = MatrixChanceOutputs.batchTargetAmount(recipe, newMain);
        if (targetAmount <= 0) {
            return null;
        }
        GenericStack target = new GenericStack(newMain.what(), targetAmount);
        int runs = MatrixChanceOutputs.batchRuns(recipe, target);
        if (runs <= 1) {
            return null;
        }
        MatrixChanceOutputs.BatchChance chance = MatrixChanceOutputs.batchChance(recipe, target);
        if (chance == null) {
            return null;
        }

        List<GenericStack> outputs = MatrixChanceOutputs.switchedOutputsInQueueOrder(recipe, queue, target, runs);
        if (outputs.isEmpty() || outputs.size() > AEProcessingPattern.MAX_OUTPUT_SLOTS) {
            return null;
        }
        List<GenericStack> inputs = MatrixChanceOutputs.multiplyInputs(baseInputs, runs);
        if (inputs == null || inputs.isEmpty()) {
            return null;
        }
        return encode(level, kind, recipeType, recipeId, inputs, baseInputs, outputs, target, firstMain,
                runs, chance.chance(), chance.maxChance());
    }

    @Nullable
    private static ItemStack encode(Level level, GtaiPatternKind kind, ResourceLocation recipeType,
            ResourceLocation recipeId, List<GenericStack> patternInputs, List<GenericStack> baseInputs,
            List<GenericStack> outputs, @Nullable GenericStack target, @Nullable GenericStack firstMain,
            int runs, int chance, int maxChance) {
        GtaiPatternItem item = GtaiPatternItems.item(kind);
        if (item == null) {
            return null;
        }
        ItemStack encoded;
        try {
            encoded = item.encode(recipeType, recipeId,
                    patternInputs.toArray(new GenericStack[0]),
                    outputs.toArray(new GenericStack[0]));
        } catch (RuntimeException e) {
            LOGGER.warn("Failed to build GT pattern {} for recipe {}", kind.path(), recipeId, e);
            return null;
        }
        if (target != null && firstMain != null) {
            GtaiPatternData.writeSwitch(encoded, runs, target, firstMain, baseInputs, chance, maxChance);
        }
        if (encoded.isEmpty() || PatternDetailsHelper.decodePattern(encoded, level) == null) {
            LOGGER.warn("Refusing to build pattern {} for {}: the recipe could not be validated",
                    kind.path(), recipeId);
            return null;
        }
        return encoded;
    }
}
