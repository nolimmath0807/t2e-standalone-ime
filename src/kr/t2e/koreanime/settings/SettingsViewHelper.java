// 설정 화면의 상태 닷, 동적 스피너, 바 크기 세그먼트, 데이터 카운트, 테스트 칩, 키캡 안내를 관리하는 뷰 헬퍼.
package kr.t2e.koreanime.settings;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.text.Editable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import kr.t2e.koreanime.R;
import kr.t2e.koreanime.ui.ThemeStyler;
import kr.t2e.koreanime.ui.UiFeedback;

/** 동적 UiTheme.Palette 기반 설정 화면 뷰 바인딩과 상태 갱신을 전담하는 헬퍼. */
public final class SettingsViewHelper {

    public static final ImeConfig.ToggleKey[] TOGGLE_KEY_VALUES = {
            ImeConfig.ToggleKey.ALT_SPACE, ImeConfig.ToggleKey.FN_KEY, ImeConfig.ToggleKey.SHIFT_SPACE, ImeConfig.ToggleKey.CTRL_SPACE };
    private static final String[] TOGGLE_KEY_LABELS = { "Alt + Space (기본)", "Fn 키 단독 탭", "Shift + Space", "Ctrl + Space" };
    private static final ImeConfig.BarSize[] BAR_SIZE_VALUES = { ImeConfig.BarSize.COMPACT, ImeConfig.BarSize.STANDARD, ImeConfig.BarSize.LARGE };
    private static final int[] BAR_SIZE_IDS = { R.id.seg_bar_compact, R.id.seg_bar_standard, R.id.seg_bar_large };
    private static final int[] TEST_MODE_CHIP_IDS = {
            R.id.chip_mode_general, R.id.chip_mode_email, R.id.chip_mode_uri, R.id.chip_mode_password, R.id.chip_mode_number, R.id.chip_mode_phone };
    private static final int[] TEST_MODE_INPUT_TYPES = {
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE };
    private static final String[] TEST_MODE_HINTS = {
            "일반 입력란에서 한글·기호·숫자 줄을 테스트해 보세요.", "이메일 입력란 — 자동 영문과 @ 빠른 기호를 확인하세요.",
            "URL 입력란 — 자동 영문과 / 빠른 기호를 확인하세요.", "비밀번호란 — 강제 영문과 1~0 숫자 줄을 확인하세요.",
            "숫자 입력란 — 자동 숫자패드를 확인하세요.", "전화번호란 — 전화 숫자패드를 확인하세요." };
    private static final String[][] CHEATSHEET_ROWS = {
            { "Alt+Space", "한/영 전환" }, { "Q W E R T O P 길게", "쌍자음·ㅒ·ㅖ 입력" },
            { "Fn+C V X A Z", "복사·붙여넣기·잘라내기·전체선택·실행취소" }, { "Fn+I J K L", "커서 이동" },
            { "Tab · Fn+W E R", "후보 선택" }, { "Sym 탭 · 길게", "기호 패널 / 음성 입력" },
            { "ESC", "열린 패널·조합 닫기" }, { "Alt · ⇧ 배지 탭", "락 즉시 해제" }, { "하단 기호 길게", "보조 기호 입력" } };
    private static final String UTF8_BOM = "\uFEFF";

    private SettingsViewHelper() {}

    /** 지정한 한/영 전환 키 열거값의 스피너 인덱스를 반환한다. */
    public static int indexOfToggleKey(ImeConfig.ToggleKey key) {
        for (int i = 0; i < TOGGLE_KEY_VALUES.length; i++) if (TOGGLE_KEY_VALUES[i] == key) return i;
        return 0;
    }

    /** 헤더 상태 닷·라벨과 카드 내 IME 활성화 안내 문구 및 시맨틱 색상을 갱신한다. */
    public static void updateStatusViews(Activity activity, boolean enabled, boolean selected, UiTheme.Palette palette) {
        if (activity == null) return;
        UiTheme.Palette pal = paletteOrDefault(palette);
        int dotColor = enabled ? (selected ? pal.statusActive() : pal.statusStandby()) : pal.danger();
        int dotText = enabled ? (selected ? R.string.status_dot_active : R.string.status_dot_standby) : R.string.status_dot_off;
        int statusText = enabled ? (selected ? R.string.ime_status_active : R.string.ime_status_enabled) : R.string.ime_status_disabled;
        int statusColor = enabled ? (selected ? pal.textPrimary() : pal.textSecondary()) : pal.danger();
        View dotView = activity.findViewById(R.id.view_status_dot);
        if (dotView != null) dotView.setBackground(ThemeStyler.createStatusDotDrawable(activity, dotColor));
        setStatusText(activity, R.id.tv_status_dot, dotText, dotColor);
        setStatusText(activity, R.id.tv_ime_status, statusText, statusColor);
    }

    /** Android 13 이상에서 알림 권한이 미허용인 경우에만 권한 요청 버튼을 노출한다. */
    public static void updateNotificationButton(Activity activity, boolean granted) {
        if (activity == null) return;
        View btn = activity.findViewById(R.id.btn_grant_notification);
        if (btn != null) btn.setVisibility(!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ? View.VISIBLE : View.GONE);
    }

    /** 한/영 전환 키 스피너에 동적 팔레트 어댑터와 선택 변경 리스너를 설정한다. */
    public static void setupToggleKeySpinner(Activity activity, ImeConfig.ToggleKey initial, UiTheme.Palette palette,
            Consumer<ImeConfig.ToggleKey> onChanged) {
        if (activity == null) return;
        Spinner spinner = activity.findViewById(R.id.spinner_toggle_key);
        if (spinner == null) return;
        UiTheme.Palette pal = paletteOrDefault(palette);
        int initialIndex = indexOfToggleKey(initial);
        spinner.setAdapter(new ThemedSpinnerAdapter(activity, TOGGLE_KEY_LABELS, pal));
        spinner.setSelection(initialIndex, false);
        applySpinnerChrome(activity, spinner, pal);
        final int[] lastPos = { initialIndex };
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (pos < 0 || pos >= TOGGLE_KEY_VALUES.length || pos == lastPos[0]) return;
                lastPos[0] = pos;
                if (onChanged != null) onChanged.accept(TOGGLE_KEY_VALUES[pos]);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    /** 한/영 전환 키 스피너의 배경·팝업·어댑터 텍스트 색상을 최신 팔레트로 재적용한다. */
    public static void restyleToggleKeySpinner(Activity activity, UiTheme.Palette palette) {
        if (activity == null) return;
        Spinner spinner = activity.findViewById(R.id.spinner_toggle_key);
        if (spinner == null) return;
        UiTheme.Palette pal = paletteOrDefault(palette);
        applySpinnerChrome(activity, spinner, pal);
        if (spinner.getAdapter() instanceof ThemedSpinnerAdapter) ((ThemedSpinnerAdapter) spinner.getAdapter()).updatePalette(pal);
        View selectedView = spinner.getSelectedView();
        if (selectedView instanceof TextView) ((TextView) selectedView).setTextColor(pal.textPrimary());
    }

    /** 하단 바 크기 3칸 세그먼트 컨트롤 클릭 리스너를 바인딩하고 초기 상태를 반영한다. */
    public static void bindBarSizeSegment(Activity activity, ImeConfig.BarSize initial, UiTheme.Palette palette,
            Consumer<ImeConfig.BarSize> onChanged) {
        if (activity == null) return;
        UiTheme.Palette pal = paletteOrDefault(palette);
        View container = activity.findViewById(R.id.seg_bar_size);
        for (int i = 0; i < BAR_SIZE_IDS.length; i++) {
            final ImeConfig.BarSize value = BAR_SIZE_VALUES[i];
            TextView item = activity.findViewById(BAR_SIZE_IDS[i]);
            if (item == null) continue;
            item.setOnClickListener(v -> {
                if (item.isSelected()) return;
                UiTheme.Palette latest = container != null && container.getTag() instanceof UiTheme.Palette
                        ? (UiTheme.Palette) container.getTag() : pal;
                updateBarSizeSegment(activity, value, latest);
                if (onChanged != null) onChanged.accept(value);
            });
        }
        updateBarSizeSegment(activity, initial, pal);
    }

    /** 하단 바 크기 세그먼트 컨테이너와 3칸 항목의 선택 상태 및 팔레트 색상을 갱신한다. */
    public static void updateBarSizeSegment(Activity activity, ImeConfig.BarSize selected, UiTheme.Palette palette) {
        if (activity == null) return;
        UiTheme.Palette pal = paletteOrDefault(palette);
        ImeConfig.BarSize target = selected != null ? selected : ImeConfig.BarSize.STANDARD;
        View container = activity.findViewById(R.id.seg_bar_size);
        if (container != null) { container.setBackground(ThemeStyler.segmentContainerDrawable(activity, pal)); container.setTag(pal); }
        for (int i = 0; i < BAR_SIZE_IDS.length; i++) {
            TextView item = activity.findViewById(BAR_SIZE_IDS[i]);
            if (item == null) continue;
            boolean sel = BAR_SIZE_VALUES[i] == target;
            styleSelectable(item, ThemeStyler.segmentItemDrawable(activity, pal, sel), pal, sel);
        }
    }

    /** 사전·데이터 섹션의 단축어·기호·학습 사전 항목 수 카운트를 갱신한다. */
    public static void updateDataCounts(Activity activity, int shortcutCount, int symbolCount, int userDictCount) {
        if (activity == null) return;
        setTextIfPresent(activity, R.id.tv_count_shortcuts, Math.max(0, shortcutCount) + "개");
        setTextIfPresent(activity, R.id.tv_count_symbols, Math.max(0, symbolCount) + "개");
        setTextIfPresent(activity, R.id.tv_count_user_dict, Math.max(0, userDictCount) + "단어");
    }

    /** UTF-8 텍스트 파일에서 빈 줄과 # 주석 줄을 제외한 유효 항목 줄 수를 계산한다. */
    public static int countValidEntries(File file) {
        if (file == null || !file.isFile()) return 0;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            int count = 0;
            boolean firstLine = true;
            for (String line; (line = reader.readLine()) != null; ) {
                if (firstLine) { firstLine = false; if (line.startsWith(UTF8_BOM)) line = line.substring(1); }
                String trimmed = line.trim();
                if (!trimmed.isEmpty() && !trimmed.startsWith("#")) count++;
            }
            return count;
        } catch (IOException ignored) { return 0; }
    }

    /** 6종 즉석 입력 테스트 모드 칩을 바인딩하고 선택 인덱스를 et_test_input 태그에 보존한다. */
    public static void bindTestModeChips(Activity activity, UiTheme.Palette palette) {
        if (activity == null) return;
        UiTheme.Palette pal = paletteOrDefault(palette);
        EditText testInput = activity.findViewById(R.id.et_test_input);
        if (testInput != null && !(testInput.getTag() instanceof Integer)) testInput.setTag(0);
        for (int i = 0; i < TEST_MODE_CHIP_IDS.length; i++) {
            final int modeIndex = i;
            TextView chip = activity.findViewById(TEST_MODE_CHIP_IDS[i]);
            if (chip == null) continue;
            chip.setOnClickListener(v -> {
                if (testInput != null) testInput.setTag(modeIndex);
                applyChipStyles(activity, modeIndex, readSavedPalette(testInput, pal));
                applyTestInputMode(activity, testInput, modeIndex);
            });
        }
        restyleTestModeChips(activity, pal);
    }

    /** 테마 전환 시 et_test_input 태그의 선택 인덱스를 유지한 채 테스트 모드 칩을 재스타일링한다. */
    public static void restyleTestModeChips(Activity activity, UiTheme.Palette palette) {
        if (activity == null) return;
        UiTheme.Palette pal = paletteOrDefault(palette);
        EditText testInput = activity.findViewById(R.id.et_test_input);
        if (testInput != null) testInput.setTag(R.id.chip_mode_general, pal);
        applyChipStyles(activity, readSelectedChipIndex(testInput), pal);
    }

    /** 단축키 안내 컨테이너에 9개 단축키를 키캡과 설명 2열 행으로 렌더링한다. */
    public static void renderCheatsheet(Activity activity, UiTheme.Palette palette) {
        if (activity == null) return;
        LinearLayout container = activity.findViewById(R.id.cheatsheet_container);
        if (container == null) return;
        UiTheme.Palette pal = paletteOrDefault(palette);
        container.removeAllViews();
        int match = ViewGroup.LayoutParams.MATCH_PARENT, wrap = ViewGroup.LayoutParams.WRAP_CONTENT;
        int rowGap = UiFeedback.dpToPx(activity, 8), colGap = UiFeedback.dpToPx(activity, 12);
        int padH = UiFeedback.dpToPx(activity, 8), padV = UiFeedback.dpToPx(activity, 4);
        for (int i = 0; i < CHEATSHEET_ROWS.length; i++) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(match, wrap);
            if (i > 0) rowLp.topMargin = rowGap;
            row.setLayoutParams(rowLp);
            TextView keyCap = buildCheatsheetText(activity, CHEATSHEET_ROWS[i][0], 11f, pal.textPrimary());
            keyCap.setTypeface(Typeface.MONOSPACE);
            keyCap.setSingleLine(true);
            keyCap.setBackground(ThemeStyler.keyDrawable(activity, pal, 4));
            keyCap.setPadding(padH, padV, padH, padV);
            LinearLayout.LayoutParams keyLp = new LinearLayout.LayoutParams(wrap, wrap);
            keyLp.setMarginEnd(colGap);
            keyCap.setLayoutParams(keyLp);
            TextView desc = buildCheatsheetText(activity, CHEATSHEET_ROWS[i][1], 12f, pal.textSecondary());
            desc.setLayoutParams(new LinearLayout.LayoutParams(0, wrap, 1f));
            row.addView(keyCap); row.addView(desc); container.addView(row);
        }
    }

    private static TextView buildCheatsheetText(Activity a, String text, float sp, int color) {
        TextView tv = new TextView(a);
        tv.setText(text); tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); tv.setTextColor(color);
        return tv;
    }

    private static void styleSelectable(TextView tv, Drawable bg, UiTheme.Palette pal, boolean sel) {
        tv.setSelected(sel); tv.setBackground(bg);
        tv.setTextColor(sel ? pal.onAccent() : pal.textSecondary());
        tv.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    private static void applyChipStyles(Activity activity, int selectedIndex, UiTheme.Palette pal) {
        for (int i = 0; i < TEST_MODE_CHIP_IDS.length; i++) {
            TextView chip = activity.findViewById(TEST_MODE_CHIP_IDS[i]);
            if (chip != null) styleSelectable(chip, ThemeStyler.chipDrawable(activity, pal, i == selectedIndex, 4), pal, i == selectedIndex);
        }
    }

    private static void applyTestInputMode(Activity activity, EditText testInput, int modeIndex) {
        if (testInput == null) return;
        testInput.setInputType(TEST_MODE_INPUT_TYPES[modeIndex]);
        testInput.setHint(TEST_MODE_HINTS[modeIndex]);
        Editable text = testInput.getText();
        if (text != null) testInput.setSelection(text.length());
        testInput.requestFocus();
        InputMethodManager imm = activity.getSystemService(InputMethodManager.class);
        if (imm != null) imm.restartInput(testInput);
    }

    private static int readSelectedChipIndex(EditText input) {
        int saved = (input != null && input.getTag() instanceof Integer) ? (Integer) input.getTag() : -1;
        return (saved >= 0 && saved < TEST_MODE_CHIP_IDS.length) ? saved : 0;
    }
    private static void applySpinnerChrome(Activity a, Spinner s, UiTheme.Palette p) {
        s.setBackground(ThemeStyler.inputDrawable(a, p, 4));
        s.setPopupBackgroundDrawable(new ColorDrawable(p.bgCard()));
    }
    private static UiTheme.Palette readSavedPalette(EditText input, UiTheme.Palette fallback) {
        Object tag = input != null ? input.getTag(R.id.chip_mode_general) : null;
        return tag instanceof UiTheme.Palette ? (UiTheme.Palette) tag : fallback;
    }
    private static void setStatusText(Activity a, int id, int res, int c) { TextView v = a.findViewById(id); if (v != null) { v.setText(res); v.setTextColor(c); } }
    private static void setTextIfPresent(Activity a, int id, String t) { TextView v = a.findViewById(id); if (v != null) v.setText(t); }
    private static UiTheme.Palette paletteOrDefault(UiTheme.Palette p) { return p != null ? p : UiTheme.resolve(UiTheme.Spec.defaults()); }

    private static final class ThemedSpinnerAdapter extends ArrayAdapter<String> {
        private UiTheme.Palette palette;
        ThemedSpinnerAdapter(Activity a, String[] labels, UiTheme.Palette p) {
            super(a, R.layout.item_spinner_linear, labels);
            setDropDownViewResource(R.layout.item_spinner_linear);
            this.palette = p;
        }
        void updatePalette(UiTheme.Palette next) { this.palette = next; notifyDataSetChanged(); }
        @Override public View getView(int pos, View cv, ViewGroup parent) { return tintText(super.getView(pos, cv, parent)); }
        @Override public View getDropDownView(int pos, View cv, ViewGroup parent) {
            View v = tintText(super.getDropDownView(pos, cv, parent));
            v.setBackgroundColor(palette.bgCard());
            return v;
        }
        private View tintText(View v) { if (v instanceof TextView) ((TextView) v).setTextColor(palette.textPrimary()); return v; }
    }
}
