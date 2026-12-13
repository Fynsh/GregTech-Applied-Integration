---
navigation:
  title: 方块总览
  position: 80
  icon: matrix_frame
item_ids:
  - gtai:matrix_cleanroom_frame
  - gtai:material_matrix_frame
  - gtai:fluid_material_matrix_frame
  - gtai:matrix_pattern_provider_core_extend
  - gtai:empty_matrix_core
---

# 方块总览

本模组一共 **129 个方块 + 3 个物品**。方块不是手写清单，而是按「族 × 等级 × 电压 ×
处理类型 × 扩展」枚举生成的，所以注册名本身携带完整语义。

## 数量构成

| 类别 | 数量 |
| --- | ---: |
| 通用框架 + 族框架 | 2 + 8 |
| 玻璃（普通 / 超净） | 2 |
| 样板供应器核心（普通 / 扩展） | 2 |
| 处理核心（6 电压 × 7 处理 × 2 变体） | 84 |
| 速度核心（6 电压 × 2 变体） | 12 |
| 监控器（4 等级 × 2 变体） | 8 |
| 变压器 | 6 |
| 其它（超净间 / 过滤器 ×2 / 有源变压器 / 空核心） | 5 |
| **合计** | **129** |

## 命名规则

看懂注册名就看懂了这个方块：

- 矩阵框架：`matrix_frame`、`matrix_cleanroom_frame`；
- 族框架：族前缀 + `_matrix_frame`、`_matrix_cleanroom_frame`；
- 玻璃：`matrix_glass`、`matrix_cleanroom_glass`；
- 样板供应器核心：`matrix_pattern_provider_core`，扩展版再加后缀 `_extend`；
- 监控器：等级前缀 + `_matrix_monitor_core`，扩展版再加后缀 `_extend`；
- 处理核心：电压前缀 + 处理类型 + `_matrix_processing_core`，扩展版再加后缀 `_extend`；
- 速度核心：电压前缀 + `_matrix_speed_core`，扩展版再加后缀 `_extend`；
- 变压器：电压前缀 + `_matrix_transformer`。

各前缀可用的取值：

- 族前缀：`assembly`、`circuit_assembly`、`material`、`fluid_material`；
- 等级前缀：`basic`、`advanced`、`elite`、`ultimate`；
- 电压前缀：`lv`、`mv`、`hv`、`ev`、`iv`、`luv`；
- 处理类型：`assembly`、`circuit_assembly`、`cutting`、`pulverizing`、
  `forming`、`solidifying`、`extracting`。

## 框架

<ItemGrid>
  <ItemIcon id="matrix_frame" />
  <ItemIcon id="matrix_cleanroom_frame" />
  <ItemIcon id="assembly_matrix_frame" />
  <ItemIcon id="material_matrix_frame" />
  <ItemIcon id="fluid_material_matrix_frame" />
  <ItemIcon id="circuit_assembly_matrix_frame" />
</ItemGrid>

- **通用框架**不带族，是染色的中间件；
- **族框架**由通用框架 + 光通染色球在工作台染色得到；
- **超净框架**用于需要超净环境的配方，和普通框架按同族配对使用。

8 个顶点只能是框架；框架也是**唯一能接 AE2 线缆**的方块。

## 玻璃

<Row>
  <ItemImage id="matrix_glass" scale="1.5" />
  <ItemImage id="matrix_cleanroom_glass" scale="1.5" />
</Row>

只允许放在普通表面（不能顶点/棱）。玻璃不参与族与等级判定，纯外观 + 便宜填充。

## 样板供应器核心

<Row>
  <ItemImage id="matrix_pattern_provider_core" scale="1.5" />
  <ItemImage id="matrix_pattern_provider_core_extend" scale="1.5" />
</Row>

决定**样板容量**与**频道预算**。1 个普通核心 = 9 槽 + 1 频道；扩展核心等价 2 个。
它们不带族，任何族都能用。

## 处理核心

<ItemGrid>
  <ItemIcon id="lv_assembly_matrix_processing_core" />
  <ItemIcon id="hv_assembly_matrix_processing_core" />
  <ItemIcon id="ev_cutting_matrix_processing_core" />
  <ItemIcon id="iv_pulverizing_matrix_processing_core" />
  <ItemIcon id="luv_forming_matrix_processing_core" />
  <ItemIcon id="hv_solidifying_matrix_processing_core" />
</ItemGrid>

决定矩阵**能执行哪种处理**，以及并行与超频上限。电压写在名字里，处理类型决定它属于哪一族。
扩展变体等价 2 个普通核心。

## 速度核心

<ItemGrid>
  <ItemIcon id="lv_matrix_speed_core" />
  <ItemIcon id="hv_matrix_speed_core" />
  <ItemIcon id="ev_matrix_speed_core" />
  <ItemIcon id="luv_matrix_speed_core" />
</ItemGrid>

缩短任务时长，按电压严格匹配核心。不带族。

## 监控器

<ItemGrid>
  <ItemIcon id="basic_matrix_monitor_core" />
  <ItemIcon id="advanced_matrix_monitor_core" />
  <ItemIcon id="elite_matrix_monitor_core" />
  <ItemIcon id="ultimate_matrix_monitor_core" />
  <ItemIcon id="advanced_matrix_monitor_core_extend" />
</ItemGrid>

结构的**主方块**：提供矩阵等级、保存样板库存、承载 AE 频道节点、驱动执行器。
扩展变体额外开放 GUI 的信息页。

## 变压器与有源变压器

<Row>
  <ItemImage id="lv_matrix_transformer" scale="1.5" />
  <ItemImage id="ev_matrix_transformer" scale="1.5" />
  <ItemImage id="matrix_active_transformer" scale="1.5" />
</Row>

低电压核心要在高等级矩阵里工作需要升压链，变压器提供单级升压；有源变压器一次性满足所有等级。
它们只影响成型安全检查，不提供 EU。

## 超净间与过滤器

<Row>
  <ItemImage id="matrix_cleanroom" scale="1.5" />
  <ItemImage id="matrix_filter_casing" scale="1.5" />
  <ItemImage id="matrix_sterile_filter_casing" scale="1.5" />
</Row>

内部最多 1 个超净间，外壳上的过滤器决定它是否可用、是哪一种类型。

## 空核心

<ItemImage id="empty_matrix_core" scale="1.5" />

所有内部核心的原料，也是结构里最便宜的填充物——空核心放在内部完全合法，
所以「先塞满空核心，再逐个换成核心」是标准的搭建方式。
