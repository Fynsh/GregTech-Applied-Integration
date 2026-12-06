package com.Fynsh.gtai.block;

/**
 * 一个矩阵方块的静态定义。
 *
 * <p>只携带注册、渲染与结构判定必需的信息：注册名、渲染类型，以及从注册名解析出来的
 * 结构语义。贴图的层叠关系不在这里，而是写在
 * {@code assets/gtai/models/block/<id>.json} 的 element 顺序里。</p>
 *
 * <p>注册名本身是系统化的（见 {@link MatrixBlockKind#parse(String)}），因此
 * {@link MatrixBlocks} 只需要给出 id，其余字段由构造器统一推导；解析失败会在类初始化
 * 阶段直接暴露，而不是等到游戏里少一个方块。</p>
 *
 * @param id         注册名（不含命名空间）
 * @param renderKind 渲染类型
 * @param kind       结构语义（角色/类型/等级/处理类型/电压/扩展）
 */
public record MatrixBlockSpec(String id, MatrixRenderKind renderKind, MatrixBlockKind kind) {

    /** 只给出注册名：结构语义与渲染类型都按约定推导。 */
    public MatrixBlockSpec(String id, MatrixBlockKind kind) {
        this(id, MatrixRenderKind.forRole(kind.role()), kind);
    }
}
