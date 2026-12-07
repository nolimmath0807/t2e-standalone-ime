// KeyRouter v1.1 신규 기능인 자동 영문, Ctrl+Space 전환, 토스트, Esc, 모디파이어 해제를 검증하는 단위 테스트
package kr.t2e.koreanime;

import static kr.t2e.koreanime.TestAssert.*;
import static kr.t2e.koreanime.input.InputBridge.*;
import static kr.t2e.koreanime.input.T2eKeyMap.*;

import java.util.Arrays;
import java.util.Collections;
import kr.t2e.koreanime.dict.*;
import kr.t2e.koreanime.input.*;
import kr.t2e.koreanime.settings.ImeConfig;

/** KeyRouter v1.1에서 추가된 5가지 핵심 동작을 MockInputBridge로 검증하는 테스트 스위트다. */
public final class KeyRouterV11Test {

    private static final String[] KO_WORDS = {"감사합니다", "감사해요", "감사드립니다", "한글", "한국", "한강"};
    private static final String[] EN_WORDS = {"rkmail", "rknet", "rktest"};

    private KeyRouterV11Test() {}

    public static void main(String[] args) {
        TestAssert.requireAssertionsEnabled();
        TestAssert.resetCount();
        testAutoEnglishOnEmailUrlAndManualOverride();
        testCtrlSpaceToggleAndFnSpaceCandidatePriority();
        testShowLangToastOption();
        testEscapeClosesComposingAndPanels();
        testClearModifiersResetsStickyAndLocked();
        TestAssert.printSummary("KeyRouterV11Test");
    }

    private static void testAutoEnglishOnEmailUrlAndManualOverride() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(createEngine(), ImeConfig.defaults());
        bridge.setAutoEnglishField(true);
        router.onStartInput(bridge);

        assertFalse("이메일·URL란 자동 영문 모드", router.isEffectiveKoMode(bridge));
        assertFalse("이메일·URL란 배지 영문", bridge.lastKoMode());
        typeKeys(router, bridge, 100, KEYCODE_R, KEYCODE_K);
        assertEquals("이메일·URL란 영문 입력", "rk", bridge.text());
        assertEquals("이메일·URL란 조합 없음", "", bridge.composingText());
        assertEquals("이메일·URL란 영문 추천단어 개수", 3, bridge.lastCandidates().size());
        assertEquals("이메일·URL란 영문 추천 1순위", "rkmail", bridge.lastCandidates().get(0).commitText());

        // 같은 입력란에서 수동 전환하면 한글 검색 오버라이드가 동작한다.
        router.toggleLanguage(bridge);
        assertTrue("오버라이드 한글 모드", router.isEffectiveKoMode(bridge));
        assertTrue("오버라이드 배지 한글", bridge.lastKoMode());
        assertEquals("오버라이드 한글 토스트", Collections.singletonList("한글"), bridge.toasts());
        typeKeys(router, bridge, 200, KEYCODE_R, KEYCODE_K);
        assertEquals("오버라이드 한글 입력", "rk가", bridge.text());
        assertEquals("오버라이드 한글 조합 중", "가", bridge.composingText());

        // 한 번 더 수동 전환하면 영문 모드로 복귀한다.
        router.toggleLanguage(bridge);
        assertFalse("재전환 영문 복귀", router.isEffectiveKoMode(bridge));
        assertFalse("재전환 배지 영문", bridge.lastKoMode());
        assertEquals("재전환 EN 토스트", Arrays.asList("한글", "EN"), bridge.toasts());
        typeKeys(router, bridge, 300, KEYCODE_R, KEYCODE_K);
        assertEquals("영문 복귀 후 입력", "rk가rk", bridge.text());

        // 한글 오버라이드 상태에서 onStartInput 재진입 시 자동 영문으로 초기화된다.
        router.toggleLanguage(bridge);
        assertTrue("재진입 전 한글 오버라이드 상태", router.isEffectiveKoMode(bridge));
        bridge.reset(); bridge.setAutoEnglishField(true); router.onStartInput(bridge);
        assertTrue("재진입 후 내부 koMode 유지", router.isKoMode());
        assertFalse("재진입 시 오버라이드 초기화로 자동 영문", router.isEffectiveKoMode(bridge));
        assertFalse("재진입 배지 영문", bridge.lastKoMode());
        typeKeys(router, bridge, 400, KEYCODE_R, KEYCODE_K);
        assertEquals("재진입 후 영문 입력", "rk", bridge.text());

        // autoEnglishOnEmailUrl(false) 설정이면 이메일·URL란에서도 한글로 시작한다.
        bridge.reset(); bridge.setAutoEnglishField(true);
        KeyRouter disabledRouter = new KeyRouter(
                createEngine(), new ImeConfig.Builder().autoEnglishOnEmailUrl(false).build());
        disabledRouter.onStartInput(bridge);
        assertTrue("옵션 비활성 시 한글 시작", disabledRouter.isEffectiveKoMode(bridge));
        assertTrue("옵션 비활성 시 배지 한글", bridge.lastKoMode());
        typeKeys(disabledRouter, bridge, 500, KEYCODE_R, KEYCODE_K);
        assertEquals("옵션 비활성 시 한글 입력", "가", bridge.text());

        // 비밀번호란은 수동 전환을 반복해도 항상 강제 영문을 유지한다.
        bridge.reset(); bridge.setPasswordField(true); bridge.setAutoEnglishField(true);
        KeyRouter pwRouter = new KeyRouter(createEngine(), ImeConfig.defaults());
        pwRouter.onStartInput(bridge);
        assertFalse("비밀번호란 초기 강제 영문", pwRouter.isEffectiveKoMode(bridge));
        pwRouter.toggleLanguage(bridge);
        assertFalse("비밀번호란 1차 전환 후 영문 유지", pwRouter.isEffectiveKoMode(bridge));
        assertFalse("비밀번호란 1차 전환 배지 영문", bridge.lastKoMode());
        pwRouter.toggleLanguage(bridge);
        assertFalse("비밀번호란 2차 전환 후 영문 유지", pwRouter.isEffectiveKoMode(bridge));
        assertFalse("비밀번호란 2차 전환 배지 영문", bridge.lastKoMode());
        typeKeys(pwRouter, bridge, 600, KEYCODE_R, KEYCODE_K);
        assertEquals("비밀번호란 영문 입력 유지", "rk", bridge.text());
        assertTrue("비밀번호란 추천 후보 미표시", bridge.lastCandidates().isEmpty());
    }

    private static void testCtrlSpaceToggleAndFnSpaceCandidatePriority() {
        MockInputBridge bridge = new MockInputBridge();
        ImeConfig ctrlCfg = new ImeConfig.Builder().toggleKey(ImeConfig.ToggleKey.CTRL_SPACE).build();
        KeyRouter router = new KeyRouter(createEngine(), ctrlCfg);
        router.onStartInput(bridge);

        assertTrue("CTRL_SPACE 초기 한글 모드", router.isKoMode());
        assertTrue("하드웨어 Ctrl+Space down 소비", down(router, bridge, KEYCODE_SPACE, 0, META_CTRL_MASK, 0, 100));
        assertTrue("하드웨어 Ctrl+Space repeat 소비", down(router, bridge, KEYCODE_SPACE, 0, META_CTRL_MASK, 1, 130));
        assertTrue("하드웨어 Ctrl+Space up 소비", up(router, bridge, KEYCODE_SPACE, 0, META_CTRL_MASK, 160));
        assertFalse("하드웨어 Ctrl+Space 영문 전환", router.isKoMode());
        assertEquals("하드웨어 Ctrl+Space 공백 미입력", "", bridge.text());
        assertEquals("하드웨어 Ctrl+Space EN 토스트", Collections.singletonList("EN"), bridge.toasts());

        assertTrue("하드웨어 Ctrl+Space 복귀 down 소비", down(router, bridge, KEYCODE_SPACE, 0, META_CTRL_MASK, 0, 200));
        assertTrue("하드웨어 Ctrl+Space 복귀 up 소비", up(router, bridge, KEYCODE_SPACE, 0, META_CTRL_MASK, 230));
        assertTrue("하드웨어 Ctrl+Space 한글 복귀", router.isKoMode());
        assertEquals("하드웨어 Ctrl+Space 복귀 공백 미입력", "", bridge.text());
        assertEquals("하드웨어 Ctrl+Space 복귀 토스트", Arrays.asList("EN", "한글"), bridge.toasts());

        // 후보가 없을 때 Fn+Space는 한영 전환으로 동작한다.
        reset(router, bridge);
        assertTrue("후보 없음 확인", bridge.lastCandidates().isEmpty());
        assertTrue("후보 없음 Fn+Space 소비", holdFnSpace(router, bridge, 300));
        assertFalse("후보 없음 Fn+Space 영문 전환", router.isKoMode());
        assertEquals("후보 없음 Fn+Space 공백 미입력", "", bridge.text());
        assertEquals("후보 없음 Fn+Space EN 토스트", Collections.singletonList("EN"), bridge.toasts());
        assertTrue("후보 없음 Fn+Space 재전환 소비", holdFnSpace(router, bridge, 400));
        assertTrue("후보 없음 Fn+Space 한글 복귀", router.isKoMode());

        // 후보가 표시 중일 때 Fn+Space는 한영 전환 대신 1순위 후보를 우선 확정한다.
        reset(router, bridge);
        typeKeys(router, bridge, 500, KEYCODE_R, KEYCODE_K, KEYCODE_A);
        assertEquals("후보 표시 3개 확인", 3, bridge.lastCandidates().size());
        assertEquals("1순위 후보 확인", "감사합니다", bridge.lastCandidates().get(0).commitText());
        assertTrue("후보 표시 중 Fn+Space 소비", holdFnSpace(router, bridge, 600));
        assertTrue("후보 표시 중 Fn+Space 한글 모드 유지", router.isKoMode());
        assertEquals("후보 표시 중 Fn+Space 1순위 확정", "감사합니다", bridge.text());
        assertTrue("후보 확정 후 후보 초기화", bridge.lastCandidates().isEmpty());
        assertTrue("후보 확정 시 언어 토스트 미출력", bridge.toasts().isEmpty());

        // 후보가 표시 중이어도 하드웨어 Ctrl+Space는 한영 전환이 동작한다.
        reset(router, bridge);
        typeKeys(router, bridge, 700, KEYCODE_R, KEYCODE_K, KEYCODE_A);
        assertEquals("하드웨어 Ctrl+Space 전 후보 3개", 3, bridge.lastCandidates().size());
        assertTrue("후보 중 하드웨어 Ctrl+Space down 소비", down(router, bridge, KEYCODE_SPACE, 0, META_CTRL_MASK, 0, 800));
        assertTrue("후보 중 하드웨어 Ctrl+Space up 소비", up(router, bridge, KEYCODE_SPACE, 0, META_CTRL_MASK, 820));
        assertFalse("후보 중 하드웨어 Ctrl+Space 영문 전환", router.isKoMode());
        assertEquals("후보 중 하드웨어 Ctrl+Space 기존 조합 확정", "감", bridge.text());
        assertEquals("후보 중 하드웨어 Ctrl+Space 조합 종료", "", bridge.composingText());
        assertTrue("후보 중 하드웨어 Ctrl+Space 후보 초기화", bridge.lastCandidates().isEmpty());
        assertEquals("후보 중 하드웨어 Ctrl+Space EN 토스트", Collections.singletonList("EN"), bridge.toasts());
    }

    private static void testShowLangToastOption() {
        MockInputBridge bridge = new MockInputBridge();
        assertTrue("showLangToast 기본값은 true", ImeConfig.defaults().showLangToast());
        KeyRouter router = new KeyRouter(null, ImeConfig.defaults());
        router.onStartInput(bridge);
        router.toggleLanguage(bridge);
        assertFalse("기본 토스트 ON 영문 전환", router.isKoMode());
        assertFalse("기본 토스트 ON 영문 배지", bridge.lastKoMode());
        assertEquals("기본 토스트 ON EN 출력", Collections.singletonList("EN"), bridge.toasts());
        router.toggleLanguage(bridge);
        assertTrue("기본 토스트 ON 한글 복귀", router.isKoMode());
        assertTrue("기본 토스트 ON 한글 배지", bridge.lastKoMode());
        assertEquals("기본 토스트 ON 한글 출력", Arrays.asList("EN", "한글"), bridge.toasts());

        // showLangToast(false)에서는 모드 전환과 배지 갱신만 수행하고 토스트를 출력하지 않는다.
        bridge.reset();
        KeyRouter silentRouter = new KeyRouter(null, new ImeConfig.Builder().showLangToast(false).build());
        silentRouter.onStartInput(bridge);
        silentRouter.toggleLanguage(bridge);
        assertFalse("토스트 OFF 영문 전환", silentRouter.isKoMode());
        assertFalse("토스트 OFF 영문 배지", bridge.lastKoMode());
        assertTrue("토스트 OFF 1차 토스트 비어 있음", bridge.toasts().isEmpty());
        silentRouter.toggleLanguage(bridge);
        assertTrue("토스트 OFF 한글 전환", silentRouter.isKoMode());
        assertTrue("토스트 OFF 한글 배지", bridge.lastKoMode());
        assertTrue("토스트 OFF 2차 토스트 비어 있음", bridge.toasts().isEmpty());
    }

    private static void testEscapeClosesComposingAndPanels() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(createEngine(), ImeConfig.defaults());
        router.onStartInput(bridge);

        // 한글 조합 중 Esc는 조합 종료와 후보 초기화를 수행하고 버퍼를 유지한다.
        typeKeys(router, bridge, 100, KEYCODE_G, KEYCODE_K, KEYCODE_S);
        assertEquals("Esc 전 한글 조합", "한", bridge.composingText());
        assertFalse("Esc 전 추천 후보 존재", bridge.lastCandidates().isEmpty());
        assertTrue("조합 중 Esc 소비", tap(router, bridge, KEYCODE_ESCAPE, 200));
        assertEquals("조합 중 Esc 조합 종료", "", bridge.composingText());
        assertFalse("조합 중 Esc 조합 스팬 비활성", bridge.hasComposing());
        assertTrue("조합 중 Esc 후보 초기화", bridge.lastCandidates().isEmpty());
        assertEquals("조합 중 Esc 버퍼 유지", "한", bridge.text());

        // 패널이 열려 있고 조합이 없는 상태에서 Esc는 패널을 닫는다.
        assertTrue("Sym 키 패널 열기", tapScan(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 300));
        assertTrue("패널 열림 상태", bridge.isPanelOpen());
        assertEquals("기호 패널 열림", PanelType.SYMBOL, bridge.openPanel());
        assertTrue("패널 열림 Esc 소비", tap(router, bridge, KEYCODE_ESCAPE, 400));
        assertFalse("패널 닫힘 상태", bridge.isPanelOpen());
        assertEquals("패널 NONE 복귀", PanelType.NONE, bridge.openPanel());

        // 조합도 없고 패널도 닫힌 상태에서는 Esc를 소비하지 않고 앱으로 통과시킨다.
        assertFalse("유휴 상태 Esc 미소비", tap(router, bridge, KEYCODE_ESCAPE, 500));
    }

    private static void testClearModifiersResetsStickyAndLocked() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, ImeConfig.defaults());
        router.onStartInput(bridge);

        tap(router, bridge, KEYCODE_SHIFT_LEFT, 100);
        assertEquals("Shift ONESHOT 설정", ModifierState.Level.ONESHOT, router.modifiers().shiftLevel());
        assertEquals("Shift ONESHOT 배지", "⇧", bridge.lastModifierBadge());
        router.clearModifiers(bridge);
        assertModifiersCleared("Shift ONESHOT 해제", router, bridge);

        tap(router, bridge, KEYCODE_SHIFT_LEFT, 200); tap(router, bridge, KEYCODE_SHIFT_LEFT, 300);
        assertEquals("Shift LOCKED 설정", ModifierState.Level.LOCKED, router.modifiers().shiftLevel());
        assertEquals("Shift LOCKED 배지", "⇧🔒", bridge.lastModifierBadge());
        router.clearModifiers(bridge);
        assertModifiersCleared("Shift LOCKED 해제", router, bridge);

        tap(router, bridge, KEYCODE_ALT_LEFT, 500);
        assertEquals("Alt ONESHOT 설정", ModifierState.Level.ONESHOT, router.modifiers().altLevel());
        assertEquals("Alt ONESHOT 배지", "Alt", bridge.lastModifierBadge());
        router.clearModifiers(bridge);
        assertModifiersCleared("Alt ONESHOT 해제", router, bridge);

        tap(router, bridge, KEYCODE_ALT_LEFT, 600); tap(router, bridge, KEYCODE_ALT_LEFT, 700);
        assertEquals("Alt LOCKED 설정", ModifierState.Level.LOCKED, router.modifiers().altLevel());
        assertEquals("Alt LOCKED 배지", "Alt🔒", bridge.lastModifierBadge());
        router.clearModifiers(bridge);
        assertModifiersCleared("Alt LOCKED 해제", router, bridge);

        tap(router, bridge, KEYCODE_Q, 800);
        assertEquals("모디파이어 해제 후 일반 한글 입력", "ㅂ", bridge.text());
    }

    private static void assertModifiersCleared(String label, KeyRouter router, MockInputBridge bridge) {
        assertEquals(label + " Shift OFF", ModifierState.Level.OFF, router.modifiers().shiftLevel());
        assertEquals(label + " Alt OFF", ModifierState.Level.OFF, router.modifiers().altLevel());
        assertEquals(label + " 배지 초기화", "", bridge.lastModifierBadge());
    }

    private static SuggestionEngine createEngine() {
        BuiltInDictionary builtIn = new BuiltInDictionary();
        builtIn.loadKoFromLines(Arrays.asList(KO_WORDS));
        builtIn.loadEnFromLines(Arrays.asList(EN_WORDS));
        return new SuggestionEngine(builtIn, new UserDictionary(), new ShortcutDictionary());
    }

    private static boolean holdFnSpace(KeyRouter router, MockInputBridge bridge, long t) {
        down(router, bridge, KEYCODE_FUNCTION, SCANCODE_FUNC3, 0, 0, t);
        boolean ok = down(router, bridge, KEYCODE_SPACE, 0, 0, 0, t + 20);
        up(router, bridge, KEYCODE_SPACE, 0, 0, t + 40);
        up(router, bridge, KEYCODE_FUNCTION, SCANCODE_FUNC3, 0, t + 60);
        return ok;
    }

    private static void reset(KeyRouter r, MockInputBridge b) { b.reset(); r.onStartInput(b); }
    private static boolean down(KeyRouter r, MockInputBridge b, int c, int s, int m, int rep, long t) { return r.onKeyDown(KeyInput.down(c, s, m, rep, t), b); }
    private static boolean up(KeyRouter r, MockInputBridge b, int c, int s, int m, long t) { return r.onKeyUp(KeyInput.up(c, s, m, t), b); }
    private static boolean tap(KeyRouter r, MockInputBridge b, int c, long t) { return tapScan(r, b, c, 0, t); }
    private static boolean tapScan(KeyRouter r, MockInputBridge b, int c, int s, long t) { boolean ok = down(r, b, c, s, 0, 0, t); up(r, b, c, s, 0, t + 10); return ok; }
    private static void typeKeys(KeyRouter r, MockInputBridge b, long start, int... codes) { for (int i = 0; i < codes.length; i++) tap(r, b, codes[i], start + i * 20L); }
}
