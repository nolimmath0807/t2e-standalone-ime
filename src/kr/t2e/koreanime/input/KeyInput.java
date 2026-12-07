// Android KeyEvent를 순수 Java 계층으로 전달하는 불변 키 입력 값 객체
package kr.t2e.koreanime.input;

/**
 * Android KeyEvent의 핵심 필드를 android 의존성 없이 표현하는 불변 값 객체다.
 */
public final class KeyInput {

    /** Android KeyEvent.ACTION_DOWN과 동일한 액션 상수다. */
    public static final int ACTION_DOWN = 0;

    /** Android KeyEvent.ACTION_UP과 동일한 액션 상수다. */
    public static final int ACTION_UP = 1;

    private final int action;
    private final int keyCode;
    private final int scanCode;
    private final int metaState;
    private final int repeatCount;
    private final long eventTime;
    private final long downTime;
    private final int unicodeChar;

    /**
     * 모든 키 입력 필드를 지정해 불변 인스턴스를 생성한다.
     *
     * @param action 키 이벤트 액션 값
     * @param keyCode Android 호환 키 코드
     * @param scanCode 하드웨어 스캔 코드
     * @param metaState 조합 키 메타 상태 비트마스크
     * @param repeatCount 키 반복 횟수
     * @param eventTime 이벤트 발생 시각(밀리초)
     * @param downTime 최초 눌림 시각(밀리초)
     * @param unicodeChar 키에 매핑된 유니코드 문자 코드
     */
    public KeyInput(
            int action,
            int keyCode,
            int scanCode,
            int metaState,
            int repeatCount,
            long eventTime,
            long downTime,
            int unicodeChar) {
        this.action = action;
        this.keyCode = keyCode;
        this.scanCode = scanCode;
        this.metaState = metaState;
        this.repeatCount = repeatCount;
        this.eventTime = eventTime;
        this.downTime = downTime;
        this.unicodeChar = unicodeChar;
    }

    /**
     * 테스트 및 호출 편의를 위한 키 눌림(ACTION_DOWN) 이벤트를 생성한다.
     *
     * @param keyCode Android 호환 키 코드
     * @param scanCode 하드웨어 스캔 코드
     * @param metaState 조합 키 메타 상태 비트마스크
     * @param repeatCount 키 반복 횟수
     * @param timeMs 이벤트 및 눌림 시각(밀리초)
     * @return ACTION_DOWN 상태의 KeyInput 인스턴스
     */
    public static KeyInput down(
            int keyCode,
            int scanCode,
            int metaState,
            int repeatCount,
            long timeMs) {
        return new KeyInput(ACTION_DOWN, keyCode, scanCode, metaState, repeatCount, timeMs, timeMs, 0);
    }

    /**
     * 테스트 및 호출 편의를 위한 키 뗌(ACTION_UP) 이벤트를 생성한다.
     *
     * @param keyCode Android 호환 키 코드
     * @param scanCode 하드웨어 스캔 코드
     * @param metaState 조합 키 메타 상태 비트마스크
     * @param timeMs 이벤트 및 눌림 시각(밀리초)
     * @return ACTION_UP 상태의 KeyInput 인스턴스
     */
    public static KeyInput up(
            int keyCode,
            int scanCode,
            int metaState,
            long timeMs) {
        return new KeyInput(ACTION_UP, keyCode, scanCode, metaState, 0, timeMs, timeMs, 0);
    }

    public int action() {
        return action;
    }

    public int keyCode() {
        return keyCode;
    }

    public int scanCode() {
        return scanCode;
    }

    public int metaState() {
        return metaState;
    }

    public int repeatCount() {
        return repeatCount;
    }

    public long eventTime() {
        return eventTime;
    }

    public long downTime() {
        return downTime;
    }

    public int unicodeChar() {
        return unicodeChar;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof KeyInput)) {
            return false;
        }
        KeyInput other = (KeyInput) obj;
        return action == other.action
                && keyCode == other.keyCode
                && scanCode == other.scanCode
                && metaState == other.metaState
                && repeatCount == other.repeatCount
                && eventTime == other.eventTime
                && downTime == other.downTime
                && unicodeChar == other.unicodeChar;
    }

    @Override
    public int hashCode() {
        int result = action;
        result = 31 * result + keyCode;
        result = 31 * result + scanCode;
        result = 31 * result + metaState;
        result = 31 * result + repeatCount;
        result = 31 * result + Long.hashCode(eventTime);
        result = 31 * result + Long.hashCode(downTime);
        result = 31 * result + unicodeChar;
        return result;
    }

    @Override
    public String toString() {
        return "KeyInput{"
                + "action=" + action
                + ", keyCode=" + keyCode
                + ", scanCode=" + scanCode
                + ", metaState=" + metaState
                + ", repeatCount=" + repeatCount
                + ", eventTime=" + eventTime
                + ", downTime=" + downTime
                + ", unicodeChar=" + unicodeChar
                + "}";
    }
}
