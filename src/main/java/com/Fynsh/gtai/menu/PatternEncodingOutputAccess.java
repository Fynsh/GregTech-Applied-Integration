package com.Fynsh.gtai.menu;

import appeng.util.ConfigInventory;

/**
 * 由 Mixin 实现：暴露 AE 样板编码终端的处理产物槽（{@link ConfigInventory}）。
 *
 * <p>第一样板编码时把配方的全部产物写入这些槽，AE 自带的“切换主副产物”按钮才能按
 * 配方产物队列轮询；否则 AE 的槽位是空的，切换按钮不会产生可用的轮询状态。</p>
 */
public interface PatternEncodingOutputAccess {

    ConfigInventory gtai$encodedOutputs();
}
