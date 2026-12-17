# 构建工具链说明

`build.sh` 是一条手工 Android 构建链：`aapt → javac → d8 → 打包 dex 与 arm64 so → zipalign → apksigner`。

仓库不提交第三方工具与库（体积大、各有许可）。请在 `toolchain/` 下准备：

```text
toolchain/
├── android-11/android.jar          # API 30（脚本变量 AJAR）
├── android-15/lib/d8.jar           # build-tools 35 的 d8
├── android-15/lib/apksigner.jar    # build-tools 35 的 apksigner
├── sherpa-classes.jar              # sherpa-onnx AAR 的 classes.jar
├── kotlin-stdlib.jar
├── mp/classes.jar                  # mediapipe tasks-genai AAR 的 classes.jar
├── mp/jni/arm64-v8a/*.so
├── aar/jni/arm64-v8a/*.so          # sherpa-onnx 原生库
├── guava-27.0.1-android.jar
├── protobuf-javalite-4.26.1.jar
├── androidx-annotation-1.1.0.jar
└── debug.keystore                  # 脚本在缺失时会用 keytool 生成
```

系统 PATH 需有：

- `aapt`（Debian/Ubuntu 的 `aapt` 包，或可运行的 Android build-tools 版本）
- JDK 17（`java`、`javac`、`keytool`）
- `zipalign`（Android build-tools）

版本参考：

- Android platform API 30（`android-11/android.jar`）
- build-tools 35 中的 `d8.jar`、`apksigner.jar`
- sherpa-onnx 2.0.1 AAR
- MediaPipe tasks-genai 0.10.35 AAR

`build.sh` 默认从 `toolchain/` 读取这些文件，也可用 `SDK_DIR=/path/to/toolchain bash build.sh` 覆盖。

> 提示：在 x86_64 Linux 上最容易复现；在 arm64 的 Ubuntu proot 上需要能执行的 `aapt`（如 Debian 的 arm64 `aapt`）和 Java 版 d8/apksigner。
