// 추천단어 줄, 숫자 줄, 빠른 기호·툴바 및 인라인 보조 패널을 통합 관리하는 뷰
package kr.t2e.koreanime.ui;

import android.content.Context;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;
import kr.t2e.koreanime.R;
import kr.t2e.koreanime.dict.Candidate;
import kr.t2e.koreanime.input.FieldContext;
import kr.t2e.koreanime.input.InputBridge;
import kr.t2e.koreanime.settings.ImeConfig;
import kr.t2e.koreanime.settings.UiTheme;

/** 3층 후보·숫자·빠른 기호 바와 클립보드·기호·자동 숫자패드 인라인 패널을 관리하는 뷰. */
public class CandidateBarView extends LinearLayout {

    /** 후보 바 및 인라인 패널 사용자 이벤트를 전달받는 리스너. */
    public interface Listener {
        void onCandidateClick(int index);
        void onToggleLanguage();
        void onClearModifiers();
        void onInsertDirect(String text);
        void onSendKey(int keyCode);
        void onEditAction(int editAction);
        void onMoveCursor(int direction);
        void onDeleteClipAt(int index);
        void onClearClips();
        void onVoiceClick();
        void onSettingsClick();
        void onPanelVisibilityChanged(boolean panelOpen);
    }

    private final FrameLayout panelContainer;
    private final View barRoot, barTopBorder, candDivider, numberDivider, mainDivider;
    private final View candidateRow, candidateRowInner, mainBar;
    private final TextView langBadgeView, modBadgeView, clipboardButton, symbolButton, voiceButton, settingsButton;
    private final TextView[] candidateViews;
    private final QuickStripHelper quickStrip;
    private final ClipboardPanelView clipboardPanel;
    private final SymbolPanelView symbolPanel;
    private final NumberPadView numberPad;

    private Listener listener;
    private InputBridge.PanelType openPanel = InputBridge.PanelType.NONE;
    private FieldContext.FieldKind fieldKind = FieldContext.FieldKind.GENERAL;
    private ImeConfig currentConfig = ImeConfig.defaults();
    private ImeConfig.BarSize appliedBarSize;
    private UiTheme.Palette palette = UiTheme.resolve(UiTheme.Spec.defaults()), appliedPalette;
    private String lastModifierBadge = "";
    private boolean hapticEnabled = true, numberPadOpen = false;
    private int lastCandidateCount = 0;

    /** 후보 바 3층 레이아웃과 인라인 보조 패널을 초기화한다. */
    public CandidateBarView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        LayoutInflater.from(context).inflate(R.layout.view_candidate_bar, this, true);

        barRoot = findViewById(R.id.bar_root); barTopBorder = findViewById(R.id.bar_top_border);
        candDivider = findViewById(R.id.cand_divider); numberDivider = findViewById(R.id.number_divider);
        mainDivider = findViewById(R.id.main_divider); panelContainer = findViewById(R.id.panel_container);
        candidateRow = findViewById(R.id.candidate_row); candidateRowInner = findViewById(R.id.candidate_row_inner);
        mainBar = findViewById(R.id.main_bar);
        langBadgeView = findViewById(R.id.btn_lang_badge); modBadgeView = findViewById(R.id.tv_mod_badge);
        candidateViews = new TextView[] {
                findViewById(R.id.cand_0), findViewById(R.id.cand_1), findViewById(R.id.cand_2) };
        clipboardButton = findViewById(R.id.btn_clipboard); symbolButton = findViewById(R.id.btn_symbol);
        voiceButton = findViewById(R.id.btn_voice); settingsButton = findViewById(R.id.btn_settings);

        quickStrip = new QuickStripHelper(context, findViewById(R.id.number_row_wrap),
                findViewById(R.id.number_row), findViewById(R.id.quick_symbol_row), this::notifyInsertDirect);
        clipboardPanel = new ClipboardPanelView(context);
        symbolPanel = new SymbolPanelView(context);
        numberPad = new NumberPadView(context);

        bindBarActions(); bindPanelListeners();
        refreshQuickStrip(); updateCandidates(null);
        applyHaptic(true); applyBarSize(currentConfig.barSize()); applyTheme(palette);
    }

    /** 후보 바 및 인라인 패널 이벤트를 수신할 리스너를 등록한다. */
    public void setListener(Listener listener) { this.listener = listener; }

    /** 추천단어 후보 목록을 최대 3칸에 반영하고 후보 줄 가시성을 갱신한다. */
    public void updateCandidates(List<Candidate> candidates) {
        int count = candidates != null ? candidates.size() : 0;
        int visibleCount = 0;
        for (int i = 0; i < candidateViews.length; i++) {
            TextView slot = candidateViews[i];
            Candidate candidate = i < count ? candidates.get(i) : null;
            if (candidate != null && !candidate.display().isEmpty()) {
                slot.setText(candidate.display());
                slot.setVisibility(VISIBLE);
                slot.setClickable(true);
                visibleCount++;
            } else {
                slot.setText("");
                slot.setVisibility(INVISIBLE);
                slot.setClickable(false);
            }
        }
        lastCandidateCount = visibleCount;
        updateCandidateRowVisibility();
    }

    /** 입력란 맥락과 IME 설정을 반영해 햅틱·크기·테마·숫자패드·빠른 기호·후보 줄을 갱신한다. */
    public void applyFieldContext(
            FieldContext.FieldKind kind, ImeConfig config, boolean autoOpenNumberPad) {
        fieldKind = kind != null ? kind : FieldContext.FieldKind.GENERAL;
        currentConfig = config != null ? config : ImeConfig.defaults();
        applyHaptic(currentConfig.hapticFeedback());
        applyBarSize(currentConfig.barSize());
        applyTheme(UiTheme.resolve(currentConfig.themeSpec()));
        if (autoOpenNumberPad && FieldContext.shouldAutoShowNumberPad(fieldKind)) showNumberPad(fieldKind);
        else if (!FieldContext.shouldAutoShowNumberPad(fieldKind) && numberPadOpen) closePanels();
        refreshQuickStrip();
        updateCandidateRowVisibility();
    }

    /** 후보 바와 모든 하위 인라인 패널에 햅틱 피드백 활성 여부를 전파한다. */
    public void applyHaptic(boolean enabled) {
        hapticEnabled = enabled;
        quickStrip.setHapticEnabled(enabled); numberPad.setHapticEnabled(enabled);
        symbolPanel.setHapticEnabled(enabled); clipboardPanel.setHapticEnabled(enabled);
    }

    /** 바 크기 프리셋에 맞춰 후보 줄·메인 바·배지·빠른 기호·숫자패드 치수를 갱신한다. */
    public void applyBarSize(ImeConfig.BarSize size) {
        ImeConfig.BarSize s = size != null ? size : ImeConfig.BarSize.STANDARD;
        if (s == appliedBarSize) return;
        appliedBarSize = s;
        UiFeedback.setViewHeightDp(candidateRowInner, s.candidateRowHeightDp());
        for (TextView slot : candidateViews) {
            UiFeedback.setViewHeightDp(slot, s.candidateButtonHeightDp());
            slot.setTextSize(TypedValue.COMPLEX_UNIT_SP, s.candidateTextSp());
        }
        UiFeedback.setViewHeightDp(mainBar, s.mainBarHeightDp());
        UiFeedback.setViewHeightDp(langBadgeView, s.quickSymbolHeightDp());
        langBadgeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, s.candidateTextSp() - 1f);
        UiFeedback.setViewHeightDp(modBadgeView, s.quickSymbolHeightDp() - 6);
        modBadgeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, s.candidateTextSp() - 3f);
        quickStrip.applyBarSize(s);
        numberPad.applyBarSize(s);
    }

    /** 바 본체·배지·후보 칸·툴바 및 4개 하위 패널에 테마 팔레트를 즉시 적용한다. */
    public void applyTheme(UiTheme.Palette nextPalette) {
        UiTheme.Palette p = nextPalette != null ? nextPalette : UiTheme.resolve(UiTheme.Spec.defaults());
        if (p.equals(appliedPalette)) return;
        palette = p; appliedPalette = p;
        Context ctx = getContext();
        setBackgroundColor(p.bgBar()); barRoot.setBackgroundColor(p.bgBar());
        panelContainer.setBackgroundColor(p.bgPanel()); barTopBorder.setBackgroundColor(p.borderSubtle());
        int div = p.divider();
        candDivider.setBackgroundColor(div); numberDivider.setBackgroundColor(div); mainDivider.setBackgroundColor(div);
        for (TextView slot : candidateViews) {
            slot.setBackground(ThemeStyler.keyDrawable(ctx, p, 4));
            slot.setTextColor(p.textPrimary());
        }
        langBadgeView.setBackground(ThemeStyler.keyDrawable(ctx, p, 4));
        langBadgeView.setTextColor(p.accentText());
        ThemeStyler.applyModifierBadge(ctx, modBadgeView, lastModifierBadge, p);
        voiceButton.setTextColor(p.textSecondary()); settingsButton.setTextColor(p.textSecondary());
        updateToolbarHighlight();
        quickStrip.applyTheme(p); clipboardPanel.applyTheme(p);
        symbolPanel.applyTheme(p); numberPad.applyTheme(p);
    }

    /** 한/영 언어 배지와 보조키 상태 배지 스타일을 갱신한다. */
    public void updateModeBadge(boolean koMode, String modifierBadge) {
        langBadgeView.setText(koMode ? R.string.badge_ko : R.string.badge_en);
        lastModifierBadge = modifierBadge != null ? modifierBadge : "";
        ThemeStyler.applyModifierBadge(getContext(), modBadgeView, lastModifierBadge, palette);
    }

    /** 클립보드 패널에 표시할 최근 복사 항목 목록을 갱신한다. */
    public void updateClipboardItems(List<String> items) { clipboardPanel.render(items); }

    /** 기호 패널의 내 기호 탭에 표시할 사용자 기호 목록을 갱신한다. */
    public void updateCustomSymbols(List<String> symbols) { symbolPanel.setCustomSymbols(symbols); }

    /** 지정한 인라인 패널을 열거나 이미 같은 패널이 열려 있으면 닫는다. */
    public void togglePanel(InputBridge.PanelType panel) {
        if (panel == null || panel == InputBridge.PanelType.NONE || panel == openPanel) {
            closePanels();
            return;
        }
        View targetPanel = (panel == InputBridge.PanelType.CLIPBOARD) ? clipboardPanel : symbolPanel;
        numberPadOpen = false;
        openPanel = panel;
        attachPanelView(targetPanel);
        updateToolbarHighlight();
        refreshQuickStrip();
        if (listener != null) listener.onPanelVisibilityChanged(true);
    }

    /** 열려 있는 인라인 패널과 숫자패드를 닫고 상태가 바뀐 경우 리스너에 알린다. */
    public void closePanels() {
        boolean wasOpen = (openPanel != InputBridge.PanelType.NONE) || numberPadOpen;
        openPanel = InputBridge.PanelType.NONE;
        numberPadOpen = false;
        panelContainer.removeAllViews();
        panelContainer.setVisibility(GONE);
        updateToolbarHighlight();
        refreshQuickStrip();
        if (wasOpen && listener != null) listener.onPanelVisibilityChanged(false);
    }

    /** 현재 열려 있는 툴바 인라인 패널 유형을 반환한다. */
    public InputBridge.PanelType openPanelType() { return openPanel; }

    /** 툴바 패널 또는 자동 숫자패드가 열려 있는지 여부를 반환한다. */
    public boolean isAnyPanelOpen() { return openPanel != InputBridge.PanelType.NONE || numberPadOpen; }

    private void showNumberPad(FieldContext.FieldKind kind) {
        openPanel = InputBridge.PanelType.NONE;
        numberPadOpen = true;
        numberPad.setFieldKind(kind);
        attachPanelView(numberPad);
        updateToolbarHighlight();
        refreshQuickStrip();
        if (listener != null) listener.onPanelVisibilityChanged(true);
    }

    private void attachPanelView(View panel) {
        panelContainer.removeAllViews();
        panelContainer.addView(panel, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        panelContainer.setVisibility(VISIBLE);
    }

    private void refreshQuickStrip() {
        quickStrip.applyFieldContext(fieldKind, currentConfig.showNumberRow(),
                currentConfig.showQuickSymbolRow(), numberPadOpen);
    }

    private void updateCandidateRowVisibility() {
        candidateRow.setVisibility((currentConfig.showCandidateBar() && lastCandidateCount > 0) ? VISIBLE : GONE);
    }

    private void notifyInsertDirect(String text) { if (listener != null) listener.onInsertDirect(text); }

    private void notifySendKey(int keyCode) { if (listener != null) listener.onSendKey(keyCode); }

    private void bindTap(View view, Runnable action) {
        view.setOnClickListener(v -> { UiFeedback.tap(v, hapticEnabled); action.run(); });
    }

    private void bindBarActions() {
        bindTap(langBadgeView, () -> { if (listener != null) listener.onToggleLanguage(); });
        bindTap(modBadgeView, () -> { if (listener != null) listener.onClearModifiers(); });
        for (int i = 0; i < candidateViews.length; i++) {
            final int index = i;
            bindTap(candidateViews[i], () -> { if (listener != null) listener.onCandidateClick(index); });
        }
        bindTap(clipboardButton, () -> togglePanel(InputBridge.PanelType.CLIPBOARD));
        bindTap(symbolButton, () -> togglePanel(InputBridge.PanelType.SYMBOL));
        bindTap(voiceButton, () -> { if (listener != null) listener.onVoiceClick(); });
        bindTap(settingsButton, () -> { if (listener != null) listener.onSettingsClick(); });
    }

    private void bindPanelListeners() {
        clipboardPanel.setListener(new ClipboardPanelView.Listener() {
            @Override public void onPaste(String text) { notifyInsertDirect(text); }
            @Override public void onDeleteAt(int index) { if (listener != null) listener.onDeleteClipAt(index); }
            @Override public void onClearAll() { if (listener != null) listener.onClearClips(); }
            @Override public void onClose() { closePanels(); }
        });
        symbolPanel.setListener(new SymbolPanelView.Listener() {
            @Override public void onInsert(String text) { notifyInsertDirect(text); }
            @Override public void onEditAction(int editAction) { if (listener != null) listener.onEditAction(editAction); }
            @Override public void onMoveCursor(int direction) { if (listener != null) listener.onMoveCursor(direction); }
            @Override public void onClose() { closePanels(); }
        });
        numberPad.setListener(new NumberPadView.Listener() {
            @Override public void onInsert(String text) { notifyInsertDirect(text); }
            @Override public void onDelete() { notifySendKey(KeyEvent.KEYCODE_DEL); }
            @Override public void onEnter() { notifySendKey(KeyEvent.KEYCODE_ENTER); }
            @Override public void onClose() { closePanels(); }
        });
    }

    private void updateToolbarHighlight() {
        int active = palette.accentText(), inactive = palette.textSecondary();
        clipboardButton.setTextColor(openPanel == InputBridge.PanelType.CLIPBOARD ? active : inactive);
        symbolButton.setTextColor(openPanel == InputBridge.PanelType.SYMBOL ? active : inactive);
    }
}
