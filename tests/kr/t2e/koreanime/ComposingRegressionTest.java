// 앱의 조합 임의 확정 복구, 빈 조합 스팬 제거, 미호출 보장 및 경계 조건을 검증하는 회귀 단위 테스트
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
import kr.t2e.koreanime.settings.ImeConfig;

/** 앱의 조합 스팬 임의 확정 회귀 6종과 reassertComposingRegion 경계 조건을 검증하는 테스트 스위트다. */
public final class ComposingRegressionTest {

    private ComposingRegressionTest() {}

    public static void main(String[] args) {
        TestAssert.requireAssertionsEnabled();
        TestAssert.resetCount();
        testAppCommitsFirstComposing();
        testAppCommitsBeforeJongseongSplit();
        testBackspaceAfterAppCommitAndEmptyCommit();
        testLongPressPromotionAfterAppCommitAndExternalMove();
        testNoReassertOnSelectionOrNonComposingPaths();
        testReassertBoundaryGuards();
        TestAssert.printSummary("ComposingRegressionTest");
    }

    private static void testAppCommitsFirstComposing() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, ImeConfig.defaults());

        // 첫 자모 입력 직후 앱이 조합 스팬을 제거해도 다음 키에서 중복 글자 없이 조합이 이어져야 한다.
        tap(router, bridge, KEYCODE_D, 100);
        assertEquals("첫 자모 입력", "ㅇ", bridge.text());
        assertTrue("첫 자모 조합 활성", bridge.hasComposing());
        bridge.appCommitsComposing();
        assertFalse("앱 임의 확정 후 조합 스팬 제거", bridge.hasComposing());

        typeKeys(router, bridge, 140, KEYCODE_N, KEYCODE_F, KEYCODE_L, KEYCODE_R, KEYCODE_K);
        assertEquals("임의 확정 복구 후 우리가 완성", "우리가", bridge.text());
        assertEquals("마지막 음절 조합 유지", "가", bridge.composingText());
        assertTrue("reassert 호출 발생", bridge.reassertCount() > 0);

        // 극단 케이스로 매 키 입력 직후 조합 스팬이 매번 제거되어도 최종 단어가 완성되어야 한다.
        reset(router, bridge);
        int[] keys = {KEYCODE_D, KEYCODE_N, KEYCODE_F, KEYCODE_L, KEYCODE_R, KEYCODE_K};
        long t = 300;
        for (int code : keys) {
            tap(router, bridge, code, t);
            bridge.appCommitsComposing();
            assertFalse("매 키 확정 후 조합 스팬 제거", bridge.hasComposing());
            t += 30;
        }
        assertEquals("매 키 임의 확정에도 우리가 완성", "우리가", bridge.text());
        assertEquals("매 키 확정 시 reassert 횟수", keys.length - 1, bridge.reassertCount());
    }

    private static void testAppCommitsBeforeJongseongSplit() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, ImeConfig.defaults());

        // 홑받침(각) 상태에서 조합이 풀린 뒤 모음 입력 시 종성이 다음 초성으로 정상 분리되어야 한다.
        typeKeys(router, bridge, 100, KEYCODE_R, KEYCODE_K, KEYCODE_R);
        assertEquals("홑받침 조합 각", "각", bridge.text());
        bridge.appCommitsComposing();
        assertFalse("각 확정 후 조합 없음", bridge.hasComposing());
        bridge.resetCounts();

        tap(router, bridge, KEYCODE_K, 200);
        assertEquals("홑받침 분리 결과 가가", "가가", bridge.text());
        assertEquals("홑받침 분리 조합 글자 가", "가", bridge.composingText());
        assertEquals("홑받침 분리 시 reassert 1회", 1, bridge.reassertCount());

        // 겹받침(닭) 상태에서 조합이 풀린 뒤 모음 입력 시 둘째 자모만 다음 초성으로 분리되어야 한다.
        reset(router, bridge);
        typeKeys(router, bridge, 300, KEYCODE_E, KEYCODE_K, KEYCODE_F, KEYCODE_R);
        assertEquals("겹받침 조합 닭", "닭", bridge.text());
        bridge.appCommitsComposing();
        assertFalse("닭 확정 후 조합 없음", bridge.hasComposing());
        bridge.resetCounts();

        tap(router, bridge, KEYCODE_J, 420);
        assertEquals("겹받침 분리 결과 달거", "달거", bridge.text());
        assertEquals("겹받침 분리 조합 글자 거", "거", bridge.composingText());
        assertEquals("겹받침 분리 시 reassert 1회", 1, bridge.reassertCount());
    }

    private static void testBackspaceAfterAppCommitAndEmptyCommit() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, ImeConfig.defaults());

        // 단일 자모 확정 후 DEL 입력은 reassert 뒤 commitText("") 경로로 빈 조합 스팬을 남기지 않는다.
        tap(router, bridge, KEYCODE_D, 100);
        bridge.appCommitsComposing();
        assertFalse("단일 자모 확정 후 조합 없음", bridge.hasComposing());
        bridge.resetCounts();

        assertTrue("단일 자모 DEL 소비", tap(router, bridge, KEYCODE_DEL, 140));
        assertEquals("단일 자모 DEL 후 빈 버퍼", "", bridge.text());
        assertFalse("단일 자모 DEL 후 조합 없음", bridge.hasComposing());
        assertEquals("단일 자모 DEL reassert 1회", 1, bridge.reassertCount());
        assertEquals("빈 조합 commitText 경로 1회", 1, bridge.commitCount());
        assertEquals("빈 조합 setComposing 미호출", 0, bridge.setComposingCount());

        // 음절(각) 확정 후 DEL 3회 연속으로 획 단위 삭제되고 4번째 DEL은 소비하지 않는다.
        reset(router, bridge);
        typeKeys(router, bridge, 300, KEYCODE_R, KEYCODE_K, KEYCODE_R);
        assertEquals("각 조합 완료", "각", bridge.text());
        bridge.appCommitsComposing();

        String[] steps = {"가", "ㄱ", ""};
        for (int i = 0; i < steps.length; i++) {
            assertTrue("각 DEL 소비 " + (i + 1), tap(router, bridge, KEYCODE_DEL, 400 + i * 30L));
            assertEquals("각 DEL 결과 " + (i + 1), steps[i], bridge.text());
        }
        assertFalse("마지막 DEL 후 조합 없음", bridge.hasComposing());
        assertFalse("4번째 DEL 미소비", tap(router, bridge, KEYCODE_DEL, 520));
        assertEquals("4번째 DEL 후 빈 버퍼 유지", "", bridge.text());
    }

    private static void testLongPressPromotionAfterAppCommitAndExternalMove() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(null, ImeConfig.defaults());

        // onKeyLongPress 경로에서 앱이 조합을 풀어도 중복 문자 없이 ㄲ으로 승격되어야 한다.
        down(router, bridge, KEYCODE_R, 0, 0, 0, 100);
        bridge.appCommitsComposing();
        assertFalse("ㄱ 확정 후 조합 없음", bridge.hasComposing());
        assertTrue("onKeyLongPress ㄲ 승격 성공", router.onKeyLongPress(KEYCODE_R, 0, bridge));
        assertEquals("onKeyLongPress 결과 ㄲ", "ㄲ", bridge.text());
        assertEquals("onKeyLongPress 조합 ㄲ", "ㄲ", bridge.composingText());
        assertTrue("onKeyLongPress reassert 호출", bridge.reassertCount() >= 1);
        up(router, bridge, KEYCODE_R, 0, 0, 450);
        tap(router, bridge, KEYCODE_K, 500);
        assertEquals("승격 후 모음 결합 까", "까", bridge.text());
        assertEquals("까 조합 유지", "까", bridge.composingText());

        // repeat == 1 승격 후 이어지는 repeat == 2에서는 reassert가 다시 호출되지 않아야 한다.
        reset(router, bridge);
        down(router, bridge, KEYCODE_T, 0, 0, 0, 600);
        bridge.appCommitsComposing();
        assertTrue("repeat=1 소비", down(router, bridge, KEYCODE_T, 0, 0, 1, 950));
        assertEquals("repeat=1 ㅆ 승격", "ㅆ", bridge.text());
        assertEquals("repeat=1 조합 ㅆ", "ㅆ", bridge.composingText());
        assertTrue("repeat=1 reassert 호출", bridge.reassertCount() >= 1);
        bridge.resetCounts();
        assertTrue("repeat=2 소비", down(router, bridge, KEYCODE_T, 0, 0, 2, 1000));
        assertEquals("repeat=2 승격 완료 상태 reassert 미호출", 0, bridge.reassertCount());
        assertEquals("repeat=2 버퍼 ㅆ 유지", "ㅆ", bridge.text());
        up(router, bridge, KEYCODE_T, 0, 0, 1050);

        // 외부 커서 이동 후에는 onKeyLongPress와 repeat == 1 모두 승격을 차단하고 조합을 종료해야 한다.
        reset(router, bridge);
        typeKeys(router, bridge, 1200, KEYCODE_R, KEYCODE_K);
        down(router, bridge, KEYCODE_R, 0, 0, 0, 1260);
        assertEquals("외부 이동 전 각 조합", "각", bridge.text());
        bridge.moveCursorExternally(0);
        bridge.resetCounts();
        assertFalse("외부 이동 후 onKeyLongPress 차단", router.onKeyLongPress(KEYCODE_R, 0, bridge));
        assertEquals("외부 이동 onKeyLongPress 버퍼 유지", "각", bridge.text());
        assertFalse("외부 이동 onKeyLongPress 조합 종료", bridge.hasComposing());
        assertEquals("외부 이동 onKeyLongPress reassert 미호출", 0, bridge.reassertCount());
        up(router, bridge, KEYCODE_R, 0, 0, 1600);

        reset(router, bridge);
        typeKeys(router, bridge, 1800, KEYCODE_R, KEYCODE_K);
        down(router, bridge, KEYCODE_R, 0, 0, 0, 1860);
        assertEquals("repeat 외부 이동 전 각 조합", "각", bridge.text());
        bridge.moveCursorExternally(0);
        bridge.resetCounts();
        down(router, bridge, KEYCODE_R, 0, 0, 1, 2200);
        assertEquals("외부 이동 후 repeat=1 승격 차단", "각", bridge.text());
        assertFalse("외부 이동 repeat=1 조합 종료", bridge.hasComposing());
        assertEquals("외부 이동 repeat=1 reassert 미호출", 0, bridge.reassertCount());
        up(router, bridge, KEYCODE_R, 0, 0, 2250);
    }

    private static void testNoReassertOnSelectionOrNonComposingPaths() {
        MockInputBridge bridge = new MockInputBridge();
        KeyRouter router = new KeyRouter(engineWithKo("감사합니다"), ImeConfig.defaults());

        typeKeys(router, bridge, 100, KEYCODE_R, KEYCODE_K, KEYCODE_A);
        assertEquals("감 조합 완료", "감", bridge.text());
        bridge.resetCounts();

        router.onSelectionChanged(bridge);
        assertEquals("onSelectionChanged reassert 미호출", 0, bridge.reassertCount());

        bridge.appCommitsComposing();
        router.onSelectionChanged(bridge);
        assertEquals("앱 확정 직후 onSelectionChanged reassert 미호출", 0, bridge.reassertCount());
        assertEquals("앱 확정 직후 onSelectionChanged 버퍼 유지", "감", bridge.text());

        tap(router, bridge, KEYCODE_SPACE, 200);
        assertEquals("Space 입력 reassert 미호출", 0, bridge.reassertCount());
        assertEquals("Space 입력 결과", "감 ", bridge.text());

        reset(router, bridge);
        typeKeys(router, bridge, 300, KEYCODE_R, KEYCODE_K);
        bridge.resetCounts();
        assertFalse("Enter 미소비", tap(router, bridge, KEYCODE_ENTER, 360));
        assertEquals("Enter 입력 reassert 미호출", 0, bridge.reassertCount());
        assertFalse("Enter 후 조합 종료", bridge.hasComposing());

        reset(router, bridge);
        typeKeys(router, bridge, 450, KEYCODE_R, KEYCODE_K, KEYCODE_A);
        bridge.resetCounts();
        holdTap(router, bridge, KEYCODE_ALT_LEFT, 0, KEYCODE_W, 530);
        assertEquals("Alt+W 입력 reassert 미호출", 0, bridge.reassertCount());
        assertEquals("Alt+W 입력 결과", "감1", bridge.text());

        reset(router, bridge);
        typeKeys(router, bridge, 650, KEYCODE_R, KEYCODE_K, KEYCODE_A);
        bridge.resetCounts();
        assertTrue("후보 0 선택 성공", router.selectCandidate(0, bridge));
        assertEquals("후보 선택 reassert 미호출", 0, bridge.reassertCount());
        assertEquals("후보 선택 결과", "감사합니다", bridge.text());

        reset(router, bridge);
        router.toggleLanguage(bridge);
        assertFalse("영문 모드 전환 확인", router.isKoMode());
        bridge.resetCounts();
        typeKeys(router, bridge, 800, KEYCODE_A, KEYCODE_B, KEYCODE_C);
        assertEquals("영문 입력 reassert 미호출", 0, bridge.reassertCount());
        assertEquals("영문 입력 결과", "abc", bridge.text());
    }

    private static void testReassertBoundaryGuards() {
        MockInputBridge bridge = new MockInputBridge();
        bridge.commitText("가");
        assertEquals("초기 버퍼 가", "가", bridge.text());
        assertEquals("초기 커서 1", 1, bridge.cursor());
        assertFalse("초기 조합 스팬 없음", bridge.hasComposing());

        bridge.setSelectionActive(true);
        assertFalse("선택 영역 활성 시 reassert 거부", bridge.reassertComposingRegion(1));
        assertFalse("선택 영역 활성 시 조합 스팬 없음", bridge.hasComposing());
        assertEquals("선택 영역 활성 시 버퍼 불변", "가", bridge.text());
        bridge.setSelectionActive(false);

        assertFalse("cursor(1) < length(2) 거부", bridge.reassertComposingRegion(2));
        assertFalse("1 < 2 거부 후 조합 스팬 없음", bridge.hasComposing());
        bridge.moveCursorExternally(0);
        assertEquals("외부 커서 0 확인", 0, bridge.cursor());
        assertFalse("cursor(0) < length(1) 거부", bridge.reassertComposingRegion(1));
        assertFalse("0 < 1 거부 후 조합 스팬 없음", bridge.hasComposing());

        bridge.moveCursorExternally(1);
        assertFalse("length 0 거부", bridge.reassertComposingRegion(0));
        assertFalse("length -1 거부", bridge.reassertComposingRegion(-1));
        assertFalse("비양수 length 거부 후 조합 스팬 없음", bridge.hasComposing());

        bridge.setConnected(false);
        assertFalse("미연결 시 reassert 거부", bridge.reassertComposingRegion(1));
        assertFalse("미연결 시 조합 스팬 없음", bridge.hasComposing());
        assertEquals("미연결 시 버퍼 불변", "가", bridge.text());

        bridge.setConnected(true);
        assertTrue("정상 조건 reassert 성공", bridge.reassertComposingRegion(1));
        assertTrue("정상 조건 조합 스팬 활성", bridge.hasComposing());
        assertEquals("정상 조건 조합 문자열 가", "가", bridge.composingText());
    }

    private static SuggestionEngine engineWithKo(String... words) {
        BuiltInDictionary builtIn = new BuiltInDictionary();
        builtIn.loadKoFromLines(Arrays.asList(words));
        return new SuggestionEngine(builtIn, new UserDictionary(), new ShortcutDictionary());
    }

    private static void reset(KeyRouter r, MockInputBridge b) { b.reset(); r.onStartInput(b); }
    private static boolean down(KeyRouter r, MockInputBridge b, int c, int s, int m, int rep, long t) { return r.onKeyDown(KeyInput.down(c, s, m, rep, t), b); }
    private static boolean up(KeyRouter r, MockInputBridge b, int c, int s, int m, long t) { return r.onKeyUp(KeyInput.up(c, s, m, t), b); }
    private static boolean tap(KeyRouter r, MockInputBridge b, int c, long t) { boolean ok = down(r, b, c, 0, 0, 0, t); up(r, b, c, 0, 0, t + 10); return ok; }
    private static boolean holdTap(KeyRouter r, MockInputBridge b, int mod, int scan, int key, long t) { down(r, b, mod, scan, 0, 0, t); boolean ok = tap(r, b, key, t + 20); up(r, b, mod, scan, 0, t + 60); return ok; }
    private static void typeKeys(KeyRouter r, MockInputBridge b, long start, int... codes) { for (int i = 0; i < codes.length; i++) tap(r, b, codes[i], start + i * 20L); }
}
