# 山快输入法 (ShanKuaiIME)

轻量级、离线优先的 Android 中文拼音输入法，默认内置 **山快手写体**（Shantell Sans × 站酷快乐体，支持一键切换真·粗体版）。

[![Release](https://img.shields.io/github/v/release/deng98732/ShanKuaiIME?label=release)](https://github.com/deng98732/ShanKuaiIME/releases/latest)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-green)](#)
[![Tests](https://img.shields.io/badge/unit%20tests-62%20passed-brightgreen)](#测试与构建)

## 核心功能

- **20 万离线大词库**：合并去重自 [`rime-ice`（雾凇拼音）](https://github.com/iDvel/rime-ice) `8105` / `base` / `ext`，含 8.1 万两字词、5.1 万三字词、5.3 万四字词与成语；APK 内开启 TSV 压缩，安装包仅 **8.17 MB**。
- **拼音引擎**：DP 音节切分、全拼/简拼、整句 Viterbi 组句、bigram 联想与本地个人词频记忆。
- **斜杠指令与内置计算器**：
  - 数字九宫格直接输入 `=128*64`、`=350+18.5*2`，候选栏第 1 位实时算出结果。
  - 支持 `/rq`（日期）、`/sj`（时间）、`/xq`（星期）、`/ts`（时间戳）、`/uuid`（UUID）；中文模式下直接打 `rq` / `sj` / `xq` 也会提示日期时间。
- **高效交互**：
  - 空格键左右滑动精准移动光标（按 Unicode 码点安全定位，不拆分 emoji）；长按切换输入法。
  - 退格键左滑清空整段拼音（无拼音时智能删除整词/分块）；长按连删在删空剩余拼音后自动暂停，防止误删已确认文字。
  - 剪贴板历史（最近 5 条，自动去重置顶，密码框下跳过记录）。
  - 可自定义常用短语面板（设置页每行一条编辑保存）。
  - 独立计算器风数字九宫格（`+ - * / = . 0-9`）与完整 50 符号翻页页。
- **5 套主题**：跟随系统 / 浅色白板 / 深色黑板 / **晨间米纸** / **护眼松烟**。
- **应用内检查更新**：固定正式签名 + GitHub Releases + `version.json` + SHA-256 校验 + 只读 `ApkFileProvider` 覆盖安装，保留全部设置和词频记忆。

## 隐私说明

- **打字过程完全离线**：`ShanKuaiInputMethodService` 不含任何网络调用，不上传任何按键或输入内容。
- **权限隔离**：`INTERNET` 与 `REQUEST_INSTALL_PACKAGES` 仅在用户于设置页主动点击「检查更新」时由 `updater` 模块使用。
- **密码框保护**：密码输入框自动切为英文直输，禁用拼音联想、词频学习与剪贴板记录。

## 目录结构

```text
ShanKuaiIME/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── assets/                 # 20w 词库、音节表、山快手写体 TTF
│       │   ├── java/com/shankuai/ime/
│       │   │   ├── core/               # 纯 Kotlin 领域逻辑（零 Android 依赖，可直接 JVM 单测）
│       │   │   ├── updater/            # 独立的 GitHub 更新检查与安装模块
│       │   │   ├── Keyboard*.kt        # 视图渲染、主题、协调器
│       │   │   ├── MainActivity.kt     # 设置页、试打体验、短语编辑、检查更新
│       │   │   └── ShanKuaiInputMethodService.kt
│       │   └── res/
│       └── test/java/com/shankuai/ime/core/   # 11 个独立单元测试类（62 用例）
├── docs/
│   └── ARCHITECTURE.md                 # 分层架构、关键不变量与扩展指南
├── scripts/
│   └── release.ps1                     # 一键递增版本、测试、签名打包、生成 version.json
├── keystore.properties.example         # 正式签名配置模板（真实密钥已加入 .gitignore）
├── version.json                        # GitHub 检查更新清单
└── CHANGELOG.md
```

## 测试与构建

运行全部单元测试并构建 APK：

```powershell
# 运行 JVM 单元测试（不依赖模拟器）
gradle testDebugUnitTest --offline

# 一键发版（自动递增版本号 -> 跑测试 -> 签名打包 -> 计算 SHA-256 -> 更新 version.json）
.\scripts\release.ps1 -VersionName "1.6.0" -Changelog "更新说明"
```

首次在新电脑配置正式签名时，复制 `keystore.properties.example` 为 `keystore.properties` 并填入你备份的 `shankuai_release.jks` 信息即可。

## 许可与致谢

- 字体：`Shantell Sans` × `ZCOOL KuaiLe`（站酷快乐体）衍生合并版，遵循 **SIL OFL 1.1**（见 `app/src/main/assets/fonts/OFL-1.1-LICENSE.txt`）。
- 词库：基于 [`rime-ice`（雾凇拼音）](https://github.com/iDvel/rime-ice) 开源简体词表清洗合并。
