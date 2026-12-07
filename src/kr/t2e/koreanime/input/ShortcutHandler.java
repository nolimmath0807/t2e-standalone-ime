// PC 편집 단축키, 커서 이동, 스페이스 더블탭 마침표를 처리하는 핸들러
package kr.t2e.koreanime.input;

import kr.t2e.koreanime.settings.ImeConfig;

/**
 * Ctrl 및 Fn 조합의 PC 편집 단축키와 역T자(I/J/K/L) 커서 이동,
 * 스페이스 더블탭 마침표 변환을 처리한다.
 */
public final class ShortcutHandler {

    /** 스페이스 더블탭을 마침표로 변환하는 최대 입력 간격(밀리초)이다. */
    public static final long SPACE_DOUBLE_TAP_MS = 450L;

    private long lastSpaceTimeMs = -1L;

    /**
     * Ctrl 또는 Fn(Ctrl 대체 설정 활성 시) 조합의 편집 단축키와 커서 이동을 처리한다.
     *
     * @param key 키 입력 이벤트
     * @param fnHeld 물리 Fn 키가 현재 눌려 있는지 여부
     * @param shiftActive Shift 선택 확장이 활성화되었는지 여부
     * @param config 현재 IME 설정
     * @param bridge 입력 연결 추상 브리지
     * @return 단축키를 처리했으면 true, 처리 대상이 아니면 false
     */
    public boolean handleCtrlShortcut(
            KeyInput key,
            boolean fnHeld,
            boolean shiftActive,
            ImeConfig config,
            InputBridge bridge) {
        if (key == null || config == null || bridge == null) {
            return false;
        }
        if (key.action() != T2eKeyMap.ACTION_DOWN) {
            return false;
        }
        boolean ctrlActive = (key.metaState() & T2eKeyMap.META_CTRL_MASK) != 0
                || (config.fnAsCtrl() && fnHeld);
        if (!ctrlActive) {
            return false;
        }

        switch (key.keyCode()) {
            case T2eKeyMap.KEYCODE_C:
                bridge.performEditAction(InputBridge.EDIT_COPY);
                clearSpaceTap();
                return true;
            case T2eKeyMap.KEYCODE_V:
                bridge.performEditAction(InputBridge.EDIT_PASTE);
                clearSpaceTap();
                return true;
            case T2eKeyMap.KEYCODE_X:
                bridge.performEditAction(InputBridge.EDIT_CUT);
                clearSpaceTap();
                return true;
            case T2eKeyMap.KEYCODE_A:
                bridge.performEditAction(InputBridge.EDIT_SELECT_ALL);
                clearSpaceTap();
                return true;
            case T2eKeyMap.KEYCODE_Z:
                bridge.performEditAction(InputBridge.EDIT_UNDO);
                clearSpaceTap();
                return true;
            case T2eKeyMap.KEYCODE_I:
                bridge.moveCursor(InputBridge.DIR_UP, shiftActive);
                clearSpaceTap();
                return true;
            case T2eKeyMap.KEYCODE_J:
                bridge.moveCursor(InputBridge.DIR_LEFT, shiftActive);
                clearSpaceTap();
                return true;
            case T2eKeyMap.KEYCODE_K:
                bridge.moveCursor(InputBridge.DIR_DOWN, shiftActive);
                clearSpaceTap();
                return true;
            case T2eKeyMap.KEYCODE_L:
                bridge.moveCursor(InputBridge.DIR_RIGHT, shiftActive);
                clearSpaceTap();
                return true;
            default:
                return false;
        }
    }

    /**
     * 스페이스 연속 입력을 감지해 직전 공백을 마침표와 공백(". ")으로 변환한다.
     *
     * @param nowMs 현재 스페이스 입력 시각(밀리초)
     * @param config 현재 IME 설정
     * @param bridge 입력 연결 추상 브리지
     * @return 마침표 변환을 수행했으면 true, 일반 스페이스 처리가 필요하면 false
     */
    public boolean handleSpaceDoubleTap(long nowMs, ImeConfig config, InputBridge bridge) {
        if (config == null || bridge == null) {
            return false;
        }
        if (config.spaceDoublePeriod()
                && isWithinDoubleTapWindow(nowMs)
                && canReplaceWithPeriod(bridge.getTextBeforeCursor(2))) {
            bridge.deleteSurroundingText(1, 0);
            bridge.commitText(". ");
            lastSpaceTimeMs = -1L;
            return true;
        }
        lastSpaceTimeMs = nowMs;
        return false;
    }

    /**
     * 기록된 직전 스페이스 입력 시각을 초기화한다.
     */
    public void clearSpaceTap() {
        lastSpaceTimeMs = -1L;
    }

    private boolean isWithinDoubleTapWindow(long nowMs) {
        return lastSpaceTimeMs >= 0L
                && nowMs >= lastSpaceTimeMs
                && (nowMs - lastSpaceTimeMs) <= SPACE_DOUBLE_TAP_MS;
    }

    private static boolean canReplaceWithPeriod(String before) {
        if (before == null || before.length() != 2) {
            return false;
        }
        if (before.charAt(1) != ' ') {
            return false;
        }
        char prev = before.charAt(0);
        return !Character.isWhitespace(prev)
                && prev != '.'
                && prev != '?'
                && prev != '!';
    }
}
