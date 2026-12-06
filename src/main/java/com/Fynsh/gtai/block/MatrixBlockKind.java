package com.Fynsh.gtai.block;

import org.jetbrains.annotations.Nullable;

/**
 * 一个矩阵方块在注册名中携带的完整结构语义。
 *
 * <p>169→129 之后只剩三种“带维度”的方块：框架（族）、监控器（等级）、
 * 处理核心（电压+处理类型）；样板供应器与速度核心都不再带族。</p>
 *
 * @param role     结构角色
 * @param family   外壳族；只有框架与带族的处理核心才可能非空
 * @param level    矩阵等级；只有监控器核心有值
 * @param process  处理核心的处理类型；其它角色为 {@code null}
 * @param voltage  电压等级；处理核心、速度核心、变压器有值
 * @param extended 是否为扩展变体
 */
public record MatrixBlockKind(MatrixBlockRole role, @Nullable MatrixFamily family,
        @Nullable MatrixLevel level, @Nullable MatrixProcess process, @Nullable MatrixVoltage voltage,
        boolean extended) {

    public MatrixBlockKind {
        if (role == null) {
            throw new IllegalArgumentException("Matrix block role must not be null");
        }
        switch (role) {
            // 通用框架（无族）与族框架都合法；这里只要求等级为空
            case FRAME -> {
                if (level != null) {
                    throw new IllegalArgumentException("Matrix frame must not carry a level");
                }
            }
            case PATTERN_CORE, SPEED_CORE -> {
                // 去族后两者都不再携带 family
            }
            case GLASS -> {
                // 玻璃只表达普通/超净外观
            }
            case PROCESSING_CORE -> require(process != null, role, "process");
            case MONITOR -> require(level != null, role, "level");
            case TRANSFORMER -> require(voltage != null, role, "voltage");
            default -> {
                // 其它角色不需要额外字段
            }
        }
    }

    private static void require(boolean condition, MatrixBlockRole role, String field) {
        if (!condition) {
            throw new IllegalArgumentException("Matrix block role " + role + " requires " + field);
        }
    }

    /**
     * 按注册名解析结构语义。
     *
     * <pre>
     * 通用框架：matrix_frame / matrix_cleanroom_frame
     * 族框架：  &lt;family&gt;_matrix_frame / &lt;family&gt;_matrix_cleanroom_frame
     * 玻璃：    matrix_glass / matrix_cleanroom_glass
     * 供应器：  matrix_pattern_provider_core[_extend]
     * 监控器：  &lt;level&gt;_matrix_monitor_core[_extend]
     * 处理核心：&lt;voltage&gt;_&lt;process&gt;_matrix_processing_core[_extend]
     * 速度核心：&lt;voltage&gt;_matrix_speed_core[_extend]
     * 变压器：  &lt;voltage&gt;_matrix_transformer
     * </pre>
     */
    public static MatrixBlockKind parse(String id) {
        if (id == null) {
            throw new IllegalArgumentException("Matrix block id must not be null");
        }

        switch (id) {
            case "matrix_cleanroom":
                return simple(MatrixBlockRole.CLEANROOM);
            case "matrix_filter_casing":
                return simple(MatrixBlockRole.FILTER);
            case "matrix_sterile_filter_casing":
                return simple(MatrixBlockRole.STERILE_FILTER);
            case "matrix_active_transformer":
                return simple(MatrixBlockRole.ACTIVE_TRANSFORMER);
            case "empty_matrix_core":
                return simple(MatrixBlockRole.EMPTY_CORE);
            case "matrix_glass":
            case "matrix_cleanroom_glass":
                return simple(MatrixBlockRole.GLASS);
            case "matrix_frame":
            case "matrix_cleanroom_frame":
                return new MatrixBlockKind(MatrixBlockRole.FRAME, null, null, null, null, false);
            default:
                break;
        }

        boolean extended = id.endsWith("_extend");
        String base = extended ? id.substring(0, id.length() - "_extend".length()) : id;

        if (base.equals("matrix_pattern_provider_core")) {
            return new MatrixBlockKind(MatrixBlockRole.PATTERN_CORE, null, null, null, null, extended);
        }
        if (base.endsWith("_matrix_pattern_provider_core")) {
            // 旧存档兼容：带族前缀的供应器仍然解析，但不再要求族
            return new MatrixBlockKind(MatrixBlockRole.PATTERN_CORE, null, null, null, null, extended);
        }
        if (base.endsWith("_matrix_monitor_core")) {
            String level = strip(base, "_matrix_monitor_core");
            return new MatrixBlockKind(MatrixBlockRole.MONITOR, null, MatrixLevel.byId(level), null, null,
                    extended);
        }
        if (base.endsWith("_matrix_speed_core")) {
            String voltage = strip(base, "_matrix_speed_core");
            if (voltage.indexOf('_') >= 0) {
                // 旧存档兼容：<voltage>_<family>_matrix_speed_core
                voltage = voltage.substring(0, voltage.indexOf('_'));
            }
            return new MatrixBlockKind(MatrixBlockRole.SPEED_CORE, null, null, null,
                    MatrixVoltage.byId(voltage), extended);
        }
        if (base.endsWith("_matrix_processing_core")) {
            String[] parts = splitOnce(strip(base, "_matrix_processing_core"), id);
            return new MatrixBlockKind(MatrixBlockRole.PROCESSING_CORE, null, null,
                    MatrixProcess.byId(parts[1]), MatrixVoltage.byId(parts[0]), extended);
        }
        if (base.endsWith("_matrix_cleanroom_frame")) {
            return frame(strip(base, "_matrix_cleanroom_frame"));
        }
        if (base.endsWith("_matrix_frame")) {
            return frame(strip(base, "_matrix_frame"));
        }
        if (base.endsWith("_matrix_transformer")) {
            String voltage = strip(base, "_matrix_transformer");
            return new MatrixBlockKind(MatrixBlockRole.TRANSFORMER, null, null, null,
                    MatrixVoltage.byId(voltage), extended);
        }

        throw new IllegalArgumentException("Unknown matrix block id: " + id);
    }

    private static MatrixBlockKind simple(MatrixBlockRole role) {
        return new MatrixBlockKind(role, null, null, null, null, false);
    }

    private static MatrixBlockKind frame(String rest) {
        return new MatrixBlockKind(MatrixBlockRole.FRAME, MatrixFamily.byId(rest), null, null, null, false);
    }

    private static String strip(String value, String suffix) {
        return value.substring(0, value.length() - suffix.length());
    }

    /**
     * 处理核心注册名是 {@code <voltage>_<process>_matrix_processing_core}，电压在前、处理类型在后。
     */
    private static String[] splitOnce(String value, String originalId) {
        int split = value.indexOf('_');
        if (split <= 0 || split == value.length() - 1) {
            throw new IllegalArgumentException("Invalid matrix block id: " + originalId);
        }
        return new String[] { value.substring(0, split), value.substring(split + 1) };
    }
}
