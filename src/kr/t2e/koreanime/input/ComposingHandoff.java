// 포커스 전환 직후 직전 1글자 조합 상태와 조합 영역을 새 입력란으로 이어받는 헬퍼
package kr.t2e.koreanime.input;

import kr.t2e.koreanime.hangul.HangulAutomata;
import kr.t2e.koreanime.hangul.HangulState;

/**
 * 홈 화면에서 검색창 등으로 포커스가 전환된 직후(600ms 이내) 새 입력란에
 * 직전 조합 1글자만 복사되어 넘어온 경우 오토마타 상태와 조합 스팬을 복구한다.
 */
public class ComposingHandoff {

    /** 포커스 전환 직후 조합 이어받기를 허용하는 최대 경과 시간(ms). */
    public static final long HANDOFF_WINDOW_MS = 600L;

    private HangulState state;
    private String text;
    private long savedAtMs;

    /**
     * 직전 입력란에서 조합 중이던 1글자 상태와 시각을 임시 보관한다.
     * 비조합 상태에서 호출되더라도 유효 시간 창 내 기존 스냅샷은 유지해 중간 0x0 전환을 통과시킨다.
     *
     * @param automata 현재 한글 오토마타
     * @param nowMs 캡처 시각(ms)
     */
    public void capture(HangulAutomata automata, long nowMs) {
        if (automata != null && automata.isComposing() && nowMs > 0L) {
            String composing = automata.composing();
            if (composing != null && composing.length() == 1) {
                state = automata.snapshot();
                text = composing;
                savedAtMs = nowMs;
            } else {
                clear();
            }
            return;
        }
        if (hasPending() && isWithinWindow(nowMs)) {
            return;
        }
        clear();
    }

    /**
     * 새 입력란 커서 앞 문자열이 보관된 1글자와 정확히 일치하고 조합 영역 재설정에 성공하면
     * 오토마타 상태를 복원한다.
     *
     * @param automata 복원 대상 한글 오토마타
     * @param bridge 새 입력란에 연결된 입력 브리지
     * @param effectiveKo 현재 유효한 한글 입력 모드 여부
     * @param nowMs 복원 시도 시각(ms)
     * @return 조합 이어받기 복원 성공 여부
     */
    public boolean tryRestore(
            HangulAutomata automata, InputBridge bridge, boolean effectiveKo, long nowMs) {
        return restoreInternal(automata, bridge, effectiveKo, nowMs, false);
    }

    /**
     * {@code onStartInput} 시점에 블로킹 IPC 없이 초기 텍스트만 조회해 조합 이어받기를 시도한다.
     *
     * @param automata 복원 대상 한글 오토마타
     * @param bridge 새 입력란에 연결된 입력 브리지
     * @param effectiveKo 현재 유효한 한글 입력 모드 여부
     * @param nowMs 복원 시도 시각(ms)
     * @return 조합 이어받기 복원 성공 여부
     */
    public boolean tryRestoreFromInitial(
            HangulAutomata automata, InputBridge bridge, boolean effectiveKo, long nowMs) {
        return restoreInternal(automata, bridge, effectiveKo, nowMs, true);
    }

    /** {@link #tryRestoreFromInitial}의 호환 별칭. */
    public boolean tryRestoreOnStart(
            HangulAutomata automata, InputBridge bridge, boolean effectiveKo, long nowMs) {
        return tryRestoreFromInitial(automata, bridge, effectiveKo, nowMs);
    }

    private boolean restoreInternal(
            HangulAutomata automata,
            InputBridge bridge,
            boolean effectiveKo,
            long nowMs,
            boolean fromInitial) {
        if (!hasPending() || automata == null || bridge == null || !bridge.hasConnection()) {
            return false;
        }
        if (!effectiveKo) {
            clear();
            return false;
        }
        if (!isWithinWindow(nowMs)) {
            clear();
            return false;
        }
        String before = fromInitial
                ? bridge.getInitialTextBeforeCursor(2)
                : bridge.getTextBeforeCursor(2);
        if (before == null || before.isEmpty()) {
            return false;
        }
        if (!text.equals(before)) {
            clear();
            return false;
        }
        if (!bridge.reassertComposingRegion(text.length())) {
            return false;
        }
        automata.restore(state);
        clear();
        return true;
    }

    /** 보관 중인 조합 이어받기 상태를 모두 비운다. */
    public void clear() {
        state = null;
        text = null;
        savedAtMs = 0L;
    }

    /** 복원 대기 중인 조합 스냅샷이 있는지 반환한다. */
    public boolean hasPending() {
        return state != null && text != null;
    }

    private boolean isWithinWindow(long nowMs) {
        return nowMs > 0L && nowMs >= savedAtMs && (nowMs - savedAtMs) <= HANDOFF_WINDOW_MS;
    }
}
