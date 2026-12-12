package com.Fynsh.gtai.mixin;

import java.util.List;
import java.util.Set;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.LoadingModList;

/**
 * Mixin 配置插件：只在 JEI 存在时应用 {@link EncodePatternTransferHandlerMixin}。
 *
 * <p>本模组唯一的注入点指向 AE2 的 JEI 集成类
 * {@code appeng.integration.modules.jei.transfer.EncodePatternTransferHandler}，该类的方法签名
 * 直接引用 {@code mezz.jei.api.gui.ingredient.IRecipeSlotsView}。没有 JEI 时 Mixin 无法解析
 * 目标方法描述符，而 {@code gtai.mixins.json} 是 {@code required: true}，会变成启动期崩溃。</p>
 *
 * <p>因此这里在应用前判断 JEI 是否加载：缺失时返回 {@code false} 跳过该 mixin，模组的其它
 * 功能（矩阵结构、AE 对接、执行器）不受影响，只有“JEI 编写样板”联动不可用。</p>
 *
 * <p>判断优先使用 {@link LoadingModList}（模组扫描完成后即可用，且不需要加载任何 mod 类），
 * 退化到 {@link ModList}；两者都拿不到时按“已加载”处理——宁可让 mixin 尝试应用，也不要
 * 因为早期 API 不可用而静默丢掉功能。</p>
 */
public final class GtaiMixinPlugin implements IMixinConfigPlugin {

    /** 本 mixin 依赖的模组 id；编码样板联动由 JEI 的“编写样板”入口触发。 */
    private static final String JEI_MOD_ID = "jei";

    @Override
    public void onLoad(String mixinPackage) {
        // 配置加载阶段还拿不到可靠的模组列表，判断推迟到 shouldApplyMixin。
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        // 只有 JEI 编码入口依赖 JEI；样板编码终端的切换拦截必须始终应用
        if (mixinClassName.endsWith("EncodePatternTransferHandlerMixin")) {
            return isModLoaded(JEI_MOD_ID);
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
        // 不需要按目标集合过滤
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        // 不需要修改目标类结构
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        // 不需要事后处理
    }

    /** 判断模组是否加载；两个 API 都不可用时按“已加载”处理，避免静默丢功能。 */
    private static boolean isModLoaded(String modId) {
        try {
            LoadingModList loading = LoadingModList.get();
            if (loading != null) {
                return loading.getModFileById(modId) != null;
            }
        } catch (RuntimeException ignored) {
            // 早期阶段 API 可能尚未就绪，退化到 ModList
        }
        try {
            ModList modList = ModList.get();
            if (modList != null) {
                return modList.isLoaded(modId);
            }
        } catch (RuntimeException ignored) {
            // 同样是早期阶段
        }
        return true;
    }
}
