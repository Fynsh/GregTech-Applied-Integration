---
navigation:
  title: 总览
  position: 0
  icon: integration_component
item_ids:
  - gtai:integration_component
---

# 应用集成指南

**GregTech - Applied Integration** 把 **格雷科技现代版（GTCEu）** 的配方体系接进
**应用能源2（AE2）** 的 ME 网络：玩家搭一座「应用集成矩阵」多方块，用监控器接收 AE2
样板，矩阵按样板对应的 GT 配方耗电执行，再把产物送回 ME 网络。

一句话概括玩法：

> 在 AE2 里下单 → 矩阵自己选核心、自己耗电、自己按 GT 概率结算产物 → 产物回到 ME。

## 你需要先有的东西

<Row>
  <ItemImage id="gtceu:hv_energy_input_hatch" scale="1.5" />
  <ItemImage id="ae2:pattern_encoding_terminal" scale="1.5" />
  <ItemImage id="gtceu:hv_assembler" scale="1.5" />
</Row>

| 组件 | 用途 |
| --- | --- |
| GTCEu **HV 以上**能源输入仓 | 矩阵唯一的电源入口，同时也是成型门槛 |
| AE2 **样板编码终端** + 空白样板 | 编码矩阵用的处理样板 |
| GTCEu **组装机** | 本模组几乎所有配方都在组装机里（30 EU/t） |
| JEI | 「编写样板」联动依赖 JEI，缺 JEI 只是不能一键编码，其余功能不受影响 |

## 四类矩阵

矩阵的种类由**外壳框架**决定，每种只接收自己那一类配方：

<ItemGrid>
  <ItemIcon id="assembly_matrix_frame" />
  <ItemIcon id="circuit_assembly_matrix_frame" />
  <ItemIcon id="material_matrix_frame" />
  <ItemIcon id="fluid_material_matrix_frame" />
</ItemGrid>

| 族 | 框架 | 能执行的处理 |
| --- | --- | --- |
| 组装 | 组装矩阵框架 | 组装机 |
| 电路组装 | 电路组装矩阵框架 | 电路组装机 |
| 材料 | 材料矩阵框架 | 切割机/车床/线材轧机、研磨机、压模/锻造锤/冲压/打包/压缩/卷板 |
| 流体材料 | 流体材料矩阵框架 | 提取机、流体固化器 |

## 本指南怎么读

<SubPages />

如果你只想尽快把第一座矩阵跑起来，直接看 [快速开始](getting-started.md)；如果结构一直不成型，
先看 [结构规则](structure.md) 再看 [故障排查](troubleshooting.md)。

<div class="notification is-warning">
  当前版本为 1.1.0-beta：核心链路已实机验证，但长期生存、极端 AE 网络与完整断电回归仍未完成。
  客户端与服务端必须使用同一版本（网络协议 v13）。
</div>
