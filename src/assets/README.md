# 模型与资源放置说明

仓库不提交模型权重。要让 `build.sh` 成功打包出与 Release 一致的 APK，请把下列文件放到对应位置：

```text
src/assets/
├── sensevoice/
│   ├── model.int8.onnx        # SenseVoice-Small int8，约 239 MB
│   └── tokens.txt
└── tts/
    ├── model.onnx             # VITS fanchen-C，约 121 MB
    ├── lexicon.txt
    ├── tokens.txt
    ├── date.fst
    ├── number.fst
    └── dict/                  # jieba 词典与词性表
        ├── hmm_model.utf8
        ├── idf.utf8
        ├── jieba.dict.utf8
        ├── stop_words.utf8
        ├── user.dict.utf8
        └── pos_dict/...
```

来源与许可提示见 [docs/THIRD_PARTY.md](../../docs/THIRD_PARTY.md)。

- ASR 模型：`k2-fsa/sherpa-onnx` 的 `sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17` 发布包；使用其中的 int8 ONNX 与 `tokens.txt`。
- TTS 模型：`k2-fsa/sherpa-onnx` 的 `vits-zh-hf-fanchen-C` 发布包。
- AI 纪要模型不放进 APK：应用首次使用时从应用内写明的地址下载 `qwen3_4b_instruct_2507_mixed_int4.litertlm` 到 `filesDir/llm/`。
