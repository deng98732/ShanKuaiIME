# Changelog

All notable changes to **ShanKuaiIME** are documented in this file.

## [1.7.1] - 2026-12-26
### Added
- **拼音内部光标编辑（场景 B）**：打字组合过程中拖动空格键，不再提交英文拼音或删空整段，而是直接在顶部拼音预览中移动内部光标 `│`（如 `na│o'hao`）；修改拼错字母后中文候选词实时重算，上屏依然是正确中文。无未确认拼音时，拖动空格仍正常移动输入框里的中文光标。

## [1.6.3] - 2026-12-26
### Fixed
- 修复拖动空格移动光标时会把整段未确认拼音删空的问题：改为保留无分隔符的纯净字符（如 `yaobaomen`）在输入框中，顶部候选栏继续保留音节分隔预览（`yao'bao'men`），拖动光标后可自由补充和修改原有文字。

## [1.6.2] - 2026-12-24
### Fixed
- 修复拖动空格移动光标、切换输入框或关闭键盘时，`FinishComposing` 会把带分隔符的预览拼音（如 `yao'bao'men`）直接提交进输入框的 Bug；统一改为 `CancelComposing` 干净清除组合态。

## [1.6.1] - 2026-12-24
### Changed
- 剪贴板历史上限由 5 条扩充至 **25 条**。

## [1.6.0] - 2026-12-24
### Added
- **自定义短语触发码**（`QuickPhrases`）：支持 `yx=hello@example.com` 语法，打字输入触发码直接在候选栏弹出对应邮箱/地址/短语，短语面板显示角标。
- **大写金额与百分比计算器增强**（`CommandEngine`）：支持 `=1280rmb` / `=1280dx` 转为财务大写（`壹仟贰佰捌拾元整`），以及 `=200*85%` 折后价计算。
- **精简文本编辑条**：工具栏新增「编辑」面板（行首 / ← 左移 / 右移 → / 行尾 / 全选 / 复制 / 剪切 / 粘贴 / 剪贴板历史），并将闲置工具栏改为可横向滚动，避免窄屏挤压。

## [1.5.1] - 2026-12-24
### Fixed
- 修复空格键滑动移动光标后无法在光标处插入文字的问题：改用 `getExtractedText` + `finishComposingText` + `setSelection` 原子更新真实光标位置（按 Unicode 码点安全移动，不拆分 emoji），拖动前自动结束组合态。

## [1.5.0] - 2026-12-24
### Added
- 词库扩容至 **200,000 条**（基于 `rime-ice` `8105` / `base` / `ext` 清洗合并：单字 8,757 / 两字 81,087 / 三字 51,454 / 四字 52,826 / 5–7 字 5,876）。
- 开启 APK 内 TSV 压缩，安装包体积仅增加约 0.8 MB（7.35 MB → 8.17 MB）。
- 预分配 `PinyinEngine` 哈希索引容量，并在设置页动态展示真实词条数量。

## [1.4.0] - 2026-12-24
### Added
- 斜杠指令与内置微型计算器（`CommandEngine`）：数字键盘直接输 `=128*64` 实时计算；支持 `/rq`、`/sj`、`/xq`、`/ts`、`/uuid`，中文直打 `rq`/`sj`/`xq` 也会提示日期时间。
- 空格键左右滑动移光标（`SpaceCursorPolicy`），长按保留切换输入法。
- 新增两套手账风主题：「晨间米纸」与「护眼松烟」。

## [1.3.0] - 2026-12-24
### Added
- 常用短语快捷输入（`QuickPhrases`）：工具栏「短语」面板一键上屏，设置页可自定义编辑与恢复默认。
- 独立大按键数字九宫格（点 `123` 或数字/电话输入框自动打开），保留 `符号` 完整翻页入口。
- 左滑退格键清空整段拼音 / 智能删除整词（`BackspaceSwipePolicy`）。

## [1.2.1] - 2026-12-24
### Fixed
- 修复只选部分汉字后删除剩余拼音会误删已确认文字的问题（新增 `awaitingComposingAck` 防抖 + `beginBatchEdit`/`endBatchEdit` 原子提交 + 删空拼音后自动暂停连删）。

## [1.2.0] - 2026-12-24
### Added
- 剪贴板历史面板（`ClipboardHistory`）：工具栏点「粘贴」可选最近 5 条记录，自动去重置顶、一键清空，密码框跳过记录。

## [1.1.0] - 2026-12-24
### Added
- 固定正式签名（`.jks`）与 GitHub Releases 应用内检查更新模块（`UpdateChecker` / `AppUpdater` / `ApkFileProvider`）。
- 自动化发版脚本 `scripts/release.ps1` 与 `version.json` 清单。

## [1.0.1] - 2026-12-22
### Fixed
- 修复删除最后一个拼音字母重建键盘导致退格连删定时器泄漏成死循环（“自动快速撤销/类似闪退”）的根本 Bug。
- 模块化拆出 `com.shankuai.ime.core`（`PinyinEngine`、`InputStateMachine`、`RepeatTimerController`、`InputTypePolicy`、`WordFreqStore`）。
- 修复 `PinyinEngine` 音节切分 DP 评分与 `jianpinMap`/`prefixCharMap` Top-K 截断 Bug。
- 修复 `KeyPopupHelper.update()` 未捕获异常风险、符号面板堆叠与漏字、`onCancelComposing` 误上屏等问题。
- 补齐 `onWindowHidden`、`onDestroy`、`onUpdateSelection` 与 emoji 码点级删除。

## [1.0.0] - 2026-12-22
### Added
- 初始版本：内置山快手写体（常规/粗体）、5.3 万离线拼音词库、浅/深主题、Emoji/颜文字/符号面板、设置页与试打体验区。
