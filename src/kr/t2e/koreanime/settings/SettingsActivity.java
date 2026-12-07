// T2E 한글 물리 키보드의 활성화 상태, UI 테마, 입력 옵션, 사전·기호 데이터, 테스트 모드를 관리하는 설정 액티비티.
package kr.t2e.koreanime.settings;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.util.List;

import kr.t2e.koreanime.R;
import kr.t2e.koreanime.dict.ShortcutDictionary;
import kr.t2e.koreanime.ui.ThemeStyler;

/** T2E 한글 키보드의 동적 테마 기반 설정 화면 액티비티. */
public class SettingsActivity extends Activity {

    public static final String USER_DICT_FILE = "user_dict.tsv";
    public static final String SHORTCUTS_FILE = "shortcuts.tsv";
    public static final String PREF_DICT_RELOAD_TS = "dict_reload_ts";

    private static final String IME_ID_PREFIX = "kr.t2e.koreanime/";
    private static final String IME_PACKAGE = "kr.t2e.koreanime";
    private static final int REQ_POST_NOTIFICATIONS = 1001;

    private ImePrefs prefs;
    private UiTheme.Spec currentThemeSpec;
    private UiTheme.Palette currentPalette;
    private ImeConfig.BarSize currentBarSize;
    private boolean bindingUi;
    private boolean notifRequestedOnce;

    private interface BooleanConsumer { void accept(boolean value); }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        prefs = new ImePrefs(this);
        ImeConfig config = prefs.loadConfig();
        currentThemeSpec = config.themeSpec();
        currentPalette = UiTheme.resolve(currentThemeSpec);
        currentBarSize = config.barSize();

        bindClickListeners();
        SettingsThemeApplier.bindPresetChips(this, this::handlePresetSelected);
        SettingsViewHelper.setupToggleKeySpinner(this, config.toggleKey(), currentPalette,
                key -> { if (!bindingUi) prefs.setToggleKey(key); });
        SettingsViewHelper.bindBarSizeSegment(this, currentBarSize, currentPalette, size -> {
            currentBarSize = size;
            if (!bindingUi) prefs.setBarSize(size);
        });
        syncSwitches(config, true);
        SettingsViewHelper.bindTestModeChips(this, currentPalette);
        applyThemeToUi(currentThemeSpec);

        if (savedInstanceState == null && !hasNotificationPermission()) requestNotificationPermission();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatusAndCounts();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) refreshStatusAndCounts();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refreshStatusAndCounts();
    }

    private void bindClickListeners() {
        findViewById(R.id.btn_open_ime_settings).setOnClickListener(v -> startActivitySafely(
                new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS), "입력기 설정 화면을 열 수 없습니다."));
        findViewById(R.id.btn_pick_ime).setOnClickListener(v -> showImePicker());
        findViewById(R.id.btn_grant_notification).setOnClickListener(v -> handleGrantNotificationClick());
        findViewById(R.id.row_custom_colors).setOnClickListener(v -> openThemeColorDialog());
        findViewById(R.id.btn_manage_shortcuts).setOnClickListener(v -> openShortcutsDialog());
        findViewById(R.id.btn_manage_symbols).setOnClickListener(v ->
                CustomSymbolDialog.show(this, prefs, currentPalette, this::refreshDataCounts));
        findViewById(R.id.btn_clear_user_dict).setOnClickListener(v -> confirmClearUserDict());
        findViewById(R.id.btn_reset_settings).setOnClickListener(v -> confirmResetSettings());
    }

    private void handlePresetSelected(UiTheme.Preset preset) {
        if (preset == null) return;
        if (preset == UiTheme.Preset.CUSTOM) {
            openThemeColorDialog();
            return;
        }
        UiTheme.Spec base = currentThemeSpec != null ? currentThemeSpec : UiTheme.Spec.defaults();
        applyNewThemeSpec(base.withPreset(preset));
    }

    private void openThemeColorDialog() {
        ThemeColorDialog.show(this, currentThemeSpec, this::applyNewThemeSpec);
    }

    private void applyNewThemeSpec(UiTheme.Spec spec) {
        UiTheme.Spec safe = spec != null ? spec : UiTheme.Spec.defaults();
        prefs.setThemeSpec(safe);
        applyThemeToUi(safe);
    }

    private void applyThemeToUi(UiTheme.Spec spec) {
        currentThemeSpec = spec != null ? spec : UiTheme.Spec.defaults();
        currentPalette = UiTheme.resolve(currentThemeSpec);
        SettingsThemeApplier.apply(this, currentThemeSpec, currentPalette);
        SettingsViewHelper.restyleToggleKeySpinner(this, currentPalette);
        SettingsViewHelper.updateBarSizeSegment(this, currentBarSize, currentPalette);
        SettingsViewHelper.restyleTestModeChips(this, currentPalette);
        SettingsViewHelper.renderCheatsheet(this, currentPalette);
        refreshStatusAndCounts();
    }

    private void applyConfigToUi(ImeConfig config) {
        bindingUi = true;
        try {
            setSpinnerSelection(R.id.spinner_toggle_key, SettingsViewHelper.indexOfToggleKey(config.toggleKey()));
            currentBarSize = config.barSize();
            syncSwitches(config, false);
            applyThemeToUi(config.themeSpec());
        } finally {
            bindingUi = false;
        }
    }

    private void syncSwitches(ImeConfig config, boolean attachListeners) {
        syncSwitch(R.id.sw_long_press_double, config.longPressDouble(), prefs::setLongPressDouble, attachListeners);
        syncSwitch(R.id.sw_double_tap_consonant, config.doubleTapConsonant(), prefs::setDoubleTapConsonant, attachListeners);
        syncSwitch(R.id.sw_space_double_period, config.spaceDoublePeriod(), prefs::setSpaceDoublePeriod, attachListeners);
        syncSwitch(R.id.sw_fn_as_ctrl, config.fnAsCtrl(), prefs::setFnAsCtrl, attachListeners);
        syncSwitch(R.id.sw_sym_long_voice, config.symLongPressVoice(), prefs::setSymLongPressVoice, attachListeners);
        syncSwitch(R.id.sw_auto_english_email_url, config.autoEnglishOnEmailUrl(), prefs::setAutoEnglishOnEmailUrl, attachListeners);
        syncSwitch(R.id.sw_show_lang_toast, config.showLangToast(), prefs::setShowLangToast, attachListeners);
        syncSwitch(R.id.sw_haptic_feedback, config.hapticFeedback(), prefs::setHapticFeedback, attachListeners);
        syncSwitch(R.id.sw_show_candidate_bar, config.showCandidateBar(), prefs::setShowCandidateBar, attachListeners);
        syncSwitch(R.id.sw_show_number_row, config.showNumberRow(), prefs::setShowNumberRow, attachListeners);
        syncSwitch(R.id.sw_show_quick_symbol_row, config.showQuickSymbolRow(), prefs::setShowQuickSymbolRow, attachListeners);
        syncSwitch(R.id.sw_alt_wer_select, config.altWerCandidateSelect(), prefs::setAltWerCandidateSelect, attachListeners);
    }

    private void syncSwitch(int viewId, boolean checked, BooleanConsumer onChanged, boolean attachListener) {
        Switch sw = findViewById(viewId);
        if (sw == null) return;
        sw.setChecked(checked);
        if (attachListener) {
            sw.setOnCheckedChangeListener((buttonView, isChecked) -> { if (!bindingUi) onChanged.accept(isChecked); });
        }
    }

    private void setSpinnerSelection(int viewId, int position) {
        Spinner spinner = findViewById(viewId);
        if (spinner != null) spinner.setSelection(position, false);
    }

    private boolean hasNotificationPermission() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestNotificationPermission() {
        notifRequestedOnce = true;
        requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, REQ_POST_NOTIFICATIONS);
    }

    private void handleGrantNotificationClick() {
        if (hasNotificationPermission()) { refreshStatusAndCounts(); return; }
        if (!notifRequestedOnce || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            requestNotificationPermission();
            return;
        }
        Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        startActivitySafely(intent, "알림 설정 화면을 열 수 없습니다.");
    }

    private void startActivitySafely(Intent intent, String errorMessage) {
        try { startActivity(intent); } catch (ActivityNotFoundException ignored) { toast(errorMessage); }
    }

    private void showImePicker() {
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null) imm.showInputMethodPicker();
    }

    private void openShortcutsDialog() {
        File shortcutsFile = new File(getFilesDir(), SHORTCUTS_FILE);
        ShortcutDictionary dict = new ShortcutDictionary();
        try {
            dict.loadFromFile(shortcutsFile);
        } catch (IOException e) {
            toast("단축어 사전을 불러오지 못했습니다.");
            return;
        }
        ShortcutManageDialog.show(this, dict, shortcutsFile, currentPalette, () -> {
            notifyDictReload();
            refreshDataCounts();
        });
    }

    private void confirmClearUserDict() {
        showConfirmDialog("학습 사전 초기화", "학습된 사용자 단어 기록을 모두 삭제할까요?", "초기화", this::clearUserDict);
    }

    private void clearUserDict() {
        File userDictFile = new File(getFilesDir(), USER_DICT_FILE);
        if (userDictFile.exists() && !userDictFile.delete()) {
            toast("학습 사전 초기화에 실패했습니다.");
            return;
        }
        notifyDictReload();
        refreshDataCounts();
        toast("학습 사전을 초기화했습니다.");
    }

    private void confirmResetSettings() {
        showConfirmDialog("설정 기본값 복원", "모든 입력 설정과 사용자 기호를 기본값으로 복원할까요?", "복원", () -> {
            prefs.resetAll();
            applyConfigToUi(prefs.loadConfig());
            toast("모든 설정을 기본값으로 복원했습니다.");
        });
    }

    private void showConfirmDialog(String title, String message, String positiveLabel, Runnable onConfirm) {
        new AlertDialog.Builder(this, ThemeStyler.dialogThemeRes(currentPalette))
                .setTitle(title).setMessage(message)
                .setPositiveButton(positiveLabel, (dialog, which) -> onConfirm.run())
                .setNegativeButton("취소", null).show();
    }

    private void notifyDictReload() {
        getSharedPreferences(ImePrefs.PREFS_NAME, MODE_PRIVATE).edit()
                .putLong(PREF_DICT_RELOAD_TS, System.currentTimeMillis()).apply();
    }

    private void refreshStatusAndCounts() {
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        SettingsViewHelper.updateStatusViews(this, isImeEnabled(imm), isImeSelected(), currentPalette);
        SettingsViewHelper.updateNotificationButton(this, hasNotificationPermission());
        refreshDataCounts();
    }

    private void refreshDataCounts() {
        if (prefs == null) return;
        File filesDir = getFilesDir();
        int shortcutCount = SettingsViewHelper.countValidEntries(new File(filesDir, SHORTCUTS_FILE));
        int symbolCount = prefs.loadConfig().customSymbols().size();
        int userDictCount = SettingsViewHelper.countValidEntries(new File(filesDir, USER_DICT_FILE));
        SettingsViewHelper.updateDataCounts(this, shortcutCount, symbolCount, userDictCount);
    }

    private boolean isImeEnabled(InputMethodManager imm) {
        if (imm == null) return false;
        List<InputMethodInfo> enabledList = imm.getEnabledInputMethodList();
        if (enabledList == null) return false;
        for (InputMethodInfo info : enabledList) {
            if (info == null) continue;
            String id = info.getId();
            if ((id != null && id.startsWith(IME_ID_PREFIX)) || IME_PACKAGE.equals(info.getPackageName())) return true;
        }
        return false;
    }

    private boolean isImeSelected() {
        try {
            String defaultIme = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            return defaultIme != null && defaultIme.startsWith(IME_ID_PREFIX);
        } catch (SecurityException ignored) {
            return false;
        }
    }

    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }
}
