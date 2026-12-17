# 变更记录

## v0.1.0 — 2026-11-17

首个公开版本。

### Added
- 录音（16 kHz 单声道 PCM）与计时
- 离线语音转写：sherpa-onnx + SenseVoice-Small int8，25 秒分段
- 离线 AI 纪要：MediaPipe LLM Inference + Qwen3-4B-Instruct-2507 mixed-int4（首次下载约 2.5 GB）
- 规则摘要兜底：关键句 / 待办 / 关键词
- 离线朗读：sherpa-onnx + VITS fanchen-C 中文女声
- 历史会话、复制、保存到 `下载/听记/`、系统分享
- 模型按需加载，切后台 / 退出自动释放
- 蓝白浅色界面与自适应图标

### Notes
- 安装包约 331 MB，仅支持 arm64-v8a
- 包名 `com.aigo.app`（沿用早期内部包名以支持覆盖安装）
- debug 签名，minSdk 30 / targetSdk 30
