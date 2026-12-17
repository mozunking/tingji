#!/bin/bash
# 听记 手工 Android 构建链（ARM64 本机可用）
set -e
ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK="${SDK_DIR:-$ROOT/toolchain}"
BT=$SDK/android-15
AJAR=$SDK/android-11/android.jar
SRC=$ROOT/src
BUILD=$ROOT/build
OUT=$ROOT/out
SHERPA=$SDK/sherpa-classes.jar
KSTD=$SDK/kotlin-stdlib.jar
MPJAR=$SDK/mp/classes.jar
GUAVA=$SDK/guava-27.0.1-android.jar
PROTO=$SDK/protobuf-javalite-4.26.1.jar
ANNOT=$SDK/androidx-annotation-1.1.0.jar
LIBS=$SDK/aar/jni/arm64-v8a
MPLIBS=$SDK/mp/jni/arm64-v8a
CP="$AJAR:$SHERPA:$KSTD:$MPJAR:$GUAVA:$PROTO:$ANNOT"

rm -rf "$BUILD"
mkdir -p "$BUILD/classes" "$BUILD/dex" "$OUT"

echo '--- 1. aapt 打包清单+素材'
aapt package -f -M "$SRC/AndroidManifest.xml" -S "$SRC/res" -A "$SRC/assets" -I "$AJAR" -F "$BUILD/app.base.apk"

echo '--- 2. javac'
javac -source 11 -target 11 -classpath "$CP" -d "$BUILD/classes" "$SRC"/*.java 2>&1 | grep -v 'bootstrap class path' || true

echo '--- 3. d8 生成 classes.dex'
jar cf "$BUILD/classes.jar" -C "$BUILD/classes" .
java -Xmx4g -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --lib "$AJAR" --min-api 30 \
  --output "$BUILD/dex" "$BUILD/classes.jar" "$SHERPA" "$KSTD" "$MPJAR" "$GUAVA" "$PROTO" "$ANNOT"

echo '--- 4. 打包 dex + arm64 so'
python3 - "$BUILD" "$LIBS" "$MPLIBS" <<'PY'
import zipfile, shutil, sys, os
b = sys.argv[1]
dst = os.path.join(b, 'app.full.apk')
shutil.copy(os.path.join(b, 'app.base.apk'), dst)
with zipfile.ZipFile(dst, 'a', zipfile.ZIP_DEFLATED) as z:
    z.write(os.path.join(b, 'dex', 'classes.dex'), 'classes.dex')
    for libs in sys.argv[2:]:
        if not os.path.isdir(libs):
            continue
        for name in sorted(os.listdir(libs)):
            if name.endswith('.so'):
                z.write(os.path.join(libs, name), 'lib/arm64-v8a/' + name, compress_type=zipfile.ZIP_STORED)
print('packed', dst, os.path.getsize(dst))
PY

echo '--- 5. zipalign'
if zipalign -f -p 4 "$BUILD/app.full.apk" "$OUT/AIGO-unsigned.apk" 2>/dev/null; then :; else
  zipalign -f 4 "$BUILD/app.full.apk" "$OUT/AIGO-unsigned.apk"
fi

echo '--- 6. 签名'
if [ ! -f "$SDK/debug.keystore" ]; then
  keytool -genkeypair -keystore "$SDK/debug.keystore" -storepass android -keypass android \
    -alias aigo -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=AIGO,OU=AIGO,O=AIGO,C=CN" >/dev/null 2>&1
fi
java -Xmx2g -jar "$BT/lib/apksigner.jar" sign --ks "$SDK/debug.keystore" --ks-pass pass:android \
  --key-pass pass:android --min-sdk-version 30 --out "$OUT/AIGO.apk" "$OUT/AIGO-unsigned.apk"

echo '--- 7. 校验'
java -jar "$BT/lib/apksigner.jar" verify --min-sdk-version 30 "$OUT/AIGO.apk"
ls -la "$OUT/AIGO.apk"
echo 'BUILD OK'
