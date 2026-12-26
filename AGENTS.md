# ShanKuaiIME · AGENTS.md

每次开发前的第一要素：先明确目标与边界，再动手；美术/UI 设计或 `/in-your-own-words` 回合必须先发计划与可交互概念图，等用户明确同意后再改代码、打包、发布。

## 验证命令（必须全部通过）
- 单元测试：`$g = Get-ChildItem "$env:USERPROFILE\.gradle\wrapper\dists" -Recurse -Filter gradle.bat | Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName; & $g testDebugUnitTest --offline --console=plain`
- 打包检查：`.\scripts\release.ps1 -VersionName "<x.y.z>" -Changelog "<说明>"`（内部自动跑 `testDebugUnitTest` + `assembleRelease` + SHA-256 + 生成 `version.json`）

## 标准工作流（每次开发必走）
1. **先理解与设计（有 UI/交互/美术变化时）**：用 `/in-your-own-words` 复述目标 + 输出可交互概念图/原型 → **停下来等用户确认**。
2. **先写纯逻辑与单测**：所有纯业务规则/状态机/策略/解析放 `com.shankuai.ime.core`，并在 `app/src/test/java/com/shankuai/ime/core/` 配齐 JUnit 用例。
3. **薄 UI 适配与自检**：在 `MascotView` / `KeyboardController` / `KeyboardViewRenderer` / `MainActivity` 接入，跑通全部验证命令。
4. **安全发布（仅在用户确认实施完成后）**：先用 `gh release create` 上传签名 APK 到 GitHub Release，再提交并推送 `app/build.gradle.kts` 与 `version.json` 到 `main`。

## 禁区（机器暂未完全覆盖的业务边界）
- 不要在未确认的情况下改动 `app/src/main/assets/pinyin_dict.tsv`、`syllables.txt` 基础词库，或 `keystore/`、`*.jks`、`keystore.properties`。
- 不要在 `ShanKuaiInputMethodService` 或键盘输入路径里引入任何网络调用（`com.shankuai.ime.updater` 仅限 `MainActivity` 使用）。
- 不要在退格连删期间销毁退格键 View（会破坏 `RepeatTimerController` 连删稳定性不变量）。
- 涉及设计/体验/排序取舍或 `/in-your-own-words` 时，必须先发预览等用户拍板；「做好后直接发布」仅适用于**用户已批准方案之后**。
- 严禁在上传 Release APK 之前先推送新的 `version.json`（避免客户端出现 404 下载链接）。

## 规则与执行层级对照表

| 规则 | 执行手段 | 层级 |
| --- | --- | --- |
| 纯逻辑放 `com.shankuai.ime.core` 并附 JUnit 单测 | `testDebugUnitTest` + `app/src/test/java/com/shankuai/ime/core/` | Test |
| `ShanKuaiInputMethodService` 零网络调用 | 包隔离（`updater` 仅在 `MainActivity` 导入） | Architecture |
| 退格连删不销毁退格键 View | `InputStateMachine` 仅返回 `TOP_BAR` + `RepeatTimerController` generation 校验 | Architecture / Test |
| 根键盘弹入动画锁定 `scaleX == 1.0` 与 `alpha == 1.0`（杜绝两侧闪白条） | `BouncePolicy` + `BouncePolicyTest` | Architecture / Test |
| 发版顺序（先上传 APK 再推 `version.json`） | `scripts/release.ps1` 结尾输出 checklist | Doc / Rule（判断边界） |
| 设计与 `/in-your-own-words` 先预览确认再编码 | `AGENTS.md`（对话轮次边界，无法由编译器或测试拦截） | Doc / Rule（判断边界） |
