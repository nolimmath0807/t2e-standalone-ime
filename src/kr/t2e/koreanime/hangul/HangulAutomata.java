// 안드로이드 의존성 없이 표준 두벌식 한글 조합과 더블탭 쌍자음을 처리하는 오토마타
package kr.t2e.koreanime.hangul;

public class HangulAutomata {
    public static final long DOUBLE_TAP_WINDOW_MS = 300L;

    private static final HangulState EMPTY_STATE = new HangulState(
            -1, -1, 0, "", false, (char) 0, false, -1, -1, 0, (char) 0, 0L, false);

    private int cho = -1;
    private int jung = -1;
    private int jong = 0;
    private final StringBuilder committed = new StringBuilder();

    // 길게 누름(shiftLast) 처리용 직전 입력 스냅샷이다.
    private boolean canShiftLast = false;
    private char lastKey = 0;
    private boolean lastDidCommit = false;
    private int prevCho = -1;
    private int prevJung = -1;
    private int prevJong = 0;

    // 옵션 더블탭 쌍자음 승격 판정용 직전 탭 이력이다.
    private char lastTapKey = 0;
    private long lastTapTimeMs = 0L;
    private boolean lastTapPromoted = false;

    /** 영문 QWERTY 키 1타를 두벌식 자모로 입력한다(더블탭 비활성). */
    public boolean input(char latin, boolean shift) {
        return input(latin, shift, false, 0L);
    }

    /** 영문 QWERTY 키 1타를 두벌식 자모로 입력하며 옵션에 따라 300ms 내 더블탭 쌍자음을 승격한다. */
    public boolean input(char latin, boolean shift, boolean allowDoubleTap, long nowMs) {
        boolean effectiveShift = shift;
        char lower = latin;
        if (latin >= 'A' && latin <= 'Z') {
            lower = (char) (latin + ('a' - 'A'));
            effectiveShift = true;
        }
        if (lower < 'a' || lower > 'z') {
            return false;
        }
        if (canPromoteDoubleTap(lower, effectiveShift, allowDoubleTap, nowMs) && shiftLast()) {
            lastTapPromoted = true;
            lastTapTimeMs = nowMs;
            return true;
        }

        int savedCho = cho;
        int savedJung = jung;
        int savedJong = jong;
        int committedBefore = committed.length();

        inputInternal(lower, effectiveShift);

        if (!effectiveShift && HangulTables.isShiftableKey(lower)) {
            canShiftLast = true;
            lastKey = lower;
            lastDidCommit = committed.length() > committedBefore;
            prevCho = savedCho;
            prevJung = savedJung;
            prevJong = savedJong;
        } else {
            canShiftLast = false;
        }

        lastTapKey = effectiveShift ? 0 : lower;
        lastTapTimeMs = nowMs;
        lastTapPromoted = false;
        return true;
    }

    /** 조합 중인 글자를 획 단위로 한 단계 되돌린다. */
    public boolean backspace() {
        clearPendingShift();
        if (!isComposing()) {
            return false;
        }
        if (jong > 0) {
            int firstJong = HangulTables.splitJongFirst(jong);
            jong = (firstJong > 0) ? firstJong : 0;
            return true;
        }
        if (jung >= 0) {
            int firstJung = HangulTables.splitJungFirst(jung);
            jung = (firstJung >= 0) ? firstJung : -1;
            return true;
        }
        cho = -1;
        return true;
    }

    /** 직전 비시프트 자모를 쌍자음(ㅃㅉㄸㄲㅆ)이나 ㅒ·ㅖ로 승격하며 겹모음(ㅙ·ㅞ)은 보호한다. */
    public boolean shiftLast() {
        if (!canShiftLast || !isComposing()) {
            return false;
        }
        char key = lastKey;
        // 겹모음(ㅙ·ㅞ)의 두 번째 모음은 ㅒ·ㅖ로 승격하면 겹모음이 깨지므로 유지한다.
        if (!lastDidCommit && HangulTables.vowelIndex(key, true) >= 0
                && HangulTables.splitJungFirst(jung) >= 0) {
            return false;
        }
        canShiftLast = false;
        if (!lastDidCommit) {
            setSyllable(prevCho, prevJung, prevJong);
            inputInternal(key, true);
            return true;
        }
        int c = HangulTables.consonantIndex(key, true);
        if (c >= 0) {
            cho = c;
            return true;
        }
        int v = HangulTables.vowelIndex(key, true);
        if (v >= 0) {
            jung = v;
            return true;
        }
        return false;
    }

    /** 현재 오토마타의 모든 내부 상태를 불변 스냅샷으로 반환한다. */
    public HangulState snapshot() {
        return new HangulState(
                cho, jung, jong, committed.toString(),
                canShiftLast, lastKey, lastDidCommit,
                prevCho, prevJung, prevJong,
                lastTapKey, lastTapTimeMs, lastTapPromoted);
    }

    /** 스냅샷에 저장된 값으로 내부 상태를 복원한다(null이면 무시한다). */
    public void restore(HangulState state) {
        if (state == null) {
            return;
        }
        setSyllable(state.cho, state.jung, state.jong);
        committed.setLength(0);
        committed.append(state.committed);
        canShiftLast = state.canShiftLast;
        lastKey = state.lastKey;
        lastDidCommit = state.lastDidCommit;
        prevCho = state.prevCho;
        prevJung = state.prevJung;
        prevJong = state.prevJong;
        lastTapKey = state.lastTapKey;
        lastTapTimeMs = state.lastTapTimeMs;
        lastTapPromoted = state.lastTapPromoted;
    }

    /** 현재 조합 중인 글자를 반환한다(없으면 빈 문자열). */
    public String composing() {
        return isComposing() ? String.valueOf(currentChar()) : "";
    }

    /** 현재 조합 중인 글자가 있는지 반환한다. */
    public boolean isComposing() {
        return cho >= 0 || jung >= 0;
    }

    /** 아직 가져가지 않은 확정 문자열을 반환하고 내부 확정 버퍼를 비운다. */
    public String takeCommitted() {
        if (committed.length() == 0) {
            return "";
        }
        String out = committed.toString();
        committed.setLength(0);
        return out;
    }

    /** 조합 중인 글자를 확정한 뒤 확정된 전체 문자열을 반환한다. */
    public String flush() {
        clearPendingShift();
        if (isComposing()) {
            committed.append(currentChar());
            setSyllable(-1, -1, 0);
        }
        return takeCommitted();
    }

    /** 조합 상태와 확정 버퍼, 탭 이력을 모두 초기화한다. */
    public void reset() {
        restore(EMPTY_STATE);
    }

    private boolean canPromoteDoubleTap(
            char lower, boolean effectiveShift, boolean allowDoubleTap, long nowMs) {
        long elapsed = nowMs - lastTapTimeMs;
        return allowDoubleTap && !effectiveShift && HangulTables.isDoubleTapConsonantKey(lower)
                && lastTapKey == lower && !lastTapPromoted && canShiftLast && isComposing()
                && elapsed >= 0L && elapsed <= DOUBLE_TAP_WINDOW_MS;
    }

    private void inputInternal(char lower, boolean shift) {
        int c = HangulTables.consonantIndex(lower, shift);
        if (c >= 0) {
            inputConsonant(c);
            return;
        }
        int v = HangulTables.vowelIndex(lower, shift);
        if (v >= 0) {
            inputVowel(v);
        }
    }

    private void inputConsonant(int c) {
        if (!isComposing()) {
            cho = c;
            return;
        }
        if (cho >= 0 && jung >= 0) {
            int nextJong = (jong == 0)
                    ? HangulTables.CHO_TO_JONG[c]
                    : HangulTables.combineJong(jong, c);
            if (nextJong > 0) {
                jong = nextJong;
                return;
            }
        }
        committed.append(currentChar());
        setSyllable(c, -1, 0);
    }

    private void inputVowel(int v) {
        if (jung < 0) {
            jung = v;
            return;
        }
        if (cho < 0 || jong == 0) {
            int combined = HangulTables.combineJung(jung, v);
            if (combined >= 0) {
                jung = combined;
                return;
            }
            committed.append(currentChar());
            setSyllable(-1, v, 0);
            return;
        }
        int firstJong = HangulTables.splitJongFirst(jong);
        int keepJong = (firstJong > 0) ? firstJong : 0;
        int movedCho = (firstJong > 0)
                ? HangulTables.splitJongSecondCho(jong)
                : HangulTables.JONG_TO_CHO[jong];
        committed.append(HangulTables.composeSyllable(cho, jung, keepJong));
        setSyllable(movedCho, v, 0);
    }

    private char currentChar() {
        if (cho >= 0 && jung >= 0) {
            return HangulTables.composeSyllable(cho, jung, jong);
        }
        return (cho >= 0) ? HangulTables.choJamo(cho) : HangulTables.jungJamo(jung);
    }

    private void setSyllable(int nextCho, int nextJung, int nextJong) {
        cho = nextCho;
        jung = nextJung;
        jong = nextJong;
    }

    private void clearPendingShift() {
        canShiftLast = false;
        lastTapKey = 0;
        lastTapPromoted = false;
    }
}
