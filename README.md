# GregTech - Applied Integration

> 把 **GregTech CEu Modern（GTCEu）** 的配方体系接入 **Applied Energistics 2（AE2）** 的 ME 网络。
> 玩家搭一座「应用集成矩阵」，用监控器接收 AE2 样板，矩阵按样板对应的 GT 配方耗电执行，再把产物送回 ME。

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62b47a?style=flat-square)
![Forge](https://img.shields.io/badge/Forge-47.4.10-6b7c93?style=flat-square)
![GTCEu](https://img.shields.io/badge/GTCEu-7.5.3-6b7c93?style=flat-square)
![AE2](https://img.shields.io/badge/AE2-15.4.11-6b7c93?style=flat-square)
![Version](https://img.shields.io/badge/version-1.2.0--beta-orange?style=flat-square)
![License](https://img.shields.io/badge/license-MIT%20%2B%20exceptions-blue?style=flat-square)

**当前版本 `1.2.0-beta`** · [发布说明](RELEASE_NOTES.md) · [游戏内指南](src/main/resources/assets/gtai/ae2guide/index.md)

[English](README.en.md) | **中文**

> **Beta 提示**：核心链路已完成实机验证，但整体尚未做完整长期生存回归；请勿直接用于重要存档。

## 目录

- [它是什么](#它是什么)
- [特性](#特性)
- [1.2.0 版本亮点](#120-版本亮点)
- [环境要求](#环境要求)
- [安装](#安装)
- [快速开始](#快速开始)
- [游戏内指南](#游戏内指南)
- [方块与结构](#方块与结构)
- [等级与电压](#等级与电压)
- [AE2 接入与频道](#ae2-接入与频道)
- [监控器与 GUI](#监控器与-gui)
- [样板与概率副产物](#样板与概率副产物)
- [配置](#配置)
- [构建与开发](#构建与开发)
- [兼容性与已知限制](#兼容性与已知限制)
- [许可证](#许可证)
- [致谢](#致谢)

## 它是什么

AE2 擅长「按样板自动合成」，但它不知道格雷机器怎么跑配方；GTCEu 有配方，却没有把配方暴露给 ME 的方式。
本模组补上中间这一层：

```text
AE2 下单  ->  矩阵接收样板  ->  选处理核心/并行  ->  按 GT 配方耗电执行  ->  产物回到 ME
```

矩阵的种类由**外壳框架**决定（组装 / 电路组装 / 材料 / 流体材料），等级由**内部监控器**决定，
并行与超频由**处理核心**和**速度核心**决定，电源只有一个入口——外壳上的 **GT 能源输入仓**。

## 特性

- **4 类矩阵**：组装、电路组装、材料、流体材料，共 **129 个方块 + 7 个物品 + 135 条配方**，全部生存可获得。
- **监控器决定等级**：基础 / 高级 / 精英 / 终极分别对应 HV / EV / IV / LuV；外壳只表达族。
- **AE2 原生接入**：框架即端口，监控器按频道预算建节点；频道不足时按槽位降级而不是整机罢工。
- **完整执行器**：处理核心并行、按电压优先、GT 标准超频、速度核心加速、断电策略、离线产物缓存。
- **产物按实际配方**：主产物稳定产出，概率副产物按 GT 自身的概率逻辑摇出，样板不再决定产出。
- **概率副产物可下单**：借用 AE 自带的「切换主副产物」按钮计算保底并覆写样板。
- **监控器 GUI**：9×4 可滚动样板页；扩展监控器另有信息页（核心/变压器/超净间/频道/运行状态）。
- **游戏内指南**：12 页 GuideME 指南，覆盖从搭结构到排错的全流程。

## 1.2.0 版本亮点

**双语的游戏内指南，以及外壳方块的建造提示。**

- **GuideME 指南**：12 页（`gtai:guide`，1 书 + 1 组件），覆盖总览、快速开始、结构、电压、频道、GUI、样板、执行器、方块、配方、配置、排错；
- **双语**：英文页面在 `assets/gtai/ae2guide/`（默认语言 `en_us`），中文在 `_zh_cn/`，GuideME 按客户端语言自动选择；
- **页面即文档**：纯 Markdown + frontmatter，改文案不用动代码；
- **建造提示**：矩阵框架与玻璃的物品提示会写明——需要 1 个电压合适的能源仓（≥ HV 且不高于矩阵等级），且能源仓不能装在 8 个顶点上。

细节见 [游戏内指南](#游戏内指南) 与 [RELEASE_NOTES.md](RELEASE_NOTES.md)。

### 1.1.0（已发布）

用 **AE 原生按钮**切换概率副产物：第一样板声明全部产物，按 AE 自带的「切换主副产物」后计算保底
`N = ceil(maxChance / chance)` 并覆写样板，顺序跟随 AE 队列、不会重复倍增；网络协议 **v13**，
旧样板会被标记为 `PATTERN_OUTDATED`。详见 [样板与概率副产物](#样板与概率副产物)。

## 环境要求

| 组件 | 版本 | 说明 |
|---|---|---|
| Minecraft | 1.20.1 | |
| Forge | 47.4.10（47.x） | |
| GregTech CEu Modern | 7.5.3 ~ 7.5.x | 强制依赖 |
| Applied Energistics 2 | 15.4.11 ~ 15.x | 强制依赖 |
| GuideME | 20.1.x | AE2 的前置，指南也依赖它 |
| JEI | 15.20.0.x | 编码样板需要；缺失时只禁用联动 |
| Java | 17 | |

## 安装

1. 安装 Minecraft 1.20.1 + Forge 47.4.10；
2. 把 GTCEu、AE2、GuideME、JEI 与本模组放进 `mods/`；
3. 启动游戏。

客户端与服务端必须使用**同一版本**的 jar（协议 v13）。

## 快速开始

1. **做组件**：AE2 运算/逻辑/工程处理器各 1 + 湮灭核心 + 成型核心 + 5 福鲁伊克斯水晶 → 5 个应用集成组件。
2. **做框架/玻璃**：组件 + 铝框架 + 聚乙烯 → 矩阵框架；组件 + 钢化玻璃 + 聚乙烯 → 矩阵玻璃。
3. **选族**：框架 + 对应颜色的光通染色球 → 组装（绿）/ 电路组装（黄绿）/ 材料（青）/ 流体材料（蓝）。
4. **做核心**：空核心 + 机器 / 样板供应器 / 速度卡 / 变压器 → 处理核心、样板供应器核心、速度核心、变压器。
5. **做监控器**：空核心 + 该等级材料框架 + 组件 + 该等级传感器。
6. **搭结构**：最小 **4×4×4**（内部 8 格）= 1 监控器 + 1 样板供应器 + 1 处理核心 + 5 空核心，外壳含 1 个 ≥ HV 的能源仓。
7. **接 AE**：线缆接到任意矩阵框架，右键框架/玻璃打开 GUI。
8. **编码**：AE2 样板编码终端里用 JEI「编写样板」，需要概率副产物时按 AE 的「切换主副产物」。

> 主要配方在 GT 组装机（30 EU/t）；染色、扩展升级与指南书在工作台。
> 监控器材料框架按等级取不锈钢 / 钛 / 钨钢 / HSS-S。

## 游戏内指南

模组自带一本 **GuideME** 指南（`gtai:guide`，配方：1 书 + 1 应用集成组件），右击打开，
也可以从 GuideME 的「打开指南」快捷键进入。

12 页内容：总览、快速开始、结构规则、等级与电压、AE2 接入与频道、监控器与界面、
样板与概率副产物、配方执行器、方块总览、配方链、配置与命令、故障排查。

- **双语**：根目录是英文（默认语言 `en_us`），中文在 `_zh_cn/`；玩家语言没有对应页面时回退到英文；
- 页面是纯资源文件：`src/main/resources/assets/gtai/ae2guide/*.md`，改完重新构建即可，不需要动代码；
- 新增语言：建 `ae2guide/_<语言>/` 目录，复制同名页面并翻译即可（页面 id 会去掉语言前缀，链接保持不变）；
- 开发时可在 `build.gradle` 打开 GuideME live preview，直接从源码目录编译并热重载。

## 方块与结构

| 类别 | 数量 |
|---|---:|
| 通用框架 + 族框架 | 2 + 8 |
| 玻璃 | 2 |
| 样板供应器核心 | 2 |
| 处理核心（6 电压 × 7 处理 × 2 变体） | 84 |
| 速度核心 | 12 |
| 监控器（4 等级 × 2 变体） | 8 |
| 变压器 | 6 |
| 其它（超净间 / 过滤器 / 有源变压器 / 空核心） | 5 |
| **合计** | **129** |

结构规则：

- 轴对齐实心长方体，边长（含外壳）**3..16**；
- **8 个顶点只能是矩阵框架**；棱只允许框架或能源仓；表面允许框架、玻璃、能源仓、过滤器；
- 内部必须填满矩阵方块，**恰好 1 个 GT 能源输入仓（≥ HV）**与**恰好 1 个监控器**；
- 框架必须同族；玻璃可选；超净间最多 1 个；
- 样板供应器 / 速度核心不带族；处理核心按处理类型匹配；监控器不带族，只提供等级。

框架与玻璃的物品提示里会写明电源要求：需要 1 个电压合适的能源仓，且不能装在 8 个顶点上。

## 等级与电压

| 监控器等级 | 最高电压 |
|---|---|
| 基础 Basic | HV |
| 高级 Advanced | EV |
| 精英 Elite | IV |
| 终极 Ultimate | LuV |

```text
matrix_level = min(能源仓等级, 监控器等级)
```

- 能源仓电压高于矩阵等级 → 成型时爆炸（电量为 0 时先标记，接电后引爆）；
- 低于矩阵等级的核心需要「有源变压器」或连续升压链，否则爆炸；
- 高于矩阵等级的核心不写入监控器数据。

## AE2 接入与频道

```text
频道数 = channels.base + channels.perPatternProviderCore × 样板供应器等价数量
```

- 监控器创建频道节点；框架每个贴线缆的面创建一个端口，端口不占结构频道；
- 只有框架能接 AE，玻璃 / 核心不能；
- 实际链接按 `node.isActive()` 统计；频道不足时只有超出可用容量的样板槽被标记为过载，其余照常工作；
- 重进世界 / 重接线后会延迟重扫并自动恢复。

## 监控器与 GUI

- 右键框架或玻璃打开 GUI，左侧「信息 / 样板」两个页签；
- 信息页只对**扩展监控器**开放：AE 状态、频道、核心与变压器、超净间、运行状态；
- 样板页 9×4 槽、可滚动，按矩阵族限制样板类型；不可执行样板叠加红色滤镜并显示原因；
- 监控器把结构详情、样板库存与运行状态写进 NBT；拆掉监控器会掉落已存样板。

## 样板与概率副产物

### 第一样板

在 AE2 样板编码终端对 GT 配方点 JEI「编写样板」，消耗 1 个空白样板：

- AE 主产物 = 原配方主产物；
- AE 副产物 = 原配方全部副产物；
- 不添加本模组 tooltip；
- 产物由服务端按实际配方推导，客户端只上传配方来源与输入。

### 切换后样板

输出槽里是 GTAI 样板时，按 **AE 自带的「切换主副产物」按钮**：

1. AE 按自己的产物队列轮询（整体左移，第一项移到队尾）；
2. 模组读取轮询后的新主产物；
3. 若它是概率副产物，计算 `N = ceil(maxChance / chance)`；
4. 覆写样板：

| 内容 | 数量 |
|---|---|
| 本次轮到的概率产物（AE 主产物） | 1 份（保底） |
| 原配方主产物 | 配方标称值 × N |
| 其余副产物 | 配方标称值 × N |
| 输入 | 基础输入 × N |

产物顺序跟随 AE 当前队列；每次切换都从配方标称值与基础输入重算，不会重复倍增。

### Tooltip 与限制

- 只有切换后样板显示两行：`保底目标：X（N 次，额外几率 p%）`、`第一样板配方主产物：Y`；
- 只对 `OR` 概率逻辑下的概率产物做保底；非 OR 逻辑或确定性副产物会回退为第一样板；
- 1.1.0 改变了样板产物契约，**旧样板会被标记为 `PATTERN_OUTDATED`**，请重新编码。

## 配置

配置文件：`config/gtai-common.toml`。

| 段 | 主要项 |
|---|---|
| `multiBlock` | `minSize` / `maxSize` / `monitorDataRetentionTicks` |
| `channels` | `base` / `perPatternProviderCore` |
| `patternStorage` | `slotsPerProvider` |
| 扩展等价 | 处理核心 / 样板供应器 / 速度核心的 `extendedEquivalent` |
| `runtime` | 并发、并行、速度核心、断电策略、产物缓存、严格校验 |

1.1.0 已删除 `batchPatternsEnabled` / `maxBatchRuns`：保底由 AE 切换按钮按需触发，旧配置残留键会被忽略。

## 构建与开发

需要 JDK 17，使用仓库自带 Wrapper：

```bash
gradlew.bat build      # Windows
./gradlew build        # Linux / macOS
gradlew.bat runClient
```

产物：`build/libs/gtai-1.2.0-beta.jar`

调试命令（需要 OP）：

```text
/gtai matrix status <pos>
/gtai matrix start <pos> <slot>
```

## 兼容性与已知限制

- 本版本为 Beta；核心链路已实机验证，长期生存、极端 AE 网络、完整断电/离线回归仍未完成；
- 切换依赖 AE 样板编码终端当前的处理产物槽，请先完成第一样板编码；
- AE 只按样板主产物下单；切换后样板中的倍增副产物是契约/展示数量，执行时仍按 GT 实际概率结算；
- 客户端与服务端必须同版本（协议 v13）；
- JEI 缺失时无法编码样板，其余功能不受影响；
- 依赖 GTCEu 7.5.x 与 AE2 15.x 的内部行为（超频常量、超净间条件、JEI 编码入口），上游大版本更新可能失效。

## 许可证

以 **MIT License** 为主（见 [LICENSE](LICENSE)）。例外：

- `assets/gtai/textures/item/` 下的物品贴图衍生自 **Applied Energistics 2**，按 **CC BY-NC-SA 3.0** 发布（[文本](LICENSES/CC-BY-NC-SA-3.0.txt)）；包含这些贴图的 jar / 整合包不得主要用于商业利益；
- `empty_matrix_core`、`matrix_frame` 及相关 `frame.png` 素材衍生自 **ExtendedAE**，按 **LGPL-3.0** 发布（[LGPL](LICENSES/LGPL-3.0.txt) / [GPL](LICENSES/GPL-3.0.txt)）。

完整范围与归属见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)，许可证文本随 jar 分发于 `META-INF/`。

## 致谢

- [GregTech CEu Modern](https://github.com/GregTechCEu/GregTech-Modern)
- [Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2)
- [Just Enough Items](https://github.com/mezz/JustEnoughItems)
- [Minecraft Forge](https://github.com/MinecraftForge)
- [ExtendedAE](https://github.com/GlodBlock/ExtendedAE)

开发：Fynsh（设计 / 评审 / 测试）+ DeepSeek 编码代理（实现 / 文档）。全流程使用 DeepSeek Harness 自动构建，使用 DeepSeek-V4.1-Flash 模型。
