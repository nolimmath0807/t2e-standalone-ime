// 입력란의 inputType 분류와 맥락별 기호·숫자 줄·바 표시 정책을 정의하는 순수 Java 유틸리티
package kr.t2e.koreanime.input;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import kr.t2e.koreanime.settings.ImeConfig;

/**
 * EditorInfo.inputType 값을 기반으로 입력란 유형을 분류하고,
 * 맥락별 빠른 기호·길게 누름 보조 기호·숫자 줄·바 표시 정책을 제공한다.
 */
public final class FieldContext {

    /** 입력란의 용도별 분류를 나타낸다. */
    public enum FieldKind {
        GENERAL,
        EMAIL,
        URI,
        PASSWORD,
        NUMBER,
        PHONE
    }

    // Android InputType 스펙 정수 상수 (android.* 미의존)
    public static final int TYPE_MASK_CLASS = 0x0000000f;
    public static final int TYPE_MASK_VARIATION = 0x00000ff0;
    public static final int TYPE_CLASS_TEXT = 0x00000001;
    public static final int TYPE_CLASS_NUMBER = 0x00000002;
    public static final int TYPE_CLASS_PHONE = 0x00000003;
    public static final int TYPE_TEXT_VARIATION_URI = 0x00000010;
    public static final int TYPE_TEXT_VARIATION_EMAIL_ADDRESS = 0x00000020;
    public static final int TYPE_TEXT_VARIATION_PASSWORD = 0x00000080;
    public static final int TYPE_TEXT_VARIATION_VISIBLE_PASSWORD = 0x00000090;
    public static final int TYPE_TEXT_VARIATION_FILTER = 0x000000b0;
    public static final int TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS = 0x000000d0;
    public static final int TYPE_TEXT_VARIATION_WEB_PASSWORD = 0x000000e0;

    // Android KeyEvent 스펙 정수 상수 (android.* 미의존)
    public static final int KEYCODE_HOME = 3;
    public static final int KEYCODE_BACK = 4;
    public static final int KEYCODE_DPAD_UP = 19;
    public static final int KEYCODE_DPAD_DOWN = 20;
    public static final int KEYCODE_DPAD_LEFT = 21;
    public static final int KEYCODE_DPAD_RIGHT = 22;
    public static final int KEYCODE_DPAD_CENTER = 23;
    public static final int KEYCODE_VOLUME_UP = 24;
    public static final int KEYCODE_VOLUME_DOWN = 25;
    public static final int KEYCODE_POWER = 26;
    public static final int KEYCODE_CAMERA = 27;
    public static final int KEYCODE_HEADSETHOOK = 79;
    public static final int KEYCODE_MENU = 82;
    public static final int KEYCODE_FORWARD_DEL = 112;
    public static final int KEYCODE_NUMPAD_ENTER = 160;
    public static final int KEYCODE_VOLUME_MUTE = 164;
    public static final int KEYCODE_APP_SWITCH = 187;

    private static final List<String> QUICK_SYMBOLS_DEFAULT =
            Collections.unmodifiableList(Arrays.asList(",", "'", "!", "?", "."));
    private static final List<String> QUICK_SYMBOLS_EMAIL =
            Collections.unmodifiableList(Arrays.asList(",", "-", "@", "#", "."));
    private static final List<String> QUICK_SYMBOLS_URI =
            Collections.unmodifiableList(Arrays.asList(",", ":", "/", "?", "."));

    private FieldContext() {
    }

    /**
     * Android EditorInfo.inputType 정수 값을 FieldKind로 분류한다.
     */
    public static FieldKind classify(int inputType) {
        int inputClass = inputType & TYPE_MASK_CLASS;
        if (inputClass == TYPE_CLASS_PHONE) {
            return FieldKind.PHONE;
        }
        if (inputClass == TYPE_CLASS_NUMBER) {
            return FieldKind.NUMBER;
        }
        if (inputClass == TYPE_CLASS_TEXT) {
            int variation = inputType & TYPE_MASK_VARIATION;
            if (variation == TYPE_TEXT_VARIATION_PASSWORD
                    || variation == TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    || variation == TYPE_TEXT_VARIATION_WEB_PASSWORD) {
                return FieldKind.PASSWORD;
            }
            if (variation == TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                    || variation == TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS) {
                return FieldKind.EMAIL;
            }
            if (variation == TYPE_TEXT_VARIATION_URI) {
                return FieldKind.URI;
            }
        }
        return FieldKind.GENERAL;
    }

    /**
     * 입력란 맥락에 맞는 5개 빠른 기호의 불변 리스트를 반환한다.
     */
    public static List<String> quickSymbols(FieldKind kind) {
        if (kind == FieldKind.EMAIL) {
            return QUICK_SYMBOLS_EMAIL;
        }
        if (kind == FieldKind.URI) {
            return QUICK_SYMBOLS_URI;
        }
        return QUICK_SYMBOLS_DEFAULT;
    }

    /**
     * 입력란 맥락과 기본 빠른 기호에 대응하는 길게 누름 보조 기호를 반환한다.
     * 대응 항목이 없거나 기본 기호가 null이면 null을 반환한다.
     */
    public static String longPressSymbol(FieldKind kind, String primary) {
        if (primary == null) {
            return null;
        }
        if (kind == FieldKind.EMAIL) {
            switch (primary) {
                case ",":
                    return ";";
                case "-":
                    return "_";
                case "@":
                    return "&";
                case "#":
                    return "$";
                case ".":
                    return ":";
                default:
                    return null;
            }
        }
        if (kind == FieldKind.URI) {
            switch (primary) {
                case ",":
                    return ";";
                case ":":
                    return "=";
                case "/":
                    return "\\";
                case "?":
                    return "&";
                case ".":
                    return "-";
                default:
                    return null;
            }
        }
        switch (primary) {
            case ",":
                return ";";
            case "'":
                return "\"";
            case "!":
                return "~";
            case "?":
                return "…";
            case ".":
                return ":";
            default:
                return null;
        }
    }

    /**
     * 입력란 맥락상 상단 숫자 줄을 자동으로 표시해야 하는지 반환한다.
     */
    public static boolean shouldAutoShowNumberRow(FieldKind kind) {
        return kind == FieldKind.PASSWORD;
    }

    /**
     * 입력란 맥락상 숫자패드를 자동으로 표시해야 하는지 반환한다.
     */
    public static boolean shouldAutoShowNumberPad(FieldKind kind) {
        return kind == FieldKind.NUMBER || kind == FieldKind.PHONE;
    }

    /**
     * 숫자패드 열림 여부와 상시 표시 설정을 종합해 숫자 줄 표시 여부를 판단한다.
     */
    public static boolean shouldShowNumberRow(
            FieldKind kind,
            boolean alwaysShowNumberRow,
            boolean numberPadOpen) {
        if (numberPadOpen) {
            return false;
        }
        return alwaysShowNumberRow || shouldAutoShowNumberRow(kind);
    }

    /**
     * 입력란 맥락, IME 설정, 보조 패널 열림 상태를 종합해 하단 바 표시 여부를 판단한다.
     */
    public static boolean shouldShowBar(FieldKind kind, ImeConfig config, boolean panelOpen) {
        if (panelOpen || shouldAutoShowNumberRow(kind) || shouldAutoShowNumberPad(kind)) {
            return true;
        }
        if (config == null) {
            return true;
        }
        return config.showCandidateBar() || config.showNumberRow() || config.showQuickSymbolRow();
    }

    /** 이메일·URL 입력란에서 자동 영문 입력을 시작해야 하는지 반환한다. */
    public static boolean shouldAutoEnglish(FieldKind kind, ImeConfig config) {
        return (kind == FieldKind.EMAIL || kind == FieldKind.URI)
                && config != null
                && config.autoEnglishOnEmailUrl();
    }

    /**
     * 런처 홈 화면 등에 대기 상태로 붙는 익명(fieldId=-1) 필터 입력란인지 판별한다.
     */
    public static boolean isPassiveFilterField(int inputType, int fieldId) {
        return (inputType & TYPE_MASK_CLASS) == TYPE_CLASS_TEXT
                && (inputType & TYPE_MASK_VARIATION) == TYPE_TEXT_VARIATION_FILTER
                && fieldId == -1;
    }

    /**
     * 물리 키 입력 시 숨겨진 하단 IME 바를 다시 깨워야 하는지 판단한다.
     */
    public static boolean shouldWakeBarOnKey(
            int keyCode,
            int scanCode,
            boolean printingKey,
            boolean routerHandled) {
        if (isNonWakeControlKey(keyCode)) {
            return false;
        }
        if (routerHandled || printingKey) {
            return true;
        }
        return T2eKeyMap.isLetterKey(keyCode)
                || (keyCode >= T2eKeyMap.KEYCODE_0 && keyCode <= T2eKeyMap.KEYCODE_9)
                || keyCode == T2eKeyMap.KEYCODE_SPACE
                || keyCode == T2eKeyMap.KEYCODE_DEL
                || keyCode == KEYCODE_FORWARD_DEL
                || T2eKeyMap.isShiftKey(keyCode)
                || T2eKeyMap.isAltKey(keyCode)
                || T2eKeyMap.isFnKey(keyCode, scanCode)
                || T2eKeyMap.isSymKey(keyCode, scanCode);
    }

    private static boolean isNonWakeControlKey(int keyCode) {
        switch (keyCode) {
            case KEYCODE_HOME:
            case KEYCODE_BACK:
            case KEYCODE_APP_SWITCH:
            case KEYCODE_MENU:
            case T2eKeyMap.KEYCODE_ESCAPE:
            case T2eKeyMap.KEYCODE_ENTER:
            case KEYCODE_NUMPAD_ENTER:
            case T2eKeyMap.KEYCODE_TAB:
            case KEYCODE_DPAD_UP:
            case KEYCODE_DPAD_DOWN:
            case KEYCODE_DPAD_LEFT:
            case KEYCODE_DPAD_RIGHT:
            case KEYCODE_DPAD_CENTER:
            case KEYCODE_VOLUME_UP:
            case KEYCODE_VOLUME_DOWN:
            case KEYCODE_VOLUME_MUTE:
            case KEYCODE_POWER:
            case KEYCODE_CAMERA:
            case KEYCODE_HEADSETHOOK:
                return true;
            default:
                return false;
        }
    }
}
