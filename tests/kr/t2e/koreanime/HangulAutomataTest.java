// HangulAutomata와 HangulTables의 두벌식 조합·백스페이스·승격·분해 동작을 검증하는 단위 테스트
package kr.t2e.koreanime;

import kr.t2e.koreanime.hangul.HangulAutomata;
import kr.t2e.koreanime.hangul.HangulState;
import kr.t2e.koreanime.hangul.HangulTables;

import static kr.t2e.koreanime.TestAssert.assertEquals;
import static kr.t2e.koreanime.TestAssert.assertFalse;
import static kr.t2e.koreanime.TestAssert.assertTrue;

public final class HangulAutomataTest {

    private HangulAutomataTest() {
    }

    public static void main(String[] args) {
        TestAssert.requireAssertionsEnabled();
        TestAssert.resetCount();

        testStandardSentences();
        testCompoundVowelsAndFinals();
        testStrokeBackspace();
        testShiftLast();
        testDoubleTapConsonants();
        testSnapshotRestore();
        testDecomposeJamo();

        TestAssert.printSummary("HangulAutomataTest");
    }

    private static void testStandardSentences() {
        assertEquals("표준 문장 안녕하세요", "안녕하세요", type("dkssudgktpdy"));
        assertEquals("겹받침 뒤 ㅇ 입력 값이", "값이", type("rkqtdl"));
        assertEquals("겹받침 ㅄ 뒤쪽 연음 이동 갑시", "갑시", type("rkqtl"));
        assertEquals("겹받침 닭", "닭", type("ekfr"));
        assertEquals("겹받침 뒤 ㅇ 입력 읽어", "읽어", type("dlfrdj"));
        assertEquals("겹받침 ㄺ 뒤쪽 이동 일거", "일거", type("dlfrj"));
        assertEquals("대문자 시프트 뛰어", "뛰어", type("Enldj"));
        assertEquals("겹모음 왜", "왜", type("dho"));
        assertEquals("겹모음 의사", "의사", type("dmltk"));
        assertEquals("쌍자음 꽃", "꽃", type("Rhc"));
        assertEquals("ㅏ 단독", "ㅏ", type("k"));
        assertEquals("결합 불가 모음 연속", "ㅏㅏ", type("kk"));
        assertEquals("ㄱㄴ 자음 연속", "ㄱㄴ", type("rs"));
        assertEquals("ㄸ 받침 불가", "가ㄸ", type("rkE"));
        assertEquals("ㅃ 받침 불가", "가ㅃ", type("rkQ"));
        assertEquals("ㅉ 받침 불가", "가ㅉ", type("rkW"));
        assertEquals("ㄲ 받침 허용", "갂", type("rkR"));
        assertEquals("ㅆ 받침 허용", "갔", type("rkT"));

        HangulAutomata singleMove = new HangulAutomata();
        feed(singleMove, "rks");
        assertTrue("단일 받침 이동 모음 입력", singleMove.input('k', false));
        assertEquals("단일 받침 이동 확정", "가", singleMove.takeCommitted());
        assertEquals("단일 받침 이동 조합", "나", singleMove.composing());
        assertEquals("단일 받침 이동 완료", "나", singleMove.flush());

        HangulAutomata compoundMove = new HangulAutomata();
        feed(compoundMove, "dlfr");
        assertTrue("겹받침 ㄺ 이동 모음 입력", compoundMove.input('j', false));
        assertEquals("겹받침 ㄺ 이동 확정", "일", compoundMove.takeCommitted());
        assertEquals("겹받침 ㄺ 이동 조합", "거", compoundMove.composing());

        HangulAutomata explicitShift = new HangulAutomata();
        assertTrue("명시적 시프트 ㄸ 입력", explicitShift.input('e', true));
        feed(explicitShift, "nldj");
        assertEquals("명시적 시프트 뛰어", "뛰어", explicitShift.flush());

        HangulAutomata nonAlpha = new HangulAutomata();
        assertFalse("숫자 키 무시", nonAlpha.input('1', false));
        assertFalse("공백 키 무시", nonAlpha.input(' ', false));
        assertFalse("비알파벳 입력 후 조합 없음", nonAlpha.isComposing());
    }

    private static void testCompoundVowelsAndFinals() {
        String[][] vowels = {
            {"hk", "ㅘ", "와"}, {"ho", "ㅙ", "왜"}, {"hl", "ㅚ", "외"},
            {"nj", "ㅝ", "워"}, {"np", "ㅞ", "웨"}, {"nl", "ㅟ", "위"},
            {"ml", "ㅢ", "의"}
        };
        for (String[] row : vowels) {
            assertEquals("단독 겹모음 " + row[1], row[1], type(row[0]));
            assertEquals("음절 겹모음 " + row[2], row[2], type("d" + row[0]));
        }

        String[][] finals = {
            {"rt", "갃", "각", "사"}, {"sw", "갅", "간", "자"}, {"sg", "갆", "간", "하"},
            {"fr", "갉", "갈", "가"}, {"fa", "갊", "갈", "마"}, {"fq", "갋", "갈", "바"},
            {"ft", "갌", "갈", "사"}, {"fx", "갍", "갈", "타"}, {"fv", "갎", "갈", "파"},
            {"fg", "갏", "갈", "하"}, {"qt", "값", "갑", "사"}
        };
        for (String[] row : finals) {
            HangulAutomata a = new HangulAutomata();
            feed(a, "rk" + row[0]);
            assertEquals("겹받침 조합 " + row[1], row[1], a.composing());
            assertEquals("겹받침 조합 중 확정 없음", "", a.takeCommitted());
            assertTrue("겹받침 연음 모음 입력", a.input('k', false));
            assertEquals("겹받침 연음 확정 " + row[1], row[2], a.takeCommitted());
            assertEquals("겹받침 연음 조합 " + row[1], row[3], a.composing());
        }
    }

    private static void testStrokeBackspace() {
        assertBackspaceChain("닭 분해", "ekfr", "닭", "달", "다", "ㄷ", "");
        assertBackspaceChain("와 분해", "dhk", "와", "오", "ㅇ", "");
        assertBackspaceChain("ㅢ 분해", "ml", "ㅢ", "ㅡ", "");
        assertBackspaceChain("의 분해", "dml", "의", "으", "ㅇ", "");
    }

    private static void testShiftLast() {
        assertShiftPromotes("ㄱ→ㄲ", "r", "ㄲ");
        assertShiftPromotes("ㅐ→ㅒ", "o", "ㅒ");
        assertShiftPromotes("애→얘", "do", "얘");
        assertShiftPromotes("ㅔ→ㅖ", "p", "ㅖ");
        assertShiftPromotes("에→예", "dp", "예");

        HangulAutomata a = new HangulAutomata();
        feed(a, "dho");
        assertFalse("왜 겹모음 보호", a.shiftLast());
        assertEquals("왜 유지", "왜", a.composing());

        a.reset();
        feed(a, "dnp");
        assertFalse("웨 겹모음 보호", a.shiftLast());
        assertEquals("웨 유지", "웨", a.composing());

        a.reset();
        feed(a, "rks");
        assertTrue("확정 유발 초성 ㄱ 입력", a.input('r', false));
        assertTrue("확정 직후 초성 승격", a.shiftLast());
        assertEquals("확정 문자열 간 유지", "간", a.takeCommitted());
        assertEquals("승격된 초성 ㄲ", "ㄲ", a.composing());
        assertTrue("승격 후 모음 입력", a.input('k', false));
        assertEquals("승격 후 조합 까", "까", a.flush());

        a.reset();
        feed(a, "ko");
        assertTrue("확정 직후 모음 승격", a.shiftLast());
        assertEquals("확정 모음 ㅏ 유지", "ㅏ", a.takeCommitted());
        assertEquals("승격된 모음 ㅒ", "ㅒ", a.composing());

        a.reset();
        feed(a, "rke");
        assertTrue("받침 ㄷ→ㄸ 분리 승격", a.shiftLast());
        assertEquals("분리 확정 가", "가", a.takeCommitted());
        assertEquals("분리 초성 ㄸ", "ㄸ", a.composing());

        a.reset();
        assertTrue("비시프트 자음 ㄴ 입력", a.input('s', false));
        assertFalse("ㄴ 승격 불가", a.shiftLast());
        a.flush();
        assertFalse("비조합 상태 승격 불가", a.shiftLast());
    }

    private static void testDoubleTapConsonants() {
        HangulAutomata a = new HangulAutomata();
        assertTrue("첫 번째 r 입력", a.input('r', false, true, 1000L));
        assertTrue("300ms 경계 r 입력", a.input('r', false, true, 1300L));
        assertEquals("300ms 이내 r+r 승격", "ㄲ", a.composing());
        assertEquals("더블탭 승격 시 확정 없음", "", a.takeCommitted());

        a.reset();
        assertTrue("3연타 1타", a.input('r', false, true, 1000L));
        assertTrue("3연타 2타", a.input('r', false, true, 1100L));
        assertTrue("3연타 3타", a.input('r', false, true, 1200L));
        assertEquals("3연타 확정 ㄲ", "ㄲ", a.takeCommitted());
        assertEquals("3연타 조합 ㄱ", "ㄱ", a.composing());
        assertEquals("3연타 최종", "ㄱ", a.flush());

        assertDoubleTap("301ms 초과 비승격", 'r', true, 1000L, 1301L, "ㄱㄱ");
        assertDoubleTap("allowDoubleTap=false 비승격", 'r', false, 1000L, 1050L, "ㄱㄱ");
        assertDoubleTap("더블탭 ㅃ", 'q', true, 2000L, 2150L, "ㅃ");
        assertDoubleTap("더블탭 ㅉ", 'w', true, 2000L, 2150L, "ㅉ");
        assertDoubleTap("더블탭 ㄸ", 'e', true, 2000L, 2150L, "ㄸ");
        assertDoubleTap("더블탭 ㅆ", 't', true, 2000L, 2150L, "ㅆ");
        assertDoubleTap("모음 더블탭 비승격", 'o', true, 2000L, 2100L, "ㅐㅐ");
        assertDoubleTap("역전 시각 비승격", 'r', true, 2000L, 1999L, "ㄱㄱ");
    }

    private static void testSnapshotRestore() {
        HangulAutomata a = new HangulAutomata();
        a.input('r', false, true, 1000L);
        a.input('k', false, true, 1050L);
        a.input('s', false, true, 1100L);
        a.input('r', false, true, 1150L);
        HangulState snap = a.snapshot();

        a.input('k', false, true, 1200L);
        a.input('t', false, true, 1250L);
        assertEquals("변경 중 확정 수거", "간", a.takeCommitted());
        a.backspace();
        a.flush();
        assertFalse("변경 후 조합 비움", a.isComposing());

        a.restore(snap);
        assertEquals("복원 스냅샷 동등", snap, a.snapshot());
        assertEquals("복원 스냅샷 해시 일치", snap.hashCode(), a.snapshot().hashCode());
        assertEquals("복원 조합 글자", "ㄱ", a.composing());

        a.input('r', false, true, 1300L);
        assertEquals("복원 후 더블탭 승격", "ㄲ", a.composing());
        assertEquals("복원 후 확정 버퍼", "간", a.takeCommitted());

        a.restore(snap);
        assertTrue("재복원 후 shiftLast", a.shiftLast());
        assertEquals("재복원 후 승격 조합", "ㄲ", a.composing());
        assertEquals("재복원 후 확정 버퍼", "간", a.takeCommitted());

        HangulState beforeNull = a.snapshot();
        a.restore(null);
        assertEquals("null 복원 무시", beforeNull, a.snapshot());
    }

    private static void testDecomposeJamo() {
        assertEquals("닭 자모 분해", "ㄷㅏㄹㄱ", HangulTables.decomposeJamo("닭"));
        assertEquals("와 자모 분해", "ㅇㅗㅏ", HangulTables.decomposeJamo("와"));
        assertEquals("안ㄴ 자모 분해", "ㅇㅏㄴㄴ", HangulTables.decomposeJamo("안ㄴ"));

        String full = HangulTables.decomposeJamo("안녕하세요");
        String prefix = HangulTables.decomposeJamo("안ㄴ");
        assertTrue("안녕하세요 접두사 안ㄴ 매칭", full.startsWith(prefix));
        assertFalse("불일치 접두사 거부", full.startsWith(HangulTables.decomposeJamo("안ㅁ")));

        assertEquals("null 분해", "", HangulTables.decomposeJamo(null));
        assertEquals("빈 문자열 분해", "", HangulTables.decomposeJamo(""));
        assertEquals("겹모음·겹받침 호환 자모 분해", "ㅗㅏㄹㄱㅂㅅ", HangulTables.decomposeJamo("ㅘㄺㅄ"));
        assertEquals("복합 음절 괆 분해", "ㄱㅗㅏㄹㅁ", HangulTables.decomposeJamo("괆"));
        assertEquals("영문 소문자 통일 및 숫자 보존", "abc 123", HangulTables.decomposeJamo("AbC 123"));
    }

    private static void assertShiftPromotes(String label, String keys, String expected) {
        HangulAutomata a = new HangulAutomata();
        feed(a, keys);
        assertTrue(label + " 승격", a.shiftLast());
        assertEquals(label + " 결과", expected, a.composing());
        assertFalse(label + " 중복 승격 불가", a.shiftLast());
    }

    private static void assertDoubleTap(
            String label, char key, boolean allow, long t1, long t2, String expected) {
        HangulAutomata a = new HangulAutomata();
        assertTrue(label + " 1타", a.input(key, false, allow, t1));
        assertTrue(label + " 2타", a.input(key, false, allow, t2));
        assertEquals(label, expected, a.flush());
    }

    private static void assertBackspaceChain(String label, String keys, String... steps) {
        HangulAutomata a = new HangulAutomata();
        feed(a, keys);
        assertEquals(label + " 초기 상태", steps[0], a.composing());
        for (int i = 1; i < steps.length; i++) {
            assertTrue(label + " 단계 " + i, a.backspace());
            assertEquals(label + " 단계 " + i + " 결과", steps[i], a.composing());
        }
        assertFalse(label + " 완료 후 조합 여부", a.isComposing());
        assertFalse(label + " 빈 상태 백스페이스", a.backspace());
    }

    private static String type(String keys) {
        HangulAutomata a = new HangulAutomata();
        feed(a, keys);
        return a.flush();
    }

    private static void feed(HangulAutomata a, String keys) {
        for (int i = 0; i < keys.length(); i++) {
            char ch = keys.charAt(i);
            assertTrue("키 입력 " + ch, a.input(ch, false));
        }
    }
}
