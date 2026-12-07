// T2E 물리 키보드의 키코드, 스캔코드, 메타 마스크 및 Alt 문자 매핑을 정의하는 클래스
package kr.t2e.koreanime.input;

public final class T2eKeyMap {

    // 키 이벤트 액션 상수
    public static final int ACTION_DOWN = 0;
    public static final int ACTION_UP = 1;

    // 숫자 키코드 (Android KeyEvent 표준값)
    public static final int KEYCODE_0 = 7;
    public static final int KEYCODE_1 = 8;
    public static final int KEYCODE_2 = 9;
    public static final int KEYCODE_3 = 10;
    public static final int KEYCODE_4 = 11;
    public static final int KEYCODE_5 = 12;
    public static final int KEYCODE_6 = 13;
    public static final int KEYCODE_7 = 14;
    public static final int KEYCODE_8 = 15;
    public static final int KEYCODE_9 = 16;

    // 방향키 키코드
    public static final int KEYCODE_DPAD_UP = 19;
    public static final int KEYCODE_DPAD_DOWN = 20;
    public static final int KEYCODE_DPAD_LEFT = 21;
    public static final int KEYCODE_DPAD_RIGHT = 22;

    // 영문 알파벳 키코드 (A~Z)
    public static final int KEYCODE_A = 29;
    public static final int KEYCODE_B = 30;
    public static final int KEYCODE_C = 31;
    public static final int KEYCODE_D = 32;
    public static final int KEYCODE_E = 33;
    public static final int KEYCODE_F = 34;
    public static final int KEYCODE_G = 35;
    public static final int KEYCODE_H = 36;
    public static final int KEYCODE_I = 37;
    public static final int KEYCODE_J = 38;
    public static final int KEYCODE_K = 39;
    public static final int KEYCODE_L = 40;
    public static final int KEYCODE_M = 41;
    public static final int KEYCODE_N = 42;
    public static final int KEYCODE_O = 43;
    public static final int KEYCODE_P = 44;
    public static final int KEYCODE_Q = 45;
    public static final int KEYCODE_R = 46;
    public static final int KEYCODE_S = 47;
    public static final int KEYCODE_T = 48;
    public static final int KEYCODE_U = 49;
    public static final int KEYCODE_V = 50;
    public static final int KEYCODE_W = 51;
    public static final int KEYCODE_X = 52;
    public static final int KEYCODE_Y = 53;
    public static final int KEYCODE_Z = 54;

    // 구두점 및 제어·보조 키코드
    public static final int KEYCODE_COMMA = 55;
    public static final int KEYCODE_PERIOD = 56;
    public static final int KEYCODE_ALT_LEFT = 57;
    public static final int KEYCODE_ALT_RIGHT = 58;
    public static final int KEYCODE_SHIFT_LEFT = 59;
    public static final int KEYCODE_SHIFT_RIGHT = 60;
    public static final int KEYCODE_TAB = 61;
    public static final int KEYCODE_SPACE = 62;
    public static final int KEYCODE_SYM = 63;
    public static final int KEYCODE_ENTER = 66;
    public static final int KEYCODE_DEL = 67;
    public static final int KEYCODE_ESCAPE = 111;
    public static final int KEYCODE_CTRL_LEFT = 113;
    public static final int KEYCODE_CTRL_RIGHT = 114;
    public static final int KEYCODE_CAPS_LOCK = 115;
    public static final int KEYCODE_FUNCTION = 119;

    // 메타 상태 비트 마스크
    public static final int META_SHIFT_MASK = 0x01 | 0x40 | 0x80;
    public static final int META_ALT_MASK = 0x02 | 0x10 | 0x20;
    public static final int META_SYM_ON = 0x04;
    public static final int META_FUNCTION_ON = 0x08;
    public static final int META_CTRL_MASK = 0x1000 | 0x2000 | 0x4000;
    public static final int META_META_MASK = 0x10000 | 0x20000 | 0x40000;

    // T2E 하드웨어 고유 스캔코드 (TitanKey.kl 기준)
    public static final int SCANCODE_AGUI_SYM = 253;
    public static final int SCANCODE_FUNC3 = 251;

    // TitanKey.kcm 기준 알파벳 소문자 a~z 순서의 Alt 문자표
    private static final char[] ALT_CHAR_TABLE = {
        '*',  // a
        '!',  // b
        '9',  // c
        '5',  // d
        '2',  // e
        '6',  // f
        '/',  // g
        ':',  // h
        '-',  // i
        '#',  // j
        '\'', // k
        '"',  // l
        '.',  // m
        ',',  // n
        '+',  // o
        '@',  // p
        '0',  // q
        '3',  // r
        '4',  // s
        '(',  // t
        '_',  // u
        '?',  // v
        '1',  // w
        '8',  // x
        ')',  // y
        '7'   // z
    };

    private T2eKeyMap() {
    }

    // Sym 키 여부 판별
    public static boolean isSymKey(int keyCode, int scanCode) {
        return scanCode == SCANCODE_AGUI_SYM || keyCode == KEYCODE_SYM;
    }

    // Fn 키 여부 판별
    public static boolean isFnKey(int keyCode, int scanCode) {
        return scanCode == SCANCODE_FUNC3 || keyCode == KEYCODE_FUNCTION;
    }

    // Shift 키 여부 판별
    public static boolean isShiftKey(int keyCode) {
        return keyCode == KEYCODE_SHIFT_LEFT || keyCode == KEYCODE_SHIFT_RIGHT;
    }

    // Alt 키 여부 판별
    public static boolean isAltKey(int keyCode) {
        return keyCode == KEYCODE_ALT_LEFT || keyCode == KEYCODE_ALT_RIGHT;
    }

    // Ctrl 키 여부 판별
    public static boolean isCtrlKey(int keyCode) {
        return keyCode == KEYCODE_CTRL_LEFT || keyCode == KEYCODE_CTRL_RIGHT;
    }

    // 영문 알파벳 키(A~Z) 여부 판별
    public static boolean isLetterKey(int keyCode) {
        return keyCode >= KEYCODE_A && keyCode <= KEYCODE_Z;
    }

    // Ctrl/Fn 편집 및 커서 이동 단축키 대상 여부 판별
    public static boolean isCtrlShortcutKey(int code) {
        return code == KEYCODE_C || code == KEYCODE_V || code == KEYCODE_X || code == KEYCODE_A
                || code == KEYCODE_Z || code == KEYCODE_I || code == KEYCODE_J
                || code == KEYCODE_K || code == KEYCODE_L;
    }

    // 알파벳 키코드를 소문자 라틴 문자로 변환 (해당 없으면 0)
    public static char keyCodeToLowerLatin(int keyCode) {
        if (!isLetterKey(keyCode)) {
            return 0;
        }
        return (char) ('a' + (keyCode - KEYCODE_A));
    }

    // 소문자 알파벳에 대응하는 T2E Alt 문자 반환 (해당 없으면 0)
    public static char altCharForLetter(char lower) {
        if (lower < 'a' || lower > 'z') {
            return 0;
        }
        return ALT_CHAR_TABLE[lower - 'a'];
    }

    // 키코드에 대응하는 T2E Alt 문자 반환 (해당 없으면 0)
    public static char altCharForKeyCode(int keyCode) {
        char lower = keyCodeToLowerLatin(keyCode);
        return lower == 0 ? 0 : altCharForLetter(lower);
    }

    // 후보 선택용 W/E/R 키를 0~2 인덱스로 변환 (해당 없으면 -1)
    public static int candidateIndexForWer(int keyCode) {
        switch (keyCode) {
            case KEYCODE_W:
                return 0;
            case KEYCODE_E:
                return 1;
            case KEYCODE_R:
                return 2;
            default:
                return -1;
        }
    }

    // 후보 선택용 숫자 1/2/3 키를 0~2 인덱스로 변환 (해당 없으면 -1)
    public static int candidateIndexForDigit(int keyCode) {
        switch (keyCode) {
            case KEYCODE_1:
                return 0;
            case KEYCODE_2:
                return 1;
            case KEYCODE_3:
                return 2;
            default:
                return -1;
        }
    }
}
