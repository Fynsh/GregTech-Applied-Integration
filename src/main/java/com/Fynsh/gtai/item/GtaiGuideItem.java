package com.Fynsh.gtai.item;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import com.Fynsh.gtai.client.GtaiGuide;

/**
 * 应用集成指南物品：右击打开本模组的 GuideME 指南（{@code gtai:guide}）。
 *
 * <p>指南界面完全由 GuideME 在客户端提供，因此服务端只负责这一下交互的返回值；
 * 客户端类型（{@link GtaiGuide}）通过 {@link DistExecutor} 延迟加载，专用服务器不会
 * 触碰任何 GUI 类。</p>
 */
public class GtaiGuideItem extends Item {

    public GtaiGuideItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> GtaiGuide.open(player));
        }
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.gtai.guide.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
