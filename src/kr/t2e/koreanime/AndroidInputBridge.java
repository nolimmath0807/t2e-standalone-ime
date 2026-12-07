// InputBridge를 Android InputMethodService와 CandidateBarView에 연결하는 구현체
package kr.t2e.koreanime;

import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.SystemClock;
import android.text.InputType;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.SurroundingText;
import android.widget.Toast;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import kr.t2e.koreanime.dict.Candidate;
import kr.t2e.koreanime.input.FieldContext;
import kr.t2e.koreanime.input.InputBridge;
import kr.t2e.koreanime.ui.CandidateBarView;

/** Android IME 서비스의 InputConnection, 후보 바, 음성 입력 및 토스트를 InputBridge로 연결한다. */
public class AndroidInputBridge implements InputBridge {

    private static final int SHIFT_SELECT_META =
            KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON;
    private static final int SYNTHETIC_KEY_FLAGS =
            KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE;

    private final InputMethodService service;
    private CandidateBarView candidateBar;
    private Toast activeToast;
    private boolean sessionVerified = false;

    /** 지정한 InputMethodService에 연결된 입력 브리지를 생성한다. */
    public AndroidInputBridge(InputMethodService service) {
        this.service = Objects.requireNonNull(service, "service");
    }

    /** 추천단어, 배지, 인라인 패널 갱신을 위임할 후보 바 뷰를 연결하거나 해제한다. */
    public void attachBar(CandidateBarView bar) { this.candidateBar = bar; }

    /** 새 입력 세션 시작 또는 종료 시 세션 응답 검증 상태를 초기화한다. */
    public void resetSessionState() { sessionVerified = false; }

    /** 기존 호출부 호환을 위해 세션 응답 검증 상태를 초기화한다. */
    public void resetSessionProbe() { resetSessionState(); }

    @Override
    public boolean hasConnection() {
        return service.getCurrentInputConnection() != null
                && ImeServiceHelper.hasRealTextEditor(service.getCurrentInputEditorInfo());
    }

    @Override
    public boolean isSessionResponsive() {
        if (!hasConnection()) return false;
        if (sessionVerified || ImeServiceHelper.isPassiveFilterEditor(service.getCurrentInputEditorInfo())) {
            return true;
        }
        return getTextBeforeCursor(1) != null;
    }

    @Override
    public boolean isPasswordField() {
        EditorInfo info = service.getCurrentInputEditorInfo();
        if (info == null) return false;
        int inputClass = info.inputType & InputType.TYPE_MASK_CLASS;
        int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
        if (inputClass == InputType.TYPE_CLASS_TEXT) {
            return variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
        }
        return inputClass == InputType.TYPE_CLASS_NUMBER
                && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD;
    }

    @Override
    public boolean isAutoEnglishField() {
        EditorInfo info = service.getCurrentInputEditorInfo();
        if (info == null) return false;
        FieldContext.FieldKind kind = FieldContext.classify(info.inputType);
        return kind == FieldContext.FieldKind.EMAIL || kind == FieldContext.FieldKind.URI;
    }

    @Override
    public String getTextBeforeCursor(int length) {
        if (length <= 0) return "";
        InputConnection ic = service.getCurrentInputConnection();
        if (ic == null) { sessionVerified = false; return null; }
        try {
            CharSequence before = ic.getTextBeforeCursor(length, 0);
            if (before == null) { sessionVerified = false; return null; }
            sessionVerified = true;
            return before.toString();
        } catch (RuntimeException ignored) {
            sessionVerified = false;
            return null;
        }
    }

    @Override
    public String getInitialTextBeforeCursor(int length) {
        EditorInfo info = service.getCurrentInputEditorInfo();
        if (!ImeServiceHelper.hasRealTextEditor(info)) return null;
        return ImeServiceHelper.getInitialTextBeforeCursor(info, length);
    }

    @Override public boolean commitText(String text) {
        return runIc(ic -> ic.commitText(text != null ? text : "", 1));
    }

    @Override public boolean setComposingText(String text) {
        return runIc(ic -> ic.setComposingText(text != null ? text : "", 1));
    }

    @Override
    public boolean commitAndCompose(String committed, String composing) {
        String safeCommitted = committed != null ? committed : "";
        String safeComposing = composing != null ? composing : "";
        return runIc(ic -> {
            boolean batchStarted = false;
            try {
                ic.beginBatchEdit();
                batchStarted = true;
                if (safeCommitted.isEmpty()) return ic.setComposingText(safeComposing, 1);
                boolean committedOk = ic.commitText(safeCommitted, 1);
                if (!committedOk || safeComposing.isEmpty()) return committedOk;
                return ic.setComposingText(safeComposing, 1);
            } finally {
                if (batchStarted) {
                    try { ic.endBatchEdit(); } catch (RuntimeException ignored) { }
                }
            }
        });
    }

    @Override public boolean finishComposingText() {
        return runIc(InputConnection::finishComposingText);
    }

    @Override
    public boolean reassertComposingRegion(int length) {
        if (length <= 0) return false;
        return runIc(ic -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SurroundingText st = ic.getSurroundingText(length, 0, 0);
                if (st != null && st.getOffset() >= 0 && st.getSelectionStart() >= 0) {
                    if (st.getSelectionStart() != st.getSelectionEnd()) return false;
                    return applyComposingRegion(ic, st.getOffset() + st.getSelectionStart(), length);
                }
            }
            ExtractedTextRequest req = new ExtractedTextRequest();
            req.hintMaxChars = length;
            ExtractedText et = ic.getExtractedText(req, 0);
            if (et == null || et.startOffset < 0 || et.selectionStart < 0
                    || et.selectionStart != et.selectionEnd) {
                return false;
            }
            return applyComposingRegion(ic, et.startOffset + et.selectionStart, length);
        });
    }

    @Override
    public boolean deleteSurroundingText(int beforeLength, int afterLength) {
        return runIc(ic -> ic.deleteSurroundingText(
                Math.max(0, beforeLength), Math.max(0, afterLength)));
    }

    @Override
    public boolean sendKeyDownUp(int keyCode) {
        return sendKeyEventPair(keyCode, 0);
    }

    @Override
    public boolean performEditAction(int editAction) {
        int actionId = resolveContextMenuAction(editAction);
        return actionId != 0 && runIc(ic -> ic.performContextMenuAction(actionId));
    }

    @Override
    public boolean moveCursor(int direction, boolean select) {
        int keyCode = resolveDirectionKeyCode(direction);
        return keyCode != KeyEvent.KEYCODE_UNKNOWN
                && sendKeyEventPair(keyCode, select ? SHIFT_SELECT_META : 0);
    }

    @Override
    public boolean shouldRefreshCandidates() {
        EditorInfo info = service.getCurrentInputEditorInfo();
        return ImeServiceHelper.hasRealTextEditor(info)
                && !ImeServiceHelper.isPassiveFilterEditor(info)
                && service.isInputViewShown();
    }

    @Override public void updateCandidates(List<Candidate> candidates) {
        if (candidateBar != null) candidateBar.updateCandidates(candidates);
    }

    @Override public void updateModeBadge(boolean koMode, String modifierBadge) {
        if (candidateBar != null) candidateBar.updateModeBadge(koMode, modifierBadge);
    }

    @Override public void togglePanel(PanelType panel) {
        if (candidateBar != null) candidateBar.togglePanel(panel);
    }

    @Override public void closePanels() { if (candidateBar != null) candidateBar.closePanels(); }

    @Override public boolean isPanelOpen() {
        return candidateBar != null && candidateBar.isAnyPanelOpen();
    }

    @Override
    public void launchVoiceInput() {
        InputMethodManager imm = service.getSystemService(InputMethodManager.class);
        if (imm == null) {
            showToast(service.getString(R.string.voice_unavailable));
            return;
        }
        if (ImeServiceHelper.switchToEnabledVoiceIme(service, imm)) return;
        showToast(service.getString(R.string.voice_unavailable));
        imm.showInputMethodPicker();
    }

    @Override
    public void showToast(String message) {
        if (message == null || message.isEmpty()) return;
        if (activeToast != null) activeToast.cancel();
        activeToast = Toast.makeText(service, message, Toast.LENGTH_SHORT);
        activeToast.show();
    }

    private boolean applyComposingRegion(InputConnection ic, int cursor, int length) {
        boolean applied = cursor >= length && ic.setComposingRegion(cursor - length, cursor);
        if (applied) sessionVerified = true;
        return applied;
    }

    private boolean runIc(Predicate<InputConnection> action) {
        InputConnection ic = service.getCurrentInputConnection();
        if (ic == null) return false;
        try {
            return action.test(ic);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private boolean sendKeyEventPair(int keyCode, int metaState) {
        return runIc(ic -> {
            long now = SystemClock.uptimeMillis();
            KeyEvent down = new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, metaState,
                    KeyCharacterMap.VIRTUAL_KEYBOARD, 0, SYNTHETIC_KEY_FLAGS);
            KeyEvent up = new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, metaState,
                    KeyCharacterMap.VIRTUAL_KEYBOARD, 0, SYNTHETIC_KEY_FLAGS);
            boolean downOk = ic.sendKeyEvent(down);
            boolean upOk = ic.sendKeyEvent(up);
            return downOk && upOk;
        });
    }

    private static int resolveContextMenuAction(int editAction) {
        switch (editAction) {
            case EDIT_SELECT_ALL: return android.R.id.selectAll;
            case EDIT_COPY: return android.R.id.copy;
            case EDIT_CUT: return android.R.id.cut;
            case EDIT_PASTE: return android.R.id.paste;
            case EDIT_UNDO: return android.R.id.undo;
            default: return 0;
        }
    }

    private static int resolveDirectionKeyCode(int direction) {
        switch (direction) {
            case DIR_UP: return KeyEvent.KEYCODE_DPAD_UP;
            case DIR_DOWN: return KeyEvent.KEYCODE_DPAD_DOWN;
            case DIR_LEFT: return KeyEvent.KEYCODE_DPAD_LEFT;
            case DIR_RIGHT: return KeyEvent.KEYCODE_DPAD_RIGHT;
            default: return KeyEvent.KEYCODE_UNKNOWN;
        }
    }
}
