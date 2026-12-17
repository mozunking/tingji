# 第三方组件与模型

本仓库的 Java 代码为 MIT 许可；安装包中包含或依赖的第三方组件与模型适用各自许可。以下为编写时（2026-12-17）的整理，**使用或再分发前请以原发布页为准**。

## 推理引擎与库

| 组件 | 版本 | 用途 | 来源 | 许可 |
|---|---|---|---|---|
| sherpa-onnx | 2.0.1 | 离线 ASR / TTS 引擎（JNI） | https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.1 | Apache-2.0 |
| MediaPipe Tasks GenAI | 0.10.35 | 本地 LLM 推理（LlmInference） | https://github.com/google-ai-edge/mediapipe | Apache-2.0 |
| Kotlin stdlib | 2.4.21 | MediaPipe 依赖 | https://github.com/JetBrains/kotlin | Apache-2.0 |
| Guava (android) | 27.0.1 | MediaPipe 依赖 | https://github.com/google/guava | Apache-2.0 |
| protobuf-javalite | 4.26.1 | MediaPipe 依赖 | https://github.com/protocolbuffers/protobuf | BSD-3-Clause |
| AndroidX Annotation | 1.1.0 | 编译注解 | https://developer.android.com/jetpack/androidx | Apache-2.0 |

## 模型

| 模型 | 用途 | 文件 | 来源 | 许可提示 |
|---|---|---|---|---|
| SenseVoice-Small int8 | 语音转写 | `assets/sensevoice/model.int8.onnx` + `tokens.txt` | https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17 | 模型卡指向 FunASR 的 License，请以原页为准 |
| VITS fanchen-C | 离线朗读 | `assets/tts/model.onnx` + 词典 / fst | https://huggingface.co/csukuangfj/vits-zh-hf-fanchen-C | 模型卡未单列许可，请以原页为准 |
| Qwen3-4B-Instruct-2507 (LiteRT mixed-int4) | AI 纪要 | 首次下载到 `filesDir/llm/qwen3-4b.litertlm` | https://huggingface.co/litert-community/Qwen3-4B-Instruct-2507 | Apache-2.0（模型卡） |

说明：

- 模型权重体积较大，**不在本仓库提交**；最终 APK 已内置前两个模型，Qwen 模型由应用首次联网下载。
- sherpa-onnx 的 Android AAR/JNI 库同样未提交；构建时按 [toolchain/README.md](../toolchain/README.md) 放置。
- 若再分发安装包，请保留相关许可文本与来源说明。
