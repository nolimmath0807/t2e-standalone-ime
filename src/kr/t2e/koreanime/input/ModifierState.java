// 물리 키보드의 Shift, Alt, Fn 모디파이어 상태를 관리하는 클래스
package kr.t2e.koreanime.input;

/**
 * T2E 물리 키보드의 Shift/Alt 원탭(sticky)·더블탭 락·홀드 해제와
 * Fn(FUNC3) 홀드·단독탭 구분을 관리한다.
 * Shift와 Alt의 sticky/lock 상태는 상호 배타적으로 유지된다.
 */
public final class ModifierState {

    /** Shift/Alt 모디파이어의 고정 단계를 나타낸다. */
    public enum Level {
        OFF,
        ONESHOT,
        LOCKED
    }

    /** 더블탭 락으로 인식하는 최대 간격(밀리초)이다. */
    public static final long DOUBLE_TAP_WINDOW_MS = 400L;

    // Android KeyEvent Shift/Alt 메타 마스크 상수 (android.* 미의존)
    private static final int HW_SHIFT_MASK = 0x01 | 0x40 | 0x80;
    private static final int HW_ALT_MASK = 0x02 | 0x10 | 0x20;

    private static final String BADGE_SHIFT = "⇧";
    private static final String BADGE_SHIFT_LOCKED = "⇧🔒";
    private static final String BADGE_ALT = "Alt";
    private static final String BADGE_ALT_LOCKED = "Alt🔒";
    private static final String BADGE_FN = "Fn";

    private final StickyKey shift = new StickyKey();
    private final StickyKey alt = new StickyKey();

    private boolean fnHeld;
    private boolean fnUsedWithKey;

    /** Shift 키 눌림 이벤트를 처리한다. */
    public void onShiftDown(long nowMs) {
        if (shift.onDown()) {
            alt.clearSticky();
        }
    }

    /** Shift 키 뗌 이벤트를 처리한다. */
    public void onShiftUp(long nowMs) {
        if (shift.onUp(nowMs)) {
            alt.clearSticky();
        }
    }

    /** Alt 키 눌림 이벤트를 처리한다. */
    public void onAltDown(long nowMs) {
        if (alt.onDown()) {
            shift.clearSticky();
        }
    }

    /** Alt 키 뗌 이벤트를 처리한다. */
    public void onAltUp(long nowMs) {
        if (alt.onUp(nowMs)) {
            shift.clearSticky();
        }
    }

    /** Fn(FUNC3) 키 눌림 이벤트를 처리한다. */
    public void onFnDown(long nowMs) {
        if (fnHeld) {
            return;
        }
        fnHeld = true;
        fnUsedWithKey = false;
    }

    /**
     * Fn(FUNC3) 키 뗌 이벤트를 처리한다.
     * 다른 키와 조합되지 않은 단독 탭이면 true, 홀드 조합에 쓰였으면 false를 반환한다.
     */
    public boolean onFnUp(long nowMs) {
        if (!fnHeld) {
            return false;
        }
        fnHeld = false;
        boolean standaloneTap = !fnUsedWithKey;
        fnUsedWithKey = false;
        return standaloneTap;
    }

    /** 현재 눌려 있는 Shift/Alt/Fn이 다른 키와 함께 쓰였음을 표시한다. */
    public void markUsedWithKey() {
        shift.markUsedIfHeld();
        alt.markUsedIfHeld();
        if (fnHeld) {
            fnUsedWithKey = true;
        }
    }

    /** 물리 Shift 키가 현재 눌려 있는지 반환한다. */
    public boolean isShiftHeld() {
        return shift.held;
    }

    /** 물리 Alt 키가 현재 눌려 있는지 반환한다. */
    public boolean isAltHeld() {
        return alt.held;
    }

    /** 물리 Fn 키가 현재 눌려 있는지 반환한다. */
    public boolean isFnHeld() {
        return fnHeld;
    }

    /** 물리 홀드, sticky/lock, 하드웨어 메타 상태를 합산해 Shift 활성 여부를 반환한다. */
    public boolean isShiftActive(int hwMetaState) {
        return shift.isActive() || (hwMetaState & HW_SHIFT_MASK) != 0;
    }

    /** 물리 홀드, sticky/lock, 하드웨어 메타 상태를 합산해 Alt 활성 여부를 반환한다. */
    public boolean isAltActive(int hwMetaState) {
        return alt.isActive() || (hwMetaState & HW_ALT_MASK) != 0;
    }

    /** 일반 키 처리 후 ONESHOT 상태만 OFF로 내리고 LOCKED 상태는 유지한다. */
    public void consumeOneShots() {
        shift.consumeOneShot();
        alt.consumeOneShot();
    }

    /** 현재 Shift의 sticky/lock 단계를 반환한다. */
    public Level shiftLevel() {
        return shift.level;
    }

    /** 현재 Alt의 sticky/lock 단계를 반환한다. */
    public Level altLevel() {
        return alt.level;
    }

    /** 현재 활성화된 모디파이어 상태를 짧은 배지 문자열로 반환한다. */
    public String formatBadge() {
        String shiftBadge = shift.badge(BADGE_SHIFT, BADGE_SHIFT_LOCKED);
        String altBadge = alt.badge(BADGE_ALT, BADGE_ALT_LOCKED);
        String fnBadge = fnHeld ? BADGE_FN : "";

        if (shiftBadge.isEmpty() && altBadge.isEmpty()) {
            return fnBadge;
        }
        if (altBadge.isEmpty() && fnBadge.isEmpty()) {
            return shiftBadge;
        }
        if (shiftBadge.isEmpty() && fnBadge.isEmpty()) {
            return altBadge;
        }

        StringBuilder sb = new StringBuilder();
        appendBadge(sb, shiftBadge);
        appendBadge(sb, altBadge);
        appendBadge(sb, fnBadge);
        return sb.toString();
    }

    /** 모든 모디파이어 상태를 초기 상태로 되돌린다. */
    public void reset() {
        shift.reset();
        alt.reset();
        fnHeld = false;
        fnUsedWithKey = false;
    }

    private static void appendBadge(StringBuilder sb, String badge) {
        if (badge.isEmpty()) {
            return;
        }
        if (sb.length() > 0) {
            sb.append(' ');
        }
        sb.append(badge);
    }

    /** Shift와 Alt의 공통 sticky/lock/홀드 상태 전이를 담당한다. */
    private static final class StickyKey {
        Level level = Level.OFF;
        boolean held;
        boolean usedWithKey;
        boolean hasLastTap;
        long lastTapUpMs;

        boolean onDown() {
            if (held) {
                return false;
            }
            held = true;
            usedWithKey = false;
            return true;
        }

        boolean onUp(long nowMs) {
            if (!held) {
                return false;
            }
            held = false;
            if (usedWithKey) {
                usedWithKey = false;
                clearSticky();
                return false;
            }
            if (level == Level.OFF) {
                level = Level.ONESHOT;
                hasLastTap = true;
                lastTapUpMs = nowMs;
                return true;
            }
            if (level == Level.ONESHOT && isWithinDoubleTapWindow(nowMs)) {
                level = Level.LOCKED;
                hasLastTap = false;
                return true;
            }
            clearSticky();
            return false;
        }

        private boolean isWithinDoubleTapWindow(long nowMs) {
            return hasLastTap
                    && nowMs >= lastTapUpMs
                    && (nowMs - lastTapUpMs) <= DOUBLE_TAP_WINDOW_MS;
        }

        void markUsedIfHeld() {
            if (held) {
                usedWithKey = true;
            }
        }

        void consumeOneShot() {
            if (level == Level.ONESHOT) {
                clearSticky();
            }
        }

        void clearSticky() {
            level = Level.OFF;
            hasLastTap = false;
            lastTapUpMs = 0L;
        }

        boolean isActive() {
            return held || level != Level.OFF;
        }

        String badge(String singleLabel, String lockedLabel) {
            if (level == Level.LOCKED) {
                return lockedLabel;
            }
            if (level == Level.ONESHOT || held) {
                return singleLabel;
            }
            return "";
        }

        void reset() {
            held = false;
            usedWithKey = false;
            clearSticky();
        }
    }
}
