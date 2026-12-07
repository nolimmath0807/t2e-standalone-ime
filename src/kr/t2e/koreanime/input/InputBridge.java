// 순수 Java 입력 계층과 Android IME 서비스 사이의 추상 경계 인터페이스
package kr.t2e.koreanime.input;

import java.util.List;
import kr.t2e.koreanime.dict.Candidate;

/**
 * 순수 Java 계층(KeyRouter, ShortcutHandler)과 Android IME 서비스 구현체(AndroidInputBridge, MockInputBridge) 사이의 추상 경계를 정의한다.
 */
public interface InputBridge {

    /** 전체 선택 편집 액션 상수. */
    int EDIT_SELECT_ALL = 1;

    /** 복사 편집 액션 상수. */
    int EDIT_COPY = 2;

    /** 잘라내기 편집 액션 상수. */
    int EDIT_CUT = 3;

    /** 붙여넣기 편집 액션 상수. */
    int EDIT_PASTE = 4;

    /** 실행 취소 편집 액션 상수. */
    int EDIT_UNDO = 5;

    /** 위쪽 커서 이동 방향 상수. */
    int DIR_UP = 1;

    /** 아래쪽 커서 이동 방향 상수. */
    int DIR_DOWN = 2;

    /** 왼쪽 커서 이동 방향 상수. */
    int DIR_LEFT = 3;

    /** 오른쪽 커서 이동 방향 상수. */
    int DIR_RIGHT = 4;

    /**
     * IME 하단 보조 패널 유형을 나타낸다.
     */
    enum PanelType {
        NONE,
        CLIPBOARD,
        SYMBOL
    }

    /**
     * 현재 활성화된 입력 연결(InputConnection)이 존재하는지 반환한다.
     */
    boolean hasConnection();

    /**
     * 현재 입력 연결이 앱 세션(sessionId)과 동기화되어 유효하게 응답하는지 확인한다.
     * Session id mismatch 등 스테일 세션으로 명령이 거부되는 연결이면 {@code false}를 반환한다.
     *
     * @return 세션 응답 가능 여부
     */
    default boolean isSessionResponsive() {
        return hasConnection();
    }

    /**
     * 현재 포커스된 입력 필드가 비밀번호 필드인지 반환한다.
     */
    boolean isPasswordField();

    /**
     * 현재 포커스된 입력 필드가 이메일·URL 입력란 등 자동 영문 전환 대상인지 반환한다.
     */
    boolean isAutoEnglishField();

    /**
     * 커서 앞쪽의 문자열을 최대 지정 길이만큼 조회한다.
     * 유효한 연결이면 커서 앞 문자열(비어 있으면 {@code ""})을 반환하고,
     * 연결이 무효하거나 세션 ID 불일치로 거부된 경우에는 {@code null}을 반환한다.
     *
     * @param length 조회할 최대 문자 길이
     * @return 커서 앞 문자열 또는 연결 무효·거부 시 {@code null}
     */
    String getTextBeforeCursor(int length);

    /**
     * {@code onStartInput} 시점에 블로킹 IPC 없이 {@code EditorInfo} 초기 텍스트를 조회한다.
     * 구현체가 초기 텍스트를 별도로 제공하지 않으면 {@link #getTextBeforeCursor(int)}로 위임한다.
     *
     * @param length 조회할 최대 문자 길이
     * @return 초기 커서 앞 문자열 또는 조회 불가 시 {@code null}
     */
    default String getInitialTextBeforeCursor(int length) {
        return getTextBeforeCursor(length);
    }

    /**
     * 지정 문자열을 입력 필드에 확정 입력한다.
     */
    boolean commitText(String text);

    /**
     * 조합 중인 문자열을 입력 필드에 설정한다.
     */
    boolean setComposingText(String text);

    /**
     * 확정 문자열을 입력하고 이어서 새 조합 문자열을 한 번에 설정한다.
     */
    boolean commitAndCompose(String committed, String composing);

    /**
     * 현재 조합 중인 문자열을 그대로 확정 종료한다.
     */
    boolean finishComposingText();

    /**
     * 앱이 조합 중인 한글 글자를 임의로 확정한 경우 커서 앞 지정 길이의 문자를 조합 영역으로 다시 설정해 복구한다.
     *
     * @param length 커서 앞에서 조합 영역으로 재설정할 문자 길이
     * @return 조합 영역 재설정 성공 여부
     */
    boolean reassertComposingRegion(int length);

    /**
     * 커서 앞뒤 지정 길이만큼 주변 문자를 삭제한다.
     */
    boolean deleteSurroundingText(int beforeLength, int afterLength);

    /**
     * 지정 키 코드의 다운·업 이벤트를 연속 전송한다.
     */
    boolean sendKeyDownUp(int keyCode);

    /**
     * 지정 편집 액션(EDIT_*)을 수행한다.
     */
    boolean performEditAction(int editAction);

    /**
     * 지정 방향(DIR_*)으로 커서를 이동하며 select가 true이면 선택 영역을 확장한다.
     */
    boolean moveCursor(int direction, boolean select);

    /**
     * 추천단어 후보 갱신을 위한 후보 조회 IPC를 수행해야 하는지 판별한다.
     * 하단 바가 표시 중이고 패시브 필터 입력란이 아닐 때만 {@code true}를 반환한다.
     *
     * @return 후보 조회 IPC 수행 여부
     */
    default boolean shouldRefreshCandidates() {
        return true;
    }

    /**
     * 추천단어 후보 목록 UI를 갱신한다.
     */
    void updateCandidates(List<Candidate> candidates);

    /**
     * 한/영 모드와 모디파이어 상태 배지 UI를 갱신한다.
     */
    void updateModeBadge(boolean koMode, String modifierBadge);

    /**
     * 지정한 보조 패널의 열림·닫힘 상태를 전환한다.
     */
    void togglePanel(PanelType panel);

    /**
     * 열려 있는 모든 보조 패널을 닫는다.
     */
    void closePanels();

    /**
     * 클립보드·기호·자동 숫자패드 중 열려 있는 인라인 패널이 존재하는지 반환한다.
     */
    boolean isPanelOpen();

    /**
     * 시스템 음성 입력 기능을 실행한다.
     */
    void launchVoiceInput();

    /**
     * 사용자에게 짧은 안내 메시지를 표시한다.
     */
    void showToast(String message);
}
