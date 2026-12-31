package com.Fynsh.gtai.pattern;

import org.jetbrains.annotations.Nullable;

import com.Fynsh.gtai.block.MatrixProcess;

/**
 * 一个不可执行样板的判定结果与可选细节。
 *
 * <p>绝大多数失败原因只需要 {@link MatrixPatternStatus} 就能说明；但“缺少可运行核心”
 * 与“矩阵电压不足”需要告诉玩家具体缺的是哪种处理核心、需要多高的电压，以及目前
 * 最高可用到哪一级，以便界面显示“需要…，目前…”的提示。</p>
 *
 * <p>电压等级使用 {@link com.Fynsh.gtai.multiblock.MatrixVoltageTier} 的整数编号
 * （0=ULV, 1=LV … 6=LuV …）；{@link #UNKNOWN_TIER} 表示不适用或无法确定。</p>
 *
 * @param status           判定状态
 * @param requiredProcess  缺少/需要的处理核心类型；其它状态为 {@code null}
 * @param requiredTier     需要的电压等级；未知或其它状态为 {@link #UNKNOWN_TIER}
 * @param currentTier      目前的电压等级（核心缺失时为现有同类核心的最高等级，
 *                         矩阵电压不足时为当前矩阵等级）；未知或其它状态为 {@link #UNKNOWN_TIER}
 */
public record MatrixPatternIssue(MatrixPatternStatus status,
        @Nullable MatrixProcess requiredProcess,
        int requiredTier,
        int currentTier) {

    /** 不适用或无法确定的电压等级。 */
    public static final int UNKNOWN_TIER = -1;

    public MatrixPatternIssue {
        if (status == null) {
            throw new IllegalArgumentException("Matrix pattern status must not be null");
        }
    }

    /** 只携带状态的普通结果。 */
    public static MatrixPatternIssue of(MatrixPatternStatus status) {
        return new MatrixPatternIssue(status, null, UNKNOWN_TIER, UNKNOWN_TIER);
    }

    /**
     * 缺少可运行核心。
     *
     * @param process     需要的处理核心类型
     * @param requiredTier 需要的核心电压等级
     * @param currentTier  现有同类型核心的最高等级；完全没有时为 {@link #UNKNOWN_TIER}
     */
    public static MatrixPatternIssue coreMissing(MatrixProcess process, int requiredTier, int currentTier) {
        return new MatrixPatternIssue(MatrixPatternStatus.PROCESSING_CORE_MISSING, process,
                requiredTier, currentTier);
    }

    /** 配方所需电压高于矩阵有效等级。 */
    public static MatrixPatternIssue voltageTooLow(int requiredTier, int currentTier) {
        return new MatrixPatternIssue(MatrixPatternStatus.VOLTAGE_TOO_LOW, null, requiredTier, currentTier);
    }
}
