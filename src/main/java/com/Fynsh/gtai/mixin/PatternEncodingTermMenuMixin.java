package com.Fynsh.gtai.mixin;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.GenericStack;
import appeng.crafting.pattern.AEProcessingPattern;
import appeng.menu.SlotSemantics;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.util.ConfigInventory;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import com.Fynsh.gtai.menu.PatternEncodingOutputAccess;
import com.Fynsh.gtai.pattern.GtaiPatternData;
import com.Fynsh.gtai.pattern.GtaiPatternItem;
import com.Fynsh.gtai.pattern.GtaiPatternKind;
import com.Fynsh.gtai.pattern.SwitchedPatternBuilder;
import com.Fynsh.gtai.recipe.GtRecipeLookup;

/**
 * 拦截 AE 样板编码终端自带的“切换主副产物”按钮。
 *
 * <p>AE 的 {@code cycleProcessingOutput()} 只把处理产物槽轮询一位（第一项移到队尾），
 * 不负责保底计算。本 Mixin 在 HEAD 记录当前 GTAI 样板与基础输入，在 TAIL 读取 AE 轮询后的
 * 新主产物，按它的概率计算保底、倍增并覆写输出槽样板。</p>
 *
 * <p>轮询本身完全交给 AE：本类不移动产物槽，也不新增任何按钮。</p>
 */
@Mixin(value = PatternEncodingTermMenu.class, remap = false)
public abstract class PatternEncodingTermMenuMixin implements PatternEncodingOutputAccess {

    @Shadow
    @Final
    private ConfigInventory encodedOutputsInv;

    @Unique
    private boolean gtai$switching;
    @Unique
    @Nullable
    private GTRecipe gtai$recipe;
    @Unique
    @Nullable
    private GtaiPatternKind gtai$kind;
    @Unique
    @Nullable
    private ResourceLocation gtai$recipeType;
    @Unique
    @Nullable
    private ResourceLocation gtai$recipeId;
    @Unique
    private List<GenericStack> gtai$baseInputs = List.of();

    @Override
    public ConfigInventory gtai$encodedOutputs() {
        return encodedOutputsInv;
    }

    @Inject(method = "cycleProcessingOutput", at = @At("HEAD"))
    private void gtai$beforeCycle(CallbackInfo ci) {
        gtai$switching = false;
        PatternEncodingTermMenu menu = (PatternEncodingTermMenu) (Object) this;
        if (menu.isClientSide() || !menu.canCycleProcessingOutputs()) {
            return;
        }
        List<Slot> slots = menu.getSlots(SlotSemantics.ENCODED_PATTERN);
        if (slots.isEmpty()) {
            return;
        }
        ItemStack stack = slots.get(0).getItem();
        if (!(stack.getItem() instanceof GtaiPatternItem item)) {
            return;
        }
        ResourceLocation type = GtaiPatternData.recipeType(stack);
        ResourceLocation id = GtaiPatternData.recipeId(stack);
        if (type == null || id == null) {
            return;
        }
        Level level = menu.getPlayer().level();
        GTRecipe recipe = GtRecipeLookup.find(level, type, id);
        if (recipe == null) {
            return;
        }

        List<GenericStack> baseInputs = GtaiPatternData.baseInputs(stack);
        if (baseInputs.isEmpty()) {
            IPatternDetails details = PatternDetailsHelper.decodePattern(stack, level);
            if (details instanceof AEProcessingPattern processing && processing.getSparseInputs() != null) {
                baseInputs = List.of(processing.getSparseInputs());
            }
        }
        if (baseInputs.isEmpty()) {
            return;
        }

        gtai$recipe = recipe;
        gtai$kind = item.kind();
        gtai$recipeType = type;
        gtai$recipeId = id;
        gtai$baseInputs = List.copyOf(baseInputs);
        gtai$switching = true;
    }

    @Inject(method = "cycleProcessingOutput", at = @At("TAIL"))
    private void gtai$afterCycle(CallbackInfo ci) {
        if (!gtai$switching) {
            return;
        }
        try {
            PatternEncodingTermMenu menu = (PatternEncodingTermMenu) (Object) this;
            // AE 已经把产物槽轮询一位：按当前槽位顺序读出完整队列，第一项就是新主产物
            List<GenericStack> queue = new ArrayList<>();
            for (int i = 0; i < encodedOutputsInv.size(); i++) {
                GenericStack stack = encodedOutputsInv.getStack(i);
                if (stack != null && stack.what() != null) {
                    queue.add(stack);
                }
            }
            if (queue.isEmpty()) {
                return;
            }
            Level level = menu.getPlayer().level();
            ItemStack encoded = SwitchedPatternBuilder.switched(level, gtai$recipe, gtai$kind,
                    gtai$recipeType, gtai$recipeId, queue, gtai$baseInputs);
            if (encoded == null) {
                // 非概率副产物等无法保底的场景：退回第一样板，避免留下 AE 的普通样板
                encoded = SwitchedPatternBuilder.first(level, gtai$recipe, gtai$kind,
                        gtai$recipeType, gtai$recipeId, gtai$baseInputs);
            }
            if (encoded == null) {
                return;
            }
            List<Slot> slots = menu.getSlots(SlotSemantics.ENCODED_PATTERN);
            if (slots.isEmpty()) {
                return;
            }
            slots.get(0).set(encoded);
            menu.broadcastChanges();
        } finally {
            gtai$switching = false;
            gtai$recipe = null;
            gtai$kind = null;
            gtai$recipeType = null;
            gtai$recipeId = null;
            gtai$baseInputs = List.of();
        }
    }
}
