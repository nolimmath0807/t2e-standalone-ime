// 후보 바 인라인에서 최근 클립보드 목록을 표시하고 붙여넣기·삭제 이벤트를 전달하는 뷰
package kr.t2e.koreanime.ui;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

import kr.t2e.koreanime.R;
import kr.t2e.koreanime.settings.UiTheme;

/**
 * 최근 복사한 클립보드 항목을 세로 목록으로 렌더링하는 순수 Android 패널 뷰.
 */
public class ClipboardPanelView extends LinearLayout {

    private static final Pattern LINE_BREAK_PATTERN = Pattern.compile("[\\r\\n]+");
    private static final String DELETE_LABEL = "×";
    private static final int PREVIEW_MAX_LINES = 2;
    private static final float ITEM_TEXT_SP = 12f;
    private static final float DELETE_TEXT_SP = 15f;

    /**
     * 클립보드 패널 사용자 상호작용 콜백 인터페이스.
     */
    public interface Listener {
        void onPaste(String text);
        void onDeleteAt(int index);
        void onClearAll();
        void onClose();
    }

    private final View rootView;
    private final View dividerView;
    private final TextView titleView;
    private final TextView clearButton;
    private final TextView closeButton;
    private final TextView emptyView;
    private final LinearLayout listContainer;
    private Listener listener;
    private boolean hapticEnabled = true;
    private UiTheme.Palette palette = UiTheme.resolve(UiTheme.Spec.defaults());
    private List<String> lastItems = Collections.emptyList();

    /**
     * 클립보드 패널 레이아웃을 전개하고 상단 제어 버튼과 목록 컨테이너를 바인딩한다.
     *
     * @param context Android 컨텍스트
     */
    public ClipboardPanelView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        LayoutInflater.from(context).inflate(R.layout.view_clipboard_panel, this, true);

        this.rootView = findViewById(R.id.clip_panel_root);
        this.dividerView = findViewById(R.id.clip_panel_divider);
        this.titleView = findViewById(R.id.tv_clip_title);
        this.clearButton = findViewById(R.id.btn_clip_clear);
        this.closeButton = findViewById(R.id.btn_clip_close);
        this.emptyView = findViewById(R.id.tv_clip_empty);
        this.listContainer = findViewById(R.id.clip_list_container);

        this.clearButton.setOnClickListener(v -> {
            UiFeedback.tap(v, hapticEnabled);
            if (listener != null) {
                listener.onClearAll();
            }
        });
        this.closeButton.setOnClickListener(v -> {
            UiFeedback.tap(v, hapticEnabled);
            if (listener != null) {
                listener.onClose();
            }
        });
    }

    /**
     * 패널 상호작용 이벤트를 받을 리스너를 등록한다.
     *
     * @param listener 이벤트 콜백 리스너 (null 허용)
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * 클립보드 패널 버튼과 항목 탭 시 햅틱 피드백 활성 여부를 설정한다.
     *
     * @param enabled 햅틱 피드백 활성 여부
     */
    public void setHapticEnabled(boolean enabled) {
        this.hapticEnabled = enabled;
    }

    /**
     * 전달된 테마 팔레트를 패널 배경, 구분선, 텍스트와 항목 목록에 즉시 반영한다.
     *
     * @param nextPalette 적용할 UI 테마 팔레트 (null이면 기본 팔레트 사용)
     */
    public void applyTheme(UiTheme.Palette nextPalette) {
        UiTheme.Palette p = nextPalette != null
                ? nextPalette
                : UiTheme.resolve(UiTheme.Spec.defaults());
        this.palette = p;
        rootView.setBackgroundColor(p.bgPanel());
        dividerView.setBackgroundColor(p.divider());
        titleView.setTextColor(p.textPrimary());
        clearButton.setTextColor(p.danger());
        closeButton.setTextColor(p.textSecondary());
        emptyView.setTextColor(p.textSecondary());
        render(lastItems);
    }

    /**
     * 전달된 클립보드 항목 목록으로 패널 화면을 다시 그린다.
     *
     * @param items 최신순 클립보드 텍스트 목록
     */
    public void render(List<String> items) {
        if (items == null || items.isEmpty()) {
            this.lastItems = Collections.emptyList();
            listContainer.removeAllViews();
            emptyView.setVisibility(View.VISIBLE);
            return;
        }

        List<String> copy = new ArrayList<>(items);
        this.lastItems = copy;
        listContainer.removeAllViews();
        emptyView.setVisibility(View.GONE);
        for (int i = 0; i < copy.size(); i++) {
            String rawText = copy.get(i);
            String text = rawText != null ? rawText : "";
            listContainer.addView(createItemRow(text, i));
        }
    }

    private LinearLayout createItemRow(final String text, final int index) {
        Context context = getContext();

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(ThemeStyler.keyDrawable(context, palette, 4));

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        rowParams.topMargin = dp(4);
        row.setLayoutParams(rowParams);

        row.addView(createBodyView(context, text));
        row.addView(createDeleteView(context, index));
        return row;
    }

    private TextView createBodyView(Context context, final String text) {
        TextView bodyView = new TextView(context);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
        );
        bodyView.setLayoutParams(bodyParams);
        bodyView.setText(formatPreview(text));
        bodyView.setTextColor(palette.textPrimary());
        bodyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, ITEM_TEXT_SP);
        bodyView.setMaxLines(PREVIEW_MAX_LINES);
        bodyView.setEllipsize(TextUtils.TruncateAt.END);
        bodyView.setPadding(dp(8), dp(8), dp(8), dp(8));
        bodyView.setClickable(true);
        bodyView.setFocusable(true);
        bodyView.setOnClickListener(v -> {
            UiFeedback.tap(v, hapticEnabled);
            if (listener != null) {
                listener.onPaste(text);
            }
        });
        return bodyView;
    }

    private TextView createDeleteView(Context context, final int index) {
        TextView deleteView = new TextView(context);
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.MATCH_PARENT
        );
        deleteView.setLayoutParams(deleteParams);
        deleteView.setText(DELETE_LABEL);
        deleteView.setTextColor(palette.textSecondary());
        deleteView.setTextSize(TypedValue.COMPLEX_UNIT_SP, DELETE_TEXT_SP);
        deleteView.setGravity(Gravity.CENTER);
        deleteView.setMinWidth(dp(32));
        deleteView.setPadding(dp(8), dp(8), dp(8), dp(8));
        deleteView.setClickable(true);
        deleteView.setFocusable(true);
        deleteView.setOnClickListener(v -> {
            UiFeedback.tap(v, hapticEnabled);
            if (listener != null) {
                listener.onDeleteAt(index);
            }
        });
        return deleteView;
    }

    private static String formatPreview(String text) {
        return LINE_BREAK_PATTERN.matcher(text).replaceAll(" ").trim();
    }

    private int dp(int value) {
        return UiFeedback.dpToPx(getContext(), value);
    }
}
