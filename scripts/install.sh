#!/usr/bin/env bash
# 빌드된 T2E 한글 키보드 APK를 ADB로 기기에 설치하고 입력기를 활성화·선택한다.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$SCRIPT_DIR/common.sh"
cd "$ROOT"

APK="$ROOT/dist/t2e-korean-ime.apk"

if [ ! -f "$APK" ]; then
  _die "dist/t2e-korean-ime.apk를 찾을 수 없습니다. 먼저 ./scripts/build.sh를 실행하세요."
fi

_require_cmd "$ADB"

# ADB 연결 기기를 확인해 인증된 대상 기기가 준비되어 있는지 검증한다.
check_adb_device() {
  local devices_raw=""
  if ! devices_raw="$("$ADB" devices < /dev/null 2>&1)"; then
    if [ -n "$devices_raw" ]; then
      printf '%s\n' "$devices_raw" >&2
    fi
    _die "adb devices 실행에 실패했습니다. ADB 서버 상태와 USB 연결을 확인하세요."
  fi

  local devices_clean ready_serials ready_count
  devices_clean="$(printf '%s\n' "$devices_raw" | tr -d '\r')"
  ready_serials="$(printf '%s\n' "$devices_clean" \
    | awk '/^List of devices attached/{seen=1; next} seen && NF>=2 && $2=="device"{print $1}')"
  ready_count="$(printf '%s\n' "$ready_serials" | awk 'NF {c++} END {print c+0}')"

  if [ "$ready_count" -eq 0 ]; then
    printf '%s\n' "$devices_clean" >&2
    _die "연결되어 인증된 ADB 기기가 없습니다. USB 디버깅 허용과 케이블 연결을 확인하세요."
  fi

  if [ -n "${ANDROID_SERIAL:-}" ]; then
    if ! printf '%s\n' "$ready_serials" | grep -Fxq -- "$ANDROID_SERIAL"; then
      printf '%s\n' "$devices_clean" >&2
      _die "지정한 ANDROID_SERIAL(${ANDROID_SERIAL}) 기기가 연결·인증 상태가 아닙니다."
    fi
    echo "ADB 기기 연결을 확인했습니다 (${ANDROID_SERIAL})."
    return 0
  fi

  if [ "$ready_count" -gt 1 ]; then
    printf '%s\n' "$devices_clean" >&2
    _die "연결된 ADB 기기가 ${ready_count}대입니다. 대상 기기를 ANDROID_SERIAL 환경변수로 지정한 뒤 다시 실행하세요."
  fi

  echo "ADB 기기 연결을 확인했습니다 (${ready_serials})."
}

# ADB 설치 명령의 출력과 종료 코드를 함께 검사해 실패 시 안전하게 분기한다.
run_adb_install() {
  local output=""
  local status=0
  if output="$("$ADB" install "$@" < /dev/null 2>&1)"; then
    output="$(printf '%s' "$output" | tr -d '\r')"
    if grep -Eqi -- '(^|[[:space:]])Failure[[:space:]]*\[|INSTALL_(PARSE_)?FAILED_' <<< "$output"; then
      status=1
    fi
  else
    status=$?
    output="$(printf '%s' "$output" | tr -d '\r')"
  fi
  INSTALL_OUTPUT="$output"
  return "$status"
}

# ADB 제거 명령의 출력과 종료 코드를 함께 검사한다.
run_adb_uninstall() {
  local output=""
  local status=0
  if output="$("$ADB" uninstall "$1" < /dev/null 2>&1)"; then
    output="$(printf '%s' "$output" | tr -d '\r')"
    if grep -Eqi -- '(^|[[:space:]])Failure([[:space:]]*\[|$)' <<< "$output"; then
      status=1
    fi
  else
    status=$?
    output="$(printf '%s' "$output" | tr -d '\r')"
  fi
  UNINSTALL_OUTPUT="$output"
  return "$status"
}

# 설치 실패 출력이 기존 앱과의 서명 충돌인지 대소문자 무시로 판별한다.
is_signature_conflict() {
  local output="$1"
  grep -Eqi -- 'INSTALL_FAILED_UPDATE_INCOMPATIBLE|INSTALL_PARSE_FAILED_INCONSISTENT_CERTIFICATES|signatures do not match|signature mismatch' <<< "$output"
}

check_adb_device

APK_HOST="$(adb_host_path "$APK")"
echo "APK를 기기에 설치합니다 (${APK_HOST})."

INSTALL_OUTPUT=""
UNINSTALL_OUTPUT=""

if run_adb_install -r "$APK_HOST"; then
  if [ -n "$INSTALL_OUTPUT" ]; then
    printf '%s\n' "$INSTALL_OUTPUT"
  fi
  echo "기존 앱 데이터를 유지한 채 덮어쓰기 설치를 완료했습니다."
else
  if [ -n "$INSTALL_OUTPUT" ]; then
    printf '%s\n' "$INSTALL_OUTPUT" >&2
  fi

  if ! is_signature_conflict "$INSTALL_OUTPUT"; then
    _die "서명 충돌 외의 원인으로 APK 설치에 실패했습니다. 기존 앱(${PKG_NAME})은 삭제하지 않고 중단합니다."
  fi

  echo "[경고] 기존 앱(${PKG_NAME})과 새 APK의 서명이 달라 덮어쓰기 설치가 불가능합니다." >&2
  echo "[경고] 계속 진행하면 기존 앱(${PKG_NAME})을 제거하고 재설치하므로 기존 설정과 사용자 데이터가 삭제됩니다." >&2

  if [ ! -t 0 ]; then
    echo "[안내] 기존 데이터 삭제를 감수하고 재설치하려면 대화형 터미널에서 ./scripts/install.sh를 다시 실행하세요." >&2
    _die "대화형 터미널이 아니므로 기존 앱(${PKG_NAME})을 자동으로 제거하지 않고 중단합니다."
  fi

  echo "기존 앱(${PKG_NAME})을 제거하고 재설치하려면 y를 입력하세요 [y/N]." >&2
  printf '> ' >&2
  CONFIRM=""
  if ! read -r CONFIRM; then
    printf '\n' >&2
    CONFIRM=""
  fi
  CONFIRM="${CONFIRM%$'\r'}"

  case "$CONFIRM" in
    y|Y)
      echo "기존 앱(${PKG_NAME})을 제거한 뒤 재설치를 진행합니다."
      if ! run_adb_uninstall "$PKG_NAME"; then
        if [ -n "$UNINSTALL_OUTPUT" ]; then
          printf '%s\n' "$UNINSTALL_OUTPUT" >&2
        fi
        _die "기존 앱(${PKG_NAME}) 제거에 실패했습니다."
      fi
      if [ -n "$UNINSTALL_OUTPUT" ]; then
        printf '%s\n' "$UNINSTALL_OUTPUT"
      fi

      if run_adb_install "$APK_HOST"; then
        if [ -n "$INSTALL_OUTPUT" ]; then
          printf '%s\n' "$INSTALL_OUTPUT"
        fi
        echo "기존 앱(${PKG_NAME})을 제거하고 재설치를 완료했습니다."
      else
        if [ -n "$INSTALL_OUTPUT" ]; then
          printf '%s\n' "$INSTALL_OUTPUT" >&2
        fi
        _die "기존 앱(${PKG_NAME}) 제거 후 재설치에 실패했습니다."
      fi
      ;;
    *)
      echo "[안내] 설치를 취소했습니다. 기존 앱(${PKG_NAME})과 데이터는 유지됩니다." >&2
      exit 1
      ;;
  esac
fi

echo "한/영 전환 토스트 표시용 알림 권한을 부여합니다 (${PKG_NAME})."
"$ADB" shell pm grant "$PKG_NAME" android.permission.POST_NOTIFICATIONS < /dev/null \
  || echo "[경고] 알림 권한(POST_NOTIFICATIONS)을 부여하지 못했습니다. 한/영 전환 토스트가 표시되지 않을 수 있습니다." >&2

echo "입력기를 활성화하고 기본 입력기로 선택합니다 (${IME_ID})."
if ! "$ADB" shell ime enable "$IME_ID" < /dev/null; then
  _die "입력기 활성화에 실패했습니다 (${IME_ID}). 기기 설정에서 직접 활성화하세요."
fi
if ! "$ADB" shell ime set "$IME_ID" < /dev/null; then
  _die "입력기 선택에 실패했습니다 (${IME_ID}). 기기 설정에서 'T2E 한글 키보드'를 직접 선택하세요."
fi

cat <<'EOF'

T2E 한글 키보드 설치와 입력기 활성화·선택이 끝났습니다.
- T2E 기기의 '설정 > 바로가기'에서 Fn 및 Sym 키의 기본 할당을 해제하세요. 기본 할당이 켜져 있으면 Fn 편집 단축키와 Sym 기호·음성 기능이 가로채일 수 있습니다.
- 기기를 재부팅하면 펌웨어 설정 때문에 기본 입력기로 돌아갈 수 있습니다. 재부팅 후에는 시스템 입력기 설정 또는 'T2E 한글 키보드 설정' 앱에서 'T2E 한글 키보드'를 다시 선택하세요.
- 기본 한/영 전환은 Alt+Space이며, 세부 단축키와 입력 옵션은 'T2E 한글 키보드 설정' 앱에서 변경할 수 있습니다.
EOF
