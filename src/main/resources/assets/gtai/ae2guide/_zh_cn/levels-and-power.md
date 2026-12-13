---
navigation:
  title: 等级与电压
  position: 30
  icon: basic_matrix_monitor_core
item_ids:
  - gtai:basic_matrix_monitor_core
  - gtai:matrix_active_transformer
---

# 等级与电压

矩阵的「天花板」由两件事共同决定：**监控器等级**与**能源仓电压**。等级决定了矩阵能执行
多高电压的配方、能使用多高电压的核心。

## 等级表

| 监控器 | 矩阵等级 | 最高电压 |
| --- | --- | --- |
| 基础监控器 | Basic | HV |
| 高级监控器 | Advanced | EV |
| 精英监控器 | Elite | IV |
| 终极监控器 | Ultimate | LuV |

有效等级取两者中较小的那个：

- 能源仓高于 LuV（ZPM、UV、UHV……）时按 **Ultimate** 处理；
- 能源仓低于 HV 时结构**直接不成型**；
- 外壳（框架/玻璃）不携带等级，等级只来自内部那一个监控器。

## 电压高于矩阵等级：能源仓会炸

成型瞬间会检查能源仓。如果**能源仓电压高于矩阵等级**，能源仓会被炸掉：

<ItemImage id="gtceu:hv_energy_input_hatch" scale="1.5" />
<ItemImage id="gtceu:iv_energy_input_hatch" scale="1.5" />

<div class="notification is-danger">
  例如：基础监控器（HV）+ EV 能源仓 = 成型时能源仓爆炸。
  想要 EV 能源仓，就先换高级监控器。
</div>

有一个例外：**能源仓里没有电时不会立刻爆**。矩阵会记住这个能源仓，等它第一次接上电的瞬间再引爆。

## 电压低于矩阵等级：核心会炸

速度核心与处理核心也有电压。**低于矩阵等级**的核心必须有一条合法的升压路径，否则会炸：

| 情况 | 结果 |
| --- | --- |
| 核心电压 = 矩阵等级 | 正常 |
| 核心电压 **高于** 矩阵等级 | 不炸，但**不参与计算**（监控器数据里直接忽略它） |
| 核心电压低于矩阵等级，且缺少升压路径 | 成型时**炸掉该核心** |
| 核心电压低于矩阵等级，但有完整升压链 | 正常参与计算 |

「完整升压链」的定义：从核心电压开始，**每一级**都要有一个对应电压的变压器；
或者结构里放了**有源变压器**（它一次性满足所有等级）。

| 例子 | 需要的升压 |
| --- | --- |
| 核心 LV，矩阵 IV | MV、HV、EV 三级变压器，或 1 个有源变压器 |
| 核心 HV，矩阵 IV | 只需 EV 变压器，或 1 个有源变压器 |

<Row>
  <ItemImage id="lv_matrix_transformer" scale="1.5" />
  <ItemImage id="mv_matrix_transformer" scale="1.5" />
  <ItemImage id="hv_matrix_transformer" scale="1.5" />
  <ItemImage id="matrix_active_transformer" scale="1.5" />
</Row>

## 扩展核心的等价数量

扩展变体（`_extend`）不是「更强」，而是**按倍数折算成普通核心**参与计算。默认倍率都是 2：

| 扩展方块 | 折算 |
| --- | --- |
| 扩展处理核心 | 2 个普通处理核心 |
| 扩展样板供应器核心 | 2 个普通样板供应器核心 |
| 扩展速度核心 | 2 个普通速度核心 |

倍率在配置里可改（`processingCore.extendedEquivalent` 等）。折算发生在**成型写入监控器时**，
所以拆换核心后等价数量会立即重算。

## 电压与配方

矩阵执行配方时，配方自身的 EU 等级决定它需要多高的核心：

- 用**能覆盖配方等级的最高电压核心**运行（高电压核心优先被占用）；
- 高出来的每一级电压都会触发一次 GT 标准超频（EU ×4、时间 ×0.5）；
- 配方 EU/t 超过「能源仓输入电压 × 输入电流」时，任务根本建不起来（不会白占并行和材料）。

超频与并行的细节见 [配方执行器](runtime.md)。
