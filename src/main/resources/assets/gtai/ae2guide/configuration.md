---
navigation:
  title: 配置与命令
  position: 100
  icon: matrix_active_transformer
---

# 配置与命令

配置文件：`config/gtai-common.toml`（服务端通用配置）。改完需要重启或重载存档。

下面每组用「段名」作小标题，条目格式是「键（默认值）：说明」。

## multiBlock

- `minSize`（3）：最小边长，含外壳；
- `maxSize`（16）：最大边长，含外壳；
- `monitorDataRetentionTicks`（600）：结构失效后数据保留时长，30 秒。

## channels

- `base`（1）：矩阵固定消耗的频道；
- `perPatternProviderCore`（1）：每个等价样板供应器消耗的频道。

## patternStorage

- `slotsPerProvider`（9）：每个等价样板供应器的样板槽数。

## 扩展等价

- `processingCore.extendedEquivalent`（2）：1 个扩展处理核心算几个普通核心；
- `patternProvider.extendedEquivalent`（2）：扩展样板供应器的折算；
- `speedCore.extendedEquivalent`（2）：扩展速度核心的折算。

## runtime

- `enabled`（true）：关掉后矩阵只存样板，不暴露给 AE；
- `maxConcurrentTasks`（64）：同时运行的任务上限；
- `parallelPerProcessingCore`（2）：每个等价处理核心的并行；
- `maxParallelPerVoltage`（16）：每个电压层的并行上限，各处理类型共享；
- `maxSpeedCoresPerTask`（2）：单个任务最多分配的速度核心；
- `speedCoreReduction`（0.25）：每个速度核心减少的时长比例；
- `minDurationTicks`（1）：时长下限；
- `onPowerLoss`（`RESET_PROGRESS`）：断电策略，另一个值是 `CONSUME_INPUTS`；
- `outputBufferEntries`（64）：离线产物的条目上限；
- `strictRecipeValidation`（true）：校验样板声明的产物是否与配方一致。

把 `strictRecipeValidation` 关掉可以放宽「样板产物与配方不匹配」的判定，
但**不建议**：旧版/改过 NBT 的样板会让 AE 等不到产物。

## 调试命令

需要 OP（权限等级 2）：

```text
/gtai matrix status <pos>
/gtai matrix start <pos> <slot>
```

- `status` 打印该位置监控器的运行状态（任务数、EU/t、并行、缓存）；
- `start` 从指定样板槽构建计划、**从 ME 网络抽取所需输入**并启动一次任务，
  主要用于在没有 AE 自动合成的情况下验证执行器。

<div class="notification is-warning">
  `start` 会真的扣掉网络里的材料。测试时请用便宜配方。
</div>

## 网络与兼容

- 网络协议版本 **v13**：客户端与服务端必须使用同一版本；
- 依赖范围：GTCEu `[7.5.3, 7.6)`、AE2 `[15.4.11, 16)`；
- JEI 是可选的：没有 JEI 时只是不能一键编码样板，矩阵其它功能照常。
