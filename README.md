# 听记 · Tingji

[![Platform](https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white)](#快速开始)
[![Arch](https://img.shields.io/badge/ABI-arm64--v8-555555)](#已知限制)
[![Offline](https://img.shields.io/badge/inference-on--device-2f6f4e)](#隐私与离线边界)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Release](https://img.shields.io/badge/release-v0.1.0-2f81f7)](https://github.com/mozunking/tingji/releases/latest)

**听记是一款完全在手机上完成「录音 → 语音转文字 → 会议纪要 → 朗读」的 Android 应用。** 转写和朗读模型随安装包内置，AI 纪要模型首次使用时下载一次；录音、文本与模型均不离开设备。

> Tingji is an offline-first Android app for recording, speech-to-text, meeting summaries and read-aloud. All inference runs on-device.

---

## 为什么做这个

云端录音助手需要上传音频，断网或飞行模式下不可用；很多会议内容也不适合离开手机。

听记把四件事放在同一台手机上：

| 能力 | 实现 | 运行位置 |
|---|---|---|
| 录音 | `AudioRecord`，16 kHz 单声道 PCM | 本机 |
| 语音转写 | sherpa-onnx + SenseVoice-Small int8，25 秒分段 | 本机 |
| AI 纪要 | MediaPipe LLM Inference + Qwen3-4B-Instruct-2507 mixed-int4 | 本机（首次联网下载模型） |
| 朗读 | sherpa-onnx + VITS fanchen-C 中文女声 | 本机 |
| 兜底摘要 | 关键句 / 待办 / 关键词规则摘要 | 本机（不加载模型也可用） |

## 架构

![听记离线架构](assets/architecture.svg)

四层结构、主界面线框、数据流与存储布局见 [docs/架构说明.html](docs/架构说明.html)（单文件、内联 SVG，可离线打开）。

## 功能

- 一键录音，实时计时；停止后自动在本机转写
- 「原文 / AI 纪要」双 Tab；AI 纪要可按需加载大模型
- 模型按需加载、切后台或退出自动释放，避免常驻占内存
- 历史会话回看、复制、保存到 `下载/听记/`、系统分享
- 蓝白浅色界面，大号录音键与底部固定出口
- 仅申请 `RECORD_AUDIO` 与 `INTERNET` 两个权限

## 快速开始

### 直接安装

1. 打开 [Releases](https://github.com/mozunking/tingji/releases/latest)，下载 `tingji-0.1.0.apk`（约 331 MB，内含转写与朗读模型）。
2. 在 Android 11 及以上、arm64-v8a 设备上安装并打开。
3. 首次使用 AI 纪要时，应用会提示下载约 2.5 GB 的 Qwen3-4B 模型；下载完成后可离线使用。

校验安装包：

```bash
sha256sum tingji-0.1.0.apk
# 7199e78c62e67953ae35eb11c674ac299a21b1083cce2431f37183fd124b039d
```

### 从源码构建

构建入口是 [`build.sh`](build.sh)，手工链：`aapt → javac → d8 → zip(pack so) → zipalign → apksigner`。

```bash
# 1. 准备 JDK 17、Android SDK jar 与 aapt / d8 / apksigner / zipalign
# 2. 把模型与工具链依赖放到 build.sh 读取的目录（见 src/assets/README.md、toolchain/README.md）
bash build.sh
# 产物：out/AIGO.apk（历史文件名；应用名为「听记」）
```

> 仓库不提交模型权重、第三方 jar/so 与签名文件；完整清单与来源见 [docs/THIRD_PARTY.md](docs/THIRD_PARTY.md)。

## 项目结构

```text
tingji/
├── src/
│   ├── AndroidManifest.xml
│   ├── MainActivity.java      # 界面、录音、模型加载、导出
│   ├── LlmSummary.java        # MediaPipe LLM 封装
│   ├── Store.java             # 会话本地存储
│   ├── Summarizer.java        # 规则摘要兜底
│   ├── res/                   # 图标与样式
│   └── assets/                # 模型放置位置（模型不提交，见 README）
├── docs/
│   ├── 架构说明.html           # 架构、界面线框、数据流、隐私边界
│   ├── 复盘.md                 # 开发过程、踩坑与经验
│   └── THIRD_PARTY.md         # 第三方依赖与模型来源
├── scripts/check_repo.py      # 静态自检
├── build.sh                   # 手工 Android 构建链
├── toolchain/README.md        # 构建依赖说明
└── assets/architecture.svg    # README 架构图
```

## 隐私与离线边界

- 转写、纪要生成、朗读全部在本机推理，没有云端 API。
- 唯一联网行为：首次生成 AI 纪要时下载 Qwen3-4B 模型（HTTPS，约 2.5 GB）。
- 会话保存在应用私有目录；导出文件由用户主动触发，写入系统「下载/听记」。
- 不读通讯录、不读相册，`allowBackup=false`。

## 已知限制

- 仅支持 arm64-v8a；APK 约 331 MB（内置转写与朗读模型）。
- 首次打开需解包模型；模型不常驻，切后台或退出后会释放。
- 长会议按 700 字分段摘要，可能损失跨段信息；说话人分离、实时字幕尚未实现。
- 当前为 debug 签名，targetSdk 30；上架应用商店前需替换签名并适配新 targetSdk。

## 文档地图

| 文档 | 内容 |
|---|---|
| [docs/架构说明.html](docs/架构说明.html) | 四层架构、界面线框、数据流、存储布局、隐私边界 |
| [docs/复盘.md](docs/复盘.md) | 需求收敛、构建链攻坚、踩坑与下一步 |
| [docs/THIRD_PARTY.md](docs/THIRD_PARTY.md) | 第三方库/模型来源与许可提示 |
| [CHANGELOG.md](CHANGELOG.md) | 版本记录 |

## 自检

```bash
bash -n build.sh
python3 scripts/check_repo.py
```

`check_repo.py` 检查清单字段、权限、文档链接、敏感字符串与仓库必备文件；APK 的签名/包名/哈希在发布前用 `aapt`、`apksigner` 与 `sha256sum` 单独核验。

## 许可

本项目代码与文档以 [MIT License](LICENSE) 发布。第三方库与模型的许可与来源见 [docs/THIRD_PARTY.md](docs/THIRD_PARTY.md)；模型许可以原发布页为准。
