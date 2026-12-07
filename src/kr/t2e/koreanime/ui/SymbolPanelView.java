// 후보 바 하단에 표시되는 기호·숫자·편집·이모지 인라인 패널 뷰
package kr.t2e.koreanime.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import kr.t2e.koreanime.R;
import kr.t2e.koreanime.input.InputBridge;
import kr.t2e.koreanime.settings.ImeConfig;
import kr.t2e.koreanime.settings.UiTheme;

/** 내 기호, 숫자·편집, 기호, 이모지 4개 탭을 전환하는 인라인 패널 뷰. */
public class SymbolPanelView extends LinearLayout {

    public static final int TAB_CUSTOM = 0;
    public static final int TAB_NUM_EDIT = 1;
    public static final int TAB_SYMBOL = 2;
    public static final int TAB_EMOJI = 3;

    private static final int GRID_COLUMNS = 7;
    private static final int CELL_HEIGHT_DP = 40;
    private static final int KEYPAD_HEIGHT_DP = 40;
    private static final int CELL_MARGIN_DP = 2;

    private static final String[] EDIT_LABELS = {"전체", "복사", "잘라", "붙여", "취소"};
    private static final int[] EDIT_ACTIONS = {
            InputBridge.EDIT_SELECT_ALL, InputBridge.EDIT_COPY,
            InputBridge.EDIT_CUT, InputBridge.EDIT_PASTE, InputBridge.EDIT_UNDO
    };

    private static final String[] DIR_LABELS = {"◀", "▲", "▼", "▶"};
    private static final int[] DIR_ACTIONS = {
            InputBridge.DIR_LEFT, InputBridge.DIR_UP, InputBridge.DIR_DOWN, InputBridge.DIR_RIGHT
    };

    private static final String[][] NUM_PAD_ROWS = {
            {"1", "2", "3", "4", "5"},
            {"6", "7", "8", "9", "0"},
            {".", ",", "-", "+", "="},
            {"(", ")", "/", "*", "@"}
    };

    private static final List<String> SYMBOLS = Collections.unmodifiableList(Arrays.asList(
            "(", ")", "[", "]", "{", "}", "~",
            "「", "」", "『", "』", "【", "】", "·",
            "…", "※", "₩", "°", "℃", "™", "©",
            "±", "×", "÷", "≠", "≤", "≥", "∞",
            "←", "→", "↑", "↓", "↔", "★", "☆",
            "①", "②", "③", "④", "⑤", "✓", "♡"
    ));

    private static final List<String> EMOJIS = Collections.unmodifiableList(Arrays.asList(
            "😀", "😁", "😂", "🤣", "😊", "😍", "😎",
            "😢", "😭", "😡", "😱", "🤔", "😴", "🙏",
            "👍", "👎", "👏", "🙌", "👌", "✌️", "💪",
            "❤️", "🧡", "💛", "💚", "💙", "💜", "💔",
            "🎉", "✨", "🔥", "💯", "⭐", "⚡", "💡",
            "☕", "🍺", "🎂", "🎵", "📌", "✅", "❌"
    ));

    /** 기호 패널 사용자 조작 이벤트를 전달받는 리스너. */
    public interface Listener {
        void onInsert(String text);
        void onEditAction(int editAction);
        void onMoveCursor(int direction);
        void onClose();
    }

    private final View rootView;
    private final View dividerView;
    private final TextView closeButton;
    private final TextView[] tabViews;
    private final LinearLayout gridContainer;
    private final int cellHeightPx;
    private final int keypadHeightPx;
    private final int cellMarginPx;

    private UiTheme.Palette palette = UiTheme.resolve(UiTheme.Spec.defaults());
    private Listener listener;
    private List<String> customSymbols;
    private int activeTab = TAB_CUSTOM;
    private boolean hapticEnabled = true;

    /** 기호 패널 레이아웃을 인플레이트하고 탭과 그리드 컨테이너를 초기화한다. */
    public SymbolPanelView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        LayoutInflater.from(context).inflate(R.layout.view_symbol_panel, this, true);

        cellHeightPx = UiFeedback.dpToPx(context, CELL_HEIGHT_DP);
        keypadHeightPx = UiFeedback.dpToPx(context, KEYPAD_HEIGHT_DP);
        cellMarginPx = UiFeedback.dpToPx(context, CELL_MARGIN_DP);

        rootView = findViewById(R.id.symbol_panel_root);
        dividerView = findViewById(R.id.symbol_panel_divider);
        closeButton = findViewById(R.id.btn_sym_close);
        tabViews = new TextView[] {
                findViewById(R.id.tab_custom), findViewById(R.id.tab_num_edit),
                findViewById(R.id.tab_symbol), findViewById(R.id.tab_emoji)
        };
        gridContainer = findViewById(R.id.sym_grid_container);
        customSymbols = ImeConfig.defaults().customSymbols();

        for (int i = 0; i < tabViews.length; i++) {
            final int tabIndex = i;
            tabViews[i].setOnClickListener(v -> {
                UiFeedback.tap(v, hapticEnabled);
                applyTabSelection(tabIndex);
            });
        }
        closeButton.setOnClickListener(v -> {
            UiFeedback.tap(v, hapticEnabled);
            if (listener != null) listener.onClose();
        });

        applyPalette(palette);
    }

    /** 패널 입력 이벤트를 수신할 리스너를 설정한다. */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** 패널 버튼 클릭 시 햅틱 피드백 사용 여부를 설정한다. */
    public void setHapticEnabled(boolean enabled) {
        this.hapticEnabled = enabled;
    }

    /** 사용자 직접 등록 기호·이모지 목록을 갱신하고 내 기호 탭이면 즉시 재렌더링한다. */
    public void setCustomSymbols(List<String> symbols) {
        List<String> sanitized = new ArrayList<>();
        if (symbols != null) {
            for (String symbol : symbols) {
                if (symbol != null && !symbol.isEmpty()) sanitized.add(symbol);
            }
        }
        customSymbols = sanitized.isEmpty()
                ? ImeConfig.defaults().customSymbols()
                : Collections.unmodifiableList(sanitized);
        if (activeTab == TAB_CUSTOM) renderCurrentTab();
    }

    /** 지정 탭 인덱스를 활성화하고 강조 색상과 패널 내용을 갱신한다. */
    public void selectTab(int tabIndex) {
        applyTabSelection(tabIndex);
    }

    /** 팔레트에 맞춰 패널 배경·구분선·닫기 버튼·탭·그리드 색상을 동적으로 갱신한다. */
    public void applyTheme(UiTheme.Palette nextPalette) {
        applyPalette(nextPalette);
    }

    private void applyPalette(UiTheme.Palette nextPalette) {
        UiTheme.Palette p = nextPalette != null ? nextPalette : UiTheme.resolve(UiTheme.Spec.defaults());
        this.palette = p;
        rootView.setBackgroundColor(p.bgPanel());
        dividerView.setBackgroundColor(p.divider());
        closeButton.setTextColor(p.textSecondary());
        applyTabSelection(activeTab);
    }

    private void applyTabSelection(int tabIndex) {
        int normalized = (tabIndex >= TAB_CUSTOM && tabIndex <= TAB_EMOJI) ? tabIndex : TAB_CUSTOM;
        activeTab = normalized;
        for (int i = 0; i < tabViews.length; i++) {
            boolean selected = (i == normalized);
            TextView tab = tabViews[i];
            tab.setBackground(selected ? ThemeStyler.keyDrawable(getContext(), palette, 4) : null);
            tab.setTextColor(selected ? palette.accentText() : palette.textSecondary());
            tab.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        renderCurrentTab();
    }

    private void renderCurrentTab() {
        gridContainer.removeAllViews();
        if (activeTab == TAB_CUSTOM) {
            renderGrid(customSymbols, 17f);
        } else if (activeTab == TAB_NUM_EDIT) {
            renderNumEditTab();
        } else if (activeTab == TAB_SYMBOL) {
            renderGrid(SYMBOLS, 17f);
        } else {
            renderGrid(EMOJIS, 19f);
        }
    }

    private void renderGrid(List<String> items, float textSizeSp) {
        int total = items.size();
        for (int start = 0; start < total; start += GRID_COLUMNS) {
            LinearLayout row = createRowLayout();
            int end = Math.min(start + GRID_COLUMNS, total);
            for (int i = start; i < end; i++) {
                final String value = items.get(i);
                row.addView(createButton(value, textSizeSp, palette.textPrimary(), cellHeightPx,
                        v -> notifyInsert(value)));
            }
            for (int pad = end - start; pad < GRID_COLUMNS; pad++) {
                row.addView(createEmptySpacer(cellHeightPx));
            }
            gridContainer.addView(row);
        }
    }

    private void renderNumEditTab() {
        LinearLayout editRow = createRowLayout();
        for (int i = 0; i < EDIT_LABELS.length; i++) {
            final int action = EDIT_ACTIONS[i];
            editRow.addView(createButton(EDIT_LABELS[i], 13f, palette.accentText(), keypadHeightPx,
                    v -> notifyEditAction(action)));
        }
        gridContainer.addView(editRow);

        LinearLayout dirRow = createRowLayout();
        for (int i = 0; i < DIR_LABELS.length; i++) {
            final int direction = DIR_ACTIONS[i];
            dirRow.addView(createButton(DIR_LABELS[i], 16f, palette.accentText(), keypadHeightPx,
                    v -> notifyMoveCursor(direction)));
        }
        gridContainer.addView(dirRow);

        for (String[] padRow : NUM_PAD_ROWS) {
            LinearLayout row = createRowLayout();
            for (String key : padRow) {
                final String value = key;
                row.addView(createButton(value, 16f, palette.textPrimary(), keypadHeightPx,
                        v -> notifyInsert(value)));
            }
            gridContainer.addView(row);
        }
    }

    private LinearLayout createRowLayout() {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        row.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return row;
    }

    private TextView createButton(
            String label, float textSizeSp, int textColor, int heightPx, OnClickListener onClick) {
        TextView button = new TextView(getContext());
        button.setText(label);
        button.setGravity(Gravity.CENTER);
        button.setMaxLines(1);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp);
        button.setTextColor(textColor);
        button.setBackground(ThemeStyler.keyDrawable(getContext(), palette, 4));
        button.setClickable(true);
        button.setFocusable(true);
        button.setLayoutParams(createCellParams(heightPx));
        button.setOnClickListener(v -> {
            UiFeedback.tap(v, hapticEnabled);
            onClick.onClick(v);
        });
        return button;
    }

    private View createEmptySpacer(int heightPx) {
        View spacer = new View(getContext());
        spacer.setLayoutParams(createCellParams(heightPx));
        spacer.setVisibility(INVISIBLE);
        return spacer;
    }

    private LayoutParams createCellParams(int heightPx) {
        LayoutParams params = new LayoutParams(0, heightPx, 1f);
        params.setMargins(cellMarginPx, cellMarginPx, cellMarginPx, cellMarginPx);
        return params;
    }

    private void notifyInsert(String text) {
        if (listener != null) listener.onInsert(text);
    }

    private void notifyEditAction(int editAction) {
        if (listener != null) listener.onEditAction(editAction);
    }

    private void notifyMoveCursor(int direction) {
        if (listener != null) listener.onMoveCursor(direction);
    }
}
