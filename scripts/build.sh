#!/usr/bin/env bash
# Gradle 없이 로컬에서 단독 한국어 IME APK를 빌드·서명·검증한다.
set -euo pipefail

source "$(dirname "$0")/common.sh"
cd "$ROOT"

# 1. Java 도구 체인, Android build-tools, android.jar, 서명 키스토어를 준비한다.
setup_java
_require_cmd python3
ensure_build_tools
ensure_android_jar
ensure_keystore

[ -f "$ROOT/AndroidManifest.xml" ] || _die "AndroidManifest.xml 파일을 찾을 수 없습니다."
[ -d "$ROOT/res" ] || _die "res 디렉터리를 찾을 수 없습니다."
[ -d "$ROOT/assets" ] || _die "assets 디렉터리를 찾을 수 없습니다."
[ -d "$ROOT/src" ] || _die "src 디렉터리를 찾을 수 없습니다."

RES_COMPILED="$ROOT/build/res-compiled.zip"
RES_LINKED="$ROOT/build/res-linked.apk"
UNSIGNED_APK="$ROOT/build/unsigned.apk"
ALIGNED_APK="$ROOT/build/aligned.apk"
OUT_APK="$ROOT/dist/t2e-korean-ime.apk"

# 2. 빌드 작업 디렉터리와 이전 중간 산출물을 초기화한다.
rm -rf "$ROOT/build/gen" "$ROOT/build/classes" "$ROOT/build/dex"
rm -f "$RES_COMPILED" "$RES_LINKED" "$UNSIGNED_APK" "$ALIGNED_APK" "$OUT_APK"
mkdir -p "$ROOT/build/gen" "$ROOT/build/classes" "$ROOT/build/dex" "$ROOT/dist"

# 3. aapt2로 리소스를 컴파일하고 매니페스트 및 에셋과 링크한다.
"$BUILD_TOOLS_DIR/aapt2" compile \
  --dir "$ROOT/res" \
  -o "$RES_COMPILED"

"$BUILD_TOOLS_DIR/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest "$ROOT/AndroidManifest.xml" \
  -A "$ROOT/assets" \
  --java "$ROOT/build/gen" \
  --min-sdk-version 26 \
  --target-sdk-version 34 \
  -o "$RES_LINKED" \
  "$RES_COMPILED"

# 4. 생성된 R.java와 전체 Java 소스를 Java 8 타깃으로 엄격하게 컴파일한다.
JAVA_FILES=()
while IFS= read -r -d '' jf; do
  JAVA_FILES+=("$jf")
done < <(find "$ROOT/src" "$ROOT/build/gen" -type f -name '*.java' -print0 | LC_ALL=C sort -z)
[ "${#JAVA_FILES[@]}" -gt 0 ] || _die "컴파일할 Java 소스 파일이 없습니다."

javac --release 8 -encoding UTF-8 -Xlint:all -Werror \
  -cp "$ANDROID_JAR" \
  -d "$ROOT/build/classes" \
  "${JAVA_FILES[@]}"

# 5. d8로 클래스 파일을 Dalvik 바이트코드(DEX)로 변환한다.
CLASS_FILES=()
while IFS= read -r -d '' cf; do
  CLASS_FILES+=("$cf")
done < <(find "$ROOT/build/classes" -type f -name '*.class' -print0 | LC_ALL=C sort -z)
[ "${#CLASS_FILES[@]}" -gt 0 ] || _die "DEX로 변환할 클래스 파일이 없습니다."

java -cp "$BUILD_TOOLS_DIR/lib/d8.jar" com.android.tools.r8.D8 \
  --release \
  --min-api 26 \
  --lib "$ANDROID_JAR" \
  --output "$ROOT/build/dex" \
  "${CLASS_FILES[@]}"

# 6. 기존 resources.arsc 비압축 저장 속성을 보존한 채 DEX 파일을 APK에 병합한다.
cp "$RES_LINKED" "$UNSIGNED_APK"
python3 - "$UNSIGNED_APK" "$ROOT/build/dex" <<'PY'
import os
import re
import sys
import zipfile

apk_path, dex_dir = sys.argv[1], sys.argv[2]
dex_files = []

for name in os.listdir(dex_dir):
    full_path = os.path.join(dex_dir, name)
    if not os.path.isfile(full_path):
        continue
    if name == "classes.dex":
        dex_files.append((1, name, full_path))
        continue
    match = re.fullmatch(r"classes([1-9]\d*)\.dex", name)
    if match and int(match.group(1)) >= 2:
        dex_files.append((int(match.group(1)), name, full_path))

dex_files.sort(key=lambda item: item[0])
if not dex_files or dex_files[0][1] != "classes.dex":
    raise SystemExit("[오류] build/dex에서 classes.dex를 찾지 못했습니다.")

with zipfile.ZipFile(apk_path, "r") as zr:
    existing = set(zr.namelist())
    for _, name, _ in dex_files:
        if name in existing:
            raise SystemExit(f"[오류] APK에 이미 {name} 항목이 들어 있습니다.")

with zipfile.ZipFile(apk_path, "a", compression=zipfile.ZIP_DEFLATED) as za:
    for _, name, full_path in dex_files:
        za.write(full_path, name)
PY

# 7. zipalign 정렬 후 자체 서명 키스토어로 APK에 서명한다.
"$BUILD_TOOLS_DIR/zipalign" -f -p 4 "$UNSIGNED_APK" "$ALIGNED_APK"
"$BUILD_TOOLS_DIR/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-key-alias "$KEY_ALIAS" \
  --ks-pass "file:$KEYPASS" \
  --out "$OUT_APK" \
  "$ALIGNED_APK"

# 8. APK 서명과 패키지 메타데이터를 검증한다.
"$BUILD_TOOLS_DIR/apksigner" verify --verbose "$OUT_APK"
BADGING_OUT="$("$BUILD_TOOLS_DIR/aapt2" dump badging "$OUT_APK")"
printf '%s\n' "$BADGING_OUT"
if ! grep -Fq "package: name='${PKG_NAME}'" <<< "$BADGING_OUT"; then
  _die "APK badging 출력에서 package: name='${PKG_NAME}' 항목을 찾지 못했습니다."
fi

# 9. 임시 APK 파일을 정리하고 빌드 완료와 산출물 크기를 출력한다.
rm -f "$UNSIGNED_APK" "$ALIGNED_APK"
APK_SIZE_BYTES="$(wc -c < "$OUT_APK" | tr -d '[:space:]')"
APK_SIZE_HUMAN="$(du -h "$OUT_APK" | cut -f1)"
echo "BUILD-OK"
echo "산출물 ${OUT_APK} (${APK_SIZE_HUMAN}, ${APK_SIZE_BYTES} bytes)"
ls -lh "$OUT_APK"
