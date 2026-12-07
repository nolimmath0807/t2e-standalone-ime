// 내장 한국어·영문 추천단어 사전을 메모리에 적재하고 접두사 후보를 검색한다.
package kr.t2e.koreanime.dict;

import kr.t2e.koreanime.hangul.HangulTables;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 내장 한국어·영문 사전을 메모리에 보관하고 접두사 기반 추천 후보를 반환한다.
 */
public final class BuiltInDictionary {

    private static final class KoEntry {
        final String word;
        final String jamo;

        KoEntry(String word, String jamo) {
            this.word = word;
            this.jamo = jamo;
        }
    }

    private enum CaseMode {
        LOWER,
        FIRST_UPPER,
        ALL_UPPER
    }

    private volatile List<KoEntry> koEntries = Collections.emptyList();
    private volatile List<String> enWords = Collections.emptyList();

    /**
     * 비어 있는 내장 사전을 생성한다.
     */
    public BuiltInDictionary() {
    }

    /**
     * UTF-8 스트림에서 한국어 사전을 적재한다.
     */
    public void loadKo(InputStream in) throws IOException {
        loadKoFromLines(readLines(in));
    }

    /**
     * UTF-8 스트림에서 영문 사전을 적재한다.
     */
    public void loadEn(InputStream in) throws IOException {
        loadEnFromLines(readLines(in));
    }

    /**
     * 빈도 높은 순 문자열 목록에서 한국어 사전을 적재한다.
     */
    public void loadKoFromLines(List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            this.koEntries = Collections.emptyList();
            return;
        }
        List<KoEntry> loaded = new ArrayList<>(lines.size());
        Set<String> seen = new HashSet<>();
        for (String rawLine : lines) {
            String word = normalizeLine(rawLine);
            if (word.isEmpty() || !seen.add(word)) {
                continue;
            }
            String jamo = HangulTables.decomposeJamo(word);
            if (!jamo.isEmpty()) {
                loaded.add(new KoEntry(word, jamo));
            }
        }
        this.koEntries = Collections.unmodifiableList(loaded);
    }

    /**
     * 빈도 높은 순 문자열 목록에서 영문 사전을 소문자 정규화해 적재한다.
     */
    public void loadEnFromLines(List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            this.enWords = Collections.emptyList();
            return;
        }
        List<String> loaded = new ArrayList<>(lines.size());
        Set<String> seen = new HashSet<>();
        for (String rawLine : lines) {
            String word = normalizeLine(rawLine);
            if (word.isEmpty()) {
                continue;
            }
            String lower = word.toLowerCase(Locale.ROOT);
            if (seen.add(lower)) {
                loaded.add(lower);
            }
        }
        this.enWords = Collections.unmodifiableList(loaded);
    }

    /**
     * 입력 문자열의 분해 자모 접두사와 일치하는 한국어 후보를 빈도 순으로 반환한다.
     */
    public List<Candidate> suggestKo(String prefix, int limit) {
        if (limit <= 0 || prefix == null || prefix.isEmpty()) {
            return Collections.emptyList();
        }
        String prefixJamo = HangulTables.decomposeJamo(prefix);
        if (prefixJamo.isEmpty()) {
            return Collections.emptyList();
        }
        List<KoEntry> entries = this.koEntries;
        int total = entries.size();
        if (total == 0) {
            return Collections.emptyList();
        }
        List<Candidate> results = new ArrayList<>(Math.min(limit, total));
        for (int i = 0; i < total; i++) {
            KoEntry entry = entries.get(i);
            if (entry.jamo.startsWith(prefixJamo)) {
                int score = total - i;
                results.add(new Candidate(entry.word, entry.word, Candidate.Type.BUILTIN, score));
                if (results.size() >= limit) {
                    break;
                }
            }
        }
        return results;
    }

    /**
     * 입력 영문 접두사와 일치하는 영문 후보를 대소문자 규칙에 맞춰 빈도 순으로 반환한다.
     */
    public List<Candidate> suggestEn(String prefix, int limit) {
        if (limit <= 0 || prefix == null || prefix.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> words = this.enWords;
        int total = words.size();
        if (total == 0) {
            return Collections.emptyList();
        }
        String lowerPrefix = prefix.toLowerCase(Locale.ROOT);
        CaseMode caseMode = detectCaseMode(prefix);
        List<Candidate> results = new ArrayList<>(Math.min(limit, total));
        for (int i = 0; i < total; i++) {
            String word = words.get(i);
            if (word.startsWith(lowerPrefix)) {
                String formatted = applyCaseMode(word, caseMode);
                int score = total - i;
                results.add(new Candidate(formatted, formatted, Candidate.Type.BUILTIN, score));
                if (results.size() >= limit) {
                    break;
                }
            }
        }
        return results;
    }

    /**
     * 메모리에 적재된 한국어 사전 단어 수를 반환한다.
     */
    public int koSize() {
        return this.koEntries.size();
    }

    /**
     * 메모리에 적재된 영문 사전 단어 수를 반환한다.
     */
    public int enSize() {
        return this.enWords.size();
    }

    private static List<String> readLines(InputStream in) throws IOException {
        if (in == null) {
            return Collections.emptyList();
        }
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        }
        return lines;
    }

    private static String normalizeLine(String rawLine) {
        if (rawLine == null) {
            return "";
        }
        String trimmed = rawLine.trim();
        if (!trimmed.isEmpty() && trimmed.charAt(0) == '\uFEFF') {
            trimmed = trimmed.substring(1).trim();
        }
        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            return "";
        }
        return trimmed;
    }

    private static CaseMode detectCaseMode(String prefix) {
        int length = prefix.length();
        if (length == 0) {
            return CaseMode.LOWER;
        }
        int upperCount = 0;
        boolean hasLower = false;
        for (int i = 0; i < length; i++) {
            char ch = prefix.charAt(i);
            if (Character.isUpperCase(ch)) {
                upperCount++;
            } else if (Character.isLowerCase(ch)) {
                hasLower = true;
            }
        }
        if (length >= 2 && upperCount >= 2 && !hasLower) {
            return CaseMode.ALL_UPPER;
        }
        if (Character.isUpperCase(prefix.charAt(0)) && upperCount == 1) {
            return CaseMode.FIRST_UPPER;
        }
        return CaseMode.LOWER;
    }

    private static String applyCaseMode(String lowerWord, CaseMode mode) {
        switch (mode) {
            case ALL_UPPER:
                return lowerWord.toUpperCase(Locale.ROOT);
            case FIRST_UPPER:
                return capitalize(lowerWord);
            case LOWER:
            default:
                return lowerWord;
        }
    }

    private static String capitalize(String lowerWord) {
        if (lowerWord.isEmpty()) {
            return lowerWord;
        }
        char first = Character.toUpperCase(lowerWord.charAt(0));
        if (lowerWord.length() == 1) {
            return String.valueOf(first);
        }
        return first + lowerWord.substring(1);
    }
}
