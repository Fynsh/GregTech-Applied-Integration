package com.Fynsh.gtai.pattern;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;

/**
 * 样板产物与“当前应声明产物”的严格比对。
 *
 * <p>样板分两种结构：</p>
 * <ul>
 *   <li>第一样板：原配方主产物在前，全部副产物紧随其后
 *       （{@link MatrixChanceOutputs#firstPatternOutputs}）；</li>
 *   <li>切换后样板：选中的概率产物在前（1 份），原配方主产物与其余产物按次数倍增
 *       （{@link MatrixChanceOutputs#switchedOutputs}）。</li>
 * </ul>
 *
 * <p>不一致的样板会被标记为 {@link MatrixPatternStatus#PATTERN_OUTDATED}，要求重新编码。</p>
 *
 * <p>输入侧仍然不校验：JEI 编码样板时会去掉“不消耗”的物品（模具、催化剂等），
 * 样板输入天然可能只是配方输入的子集。</p>
 */
public final class MatrixRecipeMatcher {

    private MatrixRecipeMatcher() {
    }

    /** 样板声明的产物是否与配方当前应声明的产物完全一致。 */
    public static boolean matchesOutputs(@Nullable GTRecipe recipe, @Nullable GenericStack target,
            @Nullable GenericStack firstMain, int runs, @Nullable GenericStack[] actual) {
        if (recipe == null || actual == null) {
            return false;
        }
        List<GenericStack> expected;
        if (target == null) {
            expected = MatrixChanceOutputs.firstPatternOutputs(recipe);
        } else {
            if (firstMain == null) {
                return false;
            }
            expected = MatrixChanceOutputs.switchedOutputs(recipe, target, firstMain, Math.max(1, runs));
        }
        return sameStacks(actual, expected);
    }

    /** 多重集合比较：同 AEKey 合并数量后逐项相等，忽略 null/非正数量。 */
    private static boolean sameStacks(GenericStack[] actual, List<GenericStack> expected) {
        Map<AEKey, Long> actualMap = new HashMap<>();
        for (GenericStack stack : actual) {
            if (stack == null || stack.what() == null || stack.amount() <= 0L) {
                continue;
            }
            actualMap.merge(stack.what(), stack.amount(), Long::sum);
        }

        Map<AEKey, Long> expectedMap = new HashMap<>();
        for (GenericStack stack : expected) {
            if (stack == null || stack.what() == null || stack.amount() <= 0L) {
                continue;
            }
            expectedMap.merge(stack.what(), stack.amount(), Long::sum);
        }
        return actualMap.equals(expectedMap);
    }
}
