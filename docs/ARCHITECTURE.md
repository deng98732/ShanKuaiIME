# ShanKuaiIME 架构设计文档

本文档记录项目分层边界、关键可靠性不变量以及新增功能时的推荐路径，确保后续迭代不破坏已有稳定性。

## 1. 分层架构

```mermaid
flowchart TD
    IME["ShanKuaiInputMethodService (Android IME 生命周期 & InputConnection)"]
    UI["MainActivity (设置页 / 试打框 / 短语编辑 / 检查更新入口)"]
    CTRL["KeyboardController (薄协调层 / 定时器与弹窗生命周期)"]
    REND["KeyboardViewRenderer (纯 Android View 渲染)"]
    CORE["com.shankuai.ime.core (纯 Kotlin，零 Android 依赖)"]
    UPD["com.shankuai.ime.updater (独立更新模块)"]
    PREFS["Prefs (SharedPreferences 实现 WordFreqStore)"]

    IME --> CTRL
    IME --> CORE
    UI --> PREFS
    UI --> UPD
    CTRL --> REND
    CTRL --> CORE
    CTRL --> PREFS
    UPD --> CORE
```

## 2. 模块职责

### `com.shankuai.ime.core`（纯 Kotlin，JVM 可独立单测）

| 模块 | 职责 |
|---|---|
| `PinyinEngine.kt` | DP 音节切分、Top-K 全拼/简拼/前缀索引、Viterbi 整句组句、bigram 联想；支持从任意 `InputStream` 加载 |
| `InputStateMachine.kt` | 集中管理键盘状态（面板、大小写、组合拼音、候选、密码态、指令模式），输出显式 `Effect` 与最小 `RenderScope` |
| `RepeatTimerController.kt` | 带代次（generation）校验的退格连删与长按调度器，杜绝僵尸定时器 |
| `InputTypePolicy.kt` | `EditorInfo` 输入类型与回车动作分类（密码/邮箱/网址/数字/无回车动作） |
| `CommandEngine.kt` | `/` 快捷指令与 `=` 四则运算计算器（递归下降解析，防除零） |
| `ClipboardHistory.kt` | 最近 5 条剪贴板环形缓存、去重、置顶、单行预览压缩 |
| `QuickPhrases.kt` | 常用短语解析、去重、序列化与默认值兜底 |
| `BackspaceSwipePolicy.kt` | 退格左滑阈值与智能删除码点计算（整英文词 / ≤4 汉字或标点截断） |
| `SpaceCursorPolicy.kt` | 空格横向拖动增量累积与离散光标步长转换 |
| `CursorMovePolicy.kt` | 按 Unicode 码点安全移动 UTF-16 光标偏移（避免劈开 emoji 代理对） |
| `UpdateChecker.kt` | 无第三方依赖的 `version.json` 解析、版本号比较、HTTPS 与 SHA-256 校验 |
| `WordFreqStore.kt` | 用户词频记忆抽象接口（生产环境由 `Prefs` 实现，测试用内存实现） |

### `com.shankuai.ime.updater`（仅限 `MainActivity` 调用）

| 模块 | 职责 |
|---|---|
| `UpdateConfig.kt` | 唯一配置源：GitHub `raw.githubusercontent.com/.../version.json` |
| `AppUpdater.kt` | HTTPS 检查更新（支持重定向）、APK 下载进度回调、SHA-256 校验、系统安装器拉起 |
| `ApkFileProvider.kt` | 零 AndroidX 依赖的只读 `ContentProvider`，仅暴露 `cacheDir/updates/*.apk`（防路径穿越） |

## 3. 关键稳定性不变量（改动前必读）

1. **禁止在退格连删中销毁退格键 View**
   - 当 `rawPinyin` 从 1 字符删到 0 字符且候选未展开时，`InputStateMachine.onBackspaceStep()` 必须仅返回 `RenderScope.TOP_BAR`。
   - 所有可触发延迟回调的 View 必须绑定 `OnAttachStateChangeListener` 并在 detach 时取消对应定时器。
   - `RepeatTimerController` 每次取消/重启递增 `generation`，确保 Looper 已出队的旧 `Runnable` 也会被立即丢弃。

2. **部分上屏必须保持原子性与防抖**
   - `KeyboardController.apply()` 在产生多个编辑类 `Effect`（如 `CommitText` + `SetComposing`）时自动包裹 `beginBatchEdit()` / `endBatchEdit()`。
   - `InputStateMachine` 使用 `awaitingComposingAck` 忽略部分上屏后异步到达的那条过期 `onUpdateSelection(-1, -1)`，防止剩余拼音被误清导致退格误删已确认文字。
   - 长按退格从有拼音删到无拼音时自动停止连删，避免顺手删掉前面已确认文字。

3. **空格移光标必须同步真实选区**
   - 拖动开始时若仍有未确认拼音，先调用 `onSpaceCursorMoveStarted()` 结束组合态。
   - `ShanKuaiInputMethodService.onMoveCursor()` 优先通过 `getExtractedText()` + `finishComposingText()` + `setSelection()` 原子定位，并在不支持的编辑器回退到 `DPAD_LEFT/RIGHT`。

4. **密码框与安全边界**
   - `isPasswordField == true` 时禁止：中文组合、词频记忆、剪贴板监听记录、指令模式。
   - 任何时候都不得将 `keystore/`、`*.jks`、`keystore.properties` 提交到 Git。

## 4. 新增功能的标准流程

1. 将纯业务规则 / 算法 / 状态迁移写进 `com.shankuai.ime.core`。
2. 在 `app/src/test/java/com/shankuai/ime/core/` 添加独立 JUnit 测试。
3. 在 `KeyboardViewRenderer` / `KeyboardController` / `MainActivity` 中做薄适配。
4. 运行 `.\scripts\release.ps1 -VersionName "x.y.z" -Changelog "..."`，确认全部单测通过并生成签名 APK。
5. 先上传 APK 到 GitHub Release，再更新 `main` 分支的 `version.json`。
