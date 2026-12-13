package com.Fynsh.gtai.client;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import guideme.Guide;
import guideme.GuidesCommon;

import com.Fynsh.gtai.GTAIMod;

/**
 * 本模组的 GuideME 指南定义。
 *
 * <p>页面是纯资源文件，位于 {@code assets/gtai/ae2guide/**}（{@code .md}），由 GuideME 在
 * 客户端资源重载时读取全部资源包并编译。本类只负责把“指南 id → 内容目录 → 起始页”登记到
 * GuideME 的静态指南表里，登记必须发生在第一次资源重载之前，因此在
 * {@link GTAIMod} 的构造阶段（仅客户端）调用 {@link #register()}。</p>
 *
 * <p>本类引用了 GuideME 的客户端类型（{@code Guide} 最终指向 {@code LytDocument} 等 GUI 类），
 * 因此只在物理客户端加载：服务端不注册指南，也不加载这个类。</p>
 */
public final class GtaiGuide {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** 指南 id，同时是指南物品的注册名（{@code gtai:guide}）。 */
    public static final ResourceLocation GUIDE_ID = GTAIMod.id("guide");

    /** 指南内容目录：{@code assets/gtai/ae2guide/}。 */
    public static final String CONTENT_FOLDER = "ae2guide";

    /**
     * 默认语言：根目录的页面按 {@code en_us} 处理，其它语言放在 {@code ae2guide/_<lang>/} 下。
     *
     * <p>目前提供 {@code en_us}（根目录）与 {@code zh_cn}（{@code _zh_cn/}）两套；
     * 玩家语言没有对应翻译时回退到默认语言。</p>
     */
    public static final String DEFAULT_LANGUAGE = "en_us";

    /** 起始页 id：{@code gtai:index.md}。 */
    public static final ResourceLocation START_PAGE = GTAIMod.id("index.md");

    private static volatile Guide guide;

    private GtaiGuide() {
    }

    /**
     * 登记指南；重复调用无副作用。
     *
     * <p>必须在客户端资源重载之前执行，否则首次打开指南时找不到任何页面。</p>
     */
    public static synchronized void register() {
        if (guide != null) {
            return;
        }
        try {
            guide = Guide.builder(GUIDE_ID)
                    .folder(CONTENT_FOLDER)
                    .defaultLanguage(DEFAULT_LANGUAGE)
                    .startPage(START_PAGE)
                    .build();
            LOGGER.info("Registered GuideME guide {} (content folder {}, default language {})",
                    GUIDE_ID, CONTENT_FOLDER, DEFAULT_LANGUAGE);
        } catch (RuntimeException e) {
            // 指南是附加内容：登记失败不应阻止模组其它功能
            LOGGER.error("Failed to register the GuideME guide {}", GUIDE_ID, e);
        }
    }

    /** 打开本模组的指南；只在客户端调用。 */
    public static void open(Player player) {
        Guide current = guide;
        if (current == null) {
            register();
            current = guide;
        }
        if (current == null) {
            LOGGER.warn("The GTAI guide is not registered; cannot open it");
            return;
        }
        GuidesCommon.openGuide(player, GUIDE_ID);
    }
}
