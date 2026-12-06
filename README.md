# GregTech - Applied Integration

把 **GregTech CEu Modern（GTCEu）** 的配方体系接入 **Applied Energistics 2（AE2）** 的 Forge 1.20.1 附属模组，全程由DeepSeek Harness开发，使用DeepSeek-V4.1-Flash模型。

玩家用矩阵多方块接收 AE2 样板，按样板对应的 GT 配方执行，再把产物送回 ME 网络；矩阵等级、处理核心、速度核心、超频、断电与离线产物都由监控器统一管理。

> 当前版本：`beta1.0.0`（Beta）<br>
> 环境：Minecraft 1.20.1 / Forge 47.4.10 / GTCEu 7.5.3+ / AE2 15.4.11+<br>
> 仓库：<https://github.com/Fynsh/GregTech-Applied-Integration><br>
> 发布说明：[RELEASE_NOTES.md](RELEASE_NOTES.md)

> **Beta 提示**：核心链路已跑通，但尚未完成全面实机回归；请勿直接用于长期生存存档。

## 特性

- **4 类矩阵**：组装、电路组装、材料、流体材料。
- **129 个方块 + 2 个物品 + 134 条配方**，生存可获得。
- **监控器决定等级**：基础/高级/精英/终极分别对应 HV/EV/IV/LuV；外壳只表达族。
- **AE2 接入**：框架作为端口，监控器按频道预算建节点，支持频道不足时按槽位降级。
- **配方执行器**：处理核心并行、按电压优先与 GT 标准超频、速度核心加速、断电策略、AE 离线产物缓存。
- **矩阵 GUI**：9×4 可滚动样板页，信息页展示核心/变压器/超净间/频道/运行状态；JEI 可编码与拖入样板。

## 环境要求

| 组件 | 版本 |
|---|---|
| Minecraft | 1.20.1 |
| Forge | 47.4.10（47.x） |
| GregTech CEu Modern | 7.5.3 ~ 7.5.x |
| Applied Energistics 2 | 15.4.11 ~ 15.x |
| JEI | 15.20.0.x（编码样板需要） |
| Java | 17 |

AE2 与 GTCEu 是强制依赖；GuideME 是 AE2 的前置；JEI 缺失时只禁用编码样板联动。

## 安装

1. 安装 Minecraft 1.20.1 + Forge 47.4.10。
2. 将 GTCEu、AE2、GuideME、JEI 与本模组放入 `mods/`。
3. 启动游戏。

## 快速开始

1. **做组件**：AE2 的运算/逻辑/工程处理器各 1 + 湮灭核心 + 成型核心 + 5 福鲁伊克斯水晶 → 5 个应用集成组件。
2. **做框架/玻璃**：组件 + 铝框架 + 聚乙烯 → 矩阵框架；组件 + 钢化玻璃 + 聚乙烯 → 矩阵玻璃。
3. **选族**：框架 + 对应颜色的光通染色球 → 组装（绿）/电路组装（黄绿）/材料（青）/流体材料（蓝）。
4. **做核心**：空核心 + 对应机器/样板供应器/速度卡/变压器 → 处理核心、样板供应器核心、速度核心、变压器。
5. **做监控器**：空核心 + 该等级材料框架 + 组件 + 该等级传感器 → 对应等级的监控器。
6. **搭结构**：最小可用为 **4×4×4**（内部 8 格）：1 监控器 + 1 样板供应器 + 1 处理核心 + 5 空核心，外壳含 1 个 HV 以上 GT 能源仓。
7. **接 AE**：把线缆接到任意矩阵框架；右键框架/玻璃打开 GUI。
8. **编码**：在 AE2 样板编码终端用 JEI「编写样板」生成矩阵样板，放入样板页，下单。

> 主要配方使用 GT 组装机；染色与扩展升级使用工作台。监控器材料框架按等级取不锈钢/钛/钨钢/HSS-S。

## 方块与结构

| 类别 | 数量 |
|---|---:|
| 通用框架 + 族框架 | 2 + 8 |
| 玻璃 | 2 |
| 样板供应器核心 | 2 |
| 处理核心 | 84 |
| 速度核心 | 12 |
| 监控器 | 8 |
| 变压器 | 6 |
| 其它 | 5 |
| **合计** | **129** |

结构规则：

- 轴对齐实心长方体，边长（含外壳）3..16；
- 8 个顶点必须是矩阵框架；棱只允许框架或能源仓；表面允许框架、玻璃、能源仓、过滤器；
- 内部必须填满矩阵方块，恰好 1 个 GT 能源输入仓（≥ HV）与恰好 1 个监控器；
- 框架必须同族；玻璃可选；超净间最多 1 个；
- 样板供应器/速度核心不带族；处理核心按处理类型匹配；监控器不带族，只提供等级。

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

- 能源仓电压高于矩阵等级 → 成型时爆炸（电量为 0 时先标记，接电后爆炸）；
- 低于矩阵等级的核心需要「有源变压器」或连续升压链，否则爆炸；
- 高于矩阵等级的核心不写入监控器数据。

## AE2 接入与频道

```text
频道数 = channels.base + channels.perPatternProviderCore × 样板供应器等价数量
```

- 监控器创建频道节点；框架每个贴线缆的面创建一个端口，端口不占结构频道；
- 只有框架能接 AE，玻璃/核心不能；
- 实际链接按 `node.isActive()` 统计；频道不足时，只有超出可用容量的样板槽被标记为过载，其余样板照常工作；
- 重进世界/重接线后会延迟重扫并恢复。

## 监控器与 GUI

- 右键框架或玻璃打开 GUI，左侧「信息 / 样板」两个页签；
- 信息页只对**扩展监控器**开放：AE 状态、频道、核心与变压器、超净间、运行状态；
- 样板页 9×4 槽、可滚动，按矩阵族限制样板类型；不可执行样板叠加红色滤镜并显示原因；
- 监控器保存结构详情、样板库存与运行状态到 NBT；拆掉监控器会掉落已存样板。

## 样板与 JEI

- 4 种编码样板：组装、电路组装、材料、流体材料；
- 在 AE2 样板编码终端中，对 GT 配方点击 JEI「编写样板」，消耗 1 个 AE2 空白样板生成矩阵样板；
- 编码时校验配方存在与产物白名单；执行时再次校验，防止改 NBT 的样板凭空产出。

## 配置

配置文件：`config/gtai-common.toml`。

| 段 | 主要项 |
|---|---|
| `multiBlock` | `minSize` / `maxSize` / `monitorDataRetentionTicks` |
| `channels` | `base` / `perPatternProviderCore` |
| `patternStorage` | `slotsPerProvider` |
| 扩展等价 | 处理/样板供应器/速度核心的扩展等价数量 |
| `runtime` | 并发、并行、速度核心、断电策略、产物缓存、严格校验 |

## 构建

需要 JDK 17，使用仓库自带 Wrapper：

```bash
gradlew.bat build      # Windows
./gradlew build        # Linux / macOS
gradlew.bat runClient
```

产物：`build/libs/gtai-beta1.0.0.jar`。

调试命令（需要 OP）：

```text
/gtai matrix status <pos>
/gtai matrix start <pos> <slot>
```

## 许可证

本项目**以 MIT License 为主**（见 [LICENSE](LICENSE)）。例外：

- `assets/gtai/textures/item/` 下的物品贴图衍生自 **Applied Energistics 2**，按 **CC BY-NC-SA 3.0** 发布（[文本](LICENSES/CC-BY-NC-SA-3.0.txt)）；包含这些贴图的 jar/整合包不得主要用于商业利益。
- `empty_matrix_core`、`matrix_frame` 及相关 `frame.png` 素材衍生自 **ExtendedAE**，按 **LGPL-3.0** 发布（[LGPL](LICENSES/LGPL-3.0.txt) / [GPL](LICENSES/GPL-3.0.txt)）。

完整范围与归属见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。许可证文本与声明随 jar 分发于 `META-INF/`。

## 致谢

- [GregTech CEu Modern](https://github.com/GregTechCEu/GregTech-Modern)
- [Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2)
- [Just Enough Items](https://github.com/mezz/JustEnoughItems)
- [Minecraft Forge](https://github.com/MinecraftForge)
- [ExtendedAE](https://github.com/GlodBlock/ExtendedAE)

开发：Fynsh（设计/评审/测试）+ DeepSeek 编码代理（实现/文档）。
