package com.Fynsh.gtai.pattern;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;

/**
 * 新样板 NBT 中记录的“配方来源”与“切换后样板”信息。
 *
 * <p>处理样板本身只保存物品／流体快照，无法判断快照对应的配方是否还存在，也无法表达
 * “这张样板是按哪个保底目标倍增的”。这里额外记录：</p>
 * <ul>
 *   <li>{@value #TAG_RECIPE_TYPE} / {@value #TAG_RECIPE_ID}：配方来源，用于失效检测；</li>
 *   <li>{@value #TAG_BATCH_RUNS} / {@value #TAG_BATCH_TARGET}：切换后样板的倍增次数与目标主产物；</li>
 *   <li>{@value #TAG_FIRST_MAIN}：第一样板配方主产物，用于 tooltip 与再次切换；</li>
 *   <li>{@value #TAG_BATCH_CHANCE} / {@value #TAG_BATCH_CHANCE_MAX}：目标概率产物的原始几率；</li>
 *   <li>{@value #TAG_BASE_INPUTS}：每次配方的基础输入，多次切换时据此重新倍增。</li>
 * </ul>
 *
 * <p>第一样板没有批次键，因此不会显示任何本模组 tooltip。</p>
 */
public final class GtaiPatternData {

    /** 配方类型 id，例如 {@code gtceu:assembler}。 */
    public static final String TAG_RECIPE_TYPE = "gtai:recipe_type";

    /** 配方 id，例如 {@code gtceu:assembler/circuit_board}。 */
    public static final String TAG_RECIPE_ID = "gtai:recipe_id";

    /** 保底批次的配方执行次数；普通样板没有该键。 */
    public static final String TAG_BATCH_RUNS = "gtai:batch_runs";

    /** 保底批次必得的副产物（{@link GenericStack} 标签）；普通样板没有该键。 */
    public static final String TAG_BATCH_TARGET = "gtai:batch_target";

    /** 切换后样板里原配方主产物（{@link GenericStack} 标签）。 */
    public static final String TAG_FIRST_MAIN = "gtai:first_main";

    /** 目标概率产物的几率分子。 */
    public static final String TAG_BATCH_CHANCE = "gtai:batch_chance";

    /** 目标概率产物的几率分母。 */
    public static final String TAG_BATCH_CHANCE_MAX = "gtai:batch_chance_max";

    /** 切换前的基础输入（每次配方的基础数量），用于多次切换时重新倍增。 */
    public static final String TAG_BASE_INPUTS = "gtai:base_inputs";

    private GtaiPatternData() {
    }

    /** 把配方来源写进已编码样板的 NBT。 */
    public static void writeRecipeInfo(ItemStack pattern, ResourceLocation recipeType, ResourceLocation recipeId) {
        CompoundTag tag = pattern.getOrCreateTag();
        if (recipeType != null) {
            tag.putString(TAG_RECIPE_TYPE, recipeType.toString());
        }
        if (recipeId != null) {
            tag.putString(TAG_RECIPE_ID, recipeId.toString());
        }
    }

    /**
     * 写入“切换后样板”的保底信息。
     *
     * <p>同时记录原配方主产物、目标几率与基础输入，后续再次切换时不需要回读旧样板。</p>
     */
    public static void writeSwitch(ItemStack pattern, int runs, GenericStack target, GenericStack firstMain,
            List<GenericStack> baseInputs, int chance, int maxChance) {
        if (pattern == null || pattern.isEmpty()) {
            return;
        }
        CompoundTag tag = pattern.getOrCreateTag();
        if (target == null || target.what() == null || firstMain == null || runs <= 1) {
            tag.remove(TAG_BATCH_RUNS);
            tag.remove(TAG_BATCH_TARGET);
            tag.remove(TAG_FIRST_MAIN);
            tag.remove(TAG_BATCH_CHANCE);
            tag.remove(TAG_BATCH_CHANCE_MAX);
            tag.remove(TAG_BASE_INPUTS);
            return;
        }
        tag.putInt(TAG_BATCH_RUNS, runs);
        tag.put(TAG_BATCH_TARGET, GenericStack.writeTag(target));
        tag.put(TAG_FIRST_MAIN, GenericStack.writeTag(firstMain));
        tag.putInt(TAG_BATCH_CHANCE, Math.max(0, chance));
        tag.putInt(TAG_BATCH_CHANCE_MAX, Math.max(0, maxChance));
        if (baseInputs != null) {
            ListTag list = new ListTag();
            for (GenericStack stack : baseInputs) {
                if (stack != null && stack.what() != null) {
                    list.add(GenericStack.writeTag(stack));
                }
            }
            tag.put(TAG_BASE_INPUTS, list);
        }
    }

    /** 切换后样板的原配方主产物；普通样板返回 {@code null}。 */
    @Nullable
    public static GenericStack firstMain(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_FIRST_MAIN, Tag.TAG_COMPOUND)) {
            return null;
        }
        try {
            GenericStack stack2 = GenericStack.readTag(tag.getCompound(TAG_FIRST_MAIN));
            return stack2 != null && stack2.what() != null ? stack2 : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** 目标概率产物的几率分子；普通样板返回 0。 */
    public static int batchChance(ItemStack stack) {
        CompoundTag tag = stack == null ? null : stack.getTag();
        return tag == null ? 0 : Math.max(0, tag.getInt(TAG_BATCH_CHANCE));
    }

    /** 目标概率产物的几率分母；普通样板返回 0。 */
    public static int batchChanceMax(ItemStack stack) {
        CompoundTag tag = stack == null ? null : stack.getTag();
        return tag == null ? 0 : Math.max(0, tag.getInt(TAG_BATCH_CHANCE_MAX));
    }

    /** 切换前的基础输入（每次配方的数量）；没有记录时返回空列表。 */
    public static List<GenericStack> baseInputs(ItemStack stack) {
        CompoundTag tag = stack == null || stack.isEmpty() ? null : stack.getTag();
        if (tag == null || !tag.contains(TAG_BASE_INPUTS, Tag.TAG_LIST)) {
            return List.of();
        }
        ListTag list = tag.getList(TAG_BASE_INPUTS, Tag.TAG_COMPOUND);
        List<GenericStack> result = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            try {
                GenericStack stack2 = GenericStack.readTag(list.getCompound(i));
                if (stack2 != null && stack2.what() != null && stack2.amount() > 0L) {
                    result.add(stack2);
                }
            } catch (RuntimeException ignored) {
                // 单条损坏不影响其它条目
            }
        }
        return result;
    }

    /** 保底批次的执行次数；普通样板返回 {@code 1}。 */    public static int batchRuns(ItemStack stack) {
        return stack == null || stack.isEmpty() ? 1 : batchRuns(stack.getTag());
    }

    /** 保底批次的执行次数；没有记录或数据非法时返回 {@code 1}。 */
    public static int batchRuns(@Nullable CompoundTag tag) {
        if (tag == null || !tag.contains(TAG_BATCH_RUNS, Tag.TAG_INT)) {
            return 1;
        }
        return Math.max(1, tag.getInt(TAG_BATCH_RUNS));
    }

    /** 保底批次的目标副产物；普通样板或数据损坏时返回 {@code null}。 */
    @Nullable
    public static GenericStack batchTarget(ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : batchTarget(stack.getTag());
    }

    /** 保底批次的目标副产物；普通样板或数据损坏时返回 {@code null}。 */
    @Nullable
    public static GenericStack batchTarget(@Nullable CompoundTag tag) {
        if (tag == null || !tag.contains(TAG_BATCH_TARGET, Tag.TAG_COMPOUND)) {
            return null;
        }
        try {
            GenericStack target = GenericStack.readTag(tag.getCompound(TAG_BATCH_TARGET));
            return target != null && target.what() != null && target.amount() > 0L ? target : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * 读取样板记录的配方类型；没有记录或格式非法时返回 {@code null}。
     */
    @Nullable
    public static ResourceLocation recipeType(ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : recipeType(stack.getTag());
    }

    @Nullable
    public static ResourceLocation recipeType(@Nullable CompoundTag tag) {
        return readId(tag, TAG_RECIPE_TYPE);
    }

    /**
     * 读取样板记录的配方 id；没有记录或格式非法时返回 {@code null}。
     */
    @Nullable
    public static ResourceLocation recipeId(ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : recipeId(stack.getTag());
    }

    @Nullable
    public static ResourceLocation recipeId(@Nullable CompoundTag tag) {
        return readId(tag, TAG_RECIPE_ID);
    }

    /**
     * 检查样板记录的配方是否仍然存在。
     *
     * <p>没有记录配方信息（例如旧存档中的样板）或当前没有世界上下文时一律视为有效，
     * 避免把这类样板误判成无效样板。</p>
     */
    public static boolean isRecipeAvailable(CompoundTag tag, Level level) {
        ResourceLocation recipeType = readId(tag, TAG_RECIPE_TYPE);
        ResourceLocation recipeId = readId(tag, TAG_RECIPE_ID);
        if (recipeType == null || recipeId == null || level == null) {
            return true;
        }
        return com.Fynsh.gtai.recipe.GtRecipeLookup.exists(level, recipeType, recipeId);
    }

    @Nullable
    private static ResourceLocation readId(@Nullable CompoundTag tag, String key) {
        if (tag == null || !tag.contains(key, CompoundTag.TAG_STRING)) {
            return null;
        }
        return ResourceLocation.tryParse(tag.getString(key));
    }

    /** 便捷方法：判断一个已编码样板当前是否仍然有效。 */
    public static boolean isRecipeAvailable(AEItemKey key, Level level) {
        return key != null && key.hasTag() && isRecipeAvailable(key.getTag(), level);
    }
}
