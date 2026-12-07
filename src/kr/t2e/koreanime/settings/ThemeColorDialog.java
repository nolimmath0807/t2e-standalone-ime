// 실시간 미니 IME 프리뷰와 3탭 스와치·RGB 슬라이더·HEX 입력을 제공하는 커스텀 색상 지정 다이얼로그.
package kr.t2e.koreanime.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.function.Consumer;
import kr.t2e.koreanime.ui.ThemeStyler;
import kr.t2e.koreanime.ui.UiFeedback;

/** 배경색·키 표면·강조색을 실시간 프리뷰로 편집하는 커스텀 테마 색상 지정 다이얼로그. */
public final class ThemeColorDialog {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int SWATCH_ROWS = 2, SWATCH_COLS = 6, SWATCH_DOT_DP = 28, HEX_DOT_DP = 20;
    private static final String[] TAB_LABELS = { "배경색", "키 표면", "강조색" };
    private static final String[] CHANNEL_LABELS = { "R", "G", "B" };
    private static final int[] CHANNEL_TINTS = { 0xFFD9534F, 0xFF3FA672, 0xFF4A90D9 };

    /** 탭별 추천 12색(0 배경 뉴트럴·OLED·딥톤, 1 키 표면 단계, 2 비보라 강조색). */
    private static final int[][] TAB_SWATCHES = {
            { 0xFF000000, 0xFF0E0E10, 0xFF141418, 0xFF1C1C21, 0xFF0E1411, 0xFF0F131A,
              0xFF13110E, 0xFF161214, 0xFFE4E4E7, 0xFFF4F4F5, 0xFFFAF8F5, 0xFFFFFFFF },
            { 0xFF141416, 0xFF1C1C1F, 0xFF26262B, 0xFF323238, 0xFF19231E, 0xFF1B222E,
              0xFF211D18, 0xFF2A2322, 0xFFE2E4E9, 0xFFEFECE6, 0xFFF4F4F5, 0xFFFFFFFF },
            { 0xFFEDEDED, 0xFF18181B, 0xFF3FA672, 0xFF6B9E78, 0xFF2A9D8F, 0xFF5B9BD5,
              0xFF2563EB, 0xFF0EA5E9, 0xFFE09F3E, 0xFFD97706, 0xFFE06D53, 0xFFD64550 }
    };

    private final Context ctx;
    private final UiTheme.Palette dialogPalette;
    private final int[] colors;
    private final TextView[] tabViews = new TextView[TAB_LABELS.length];
    private final View[] swatchDots = new View[SWATCH_ROWS * SWATCH_COLS];
    private final SeekBar[] rgbSliders = new SeekBar[CHANNEL_LABELS.length];
    private final TextView[] rgbValueViews = new TextView[CHANNEL_LABELS.length];
    private LinearLayout previewView;
    private View hexDotView;
    private EditText hexInputView;
    private int activeTab;
    private boolean updatingUi;

    private ThemeColorDialog(Context ctx, UiTheme.Spec spec, UiTheme.Palette dialogPalette) {
        this.ctx = ctx;
        this.dialogPalette = dialogPalette;
        this.colors = new int[] { spec.effectiveBg(), spec.effectiveKey(), spec.effectiveAccent() };
    }

    /** 커스텀 3색 테마 지정 다이얼로그를 표시하고 적용·기본값 선택 결과를 콜백으로 전달한다. */
    public static void show(Context context, UiTheme.Spec initialSpec, Consumer<UiTheme.Spec> onApply) {
        if (context == null) return;
        UiTheme.Spec baseSpec = initialSpec != null ? initialSpec : UiTheme.Spec.defaults();
        UiTheme.Palette dialogPalette = UiTheme.resolve(baseSpec);
        ThemeColorDialog ui = new ThemeColorDialog(context, baseSpec, dialogPalette);
        new AlertDialog.Builder(context, ThemeStyler.dialogThemeRes(dialogPalette))
                .setTitle("테마 색상 직접 지정")
                .setView(ui.buildView())
                .setPositiveButton("적용", (d, w) -> emit(onApply, new UiTheme.Spec(UiTheme.Preset.CUSTOM, ui.colors[0], ui.colors[1], ui.colors[2])))
                .setNeutralButton("기본값", (d, w) -> emit(onApply, UiTheme.Spec.defaults()))
                .setNegativeButton("취소", (d, w) -> d.dismiss())
                .show();
    }

    private static void emit(Consumer<UiTheme.Spec> callback, UiTheme.Spec spec) { if (callback != null) callback.accept(spec); }

    private View buildView() {
        ScrollView scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        LinearLayout root = linear(LinearLayout.VERTICAL, 0);
        root.setFocusableInTouchMode(true);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);

        previewView = ThemeStyler.buildMiniPreview(ctx, currentPalette());
        previewView.setLayoutParams(matchWrapLp(12));
        root.addView(previewView);
        root.addView(buildSegmentBar());
        root.addView(buildSwatchGrid());
        root.addView(buildRgbSection());
        root.addView(buildHexRow());

        selectTab(0);
        scroll.addView(root, new ScrollView.LayoutParams(MATCH, WRAP));
        return scroll;
    }

    private View buildSegmentBar() {
        LinearLayout bar = linear(LinearLayout.HORIZONTAL, 12);
        bar.setBackground(ThemeStyler.segmentContainerDrawable(ctx, dialogPalette));
        int pad = dp(3);
        bar.setPadding(pad, pad, pad, pad);
        Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        for (int i = 0; i < TAB_LABELS.length; i++) {
            final int tabIndex = i;
            TextView tab = new TextView(ctx);
            tab.setText(TAB_LABELS[i]);
            tab.setGravity(Gravity.CENTER);
            tab.setSingleLine(true);
            tab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            tab.setTypeface(medium);
            tab.setLayoutParams(new LinearLayout.LayoutParams(0, dp(34), 1f));
            tab.setOnClickListener(v -> selectTab(tabIndex));
            tabViews[i] = tab;
            bar.addView(tab);
        }
        return bar;
    }

    private View buildSwatchGrid() {
        LinearLayout grid = linear(LinearLayout.VERTICAL, 10);
        int dotPx = dp(SWATCH_DOT_DP), slotHeight = dp(38);
        for (int r = 0; r < SWATCH_ROWS; r++) {
            LinearLayout row = linear(LinearLayout.HORIZONTAL, 0);
            row.setGravity(Gravity.CENTER_VERTICAL);
            for (int c = 0; c < SWATCH_COLS; c++) {
                final int idx = r * SWATCH_COLS + c;
                FrameLayout slot = new FrameLayout(ctx);
                slot.setLayoutParams(new LinearLayout.LayoutParams(0, slotHeight, 1f));
                slot.setOnClickListener(v -> applyColor(TAB_SWATCHES[activeTab][idx], true, true));
                View dot = new View(ctx);
                dot.setLayoutParams(new FrameLayout.LayoutParams(dotPx, dotPx, Gravity.CENTER));
                slot.addView(dot);
                swatchDots[idx] = dot;
                row.addView(slot);
            }
            grid.addView(row);
        }
        return grid;
    }

    private View buildRgbSection() {
        LinearLayout section = linear(LinearLayout.VERTICAL, 10);
        SeekBar.OnSeekBarChangeListener listener = new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (!updatingUi && fromUser) {
                    applyColor(Color.rgb(rgbSliders[0].getProgress(), rgbSliders[1].getProgress(), rgbSliders[2].getProgress()), true, false);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        };
        for (int i = 0; i < CHANNEL_LABELS.length; i++) {
            LinearLayout row = linear(LinearLayout.HORIZONTAL, 0);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(3), 0, dp(3));

            SeekBar bar = new SeekBar(ctx);
            bar.setMax(255);
            ColorStateList tint = ColorStateList.valueOf(CHANNEL_TINTS[i]);
            bar.setProgressTintList(tint);
            bar.setThumbTintList(tint);
            bar.setOnSeekBarChangeListener(listener);
            bar.setLayoutParams(new LinearLayout.LayoutParams(0, WRAP, 1f));

            TextView value = monoText("0", dialogPalette.textPrimary(), Typeface.NORMAL, Gravity.END, 36);
            rgbSliders[i] = bar;
            rgbValueViews[i] = value;
            row.addView(monoText(CHANNEL_LABELS[i], dialogPalette.textSecondary(), Typeface.BOLD, Gravity.START, 20));
            row.addView(bar);
            row.addView(value);
            section.addView(row);
        }
        return section;
    }

    private View buildHexRow() {
        LinearLayout row = linear(LinearLayout.HORIZONTAL, 0);
        row.setGravity(Gravity.CENTER_VERTICAL);
        hexDotView = new View(ctx);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(HEX_DOT_DP), dp(HEX_DOT_DP));
        dotLp.setMarginEnd(dp(10));
        hexDotView.setLayoutParams(dotLp);

        hexInputView = new EditText(ctx);
        hexInputView.setHint("#RRGGBB");
        hexInputView.setSingleLine(true);
        hexInputView.setTypeface(Typeface.MONOSPACE);
        hexInputView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        hexInputView.setTextColor(dialogPalette.textPrimary());
        hexInputView.setHintTextColor(dialogPalette.textMuted());
        hexInputView.setBackground(ThemeStyler.inputDrawable(ctx, dialogPalette, 6));
        hexInputView.setPadding(dp(10), dp(8), dp(10), dp(8));
        hexInputView.setImeOptions(EditorInfo.IME_ACTION_DONE);
        hexInputView.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hexInputView.setFilters(new InputFilter[] { new InputFilter.LengthFilter(7) });
        hexInputView.setLayoutParams(new LinearLayout.LayoutParams(0, WRAP, 1f));
        hexInputView.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (updatingUi || s == null) return;
                String raw = s.toString().trim();
                if (UiTheme.isValidHex(raw)) applyColor(UiTheme.parseHex(raw, colors[activeTab]), false, true);
            }
        });
        row.addView(hexDotView);
        row.addView(hexInputView);
        return row;
    }

    private void selectTab(int index) {
        activeTab = index;
        for (int i = 0; i < tabViews.length; i++) {
            boolean selected = (i == activeTab);
            tabViews[i].setBackground(ThemeStyler.segmentItemDrawable(ctx, dialogPalette, selected));
            tabViews[i].setTextColor(selected ? dialogPalette.onAccent() : dialogPalette.textSecondary());
        }
        syncControls(true, true);
    }

    private void applyColor(int color, boolean syncHex, boolean syncSliders) {
        colors[activeTab] = UiTheme.opaque(color);
        ThemeStyler.updateMiniPreview(previewView, currentPalette());
        syncControls(syncHex, syncSliders);
    }

    private void syncControls(boolean syncHex, boolean syncSliders) {
        int current = colors[activeTab];
        updatingUi = true;
        try {
            refreshSwatches(current);
            int[] rgb = { Color.red(current), Color.green(current), Color.blue(current) };
            for (int i = 0; i < rgb.length; i++) {
                if (syncSliders) rgbSliders[i].setProgress(rgb[i]);
                rgbValueViews[i].setText(String.valueOf(rgb[i]));
            }
            hexDotView.setBackground(ThemeStyler.createSwatchDotDrawable(ctx, current, dialogPalette.borderStrong(), HEX_DOT_DP));
            if (syncHex) {
                String hex = UiTheme.formatHex(current);
                Editable cur = hexInputView.getText();
                if (cur == null || !hex.equals(cur.toString())) { hexInputView.setText(hex); hexInputView.setSelection(hex.length()); }
            }
        } finally { updatingUi = false; }
    }

    private void refreshSwatches(int current) {
        int[] palette = TAB_SWATCHES[activeTab];
        for (int i = 0; i < swatchDots.length; i++) {
            int color = palette[i];
            boolean selected = (color == current);
            View dot = swatchDots[i];
            dot.setBackground(ThemeStyler.createSwatchDotDrawable(
                    ctx, color, selected ? selectedBorder(color) : dialogPalette.borderStrong(), SWATCH_DOT_DP));
            float scale = selected ? 1.15f : 1.0f;
            dot.setScaleX(scale);
            dot.setScaleY(scale);
            if (dot.getParent() instanceof View) ((View) dot.getParent()).setContentDescription(UiTheme.formatHex(color));
        }
    }

    private int selectedBorder(int swatchColor) {
        if (UiTheme.contrastRatio(swatchColor, dialogPalette.accent()) >= 2.5) return dialogPalette.accent();
        return UiTheme.contrastRatio(swatchColor, 0xFFFFFFFF) >= UiTheme.contrastRatio(swatchColor, 0xFF111113) ? 0xFFFFFFFF : 0xFF111113;
    }

    private TextView monoText(String text, int color, int style, int gravity, int widthDp) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setGravity(gravity | Gravity.CENTER_VERTICAL);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tv.setTypeface(Typeface.MONOSPACE, style);
        tv.setTextColor(color);
        tv.setLayoutParams(new LinearLayout.LayoutParams(dp(widthDp), WRAP));
        return tv;
    }

    private LinearLayout linear(int orientation, int bottomMarginDp) {
        LinearLayout layout = new LinearLayout(ctx);
        layout.setOrientation(orientation);
        if (bottomMarginDp > 0) layout.setLayoutParams(matchWrapLp(bottomMarginDp));
        return layout;
    }

    private LinearLayout.LayoutParams matchWrapLp(int bottomMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.bottomMargin = dp(bottomMarginDp);
        return lp;
    }

    private UiTheme.Palette currentPalette() { return UiTheme.fromColors(colors[0], colors[1], colors[2]); }
    private int dp(int value) { return UiFeedback.dpToPx(ctx, value); }
}
