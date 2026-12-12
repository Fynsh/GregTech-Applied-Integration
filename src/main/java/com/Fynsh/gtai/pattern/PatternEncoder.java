package com.Fynsh.gtai.pattern;

import java.util.List;
import java.util.Objects;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;
import appeng.crafting.pattern.AEProcessingPattern;
import appeng.menu.SlotSemantics;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.parts.encoding.EncodingMode;
import appeng.util.ConfigInventory;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import com.Fynsh.gtai.menu.PatternEncodingOutputAccess;
import com.Fynsh.gtai.recipe.GtRecipeLookup;

/**
 * 服务端执行的“原子编码”逻辑：JEI 直接编码出的<b>第一样板</b>。
 *
 * <p>第一样板是普通结构：AE 主产物 = 原配方主产物，AE 副产物 = 原配方全部副产物，
 * 不添加任何 tooltip。产物由服务端按实际配方推导，同时把全部产物写进 AE 样板编码终端的
 * 处理产物槽，使 AE 自带的“切换主副产物”按钮能够按队列轮询。</p>
 *
 * <p>切换后的覆写逻辑见 {@code PatternEncodingTermMenuMixin} 与 {@link SwitchedPatternBuilder}。</p>
 */
public final class PatternEncoder {

    private static final Logger LOGGER = LogUtils.getLogger();

    private PatternEncoder() {
    }

    /**
     * 从 JEI 编码一张第一样板（消耗 1 个空白样板）。
     *
     * @param inputs 客户端收集的配方输入（JEI 会去掉不消耗的物品，因此不做输入校验）
     */
    public static boolean encode(PatternEncodingTermMenu menu, GtaiPatternKind kind, ResourceLocation recipeType,
            @Nullable ResourceLocation recipeId, List<GenericStack> inputs) {
        if (menu.isClientSide() || kind == null || recipeType == null || recipeId == null) {
            return false;
        }

        Player player = menu.getPlayer();
        Level level = player.level();
        GTRecipe recipe = GtRecipeLookup.find(level, recipeType, recipeId);
        if (recipe == null) {
            sendMessage(player, "message.gtai.encode.recipe_missing");
            return false;
        }
        // 与 AE 自带处理样板编码一致：确保终端处于处理模式，产物槽与切换按钮可用
        menu.setMode(EncodingMode.PROCESSING);

        List<Slot> blankSlots = menu.getSlots(SlotSemantics.BLANK_PATTERN);
        List<Slot> encodedSlots = menu.getSlots(SlotSemantics.ENCODED_PATTERN);
        if (blankSlots.isEmpty() || encodedSlots.isEmpty()) {
            return false;
        }

        Slot outputSlot = encodedSlots.get(0);
        // 输出槽必须是空的：宁可什么都不做，也不覆盖玩家已有的样板
        if (!outputSlot.getItem().isEmpty()) {
            return false;
        }

        Slot blankSlot = blankSlots.get(0);
        ItemStack blank = blankSlot.getItem();
        if (blank.isEmpty() || !AEItems.BLANK_PATTERN.isSameAs(blank)) {
            return false;
        }

        if (inputs.isEmpty() || inputs.size() > AEProcessingPattern.MAX_INPUT_SLOTS) {
            return false;
        }
        if (inputs.stream().anyMatch(Objects::isNull)) {
            return false;
        }

        List<GenericStack> outputs = MatrixChanceOutputs.firstPatternOutputs(recipe);
        if (outputs.isEmpty()) {
            // AE 样板至少需要一个产物
            sendMessage(player, "message.gtai.encode.no_outputs");
            return false;
        }
        if (outputs.size() > AEProcessingPattern.MAX_OUTPUT_SLOTS) {
            return false;
        }

        ItemStack encoded = createPattern(level, kind, recipeType, recipeId, inputs, outputs);
        if (encoded == null) {
            return false;
        }

        // 让 AE 自带的“切换主副产物”按钮有可轮询的产物队列；写槽会触发 AE 重编码，
        // 因此必须在最后再把输出槽覆写成本模组的样板。
        fillOutputSlots(menu, outputs);

        // 原子提交
        blank.shrink(1);
        if (blank.getCount() <= 0) {
            blankSlot.set(ItemStack.EMPTY);
        }
        outputSlot.set(encoded);
        menu.broadcastChanges();
        return true;
    }

    /**
     * 把配方的全部产物写入 AE 的处理产物槽。
     *
     * <p>只写终端槽位容量内的条目；超出部分仍保留在样板里，但 AE 的切换按钮只能轮询这些槽。</p>
     */
    private static void fillOutputSlots(PatternEncodingTermMenu menu, List<GenericStack> outputs) {
        if (!(menu instanceof PatternEncodingOutputAccess access)) {
            return;
        }
        ConfigInventory inventory = access.gtai$encodedOutputs();
        if (inventory == null) {
            return;
        }
        int size = inventory.size();
        for (int i = 0; i < size; i++) {
            inventory.setStack(i, i < outputs.size() ? outputs.get(i) : null);
        }
    }

    @Nullable
    private static ItemStack createPattern(Level level, GtaiPatternKind kind, ResourceLocation recipeType,
            ResourceLocation recipeId, List<GenericStack> inputs, List<GenericStack> outputs) {
        GtaiPatternItem item = GtaiPatternItems.item(kind);
        if (item == null) {
            return null;
        }
        ItemStack encoded;
        try {
            encoded = item.encode(recipeType, recipeId,
                    inputs.toArray(new GenericStack[0]),
                    outputs.toArray(new GenericStack[0]));
        } catch (RuntimeException e) {
            LOGGER.warn("Failed to build GT pattern {} for recipe {}", kind.path(), recipeId, e);
            return null;
        }

        // 最后一道校验：刚生成的样板必须可以正常解码（其中包含配方存在性检查），
        // 否则说明配方已失效或快照非法，直接放弃，不消费任何物品。
        if (encoded.isEmpty() || PatternDetailsHelper.decodePattern(encoded, level) == null) {
            LOGGER.warn("Refusing to encode pattern {} for {}: the recipe could not be validated",
                    kind.path(), recipeId);
            return null;
        }
        return encoded;
    }

    private static void sendMessage(@Nullable Player player, String key, Object... args) {
        if (player != null) {
            player.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.RED), false);
        }
    }
}
