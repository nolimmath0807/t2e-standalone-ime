// T2eKeyMap 키 매핑과 ModifierState 상태 전이를 검증하는 단위 테스트
package kr.t2e.koreanime;

import kr.t2e.koreanime.input.KeyInput;
import kr.t2e.koreanime.input.ModifierState;
import kr.t2e.koreanime.input.ModifierState.Level;
import kr.t2e.koreanime.input.T2eKeyMap;

public final class ModifierAndMapTest {

    private ModifierAndMapTest() {
    }

    public static void main(String[] args) {
        TestAssert.requireAssertionsEnabled();
        TestAssert.resetCount();

        testAltCharForAllLetters();
        testSpecialKeysAndCandidateIndices();
        testShiftAndAltTapDoubleTapAndTimeout();
        testHoldComboDoesNotStick();
        testShiftAltMutualExclusion();
        testFnStandaloneTapVsHoldCombo();
        testFormatBadgeAndReset();

        TestAssert.printSummary("ModifierAndMapTest");
    }

    private static void testAltCharForAllLetters() {
        // 숫자 10종과 기호 16종을 포함한 알파벳 26자 전수 매핑
        String[] pairs = {
            "q0", "w1", "e2", "r3", "s4", "d5", "f6", "z7", "x8", "c9",
            "a*", "b!", "g/", "h:", "i-", "j#", "k'", "l\"",
            "m.", "n,", "o+", "p@", "t(", "u_", "v?", "y)"
        };
        TestAssert.assertEquals("Alt 매핑 26종 개수", 26, pairs.length);
        boolean[] seen = new boolean[26];
        for (String pair : pairs) {
            char letter = pair.charAt(0);
            char expected = pair.charAt(1);
            int idx = letter - 'a';
            TestAssert.assertFalse("알파벳 중복 매핑 없음(" + letter + ")", seen[idx]);
            seen[idx] = true;
            assertAlt(letter, expected);
        }

        // 범위 외 문자 및 비알파벳 키코드는 0 반환
        assertCharEquals("대문자 A는 Alt 매핑 없음", (char) 0, T2eKeyMap.altCharForLetter('A'));
        assertCharEquals("숫자 0은 Alt 매핑 없음", (char) 0, T2eKeyMap.altCharForLetter('0'));
        assertCharEquals("공백 문자는 Alt 매핑 없음", (char) 0, T2eKeyMap.altCharForLetter(' '));
        assertCharEquals("KEYCODE_0은 소문자 변환 없음", (char) 0, T2eKeyMap.keyCodeToLowerLatin(T2eKeyMap.KEYCODE_0));
        assertCharEquals("KEYCODE_SPACE는 Alt 매핑 없음", (char) 0, T2eKeyMap.altCharForKeyCode(T2eKeyMap.KEYCODE_SPACE));
    }

    private static void testSpecialKeysAndCandidateIndices() {
        KeyInput symScan = KeyInput.down(0, 253, 0, 0, 10L);
        KeyInput symCode = KeyInput.down(T2eKeyMap.KEYCODE_SYM, 0, 0, 0, 20L);
        KeyInput fnScan = KeyInput.down(0, 251, 0, 0, 30L);
        KeyInput fnCode = KeyInput.down(T2eKeyMap.KEYCODE_FUNCTION, 0, 0, 0, 40L);
        KeyInput letterA = KeyInput.up(T2eKeyMap.KEYCODE_A, 0, 0, 50L);

        TestAssert.assertEquals("KeyInput.down 액션 확인", KeyInput.ACTION_DOWN, symScan.action());
        TestAssert.assertEquals("KeyInput.up 액션 확인", KeyInput.ACTION_UP, letterA.action());
        TestAssert.assertTrue("scanCode 253은 Sym 키", T2eKeyMap.isSymKey(symScan.keyCode(), symScan.scanCode()));
        TestAssert.assertTrue("KEYCODE_SYM은 Sym 키", T2eKeyMap.isSymKey(symCode.keyCode(), symCode.scanCode()));
        TestAssert.assertFalse("일반 알파벳은 Sym 키 아님", T2eKeyMap.isSymKey(letterA.keyCode(), letterA.scanCode()));
        TestAssert.assertFalse("Fn 키는 Sym 키 아님", T2eKeyMap.isSymKey(fnScan.keyCode(), fnScan.scanCode()));

        TestAssert.assertTrue("scanCode 251은 Fn 키", T2eKeyMap.isFnKey(fnScan.keyCode(), fnScan.scanCode()));
        TestAssert.assertTrue("KEYCODE_FUNCTION은 Fn 키", T2eKeyMap.isFnKey(fnCode.keyCode(), fnCode.scanCode()));
        TestAssert.assertFalse("일반 알파벳은 Fn 키 아님", T2eKeyMap.isFnKey(letterA.keyCode(), letterA.scanCode()));
        TestAssert.assertFalse("Sym 키는 Fn 키 아님", T2eKeyMap.isFnKey(symScan.keyCode(), symScan.scanCode()));

        TestAssert.assertEquals("후보 W 인덱스", 0, T2eKeyMap.candidateIndexForWer(T2eKeyMap.KEYCODE_W));
        TestAssert.assertEquals("후보 E 인덱스", 1, T2eKeyMap.candidateIndexForWer(T2eKeyMap.KEYCODE_E));
        TestAssert.assertEquals("후보 R 인덱스", 2, T2eKeyMap.candidateIndexForWer(T2eKeyMap.KEYCODE_R));
        TestAssert.assertEquals("후보 Q 비대상", -1, T2eKeyMap.candidateIndexForWer(T2eKeyMap.KEYCODE_Q));
        TestAssert.assertEquals("후보 1은 WER 비대상", -1, T2eKeyMap.candidateIndexForWer(T2eKeyMap.KEYCODE_1));

        TestAssert.assertEquals("후보 숫자 1 인덱스", 0, T2eKeyMap.candidateIndexForDigit(T2eKeyMap.KEYCODE_1));
        TestAssert.assertEquals("후보 숫자 2 인덱스", 1, T2eKeyMap.candidateIndexForDigit(T2eKeyMap.KEYCODE_2));
        TestAssert.assertEquals("후보 숫자 3 인덱스", 2, T2eKeyMap.candidateIndexForDigit(T2eKeyMap.KEYCODE_3));
        TestAssert.assertEquals("후보 숫자 0 비대상", -1, T2eKeyMap.candidateIndexForDigit(T2eKeyMap.KEYCODE_0));
        TestAssert.assertEquals("후보 숫자 4 비대상", -1, T2eKeyMap.candidateIndexForDigit(T2eKeyMap.KEYCODE_4));
        TestAssert.assertEquals("후보 W는 숫자 비대상", -1, T2eKeyMap.candidateIndexForDigit(T2eKeyMap.KEYCODE_W));

        TestAssert.assertTrue("좌측 Shift 판별", T2eKeyMap.isShiftKey(T2eKeyMap.KEYCODE_SHIFT_LEFT));
        TestAssert.assertTrue("우측 Alt 판별", T2eKeyMap.isAltKey(T2eKeyMap.KEYCODE_ALT_RIGHT));
        TestAssert.assertTrue("좌측 Ctrl 판별", T2eKeyMap.isCtrlKey(T2eKeyMap.KEYCODE_CTRL_LEFT));
        TestAssert.assertTrue("Z는 알파벳 키", T2eKeyMap.isLetterKey(T2eKeyMap.KEYCODE_Z));
        TestAssert.assertFalse("Enter는 알파벳 키 아님", T2eKeyMap.isLetterKey(T2eKeyMap.KEYCODE_ENTER));
    }

    private static void testShiftAndAltTapDoubleTapAndTimeout() {
        ModifierState m = new ModifierState();

        // Shift 원탭 ONESHOT 후 consumeOneShots 시 OFF
        tapShift(m, 100L, 150L);
        TestAssert.assertEquals("Shift 원탭 ONESHOT", Level.ONESHOT, m.shiftLevel());
        TestAssert.assertTrue("Shift ONESHOT 활성", m.isShiftActive(0));
        m.consumeOneShots();
        TestAssert.assertEquals("Shift consumeOneShots 후 OFF", Level.OFF, m.shiftLevel());
        TestAssert.assertFalse("Shift OFF 비활성", m.isShiftActive(0));

        // Shift 400ms 경계 더블탭 LOCKED -> consumeOneShots 유지 -> 재탭 OFF
        tapShift(m, 1000L, 1050L);
        tapShift(m, 1400L, 1450L);
        TestAssert.assertEquals("Shift 400ms 더블탭 LOCKED", Level.LOCKED, m.shiftLevel());
        m.consumeOneShots();
        TestAssert.assertEquals("Shift LOCKED는 consumeOneShots 후 유지", Level.LOCKED, m.shiftLevel());
        TestAssert.assertTrue("Shift LOCKED 활성", m.isShiftActive(0));
        tapShift(m, 2000L, 2050L);
        TestAssert.assertEquals("Shift LOCKED 재탭 시 OFF", Level.OFF, m.shiftLevel());

        // Shift 401ms 초과 재탭 시 OFF
        tapShift(m, 3000L, 3050L);
        TestAssert.assertEquals("Shift 타임아웃 전 ONESHOT", Level.ONESHOT, m.shiftLevel());
        tapShift(m, 3400L, 3451L);
        TestAssert.assertEquals("Shift 401ms 초과 재탭 시 OFF", Level.OFF, m.shiftLevel());

        // Alt 원탭 ONESHOT 후 consumeOneShots 시 OFF
        tapAlt(m, 4000L, 4050L);
        TestAssert.assertEquals("Alt 원탭 ONESHOT", Level.ONESHOT, m.altLevel());
        TestAssert.assertTrue("Alt ONESHOT 활성", m.isAltActive(0));
        m.consumeOneShots();
        TestAssert.assertEquals("Alt consumeOneShots 후 OFF", Level.OFF, m.altLevel());

        // Alt 400ms 경계 더블탭 LOCKED -> consumeOneShots 유지 -> 재탭 OFF
        tapAlt(m, 5000L, 5050L);
        tapAlt(m, 5400L, 5450L);
        TestAssert.assertEquals("Alt 400ms 더블탭 LOCKED", Level.LOCKED, m.altLevel());
        m.consumeOneShots();
        TestAssert.assertEquals("Alt LOCKED는 consumeOneShots 후 유지", Level.LOCKED, m.altLevel());
        tapAlt(m, 6000L, 6050L);
        TestAssert.assertEquals("Alt LOCKED 재탭 시 OFF", Level.OFF, m.altLevel());

        // Alt 401ms 초과 재탭 시 OFF
        tapAlt(m, 7000L, 7050L);
        tapAlt(m, 7400L, 7451L);
        TestAssert.assertEquals("Alt 401ms 초과 재탭 시 OFF", Level.OFF, m.altLevel());

        // 하드웨어 메타 비트 합산 판별
        TestAssert.assertTrue("HW Shift 메타 활성", m.isShiftActive(T2eKeyMap.META_SHIFT_MASK));
        TestAssert.assertTrue("HW Alt 메타 활성", m.isAltActive(T2eKeyMap.META_ALT_MASK));
    }

    private static void testHoldComboDoesNotStick() {
        ModifierState m = new ModifierState();

        // Alt 홀드 조합 후 떼면 sticky 없이 OFF 복귀
        m.onAltDown(100L);
        TestAssert.assertTrue("Alt 홀드 상태", m.isAltHeld());
        TestAssert.assertTrue("Alt 홀드 활성", m.isAltActive(0));
        m.markUsedWithKey();
        m.onAltUp(250L);
        TestAssert.assertFalse("Alt 뗌 후 미홀드", m.isAltHeld());
        TestAssert.assertEquals("Alt 홀드 조합 후 OFF", Level.OFF, m.altLevel());
        TestAssert.assertFalse("Alt 홀드 조합 후 비활성", m.isAltActive(0));

        // Shift 홀드 조합 후 떼면 sticky 없이 OFF 복귀
        m.onShiftDown(300L);
        TestAssert.assertTrue("Shift 홀드 상태", m.isShiftHeld());
        m.markUsedWithKey();
        m.onShiftUp(450L);
        TestAssert.assertFalse("Shift 뗌 후 미홀드", m.isShiftHeld());
        TestAssert.assertEquals("Shift 홀드 조합 후 OFF", Level.OFF, m.shiftLevel());

        // 기존 ONESHOT 상태에서 홀드 조합 사용 후 떼면 OFF 복귀
        tapAlt(m, 500L, 550L);
        TestAssert.assertEquals("Alt ONESHOT 진입", Level.ONESHOT, m.altLevel());
        m.onAltDown(600L);
        m.markUsedWithKey();
        m.onAltUp(700L);
        TestAssert.assertEquals("Alt ONESHOT 후 홀드 조합 시 OFF", Level.OFF, m.altLevel());
    }

    private static void testShiftAltMutualExclusion() {
        ModifierState m = new ModifierState();

        // Shift ONESHOT 중 Alt 탭 시 Shift 해제
        tapShift(m, 100L, 150L);
        TestAssert.assertEquals("배타 전환 전 Shift ONESHOT", Level.ONESHOT, m.shiftLevel());
        m.onAltDown(200L);
        TestAssert.assertEquals("Alt 눌림 시 Shift sticky 해제", Level.OFF, m.shiftLevel());
        m.onAltUp(250L);
        TestAssert.assertEquals("Alt 탭 후 Alt ONESHOT", Level.ONESHOT, m.altLevel());
        TestAssert.assertEquals("Alt 탭 후 Shift OFF 유지", Level.OFF, m.shiftLevel());

        // Alt LOCKED 중 Shift 탭 시 Alt 해제
        tapAlt(m, 400L, 450L);
        TestAssert.assertEquals("Alt LOCKED 진입", Level.LOCKED, m.altLevel());
        tapShift(m, 500L, 550L);
        TestAssert.assertEquals("Shift 탭 후 Alt LOCKED 해제", Level.OFF, m.altLevel());
        TestAssert.assertEquals("Shift 탭 후 Shift ONESHOT", Level.ONESHOT, m.shiftLevel());

        // Shift LOCKED 중 Alt 탭 시 Shift 해제
        tapShift(m, 700L, 750L);
        TestAssert.assertEquals("Shift LOCKED 진입", Level.LOCKED, m.shiftLevel());
        tapAlt(m, 800L, 850L);
        TestAssert.assertEquals("Alt 탭 후 Shift LOCKED 해제", Level.OFF, m.shiftLevel());
        TestAssert.assertEquals("Alt 탭 후 Alt ONESHOT", Level.ONESHOT, m.altLevel());
    }

    private static void testFnStandaloneTapVsHoldCombo() {
        ModifierState m = new ModifierState();

        // Fn 단독 탭은 true 반환
        m.onFnDown(100L);
        TestAssert.assertTrue("Fn 홀드 상태", m.isFnHeld());
        m.onFnDown(120L);
        TestAssert.assertTrue("Fn 단독 탭 onFnUp true", m.onFnUp(150L));
        TestAssert.assertFalse("Fn 단독 탭 후 미홀드", m.isFnHeld());

        // Fn 홀드 조합은 false 반환
        m.onFnDown(200L);
        TestAssert.assertTrue("Fn 조합 홀드 상태", m.isFnHeld());
        m.markUsedWithKey();
        TestAssert.assertFalse("Fn 홀드 조합 onFnUp false", m.onFnUp(300L));
        TestAssert.assertFalse("Fn 홀드 조합 후 미홀드", m.isFnHeld());

        // 미눌림 상태 onFnUp은 false 반환
        TestAssert.assertFalse("Fn 미눌림 onFnUp false", m.onFnUp(400L));
    }

    private static void testFormatBadgeAndReset() {
        ModifierState m = new ModifierState();
        TestAssert.assertEquals("초기 배지 빈 문자열", "", m.formatBadge());

        // Shift 홀드, ONESHOT, LOCKED 배지
        m.onShiftDown(100L);
        TestAssert.assertEquals("Shift 홀드 배지", "⇧", m.formatBadge());
        m.onShiftUp(150L);
        TestAssert.assertEquals("Shift ONESHOT 배지", "⇧", m.formatBadge());
        m.onFnDown(180L);
        TestAssert.assertEquals("Shift ONESHOT과 Fn 조합 배지", "⇧ Fn", m.formatBadge());
        m.onFnUp(190L);
        tapShift(m, 300L, 350L);
        TestAssert.assertEquals("Shift LOCKED 배지", "⇧🔒", m.formatBadge());
        m.onFnDown(360L);
        TestAssert.assertEquals("Shift LOCKED와 Fn 조합 배지", "⇧🔒 Fn", m.formatBadge());
        m.onFnUp(370L);

        // Alt 홀드, ONESHOT, LOCKED 배지
        m.onAltDown(500L);
        TestAssert.assertEquals("Alt 홀드 배지", "Alt", m.formatBadge());
        m.onAltUp(550L);
        TestAssert.assertEquals("Alt ONESHOT 배지", "Alt", m.formatBadge());
        m.onFnDown(560L);
        TestAssert.assertEquals("Alt ONESHOT과 Fn 조합 배지", "Alt Fn", m.formatBadge());
        m.onFnUp(570L);
        tapAlt(m, 700L, 750L);
        TestAssert.assertEquals("Alt LOCKED 배지", "Alt🔒", m.formatBadge());
        m.onFnDown(760L);
        TestAssert.assertEquals("Alt LOCKED와 Fn 조합 배지", "Alt🔒 Fn", m.formatBadge());
        m.onFnUp(770L);

        // Fn 단독 홀드 및 3중 물리 홀드 배지 후 reset 확인
        m.reset();
        TestAssert.assertEquals("reset 후 Shift OFF", Level.OFF, m.shiftLevel());
        TestAssert.assertEquals("reset 후 Alt OFF", Level.OFF, m.altLevel());
        TestAssert.assertEquals("reset 후 배지 빈 문자열", "", m.formatBadge());

        m.onFnDown(900L);
        TestAssert.assertEquals("Fn 단독 홀드 배지", "Fn", m.formatBadge());
        m.onShiftDown(910L);
        m.onAltDown(920L);
        TestAssert.assertEquals("Shift Alt Fn 동시 홀드 배지", "⇧ Alt Fn", m.formatBadge());

        m.reset();
        TestAssert.assertFalse("reset 후 Shift 미홀드", m.isShiftHeld());
        TestAssert.assertFalse("reset 후 Alt 미홀드", m.isAltHeld());
        TestAssert.assertFalse("reset 후 Fn 미홀드", m.isFnHeld());
        TestAssert.assertEquals("최종 reset 후 배지 빈 문자열", "", m.formatBadge());
    }

    private static void assertAlt(char letter, char expected) {
        int keyCode = T2eKeyMap.KEYCODE_A + (letter - 'a');
        assertCharEquals("altCharForLetter(" + letter + ")", expected, T2eKeyMap.altCharForLetter(letter));
        assertCharEquals("keyCodeToLowerLatin(" + letter + ")", letter, T2eKeyMap.keyCodeToLowerLatin(keyCode));
        assertCharEquals("altCharForKeyCode(" + letter + ")", expected, T2eKeyMap.altCharForKeyCode(keyCode));
    }

    private static void assertCharEquals(String label, char expected, char actual) {
        TestAssert.assertEquals(label, Character.valueOf(expected), Character.valueOf(actual));
    }

    private static void tapShift(ModifierState m, long downMs, long upMs) {
        m.onShiftDown(downMs);
        m.onShiftUp(upMs);
    }

    private static void tapAlt(ModifierState m, long downMs, long upMs) {
        m.onAltDown(downMs);
        m.onAltUp(upMs);
    }
}
