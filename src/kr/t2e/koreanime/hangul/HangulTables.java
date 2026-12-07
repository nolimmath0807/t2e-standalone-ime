// 표준 두벌식 한글 테이블과 자모 결합·분해 유틸리티를 제공한다.
package kr.t2e.koreanime.hangul;

public final class HangulTables {
    public static final int HANGUL_BASE = 0xAC00;

    private static final int HANGUL_END = 0xD7A3;
    private static final int JUNG_JAMO_BASE = 0x314F;
    private static final int JUNG_JAMO_END = 0x3163;

    // 초성 19개 호환 자모 테이블이다.
    public static final char[] CHO_JAMO = {
        '\u3131', '\u3132', '\u3134', '\u3137', '\u3138',
        '\u3139', '\u3141', '\u3142', '\u3143', '\u3145',
        '\u3146', '\u3147', '\u3148', '\u3149', '\u314A',
        '\u314B', '\u314C', '\u314D', '\u314E'
    };

    // 초성 인덱스(0..18)를 종성 인덱스(1..27)로 매핑하며 ㄸ/ㅃ/ㅉ는 -1이다.
    public static final int[] CHO_TO_JONG = {
        1, 2, 4, 7, -1, 8, 16, 17, -1, 19,
        20, 21, 22, -1, 23, 24, 25, 26, 27
    };

    // 단일 종성 인덱스(1..27)를 초성 인덱스(0..18)로 매핑하며 겹받침과 0은 -1이다.
    public static final int[] JONG_TO_CHO = {
        -1, 0, 1, -1, 2, -1, -1, 3, 5, -1,
        -1, -1, -1, -1, -1, -1, 6, 7, -1, 9,
        10, 11, 12, 14, 15, 16, 17, 18
    };

    private HangulTables() {
    }

    /** 초성·중성·종성 인덱스로 완성형 한글 음절을 조합한다. */
    public static char composeSyllable(int cho, int jung, int jong) {
        return (char) (HANGUL_BASE + (cho * 21 + jung) * 28 + jong);
    }

    /** 초성 인덱스(0..18)에 대응하는 호환 자모 문자를 반환한다. */
    public static char choJamo(int cho) {
        return CHO_JAMO[cho];
    }

    /** 중성 인덱스(0..20)에 대응하는 호환 자모 문자를 반환한다. */
    public static char jungJamo(int jung) {
        return (char) (JUNG_JAMO_BASE + jung);
    }

    /** 두벌식에서 시프트 입력 대상 키(q,w,e,r,t,o,p)인지 반환한다. */
    public static boolean isShiftableKey(char lower) {
        return lower == 'q' || lower == 'w' || lower == 'e'
            || lower == 'r' || lower == 't' || lower == 'o' || lower == 'p';
    }

    /** 연속 두 번 입력 시 쌍자음 승격 대상 자음 키(q,w,e,r,t)인지 반환한다. */
    public static boolean isDoubleTapConsonantKey(char lower) {
        return lower == 'q' || lower == 'w' || lower == 'e'
            || lower == 'r' || lower == 't';
    }

    /** 두벌식 소문자 영문 키와 시프트 여부를 초성 인덱스(0..18)로 변환한다. */
    public static int consonantIndex(char lower, boolean shift) {
        switch (lower) {
            case 'r': return shift ? 1 : 0;   // ㄱ / ㄲ
            case 's': return 2;               // ㄴ
            case 'e': return shift ? 4 : 3;   // ㄷ / ㄸ
            case 'f': return 5;               // ㄹ
            case 'a': return 6;               // ㅁ
            case 'q': return shift ? 8 : 7;   // ㅂ / ㅃ
            case 't': return shift ? 10 : 9;  // ㅅ / ㅆ
            case 'd': return 11;              // ㅇ
            case 'w': return shift ? 13 : 12; // ㅈ / ㅉ
            case 'c': return 14;              // ㅊ
            case 'z': return 15;              // ㅋ
            case 'x': return 16;              // ㅌ
            case 'v': return 17;              // ㅍ
            case 'g': return 18;              // ㅎ
            default:  return -1;
        }
    }

    /** 두벌식 소문자 영문 키와 시프트 여부를 중성 인덱스(0..20)로 변환한다. */
    public static int vowelIndex(char lower, boolean shift) {
        switch (lower) {
            case 'k': return 0;               // ㅏ
            case 'o': return shift ? 3 : 1;   // ㅐ / ㅒ
            case 'i': return 2;               // ㅑ
            case 'j': return 4;               // ㅓ
            case 'p': return shift ? 7 : 5;   // ㅔ / ㅖ
            case 'u': return 6;               // ㅕ
            case 'h': return 8;               // ㅗ
            case 'y': return 12;              // ㅛ
            case 'n': return 13;              // ㅜ
            case 'b': return 17;              // ㅠ
            case 'm': return 18;              // ㅡ
            case 'l': return 20;              // ㅣ
            default:  return -1;
        }
    }

    /** 두 단모음 중성 인덱스를 겹모음 중성 인덱스로 결합하며 불가하면 -1을 반환한다. */
    public static int combineJung(int j1, int j2) {
        if (j1 == 8) {
            if (j2 == 0) return 9;   // ㅘ
            if (j2 == 1) return 10;  // ㅙ
            if (j2 == 20) return 11; // ㅚ
        } else if (j1 == 13) {
            if (j2 == 4) return 14;  // ㅝ
            if (j2 == 5) return 15;  // ㅞ
            if (j2 == 20) return 16; // ㅟ
        } else if (j1 == 18 && j2 == 20) {
            return 19;               // ㅢ
        }
        return -1;
    }

    /** 겹모음 중성 인덱스의 첫 번째 단모음 인덱스를 반환하며 단모음은 -1을 반환한다. */
    public static int splitJungFirst(int j) {
        switch (j) {
            case 9:
            case 10:
            case 11:
                return 8;  // ㅗ
            case 14:
            case 15:
            case 16:
                return 13; // ㅜ
            case 19:
                return 18; // ㅡ
            default:
                return -1;
        }
    }

    /** 겹모음 중성 인덱스의 두 번째 단모음 인덱스를 반환하며 단모음은 -1을 반환한다. */
    public static int splitJungSecond(int j) {
        switch (j) {
            case 9:  return 0;  // ㅘ -> ㅏ
            case 10: return 1;  // ㅙ -> ㅐ
            case 14: return 4;  // ㅝ -> ㅓ
            case 15: return 5;  // ㅞ -> ㅔ
            case 11:
            case 16:
            case 19:
                return 20;      // ㅚ, ㅟ, ㅢ -> ㅣ
            default:
                return -1;
        }
    }

    /** 단일 종성 인덱스와 다음 초성 인덱스를 겹받침 종성 인덱스로 결합하며 불가하면 -1을 반환한다. */
    public static int combineJong(int j, int nextCho) {
        if (j == 1 && nextCho == 9) {
            return 3;  // ㄳ
        }
        if (j == 4) {
            if (nextCho == 12) return 5; // ㄵ
            if (nextCho == 18) return 6; // ㄶ
        } else if (j == 8) {
            if (nextCho == 0) return 9;   // ㄺ
            if (nextCho == 6) return 10;  // ㄻ
            if (nextCho == 7) return 11;  // ㄼ
            if (nextCho == 9) return 12;  // ㄽ
            if (nextCho == 16) return 13; // ㄾ
            if (nextCho == 17) return 14; // ㄿ
            if (nextCho == 18) return 15; // ㅀ
        } else if (j == 17 && nextCho == 9) {
            return 18; // ㅄ
        }
        return -1;
    }

    /** 겹받침 종성 인덱스의 앞쪽 단일 종성 인덱스를 반환하며 단받침은 -1을 반환한다. */
    public static int splitJongFirst(int j) {
        switch (j) {
            case 3:
                return 1;  // ㄳ -> ㄱ
            case 5:
            case 6:
                return 4;  // ㄵ, ㄶ -> ㄴ
            case 9:
            case 10:
            case 11:
            case 12:
            case 13:
            case 14:
            case 15:
                return 8;  // ㄺ..ㅀ -> ㄹ
            case 18:
                return 17; // ㅄ -> ㅂ
            default:
                return -1;
        }
    }

    /** 겹받침 종성 인덱스의 뒤쪽 자음에 해당하는 초성 인덱스를 반환하며 단받침은 -1을 반환한다. */
    public static int splitJongSecondCho(int j) {
        switch (j) {
            case 3:  return 9;  // ㅅ
            case 5:  return 12; // ㅈ
            case 6:  return 18; // ㅎ
            case 9:  return 0;  // ㄱ
            case 10: return 6;  // ㅁ
            case 11: return 7;  // ㅂ
            case 12: return 9;  // ㅅ
            case 13: return 16; // ㅌ
            case 14: return 17; // ㅍ
            case 15: return 18; // ㅎ
            case 18: return 9;  // ㅅ
            default: return -1;
        }
    }

    /** 완성형 한글과 겹모음·겹받침 호환 자모를 단일 호환 자모열로 분해하고 영문 대문자는 소문자로 통일한다. */
    public static String decomposeJamo(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length() * 3);
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch >= HANGUL_BASE && ch <= HANGUL_END) {
                int offset = ch - HANGUL_BASE;
                int cho = offset / (21 * 28);
                int jung = (offset % (21 * 28)) / 28;
                int jong = offset % 28;
                sb.append(CHO_JAMO[cho]);
                appendJungJamo(sb, jung);
                if (jong > 0) {
                    appendJongJamo(sb, jong);
                }
            } else if (ch >= JUNG_JAMO_BASE && ch <= JUNG_JAMO_END) {
                appendJungJamo(sb, ch - JUNG_JAMO_BASE);
            } else {
                int compoundJong = compoundConsonantJong(ch);
                if (compoundJong > 0) {
                    appendJongJamo(sb, compoundJong);
                } else if (ch >= 'A' && ch <= 'Z') {
                    sb.append((char) (ch + ('a' - 'A')));
                } else {
                    sb.append(ch);
                }
            }
        }
        return sb.toString();
    }

    private static void appendJungJamo(StringBuilder sb, int jung) {
        int first = splitJungFirst(jung);
        if (first >= 0) {
            sb.append(jungJamo(first));
            sb.append(jungJamo(splitJungSecond(jung)));
        } else {
            sb.append(jungJamo(jung));
        }
    }

    private static void appendJongJamo(StringBuilder sb, int jong) {
        int firstJong = splitJongFirst(jong);
        if (firstJong > 0) {
            sb.append(CHO_JAMO[JONG_TO_CHO[firstJong]]);
            sb.append(CHO_JAMO[splitJongSecondCho(jong)]);
        } else {
            int cho = JONG_TO_CHO[jong];
            if (cho >= 0) {
                sb.append(CHO_JAMO[cho]);
            }
        }
    }

    private static int compoundConsonantJong(char ch) {
        switch (ch) {
            case '\u3133': return 3;  // ㄳ
            case '\u3135': return 5;  // ㄵ
            case '\u3136': return 6;  // ㄶ
            case '\u313A': return 9;  // ㄺ
            case '\u313B': return 10; // ㄻ
            case '\u313C': return 11; // ㄼ
            case '\u313D': return 12; // ㄽ
            case '\u313E': return 13; // ㄾ
            case '\u313F': return 14; // ㄿ
            case '\u3140': return 15; // ㅀ
            case '\u3144': return 18; // ㅄ
            default: return -1;
        }
    }
}
