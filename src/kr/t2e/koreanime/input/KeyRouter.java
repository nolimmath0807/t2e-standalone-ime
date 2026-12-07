// 물리 키 이벤트를 한글 오토마타, 모디파이어, 단축키, 추천단어 세션으로 라우팅하는 핵심 입력 제어기
package kr.t2e.koreanime.input;

import static kr.t2e.koreanime.input.T2eKeyMap.*;

import kr.t2e.koreanime.dict.SuggestionEngine;
import kr.t2e.koreanime.hangul.HangulAutomata;
import kr.t2e.koreanime.hangul.HangulState;
import kr.t2e.koreanime.settings.ImeConfig;

/** 안드로이드 의존성 없이 T2E 물리 키보드의 키 입력을 처리하고 InputBridge를 갱신한다. */
public class KeyRouter {
    private final HangulAutomata automata = new HangulAutomata();
    private final ModifierState modifiers = new ModifierState();
    private final ShortcutHandler shortcuts = new ShortcutHandler();
    private final ComposingHandoff handoff = new ComposingHandoff();
    private final CandidateSession candidates;
    private ImeConfig config;
    private boolean koMode = true;
    private int heldKeyCode = -1;
    private boolean longPressed, symHeld, symLongTriggered, spaceConsumedByToggle, autoEnglishOverride;

    public KeyRouter(SuggestionEngine engine, ImeConfig initialConfig) {
        this.candidates = new CandidateSession(engine);
        this.config = initialConfig != null ? initialConfig : ImeConfig.defaults();
    }

    public boolean onKeyDown(KeyInput key, InputBridge bridge) {
        if (key == null || bridge == null || !bridge.hasConnection()) return false;
        if (!bridge.isSessionResponsive()) { resetStaleSession(); return false; }
        int code = key.keyCode(), scan = key.scanCode(), repeat = key.repeatCount();
        long time = key.eventTime();

        if (isShiftKey(code)) { modifiers.onShiftDown(time); updateBadge(bridge); return true; }
        if (isAltKey(code)) { modifiers.onAltDown(time); updateBadge(bridge); return true; }
        if (isFnKey(code, scan)) { modifiers.onFnDown(time); updateBadge(bridge); return true; }
        if (isSymKey(code, scan)) {
            if (repeat == 0) { symHeld = true; symLongTriggered = false; }
            else if (config.symLongPressVoice() && !symLongTriggered) triggerSymVoice(bridge);
            return true;
        }

        int meta = key.metaState();
        boolean fnHeld = modifiers.isFnHeld(), hwCtrl = (meta & META_CTRL_MASK) != 0;
        boolean shiftActive = modifiers.isShiftActive(meta), altActive = modifiers.isAltActive(meta);
        boolean ctrlActive = hwCtrl || (config.fnAsCtrl() && fnHeld), metaActive = (meta & META_META_MASK) != 0;

        ImeConfig.ToggleKey tk = config.toggleKey();
        boolean langSpaceToggle = code == KEYCODE_SPACE && (
                (!ctrlActive && ((tk == ImeConfig.ToggleKey.ALT_SPACE && altActive)
                        || (tk == ImeConfig.ToggleKey.SHIFT_SPACE && shiftActive)))
                || (tk == ImeConfig.ToggleKey.CTRL_SPACE
                        && (hwCtrl || (ctrlActive && !candidates.hasCandidates()))));
        if (langSpaceToggle) {
            if (repeat == 0) {
                modifiers.markUsedWithKey(); modifiers.consumeOneShots();
                toggleLanguage(bridge); spaceConsumedByToggle = true;
            }
            return true;
        }
        if (code == KEYCODE_SPACE && spaceConsumedByToggle && repeat > 0) return true;

        if (bridge.isPasswordField()) { finishComposing(bridge); if (candidates.hasCandidates()) candidates.clear(bridge); }
        boolean effectiveKo = isEffectiveKoMode(bridge);

        if (candidates.hasCandidates() && repeat == 0 && trySelectCandidateByKey(
                code, fnHeld, shiftActive, altActive, hwCtrl, ctrlActive, effectiveKo, bridge)) return true;
        if (ctrlActive && isCtrlShortcutKey(code)) {
            finishComposing(bridge); candidates.clear(bridge);
            if (shortcuts.handleCtrlShortcut(key, fnHeld, shiftActive, config, bridge)) {
                modifiers.markUsedWithKey(); updateBadge(bridge); return true;
            }
        }

        boolean plain = !altActive && !ctrlActive && !fnHeld && !metaActive;
        boolean willEditComposing = effectiveKo && plain
                && ((code == KEYCODE_DEL && !shiftActive)
                    || (isLetterKey(code) && (repeat == 0
                        || (config.longPressDouble() && heldKeyCode == code && !longPressed))));
        if (isStaleSync(bridge, willEditComposing)) return false;

        if (altActive && !ctrlActive && !metaActive && isLetterKey(code)) {
            finishComposing(bridge); shortcuts.clearSpaceTap();
            char altChar = altCharForKeyCode(code);
            if (altChar != 0 && !bridge.commitText(String.valueOf(altChar))) return false;
            finishModifierUse(bridge); return true;
        }
        if (code == KEYCODE_DEL) {
            shortcuts.clearSpaceTap();
            if (effectiveKo && plain && !shiftActive && automata.isComposing()) {
                clearHeld();
                HangulState backup = automata.snapshot();
                automata.backspace();
                if (!applyAutomata(bridge)) automata.restore(backup); else refreshCandidates(bridge);
                return true;
            }
            finishComposing(bridge); candidates.clear(bridge); return false;
        }
        if (code == KEYCODE_ESCAPE && plain) {
            if (automata.isComposing() || bridge.isPanelOpen()) {
                finishComposing(bridge); candidates.clear(bridge); bridge.closePanels(); shortcuts.clearSpaceTap();
                return true;
            }
            return false;
        }
        char latin = keyCodeToLowerLatin(code);
        if (latin != 0 && plain) return handleLetter(code, latin, repeat, time, effectiveKo, shiftActive, bridge);
        if (code == KEYCODE_SPACE && plain) {
            finishComposing(bridge); candidates.recordWordBeforeBoundary(bridge);
            if (!(repeat == 0 && shortcuts.handleSpaceDoubleTap(time, config, bridge))) {
                if (repeat > 0) shortcuts.clearSpaceTap();
                if (!bridge.commitText(" ")) return false;
            }
            candidates.clear(bridge); return true;
        }
        finishComposing(bridge);
        if (code == KEYCODE_ENTER) { candidates.recordWordBeforeBoundary(bridge); candidates.clear(bridge); }
        shortcuts.clearSpaceTap(); return false;
    }

    public boolean onKeyUp(KeyInput key, InputBridge bridge) {
        if (key == null || bridge == null || !bridge.hasConnection()) return false;
        int code = key.keyCode(), scan = key.scanCode();
        long time = key.eventTime();
        if (isShiftKey(code)) { modifiers.onShiftUp(time); updateBadge(bridge); return true; }
        if (isAltKey(code)) { modifiers.onAltUp(time); updateBadge(bridge); return true; }
        if (isFnKey(code, scan)) {
            if (modifiers.onFnUp(time) && config.toggleKey() == ImeConfig.ToggleKey.FN_KEY) toggleLanguage(bridge);
            else updateBadge(bridge);
            return true;
        }
        if (isSymKey(code, scan)) {
            boolean shouldToggle = symHeld && !symLongTriggered;
            symHeld = symLongTriggered = false;
            if (shouldToggle) { finishComposing(bridge); bridge.togglePanel(InputBridge.PanelType.SYMBOL); }
            return true;
        }
        if (code == KEYCODE_SPACE && spaceConsumedByToggle) { spaceConsumedByToggle = false; return true; }
        if (code == heldKeyCode) clearHeld();
        return false;
    }

    public void onKeyCanceled(int keyCode, int scanCode, InputBridge bridge) {
        if (isShiftKey(keyCode) || isAltKey(keyCode) || isFnKey(keyCode, scanCode)) clearModifiers(bridge);
        if (isSymKey(keyCode, scanCode)) symHeld = symLongTriggered = false;
        if (keyCode == KEYCODE_SPACE) spaceConsumedByToggle = false;
        if (keyCode == heldKeyCode) clearHeld();
    }

    public boolean onKeyLongPress(int keyCode, int scanCode, InputBridge bridge) {
        if (bridge == null || !bridge.hasConnection() || !bridge.isSessionResponsive()) return false;
        if (isSymKey(keyCode, scanCode)) {
            if (config.symLongPressVoice() && !symLongTriggered) { triggerSymVoice(bridge); return true; }
            return false;
        }
        if (isEffectiveKoMode(bridge) && config.longPressDouble() && heldKeyCode == keyCode && !longPressed) {
            if (isStaleSync(bridge, true) || !automata.isComposing()) return false;
            longPressed = true; return promoteLongPress(bridge);
        }
        return false;
    }

    public boolean selectCandidate(int index, InputBridge bridge) {
        if (bridge == null || !bridge.hasConnection() || !bridge.isSessionResponsive()) return false;
        if (isStaleSync(bridge, false)) return false;
        boolean ok = candidates.commitCandidate(index, bridge, automata, isEffectiveKoMode(bridge), config);
        if (ok) { clearHeld(); shortcuts.clearSpaceTap(); updateBadge(bridge); }
        return ok;
    }

    public void toggleLanguage(InputBridge bridge) {
        finishComposing(bridge);
        if (bridge != null && !bridge.isPasswordField() && isAutoEnglishActive(bridge)) {
            autoEnglishOverride = true; koMode = true;
        } else { koMode = !koMode; }
        shortcuts.clearSpaceTap(); candidates.clear(bridge);
        if (bridge != null) {
            updateBadge(bridge);
            if (config.showLangToast()) bridge.showToast(isEffectiveKoMode(bridge) ? "한글" : "EN");
        }
    }

    public void commitDirectText(String text, InputBridge bridge) {
        if (bridge == null || !bridge.hasConnection() || text == null || text.isEmpty()) return;
        finishComposing(bridge); shortcuts.clearSpaceTap();
        bridge.commitText(text); candidates.clear(bridge);
    }

    public void updateConfig(ImeConfig config, InputBridge bridge) {
        this.config = config != null ? config : ImeConfig.defaults();
        if (bridge != null) { updateBadge(bridge); refreshCandidates(bridge); }
    }

    public void onStartInput(InputBridge bridge) { handoff.clear(); resetSession(bridge); }
    public void onStartInput(InputBridge bridge, long nowMs) {
        resetSession(bridge);
        if (handoff.tryRestoreOnStart(automata, bridge, isEffectiveKoMode(bridge), nowMs)) refreshCandidates(bridge);
    }
    public void onFinishInput(InputBridge bridge) { handoff.clear(); resetSession(bridge); }
    public void onFinishInput(InputBridge bridge, long nowMs) { handoff.capture(automata, nowMs); resetSession(bridge); }
    public void clearModifiers(InputBridge bridge) { handoff.clear(); modifiers.reset(); if (bridge != null) updateBadge(bridge); }
    public void onSelectionChanged(InputBridge bridge) {
        if (bridge != null && bridge.hasConnection() && automata.isComposing()
                && (isStaleSync(bridge, false) || !automata.isComposing())) candidates.clear(bridge);
    }
    public boolean isEffectiveKoMode(InputBridge bridge) {
        return (bridge == null || !bridge.isPasswordField()) && !isAutoEnglishActive(bridge) && koMode;
    }
    public boolean isKoMode() { return koMode; }
    public ModifierState modifiers() { return modifiers; }
    public ImeConfig config() { return config; }
    public CandidateSession candidateSession() { return candidates; }

    private boolean trySelectCandidateByKey(int code, boolean fnHeld, boolean shiftActive,
            boolean altActive, boolean hwCtrl, boolean ctrlActive, boolean effectiveKo, InputBridge bridge) {
        int index = -1;
        boolean usedAlt = false;
        if (code == KEYCODE_TAB && !shiftActive && !altActive && !ctrlActive && !fnHeld) index = 0;
        else if (fnHeld && !hwCtrl && !altActive) index = (code == KEYCODE_SPACE) ? 0 : candidateIndexForWer(code);
        else if (altActive && !ctrlActive) {
            index = candidateIndexForDigit(code);
            if (index < 0 && config.altWerCandidateSelect()) index = candidateIndexForWer(code);
            usedAlt = index >= 0;
        }
        if (index < 0 || index >= candidates.current().size()) return false;
        modifiers.markUsedWithKey(); if (usedAlt) modifiers.consumeOneShots();
        candidates.commitCandidate(index, bridge, automata, effectiveKo, config);
        clearHeld(); shortcuts.clearSpaceTap(); updateBadge(bridge); return true;
    }

    private boolean handleLetter(int code, char latin, int repeat, long eventTime,
            boolean effectiveKo, boolean shiftActive, InputBridge bridge) {
        shortcuts.clearSpaceTap();
        if (effectiveKo) {
            if (repeat > 0) {
                if (config.longPressDouble() && heldKeyCode == code && !longPressed) { longPressed = true; promoteLongPress(bridge); }
                return true;
            }
            heldKeyCode = code; longPressed = false;
            if (!automata.isComposing()) handoff.tryRestore(automata, bridge, true, eventTime);
            handoff.clear();
            HangulState backup = automata.snapshot();
            automata.input(latin, shiftActive, config.doubleTapConsonant(), eventTime);
            if (!applyAutomata(bridge)) { automata.restore(backup); clearHeld(); return false; }
        } else {
            finishComposing(bridge);
            if (!bridge.commitText(String.valueOf(shiftActive ? (char) (latin - ('a' - 'A')) : latin))) return false;
        }
        finishModifierUse(bridge); return true;
    }

    private boolean promoteLongPress(InputBridge bridge) {
        HangulState backup = automata.snapshot();
        if (!automata.shiftLast()) return false;
        if (!applyAutomata(bridge)) { automata.restore(backup); return false; }
        refreshCandidates(bridge); return true;
    }

    private boolean applyAutomata(InputBridge bridge) {
        String committed = automata.takeCommitted(), composing = automata.composing();
        if (committed.isEmpty()) return composing.isEmpty() ? bridge.commitText("") : bridge.setComposingText(composing);
        return composing.isEmpty() ? bridge.commitText(committed) : bridge.commitAndCompose(committed, composing);
    }

    private boolean isStaleSync(InputBridge bridge, boolean reassert) {
        if (!automata.isComposing()) return false;
        String comp = automata.composing(), before = bridge.getTextBeforeCursor(comp.length());
        if (before == null) { resetStaleSession(); return true; }
        if (before.endsWith(comp)) { if (reassert) bridge.reassertComposingRegion(comp.length()); }
        else finishComposing(bridge);
        return false;
    }

    private void finishComposing(InputBridge bridge) {
        handoff.clear();
        if (automata.isComposing()) {
            automata.reset();
            if (bridge != null && bridge.hasConnection()) bridge.finishComposingText();
        }
        clearHeld();
    }

    private void resetSession(InputBridge bridge) {
        automata.reset(); modifiers.reset(); clearHeld();
        symHeld = symLongTriggered = spaceConsumedByToggle = autoEnglishOverride = false;
        shortcuts.clearSpaceTap(); candidates.clear(bridge); if (bridge != null) updateBadge(bridge);
    }

    private void resetStaleSession() { automata.reset(); clearHeld(); handoff.clear(); }
    private void triggerSymVoice(InputBridge bridge) { symLongTriggered = true; finishComposing(bridge); bridge.closePanels(); bridge.launchVoiceInput(); }
    private void finishModifierUse(InputBridge bridge) { modifiers.markUsedWithKey(); modifiers.consumeOneShots(); updateBadge(bridge); refreshCandidates(bridge); }
    private boolean isAutoEnglishActive(InputBridge bridge) { return !autoEnglishOverride && config.autoEnglishOnEmailUrl() && bridge != null && bridge.isAutoEnglishField(); }
    private void clearHeld() { heldKeyCode = -1; longPressed = false; }
    private void updateBadge(InputBridge bridge) { bridge.updateModeBadge(isEffectiveKoMode(bridge), modifiers.formatBadge()); }
    public void refreshCandidates(InputBridge bridge) { if (bridge != null) candidates.refresh(bridge, isEffectiveKoMode(bridge), config); }
}
