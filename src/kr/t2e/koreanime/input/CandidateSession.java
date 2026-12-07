// 커서 앞 입력 단어를 기준으로 추천단어 후보 상태, 선택 확정, 단어 경계 학습을 관리하는 세션
package kr.t2e.koreanime.input;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import kr.t2e.koreanime.dict.Candidate;
import kr.t2e.koreanime.dict.SuggestionEngine;
import kr.t2e.koreanime.hangul.HangulAutomata;
import kr.t2e.koreanime.settings.ImeConfig;

/**
 * 커서 앞의 입력 중인 단어 토큰을 기반으로 추천단어 3칸 상태를 관리하고,
 * 후보 선택 확정과 단어 경계 학습을 담당한다.
 */
public class CandidateSession {

    /** 후보 바에 동시에 보관하고 표시할 최대 추천단어 개수. */
    public static final int MAX_CANDIDATES = 3;

    private static final int CONTEXT_LOOKBACK = 32;
    private static final char HANGUL_SYLLABLE_START = '\uAC00';
    private static final char HANGUL_SYLLABLE_END = '\uD7A3';
    private static final char HANGUL_COMPAT_JAMO_START = '\u3131';
    private static final char HANGUL_COMPAT_JAMO_END = '\u3163';

    private final SuggestionEngine engine;
    private List<Candidate> current = Collections.emptyList();

    /**
     * 추천단어 엔진을 연결해 후보 세션을 생성하며 null 인자는 빈 엔진으로 대체한다.
     *
     * @param engine 추천단어 조회 및 학습 엔진
     */
    public CandidateSession(SuggestionEngine engine) {
        this.engine = engine != null ? engine : new SuggestionEngine(null, null, null);
    }

    /**
     * 현재 보관 중인 추천단어 후보의 불변 목록을 반환한다.
     *
     * @return 최대 {@link #MAX_CANDIDATES}개의 불변 추천단어 목록
     */
    public List<Candidate> current() {
        return current;
    }

    /**
     * 현재 표시 가능한 추천단어 후보가 하나 이상 있는지 반환한다.
     *
     * @return 후보가 존재하면 true, 비어 있으면 false
     */
    public boolean hasCandidates() {
        return !current.isEmpty();
    }

    /**
     * 커서 앞 문자열에서 마지막 단어 토큰을 추출해 추천단어 후보 목록과 UI를 갱신한다.
     *
     * @param bridge 입력 연결 추상 브리지
     * @param koMode 한글 입력 모드이면 true, 영문 입력 모드이면 false
     * @param config 현재 IME 설정
     */
    public void refresh(InputBridge bridge, boolean koMode, ImeConfig config) {
        if (bridge == null) {
            clear(null);
            return;
        }
        if (config == null
                || !config.showCandidateBar()
                || !bridge.hasConnection()
                || bridge.isPasswordField()
                || !bridge.shouldRefreshCandidates()) {
            clear(bridge);
            return;
        }
        String token = extractTrailingToken(bridge.getTextBeforeCursor(CONTEXT_LOOKBACK));
        if (token.isEmpty()) {
            clear(bridge);
            return;
        }
        List<Candidate> suggested = engine.suggest(token, koMode, MAX_CANDIDATES);
        if (suggested == null || suggested.isEmpty()) {
            clear(bridge);
            return;
        }
        current = copyBounded(suggested);
        bridge.updateCandidates(current);
    }

    /**
     * 지정 인덱스의 후보를 현재 입력 중인 토큰과 치환해 확정하고 사용자 사전에 학습한다.
     * 한국어 조사 결합을 자연스럽게 유지하기 위해 확정 문자열 뒤에 공백을 붙이지 않는다.
     *
     * @param index 선택할 후보 인덱스 (0 이상 {@link #MAX_CANDIDATES} 미만)
     * @param bridge 입력 연결 추상 브리지
     * @param automata 현재 한글 조합 오토마타
     * @param koMode 한글 입력 모드 여부
     * @param config 현재 IME 설정
     * @return 후보 확정을 수행했으면 true, 인덱스 범위 초과나 연결 없음이면 false
     */
    public boolean commitCandidate(
            int index,
            InputBridge bridge,
            HangulAutomata automata,
            boolean koMode,
            ImeConfig config) {
        if (bridge == null || index < 0 || index >= current.size() || !bridge.hasConnection()) {
            return false;
        }
        Candidate chosen = current.get(index);
        int tokenLen = extractTrailingToken(bridge.getTextBeforeCursor(CONTEXT_LOOKBACK)).length();
        if (automata != null) {
            automata.reset();
        }
        bridge.finishComposingText();
        if (tokenLen > 0) {
            bridge.deleteSurroundingText(tokenLen, 0);
        }
        bridge.commitText(chosen.commitText());
        if (!bridge.isPasswordField()) {
            engine.recordCommittedWord(chosen.commitText());
        }
        clear(bridge);
        return true;
    }

    /**
     * 공백·개행·문장부호 등 단어 경계 직전의 마지막 토큰을 사용자 사전에 학습한다.
     *
     * @param bridge 입력 연결 추상 브리지
     */
    public void recordWordBeforeBoundary(InputBridge bridge) {
        if (bridge == null || !bridge.hasConnection() || bridge.isPasswordField()) {
            return;
        }
        String token = extractTrailingToken(bridge.getTextBeforeCursor(CONTEXT_LOOKBACK));
        if (!token.isEmpty()) {
            engine.recordCommittedWord(token);
        }
    }

    /**
     * 내부 후보 상태를 비우고 브리지가 존재하면 후보 바 UI도 빈 목록으로 갱신한다.
     *
     * @param bridge 입력 연결 추상 브리지 (null 허용)
     */
    public void clear(InputBridge bridge) {
        current = Collections.emptyList();
        if (bridge != null) {
            bridge.updateCandidates(Collections.emptyList());
        }
    }

    /**
     * 커서 앞 문자열의 끝에서 구분자를 만나기 전까지의 단어 토큰 접미사를 추출한다.
     * 한글(완성형·호환자모), 영문, 숫자, 밑줄(_), 하이픈(-)만 토큰 문자로 인정한다.
     *
     * @param beforeCursor 커서 앞쪽 문자열 (null 허용)
     * @return 추출된 마지막 단어 토큰, 없거나 null이면 빈 문자열
     */
    public static String extractTrailingToken(String beforeCursor) {
        if (beforeCursor == null || beforeCursor.isEmpty()) {
            return "";
        }
        int end = beforeCursor.length();
        int start = end;
        while (start > 0 && isTokenChar(beforeCursor.charAt(start - 1))) {
            start--;
        }
        if (start == end) {
            return "";
        }
        return start == 0 ? beforeCursor : beforeCursor.substring(start, end);
    }

    private static List<Candidate> copyBounded(List<Candidate> source) {
        int limit = Math.min(source.size(), MAX_CANDIDATES);
        List<Candidate> copy = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            Candidate candidate = source.get(i);
            if (candidate != null) {
                copy.add(candidate);
            }
        }
        return copy.isEmpty() ? Collections.emptyList() : Collections.unmodifiableList(copy);
    }

    private static boolean isTokenChar(char ch) {
        return (ch >= HANGUL_SYLLABLE_START && ch <= HANGUL_SYLLABLE_END)
                || (ch >= HANGUL_COMPAT_JAMO_START && ch <= HANGUL_COMPAT_JAMO_END)
                || (ch >= 'a' && ch <= 'z')
                || (ch >= 'A' && ch <= 'Z')
                || (ch >= '0' && ch <= '9')
                || ch == '_'
                || ch == '-';
    }
}
