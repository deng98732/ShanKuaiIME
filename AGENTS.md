# ShanKuaiIME · AGENTS.md

## 验证命令
- 不变量：`python scripts/check_invariants.py`
- 单测：`$g = Get-ChildItem "$env:USERPROFILE\.gradle\wrapper\dists" -Recurse -Filter gradle.bat | Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName; & $g testDebugUnitTest --offline --console=plain`
- 发版：`.\scripts\release.ps1 -VersionName "<x.y.z>" -Changelog "<说明>"`

## 需人工拍板的禁区（机器无法拦截）
- 美术/UI/体验取舍或 `/in-your-own-words`：先发计划、可交互原型及**同构图并排预览对比概念图**（涉及多档位/多方案视觉对比时必须先出图直观比较，并如实注明 AI 概念图与程序化 Canvas 实机效果的差异），用户同意后再改代码或发布。
- 未经确认不得改动 `app/src/main/assets/pinyin_dict.tsv`、`syllables.txt`、`keystore/`、`*.jks`、`keystore.properties`。
- 发版必须先 `gh release create` 上传签名 APK，确认成功后再提交推送 `version.json` 到 `main`。

## 规则 → 执行手段
| 规则 | 执行手段 | 层级 |
| --- | --- | --- |
| `core` 零 Android 依赖 / `updater` 限 `MainActivity` | `check_invariants.py` `[core-purity]` `[updater-boundary]` | Check |
| 输入路径零网络 / 禁用 `ChipAudio`·`AudioTrack` | `check_invariants.py` `[network]` `[audio]` | Check |
| 主题色单源 + 对比度 ≥ 4.5:1 + 深色气泡防刺眼 | `ThemePalette` + `ThemePaletteTest` + `[theme]` | Arch / Test / Check |
| 点击型键帽按下下沉 | `statefulKeycapDrawable` + `[keycap]` | Check |
| 剪贴板敏感拦截 / 手势条避让 | `ClipboardPrivacyPolicy` + `ClipboardPrivacyPolicyTest` + `[privacy]` `[insets]` | Arch / Test / Check |
| `decorView` 保持透明 / 天气层与单手休息角禁 `MATCH_PARENT` / 布局回调延后 `post` / 提交收口 `commitOrDraft` | `check_invariants.py` `[ime-window]` `[one-hand-layout]` `[layout]` `[draft-boundary]` | Check |
| 弹出卡/动画/`SoundPool` 收口释放 + 异步解码线程安全 | `check_invariants.py` `[popup-lifecycle]` `[warm-glow-lifecycle]` `[soundpool-lifecycle]` `[soundpool-threadsafe]` | Check |
| 晨昏主题全量对比度审计 / 外观字段同步 / 模糊拼音不劫持 | `check_invariants.py` `[ambient-palette]` `[appearance-sync]` `[fuzzy-safety]` + `ThemePaletteTest` | Test / Check |
| 单音节不截断 / 词频不劫持 / 连删不毁键 / 语气贴纸移动光标即失效 / emoji 不断裂 / 弹入锁 `scaleX=alpha=1` | `PinyinEngineTest` / `InputStateMachineTest` / `WordTileBombTest` / `DraftPadTest` / `BouncePolicyTest` | Test |
| `build.gradle.kts` / `version.json` / `README` 测试数同步 & tag 唯一 | `check_invariants.py` `[version]` `[docs]` + `release.ps1` | Check |
| 设计先对比预览图 / 发布顺序 / 词库与密钥禁改 | 本文件 | Doc |
