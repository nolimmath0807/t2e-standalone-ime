// 스테일 세션 비삼킴·중간 단절 복구·패시브 필터 및 무-IPC Niagara 전환을 검증하는 단위 테스트
package kr.t2e.koreanime;

import static kr.t2e.koreanime.TestAssert.*;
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

/** Android 16 스테일 세션 방어, 중간 단절 복구, 패시브 필터 및 무-IPC Niagara 핸드오프를 검증하는 테스트 스위트다. */
public final class SessionResilienceTest {

    private static final String[] KO_WORDS = {"감사합니다", "감사해요", "감사드립니다"};

    private SessionResilienceTest() {}

    public static void main(String[] args) {
        TestAssert.requireAssertionsEnabled();
        TestAssert.resetCount();
        testStaleSessionNeverSwallowsKeysAndRecovers();
        testMidSessionStaleTransitionAbortsComposingWithoutSwallowing();
        testPassiveFilterSkipsBlockingCandidateIpc();
        testNiagaraStartAndInvalidateHandoffWithZeroBlockingIpc();
        TestAssert.printSummary("SessionResilienceTest");
    }

    private static void testStaleSessionNeverSwallowsKeysAndRecovers() {
        MockInputBridge bridge = new MockInputBridge();
        ImeConfig fnConfig = new ImeConfig.Builder().toggleKey(ImeConfig.ToggleKey.FN_KEY).build();
        KeyRouter router = new KeyRouter(engineWithKo(KO_WORDS), fnConfig);
        router.onStartInput(bridge);
        bridge.resetCounts();

        // 연결은 유지되지만 세션이 비응답(Session id mismatch)인 상태를 모사한다.
        bridge.setSessionResponsive(false);
        assertTrue("스테일 세션 연결 상태 유지", bridge.hasConnection());
        assertFalse("스테일 세션 비응답 확인", bridge.isSessionResponsive());

        int[][] keys = {
            {KEYCODE_D, 0},
            {KEYCODE_K, 0},
            {KEYCODE_S, 0},
            {KEYCODE_SPACE, 0},
            {KEYCODE_DEL, 0},
            {KEYCODE_ENTER, 0},
            {KEYCODE_SHIFT_LEFT, 0},
            {KEYCODE_ALT_LEFT, 0},
            {KEYCODE_FUNCTION, SCANCODE_FUNC3},
            {KEYCODE_SYM, SCANCODE_AGUI_SYM}
        };

        long t = 100L;
        for (int[] pair : keys) {
            int code = pair[0];
            int scan = pair[1];
            assertFalse("스테일 세션 down 비삼킴 " + code, down(router, bridge, code, scan, 0, 0, t));
            t += 40L;
        }
        assertFalse("스테일 세션 문자 롱프레스 비삼킴", router.onKeyLongPress(KEYCODE_D, 0, bridge));
        assertFalse("스테일 세션 Sym 롱프레스 비삼킴",
                router.onKeyLongPress(KEYCODE_SYM, SCANCODE_AGUI_SYM, bridge));

        // 스테일 세션 입력 통과 후 쓰기 호출·버퍼·모디파이어가 전혀 오염되지 않아야 한다.
        assertEquals("스테일 세션 setComposing 호출 0회", 0, bridge.setComposingCount());
        assertEquals("스테일 세션 commit 호출 0회", 0, bridge.commitCount());
        assertEquals("스테일 세션 텍스트 버퍼 비어 있음", "", bridge.text());
        assertEquals("스테일 세션 조합 버퍼 비어 있음", "", bridge.composingText());
        assertFalse("스테일 세션 Shift held 미오염", router.modifiers().isShiftHeld());
        assertFalse("스테일 세션 Alt held 미오염", router.modifiers().isAltHeld());
        assertFalse("스테일 세션 Fn held 미오염", router.modifiers().isFnHeld());
        assertEquals("스테일 세션 Shift OFF 유지", ModifierState.Level.OFF, router.modifiers().shiftLevel());
        assertEquals("스테일 세션 Alt OFF 유지", ModifierState.Level.OFF, router.modifiers().altLevel());
        assertEquals("스테일 세션 모디파이어 배지 공백", "", router.modifiers().formatBadge());
        assertEquals("스테일 세션 브리지 배지 공백", "", bridge.lastModifierBadge());
        assertFalse("스테일 세션 기호 패널 미열림", bridge.isPanelOpen());
        assertTrue("스테일 세션 한글 모드 유지", router.isKoMode());
        assertTrue("스테일 세션 토스트 미출력", bridge.toasts().isEmpty());
        assertEquals("스테일 세션 음성 입력 미실행", 0, bridge.voiceLaunchCount());

        // 세션이 응답 가능 상태로 복구되면 직후 R, K 입력으로 한글 "가"가 정상 조합된다.
        bridge.setSessionResponsive(true);
        up(router, bridge, KEYCODE_SYM, SCANCODE_AGUI_SYM, 0, t);
        assertFalse("세션 복구 후 잔여 Sym 패널 미열림", bridge.isPanelOpen());
        typeKeys(router, bridge, t + 40L, KEYCODE_R, KEYCODE_K);
        assertEquals("세션 복구 후 한글 가 입력", "가", bridge.text());
        assertEquals("세션 복구 후 한글 가 조합 중", "가", bridge.composingText());
    }

    private static void testMidSessionStaleTransitionAbortsComposingWithoutSwallowing() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, ImeConfig.defaults());
        router.onStartInput(bridge);

        // 정상 세션에서 "가" 조합 중 상태를 만든 뒤 중간에 세션 단절이 발생한 상황을 모사한다.
        typeKeys(router, bridge, 100L, KEYCODE_R, KEYCODE_K);
        assertEquals("중간 단절 전 한글 가 입력", "가", bridge.text());
        assertEquals("중간 단절 전 한글 가 조합 중", "가", bridge.composingText());

        bridge.resetCounts();
        bridge.setSessionResponsive(false);
        assertFalse("중간 단절 직후 ㄴ 입력 비삼킴", down(router, bridge, KEYCODE_S, 0, 0, 0, 200L));
        assertEquals("중간 단절 시 setComposing 호출 0회", 0, bridge.setComposingCount());
        assertEquals("중간 단절 시 commit 호출 0회", 0, bridge.commitCount());
        assertEquals("중간 단절 시 기존 버퍼 유지", "가", bridge.text());
        assertFalse("중간 단절 후 롱프레스 비삼킴", router.onKeyLongPress(KEYCODE_K, 0, bridge));

        // onStartInput 없이 복구되더라도 오토마타가 이미 정리되어 이전 "가" 잔여 없이 "나"가 조합된다.
        bridge.setSessionResponsive(true);
        bridge.reset();
        typeKeys(router, bridge, 260L, KEYCODE_S, KEYCODE_K);
        assertEquals("단절 복구 후 이전 잔여 없이 나 입력", "나", bridge.text());
        assertEquals("단절 복구 후 나 조합 중", "나", bridge.composingText());
    }

    private static void testPassiveFilterSkipsBlockingCandidateIpc() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(engineWithKo(KO_WORDS), ImeConfig.defaults());
        router.onStartInput(bridge);

        // 패시브 필터 입력란이나 바 비표시 상태에서는 추천단어 조회 블로킹 IPC를 생략한다.
        bridge.setRefreshCandidatesEnabled(false);
        bridge.resetCounts();
        assertTrue("패시브 필터 ㅇ 입력 소비", tap(router, bridge, KEYCODE_D, 100L));
        assertEquals("패시브 필터 ㅇ 버퍼 반영", "ㅇ", bridge.text());
        assertEquals("패시브 필터 ㅇ 조합 중", "ㅇ", bridge.composingText());
        assertEquals("패시브 필터 블로킹 IPC 0회", 0, bridge.textBeforeCursorCalls());
        assertTrue("패시브 필터 브리지 후보 비어 있음", bridge.lastCandidates().isEmpty());
        assertFalse("패시브 필터 후보 세션 비활성", router.candidateSession().hasCandidates());

        // 후보 갱신이 활성화된 일반 입력란에서는 "감" 입력 시 사전 후보가 정상 표시된다.
        bridge.reset();
        bridge.setRefreshCandidatesEnabled(true);
        router.onStartInput(bridge);
        typeKeys(router, bridge, 200L, KEYCODE_R, KEYCODE_K, KEYCODE_A);
        assertEquals("일반 입력란 한글 감 입력", "감", bridge.text());
        assertFalse("일반 입력란 브리지 후보 비어 있지 않음", bridge.lastCandidates().isEmpty());
        assertEquals("일반 입력란 추천 후보 3건 표시", 3, bridge.lastCandidates().size());
        assertEquals("일반 입력란 첫 후보 일치", "감사합니다", bridge.lastCandidates().get(0).commitText());
        assertTrue("일반 입력란 후보 세션 활성", router.candidateSession().hasCandidates());
        assertTrue("일반 입력란 후보 조회 IPC 수행 확인", bridge.textBeforeCursorCalls() > 0);
    }

    private static void testNiagaraStartAndInvalidateHandoffWithZeroBlockingIpc() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(engineWithKo(KO_WORDS), ImeConfig.defaults());
        bridge.setRefreshCandidatesEnabled(false);
        router.onStartInput(bridge);
        bridge.resetCounts();

        // 홈(0x800b1) 패시브 필터 입력란에서 ㅇ을 블로킹 IPC 없이 입력하고 입력 세션을 마친다.
        assertTrue("홈 입력란 ㅇ 입력 소비", tap(router, bridge, KEYCODE_D, 1000L));
        assertEquals("홈 입력란 ㅇ 조합 중", "ㅇ", bridge.composingText());
        assertEquals("홈 입력란 블로킹 IPC 0회", 0, bridge.textBeforeCursorCalls());
        router.onFinishInput(bridge, 1020L);

        // 검색창 1차 startInput(restarting=false)에서는 초기 텍스트가 비어 있어 무-IPC로 복원을 보류한다.
        bridge.reset();
        bridge.setInitialTextOverride("");
        bridge.setRefreshCandidatesEnabled(false);
        router.onStartInput(bridge, 1025L);
        assertEquals("검색창 1차 startInput 블로킹 IPC 0회", 0, bridge.textBeforeCursorCalls());
        assertEquals("검색창 1차 startInput 조합 빈 상태 유지", "", bridge.composingText());
        assertEquals("검색창 1차 startInput reassert 미호출", 0, bridge.reassertCount());

        // 검색창 2차 invalidateInput(restarting=true)에서 초기 텍스트 "ㅇ"만으로 무-IPC 복원에 성공한다.
        bridge.commitText("ㅇ");
        bridge.setInitialTextOverride("ㅇ");
        bridge.resetCounts();
        router.onStartInput(bridge, 1030L);
        assertEquals("검색창 2차 invalidateInput 블로킹 IPC 0회", 0, bridge.textBeforeCursorCalls());
        assertEquals("검색창 2차 invalidateInput reassert 1회 호출", 1, bridge.reassertCount());
        assertEquals("검색창 2차 invalidateInput ㅇ 조합 복원", "ㅇ", bridge.composingText());

        // 복원된 ㅇ 뒤에 ㅏ, ㄴ, ㄴ을 이어 입력하면 "안ㄴ"이 되고 ㄴ이 조합 중으로 남는다.
        typeKeys(router, bridge, 1060L, KEYCODE_K, KEYCODE_S, KEYCODE_S);
        assertEquals("Niagara 이어받기 후속 입력 결과 안ㄴ", "안ㄴ", bridge.text());
        assertEquals("Niagara 이어받기 후속 조합 중 ㄴ", "ㄴ", bridge.composingText());
    }

    private static SuggestionEngine engineWithKo(String... words) {
        BuiltInDictionary builtIn = new BuiltInDictionary();
        builtIn.loadKoFromLines(Arrays.asList(words));
        return new SuggestionEngine(builtIn, new UserDictionary(), new ShortcutDictionary());
    }

    private static boolean down(KeyRouter r, MockInputBridge b, int c, int s, int m, int rep, long t) {
        return r.onKeyDown(KeyInput.down(c, s, m, rep, t), b);
    }

    private static boolean up(KeyRouter r, MockInputBridge b, int c, int s, int m, long t) {
        return r.onKeyUp(KeyInput.up(c, s, m, t), b);
    }

    private static boolean tap(KeyRouter r, MockInputBridge b, int c, long t) {
        boolean ok = down(r, b, c, 0, 0, 0, t);
        up(r, b, c, 0, 0, t + 10L);
        return ok;
    }

    private static void typeKeys(KeyRouter r, MockInputBridge b, long start, int... codes) {
        for (int i = 0; i < codes.length; i++) {
            tap(r, b, codes[i], start + i * 20L);
        }
    }
}
