#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# 安卓 SDK 位置：优先环境变量，其次常见安装位置
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}"
BUILD_TOOLS="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
SRC="$ROOT/源码"
BUILD="$ROOT/构建"
PRIVATE_DIR="$ROOT/私有"
KEYSTORE="$PRIVATE_DIR/计算器签名.jks"
PASSWORD_FILE="$PRIVATE_DIR/签名密码.txt"
FINAL_DIR="$ROOT"
FINAL_APK="$FINAL_DIR/计算器.apk"

export LANG="${LANG:-C.UTF-8}"
export LC_ALL="${LC_ALL:-C.UTF-8}"
if [[ -z "${JAVA_HOME:-}" ]]; then
  for d in /usr/lib/jvm/java-17-openjdk-amd64 /usr/lib/jvm/java-17-openjdk /usr/lib/jvm/default-java; do
    if [[ -x "$d/bin/javac" ]]; then JAVA_HOME="$d"; break; fi
  done
fi
export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$BUILD_TOOLS:$PATH"

for tool in javac keytool aapt2 d8 zipalign apksigner; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "缺少工具：$tool" >&2
    exit 1
  fi
done
if [[ ! -f "$ANDROID_JAR" ]]; then
  echo "缺少安卓平台文件：$ANDROID_JAR" >&2
  exit 1
fi

mkdir -p "$PRIVATE_DIR" "$FINAL_DIR"
chmod 700 "$PRIVATE_DIR"
if [[ ! -f "$PASSWORD_FILE" ]]; then
  umask 077
  openssl rand -base64 36 > "$PASSWORD_FILE"
fi
chmod 600 "$PASSWORD_FILE"
# apksigner 从同一文件依次读取密钥库密码和密钥密码，因此保存两行相同密码。
PASSWORD_VALUE="$(head -n 1 "$PASSWORD_FILE")"
umask 077
printf '%s\n%s\n' "$PASSWORD_VALUE" "$PASSWORD_VALUE" > "$PASSWORD_FILE.tmp"
mv "$PASSWORD_FILE.tmp" "$PASSWORD_FILE"
chmod 600 "$PASSWORD_FILE"
unset PASSWORD_VALUE
if [[ ! -f "$KEYSTORE" ]]; then
  keytool -genkeypair \
    -keystore "$KEYSTORE" \
    -storetype PKCS12 \
    -alias calculator \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=Calculator, O=Personal, C=CN" \
    -storepass:file "$PASSWORD_FILE" \
    -keypass:file "$PASSWORD_FILE"
fi
chmod 600 "$KEYSTORE"

rm -rf "$BUILD"
mkdir -p "$BUILD/classes" "$BUILD/gen" "$BUILD/dex"

aapt2 compile --dir "$SRC/res" -o "$BUILD/compiled-res.zip"
aapt2 link \
  -o "$BUILD/unsigned.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$SRC/AndroidManifest.xml" \
  --java "$BUILD/gen" \
  --min-sdk-version 26 \
  --target-sdk-version 34 \
  --version-code 20 \
  --version-name 3.5 \
  "$BUILD/compiled-res.zip"

find "$SRC/java" "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 \
  -classpath "$ANDROID_JAR" \
  -d "$BUILD/classes" \
  @"$BUILD/sources.txt"

jar --create --file "$BUILD/classes.jar" -C "$BUILD/classes" .
d8 --lib "$ANDROID_JAR" --min-api 26 --output "$BUILD/dex" "$BUILD/classes.jar"
cp "$BUILD/unsigned.apk" "$BUILD/with-dex.apk"
(cd "$BUILD/dex" && zip -q "$BUILD/with-dex.apk" classes.dex)

zipalign -f -p 4 "$BUILD/with-dex.apk" "$BUILD/aligned.apk"
apksigner sign \
  --ks "$KEYSTORE" \
  --ks-key-alias calculator \
  --ks-pass "file:$PASSWORD_FILE" \
  --key-pass "file:$PASSWORD_FILE" \
  --out "$FINAL_APK" \
  "$BUILD/aligned.apk"

chmod 644 "$FINAL_APK"
apksigner verify --verbose --print-certs "$FINAL_APK"
aapt2 dump badging "$FINAL_APK"
echo "权限清单："
aapt2 dump permissions "$FINAL_APK" || true
ls -lh "$FINAL_APK"
sha256sum "$FINAL_APK"
