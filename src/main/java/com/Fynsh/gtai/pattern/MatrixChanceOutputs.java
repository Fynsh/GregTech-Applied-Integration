package com.Fynsh.gtai.pattern;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.fluids.FluidStack;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.chance.boost.ChanceBoostFunction;
import com.gregtechceu.gtceu.api.recipe.chance.logic.ChanceLogic;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.IntProviderIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredient;

/**
 * GT 配方产物在矩阵里的视图：实际结算、第一样板产物、切换后倍增产物。
 *
 * <p><b>实际结算</b>（{@link #roll}）以 GT 配方的真实产物为准，路径与 GT 自己的
 * {@code RecipeRunner} 保持一致：概率逻辑取配方的 {@code outputChanceLogics}，概率加成取配方类型的
 * {@code chanceFunction}，配方等级用 {@link RecipeHelper#getPreOCRecipeEuTier}，机器等级用核心电压。
 * 因此概率副产物只在摇中时出现。</p>
 *
 * <p><b>第一样板</b>（{@link #firstPatternOutputs}）：原配方主产物在前，全部副产物紧随其后，
 * 数量为配方标称值；AE 只把主产物用于下单，副产物作为额外产出。</p>
 *
 * <p><b>切换后样板</b>（{@link #switchedOutputs}）：AE 轮询到的概率产物作为主产物（1 份，保底），
 * 原配方主产物与其余产物按 {@code N = ceil(1 / p)} 倍增，用于让副产物可被 AE 下单。</p>
 *
 * <p>区间数量产物（{@link IntProviderIngredient}）按标称数量进入第一样板；保底计算只针对
 * 概率产物。</p>
 */
public final class MatrixChanceOutputs {

    private MatrixChanceOutputs() {
    }

    /**
     * 结算一条 GT 配方的单次物品/流体产物（含概率副产物）。
     *
     * @param recipe      实际配方；为 {@code null} 时返回空列表
     * @param machineTier 运行该配方的机器等级（矩阵核心的电压等级，GT 编号：LV=1…）
     */
    public static List<GenericStack> roll(@Nullable GTRecipe recipe, int machineTier) {
        if (recipe == null) {
            return List.of();
        }

        int recipeTier = RecipeHelper.getPreOCRecipeEuTier(recipe);
        // 与 GT RecipeRunner 一致：加成函数由配方类型声明；万一缺失则退化为不加成。
        ChanceBoostFunction boost = recipe.getType() == null ? null : recipe.getType().getChanceFunction();
        if (boost == null) {
            boost = ChanceBoostFunction.NONE;
        }
        int machineLevel = Math.max(recipeTier, machineTier);

        Map<AEKey, Long> merged = new LinkedHashMap<>();
        for (Map.Entry<RecipeCapability<?>, List<Content>> entry : recipe.outputs.entrySet()) {
            RecipeCapability<?> capability = entry.getKey();
            if (!isSupported(capability)) {
                // AE 只认识物品与流体；能量等其它输出类型不进入 ME。
                continue;
            }
            List<Content> contents = entry.getValue();
            if (contents == null || contents.isEmpty()) {
                continue;
            }
            ChanceLogic logic = recipe.getChanceLogicForCapability(capability, IO.OUT, false);
            if (logic == ChanceLogic.NONE) {
                continue;
            }
            // rolls = 1：一个矩阵任务只跑一遍这条配方（并行由多个任务承担）。
            List<Content> rolled = logic.roll(capability, contents, boost, recipeTier, machineLevel, 1);
            for (Content content : rolled) {
                add(merged, capability, content, true);
            }
        }
        return toStacks(merged);
    }

    /**
     * 结算一次保底批次的产物：跑 {@code runs} 次，并把目标副产物补到样板声明的数量。
     *
     * <p>补足发生在“N 次全都没摇中”时，等价于常见游戏里的保底；多摇到的副产物保留为额外产出。</p>
     */
    public static List<GenericStack> rollBatch(@Nullable GTRecipe recipe, int machineTier, int runs,
            @Nullable GenericStack target) {
        if (recipe == null) {
            return List.of();
        }
        int clampedRuns = Math.max(1, runs);
        Map<AEKey, Long> merged = new LinkedHashMap<>();
        for (int i = 0; i < clampedRuns; i++) {
            for (GenericStack stack : roll(recipe, machineTier)) {
                if (stack != null && stack.what() != null && stack.amount() > 0L) {
                    merge(merged, stack.what(), stack.amount());
                }
            }
        }
        if (target != null && target.what() != null && target.amount() > 0L) {
            // 契约要求“目标 key 的总量”达到样板声明值：确定产物 × N + 1 份目标。
            // 目标 key 可能同时是确定产物，所以不能只比较 target.amount()。
            long wanted = 0L;
            for (GenericStack stack : expectedPatternOutputs(recipe, target, clampedRuns)) {
                if (target.what().equals(stack.what())) {
                    wanted = stack.amount();
                    break;
                }
            }
            long have = merged.getOrDefault(target.what(), 0L);
            if (wanted > have) {
                merge(merged, target.what(), wanted - have);
            }
        }
        return toStacks(merged);
    }

    /**
     * 配方里“确定会产出”的物品/流体，供 AE 样板声明。
     *
     * <p>只取未受概率影响的内容；区间数量产物（随机数量）同样排除。结果已按 AEKey 合并。</p>
     */
    public static List<GenericStack> deterministicStacks(@Nullable GTRecipe recipe) {
        if (recipe == null) {
            return List.of();
        }
        Map<AEKey, Long> merged = new LinkedHashMap<>();
        for (Map.Entry<RecipeCapability<?>, List<Content>> entry : recipe.outputs.entrySet()) {
            RecipeCapability<?> capability = entry.getKey();
            if (!isSupported(capability) || entry.getValue() == null) {
                continue;
            }
            // AND/FIRST/XOR 会让“确定产物”也依赖其它概率内容是否通过，AE 无法按确定契约声明；
            // 这类产物只在执行时按 GT 逻辑结算，作为额外产出，不进入样板与保底。
            if (recipe.getChanceLogicForCapability(capability, IO.OUT, false) != ChanceLogic.OR) {
                continue;
            }
            for (Content content : entry.getValue()) {
                // 必须是 100% 产出：chance == 0 表示“永不产出”，不能当成确定产物。
                if (content == null || content.maxChance <= 0 || content.chance < content.maxChance) {
                    continue;
                }
                Object raw = content.getContent();
                if (raw instanceof IntProviderIngredient) {
                    // 随机数量无法被 AE 规划，执行时算额外产出。
                    continue;
                }
                add(merged, capability, content, false);
            }
        }
        return toStacks(merged);
    }

    /**
     * 目标副产物对应的保底批次次数 {@code N = ceil(maxChance / chance)}。
     *
     * <p>目标必须是该配方唯一一条概率内容，且数量必须等于该内容一次成功产出的真实数量
     * （物品数量 / 流体 mB）；不满足时返回 {@code -1}，调用方应拒绝保底样板。</p>
     */
    public static int batchRuns(@Nullable GTRecipe recipe, @Nullable GenericStack target) {
        if (recipe == null || target == null || target.what() == null || target.amount() <= 0L) {
            return -1;
        }
        int matches = 0;
        Content matched = null;
        for (Map.Entry<RecipeCapability<?>, List<Content>> entry : recipe.outputs.entrySet()) {
            RecipeCapability<?> capability = entry.getKey();
            if (!isSupported(capability) || entry.getValue() == null) {
                continue;
            }
            if (recipe.getChanceLogicForCapability(capability, IO.OUT, false) != ChanceLogic.OR) {
                continue;
            }
            for (Content content : entry.getValue()) {
                if (content == null || !content.isChanced()) {
                    continue;
                }
                Object raw = content.getContent();
                AEKey key = firstKey(capability, raw);
                if (key != null && key.equals(target.what())) {
                    matches++;
                    matched = content;
                }
            }
        }
        if (matches != 1 || matched == null) {
            return -1;
        }
        int amount = contentAmountOf(matched);
        if (amount <= 0 || target.amount() != amount) {
            return -1;
        }
        int chance = matched.chance;
        int maxChance = matched.maxChance;
        if (chance <= 0 || maxChance <= 0 || chance >= maxChance) {
            return -1;
        }
        long runs = (maxChance + (long) chance - 1L) / chance;
        return runs > Integer.MAX_VALUE ? -1 : (int) runs;
    }

    /**
     * 保底目标一次成功产出应有多少数量；目标不是该配方的概率产物时返回 {@code -1}。
     *
     * <p>编码时用它把网络包/样板里的数量归一化为配方真实数量，避免被改 NBT 放大。</p>
     */
    public static int batchTargetAmount(@Nullable GTRecipe recipe, @Nullable GenericStack target) {
        if (recipe == null || target == null || target.what() == null) {
            return -1;
        }
        int matches = 0;
        int amount = -1;
        for (Map.Entry<RecipeCapability<?>, List<Content>> entry : recipe.outputs.entrySet()) {
            RecipeCapability<?> capability = entry.getKey();
            if (!isSupported(capability) || entry.getValue() == null) {
                continue;
            }
            if (recipe.getChanceLogicForCapability(capability, IO.OUT, false) != ChanceLogic.OR) {
                continue;
            }
            for (Content content : entry.getValue()) {
                if (content == null || !content.isChanced()) {
                    continue;
                }
                AEKey key = firstKey(capability, content.getContent());
                if (key != null && key.equals(target.what())) {
                    matches++;
                    amount = contentAmountOf(content);
                }
            }
        }
        return matches == 1 ? amount : -1;
    }

    /**
     * 一张样板应当声明的产物：{@code runs × 确定产物}，保底样板再额外声明 1 份目标副产物。
     */
    public static List<GenericStack> expectedPatternOutputs(@Nullable GTRecipe recipe, @Nullable GenericStack target,
            int runs) {
        if (recipe == null) {
            return List.of();
        }
        int clampedRuns = Math.max(1, runs);
        Map<AEKey, Long> merged = new LinkedHashMap<>();
        for (GenericStack stack : deterministicStacks(recipe)) {
            long amount;
            try {
                amount = Math.multiplyExact(stack.amount(), (long) clampedRuns);
            } catch (ArithmeticException e) {
                amount = Long.MAX_VALUE;
            }
            merge(merged, stack.what(), amount);
        }
        if (target != null && target.what() != null && target.amount() > 0L) {
            // 契约固定为“一次成功产出的真实数量”；调用方已按配方归一化，避免被改 NBT 放大。
            merge(merged, target.what(), target.amount());
        }
        return toStacks(merged);
    }

    /** 第一样板应声明的全部产物：原配方主产物在前，其余产物按配方顺序。 */
    public static List<GenericStack> firstPatternOutputs(@Nullable GTRecipe recipe) {
        List<GenericStack> outputs = allOutputStacks(recipe);
        GenericStack main = firstMainStack(recipe);
        if (main == null || outputs.isEmpty()) {
            return outputs;
        }
        for (int i = 0; i < outputs.size(); i++) {
            if (outputs.get(i).what().equals(main.what())) {
                if (i != 0) {
                    GenericStack stack = outputs.remove(i);
                    outputs.add(0, stack);
                }
                break;
            }
        }
        return outputs;
    }

    /** 配方的全部物品/流体产物（包含概率产物与区间数量产物），物品在前、流体在后。 */
    public static List<GenericStack> allOutputStacks(@Nullable GTRecipe recipe) {
        if (recipe == null) {
            return List.of();
        }
        List<GenericStack> outputs = new ArrayList<>();
        collectOutputs(recipe, ItemRecipeCapability.CAP, outputs);
        collectOutputs(recipe, FluidRecipeCapability.CAP, outputs);
        return outputs;
    }

    private static void collectOutputs(GTRecipe recipe, RecipeCapability<?> capability, List<GenericStack> outputs) {
        List<Content> contents = recipe.outputs.get(capability);
        if (contents == null) {
            return;
        }
        for (Content content : contents) {
            GenericStack stack = contentStack(capability, content);
            if (stack != null) {
                outputs.add(stack);
            }
        }
    }

    /** 原配方主产物：物品输出的第一项；没有物品输出时取流体的第一项。 */
    @Nullable
    public static GenericStack firstMainStack(@Nullable GTRecipe recipe) {
        if (recipe == null) {
            return null;
        }
        GenericStack item = firstOutput(recipe, ItemRecipeCapability.CAP);
        return item != null ? item : firstOutput(recipe, FluidRecipeCapability.CAP);
    }

    @Nullable
    private static GenericStack firstOutput(GTRecipe recipe, RecipeCapability<?> capability) {
        List<Content> contents = recipe.outputs.get(capability);
        if (contents == null) {
            return null;
        }
        for (Content content : contents) {
            GenericStack stack = contentStack(capability, content);
            if (stack != null) {
                return stack;
            }
        }
        return null;
    }

    /**
     * 按 AE 轮询后的实际产物队列顺序构造切换后样板。
     *
     * <p>AE 的轮询是整体左移：{@code [主, 副1, 副2] -> [副1, 副2, 主]}。
     * 样板顺序必须跟着队列走，否则看起来会像主产物与第一副产物互换，下一次轮询也会错位。</p>
     *
     * <p><b>数量只从配方标称值取一次</b>：槽位里的数量可能已经是上一次切换后的倍增结果，
     * 如果直接再乘 N 会变成 8×8、128 之类的累乘。这里只用队列的物品种类与顺序，
     * 每种产物的基础数量重新从配方读取，再乘本次 N。</p>
     */
    public static List<GenericStack> switchedOutputsInQueueOrder(@Nullable GTRecipe recipe,
            List<GenericStack> queue, GenericStack target, int runs) {
        List<GenericStack> outputs = new ArrayList<>();
        for (int i = 0; i < queue.size(); i++) {
            GenericStack stack = queue.get(i);
            if (stack == null || stack.what() == null) {
                continue;
            }
            if (i == 0) {
                // AE 轮询后的新主产物：保底 1 份（数量取配方一次真实产出）
                outputs.add(new GenericStack(target.what(), Math.max(1L, target.amount())));
                continue;
            }
            GenericStack nominal = nominalOutput(recipe, stack.what());
            if (nominal != null) {
                outputs.add(scale(nominal, runs));
            }
        }
        if (outputs.isEmpty()) {
            outputs.add(new GenericStack(target.what(), Math.max(1L, target.amount())));
        }
        return outputs;
    }

    /** 配方中该产物的标称数量（一次配方的基础产出），不读取样板/槽位里的当前数量。 */
    @Nullable
    private static GenericStack nominalOutput(@Nullable GTRecipe recipe, AEKey key) {
        for (GenericStack stack : allOutputStacks(recipe)) {
            if (stack != null && key.equals(stack.what())) {
                return stack;
            }
        }
        return null;
    }

    /**
     * 切换后样板应声明的产物：选中的概率产物在前（1 份，保底），原配方主产物与其余产物按次数倍增。
     */
    public static List<GenericStack> switchedOutputs(@Nullable GTRecipe recipe, GenericStack target,
            GenericStack firstMain, int runs) {
        List<GenericStack> outputs = new ArrayList<>();
        outputs.add(new GenericStack(target.what(), Math.max(1L, target.amount())));
        outputs.add(scale(firstMain, runs));
        if (recipe == null) {
            return outputs;
        }

        boolean targetSkipped = false;
        boolean mainSkipped = false;
        for (Map.Entry<RecipeCapability<?>, List<Content>> entry : recipe.outputs.entrySet()) {
            RecipeCapability<?> capability = entry.getKey();
            if (!isSupported(capability) || entry.getValue() == null) {
                continue;
            }
            for (Content content : entry.getValue()) {
                GenericStack stack = contentStack(capability, content);
                if (stack == null) {
                    continue;
                }
                if (!targetSkipped && content.isChanced() && stack.what().equals(target.what())) {
                    targetSkipped = true;
                    continue;
                }
                if (!mainSkipped && content.maxChance > 0 && content.chance >= content.maxChance
                        && stack.what().equals(firstMain.what())) {
                    mainSkipped = true;
                    continue;
                }
                outputs.add(scale(stack, runs));
            }
        }
        return outputs;
    }

    /** 目标概率产物的原始几率。 */
    @Nullable
    public static BatchChance batchChance(@Nullable GTRecipe recipe, @Nullable GenericStack target) {
        if (recipe == null || target == null || target.what() == null) {
            return null;
        }
        for (Map.Entry<RecipeCapability<?>, List<Content>> entry : recipe.outputs.entrySet()) {
            RecipeCapability<?> capability = entry.getKey();
            if (!isSupported(capability) || entry.getValue() == null) {
                continue;
            }
            if (recipe.getChanceLogicForCapability(capability, IO.OUT, false) != ChanceLogic.OR) {
                continue;
            }
            for (Content content : entry.getValue()) {
                if (content == null || !content.isChanced()) {
                    continue;
                }
                AEKey key = firstKey(capability, content.getContent());
                if (key != null && key.equals(target.what())) {
                    return new BatchChance(content.chance, content.maxChance);
                }
            }
        }
        return null;
    }

    /** 把输入按次数倍增；溢出时返回 {@code null}。 */
    @Nullable
    public static List<GenericStack> multiplyInputs(List<GenericStack> stacks, int factor) {
        if (factor <= 1) {
            return stacks;
        }
        List<GenericStack> result = new ArrayList<>(stacks.size());
        for (GenericStack stack : stacks) {
            if (stack == null || stack.what() == null || stack.amount() <= 0L) {
                continue;
            }
            long amount;
            try {
                amount = Math.multiplyExact(stack.amount(), (long) factor);
            } catch (ArithmeticException e) {
                return null;
            }
            if (amount <= 0L) {
                return null;
            }
            result.add(new GenericStack(stack.what(), amount));
        }
        return result;
    }

    @Nullable
    private static GenericStack contentStack(RecipeCapability<?> capability, @Nullable Content content) {
        if (content == null) {
            return null;
        }
        Object raw = content.getContent();
        if (raw == null) {
            return null;
        }
        AEKey key = firstKey(capability, raw);
        int amount = contentAmountFor(raw);
        return key == null || amount <= 0 ? null : new GenericStack(key, amount);
    }

    private static GenericStack scale(GenericStack stack, int factor) {
        long amount;
        try {
            amount = Math.multiplyExact(stack.amount(), (long) Math.max(1, factor));
        } catch (ArithmeticException e) {
            amount = Long.MAX_VALUE;
        }
        return new GenericStack(stack.what(), amount);
    }

    private static boolean isSupported(RecipeCapability<?> capability) {
        return capability == ItemRecipeCapability.CAP || capability == FluidRecipeCapability.CAP;
    }

    private static void add(Map<AEKey, Long> merged, RecipeCapability<?> capability, @Nullable Content content,
            boolean includeRanged) {
        if (content == null) {
            return;
        }
        Object raw = content.getContent();
        if (raw == null) {
            return;
        }
        if (capability == ItemRecipeCapability.CAP) {
            addItems(merged, raw, includeRanged);
        } else if (capability == FluidRecipeCapability.CAP) {
            addFluids(merged, raw);
        }
    }

    /** 物品输出可能是 ItemStack，也可能是带数量的 Ingredient（GT 的概率数量/区间数量产物）。 */
    private static void addItems(Map<AEKey, Long> merged, Object raw, boolean includeRanged) {
        if (raw instanceof ItemStack stack) {
            addItem(merged, stack, stack.getCount());
            return;
        }
        if (raw instanceof SizedIngredient sized) {
            ItemStack[] items = sized.getItems();
            if (items.length > 0) {
                addItem(merged, items[0], sized.getAmount());
            }
            return;
        }
        if (raw instanceof IntProviderIngredient ranged) {
            if (!includeRanged) {
                return;
            }
            ItemStack[] items = ranged.getItems();
            if (items.length == 0) {
                return;
            }
            // 与 GT 的显示/结算口径一致：优先用已采样数量，没有采样时取下界。
            int count = ranged.getSampledCount();
            if (count <= 0) {
                count = ranged.getCountProvider().getMinValue();
            }
            addItem(merged, items[0], count);
            return;
        }
        if (raw instanceof Ingredient ingredient) {
            ItemStack[] items = ingredient.getItems();
            if (items.length > 0) {
                addItem(merged, items[0], 1);
            }
        }
    }

    /** 流体输出可能是 FluidStack，也可能是 FluidIngredient。 */
    private static void addFluids(Map<AEKey, Long> merged, Object raw) {
        if (raw instanceof FluidStack stack) {
            addFluid(merged, stack, stack.getAmount());
            return;
        }
        if (raw instanceof FluidIngredient ingredient) {
            FluidStack[] stacks = ingredient.getStacks();
            if (stacks.length > 0) {
                addFluid(merged, stacks[0], ingredient.getAmount());
            }
        }
    }

    /** 一条输出内容“一次成功产出”的真实数量（物品数量 / 流体 mB）。 */
    private static int contentAmountOf(@Nullable Content content) {
        return content == null ? -1 : contentAmountFor(content.getContent());
    }

    private static int contentAmountFor(@Nullable Object raw) {
        if (raw == null) {
            return -1;
        }
        if (raw instanceof ItemStack stack) {
            return stack.isEmpty() ? -1 : stack.getCount();
        }
        if (raw instanceof SizedIngredient sized) {
            return sized.getAmount();
        }
        if (raw instanceof IntProviderIngredient ranged) {
            int count = ranged.getSampledCount();
            return count > 0 ? count : ranged.getCountProvider().getMinValue();
        }
        if (raw instanceof Ingredient) {
            return 1;
        }
        if (raw instanceof FluidStack stack) {
            return stack.isEmpty() ? -1 : stack.getAmount();
        }
        if (raw instanceof FluidIngredient ingredient) {
            return ingredient.getAmount();
        }
        return -1;
    }

    @Nullable
    private static AEKey firstKey(RecipeCapability<?> capability, @Nullable Object raw) {
        if (raw == null) {
            return null;
        }
        if (capability == ItemRecipeCapability.CAP) {
            if (raw instanceof ItemStack stack) {
                return stack.isEmpty() ? null : AEItemKey.of(stack);
            }
            if (raw instanceof Ingredient ingredient) {
                ItemStack[] items = ingredient.getItems();
                return items.length == 0 || items[0].isEmpty() ? null : AEItemKey.of(items[0]);
            }
            return null;
        }
        if (raw instanceof FluidStack stack) {
            return stack.isEmpty() ? null : AEFluidKey.of(stack);
        }
        if (raw instanceof FluidIngredient ingredient) {
            FluidStack[] stacks = ingredient.getStacks();
            return stacks.length == 0 || stacks[0].isEmpty() ? null : AEFluidKey.of(stacks[0]);
        }
        return null;
    }

    private static void addItem(Map<AEKey, Long> merged, @Nullable ItemStack stack, int count) {
        if (stack == null || stack.isEmpty() || count <= 0) {
            return;
        }
        AEItemKey key = AEItemKey.of(stack);
        if (key != null) {
            merge(merged, key, count);
        }
    }

    private static void addFluid(Map<AEKey, Long> merged, @Nullable FluidStack stack, int amount) {
        if (stack == null || stack.isEmpty() || amount <= 0) {
            return;
        }
        AEFluidKey key = AEFluidKey.of(stack);
        if (key != null) {
            merge(merged, key, amount);
        }
    }

    private static void merge(Map<AEKey, Long> merged, AEKey key, long amount) {
        if (key == null || amount <= 0L) {
            return;
        }
        merged.merge(key, amount, MatrixChanceOutputs::saturatedAdd);
    }

    private static List<GenericStack> toStacks(Map<AEKey, Long> merged) {
        List<GenericStack> outputs = new ArrayList<>(merged.size());
        for (Map.Entry<AEKey, Long> entry : merged.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0L) {
                outputs.add(new GenericStack(entry.getKey(), entry.getValue()));
            }
        }
        return outputs;
    }

    private static long saturatedAdd(long left, long right) {
        try {
            return Math.addExact(left, right);
        } catch (ArithmeticException e) {
            return Long.MAX_VALUE;
        }
    }

    /** 目标概率产物的原始几率（chance / maxChance）。 */
    public record BatchChance(int chance, int maxChance) {
    }
}
