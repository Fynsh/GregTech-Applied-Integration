package com.Fynsh.gtai.block;

import org.jetbrains.annotations.Nullable;

import com.Fynsh.gtai.util.EnumLookup;
import com.Fynsh.gtai.util.IdEnum;

/**
 * 矩阵等级，由矩阵监控器核心携带。
 *
 * <p>外壳（框架/玻璃）只表达矩阵族，不再带等级；同一座矩阵的等级完全由内部那一个
 * 监控器核心决定。因此“矩阵等级 = 监控器等级”，有效矩阵等级再与能源仓电压取较小值。</p>
 *
 * <p>等级到最高可用电压的映射固定为：基础=HV、高级=EV、精英=IV、终极=LuV。</p>
 */
public enum MatrixLevel implements IdEnum {

    BASIC("basic"),
    ADVANCED("advanced"),
    ELITE("elite"),
    ULTIMATE("ultimate");

    private final String id;

    MatrixLevel(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return id;
    }

    public static MatrixLevel byId(String id) {
        MatrixLevel level = byIdOrNull(id);
        if (level == null) {
            throw new IllegalArgumentException("Unknown matrix level: " + id);
        }
        return level;
    }

    /** 按注册名片段反查；未知片段返回 {@code null}，供 NBT 读取等可容错场景使用。 */
    @Nullable
    public static MatrixLevel byIdOrNull(String id) {
        return EnumLookup.byIdOrNull(values(), id);
    }
}
