package com.Fynsh.gtai.pattern;

/**
 * 一个样板槽在当前矩阵中的可执行性判定结果。
 *
 * <p>这是“矩阵能否真正执行这条样板对应的配方”的唯一判定结果：GUI 用它决定是否在
 * 样板槽上叠加浅红色滤镜，后续 AE 样板供应器用它决定是否把样板暴露给 AE。
 * 判定只依赖结构信息与配方本身，不依赖临时的电量/频道状态，因此不会因为断电动画
 * 闪烁。</p>
 */
public enum MatrixPatternStatus {

    /** 配方与结构条件都满足，可以执行。 */
    OK("ok", true),

    /** 矩阵尚未成型，或没有结构信息。 */
    STRUCTURE_UNAVAILABLE("structure", false),

    /** 槽位里不是本模组的编码样板。 */
    NOT_PATTERN("not_pattern", false),

    /** 样板种类与矩阵外壳族不一致。 */
    FAMILY_MISMATCH("family", false),

    /** 样板没有记录配方来源，或记录的配方已不存在/无法解析。 */
    RECIPE_MISSING("recipe", false),

    /** 配方类型不受该矩阵族支持，或无法映射到矩阵处理类型。 */
    PROCESS_UNSUPPORTED("process", false),

    /**
     * 矩阵内没有能运行该样板的处理核心：没有该处理类型的核心、核心电压高于矩阵等级被过滤，
     * 或现有核心的电压都低于配方 EU 等级。
     */
    PROCESSING_CORE_MISSING("core", false),

    /** 配方要求超净间，但矩阵没有可用超净间。 */
    CLEANROOM_UNAVAILABLE("cleanroom", false),

    /** 配方所需电压高于矩阵有效等级。 */
    VOLTAGE_TOO_LOW("voltage", false),

    /** 矩阵有可用超净间，但过滤器类型与配方要求的 CleanroomType 不一致。 */
    CLEANROOM_TYPE_MISMATCH("cleanroom_type", false),

    /** 样板产物与配方产物不一致（产物白名单校验失败）。 */
    RECIPE_MISMATCH("mismatch", false),

    /**
     * 样板所在样板供应器核心因频道不足被过载，样板本身没有问题。
     *
     * <p>只会出现在“超出可用容量”的槽位上：补足频道后自动恢复可执行，不需要重新编码。
     * 与其它状态的区别是这个原因与配方、结构都无关，只和 AE 当前分配到的频道数有关。</p>
     */
    OVERLOADED("overload", false),

    /**
     * 样板声明的产物与配方当前的确定性契约不一致，需要重新编码。
     *
     * <p>典型来源：旧版本编码、把概率副产物当成必得的样板，或手工改过 NBT 的样板。
     * 这类样板对 AE 来说会“等不到产物”，因此不允许暴露给 AE。</p>
     */
    PATTERN_OUTDATED("outdated", false);

    private final String id;
    private final boolean executable;

    MatrixPatternStatus(String id, boolean executable) {
        this.id = id;
        this.executable = executable;
    }

    /** 注册名/语言键片段，例如 {@code cleanroom}。 */
    public String id() {
        return id;
    }

    /** 该样板是否可以被矩阵执行，也即是否可以对 AE 暴露。 */
    public boolean executable() {
        return executable;
    }
}
