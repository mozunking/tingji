#!/usr/bin/env python3
"""听记仓库静态自检（不依赖 Android SDK，可在 CI 中运行）。"""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parent.parent
errors = []


def fail(msg):
    errors.append(msg)


required = [
    "README.md", "LICENSE", "CONTRIBUTING.md", "CODE_OF_CONDUCT.md", "SECURITY.md",
    "CHANGELOG.md", ".gitignore", "build.sh",
    "docs/架构说明.html", "docs/复盘.md", "docs/THIRD_PARTY.md",
    "src/AndroidManifest.xml", "src/MainActivity.java", "src/LlmSummary.java",
    "src/Store.java", "src/Summarizer.java", "src/assets/README.md",
    "toolchain/README.md", "assets/architecture.svg",
]
for rel in required:
    if not (ROOT / rel).is_file():
        fail(f"缺少文件: {rel}")

manifest = (ROOT / "src/AndroidManifest.xml").read_text(encoding="utf-8")
for needle in ['package="com.aigo.app"', 'android:label="听记"', 'allowBackup="false"',
               'android.permission.RECORD_AUDIO', 'android.permission.INTERNET']:
    if needle not in manifest:
        fail(f"AndroidManifest.xml 缺少: {needle}")
perms = re.findall(r'uses-permission[^>]*android:name="([^"]+)"', manifest)
if sorted(perms) != sorted(["android.permission.RECORD_AUDIO", "android.permission.INTERNET"]):
    fail(f"权限清单与预期不符: {perms}")

build = (ROOT / "build.sh").read_text(encoding="utf-8")
if "/root/" in build or "/home/" in build:
    fail("build.sh 含本机绝对路径")

# README 相对链接必须存在
readme = (ROOT / "README.md").read_text(encoding="utf-8")
for target in re.findall(r"\]\(([^)]+)\)", readme):
    if target.startswith(("http://", "https://", "#", "mailto:")):
        continue
    path = (ROOT / target.split("#")[0]).resolve()
    if not path.exists():
        fail(f"README 链接目标不存在: {target}")

# 文本文件查敏：凭据、绝对路径、内网 IP、内部标识
patterns = [
    r"ghp_[A-Za-z0-9]{20,}", r"gho_[A-Za-z0-9]{20,}", r"github_pat_",
    r"sk-[A-Za-z0-9]{16,}", r"AKIA[0-9A-Z]{16}", r"BEGIN [A-Z ]*PRIVATE KEY",
    r"Bearer [A-Za-z0-9._-]{10,}", r"/Users/", r"/home/", r"/root/", r"/sdcard/",
    r"100\.66\.1\.", r"192\.168\.", r"qoder", r"workbuddy", r"1105-0136",
    r"sunmer", r"summer_ai",
]
text_ext = {".md", ".txt", ".html", ".htm", ".java", ".xml", ".sh", ".py", ".js", ".mjs", ".yml", ".yaml", ".json", ".svg", ".css"}
for p in ROOT.rglob("*"):
    if not p.is_file() or p.suffix.lower() not in text_ext:
        continue
    if ".git" in p.parts or p.relative_to(ROOT).as_posix() == "scripts/check_repo.py":
        continue
    try:
        text = p.read_text(encoding="utf-8")
    except UnicodeDecodeError:
        continue
    for pat in patterns:
        if re.search(pat, text, flags=re.IGNORECASE):
            fail(f"敏感/内部字符串命中: {p.relative_to(ROOT)} :: {pat}")

if errors:
    print("FAIL")
    for e in errors:
        print("  -", e)
    sys.exit(1)
print("PASS: 听记仓库静态检查通过")
