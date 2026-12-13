---
navigation:
  title: 快速开始
  position: 10
  icon: matrix_frame
item_ids:
  - gtai:matrix_frame
  - gtai:matrix_glass
---

# 快速开始

从零到「AE 下单、矩阵产出」一共八步。整套流程只需要组装机 + AE2 + 一个 HV 以上的能源仓。

## 1. 做组件

<ItemImage id="integration_component" scale="2" float="left" />

**应用集成组件** 是整条产业链的种子：AE2 的运算/逻辑/工程处理器各 1 + 湮灭核心 +
成型核心 + 5 个福鲁伊克斯水晶，一次产出 5 个。

<RecipeFor id="gtai:integration_component" fallbackText="配方：组装机 30 EU/t，见 JEI" />

<br clear="all" />

## 2. 做框架与玻璃

<Row>
  <ItemImage id="matrix_frame" scale="1.5" />
  <ItemImage id="matrix_cleanroom_frame" scale="1.5" />
  <ItemImage id="matrix_glass" scale="1.5" />
</Row>

组件 + 铝框架 + 聚乙烯（或 PVC）→ 矩阵框架；组件 + 钢化玻璃 + 聚乙烯 → 矩阵玻璃。
超净框架/超净玻璃用不锈钢框架与 GT 超净玻璃做，用于需要超净间的配方。

## 3. 选族（染色）

框架本身不带族。用 AE2 的**光通染色球**给通用框架染色，得到四族框架之一：

| 染色球 | 得到 |
| --- | --- |
| 绿色 | 组装矩阵框架 |
| 黄绿色 | 电路组装矩阵框架 |
| 青色 | 材料矩阵框架 |
| 蓝色 | 流体材料矩阵框架 |

超净框架同理（染色后得到对应族的超净框架）。染色是**工作台无序合成**，不消耗组装机。

## 4. 做核心

<ItemGrid>
  <ItemIcon id="empty_matrix_core" />
  <ItemIcon id="matrix_pattern_provider_core" />
  <ItemIcon id="hv_assembly_matrix_processing_core" />
  <ItemIcon id="hv_matrix_speed_core" />
  <ItemIcon id="hv_matrix_transformer" />
</ItemGrid>

一切核心都是「空核心 + 一台对应机器/卡」：

- **处理核心**：空核心 + 对应 GT 机器（组装机、研磨机、切割机……），决定矩阵能做什么；
- **样板供应器核心**：空核心 + AE2 样板供应器，决定能存多少样板；
- **速度核心**：空核心 + AE2 速度卡 + 同电压能源仓，缩短单个任务的时长；
- **变压器**：空核心 + GT 变压器，参与低电压核心的升压链。

## 5. 做监控器

<ItemGrid>
  <ItemIcon id="basic_matrix_monitor_core" />
  <ItemIcon id="advanced_matrix_monitor_core" />
  <ItemIcon id="elite_matrix_monitor_core" />
  <ItemIcon id="ultimate_matrix_monitor_core" />
</ItemGrid>

空核心 + 该等级材料框架 + 组件 + 该等级 GT 传感器。**监控器等级就是矩阵等级上限**：

| 监控器 | 材料框架 | 最高电压 |
| --- | --- | --- |
| 基础 | 不锈钢 | HV |
| 高级 | 钛 | EV |
| 精英 | 钨钢 | IV |
| 终极 | HSS-S | LuV |

监控器还分**普通**与**扩展**两种：扩展监控器多一个「信息」页签（见 [监控器与 GUI](monitor-gui.md)）。
扩展版用 AE2 的查看单元升级。

## 6. 搭结构（最小 4×4×4）

最小可用结构是 **4×4×4**，内部正好 8 格：

- 外壳：24 个框架/玻璃，其中**一个 HV 以上能源输入仓**；
- 内部 8 格：1 个监控器 + 1 个样板供应器核心 + 1 个处理核心 + 5 个空核心；
- 8 个顶点必须是族框架（不能是能源仓、不能是玻璃）。

<div class="notification is-info">
  结构允许你把内部填满任意矩阵方块，但至少要有 1 个监控器与 1 个处理核心才能干活。
  详细规则见 [结构规则](structure.md)。
</div>

## 7. 接 AE

<ItemImage id="ae2:fluix_glass_cable" scale="1.5" />

把 AE2 线缆（或总线）接到**任意矩阵框架**上即可；玻璃和核心接不了。接好后框架会成为
AE 网络端口，监控器按频道预算入网。频道数不够时矩阵仍能运行，只是超出的样板槽会被标记为
「过载」——细节见 [AE2 接入与频道](ae2-channels.md)。

## 8. 编码样板

<ItemGrid>
  <ItemIcon id="assembly_processing_pattern" />
  <ItemIcon id="circuit_assembly_processing_pattern" />
  <ItemIcon id="material_processing_pattern" />
  <ItemIcon id="fluid_material_processing_pattern" />
</ItemGrid>

在 AE2 样板编码终端里，对任意 GT 配方点 JEI 的「编写样板」，会生成对应族的**编码样板**，
塞进监控器的样板槽即可。产物和概率副产物怎么处理，见 [样板与概率副产物](patterns.md)。

<div class="notification is-success">
  到这里已经能跑了：在 AE2 里下单，矩阵会自己选核心、耗电、结算产物。
  剩下的只是把并行、速度和超频调到满意。
</div>
