// 상시·자동 숫자 줄과 입력란 맥락별 빠른 기호 5칸의 버튼 생성·갱신·가시성을 관리하는 헬퍼
package kr.t2e.koreanime.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;
import kr.t2e.koreanime.input.FieldContext;
import kr.t2e.koreanime.settings.ImeConfig;
import kr.t2e.koreanime.settings.UiTheme;

/**
 * 1~0 숫자 줄과 입력란 맥락별 하단 빠른 기호 5칸(짧게 탭·길게 누름)을 생성하고 갱신한다.
 */
public class QuickStripHelper {

    /** 숫자 또는 빠른 기호 버튼 입력 시 문자열을 전달받는 콜백. */
    public interface InsertCallback {
        void onInsert(String text);
    }

    private static final String[] DIGITS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"};
    private static final int QUICK_SYMBOL_COUNT = 5;
    private static final int KEY_CORNER_RADIUS_DP = 4;
    private static final float NUMBER_MARGIN_HORIZONTAL_DP = 1.5f;
    private static final float SYMBOL_MARGIN_HORIZONTAL_DP = 2f;

    private final Context context;
    private final View numberRowWrap;
    private final LinearLayout numberRow;
    private final LinearLayout quickSymbolRow;
    private final InsertCallback callback;
    private final TextView[] numberButtons;
    private final TextView[] quickSymbolButtons;

    private FieldContext.FieldKind currentKind;
    private List<String> currentSymbols;
    private boolean hapticEnabled = true;
    private UiTheme.Palette currentPalette = UiTheme.resolve(UiTheme.Spec.defaults());

    /**
     * 숫자 줄 10개 버튼과 빠른 기호 5개 버튼을 생성해 각 컨테이너에 배치한다.
     */
    public QuickStripHelper(
            Context context,
            View numberRowWrap,
            LinearLayout numberRow,
            LinearLayout quickSymbolRow,
            InsertCallback callback) {
        this.context = context;
        this.numberRowWrap = numberRowWrap;
        this.numberRow = numberRow;
        this.quickSymbolRow = quickSymbolRow;
        this.callback = callback;
        this.numberButtons = new TextView[DIGITS.length];
        this.quickSymbolButtons = new TextView[QUICK_SYMBOL_COUNT];
        this.currentKind = FieldContext.FieldKind.GENERAL;
        this.currentSymbols = FieldContext.quickSymbols(currentKind);

        ImeConfig.BarSize defaultSize = ImeConfig.BarSize.STANDARD;
        int numberHeightPx = UiFeedback.dpToPx(context, defaultSize.numberButtonHeightDp());
        int symbolHeightPx = UiFeedback.dpToPx(context, defaultSize.quickSymbolHeightDp());
        int numberMarginPx = UiFeedback.dpToPx(context, NUMBER_MARGIN_HORIZONTAL_DP);
        int symbolMarginPx = UiFeedback.dpToPx(context, SYMBOL_MARGIN_HORIZONTAL_DP);

        buildNumberRow(numberHeightPx, numberMarginPx, defaultSize.numberTextSp());
        buildQuickSymbolRow(symbolHeightPx, symbolMarginPx, defaultSize.quickSymbolTextSp());
        applyTheme(currentPalette);
        updateQuickSymbolButtons(true);
    }

    /**
     * 숫자 줄과 빠른 기호 버튼 탭 시 햅틱 피드백 활성화 여부를 설정한다.
     */
    public void setHapticEnabled(boolean enabled) {
        this.hapticEnabled = enabled;
    }

    /**
     * 지정한 테마 팔레트를 숫자 줄과 빠른 기호 5칸 버튼의 배경과 텍스트 색상에 적용한다.
     */
    public void applyTheme(UiTheme.Palette palette) {
        UiTheme.Palette p = palette != null ? palette : UiTheme.resolve(UiTheme.Spec.defaults());
        this.currentPalette = p;
        applyButtonTheme(numberButtons, p);
        applyButtonTheme(quickSymbolButtons, p);
    }

    /**
     * 바 크기 프리셋에 맞춰 숫자 줄과 빠른 기호 줄의 컨테이너·버튼 높이와 글자 크기를 갱신한다.
     */
    public void applyBarSize(ImeConfig.BarSize size) {
        ImeConfig.BarSize s = size != null ? size : ImeConfig.BarSize.STANDARD;
        UiFeedback.setViewHeightDp(numberRow, s.numberRowHeightDp());
        UiFeedback.setViewHeightDp(quickSymbolRow, s.quickSymbolHeightDp() + 2);

        for (TextView btn : numberButtons) {
            if (btn != null) {
                UiFeedback.setViewHeightDp(btn, s.numberButtonHeightDp());
                btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, s.numberTextSp());
            }
        }
        for (TextView btn : quickSymbolButtons) {
            if (btn != null) {
                UiFeedback.setViewHeightDp(btn, s.quickSymbolHeightDp());
                btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, s.quickSymbolTextSp());
            }
        }
    }

    /**
     * 현재 입력란 맥락과 표시 설정에 맞춰 숫자 줄 가시성과 빠른 기호 5칸을 갱신한다.
     */
    public void applyFieldContext(
            FieldContext.FieldKind kind,
            boolean showNumberRow,
            boolean showQuickSymbols,
            boolean numberPadOpen) {
        currentKind = kind != null ? kind : FieldContext.FieldKind.GENERAL;
        currentSymbols = FieldContext.quickSymbols(currentKind);

        boolean visibleNumber = FieldContext.shouldShowNumberRow(
                currentKind, showNumberRow, numberPadOpen);
        if (numberRowWrap != null) {
            numberRowWrap.setVisibility(visibleNumber ? View.VISIBLE : View.GONE);
        }
        updateQuickSymbolButtons(showQuickSymbols);
    }

    private void applyButtonTheme(TextView[] buttons, UiTheme.Palette palette) {
        int textColor = palette.textPrimary();
        for (TextView btn : buttons) {
            if (btn != null) {
                btn.setBackground(ThemeStyler.keyDrawable(context, palette, KEY_CORNER_RADIUS_DP));
                btn.setTextColor(textColor);
            }
        }
    }

    private void buildNumberRow(
            int buttonHeightPx,
            int horizontalMarginPx,
            float textSizeSp) {
        if (numberRow == null) {
            return;
        }
        numberRow.removeAllViews();
        for (int i = 0; i < DIGITS.length; i++) {
            final String digit = DIGITS[i];
            TextView button = createStripButton(
                    buttonHeightPx, horizontalMarginPx, textSizeSp, true);
            button.setText(digit);
            button.setContentDescription(digit);
            button.setOnClickListener(v -> {
                UiFeedback.tap(v, hapticEnabled);
                notifyInsert(digit);
            });
            numberButtons[i] = button;
            numberRow.addView(button);
        }
    }

    private void buildQuickSymbolRow(
            int buttonHeightPx,
            int horizontalMarginPx,
            float textSizeSp) {
        if (quickSymbolRow != null) {
            quickSymbolRow.removeAllViews();
        }
        for (int i = 0; i < QUICK_SYMBOL_COUNT; i++) {
            final int index = i;
            TextView button = createStripButton(
                    buttonHeightPx, horizontalMarginPx, textSizeSp, false);
            button.setLongClickable(true);
            button.setOnClickListener(v -> {
                String primary = symbolAt(index);
                if (primary != null && !primary.isEmpty()) {
                    UiFeedback.tap(v, hapticEnabled);
                    notifyInsert(primary);
                }
            });
            button.setOnLongClickListener(v -> {
                String primary = symbolAt(index);
                String alt = FieldContext.longPressSymbol(currentKind, primary);
                if (alt == null || alt.isEmpty()) {
                    return false;
                }
                UiFeedback.tap(v, hapticEnabled);
                notifyInsert(alt);
                return true;
            });
            quickSymbolButtons[i] = button;
            if (quickSymbolRow != null) {
                quickSymbolRow.addView(button);
            }
        }
    }

    private void updateQuickSymbolButtons(boolean showQuickSymbols) {
        for (int i = 0; i < quickSymbolButtons.length; i++) {
            TextView button = quickSymbolButtons[i];
            String primary = symbolAt(i);
            String label = primary != null ? primary : "";
            String alt = FieldContext.longPressSymbol(currentKind, primary);
            button.setText(label);
            button.setContentDescription(buildSymbolDescription(label, alt));

            boolean enabled = showQuickSymbols && !label.isEmpty();
            button.setVisibility(enabled ? View.VISIBLE : View.INVISIBLE);
            button.setClickable(enabled);
            button.setLongClickable(enabled);
            button.setFocusable(enabled);
        }
    }

    private TextView createStripButton(
            int buttonHeightPx,
            int horizontalMarginPx,
            float textSizeSp,
            boolean bold) {
        TextView button = new TextView(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, buttonHeightPx, 1f);
        params.setMargins(horizontalMarginPx, 0, horizontalMarginPx, 0);
        button.setLayoutParams(params);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp);
        if (bold) {
            button.setTypeface(Typeface.DEFAULT_BOLD);
        }
        button.setSingleLine(true);
        button.setGravity(Gravity.CENTER);
        button.setClickable(true);
        button.setFocusable(true);
        return button;
    }

    private String symbolAt(int index) {
        if (currentSymbols == null || index < 0 || index >= currentSymbols.size()) {
            return null;
        }
        return currentSymbols.get(index);
    }

    private void notifyInsert(String text) {
        if (callback != null && text != null && !text.isEmpty()) {
            callback.onInsert(text);
        }
    }

    private static String buildSymbolDescription(String primary, String alt) {
        if (primary.isEmpty()) {
            return "";
        }
        if (alt == null || alt.isEmpty()) {
            return primary;
        }
        return primary + " (길게 누르면 " + alt + ")";
    }
}
