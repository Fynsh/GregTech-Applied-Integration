# 1.1.0-beta — AE 原生主副产物切换与保底倍增

这是 `GregTech - Applied Integration` 的 **1.1.0-beta**。本版本把概率副产物的选择彻底交回 AE：JEI 先编码一张包含全部产物的第一样板，之后按 AE 样板编码终端自带的「切换主副产物」按钮，模组在服务端计算保底、倍增并覆写样板。

> **Beta 提示**
>
> - 概率副产物切换已完成实机验证，但整体尚未做完整长期生存回归。
> - 请勿直接用于重要存档；升级前备份。

## 主要变化

### 第一样板

- JEI「编写样板」生成普通结构：
  - AE 主产物 = 原配方主产物；
  - AE 副产物 = 原配方**全部**副产物；
  - 不添加任何本模组 tooltip。
- 服务端同时把全部产物写入 AE 终端的处理产物槽，让 AE 原生切换按钮有队列可轮询。

### AE 原生切换

- 输出槽里是 GTAI 样板时，按 AE 自带的「切换主副产物」按钮：
  - AE 自己完成队列轮询（整体左移，主产物移到队尾）；
  - 模组在服务端读取轮询后的完整队列，计算保底并覆写样板；
  - 不新增按钮，不自行移动产物槽。

### 保底与倍增

- 目标概率产物 `N = ceil(maxChance / chance)`；
- 切换后样板：
  - 本次轮到的概率产物 = AE 主产物（1 份，保底）；
  - 原配方主产物 = AE 副产物（×N）；
  - 其余副产物 = AE 副产物（×N）；
  - 输入 = 基础输入 ×N；
  - 产物顺序跟随 AE 当前队列。
- 每次切换都从配方标称值与基础输入重新计算，**不会重复倍增**（修复 8×8、128 之类累乘）。
- 连续切换时按 AE 队列依次到达副1、副2、再回到原主产物。

### Tooltip

切换后样板只显示：

- `保底目标：X（N 次，额外几率 p%）`
- `第一样板配方主产物：Y`

第一样板与其余副产物不添加 tooltip。

### 删除旧交互

- 删除切换图标 `turning.png`、`BatchSwitchOverlay`、`ClientBatchState`、`SwitchBatchTargetPacket`；
- 删除 `batchPatternsEnabled` / `maxBatchRuns` 配置；
- 删除 Shift 编码提示与剩余图标语言键；
- 网络协议升级到 **v13**。

## 修复

- 修复切换后样板产物顺序与 AE 队列不一致，导致主产物与第一副产物互换、无法到达第二个副产物的问题。
- 修复切换时读取产物槽里已经倍增过的数量，造成指数级累乘的问题。
- 修复第一样板只声明确定产物、概率副产物无法通过 AE 下单的问题。
- 旧版样板因产物契约/协议变化会被标记为 `PATTERN_OUTDATED`。

## 升级说明

- 客户端与服务端都必须替换为 `gtai-1.1.0-beta.jar`（协议 v13）。
- 旧版第一样板/切换后样板请重新用 JEI 编码；旧样板里可能残留旧契约或倍增数量。
- 旧 `config/gtai-common.toml` 中残留的批次配置键会被忽略。

## 环境要求

- Minecraft 1.20.1
- Forge 47.4.10
- GregTech CEu Modern 7.5.3+
- Applied Energistics 2 15.4.11+
- GuideME
- JEI 15.20.0.x（编码样板需要）
- Java 17

## 验证

- `gradlew build` 通过。
- 产物：`build/libs/gtai-1.1.0-beta.jar`。
- 服务端启动通过，Mixin 正常注入 AE 样板编码终端。
- 实机验证：JEI 编码第一样板 → AE 切换按钮 → 副产物保底样板，连续切换可到达多个副产物；用户确认通过。
- 服务端模拟 AE 队列轮询验证：

```text
firstQueue = [crushed_tungstate_ore x2, manganese_dust x1, granite_dust x1]

step1 N=8:
  [manganese_dust x1, granite_dust x8, crushed_tungstate_ore x16]

step2 N=2（模拟槽位已被上一次倍增结果填充）:
  [granite_dust x1, crushed_tungstate_ore x4, manganese_dust x2]
  matches=true
```

## 已知限制

- 本版本仍是 Beta，未完成完整长期生存与极端 AE 网络回归。
- 切换依赖 AE 样板编码终端的处理产物槽；请先完成第一样板编码再切换。
- AE 只按主产物下单；切换后样板中的倍增副产物是契约/展示数量，执行时仍按 GT 实际概率结算。
- 只对 OR 概率逻辑下的概率产物做保底；非 OR 逻辑或确定性副产物无法计算保底时回退为第一样板。
- 由于 AE2 衍生物品贴图（CC BY-NC-SA 3.0），编译出的 jar 为非商业使用。
