#!/usr/bin/env bash
# 순수 Java 코어 단위 테스트, 격리 컴파일, 정적 규칙 및 스크립트 문법을 일괄 검증한다.
set -euo pipefail

source "$(dirname "$0")/common.sh"
setup_java
_require_cmd python3

cd "$ROOT"

CORE_ROOT="$ROOT/src/kr/t2e/koreanime"
TEST_ROOT="$ROOT/tests/kr/t2e/koreanime"
TEST_CLASSES_DIR="$ROOT/build/test-classes"

CORE_FILES=()
for dir in "$CORE_ROOT/hangul" "$CORE_ROOT/dict" "$CORE_ROOT/input"; do
  [ -d "$dir" ] || _die "필수 순수 Java 디렉터리가 없습니다 (${dir})."
  while IFS= read -r file; do
    CORE_FILES+=("$file")
  done < <(find "$dir" -type f -name '*.java' | sort)
done

for file in \
  "$CORE_ROOT/clipboard/ClipboardHistory.java" \
  "$CORE_ROOT/settings/ImeConfig.java" \
  "$CORE_ROOT/settings/UiTheme.java"; do
  [ -f "$file" ] || _die "필수 순수 Java 소스 파일이 없습니다 (${file})."
  CORE_FILES+=("$file")
done

[ -d "$TEST_ROOT" ] || _die "테스트 디렉터리가 없습니다 (${TEST_ROOT})."
TEST_FILES=()
while IFS= read -r file; do
  TEST_FILES+=("$file")
done < <(find "$TEST_ROOT" -type f -name '*.java' | sort)

[ "${#CORE_FILES[@]}" -gt 0 ] || _die "컴파일할 순수 Java 코어 파일이 없습니다."
[ "${#TEST_FILES[@]}" -gt 0 ] || _die "컴파일할 단위 테스트 파일이 없습니다."

echo "[1/5] 순수 Java 계층 android. 임포트 격리 검사를 진행합니다."
python3 - "$ROOT" "${CORE_FILES[@]}" "${TEST_FILES[@]}" <<'PY'
import pathlib
import re
import sys

root = pathlib.Path(sys.argv[1])
targets = [pathlib.Path(p) for p in sys.argv[2:]]
import_re = re.compile(r"^\s*import\s+(?:static\s+)?android\.")
violations = []

for path in targets:
    try:
        lines = path.read_text(encoding="utf-8").splitlines()
    except OSError as exc:
        violations.append(f"{path} 읽기 실패 ({exc})")
        continue
    rel = path.relative_to(root)
    for idx, line in enumerate(lines, start=1):
        if import_re.match(line):
            violations.append(f"{rel} {idx}행 ({line.strip()})")

if violations:
    print("[오류] 순수 Java 계층에 android. 임포트가 포함되어 있습니다.", file=sys.stderr)
    for item in violations:
        print(f"  - {item}", file=sys.stderr)
    sys.exit(1)
PY

echo "[2/5] android.jar 없이 순수 Java 코어와 테스트를 격리 컴파일합니다."
rm -rf "$TEST_CLASSES_DIR"
mkdir -p "$TEST_CLASSES_DIR"
unset CLASSPATH
javac --release 8 -encoding UTF-8 -Xlint:all -Werror \
  -d "$TEST_CLASSES_DIR" \
  "${CORE_FILES[@]}" \
  "${TEST_FILES[@]}"

echo "[3/5] 순수 Java 단위 테스트 12개 스위트를 실행합니다."
TEST_CLASSES=(
  "kr.t2e.koreanime.HangulAutomataTest"
  "kr.t2e.koreanime.ModifierAndMapTest"
  "kr.t2e.koreanime.KeyRouterTest"
  "kr.t2e.koreanime.SuggestionEngineTest"
  "kr.t2e.koreanime.ClipboardHistoryTest"
  "kr.t2e.koreanime.ComposingRegressionTest"
  "kr.t2e.koreanime.FieldContextTest"
  "kr.t2e.koreanime.KeyRouterV11Test"
  "kr.t2e.koreanime.UiThemeTest"
  "kr.t2e.koreanime.FieldWakeTest"
  "kr.t2e.koreanime.KeyRouterSafetyTest"
  "kr.t2e.koreanime.SessionResilienceTest"
)

for test_class in "${TEST_CLASSES[@]}"; do
  echo "  - 실행 (${test_class})"
  java -ea -cp "$TEST_CLASSES_DIR" "$test_class"
done

echo "[4/5] 소스 파일 줄 수와 한국어 헤더 주석 정적 규칙을 검사합니다."
python3 - "$ROOT" <<'PY'
import pathlib
import re
import sys

root = pathlib.Path(sys.argv[1])
hangul_re = re.compile(r"[가-힣]")
max_lines = 300
checked = 0
violations = []

for sub in ("src", "tests", "scripts"):
    base = root / sub
    if not base.exists():
        continue
    for path in sorted(base.rglob("*")):
        if not path.is_file() or path.suffix not in (".java", ".sh"):
            continue
        checked += 1
        rel = path.relative_to(root)
        try:
            text = path.read_text(encoding="utf-8")
        except (OSError, UnicodeDecodeError) as exc:
            violations.append(f"{rel} UTF-8 읽기 실패 ({exc})")
            continue
        lines = text.splitlines()
        if len(lines) > max_lines:
            violations.append(f"{rel} 줄 수 초과 ({len(lines)}줄, 상한 {max_lines}줄)")
        if path.suffix == ".java":
            if not lines or not lines[0].startswith("//") or not hangul_re.search(lines[0]):
                violations.append(f"{rel} 첫 줄 '//' 한국어 역할 주석 누락")
        elif path.suffix == ".sh":
            if (
                len(lines) < 2
                or not lines[1].startswith("#")
                or lines[1].startswith("#!")
                or not hangul_re.search(lines[1])
            ):
                violations.append(f"{rel} 둘째 줄 '#' 한국어 역할 주석 누락")

if checked == 0:
    print("[오류] 정적 규칙을 검사할 대상 파일이 없습니다.", file=sys.stderr)
    sys.exit(1)

if violations:
    print("[오류] 정적 규칙 검사에서 위반 사항이 발견되었습니다.", file=sys.stderr)
    for item in violations:
        print(f"  - {item}", file=sys.stderr)
    sys.exit(1)

print(f"  - 정적 규칙 검사 통과 (대상 {checked}개 파일)")
PY

echo "[5/5] scripts/*.sh 문법 검사를 진행합니다."
SCRIPT_FILES=()
while IFS= read -r script_file; do
  SCRIPT_FILES+=("$script_file")
done < <(find "$ROOT/scripts" -type f -name '*.sh' | sort)

[ "${#SCRIPT_FILES[@]}" -gt 0 ] || _die "문법 검사할 셸 스크립트가 없습니다."
for script_file in "${SCRIPT_FILES[@]}"; do
  bash -n "$script_file"
done

echo "ALL-TESTS-OK"
