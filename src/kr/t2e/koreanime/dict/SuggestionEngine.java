// 단축어·사용자·내장 사전을 통합해 우선순위별 추천단어 후보를 제공하는 엔진
package kr.t2e.koreanime.dict;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 단축어 사전, 사용자 사전, 내장 사전을 우선순위에 따라 병합해 추천 후보를 생성한다.
 */
public class SuggestionEngine {

    private final BuiltInDictionary builtIn;
    private final UserDictionary userDict;
    private final ShortcutDictionary shortcuts;

    /**
     * 세 사전을 조합해 추천단어 엔진을 생성하며 null 인자는 빈 사전으로 대체한다.
     *
     * @param builtIn 내장 한국어·영문 사전
     * @param userDict 사용자 학습 사전
     * @param shortcuts 단축어 확장 사전
     */
    public SuggestionEngine(
            BuiltInDictionary builtIn,
            UserDictionary userDict,
            ShortcutDictionary shortcuts) {
        this.builtIn = builtIn != null ? builtIn : new BuiltInDictionary();
        this.userDict = userDict != null ? userDict : new UserDictionary();
        this.shortcuts = shortcuts != null ? shortcuts : new ShortcutDictionary();
    }

    /**
     * 단축어, 사용자 사전, 내장 사전 순서로 후보를 수집해 중복 없이 최대 limit개 반환한다.
     *
     * @param prefix 현재 입력 중인 접두사 문자열
     * @param koMode 한글 입력 모드이면 true, 영문 입력 모드이면 false
     * @param limit 반환할 최대 후보 수
     * @return 확정 문자열 기준 중복을 제거한 불변 추천 후보 목록
     */
    public List<Candidate> suggest(String prefix, boolean koMode, int limit) {
        if (prefix == null || prefix.trim().isEmpty() || limit <= 0) {
            return Collections.emptyList();
        }
        List<Candidate> merged = new ArrayList<>();
        Set<String> seenCommitTexts = new HashSet<>();

        appendUnique(merged, seenCommitTexts, shortcuts.suggest(prefix, limit), limit);
        if (merged.size() < limit) {
            appendUnique(merged, seenCommitTexts, userDict.suggest(prefix, koMode, limit), limit);
        }
        if (merged.size() < limit) {
            List<Candidate> builtInCandidates = koMode
                    ? builtIn.suggestKo(prefix, limit)
                    : builtIn.suggestEn(prefix, limit);
            appendUnique(merged, seenCommitTexts, builtInCandidates, limit);
        }

        if (merged.isEmpty()) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(merged);
    }

    /**
     * 사용자가 확정한 단어를 사용자 사전에 기록한다.
     *
     * @param word 입력 확정된 단어
     * @return 유효한 단어로 기록되었으면 true, 무시되었으면 false
     */
    public boolean recordCommittedWord(String word) {
        return userDict.recordWord(word);
    }

    /**
     * 연결된 내장 사전을 반환한다.
     *
     * @return 내장 사전 인스턴스
     */
    public BuiltInDictionary builtIn() {
        return builtIn;
    }

    /**
     * 연결된 사용자 사전을 반환한다.
     *
     * @return 사용자 사전 인스턴스
     */
    public UserDictionary userDictionary() {
        return userDict;
    }

    /**
     * 연결된 단축어 사전을 반환한다.
     *
     * @return 단축어 사전 인스턴스
     */
    public ShortcutDictionary shortcutDictionary() {
        return shortcuts;
    }

    private static void appendUnique(
            List<Candidate> target,
            Set<String> seenCommitTexts,
            List<Candidate> source,
            int limit) {
        if (source == null || source.isEmpty() || target.size() >= limit) {
            return;
        }
        for (Candidate candidate : source) {
            if (candidate == null) {
                continue;
            }
            if (seenCommitTexts.add(candidate.commitText())) {
                target.add(candidate);
                if (target.size() >= limit) {
                    return;
                }
            }
        }
    }
}
