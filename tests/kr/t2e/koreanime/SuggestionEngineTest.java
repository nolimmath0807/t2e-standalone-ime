// 추천단어 엔진과 내장·사용자·단축어 사전의 핵심 동작을 검증하는 단위 테스트 스위트
package kr.t2e.koreanime;

import static kr.t2e.koreanime.TestAssert.assertEquals;
import static kr.t2e.koreanime.TestAssert.assertFalse;
import static kr.t2e.koreanime.TestAssert.assertNull;
import static kr.t2e.koreanime.TestAssert.assertTrue;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import kr.t2e.koreanime.dict.BuiltInDictionary;
import kr.t2e.koreanime.dict.Candidate;
import kr.t2e.koreanime.dict.ShortcutDictionary;
import kr.t2e.koreanime.dict.SuggestionEngine;
import kr.t2e.koreanime.dict.UserDictionary;

/**
 * SuggestionEngine과 내장·사용자·단축어 사전의 매칭, 랭킹, 영속 왕복을 검증한다.
 */
public final class SuggestionEngineTest {

    private SuggestionEngineTest() {
    }

    public static void main(String[] args) throws IOException {
        TestAssert.requireAssertionsEnabled();
        TestAssert.resetCount();

        testKoreanJamoPrefixMatching();
        testEnglishPrefixAndCasePreservation();
        testRankingDeduplicationAndLimit();
        testUserDictionaryLearningAndRoundTrip();
        testShortcutDictionaryPriorityAndRoundTrip();
        testRealAssetStreamsIfPresent();

        TestAssert.printSummary("SuggestionEngineTest");
    }

    private static void testKoreanJamoPrefixMatching() {
        BuiltInDictionary builtIn = new BuiltInDictionary();
        builtIn.loadKoFromLines(Arrays.asList(
                "# 한국어 테스트 사전", "", "안녕하세요", "감사합니다",
                "감사드립니다", "안내드립니다", "괜찮습니다", "안녕하세요"));
        assertEquals("한국어 사전 중복·주석 제외 크기", 5, builtIn.koSize());

        SuggestionEngine engine = new SuggestionEngine(builtIn, null, null);

        List<Candidate> an = engine.suggest("안ㄴ", true, 3);
        assertEquals("안ㄴ 후보 개수", 2, an.size());
        assertCandidate("안ㄴ 첫 후보", an.get(0), "안녕하세요", Candidate.Type.BUILTIN);
        assertCandidate("안ㄴ 둘째 후보", an.get(1), "안내드립니다", Candidate.Type.BUILTIN);

        List<Candidate> gam = engine.suggest("감ㅅ", true, 3);
        assertEquals("감ㅅ 후보 개수", 2, gam.size());
        assertCandidate("감ㅅ 첫 후보", gam.get(0), "감사합니다", Candidate.Type.BUILTIN);
        assertCandidate("감ㅅ 둘째 후보", gam.get(1), "감사드립니다", Candidate.Type.BUILTIN);

        List<Candidate> gwaen = engine.suggest("괜ㅊ", true, 3);
        assertEquals("괜ㅊ 후보 개수", 1, gwaen.size());
        assertCandidate("괜ㅊ 첫 후보", gwaen.get(0), "괜찮습니다", Candidate.Type.BUILTIN);

        assertTrue("빈 접두사 빈 결과", engine.suggest("", true, 3).isEmpty());
        assertTrue("공백 접두사 빈 결과", engine.suggest("   ", true, 3).isEmpty());
        assertTrue("제한 0 빈 결과", engine.suggest("안ㄴ", true, 0).isEmpty());
    }

    private static void testEnglishPrefixAndCasePreservation() {
        BuiltInDictionary builtIn = new BuiltInDictionary();
        builtIn.loadEnFromLines(Arrays.asList(
                "# 영문 테스트 사전", "hello", "help", "here", "Hello", "world"));
        assertEquals("영문 사전 대소문자 중복 제거 크기", 4, builtIn.enSize());

        SuggestionEngine engine = new SuggestionEngine(
                builtIn, new UserDictionary(), new ShortcutDictionary());

        List<Candidate> lower = engine.suggest("he", false, 3);
        assertEquals("he 후보 개수", 3, lower.size());
        assertCandidate("he 첫 후보", lower.get(0), "hello", Candidate.Type.BUILTIN);
        assertEquals("he 둘째 후보", "help", lower.get(1).commitText());
        assertEquals("he 셋째 후보", "here", lower.get(2).commitText());

        List<Candidate> firstUpper = engine.suggest("He", false, 3);
        assertEquals("He 첫 후보", "Hello", firstUpper.get(0).commitText());
        assertEquals("He 둘째 후보", "Help", firstUpper.get(1).commitText());
        assertEquals("He 셋째 후보", "Here", firstUpper.get(2).commitText());

        List<Candidate> allUpper = engine.suggest("HE", false, 3);
        assertEquals("HE 첫 후보", "HELLO", allUpper.get(0).commitText());
        assertEquals("HE 둘째 후보", "HELP", allUpper.get(1).commitText());
        assertEquals("HE 셋째 후보", "HERE", allUpper.get(2).commitText());

        assertTrue("사용자 영문 단어 기록", engine.recordCommittedWord("Helium"));
        assertCandidate("사용자 영문 첫글자 대문자",
                engine.suggest("He", false, 3).get(0), "Helium", Candidate.Type.USER);
        assertCandidate("사용자 영문 전체 대문자",
                engine.suggest("HE", false, 3).get(0), "HELIUM", Candidate.Type.USER);
    }

    private static void testRankingDeduplicationAndLimit() {
        BuiltInDictionary builtIn = new BuiltInDictionary();
        builtIn.loadKoFromLines(Arrays.asList(
                "안녕하세요", "안내드립니다", "안부인사", "안목", "안전",
                "감사합니다", "감사해요", "감사드립니다", "감사하겠습니다"));

        UserDictionary userDict = new UserDictionary();
        recordTimes(userDict, "안녕하세요", 5);
        recordTimes(userDict, "안부인사", 3);
        recordTimes(userDict, "안내드립니다", 1);
        recordTimes(userDict, "감사합니다", 2);
        recordTimes(userDict, "감사해요", 1);

        ShortcutDictionary shortcuts = new ShortcutDictionary();
        shortcuts.put("안", "안녕하세요");
        shortcuts.put("감ㅅ", "감사합니다");

        SuggestionEngine engine = new SuggestionEngine(builtIn, userDict, shortcuts);

        List<Candidate> anTop3 = engine.suggest("안", true, 3);
        assertEquals("안 최대 3칸 제한", 3, anTop3.size());
        assertCandidate("안 1순위 단축어", anTop3.get(0), "안녕하세요", Candidate.Type.SHORTCUT);
        assertCandidate("안 2순위 고빈도 사용자", anTop3.get(1), "안부인사", Candidate.Type.USER);
        assertCandidate("안 3순위 저빈도 사용자", anTop3.get(2), "안내드립니다", Candidate.Type.USER);

        List<Candidate> gamTop3 = engine.suggest("감ㅅ", true, 3);
        assertEquals("감ㅅ 최대 3칸 제한", 3, gamTop3.size());
        assertCandidate("감ㅅ 1순위 단축어", gamTop3.get(0), "감사합니다", Candidate.Type.SHORTCUT);
        assertCandidate("감ㅅ 2순위 사용자 중복제거", gamTop3.get(1), "감사해요", Candidate.Type.USER);
        assertCandidate("감ㅅ 3순위 내장 중복제거", gamTop3.get(2), "감사드립니다", Candidate.Type.BUILTIN);
    }

    private static void testUserDictionaryLearningAndRoundTrip() throws IOException {
        UserDictionary dict = new UserDictionary();
        assertTrue("회의록 첫 학습", dict.recordWord("회의록"));
        assertEquals("회의록 빈도 1", 1, dict.frequencyOf("회의록"));
        recordTimes(dict, "회의록", 2);
        assertEquals("회의록 빈도 3", 3, dict.frequencyOf("회의록"));

        assertTrue("회의실 학습", dict.recordWord("회의실"));
        assertTrue("영문 대문자 정규화 학습", dict.recordWord("Android"));
        assertEquals("영문 소문자 조회", 1, dict.frequencyOf("android"));
        assertEquals("사용자 사전 크기", 3, dict.size());

        assertFalse("한 글자 단어 거부", dict.recordWord("가"));
        assertFalse("공백 포함 단어 거부", dict.recordWord("회의 자료"));
        assertFalse("null 단어 거부", dict.recordWord(null));

        List<Candidate> suggested = dict.suggest("회의", true, 3);
        assertEquals("사용자 빈도순 첫 후보", "회의록", suggested.get(0).commitText());
        assertEquals("사용자 빈도순 둘째 후보", "회의실", suggested.get(1).commitText());

        Path tempFile = Files.createTempFile("t2e_userdict_", ".tsv");
        try {
            dict.saveToFile(tempFile.toFile());
            UserDictionary restored = new UserDictionary();
            restored.loadFromFile(tempFile.toFile());

            assertEquals("사용자 사전 복원 크기", 3, restored.size());
            assertEquals("복원 회의록 빈도", 3, restored.frequencyOf("회의록"));
            assertEquals("복원 회의실 빈도", 1, restored.frequencyOf("회의실"));
            assertEquals("복원 영문 빈도", 1, restored.frequencyOf("android"));
            assertEquals("복원 빈도순 추천", "회의록",
                    restored.suggest("회의", true, 3).get(0).commitText());
        } finally {
            Files.deleteIfExists(tempFile);
        }

        dict.clear();
        assertEquals("clear 후 크기", 0, dict.size());
        assertEquals("clear 후 빈도", 0, dict.frequencyOf("회의록"));
        assertTrue("clear 후 추천 비어있음", dict.suggest("회의", true, 3).isEmpty());
    }

    private static void testShortcutDictionaryPriorityAndRoundTrip() throws IOException {
        ShortcutDictionary dict = new ShortcutDictionary();
        String longAddress = "서울특별시 강남구 테헤란로 123";
        assertTrue("접두사 대상 먼저 등록", dict.put("이메일주소", longAddress));
        assertTrue("정확일치 대상 등록", dict.put("이메일", "user@example.com"));
        assertTrue("짧은 트리거 등록", dict.put("이메", "short@example.com"));
        assertFalse("탭 포함 트리거 거부", dict.put("잘못\t키", "값"));
        assertFalse("빈 확장 문구 거부", dict.put("키", "   "));
        assertEquals("단축어 등록 크기", 3, dict.size());

        List<Candidate> exactFirst = dict.suggest("이메일", 3);
        assertEquals("이메일 후보 개수", 2, exactFirst.size());
        assertCandidate("정확일치 최우선", exactFirst.get(0), "user@example.com", Candidate.Type.SHORTCUT);
        assertEquals("정확일치 점수", ShortcutDictionary.SCORE_EXACT, exactFirst.get(0).score());
        assertCandidate("접두사일치 후순위", exactFirst.get(1), longAddress, Candidate.Type.SHORTCUT);
        assertEquals("접두사일치 점수", ShortcutDictionary.SCORE_PREFIX, exactFirst.get(1).score());
        assertEquals("긴 문구 표시 길이", ShortcutDictionary.MAX_DISPLAY_LENGTH,
                exactFirst.get(1).display().length());
        assertTrue("긴 문구 말줄임표", exactFirst.get(1).display().endsWith("\u2026"));
        assertEquals("단축어 자모 접두사 매칭 개수", 3, dict.suggest("이ㅁ", 3).size());

        Path tempFile = Files.createTempFile("t2e_shortcut_", ".tsv");
        try {
            dict.saveToFile(tempFile.toFile());
            ShortcutDictionary restored = new ShortcutDictionary();
            restored.loadFromFile(tempFile.toFile());

            assertEquals("단축어 복원 크기", 3, restored.size());
            assertEquals("복원 이메일 확장", "user@example.com", restored.get("이메일"));
            assertEquals("복원 긴 주소 확장", longAddress, restored.get("이메일주소"));
            assertEquals("복원 전체 맵 일치", dict.all(), restored.all());
        } finally {
            Files.deleteIfExists(tempFile);
        }

        assertTrue("단축어 삭제 성공", dict.remove("이메일"));
        assertNull("삭제 후 조회 null", dict.get("이메일"));
        assertEquals("삭제 후 크기", 2, dict.size());
        assertFalse("없는 단축어 삭제 실패", dict.remove("없는트리거"));
    }

    private static void testRealAssetStreamsIfPresent() throws IOException {
        File koFile = resolveAssetFile("assets/dict_ko.txt");
        File enFile = resolveAssetFile("assets/dict_en.txt");
        if (koFile == null || enFile == null) {
            return;
        }

        BuiltInDictionary builtIn = new BuiltInDictionary();
        try (InputStream koIn = new FileInputStream(koFile);
             InputStream enIn = new FileInputStream(enFile)) {
            builtIn.loadKo(koIn);
            builtIn.loadEn(enIn);
        }

        assertTrue("실제 한국어 사전 800단어 이상", builtIn.koSize() >= 800);
        assertTrue("실제 영문 사전 800단어 이상", builtIn.enSize() >= 800);

        SuggestionEngine engine = new SuggestionEngine(
                builtIn, new UserDictionary(), new ShortcutDictionary());

        List<Candidate> ko = engine.suggest("안ㄴ", true, 3);
        assertFalse("실제 한국어 안ㄴ 결과 존재", ko.isEmpty());
        assertTrue("실제 한국어 안ㄴ 안녕하세요 포함", containsCommitText(ko, "안녕하세요"));

        List<Candidate> en = engine.suggest("th", false, 3);
        assertFalse("실제 영문 th 결과 존재", en.isEmpty());
        assertTrue("실제 영문 th 최대 3칸", en.size() <= 3);
        assertTrue("실제 영문 th the 포함", containsCommitText(en, "the"));
        for (Candidate candidate : en) {
            assertTrue("실제 영문 th 접두사 일치",
                    candidate.commitText().toLowerCase(Locale.ROOT).startsWith("th"));
        }
    }

    private static void assertCandidate(
            String label, Candidate candidate, String expectedCommitText, Candidate.Type expectedType) {
        assertEquals(label + " 확정 텍스트", expectedCommitText, candidate.commitText());
        assertEquals(label + " 출처 유형", expectedType, candidate.type());
    }

    private static void recordTimes(UserDictionary dict, String word, int count) {
        for (int i = 0; i < count; i++) {
            assertTrue("사용자 사전 학습 " + word, dict.recordWord(word));
        }
    }

    private static File resolveAssetFile(String relativePath) {
        File direct = new File(relativePath);
        if (direct.isFile()) {
            return direct;
        }
        File parent = new File("..", relativePath);
        return parent.isFile() ? parent : null;
    }

    private static boolean containsCommitText(List<Candidate> candidates, String expected) {
        for (Candidate candidate : candidates) {
            if (expected.equals(candidate.commitText())) {
                return true;
            }
        }
        return false;
    }
}
