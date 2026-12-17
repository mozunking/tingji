# 参与贡献

感谢愿意改进听记。这个小项目优先接受**能复现、能说明边界**的改动。

## 开发环境

- Android 11+ / arm64 真机（或可用的 Android 模拟器）
- JDK 17、Android SDK（API 30 platform jar、build-tools 35 的 `d8.jar` 与 `apksigner.jar`）
- 构建工具链与模型放置方式见 [toolchain/README.md](toolchain/README.md) 与 [src/assets/README.md](src/assets/README.md)

## 提交前

```bash
bash -n build.sh
python3 scripts/check_repo.py
```

如果改动了 APK 构建结果，请在 Pull Request 里写清：

1. 改了哪个文件、为什么
2. 如何构建（命令）
3. 是否在真机验证过，哪些没有验证
4. 是否引入新权限、新联网行为或新的第三方依赖

## 代码约定

- 保持离线优先：除首次下载 AI 纪要模型外不新增网络请求。
- 不提交模型权重、keystore、token、内网地址与本机绝对路径。
- 修改文档时同步检查 README 的相对链接。

## 提交信息

使用简短的祈使句，例如 `fix: release model on background`。一次提交只做一件事。
