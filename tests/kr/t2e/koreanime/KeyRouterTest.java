// KeyRouter의 한영 전환, 한글 조합, 모디파이어, 단축키, 후보 선택, Sym 동작을 검증하는 단위 테스트
package kr.t2e.koreanime;

import static kr.t2e.koreanime.TestAssert.*;
import static kr.t2e.koreanime.input.InputBridge.*;
import static kr.t2e.koreanime.input.T2eKeyMap.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import kr.t2e.koreanime.dict.*;
import kr.t2e.koreanime.input.*;
import kr.t2e.koreanime.settings.ImeConfig;

/** KeyRouter 핵심 입력 시나리오 8종을 MockInputBridge로 검증하는 테스트 스위트다. */
public final class KeyRouterTest {

    private static final String[] KO_WORDS = {"감사합니다", "감사해요", "감사드립니다"};
    private static final int[] EDIT_KEYS = {KEYCODE_C, KEYCODE_V, KEYCODE_X, KEYCODE_A, KEYCODE_Z};
    private static final List<Integer> EDIT_ACTIONS = Arrays.asList(
            EDIT_COPY, EDIT_PASTE, EDIT_CUT, EDIT_SELECT_ALL, EDIT_UNDO);

    private KeyRouterTest() {}

    public static void main(String[] args) {
        TestAssert.requireAssertionsEnabled();
        TestAssert.resetCount();
        testLanguageToggles();
        testHangulLongPressDelAndPassword();
        testExternalCursorSyncAndWriteRollback();
        testAltStickyAndLockNumbers();
        testCtrlFnShortcutsAndCursorMove();
        testSpaceDoubleTapPeriod();
        testCandidateSelectionAndLearning();
        testSymShortToggleAndLongVoice();
        TestAssert.printSummary("KeyRouterTest");
    }

    private static void testLanguageToggles() {
        verifyModSpaceToggle("ALT_SPACE", ImeConfig.ToggleKey.ALT_SPACE, KEYCODE_ALT_LEFT, META_ALT_MASK);
        verifyModSpaceToggle("SHIFT_SPACE", ImeConfig.ToggleKey.SHIFT_SPACE, KEYCODE_SHIFT_LEFT, META_SHIFT_MASK);

        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, new ImeConfig.Builder().toggleKey(ImeConfig.ToggleKey.FN_KEY).build());
        assertTrue("Fn down 소비", down(router, bridge, KEYCODE_FUNCTION, SCANCODE_FUNC3, 0, 0, 100));
        assertTrue("Fn down 직후 한글 유지", router.isKoMode());
        assertTrue("Fn up 소비", up(router, bridge, KEYCODE_FUNCTION, SCANCODE_FUNC3, 0, 140));
        assertFalse("FN_KEY 단독 탭 영문 전환", router.isKoMode());
        assertEquals("FN_KEY EN 토스트", Collections.singletonList("EN"), bridge.toasts());
        tapScan(router, bridge, KEYCODE_FUNCTION, SCANCODE_FUNC3, 200);
        assertTrue("FN_KEY 재탭 한글 전환", router.isKoMode());
        assertEquals("FN_KEY 한영 토스트", Arrays.asList("EN", "한글"), bridge.toasts());
    }

    private static void verifyModSpaceToggle(String label, ImeConfig.ToggleKey tk, int modKey, int meta) {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, new ImeConfig.Builder().toggleKey(tk).build());
        assertTrue(label + " 초기 한글 모드", router.isKoMode());
        assertTrue(label + " mod down", down(router, bridge, modKey, 0, 0, 0, 100));
        assertTrue(label + " space down 소비", down(router, bridge, KEYCODE_SPACE, 0, meta, 0, 120));
        assertTrue(label + " space repeat 소비", down(router, bridge, KEYCODE_SPACE, 0, meta, 1, 150));
        assertTrue(label + " space up 소비", up(router, bridge, KEYCODE_SPACE, 0, meta, 180));
        assertTrue(label + " mod up", up(router, bridge, modKey, 0, 0, 200));
        assertFalse(label + " 영문 모드", router.isKoMode());
        assertEquals(label + " 공백 미입력", "", bridge.text());
        assertEquals(label + " EN 토스트", Collections.singletonList("EN"), bridge.toasts());
        tap(router, bridge, modKey, 300);
        assertTrue(label + " 복귀 space down 소비", down(router, bridge, KEYCODE_SPACE, 0, 0, 0, 340));
        assertTrue(label + " 복귀 space up 소비", up(router, bridge, KEYCODE_SPACE, 0, 0, 360));
        assertTrue(label + " 한글 모드 복귀", router.isKoMode());
        assertEquals(label + " 복귀 공백 미입력", "", bridge.text());
        assertEquals(label + " 한영 토스트", Arrays.asList("EN", "한글"), bridge.toasts());
    }

    private static void testHangulLongPressDelAndPassword() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, ImeConfig.defaults());
        typeKeys(router, bridge, 100, KEYCODE_G, KEYCODE_K, KEYCODE_S, KEYCODE_R, KEYCODE_M, KEYCODE_F);
        assertEquals("한글 입력", "한글", bridge.text());
        assertEquals("마지막 음절 조합 중", "글", bridge.composingText());

        // repeat > 0 및 onKeyLongPress 경로의 쌍자음 승격을 검증한다.
        reset(router, bridge);
        down(router, bridge, KEYCODE_R, 0, 0, 0, 100);
        down(router, bridge, KEYCODE_R, 0, 0, 1, 450);
        assertEquals("repeat ㄲ 승격", "ㄲ", bridge.composingText());
        up(router, bridge, KEYCODE_R, 0, 0, 500);
        typeKeys(router, bridge, 550, KEYCODE_K, KEYCODE_SPACE);
        down(router, bridge, KEYCODE_T, 0, 0, 0, 650);
        assertTrue("onKeyLongPress ㅆ 반환", router.onKeyLongPress(KEYCODE_T, 0, bridge));
        assertEquals("onKeyLongPress ㅆ 승격", "ㅆ", bridge.composingText());
        up(router, bridge, KEYCODE_T, 0, 0, 750);
        tap(router, bridge, KEYCODE_K, 800);
        assertEquals("쌍자음 승격 완성", "까 싸", bridge.text());

        // 겹모음·겹받침 음절(왉)의 DEL 획 단위 삭제를 검증한다.
        reset(router, bridge);
        typeKeys(router, bridge, 1000, KEYCODE_D, KEYCODE_H, KEYCODE_K, KEYCODE_F, KEYCODE_R);
        assertEquals("왉 조합", "왉", bridge.text());
        String[] steps = {"왈", "와", "오", "ㅇ", ""};
        for (int i = 0; i < steps.length; i++) {
            assertTrue("DEL 소비 " + (i + 1), tap(router, bridge, KEYCODE_DEL, 1200 + i * 30L));
            assertEquals("DEL 획 삭제 " + (i + 1), steps[i], bridge.text());
        }
        assertFalse("빈 조합 DEL 미소비", tap(router, bridge, KEYCODE_DEL, 1400));

        // 비밀번호란에서는 자동 영문 입력되며 후보 표시와 사용자 사전 학습에서 제외된다.
        BuiltInDictionary builtIn = new BuiltInDictionary();
        builtIn.loadEnFromLines(Arrays.asList("abcdef", "abcde"));
        SuggestionEngine engine = new SuggestionEngine(builtIn, new UserDictionary(), new ShortcutDictionary());
        bridge.reset();
        bridge.setPasswordField(true);
        router = new KeyRouter(engine, ImeConfig.defaults());
        typeKeys(router, bridge, 2000, KEYCODE_A, KEYCODE_B, KEYCODE_C);
        assertEquals("비밀번호란 자동 영문", "abc", bridge.text());
        assertEquals("비밀번호란 조합 없음", "", bridge.composingText());
        assertFalse("비밀번호란 배지 영문", bridge.lastKoMode());
        assertTrue("비밀번호란 후보 없음", bridge.lastCandidates().isEmpty());
        tap(router, bridge, KEYCODE_SPACE, 2100);
        assertEquals("비밀번호란 학습 제외", 0, engine.userDictionary().frequencyOf("abc"));
        assertEquals("비밀번호란 사전 크기 0", 0, engine.userDictionary().size());
    }

    private static void testExternalCursorSyncAndWriteRollback() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(engineWithKo(KO_WORDS), ImeConfig.defaults());
        typeKeys(router, bridge, 100, KEYCODE_R, KEYCODE_K, KEYCODE_S, KEYCODE_K);
        bridge.moveCursorExternally(0);
        router.onSelectionChanged(bridge);
        assertEquals("외부 이동 조합 종료", "", bridge.composingText());
        assertTrue("외부 이동 후보 초기화", bridge.lastCandidates().isEmpty());
        typeKeys(router, bridge, 200, KEYCODE_R, KEYCODE_K);
        assertEquals("커서 0 입력 결과", "가가나", bridge.text());
        bridge.moveCursorExternally(3);
        typeKeys(router, bridge, 300, KEYCODE_S, KEYCODE_K);
        assertEquals("syncWithEditor 후 끝 입력", "가가나나", bridge.text());

        reset(router, bridge);
        typeKeys(router, bridge, 400, KEYCODE_R, KEYCODE_K);
        bridge.setFailNextWrite(true); tap(router, bridge, KEYCODE_S, 450);
        assertEquals("쓰기 실패 버퍼 유지", "가", bridge.text());
        tap(router, bridge, KEYCODE_F, 500);
        assertEquals("입력 롤백 후 갈 조합", "갈", bridge.text());
        bridge.setFailNextWrite(true); tap(router, bridge, KEYCODE_DEL, 550);
        assertEquals("DEL 실패 버퍼 유지", "갈", bridge.text());
        tap(router, bridge, KEYCODE_R, 600);
        assertEquals("DEL 롤백 후 갉 조합", "갉", bridge.text());
    }

    private static void testAltStickyAndLockNumbers() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, ImeConfig.defaults());
        long t = 100;
        for (int code : new int[]{KEYCODE_Q, KEYCODE_W, KEYCODE_E, KEYCODE_R}) {
            tap(router, bridge, KEYCODE_ALT_LEFT, t);
            assertEquals("Alt 원탭 ONESHOT", ModifierState.Level.ONESHOT, router.modifiers().altLevel());
            assertEquals("Alt 원탭 배지", "Alt", bridge.lastModifierBadge());
            tap(router, bridge, code, t + 40);
            assertEquals("Alt 원탭 소진", ModifierState.Level.OFF, router.modifiers().altLevel());
            t += 100;
        }
        assertEquals("Alt 원탭 Q/W/E/R 숫자", "0123", bridge.text());
        tap(router, bridge, KEYCODE_Q, t);
        assertEquals("Alt 소진 후 한글 입력", "0123ㅂ", bridge.text());

        reset(router, bridge);
        tap(router, bridge, KEYCODE_ALT_LEFT, 1000); tap(router, bridge, KEYCODE_ALT_LEFT, 1100);
        assertEquals("Alt 더블탭 LOCKED", ModifierState.Level.LOCKED, router.modifiers().altLevel());
        assertEquals("Alt 락 배지", "Alt🔒", bridge.lastModifierBadge());
        typeKeys(router, bridge, 1200, KEYCODE_Q, KEYCODE_W, KEYCODE_E, KEYCODE_R);
        assertEquals("Alt 락 연속 숫자", "0123", bridge.text());
        assertEquals("Alt 락 유지", ModifierState.Level.LOCKED, router.modifiers().altLevel());
        tap(router, bridge, KEYCODE_ALT_LEFT, 1400);
        assertEquals("Alt 락 해제", ModifierState.Level.OFF, router.modifiers().altLevel());
    }

    private static void testCtrlFnShortcutsAndCursorMove() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, ImeConfig.defaults());
        long t = 100;
        for (int code : EDIT_KEYS) {
            assertTrue("Ctrl 단축키 소비", down(router, bridge, code, 0, META_CTRL_MASK, 0, t));
            up(router, bridge, code, 0, META_CTRL_MASK, t + 10);
            t += 30;
        }
        assertEquals("Ctrl+C/V/X/A/Z 액션", EDIT_ACTIONS, bridge.editActions());

        bridge.reset();
        router = new KeyRouter(null, new ImeConfig.Builder().toggleKey(ImeConfig.ToggleKey.FN_KEY).build());
        down(router, bridge, KEYCODE_FUNCTION, SCANCODE_FUNC3, 0, 0, 500);
        for (int code : EDIT_KEYS) assertTrue("Fn 편집 소비", tap(router, bridge, code, t += 30));
        int[] nav = {KEYCODE_I, KEYCODE_J, KEYCODE_K, KEYCODE_L};
        for (int code : nav) assertTrue("Fn 커서 이동 소비", tap(router, bridge, code, t += 30));
        down(router, bridge, KEYCODE_SHIFT_LEFT, 0, 0, 0, t += 30);
        for (int code : nav) assertTrue("Fn+Shift 선택 소비", tap(router, bridge, code, t += 30));
        up(router, bridge, KEYCODE_SHIFT_LEFT, 0, 0, t += 20);
        up(router, bridge, KEYCODE_FUNCTION, SCANCODE_FUNC3, 0, t += 20);
        assertTrue("Fn 홀드 조합 후 언어 유지", router.isKoMode());
        assertEquals("Fn+C/V/X/A/Z 액션", EDIT_ACTIONS, bridge.editActions());
        assertEquals("Fn+I/J/K/L 및 Shift 선택",
                Arrays.asList(mv(DIR_UP, false), mv(DIR_LEFT, false), mv(DIR_DOWN, false), mv(DIR_RIGHT, false),
                        mv(DIR_UP, true), mv(DIR_LEFT, true), mv(DIR_DOWN, true), mv(DIR_RIGHT, true)),
                bridge.cursorMoves());
    }

    private static void testSpaceDoubleTapPeriod() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, new ImeConfig.Builder().spaceDoublePeriod(true).build());
        typeKeys(router, bridge, 100, KEYCODE_G, KEYCODE_K, KEYCODE_S, KEYCODE_R, KEYCODE_M, KEYCODE_F);
        tap(router, bridge, KEYCODE_SPACE, 500); tap(router, bridge, KEYCODE_SPACE, 900);
        assertEquals("450ms 이내 마침표 치환", "한글. ", bridge.text());
        typeKeys(router, bridge, 1000, KEYCODE_R, KEYCODE_K);
        tap(router, bridge, KEYCODE_SPACE, 1200); tap(router, bridge, KEYCODE_SPACE, 1651);
        assertEquals("450ms 초과 일반 공백", "한글. 가  ", bridge.text());
        router.updateConfig(ImeConfig.defaults(), bridge);
        reset(router, bridge);
        typeKeys(router, bridge, 2000, KEYCODE_R, KEYCODE_K);
        tap(router, bridge, KEYCODE_SPACE, 2100); tap(router, bridge, KEYCODE_SPACE, 2200);
        assertEquals("옵션 비활성 시 미치환", "가  ", bridge.text());
    }

    private static void testCandidateSelectionAndLearning() {
        verifyCandidateCommit("Tab 1순위", ImeConfig.defaults(), KO_WORDS[0],
                (r, b) -> tap(r, b, KEYCODE_TAB, 300));
        int[] werKeys = {KEYCODE_W, KEYCODE_E, KEYCODE_R}, digitKeys = {KEYCODE_1, KEYCODE_2, KEYCODE_3};
        ImeConfig altWerCfg = new ImeConfig.Builder().altWerCandidateSelect(true).build();
        for (int i = 0; i < 3; i++) {
            final int wer = werKeys[i], digit = digitKeys[i];
            verifyCandidateCommit("Fn+WER " + (i + 1) + "순위", ImeConfig.defaults(), KO_WORDS[i],
                    (r, b) -> holdTap(r, b, KEYCODE_FUNCTION, SCANCODE_FUNC3, wer, 300));
            verifyCandidateCommit("Alt+123 " + (i + 1) + "순위", ImeConfig.defaults(), KO_WORDS[i],
                    (r, b) -> holdTap(r, b, KEYCODE_ALT_LEFT, 0, digit, 300));
            verifyCandidateCommit("Alt+WER " + (i + 1) + "순위", altWerCfg, KO_WORDS[i],
                    (r, b) -> stickyTap(r, b, KEYCODE_ALT_LEFT, wer, 300));
        }
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(engineWithKo(KO_WORDS), ImeConfig.defaults());
        typeKeys(router, bridge, 100, KEYCODE_R, KEYCODE_K, KEYCODE_A);
        holdTap(router, bridge, KEYCODE_ALT_LEFT, 0, KEYCODE_W, 300);
        assertEquals("altWerCandidateSelect 비활성 Alt+W 숫자", "감1", bridge.text());
        verifyCandidateCommit("하단 바 터치 selectCandidate(0)", ImeConfig.defaults(), KO_WORDS[0],
                (r, b) -> r.selectCandidate(0, b));
    }

    private static void testSymShortToggleAndLongVoice() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, ImeConfig.defaults());
        assertTrue("Sym 짧게 소비", tapScan(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 100));
        assertEquals("Sym 짧게 패널 열림", PanelType.SYMBOL, bridge.openPanel());
        assertEquals("Sym 짧게 음성 미실행", 0, bridge.voiceLaunchCount());
        tapScan(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 200);
        assertEquals("Sym 재탭 패널 닫힘", PanelType.NONE, bridge.openPanel());

        down(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 0, 0, 300);
        down(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 0, 1, 700);
        down(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 0, 2, 800);
        up(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 0, 850);
        assertEquals("Sym repeat 음성 실행", 1, bridge.voiceLaunchCount());
        assertEquals("Sym repeat 패널 미열림", PanelType.NONE, bridge.openPanel());

        tapScan(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 900);
        assertEquals("길게 누름 전 패널 열림", PanelType.SYMBOL, bridge.openPanel());
        down(router, bridge, 0, SCANCODE_AGUI_SYM, 0, 0, 1000);
        assertTrue("Sym onKeyLongPress 반환", router.onKeyLongPress(0, SCANCODE_AGUI_SYM, bridge));
        up(router, bridge, 0, SCANCODE_AGUI_SYM, 0, 1300);
        assertEquals("Sym onKeyLongPress 음성 누적", 2, bridge.voiceLaunchCount());
        assertEquals("Sym onKeyLongPress 패널 닫힘", PanelType.NONE, bridge.openPanel());
    }

    private interface CandidateAction { boolean run(KeyRouter router, MockInputBridge bridge); }

    private static void verifyCandidateCommit(String label, ImeConfig cfg, String word, CandidateAction action) {
        SuggestionEngine engine = engineWithKo(KO_WORDS);
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(engine, cfg);
        typeKeys(router, bridge, 100, KEYCODE_R, KEYCODE_K, KEYCODE_A);
        assertEquals(label + " 후보 3개", 3, bridge.lastCandidates().size());
        assertTrue(label + " 선택 소비", action.run(router, bridge));
        assertEquals(label + " 공백 없이 치환", word, bridge.text());
        assertEquals(label + " 사용자 사전 학습", 1, engine.userDictionary().frequencyOf(word));
        assertTrue(label + " 후보 초기화", bridge.lastCandidates().isEmpty());
    }

    private static SuggestionEngine engineWithKo(String... words) {
        BuiltInDictionary builtIn = new BuiltInDictionary();
        builtIn.loadKoFromLines(Arrays.asList(words));
        return new SuggestionEngine(builtIn, new UserDictionary(), new ShortcutDictionary());
    }

    private static void reset(KeyRouter r, MockInputBridge b) { b.reset(); r.onStartInput(b); }
    private static MockInputBridge.CursorMove mv(int dir, boolean sel) { return new MockInputBridge.CursorMove(dir, sel); }
    private static boolean down(KeyRouter r, MockInputBridge b, int c, int s, int m, int rep, long t) { return r.onKeyDown(KeyInput.down(c, s, m, rep, t), b); }
    private static boolean up(KeyRouter r, MockInputBridge b, int c, int s, int m, long t) { return r.onKeyUp(KeyInput.up(c, s, m, t), b); }
    private static boolean tap(KeyRouter r, MockInputBridge b, int c, long t) { return tapScan(r, b, c, 0, t); }
    private static boolean tapScan(KeyRouter r, MockInputBridge b, int c, int s, long t) { boolean ok = down(r, b, c, s, 0, 0, t); up(r, b, c, s, 0, t + 10); return ok; }
    private static boolean holdTap(KeyRouter r, MockInputBridge b, int mod, int scan, int key, long t) { down(r, b, mod, scan, 0, 0, t); boolean ok = tap(r, b, key, t + 20); up(r, b, mod, scan, 0, t + 60); return ok; }
    private static boolean stickyTap(KeyRouter r, MockInputBridge b, int mod, int key, long t) { tap(r, b, mod, t); return tap(r, b, key, t + 40); }
    private static void typeKeys(KeyRouter r, MockInputBridge b, long start, int... codes) { for (int i = 0; i < codes.length; i++) tap(r, b, codes[i], start + i * 20L); }
}
