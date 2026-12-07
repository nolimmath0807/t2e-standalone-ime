// InputBridge 인터페이스를 구현하여 Android InputConnection 동작을 모사하는 테스트 더블
package kr.t2e.koreanime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import kr.t2e.koreanime.dict.Candidate;
import kr.t2e.koreanime.input.InputBridge;

/** 단위 테스트에서 Android InputConnection의 텍스트 버퍼, 커서, 조합 스팬과 보조 UI 호출을 검증하는 테스트 더블이다. */
public final class MockInputBridge implements InputBridge {

    /** 커서 이동 호출 1건의 방향과 선택 확장 여부를 보관하는 불변 값 객체다. */
    public static final class CursorMove {
        private final int direction;
        private final boolean select;

        public CursorMove(int direction, boolean select) { this.direction = direction; this.select = select; }
        public int direction() { return direction; }
        public boolean select() { return select; }

        @Override public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof CursorMove)) return false;
            CursorMove other = (CursorMove) obj;
            return direction == other.direction && select == other.select;
        }

        @Override public int hashCode() { return 31 * direction + (select ? 1 : 0); }
        @Override public String toString() { return "CursorMove{direction=" + direction + ", select=" + select + "}"; }
    }

    private final StringBuilder buffer = new StringBuilder();
    private int cursor = 0;
    private int composingStart = -1;
    private int composingEnd = -1;

    private boolean connected = true;
    private boolean staleSession = false;
    private boolean passwordField = false;
    private boolean autoEnglishField = false;
    private boolean failNextWrite = false;
    private boolean selectionActive = false;
    private boolean refreshCandidatesAllowed = true;
    private String initialTextBeforeCursor = null;

    private final List<Integer> editActions = new ArrayList<>();
    private final List<CursorMove> cursorMoves = new ArrayList<>();
    private final List<Integer> sentKeys = new ArrayList<>();
    private final List<String> toasts = new ArrayList<>();
    private List<Candidate> lastCandidates = Collections.emptyList();
    private boolean lastKoMode = false;
    private String lastModifierBadge = "";
    private PanelType openPanel = PanelType.NONE;
    private int voiceLaunchCount = 0;
    private int reassertCount = 0;
    private int commitCount = 0;
    private int setComposingCount = 0;
    private int textReadCount = 0;

    @Override public boolean hasConnection() { return connected; }
    public boolean isConnectionResponsive() { return connected && !staleSession; }
    public boolean isSessionResponsive() { return connected && !staleSession; }
    @Override public boolean isPasswordField() { return passwordField; }
    @Override public boolean isAutoEnglishField() { return autoEnglishField; }
    @Override public boolean shouldRefreshCandidates() { return refreshCandidatesAllowed; }

    @Override
    public String getTextBeforeCursor(int length) {
        textReadCount++;
        if (!connected) return "";
        if (staleSession) return null;
        if (length <= 0 || cursor <= 0) return "";
        int start = (length >= cursor) ? 0 : (cursor - length);
        return buffer.substring(start, cursor);
    }

    @Override
    public String getInitialTextBeforeCursor(int length) {
        if (initialTextBeforeCursor != null) {
            if (length <= 0) return "";
            int len = initialTextBeforeCursor.length();
            return (len > length) ? initialTextBeforeCursor.substring(len - length) : initialTextBeforeCursor;
        }
        return getTextBeforeCursor(length);
    }

    @Override public boolean commitText(String text) {
        if (!canWrite()) return false;
        if (staleSession) return true;
        applyCommit(text); commitCount++; return true;
    }

    @Override public boolean setComposingText(String text) {
        if (!canWrite()) return false;
        if (staleSession) return true;
        applySetComposing(text); setComposingCount++; return true;
    }

    @Override public boolean commitAndCompose(String committed, String composing) {
        if (!canWrite()) return false;
        if (staleSession) return true;
        applyCommit(committed); applySetComposing(composing); return true;
    }

    @Override public boolean finishComposingText() {
        if (!canWrite()) return false;
        if (staleSession) return true;
        clearComposingSpan(); return true;
    }

    @Override
    public boolean reassertComposingRegion(int length) {
        reassertCount++;
        if (!connected || staleSession || length <= 0 || selectionActive || cursor < length) return false;
        composingStart = cursor - length;
        composingEnd = cursor;
        return true;
    }

    @Override
    public boolean deleteSurroundingText(int beforeLength, int afterLength) {
        if (!canWrite() || beforeLength < 0 || afterLength < 0) return false;
        if (staleSession) return true;
        int actualBefore = Math.min(beforeLength, cursor);
        int actualAfter = Math.min(afterLength, buffer.length() - cursor);
        int delStart = cursor - actualBefore;
        int delEnd = cursor + actualAfter;
        if (delEnd > delStart) {
            boolean hadSpan = hasComposingSpan();
            buffer.delete(delStart, delEnd);
            cursor = delStart;
            if (hadSpan) {
                composingStart = adjustIndexAfterDelete(composingStart, delStart, delEnd);
                composingEnd = adjustIndexAfterDelete(composingEnd, delStart, delEnd);
                if (composingStart >= composingEnd) clearComposingSpan();
            }
        }
        return true;
    }

    @Override public boolean sendKeyDownUp(int keyCode) {
        if (!canWrite()) return false;
        if (staleSession) return true;
        sentKeys.add(keyCode); return true;
    }

    @Override public boolean performEditAction(int editAction) {
        if (!canWrite()) return false;
        if (staleSession) return true;
        editActions.add(editAction); return true;
    }

    @Override
    public boolean moveCursor(int direction, boolean select) {
        if (!canWrite()) return false;
        if (staleSession) return true;
        cursorMoves.add(new CursorMove(direction, select));
        if (direction == DIR_LEFT && cursor > 0) cursor--;
        else if (direction == DIR_RIGHT && cursor < buffer.length()) cursor++;
        return true;
    }

    @Override
    public void updateCandidates(List<Candidate> candidates) {
        lastCandidates = (candidates == null || candidates.isEmpty())
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(candidates));
    }

    @Override
    public void updateModeBadge(boolean koMode, String modifierBadge) {
        lastKoMode = koMode;
        lastModifierBadge = (modifierBadge != null) ? modifierBadge : "";
    }

    @Override
    public void togglePanel(PanelType panel) {
        openPanel = (panel == null || panel == PanelType.NONE || openPanel == panel)
                ? PanelType.NONE
                : panel;
    }

    @Override public void closePanels() { openPanel = PanelType.NONE; }
    @Override public boolean isPanelOpen() { return openPanel != PanelType.NONE; }
    @Override public void launchVoiceInput() { voiceLaunchCount++; }
    @Override public void showToast(String message) { toasts.add(message != null ? message : ""); }

    /** 전체 텍스트 버퍼 내용을 반환한다. */
    public String text() { return buffer.toString(); }
    /** 현재 조합 스팬의 문자열을 반환하며 스팬이 없으면 빈 문자열을 반환한다. */
    public String composingText() { return hasComposingSpan() ? buffer.substring(composingStart, composingEnd) : ""; }
    /** 현재 커서 위치를 반환한다. */
    public int cursor() { return cursor; }
    /** 현재 조합 스팬이 활성화되어 있는지 반환한다. */
    public boolean hasComposing() { return hasComposingSpan(); }
    /** 버퍼와 커서는 유지한 채 조합 스팬만 제거해 앱의 임의 확정을 모사한다. */
    public void appCommitsComposing() { clearComposingSpan(); }

    public void setConnected(boolean connected) { this.connected = connected; }
    public void setStaleSession(boolean stale) { this.staleSession = stale; }
    public void setSessionResponsive(boolean responsive) { this.staleSession = !responsive; }
    public void setPasswordField(boolean passwordField) { this.passwordField = passwordField; }
    public void setAutoEnglishField(boolean autoEnglishField) { this.autoEnglishField = autoEnglishField; }
    public void setFailNextWrite(boolean failNextWrite) { this.failNextWrite = failNextWrite; }
    public void setSelectionActive(boolean active) { this.selectionActive = active; }
    public void setRefreshCandidatesAllowed(boolean allowed) { this.refreshCandidatesAllowed = allowed; }
    public void setRefreshCandidatesEnabled(boolean enabled) { this.refreshCandidatesAllowed = enabled; }
    public void setInitialTextBeforeCursor(String text) { this.initialTextBeforeCursor = text; }
    public void setInitialTextOverride(String text) { this.initialTextBeforeCursor = text; }

    /** 외부 사용자 탭 등으로 커서가 이동한 상황을 0..buffer.length() 범위로 모사한다. */
    public void moveCursorExternally(int pos) { cursor = Math.max(0, Math.min(pos, buffer.length())); }

    public List<Integer> editActions() { return Collections.unmodifiableList(new ArrayList<>(editActions)); }
    public List<CursorMove> cursorMoves() { return Collections.unmodifiableList(new ArrayList<>(cursorMoves)); }
    public List<Integer> sentKeys() { return Collections.unmodifiableList(new ArrayList<>(sentKeys)); }
    public List<String> toasts() { return Collections.unmodifiableList(new ArrayList<>(toasts)); }
    public List<Candidate> lastCandidates() { return lastCandidates; }
    public boolean lastKoMode() { return lastKoMode; }
    public String lastModifierBadge() { return lastModifierBadge; }
    public PanelType openPanel() { return openPanel; }
    public int voiceLaunchCount() { return voiceLaunchCount; }
    public int reassertCount() { return reassertCount; }
    public int commitCount() { return commitCount; }
    public int setComposingCount() { return setComposingCount; }
    public int textReadCount() { return textReadCount; }
    public int textBeforeCursorCalls() { return textReadCount; }
    public void resetCounts() { reassertCount = 0; commitCount = 0; setComposingCount = 0; textReadCount = 0; }

    /** 텍스트 버퍼, 커서, 조합 스팬, 플래그와 모든 호출 기록을 초기 상태로 되돌린다. */
    public void reset() {
        buffer.setLength(0); cursor = 0; clearComposingSpan();
        connected = true; staleSession = false; passwordField = false; autoEnglishField = false;
        failNextWrite = false; selectionActive = false; refreshCandidatesAllowed = true; initialTextBeforeCursor = null;
        editActions.clear(); cursorMoves.clear(); sentKeys.clear(); toasts.clear();
        lastCandidates = Collections.emptyList(); lastKoMode = false; lastModifierBadge = "";
        openPanel = PanelType.NONE; voiceLaunchCount = 0; resetCounts();
    }

    private boolean canWrite() {
        if (!connected) return false;
        if (failNextWrite) { failNextWrite = false; return false; }
        return true;
    }

    private boolean hasComposingSpan() { return composingStart >= 0 && composingEnd > composingStart; }
    private void clearComposingSpan() { composingStart = -1; composingEnd = -1; }

    private void applyCommit(String text) {
        String safe = (text != null) ? text : "";
        if (hasComposingSpan()) {
            buffer.replace(composingStart, composingEnd, safe);
            cursor = composingStart + safe.length();
            clearComposingSpan();
        } else {
            buffer.insert(cursor, safe);
            cursor += safe.length();
        }
    }

    private void applySetComposing(String text) {
        String safe = (text != null) ? text : "";
        int start;
        if (hasComposingSpan()) {
            start = composingStart;
            buffer.replace(composingStart, composingEnd, safe);
        } else {
            start = cursor;
            buffer.insert(cursor, safe);
        }
        if (safe.isEmpty()) {
            clearComposingSpan();
            cursor = start;
        } else {
            composingStart = start;
            composingEnd = start + safe.length();
            cursor = composingEnd;
        }
    }

    private static int adjustIndexAfterDelete(int pos, int delStart, int delEnd) {
        if (pos <= delStart) return pos;
        if (pos <= delEnd) return delStart;
        return pos - (delEnd - delStart);
    }
}
