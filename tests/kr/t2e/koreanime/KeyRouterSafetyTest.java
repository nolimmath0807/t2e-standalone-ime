// KeyRouter의 입력 종료·키 취소·쓰기 실패·미연결·포커스 전환 안전 동작을 검증하는 단위 테스트
package kr.t2e.koreanime;

import static kr.t2e.koreanime.TestAssert.*;
import static kr.t2e.koreanime.input.InputBridge.*;
import static kr.t2e.koreanime.input.T2eKeyMap.*;

import java.util.Arrays;
import kr.t2e.koreanime.dict.BuiltInDictionary;
import kr.t2e.koreanime.dict.ShortcutDictionary;
import kr.t2e.koreanime.dict.SuggestionEngine;
import kr.t2e.koreanime.dict.UserDictionary;
import kr.t2e.koreanime.input.KeyInput;
import kr.t2e.koreanime.input.KeyRouter;
import kr.t2e.koreanime.input.ModifierState;
import kr.t2e.koreanime.settings.ImeConfig;

/** KeyRouter의 키 삼킴 방지·모디파이어 고착 해제·포커스 전환 안전 동작 5종을 검증하는 테스트 스위트다. */
public final class KeyRouterSafetyTest {

    private static final String[] KO_WORDS = {"감사합니다", "감사해요", "감사드립니다"};

    private KeyRouterSafetyTest() {}

    public static void main(String[] args) {
        TestAssert.requireAssertionsEnabled();
        TestAssert.resetCount();
        testOnFinishInputClearsStuckStates();
        testOnKeyCanceledClearsWithoutSideEffects();
        testWriteFailureDoesNotSwallowKey();
        testDisconnectedBridgePassesAllKeysThrough();
        testFirstJamoHandoffAcrossFocusTransfer();
        TestAssert.printSummary("KeyRouterSafetyTest");
    }

    private static void testOnFinishInputClearsStuckStates() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(engineWithKo(KO_WORDS), ImeConfig.defaults());
        router.onStartInput(bridge);

        // Fn down 이후 ACTION_UP이 유실된 고착 상태를 onFinishInput으로 해제한다.
        assertTrue("Fn down 소비", down(router, bridge, KEYCODE_FUNCTION, SCANCODE_FUNC3, 0, 0, 100));
        assertTrue("Fn 고착 확인", router.modifiers().isFnHeld());
        assertEquals("Fn 고착 배지", "Fn", bridge.lastModifierBadge());
        router.onFinishInput(bridge);
        assertFalse("onFinishInput 후 Fn 해제", router.modifiers().isFnHeld());
        assertEquals("onFinishInput 후 Fn 배지 초기화", "", bridge.lastModifierBadge());
        typeKeys(router, bridge, 200, KEYCODE_R, KEYCODE_K);
        assertEquals("Fn 해제 후 한글 가 입력", "가", bridge.text());
        assertEquals("Fn 해제 후 한글 가 조합 중", "가", bridge.composingText());
        assertTrue("Fn 해제 후 스페이스 소비", tap(router, bridge, KEYCODE_SPACE, 260));
        assertEquals("Fn 해제 후 스페이스 입력", "가 ", bridge.text());
        assertEquals("스페이스 후 조합 종료", "", bridge.composingText());

        // Alt LOCKED, Sym held, 한글 조합 중, 추천 후보 활성 상태를 한꺼번에 초기화한다.
        reset(router, bridge);
        typeKeys(router, bridge, 300, KEYCODE_R, KEYCODE_K, KEYCODE_A);
        assertEquals("종료 전 한글 감 조합 중", "감", bridge.composingText());
        assertEquals("종료 전 추천 후보 3개 활성", 3, bridge.lastCandidates().size());
        assertTrue("종료 전 후보 세션 활성", router.candidateSession().hasCandidates());
        tap(router, bridge, KEYCODE_ALT_LEFT, 400);
        tap(router, bridge, KEYCODE_ALT_LEFT, 500);
        assertEquals("종료 전 Alt LOCKED", ModifierState.Level.LOCKED, router.modifiers().altLevel());
        assertEquals("종료 전 Alt LOCKED 배지", "Alt🔒", bridge.lastModifierBadge());
        assertTrue("종료 전 Sym down", down(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 0, 0, 540));

        router.onFinishInput(bridge);
        assertEquals("onFinishInput 후 Alt OFF", ModifierState.Level.OFF, router.modifiers().altLevel());
        assertFalse("onFinishInput 후 Alt held 해제", router.modifiers().isAltHeld());
        assertEquals("onFinishInput 후 배지 초기화", "", bridge.lastModifierBadge());
        assertFalse("onFinishInput 후 후보 세션 초기화", router.candidateSession().hasCandidates());
        assertTrue("onFinishInput 후 브리지 후보 초기화", bridge.lastCandidates().isEmpty());
        up(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 0, 580);
        assertFalse("onFinishInput 후 Sym up 패널 미열림", bridge.isPanelOpen());

        // 오토마타와 Alt LOCKED가 초기화되어 이전 음절에 이어붙지 않고 일반 한글이 입력된다.
        bridge.appCommitsComposing();
        tap(router, bridge, KEYCODE_K, 620);
        assertEquals("오토마타 초기화 후 새 조합", "감ㅏ", bridge.text());
        tap(router, bridge, KEYCODE_Q, 660);
        assertEquals("Alt LOCKED 초기화 후 한글 ㅂ 입력", "감ㅏㅂ", bridge.text());

        // Shift LOCKED 상태도 onFinishInput 호출 시 즉시 해제된다.
        reset(router, bridge);
        tap(router, bridge, KEYCODE_SHIFT_LEFT, 700);
        tap(router, bridge, KEYCODE_SHIFT_LEFT, 800);
        assertEquals("종료 전 Shift LOCKED", ModifierState.Level.LOCKED, router.modifiers().shiftLevel());
        assertEquals("종료 전 Shift LOCKED 배지", "⇧🔒", bridge.lastModifierBadge());
        router.onFinishInput(bridge);
        assertEquals("onFinishInput 후 Shift OFF", ModifierState.Level.OFF, router.modifiers().shiftLevel());
        assertFalse("onFinishInput 후 Shift held 해제", router.modifiers().isShiftHeld());
        assertEquals("onFinishInput 후 Shift 배지 초기화", "", bridge.lastModifierBadge());
        tap(router, bridge, KEYCODE_R, 900);
        assertEquals("Shift LOCKED 초기화 후 일반 ㄱ 입력", "ㄱ", bridge.text());
    }

    private static void testOnKeyCanceledClearsWithoutSideEffects() {
        MockInputBridge bridge = new MockInputBridge();
        ImeConfig fnConfig = new ImeConfig.Builder().toggleKey(ImeConfig.ToggleKey.FN_KEY).build();
        KeyRouter router = new KeyRouter(null, fnConfig);
        router.onStartInput(bridge);

        // FN_KEY 설정에서 Fn 취소 시 fnHeld만 해제되고 한영 전환과 토스트는 발생하지 않는다.
        assertTrue("Fn down 소비", down(router, bridge, KEYCODE_FUNCTION, SCANCODE_FUNC3, 0, 0, 100));
        assertTrue("Fn down 직후 fnHeld", router.modifiers().isFnHeld());
        router.onKeyCanceled(KEYCODE_FUNCTION, SCANCODE_FUNC3, bridge);
        assertFalse("Fn 취소 후 fnHeld 해제", router.modifiers().isFnHeld());
        assertEquals("Fn 취소 후 배지 초기화", "", bridge.lastModifierBadge());
        assertTrue("Fn 취소 후 한글 모드 유지", router.isKoMode());
        assertTrue("Fn 취소 후 토스트 미출력", bridge.toasts().isEmpty());
        up(router, bridge, KEYCODE_FUNCTION, SCANCODE_FUNC3, 0, 140);
        assertTrue("Fn 취소 후 뒤늦은 up 전환 없음", router.isKoMode());
        assertTrue("Fn 취소 후 뒤늦은 up 토스트 없음", bridge.toasts().isEmpty());
        typeKeys(router, bridge, 200, KEYCODE_R, KEYCODE_K);
        assertEquals("Fn 취소 후 일반 한글 입력", "가", bridge.text());

        // Sym 취소 시 기호 패널이 열리지 않고 뒤늦은 up에도 닫힘을 유지한다.
        reset(router, bridge);
        assertTrue("Sym down 소비", down(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 0, 0, 300));
        router.onKeyCanceled(KEYCODE_SYM, SCANCODE_AGUI_SYM, bridge);
        assertFalse("Sym 취소 직후 패널 닫힘", bridge.isPanelOpen());
        up(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 0, 340);
        assertFalse("Sym 취소 후 up 패널 닫힘 유지", bridge.isPanelOpen());
        assertEquals("Sym 취소 후 패널 NONE", PanelType.NONE, bridge.openPanel());

        // Alt와 Shift 취소 시 모디파이어와 배지가 해제되고 ONESHOT으로 승격되지 않는다.
        assertTrue("Alt down 소비", down(router, bridge, KEYCODE_ALT_LEFT, 0, 0, 0, 400));
        assertTrue("Alt down 직후 held", router.modifiers().isAltHeld());
        assertEquals("Alt down 배지", "Alt", bridge.lastModifierBadge());
        router.onKeyCanceled(KEYCODE_ALT_LEFT, 0, bridge);
        assertFalse("Alt 취소 후 held 해제", router.modifiers().isAltHeld());
        assertEquals("Alt 취소 후 OFF", ModifierState.Level.OFF, router.modifiers().altLevel());
        assertEquals("Alt 취소 후 배지 초기화", "", bridge.lastModifierBadge());
        up(router, bridge, KEYCODE_ALT_LEFT, 0, 0, 440);
        assertEquals("Alt 취소 후 뒤늦은 up OFF 유지", ModifierState.Level.OFF, router.modifiers().altLevel());
        tap(router, bridge, KEYCODE_Q, 480);
        assertEquals("Alt 취소 후 일반 ㅂ 입력", "ㅂ", bridge.text());

        assertTrue("Shift down 소비", down(router, bridge, KEYCODE_SHIFT_LEFT, 0, 0, 0, 520));
        assertTrue("Shift down 직후 held", router.modifiers().isShiftHeld());
        assertEquals("Shift down 배지", "⇧", bridge.lastModifierBadge());
        router.onKeyCanceled(KEYCODE_SHIFT_LEFT, 0, bridge);
        assertFalse("Shift 취소 후 held 해제", router.modifiers().isShiftHeld());
        assertEquals("Shift 취소 후 OFF", ModifierState.Level.OFF, router.modifiers().shiftLevel());
        assertEquals("Shift 취소 후 배지 초기화", "", bridge.lastModifierBadge());
        up(router, bridge, KEYCODE_SHIFT_LEFT, 0, 0, 560);
        assertEquals("Shift 취소 후 뒤늦은 up OFF 유지", ModifierState.Level.OFF, router.modifiers().shiftLevel());
        tap(router, bridge, KEYCODE_R, 600);
        assertEquals("Shift 취소 후 일반 ㄱ 입력", "ㅂㄱ", bridge.text());

        // heldKeyCode가 설정된 문자 취소 후에는 onKeyLongPress가 승격하지 않고 false를 반환한다.
        reset(router, bridge);
        assertTrue("문자 ㄱ down 소비", down(router, bridge, KEYCODE_R, 0, 0, 0, 700));
        assertEquals("문자 ㄱ 조합 중", "ㄱ", bridge.composingText());
        router.onKeyCanceled(KEYCODE_R, 0, bridge);
        assertFalse("문자 취소 후 onKeyLongPress false", router.onKeyLongPress(KEYCODE_R, 0, bridge));
        assertEquals("문자 취소 후 쌍자음 미승격", "ㄱ", bridge.composingText());
    }

    private static void testWriteFailureDoesNotSwallowKey() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, ImeConfig.defaults());
        router.onStartInput(bridge);

        // 한글 모드에서 쓰기 실패 시 키를 삼키지 않고 오토마타를 직전 상태로 롤백한다.
        typeKeys(router, bridge, 100, KEYCODE_R, KEYCODE_K);
        assertEquals("쓰기 실패 전 가 조합", "가", bridge.text());
        bridge.setFailNextWrite(true);
        assertFalse("한글 조합 중 쓰기 실패 비삼킴", down(router, bridge, KEYCODE_S, 0, 0, 0, 160));
        assertEquals("한글 조합 중 쓰기 실패 버퍼 유지", "가", bridge.text());
        assertTrue("한글 롤백 후 ㄹ 소비", tap(router, bridge, KEYCODE_F, 200));
        assertEquals("한글 롤백 후 갈 조합", "갈", bridge.text());

        reset(router, bridge);
        bridge.setFailNextWrite(true);
        assertFalse("한글 첫 글자 쓰기 실패 비삼킴", down(router, bridge, KEYCODE_R, 0, 0, 0, 260));
        assertEquals("한글 첫 글자 쓰기 실패 버퍼 빈 상태", "", bridge.text());
        assertFalse("쓰기 실패 후 heldKeyCode 정리", router.onKeyLongPress(KEYCODE_R, 0, bridge));
        assertTrue("빈 상태 롤백 후 ㅏ 소비", tap(router, bridge, KEYCODE_K, 300));
        assertEquals("빈 상태 롤백 후 ㅏ 단독 입력", "ㅏ", bridge.text());

        // 영문 모드에서 쓰기 실패 시 onKeyDown이 false를 반환하고 버퍼를 유지한다.
        reset(router, bridge);
        router.toggleLanguage(bridge);
        assertFalse("영문 모드 전환 확인", router.isKoMode());
        bridge.setFailNextWrite(true);
        assertFalse("영문 쓰기 실패 비삼킴", down(router, bridge, KEYCODE_A, 0, 0, 0, 360));
        assertEquals("영문 쓰기 실패 버퍼 유지", "", bridge.text());
        assertTrue("영문 복구 후 a 소비", tap(router, bridge, KEYCODE_A, 400));
        assertEquals("영문 복구 후 a 입력", "a", bridge.text());

        // Alt+알파벳(Alt+W)에서 쓰기 실패 시 onKeyDown이 false를 반환한다.
        reset(router, bridge);
        tap(router, bridge, KEYCODE_ALT_LEFT, 460);
        assertEquals("Alt+W 전 Alt ONESHOT", ModifierState.Level.ONESHOT, router.modifiers().altLevel());
        bridge.setFailNextWrite(true);
        assertFalse("Alt+W 쓰기 실패 비삼킴", down(router, bridge, KEYCODE_W, 0, 0, 0, 500));
        assertEquals("Alt+W 쓰기 실패 버퍼 유지", "", bridge.text());
        assertTrue("Alt+W 복구 후 정상 입력 소비", tap(router, bridge, KEYCODE_W, 540));
        assertEquals("Alt+W 복구 후 숫자 1 입력", "1", bridge.text());

        // Space에서 쓰기 실패 시 onKeyDown이 false를 반환한다.
        reset(router, bridge);
        bridge.setFailNextWrite(true);
        assertFalse("Space 쓰기 실패 비삼킴", down(router, bridge, KEYCODE_SPACE, 0, 0, 0, 600));
        assertEquals("Space 쓰기 실패 버퍼 유지", "", bridge.text());
        assertTrue("Space 복구 후 정상 입력 소비", tap(router, bridge, KEYCODE_SPACE, 640));
        assertEquals("Space 복구 후 공백 입력", " ", bridge.text());
    }

    private static void testDisconnectedBridgePassesAllKeysThrough() {
        MockInputBridge bridge = new MockInputBridge();
        ImeConfig fnConfig = new ImeConfig.Builder().toggleKey(ImeConfig.ToggleKey.FN_KEY).build();
        KeyRouter router = new KeyRouter(null, fnConfig);
        router.onStartInput(bridge);
        bridge.setConnected(false);

        int[][] keys = {{KEYCODE_A, 0}, {KEYCODE_R, 0}, {KEYCODE_SPACE, 0}, {KEYCODE_SHIFT_LEFT, 0},
            {KEYCODE_ALT_LEFT, 0}, {KEYCODE_FUNCTION, SCANCODE_FUNC3}, {KEYCODE_SYM, SCANCODE_AGUI_SYM}, {KEYCODE_DEL, 0}};

        long t = 100;
        for (int[] pair : keys) {
            int code = pair[0], scan = pair[1];
            assertFalse("미연결 down 통과 " + code, down(router, bridge, code, scan, 0, 0, t));
            assertFalse("미연결 longPress 통과 " + code, router.onKeyLongPress(code, scan, bridge));
            assertFalse("미연결 up 통과 " + code, up(router, bridge, code, scan, 0, t + 20));
            t += 50;
        }

        // 미연결 입력 통과 후 모디파이어, 언어 모드, 패널, 버퍼가 전혀 오염되지 않아야 한다.
        assertFalse("미연결 Shift held 미오염", router.modifiers().isShiftHeld());
        assertFalse("미연결 Alt held 미오염", router.modifiers().isAltHeld());
        assertFalse("미연결 Fn held 미오염", router.modifiers().isFnHeld());
        assertEquals("미연결 Shift OFF 유지", ModifierState.Level.OFF, router.modifiers().shiftLevel());
        assertEquals("미연결 Alt OFF 유지", ModifierState.Level.OFF, router.modifiers().altLevel());
        assertEquals("미연결 모디파이어 배지 공백", "", router.modifiers().formatBadge());
        assertEquals("미연결 브리지 배지 공백", "", bridge.lastModifierBadge());
        assertTrue("미연결 한글 모드 유지", router.isKoMode());
        assertTrue("미연결 토스트 없음", bridge.toasts().isEmpty());
        assertFalse("미연결 기호 패널 미열림", bridge.isPanelOpen());
        assertEquals("미연결 음성 입력 미실행", 0, bridge.voiceLaunchCount());
        assertEquals("미연결 버퍼 비어 있음", "", bridge.text());

        // 연결 복구 후에도 이전 Sym 잔여 상태가 없으며 일반 한글 입력이 정상 동작한다.
        bridge.setConnected(true);
        up(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 0, t);
        assertFalse("연결 복구 후 잔여 Sym 패널 미열림", bridge.isPanelOpen());
        typeKeys(router, bridge, t + 40, KEYCODE_R, KEYCODE_K);
        assertEquals("연결 복구 후 한글 가 입력", "가", bridge.text());
    }

    private static void testFirstJamoHandoffAcrossFocusTransfer() {
        MockInputBridge b = new MockInputBridge();
        KeyRouter r = new KeyRouter(null, ImeConfig.defaults()); r.onStartInput(b);
        // 1) Niagara 홈→중간 0x0→검색창 전환에서 첫 자소 ㅇ 조합을 이어받는다.
        tap(r, b, KEYCODE_D, 1000L); r.onFinishInput(b, 1029L);
        b.setConnected(false); r.onStartInput(b, 1030L); r.onFinishInput(b, 1032L);
        b.reset(); b.commitText("ㅇ"); r.onStartInput(b, 1035L);
        assertEquals("포커스 전환 직후 ㅇ 조합 복원", "ㅇ", b.composingText());
        typeKeys(r, b, 1060L, KEYCODE_K, KEYCODE_S, KEYCODE_S);
        assertEquals("포커스 전환 이어받기 결과 안ㄴ", "안ㄴ", b.text());
        assertEquals("포커스 전환 이어받기 조합 중 ㄴ", "ㄴ", b.composingText());
        // 2) 빈 검색창에 뒤늦게 ㅇ이 채워지는 비동기 전환에서도 조합을 이어받는다.
        reset(r, b); tap(r, b, KEYCODE_D, 2000L); r.onFinishInput(b, 2020L);
        b.reset(); r.onStartInput(b, 2030L); b.commitText("ㅇ"); r.onSelectionChanged(b); tap(r, b, KEYCODE_K, 2060L);
        assertEquals("비동기 채움 이어받기 결과 아", "아", b.text());
        // 3) 기존 문장(하ㅇ)이 있는 입력창에서는 오탐 합성을 차단한다.
        reset(r, b); tap(r, b, KEYCODE_D, 3000L); r.onFinishInput(b, 3020L);
        b.reset(); b.commitText("하ㅇ"); r.onStartInput(b, 3030L); tap(r, b, KEYCODE_K, 3050L);
        assertEquals("기존 문장 오탐 차단 하ㅇㅏ", "하ㅇㅏ", b.text());
        // 4) 600ms 만료와 1인자 onFinishInput 교차 앱 종료 시 이어받기를 차단한다.
        reset(r, b); tap(r, b, KEYCODE_D, 4000L); r.onFinishInput(b, 4020L);
        b.reset(); b.commitText("ㅇ"); r.onStartInput(b, 4700L); tap(r, b, KEYCODE_K, 4720L);
        assertEquals("600ms 만료 차단 ㅇㅏ", "ㅇㅏ", b.text());
        reset(r, b); tap(r, b, KEYCODE_D, 5000L); r.onFinishInput(b);
        b.reset(); b.commitText("ㅇ"); r.onStartInput(b, 5020L); tap(r, b, KEYCODE_K, 5040L);
        assertEquals("1인자 onFinishInput 차단 ㅇㅏ", "ㅇㅏ", b.text());
        // 5) 선택 영역 활성으로 reassertComposingRegion이 실패하면 중복 입력을 방지한다.
        reset(r, b); tap(r, b, KEYCODE_D, 6000L); r.onFinishInput(b, 6020L);
        b.reset(); b.commitText("ㅇ"); b.setSelectionActive(true); r.onStartInput(b, 6030L); tap(r, b, KEYCODE_K, 6050L);
        assertEquals("선택 영역 활성 중복 방지 ㅇㅏ", "ㅇㅏ", b.text());
    }

    private static SuggestionEngine engineWithKo(String... words) {
        BuiltInDictionary builtIn = new BuiltInDictionary();
        builtIn.loadKoFromLines(Arrays.asList(words));
        return new SuggestionEngine(builtIn, new UserDictionary(), new ShortcutDictionary());
    }

    private static void reset(KeyRouter r, MockInputBridge b) { b.reset(); r.onStartInput(b); }
    private static boolean down(KeyRouter r, MockInputBridge b, int c, int s, int m, int rep, long t) { return r.onKeyDown(KeyInput.down(c, s, m, rep, t), b); }
    private static boolean up(KeyRouter r, MockInputBridge b, int c, int s, int m, long t) { return r.onKeyUp(KeyInput.up(c, s, m, t), b); }
    private static boolean tap(KeyRouter r, MockInputBridge b, int c, long t) { return tapScan(r, b, c, 0, t); }
    private static boolean tapScan(KeyRouter r, MockInputBridge b, int c, int s, long t) { boolean ok = down(r, b, c, s, 0, 0, t); up(r, b, c, s, 0, t + 10); return ok; }
    private static void typeKeys(KeyRouter r, MockInputBridge b, long start, int... codes) { for (int i = 0; i < codes.length; i++) tap(r, b, codes[i], start + i * 20L); }
}
