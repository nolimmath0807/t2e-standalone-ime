#!/usr/bin/env bash
# Gradle 없이 로컬에서 APK를 빌드·서명·설치하는 스크립트 공용 유틸리티를 제공한다.

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TOOLS_DIR="$ROOT/build/tools"
BUILD_TOOLS_DIR="$TOOLS_DIR/build-tools-r34"
BUILD_TOOLS_URL="https://dl.google.com/android/repository/build-tools_r34-linux.zip"
LEGACY_BUILD_TOOLS_DIR="${LEGACY_BUILD_TOOLS_DIR:-/home/las/Development/t2e-korean-keyboard/build/tools/build-tools-r34}"
ANDROID_PLATFORMS_DIR="$TOOLS_DIR/platforms/android-34"
REPO_XML_URL="https://dl.google.com/android/repository/repository2-3.xml"
ANDROID_JAR="${ANDROID_JAR:-}"

KEYSTORE="$ROOT/build/t2e-ime.keystore"
KEYPASS="$ROOT/build/t2e-ime.pass"
KEY_ALIAS="t2eime"

PKG_NAME="kr.t2e.koreanime"
IME_ID="kr.t2e.koreanime/.T2eImeService"
ADB="${ADB:-adb}"

_die() { echo "[오류] $*" >&2; exit 1; }

_require_cmd() {
  command -v "$1" >/dev/null 2>&1 || _die "필수 명령 '${1}'을 찾을 수 없습니다. 설치한 뒤 다시 실행하세요."
}

setup_java() {
  if ! command -v mise >/dev/null 2>&1 && [ -x "$HOME/.local/bin/mise" ]; then
    export PATH="$HOME/.local/bin:$PATH"
  fi
  if command -v mise >/dev/null 2>&1; then
    eval "$(mise env -s bash)"
  fi
  if ! command -v java >/dev/null 2>&1 \
    || ! command -v javac >/dev/null 2>&1 \
    || ! command -v keytool >/dev/null 2>&1; then
    _die "java/javac/keytool을 찾을 수 없습니다. JDK 17(mise 포함)을 설치한 뒤 다시 실행하세요."
  fi
}

is_windows_adb() {
  local resolved target=""
  resolved="$(command -v "$ADB" 2>/dev/null || true)"
  if [ -n "$resolved" ] && { [ -e "$resolved" ] || [ -L "$resolved" ]; }; then
    target="$(readlink -f -- "$resolved" 2>/dev/null || true)"
  elif [ -L "$ADB" ]; then
    target="$(readlink -f -- "$ADB" 2>/dev/null || true)"
  fi
  local p
  for p in "$ADB" "$resolved" "$target"; do
    case "$p" in
      *.[eE][xX][eE]) return 0 ;;
    esac
  done
  return 1
}

adb_host_path() {
  local p="$1"
  if is_windows_adb; then
    command -v wslpath >/dev/null 2>&1 || _die "Windows adb.exe를 사용 중이지만 wslpath를 찾을 수 없습니다."
    wslpath -w "$p"
  else
    printf '%s\n' "$p"
  fi
}

_build_tools_files_exist() {
  local dir="$1"
  [ -f "$dir/aapt2" ] && [ -f "$dir/zipalign" ] && [ -f "$dir/apksigner" ] \
    && [ -f "$dir/d8" ] && [ -f "$dir/lib/d8.jar" ]
}

_chmod_build_tools() {
  chmod +x "$1/aapt2" "$1/zipalign" "$1/apksigner" "$1/d8"
}

ensure_build_tools() {
  mkdir -p "$TOOLS_DIR"
  if _build_tools_files_exist "$BUILD_TOOLS_DIR"; then
    _chmod_build_tools "$BUILD_TOOLS_DIR"
    return 0
  fi

  local tmp_dir="$TOOLS_DIR/build-tools-r34.tmp"
  if _build_tools_files_exist "$LEGACY_BUILD_TOOLS_DIR"; then
    echo "기존 캐시된 Android build-tools r34를 복사해 재사용합니다 (${LEGACY_BUILD_TOOLS_DIR})."
    rm -rf "$tmp_dir" "$BUILD_TOOLS_DIR"
    mkdir -p "$tmp_dir"
    if ! cp -a "$LEGACY_BUILD_TOOLS_DIR/." "$tmp_dir"; then
      rm -rf "$tmp_dir"
      _die "기존 build-tools 캐시 복사에 실패했습니다 (${LEGACY_BUILD_TOOLS_DIR})."
    fi
    _chmod_build_tools "$tmp_dir"
    mv "$tmp_dir" "$BUILD_TOOLS_DIR"
    return 0
  fi

  _require_cmd curl
  _require_cmd python3
  echo "Android build-tools r34를 내려받는 중입니다 (${BUILD_TOOLS_DIR})."
  local tmp_zip="$TOOLS_DIR/build-tools_r34-linux.zip.tmp"
  rm -rf "$tmp_zip" "$tmp_dir" "$BUILD_TOOLS_DIR"
  if ! curl -fsSL -o "$tmp_zip" "$BUILD_TOOLS_URL"; then
    rm -f "$tmp_zip"
    _die "Android build-tools r34 내려받기에 실패했습니다 (${BUILD_TOOLS_URL})."
  fi

  mkdir -p "$tmp_dir"
  if ! python3 - "$tmp_zip" "$tmp_dir" <<'PY'
import os, sys, zipfile
with zipfile.ZipFile(sys.argv[1], "r") as zf:
    for info in zf.infolist():
        target = zf.extract(info, sys.argv[2])
        mode = (info.external_attr >> 16) & 0o777
        if mode and not info.is_dir():
            os.chmod(target, mode)
PY
  then
    rm -rf "$tmp_zip" "$tmp_dir"
    _die "Android build-tools r34 압축 해제에 실패했습니다."
  fi

  if [ -d "$tmp_dir/android-14" ]; then
    mv "$tmp_dir/android-14" "$BUILD_TOOLS_DIR"
  else
    local first_dir
    first_dir="$(find "$tmp_dir" -mindepth 1 -maxdepth 1 -type d | head -1)"
    if [ -z "$first_dir" ]; then
      rm -rf "$tmp_zip" "$tmp_dir"
      _die "build-tools 압축 해제 구조를 확인할 수 없습니다."
    fi
    mv "$first_dir" "$BUILD_TOOLS_DIR"
  fi
  rm -rf "$tmp_zip" "$tmp_dir"
  _build_tools_files_exist "$BUILD_TOOLS_DIR" \
    || _die "build-tools 필수 바이너리(aapt2/zipalign/apksigner/d8)가 누락되었습니다."
  _chmod_build_tools "$BUILD_TOOLS_DIR"
}

ensure_android_jar() {
  local sdk_root candidate
  for sdk_root in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}"; do
    candidate="${sdk_root}/platforms/android-34/android.jar"
    if [ -n "$sdk_root" ] && [ -f "$candidate" ]; then
      ANDROID_JAR="$candidate"
      export ANDROID_JAR
      return 0
    fi
  done

  local cached_jar="$ANDROID_PLATFORMS_DIR/android.jar"
  if [ -f "$cached_jar" ]; then
    ANDROID_JAR="$cached_jar"
    export ANDROID_JAR
    return 0
  fi

  _require_cmd curl
  _require_cmd python3
  mkdir -p "$ANDROID_PLATFORMS_DIR"
  local tmp_xml="$ANDROID_PLATFORMS_DIR/repository2-3.xml.tmp"
  local tmp_zip="$ANDROID_PLATFORMS_DIR/platform-34.zip.tmp"
  local tmp_jar="$ANDROID_PLATFORMS_DIR/android.jar.tmp"
  rm -f "$tmp_xml" "$tmp_zip" "$tmp_jar"

  echo "Android 34 플랫폼 메타데이터를 조회하는 중입니다 (${REPO_XML_URL})."
  if ! curl -fsSL -o "$tmp_xml" "$REPO_XML_URL"; then
    rm -f "$tmp_xml"
    _die "repository2-3.xml 내려받기에 실패했습니다."
  fi

  local zip_url=""
  if ! zip_url="$(python3 - "$tmp_xml" "https://dl.google.com/android/repository/" <<'PY'
import sys, urllib.parse, xml.etree.ElementTree as ET
xml_path, base_url = sys.argv[1], sys.argv[2]
lname = lambda t: t.rsplit("}", 1)[-1] if "}" in t else t
child = lambda el, n: next((c for c in el if lname(c.tag) == n), None)
ival = lambda el, n: int(child(el, n).text.strip()) if el is not None and child(el, n) is not None and (child(el, n).text or "").strip().isdigit() else 0

root = ET.parse(xml_path).getroot()
cands = []
for pkg in root.iter():
    if lname(pkg.tag) != "remotePackage" or pkg.attrib.get("path") != "platforms;android-34":
        continue
    rev, ch, archives = child(pkg, "revision"), child(pkg, "channelRef"), child(pkg, "archives")
    if archives is None:
        continue
    prev = ival(rev, "preview")
    key = (1 if (ch is not None and ch.attrib.get("ref") == "channel-0") else 0, 1 if prev == 0 else 0, ival(rev, "major"), ival(rev, "minor"), ival(rev, "micro"), prev)
    for arch in archives:
        if lname(arch.tag) != "archive":
            continue
        hos = child(arch, "host-os")
        if hos is not None and (hos.text or "").strip().lower() not in ("", "linux"):
            continue
        comp = child(arch, "complete")
        url_el = child(comp, "url") if comp is not None else None
        if url_el is not None and (url_el.text or "").strip():
            cands.append((key, urllib.parse.urljoin(base_url, url_el.text.strip())))
if not cands:
    raise SystemExit("[오류] repository2-3.xml에서 platforms;android-34 zip URL을 찾지 못했습니다.")
cands.sort(key=lambda item: item[0])
print(cands[-1][1])
PY
  )"; then
    rm -f "$tmp_xml"
    exit 1
  fi
  rm -f "$tmp_xml"

  echo "Android 34 플랫폼을 내려받아 android.jar를 추출하는 중입니다 (${zip_url})."
  if ! curl -fsSL -o "$tmp_zip" "$zip_url"; then
    rm -f "$tmp_zip"
    _die "Android 34 플랫폼 zip 내려받기에 실패했습니다 (${zip_url})."
  fi

  if ! python3 - "$tmp_zip" "$tmp_jar" <<'PY'
import shutil, sys, zipfile
with zipfile.ZipFile(sys.argv[1], "r") as zf:
    matches = [n for n in zf.namelist() if not n.endswith("/") and n.rsplit("/", 1)[-1] == "android.jar"]
    if not matches:
        raise SystemExit("[오류] 플랫폼 zip에서 android.jar를 찾지 못했습니다.")
    matches.sort(key=lambda n: (n.count("/"), len(n)))
    with zf.open(matches[0], "r") as src, open(sys.argv[2], "wb") as dst:
        shutil.copyfileobj(src, dst)
PY
  then
    rm -f "$tmp_zip" "$tmp_jar"
    exit 1
  fi
  rm -f "$tmp_zip"
  if [ ! -s "$tmp_jar" ]; then
    rm -f "$tmp_jar"
    _die "추출된 android.jar 파일이 비어 있습니다."
  fi
  mv "$tmp_jar" "$cached_jar"
  ANDROID_JAR="$cached_jar"
  export ANDROID_JAR
}

ensure_keystore() {
  _require_cmd keytool
  mkdir -p "$ROOT/build"
  local has_ks=0 has_pw=0
  if [ -e "$KEYSTORE" ] || [ -L "$KEYSTORE" ]; then has_ks=1; fi
  if [ -e "$KEYPASS" ] || [ -L "$KEYPASS" ]; then has_pw=1; fi

  if [ "$has_ks" -ne "$has_pw" ]; then
    echo "[안내] 기존 파일은 덮어쓰지 않고 중단합니다. 백업을 복구하거나 남은 파일을 삭제한 뒤 다시 실행하세요." >&2
    _die "키스토어(${KEYSTORE})와 비밀번호 파일(${KEYPASS}) 중 한쪽만 존재하는 불완전한 상태입니다."
  fi
  if [ "$has_ks" -eq 1 ]; then
    if [ ! -f "$KEYSTORE" ] || [ ! -f "$KEYPASS" ] || [ ! -s "$KEYPASS" ] \
      || [ -z "$(tr -d '\r\n' < "$KEYPASS")" ] \
      || ! keytool -list -keystore "$KEYSTORE" -alias "$KEY_ALIAS" -storepass:file "$KEYPASS" >/dev/null 2>&1; then
      _die "기존 서명 키스토어(${KEYSTORE})와 비밀번호 파일(${KEYPASS}) 쌍의 유효성 검증에 실패했습니다."
    fi
    echo "기존 서명 키스토어와 비밀번호 쌍 검증을 통과해 재사용합니다 (${KEYSTORE})."
    return 0
  fi

  local old_umask tmp_dir tmp_pass tmp_ks pass
  old_umask="$(umask)"
  umask 077
  tmp_dir="$(mktemp -d "$ROOT/build/.keystore-tmp.XXXXXX")" || { umask "$old_umask"; _die "키스토어 임시 디렉터리 생성에 실패했습니다."; }
  tmp_pass="$tmp_dir/t2e-ime.pass"
  tmp_ks="$tmp_dir/t2e-ime.keystore"
  pass="$(openssl rand -hex 16 2>/dev/null || python3 -c 'import secrets; print(secrets.token_hex(16))' 2>/dev/null || true)"
  if [ -z "$pass" ]; then
    rm -rf "$tmp_dir"; umask "$old_umask"
    _die "서명 키스토어용 무작위 비밀번호를 생성하지 못했습니다."
  fi

  printf '%s\n' "$pass" > "$tmp_pass"
  chmod 600 "$tmp_pass"
  if ! keytool -genkeypair -keystore "$tmp_ks" -alias "$KEY_ALIAS" \
    -keyalg RSA -keysize 4096 -validity 10000 \
    -storepass:file "$tmp_pass" -keypass:file "$tmp_pass" \
    -dname "CN=T2EStandaloneIME" \
    || ! chmod 600 "$tmp_ks" \
    || ! keytool -list -keystore "$tmp_ks" -alias "$KEY_ALIAS" -storepass:file "$tmp_pass" >/dev/null 2>&1; then
    rm -rf "$tmp_dir"; umask "$old_umask"
    _die "새 자체 서명 키스토어 생성 또는 검증에 실패했습니다."
  fi

  if ! mv "$tmp_pass" "$KEYPASS"; then
    rm -rf "$tmp_dir"; umask "$old_umask"
    _die "비밀번호 파일을 최종 경로로 이동하지 못했습니다 (${KEYPASS})."
  fi
  if ! mv "$tmp_ks" "$KEYSTORE"; then
    rm -f "$KEYPASS"; rm -rf "$tmp_dir"; umask "$old_umask"
    _die "서명 키스토어를 최종 경로로 이동하지 못했습니다 (${KEYSTORE}). 비밀번호 파일을 정리하고 중단합니다."
  fi
  rm -rf "$tmp_dir"
  umask "$old_umask"
  echo "새 자체 서명 키스토어와 비밀번호 쌍을 생성하고 검증했습니다 (${KEYSTORE}, ${KEYPASS})."
}
