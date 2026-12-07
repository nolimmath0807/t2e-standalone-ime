// 내 기호 탭에 표시할 사용자 지정 기호와 이모지 목록을 편집하는 다이얼로그.
package kr.t2e.koreanime.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Objects;

import kr.t2e.koreanime.ui.ThemeStyler;

/**
 * 사용자가 내 기호 탭에 표시할 기호·이모지·짧은 상용구를 공백으로 구분해 편집하는 다이얼로그.
 */
public final class CustomSymbolDialog {

    private static final String DIALOG_TITLE = "내 기호·이모지 편집";
    private static final String GUIDE_MESSAGE = "공백으로 구분해 자주 쓰는 기호나 이모지를 입력하세요.";
    private static final String BUTTON_SAVE = "저장";
    private static final String BUTTON_RESET = "기본값 복원";
    private static final String BUTTON_CANCEL = "취소";
    private static final String TOAST_RESET = "기본 기호 목록으로 복원했습니다.";
    private static final String TOAST_EMPTY_FALLBACK = "입력이 비어 있어 기본 기호 목록으로 저장했습니다.";

    private static final int PADDING_HORIZONTAL_DP = 20;
    private static final int PADDING_TOP_DP = 12;
    private static final int PADDING_BOTTOM_DP = 4;
    private static final int GUIDE_MARGIN_BOTTOM_DP = 8;
    private static final int INPUT_PADDING_DP = 12;
    private static final int INPUT_CORNER_RADIUS_DP = 8;
    private static final float GUIDE_TEXT_SP = 13f;
    private static final float INPUT_TEXT_SP = 15f;
    private static final int INPUT_MIN_LINES = 3;
    private static final int INPUT_MAX_LINES = 6;

    private CustomSymbolDialog() {
    }

    /**
     * 현재 저장된 테마 설정을 적용해 사용자 지정 기호 편집 다이얼로그를 표시한다.
     *
     * @param context 다이얼로그를 띄울 액티비티 컨텍스트
     * @param prefs 설정 저장소 래퍼
     * @param onChanged 기호 목록이 저장되거나 복원된 뒤 실행할 콜백 (null 허용)
     */
    public static void show(Context context, ImePrefs prefs, Runnable onChanged) {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(prefs, "prefs must not be null");
        UiTheme.Palette palette = UiTheme.resolve(prefs.loadConfig().themeSpec());
        show(context, prefs, palette, onChanged);
    }

    /**
     * 지정한 테마 팔레트를 적용해 사용자 지정 기호 편집 다이얼로그를 표시한다.
     *
     * @param context 다이얼로그를 띄울 액티비티 컨텍스트
     * @param prefs 설정 저장소 래퍼
     * @param palette 적용할 UI 테마 팔레트 (null이면 저장된 테마 설정으로 해석)
     * @param onChanged 기호 목록이 저장되거나 복원된 뒤 실행할 콜백 (null 허용)
     */
    public static void show(
            Context context,
            ImePrefs prefs,
            UiTheme.Palette palette,
            Runnable onChanged
    ) {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(prefs, "prefs must not be null");

        ImeConfig config = prefs.loadConfig();
        UiTheme.Palette activePalette = palette != null
                ? palette
                : UiTheme.resolve(config.themeSpec());

        String currentRaw = config.customSymbolsRaw();
        if (currentRaw == null) {
            currentRaw = ImeConfig.DEFAULT_CUSTOM_SYMBOLS;
        }

        LinearLayout container = createContainer(context);
        container.addView(createGuideView(context, activePalette));

        EditText inputView = createInputView(context, activePalette, currentRaw);
        container.addView(inputView);

        new AlertDialog.Builder(context, ThemeStyler.dialogThemeRes(activePalette))
                .setTitle(DIALOG_TITLE)
                .setView(container)
                .setPositiveButton(BUTTON_SAVE, (dialog, which) -> handleSave(context, prefs, inputView, onChanged))
                .setNeutralButton(BUTTON_RESET, (dialog, which) -> handleReset(context, prefs, onChanged))
                .setNegativeButton(BUTTON_CANCEL, (dialog, which) -> dialog.dismiss())
                .show();
    }

    private static LinearLayout createContainer(Context context) {
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        int padHorizontal = dpToPx(context, PADDING_HORIZONTAL_DP);
        int padTop = dpToPx(context, PADDING_TOP_DP);
        int padBottom = dpToPx(context, PADDING_BOTTOM_DP);
        container.setPadding(padHorizontal, padTop, padHorizontal, padBottom);
        return container;
    }

    private static TextView createGuideView(Context context, UiTheme.Palette palette) {
        TextView guideView = new TextView(context);
        guideView.setText(GUIDE_MESSAGE);
        guideView.setTextSize(TypedValue.COMPLEX_UNIT_SP, GUIDE_TEXT_SP);
        guideView.setTextColor(palette.textSecondary());

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.bottomMargin = dpToPx(context, GUIDE_MARGIN_BOTTOM_DP);
        guideView.setLayoutParams(params);
        return guideView;
    }

    private static EditText createInputView(
            Context context,
            UiTheme.Palette palette,
            String initialText
    ) {
        EditText inputView = new EditText(context);
        inputView.setInputType(
                InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        );
        inputView.setSingleLine(false);
        inputView.setHorizontallyScrolling(false);
        inputView.setMinLines(INPUT_MIN_LINES);
        inputView.setMaxLines(INPUT_MAX_LINES);
        inputView.setGravity(Gravity.TOP | Gravity.START);
        inputView.setBackground(ThemeStyler.inputDrawable(context, palette, INPUT_CORNER_RADIUS_DP));
        inputView.setTextColor(palette.textPrimary());
        inputView.setHintTextColor(palette.textMuted());
        int inputPadding = dpToPx(context, INPUT_PADDING_DP);
        inputView.setPadding(inputPadding, inputPadding, inputPadding, inputPadding);
        inputView.setTextSize(TypedValue.COMPLEX_UNIT_SP, INPUT_TEXT_SP);
        inputView.setHint(ImeConfig.DEFAULT_CUSTOM_SYMBOLS);
        inputView.setText(initialText);
        inputView.setSelection(initialText.length());

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        inputView.setLayoutParams(params);
        return inputView;
    }

    private static void handleSave(
            Context context,
            ImePrefs prefs,
            EditText inputView,
            Runnable onChanged
    ) {
        Editable editable = inputView.getText();
        String trimmed = editable != null ? editable.toString().trim() : "";
        boolean emptyInput = trimmed.isEmpty();
        String valueToSave = emptyInput ? ImeConfig.DEFAULT_CUSTOM_SYMBOLS : trimmed;

        prefs.setCustomSymbolsRaw(valueToSave);
        notifyChanged(onChanged);

        String message = emptyInput
                ? TOAST_EMPTY_FALLBACK
                : "내 기호 " + ImeConfig.parseSymbols(valueToSave).size() + "개를 저장했습니다.";
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
    }

    private static void handleReset(Context context, ImePrefs prefs, Runnable onChanged) {
        prefs.resetCustomSymbols();
        notifyChanged(onChanged);
        Toast.makeText(context, TOAST_RESET, Toast.LENGTH_SHORT).show();
    }

    private static void notifyChanged(Runnable onChanged) {
        if (onChanged != null) {
            onChanged.run();
        }
    }

    private static int dpToPx(Context context, int dp) {
        float px = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                context.getResources().getDisplayMetrics()
        );
        return Math.round(px);
    }
}
