// T2E 물리 키보드 한글 IME의 생명주기와 입력·후보 바·사전·테마를 통합하는 Android 서비스
package kr.t2e.koreanime;

import android.content.SharedPreferences;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethod;
import java.util.List;
import kr.t2e.koreanime.clipboard.ClipboardHistory;
import kr.t2e.koreanime.clipboard.ClipboardMonitor;
import kr.t2e.koreanime.dict.BuiltInDictionary;
import kr.t2e.koreanime.dict.ShortcutDictionary;
import kr.t2e.koreanime.dict.SuggestionEngine;
import kr.t2e.koreanime.dict.UserDictionary;
import kr.t2e.koreanime.input.FieldContext;
import kr.t2e.koreanime.input.KeyInput;
import kr.t2e.koreanime.input.KeyRouter;
import kr.t2e.koreanime.input.T2eKeyMap;
import kr.t2e.koreanime.settings.ImeConfig;
import kr.t2e.koreanime.settings.ImePrefs;
import kr.t2e.koreanime.settings.SettingsActivity;
import kr.t2e.koreanime.settings.UiTheme;
import kr.t2e.koreanime.ui.CandidateBarView;

/** T2E 물리 키보드용 한글 IME 서비스 본체로 입력 라우터, 사전, 클립보드, 후보 바, 윈도우 테마를 조율한다. */
public class T2eImeService extends InputMethodService {

    private static final long PHYSICAL_WAKE_WINDOW_MS = 600L;
    private static final long POST_LAYOUT_WAKE_DELAY_MS = 90L;

    private ImePrefs prefs;
    private UserDictionary userDict;
    private ShortcutDictionary shortcutDict;
    private KeyRouter keyRouter;
    private AndroidInputBridge bridge;
    private ClipboardHistory clipboardHistory;
    private ClipboardMonitor clipboardMonitor;
    private CandidateBarView candidateBar;
    private FieldContext.FieldKind currentFieldKind = FieldContext.FieldKind.GENERAL;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable deferredWakeTask = this::runDeferredWake;
    private long lastPhysicalWakeMs = 0L;

    private final SharedPreferences.OnSharedPreferenceChangeListener prefListener = (sp, key) -> onPreferenceChanged(key);

    @Override public void onCreate() {
        super.onCreate();
        prefs = new ImePrefs(this);
        ImeConfig initialConfig = prefs.loadConfig();
        BuiltInDictionary builtInDict = new BuiltInDictionary();
        ImeServiceHelper.loadBuiltInDictionaries(this, builtInDict);
        userDict = new UserDictionary();
        shortcutDict = new ShortcutDictionary();
        ImeServiceHelper.reloadUserFiles(this, userDict, shortcutDict);
        SuggestionEngine engine = new SuggestionEngine(builtInDict, userDict, shortcutDict);
        keyRouter = new KeyRouter(engine, initialConfig);
        bridge = new AndroidInputBridge(this);
        clipboardHistory = new ClipboardHistory();
        clipboardMonitor = new ClipboardMonitor(this, clipboardHistory);
        clipboardMonitor.setListener(this::dispatchClipboardUpdate);
        clipboardMonitor.start();
        prefs.registerListener(prefListener);
    }

    @Override public boolean onEvaluateInputViewShown() { super.onEvaluateInputViewShown(); return shouldShowInputBar(); }
    @Override public boolean onShowInputRequested(int flags, boolean configChange) { return shouldShowInputBar(); }
    @Override public boolean onEvaluateFullscreenMode() { return false; }
    @Override public View onCreateCandidatesView() { return null; }

    @Override public View onCreateInputView() {
        candidateBar = new CandidateBarView(this);
        bridge.attachBar(candidateBar);
        ImeConfig config = keyRouter.config();
        candidateBar.updateClipboardItems(clipboardHistory.items());
        candidateBar.updateCustomSymbols(config.customSymbols());
        syncBarState(config);
        candidateBar.setListener(createCandidateBarListener());
        applyWindowTheme(config);
        return candidateBar;
    }

    @Override public void onStartInput(EditorInfo attribute, boolean restarting) {
        super.onStartInput(attribute, restarting);
        mainHandler.removeCallbacks(deferredWakeTask);
        currentFieldKind = FieldContext.classify(attribute != null ? attribute.inputType : 0);
        clipboardMonitor.syncLatest();
        bridge.resetSessionProbe(); keyRouter.onStartInput(bridge, SystemClock.uptimeMillis());
        if (candidateBar != null) candidateBar.applyFieldContext(currentFieldKind, keyRouter.config(), false);
        boolean recentWake = isRecentPhysicalWake();
        boolean passiveFilter = ImeServiceHelper.isPassiveFilterEditor(attribute);
        if (!shouldShowInputBar()) {
            if (!recentWake) hideInputBar();
            else updateInputViewShown();
        } else if (passiveFilter && !recentWake) {
            hideInputBar();
        } else if (recentWake) {
            lastPhysicalWakeMs = 0L;
            requestShowBarWithRetry();
        } else {
            updateInputBarVisibility(false);
        }
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        mainHandler.removeCallbacks(deferredWakeTask);
        lastPhysicalWakeMs = 0L;
        currentFieldKind = FieldContext.classify(info != null ? info.inputType : 0);
        ImeConfig config = keyRouter.config();
        keyRouter.refreshCandidates(bridge); if (candidateBar != null) syncBarState(config);
        applyWindowTheme(config);
    }

    @Override public void onFinishInput() {
        super.onFinishInput();
        mainHandler.removeCallbacks(deferredWakeTask);
        ImeServiceHelper.saveUserDictQuietly(this, userDict);
        bridge.closePanels();
        bridge.resetSessionProbe(); if (keyRouter != null) keyRouter.onFinishInput(bridge, SystemClock.uptimeMillis());
    }

    @Override public void onFinishInputView(boolean finishingInput) {
        super.onFinishInputView(finishingInput);
        if (finishingInput) bridge.closePanels();
    }

    @Override public void onUnbindInput() { super.onUnbindInput(); if (bridge != null) bridge.resetSessionProbe(); if (keyRouter != null) keyRouter.onFinishInput(bridge); }

    @Override public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd,
            int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd);
        keyRouter.onSelectionChanged(bridge);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (event != null) {
            if (!ImeServiceHelper.hasRealTextEditor(getCurrentInputEditorInfo())) {
                if (event.getRepeatCount() == 0 && !isInputViewShown()
                        && FieldContext.shouldWakeBarOnKey(keyCode, event.getScanCode(), event.isPrintingKey(), false)) {
                    lastPhysicalWakeMs = SystemClock.uptimeMillis();
                }
                return super.onKeyDown(keyCode, event);
            }
            try {
                if (event.getRepeatCount() == 0
                        && (T2eKeyMap.isSymKey(keyCode, event.getScanCode()) || T2eKeyMap.isLetterKey(keyCode))) {
                    event.startTracking();
                }
                boolean handled = keyRouter.onKeyDown(ImeServiceHelper.toKeyInput(event), bridge);
                wakeInputBarOnPhysicalKey(keyCode, event, handled);
                if (handled) return true;
            } catch (RuntimeException ignored) { if (keyRouter != null) keyRouter.onFinishInput(bridge); }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (event != null) {
            try {
                if (event.isCanceled() || !ImeServiceHelper.hasRealTextEditor(getCurrentInputEditorInfo())) {
                    keyRouter.onKeyCanceled(keyCode, event.getScanCode(), bridge);
                } else if (keyRouter.onKeyUp(ImeServiceHelper.toKeyInput(event), bridge)) return true;
            } catch (RuntimeException ignored) { if (keyRouter != null) keyRouter.onFinishInput(bridge); }
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override public boolean onKeyLongPress(int keyCode, KeyEvent event) {
        if (ImeServiceHelper.hasRealTextEditor(getCurrentInputEditorInfo())) {
            try {
                int scanCode = event != null ? event.getScanCode() : 0;
                if (keyRouter.onKeyLongPress(keyCode, scanCode, bridge)) return true;
            } catch (RuntimeException ignored) { if (keyRouter != null) keyRouter.onFinishInput(bridge); }
        }
        return super.onKeyLongPress(keyCode, event);
    }

    @Override public void onComputeInsets(Insets outInsets) {
        super.onComputeInsets(outInsets);
        if (outInsets != null) outInsets.contentTopInsets = outInsets.visibleTopInsets;
    }

    @Override public void onDestroy() {
        mainHandler.removeCallbacks(deferredWakeTask);
        ImeServiceHelper.saveUserDictQuietly(this, userDict);
        if (clipboardMonitor != null) { clipboardMonitor.setListener(null); clipboardMonitor.stop(); }
        if (prefs != null) prefs.unregisterListener(prefListener);
        if (bridge != null) bridge.attachBar(null);
        super.onDestroy();
    }

    private CandidateBarView.Listener createCandidateBarListener() {
        return new CandidateBarView.Listener() {
            @Override public void onCandidateClick(int index) { keyRouter.selectCandidate(index, bridge); }
            @Override public void onToggleLanguage() { keyRouter.toggleLanguage(bridge); }
            @Override public void onClearModifiers() { keyRouter.clearModifiers(bridge); }
            @Override public void onInsertDirect(String text) { keyRouter.commitDirectText(text, bridge); }
            @Override public void onSendKey(int keyCode) {
                long now = SystemClock.uptimeMillis();
                if (!keyRouter.onKeyDown(KeyInput.down(keyCode, 0, 0, 0, now), bridge)) bridge.sendKeyDownUp(keyCode);
            }
            @Override public void onEditAction(int editAction) { bridge.performEditAction(editAction); }
            @Override public void onMoveCursor(int direction) { bridge.moveCursor(direction, false); }
            @Override public void onDeleteClipAt(int index) {
                if (clipboardHistory.removeAt(index) && candidateBar != null) candidateBar.updateClipboardItems(clipboardHistory.items());
            }
            @Override public void onClearClips() {
                clipboardHistory.clear();
                if (candidateBar != null) candidateBar.updateClipboardItems(clipboardHistory.items());
            }
            @Override public void onVoiceClick() { bridge.closePanels(); bridge.launchVoiceInput(); }
            @Override public void onSettingsClick() { bridge.closePanels(); ImeServiceHelper.openSettingsActivity(T2eImeService.this); }
            @Override public void onPanelVisibilityChanged(boolean panelOpen) {
                if (panelOpen) clipboardMonitor.syncLatest();
                updateInputBarVisibility(panelOpen);
            }
        };
    }

    private void syncBarState(ImeConfig config) {
        candidateBar.applyFieldContext(currentFieldKind, config, true);
        candidateBar.updateModeBadge(keyRouter.isEffectiveKoMode(bridge), keyRouter.modifiers().formatBadge());
        candidateBar.updateCandidates(keyRouter.candidateSession().current());
    }

    private void onPreferenceChanged(String key) {
        if (SettingsActivity.PREF_DICT_RELOAD_TS.equals(key)) ImeServiceHelper.reloadUserFiles(this, userDict, shortcutDict);
        ImeConfig updated = prefs.loadConfig();
        keyRouter.updateConfig(updated, bridge);
        if (candidateBar != null) {
            candidateBar.updateCustomSymbols(updated.customSymbols());
            candidateBar.applyFieldContext(currentFieldKind, updated, false);
        }
        applyWindowTheme(updated);
        if (!FieldContext.shouldShowBar(currentFieldKind, updated, false)) bridge.closePanels();
        updateInputBarVisibility(false);
    }

    private void dispatchClipboardUpdate(List<String> items) {
        CandidateBarView bar = candidateBar;
        if (bar == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) bar.updateClipboardItems(items);
        else bar.post(() -> bar.updateClipboardItems(items));
    }

    private void wakeInputBarOnPhysicalKey(int keyCode, KeyEvent event, boolean handled) {
        if (event.getRepeatCount() != 0 || isInputViewShown()) return;
        if (!FieldContext.shouldWakeBarOnKey(keyCode, event.getScanCode(), event.isPrintingKey(), handled)) return;
        lastPhysicalWakeMs = SystemClock.uptimeMillis();
        if (shouldShowInputBar()) requestShowBarWithRetry();
    }

    private boolean isRecentPhysicalWake() {
        return lastPhysicalWakeMs > 0L && (SystemClock.uptimeMillis() - lastPhysicalWakeMs) <= PHYSICAL_WAKE_WINDOW_MS;
    }

    private void requestShowBarWithRetry() {
        updateInputViewShown();
        requestShowSelf(InputMethod.SHOW_EXPLICIT);
        mainHandler.removeCallbacks(deferredWakeTask);
        mainHandler.postDelayed(deferredWakeTask, POST_LAYOUT_WAKE_DELAY_MS);
    }

    private void runDeferredWake() {
        if (isInputViewShown() || !shouldShowInputBar()) return;
        updateInputViewShown();
        requestShowSelf(InputMethod.SHOW_EXPLICIT);
    }

    private void hideInputBar() {
        if (candidateBar != null && candidateBar.isAnyPanelOpen()) bridge.closePanels();
        if (isInputViewShown()) requestHideSelf(0);
        updateInputViewShown();
    }

    private void applyWindowTheme(ImeConfig config) {
        Window window = getWindow() != null ? getWindow().getWindow() : null;
        ImeServiceHelper.applyImeWindowTheme(window, UiTheme.resolve(config != null ? config.themeSpec() : null));
    }

    private boolean shouldShowInputBar() {
        if (keyRouter == null) return false;
        EditorInfo info = getCurrentInputEditorInfo();
        boolean panelOpen = candidateBar != null && candidateBar.isAnyPanelOpen();
        return ImeServiceHelper.hasRealTextEditor(info)
                && FieldContext.shouldShowBar(currentFieldKind, keyRouter.config(), panelOpen);
    }

    private void updateInputBarVisibility(boolean allowShowSelf) {
        if (!shouldShowInputBar()) { hideInputBar(); return; }
        updateInputViewShown();
        if (allowShowSelf && !isInputViewShown()) requestShowSelf(InputMethod.SHOW_EXPLICIT);
    }
}
