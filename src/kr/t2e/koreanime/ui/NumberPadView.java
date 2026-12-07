// 숫자 및 전화번호 입력란에서 자동 표시되는 컴팩트 4행 숫자패드 인라인 뷰
package kr.t2e.koreanime.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import kr.t2e.koreanime.R;
import kr.t2e.koreanime.input.FieldContext;
import kr.t2e.koreanime.settings.ImeConfig;
import kr.t2e.koreanime.settings.UiTheme;

/** 숫자(NUMBER) 및 전화번호(PHONE) 입력란에 맞춰 4행 키패드를 제공하는 인라인 뷰. */
public class NumberPadView extends LinearLayout {

    private static final String KEY_DELETE = "⌫";
    private static final String KEY_ENTER = "↵";
    private static final String KEY_SPACE = "␣";

    private static final int PANEL_PADDING_DP = 4;
    private static final int HEADER_HEIGHT_DP = 32;
    private static final int HEADER_PAD_X_DP = 8;
    private static final int CLOSE_PAD_START_DP = 8;
    private static final int DIVIDER_BOTTOM_MARGIN_DP = 2;
    private static final int BUTTON_MARGIN_DP = 2;

    private static final String[][] NUMBER_ROWS = {
            {",", "1", "2", "3", KEY_DELETE},
            {";", "4", "5", "6", KEY_ENTER},
            {"=", "7", "8", "9", KEY_SPACE},
            {"-", "+", ".", "0", "/", "*", "(", ")"}
    };

    private static final String[][] PHONE_ROWS = {
            {",", "1", "2", "3", KEY_DELETE},
            {";", "4", "5", "6", KEY_ENTER},
            {"*", "7", "8", "9", "#"},
            {"-", "+", "0", "(", ")"}
    };

    /** 숫자패드 키 입력 및 닫기 이벤트를 전달받는 리스너. */
    public interface Listener {
        void onInsert(String text);
        void onDelete();
        void onEnter();
        void onClose();
    }

    private final TextView titleView;
    private final TextView closeButton;
    private final View dividerView;
    private final LinearLayout keypadContainer;
    private final int buttonMarginPx;

    private UiTheme.Palette palette = UiTheme.resolve(UiTheme.Spec.defaults());
    private Listener listener;
    private ImeConfig.BarSize barSize = ImeConfig.BarSize.STANDARD;
    private boolean phoneMode = false;
    private boolean hapticEnabled = true;

    /** 숫자패드 헤더, 구분선 및 4행 키패드 컨테이너를 동적으로 구성한다. */
    public NumberPadView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setBackgroundColor(palette.bgPanel());
        int pad = dpToPx(PANEL_PADDING_DP);
        setPadding(pad, pad, pad, pad);

        buttonMarginPx = dpToPx(BUTTON_MARGIN_DP);

        titleView = createTitleView(context);
        closeButton = createCloseButton(context);
        addView(createHeaderRow(context, titleView, closeButton));
        dividerView = createDivider(context);
        addView(dividerView);

        keypadContainer = new LinearLayout(context);
        keypadContainer.setOrientation(VERTICAL);
        keypadContainer.setLayoutParams(
                new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(keypadContainer);

        renderMode(false);
    }

    /** 숫자패드 사용자 조작 이벤트를 수신할 리스너를 설정한다. */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /** 키 버튼과 닫기 버튼 탭 시 햅틱 피드백 사용 여부를 설정한다. */
    public void setHapticEnabled(boolean enabled) {
        this.hapticEnabled = enabled;
    }

    /** 전달된 테마 팔레트를 배경, 헤더, 구분선 및 4행 키패드에 즉시 반영한다. */
    public void applyTheme(UiTheme.Palette nextPalette) {
        UiTheme.Palette p = nextPalette != null
                ? nextPalette
                : UiTheme.resolve(UiTheme.Spec.defaults());
        this.palette = p;
        setBackgroundColor(p.bgPanel());
        titleView.setTextColor(p.accentText());
        closeButton.setTextColor(p.textSecondary());
        dividerView.setBackgroundColor(p.divider());
        renderMode(this.phoneMode);
    }

    /** 바 크기 프리셋에 맞춰 숫자패드 버튼 높이와 글자 크기를 동적으로 갱신한다. */
    public void applyBarSize(ImeConfig.BarSize size) {
        ImeConfig.BarSize next = size != null ? size : ImeConfig.BarSize.STANDARD;
        if (next == this.barSize) {
            return;
        }
        this.barSize = next;
        renderMode(this.phoneMode);
    }

    /** 입력란 유형에 따라 전화번호 또는 숫자 모드로 타이틀과 4행 키패드를 재렌더링한다. */
    public void setFieldKind(FieldContext.FieldKind kind) {
        renderMode(kind == FieldContext.FieldKind.PHONE);
    }

    private LinearLayout createHeaderRow(Context context, TextView title, TextView close) {
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setLayoutParams(
                new LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(HEADER_HEIGHT_DP)));
        int padX = dpToPx(HEADER_PAD_X_DP);
        header.setPadding(padX, 0, padX, 0);

        header.addView(title);
        header.addView(close);
        return header;
    }

    private TextView createCloseButton(Context context) {
        TextView button = new TextView(context);
        button.setLayoutParams(
                new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT));
        button.setText(R.string.btn_close);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        button.setTextColor(palette.textSecondary());
        button.setGravity(Gravity.CENTER);
        button.setMaxLines(1);
        button.setPadding(dpToPx(CLOSE_PAD_START_DP), 0, 0, 0);
        button.setClickable(true);
        button.setFocusable(true);
        button.setOnClickListener(v -> {
            UiFeedback.tap(v, hapticEnabled);
            if (listener != null) {
                listener.onClose();
            }
        });
        return button;
    }

    private TextView createTitleView(Context context) {
        TextView view = new TextView(context);
        view.setLayoutParams(new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setTextColor(palette.accentText());
        view.setMaxLines(1);
        view.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        return view;
    }

    private View createDivider(Context context) {
        View divider = new View(context);
        divider.setBackgroundColor(palette.divider());
        LayoutParams params = new LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, dpToPx(1)));
        params.bottomMargin = dpToPx(DIVIDER_BOTTOM_MARGIN_DP);
        divider.setLayoutParams(params);
        return divider;
    }

    private void renderMode(boolean isPhoneMode) {
        this.phoneMode = isPhoneMode;
        titleView.setText(isPhoneMode ? R.string.numpad_title_phone : R.string.numpad_title_number);
        keypadContainer.removeAllViews();

        String[][] rows = isPhoneMode ? PHONE_ROWS : NUMBER_ROWS;
        for (String[] keys : rows) {
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(HORIZONTAL);
            row.setLayoutParams(
                    new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            for (String key : keys) {
                row.addView(createKeyButton(key));
            }
            keypadContainer.addView(row);
        }
    }

    private TextView createKeyButton(final String key) {
        TextView button = new TextView(getContext());
        button.setText(key);
        button.setGravity(Gravity.CENTER);
        button.setMaxLines(1);
        button.setBackground(ThemeStyler.keyDrawable(getContext(), palette, 4));
        button.setClickable(true);
        button.setFocusable(true);
        int buttonHeightPx = dpToPx(barSize.numPadButtonHeightDp());
        LayoutParams params = new LayoutParams(0, buttonHeightPx, 1f);
        params.setMargins(buttonMarginPx, buttonMarginPx, buttonMarginPx, buttonMarginPx);
        button.setLayoutParams(params);

        float digitTextSp = barSize.numPadDigitTextSp();
        float actionTextSp = digitTextSp - 1f;
        float symbolTextSp = digitTextSp - 3f;

        if (KEY_DELETE.equals(key)) {
            configureKey(button, palette.accentText(), actionTextSp, false, v -> {
                if (listener != null) {
                    listener.onDelete();
                }
            });
        } else if (KEY_ENTER.equals(key)) {
            configureKey(button, palette.accentText(), actionTextSp, false, v -> {
                if (listener != null) {
                    listener.onEnter();
                }
            });
        } else if (KEY_SPACE.equals(key)) {
            configureKey(button, palette.accentText(), symbolTextSp, false, v -> notifyInsert(" "));
        } else if (isDigitKey(key)) {
            configureKey(button, palette.textPrimary(), digitTextSp, true, v -> notifyInsert(key));
        } else {
            configureKey(button, palette.textPrimary(), symbolTextSp, false, v -> notifyInsert(key));
        }
        return button;
    }

    private void configureKey(
            TextView button, int color, float sizeSp, boolean bold, final OnClickListener onClick) {
        button.setTextColor(color);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        if (bold) {
            button.setTypeface(Typeface.DEFAULT_BOLD);
        }
        button.setOnClickListener(v -> {
            UiFeedback.tap(v, hapticEnabled);
            onClick.onClick(v);
        });
    }

    private void notifyInsert(String text) {
        if (listener != null) {
            listener.onInsert(text);
        }
    }

    private int dpToPx(int dp) {
        return UiFeedback.dpToPx(getContext(), dp);
    }

    private static boolean isDigitKey(String key) {
        return key.length() == 1 && key.charAt(0) >= '0' && key.charAt(0) <= '9';
    }
}
