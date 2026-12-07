// Android SharedPreferences로 한국어 IME 설정을 저장하고 불러오는 영속성 래퍼.
package kr.t2e.koreanime.settings;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Objects;

/**
 * 한국어 IME의 사용자 설정을 {@link SharedPreferences}에 저장하고 읽어온다.
 */
public final class ImePrefs {

    public static final String PREFS_NAME = "t2e_korean_ime_prefs";

    public static final String KEY_TOGGLE_KEY = "toggle_key";
    public static final String KEY_LONG_PRESS_DOUBLE = "long_press_double";
    public static final String KEY_DOUBLE_TAP_CONSONANT = "double_tap_consonant";
    public static final String KEY_SPACE_DOUBLE_PERIOD = "space_double_period";
    public static final String KEY_FN_AS_CTRL = "fn_as_ctrl";
    public static final String KEY_SYM_LONG_PRESS_VOICE = "sym_long_press_voice";
    public static final String KEY_SHOW_CANDIDATE_BAR = "show_candidate_bar";
    public static final String KEY_ALT_WER_CANDIDATE_SELECT = "alt_wer_candidate_select";
    public static final String KEY_SHOW_NUMBER_ROW = "show_number_row";
    public static final String KEY_SHOW_QUICK_SYMBOL_ROW = "show_quick_symbol_row";
    public static final String KEY_CUSTOM_SYMBOLS_RAW = "custom_symbols_raw";
    public static final String KEY_BAR_SIZE = "bar_size";
    public static final String KEY_AUTO_ENGLISH_EMAIL_URL = "auto_english_email_url";
    public static final String KEY_SHOW_LANG_TOAST = "show_lang_toast";
    public static final String KEY_HAPTIC_FEEDBACK = "haptic_feedback";
    public static final String KEY_THEME_PRESET = "theme_preset";
    public static final String KEY_THEME_CUSTOM_BG = "theme_custom_bg";
    public static final String KEY_THEME_CUSTOM_KEY = "theme_custom_key";
    public static final String KEY_THEME_CUSTOM_ACCENT = "theme_custom_accent";

    private final SharedPreferences prefs;

    /** 애플리케이션 컨텍스트를 사용해 IME 프리퍼런스 인스턴스를 초기화한다. */
    public ImePrefs(Context context) {
        Objects.requireNonNull(context, "context must not be null");
        Context appContext = context.getApplicationContext();
        Context target = appContext != null ? appContext : context;
        this.prefs = target.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** 저장된 모든 설정 항목을 기본값과 함께 읽어 불변 {@link ImeConfig}로 반환한다. */
    public ImeConfig loadConfig() {
        ImeConfig defaults = ImeConfig.defaults();
        String toggleKeyRaw = prefs.getString(KEY_TOGGLE_KEY, defaults.toggleKey().name());
        ImeConfig.ToggleKey toggleKey = parseToggleKey(toggleKeyRaw);
        String barSizeRaw = prefs.getString(KEY_BAR_SIZE, defaults.barSize().name());
        ImeConfig.BarSize barSize = parseBarSize(barSizeRaw);
        String customSymbolsRaw = prefs.getString(
                KEY_CUSTOM_SYMBOLS_RAW,
                defaults.customSymbolsRaw()
        );
        UiTheme.Spec defaultTheme = defaults.themeSpec();
        UiTheme.Preset preset = UiTheme.Preset.parse(
                prefs.getString(KEY_THEME_PRESET, defaultTheme.preset().name())
        );
        int customBg = UiTheme.parseHex(
                prefs.getString(KEY_THEME_CUSTOM_BG, null),
                defaultTheme.customBg()
        );
        int customKey = UiTheme.parseHex(
                prefs.getString(KEY_THEME_CUSTOM_KEY, null),
                defaultTheme.customKey()
        );
        int customAccent = UiTheme.parseHex(
                prefs.getString(KEY_THEME_CUSTOM_ACCENT, null),
                defaultTheme.customAccent()
        );
        UiTheme.Spec themeSpec = new UiTheme.Spec(preset, customBg, customKey, customAccent);

        return new ImeConfig.Builder()
                .toggleKey(toggleKey)
                .barSize(barSize)
                .longPressDouble(prefs.getBoolean(KEY_LONG_PRESS_DOUBLE, defaults.longPressDouble()))
                .doubleTapConsonant(prefs.getBoolean(
                        KEY_DOUBLE_TAP_CONSONANT,
                        defaults.doubleTapConsonant()
                ))
                .spaceDoublePeriod(prefs.getBoolean(
                        KEY_SPACE_DOUBLE_PERIOD,
                        defaults.spaceDoublePeriod()
                ))
                .fnAsCtrl(prefs.getBoolean(KEY_FN_AS_CTRL, defaults.fnAsCtrl()))
                .symLongPressVoice(prefs.getBoolean(
                        KEY_SYM_LONG_PRESS_VOICE,
                        defaults.symLongPressVoice()
                ))
                .showCandidateBar(prefs.getBoolean(
                        KEY_SHOW_CANDIDATE_BAR,
                        defaults.showCandidateBar()
                ))
                .altWerCandidateSelect(prefs.getBoolean(
                        KEY_ALT_WER_CANDIDATE_SELECT,
                        defaults.altWerCandidateSelect()
                ))
                .showNumberRow(prefs.getBoolean(KEY_SHOW_NUMBER_ROW, defaults.showNumberRow()))
                .showQuickSymbolRow(prefs.getBoolean(
                        KEY_SHOW_QUICK_SYMBOL_ROW,
                        defaults.showQuickSymbolRow()
                ))
                .autoEnglishOnEmailUrl(prefs.getBoolean(
                        KEY_AUTO_ENGLISH_EMAIL_URL,
                        defaults.autoEnglishOnEmailUrl()
                ))
                .showLangToast(prefs.getBoolean(KEY_SHOW_LANG_TOAST, defaults.showLangToast()))
                .hapticFeedback(prefs.getBoolean(KEY_HAPTIC_FEEDBACK, defaults.hapticFeedback()))
                .customSymbolsRaw(customSymbolsRaw)
                .themeSpec(themeSpec)
                .build();
    }

    /** 한영 전환 키 조합 설정을 저장한다. */
    public void setToggleKey(ImeConfig.ToggleKey key) {
        ImeConfig.ToggleKey safeKey = key != null ? key : ImeConfig.ToggleKey.ALT_SPACE;
        prefs.edit().putString(KEY_TOGGLE_KEY, safeKey.name()).apply();
    }

    /** 하단 보조 바와 숫자 패드 크기 프리셋을 저장한다. */
    public void setBarSize(ImeConfig.BarSize size) {
        ImeConfig.BarSize safeSize = size != null ? size : ImeConfig.BarSize.STANDARD;
        prefs.edit().putString(KEY_BAR_SIZE, safeSize.name()).apply();
    }

    /** 길게 눌러 쌍자음 입력 옵션을 저장한다. */
    public void setLongPressDouble(boolean v) {
        prefs.edit().putBoolean(KEY_LONG_PRESS_DOUBLE, v).apply();
    }

    /** 자음 두 번 눌러 쌍자음 입력 옵션을 저장한다. */
    public void setDoubleTapConsonant(boolean v) {
        prefs.edit().putBoolean(KEY_DOUBLE_TAP_CONSONANT, v).apply();
    }

    /** 스페이스 두 번 눌러 마침표 입력 옵션을 저장한다. */
    public void setSpaceDoublePeriod(boolean v) {
        prefs.edit().putBoolean(KEY_SPACE_DOUBLE_PERIOD, v).apply();
    }

    /** Fn 키를 Ctrl로 동작시키는 옵션을 저장한다. */
    public void setFnAsCtrl(boolean v) {
        prefs.edit().putBoolean(KEY_FN_AS_CTRL, v).apply();
    }

    /** Sym 키 길게 눌러 음성 입력 호출 옵션을 저장한다. */
    public void setSymLongPressVoice(boolean v) {
        prefs.edit().putBoolean(KEY_SYM_LONG_PRESS_VOICE, v).apply();
    }

    /** 후보 추천 바 표시 여부를 저장한다. */
    public void setShowCandidateBar(boolean v) {
        prefs.edit().putBoolean(KEY_SHOW_CANDIDATE_BAR, v).apply();
    }

    /** Alt+W/E/R 후보 선택 단축키 활성화 여부를 저장한다. */
    public void setAltWerCandidateSelect(boolean v) {
        prefs.edit().putBoolean(KEY_ALT_WER_CANDIDATE_SELECT, v).apply();
    }

    /** 숫자 행 표시 여부를 저장한다. */
    public void setShowNumberRow(boolean v) {
        prefs.edit().putBoolean(KEY_SHOW_NUMBER_ROW, v).apply();
    }

    /** 빠른 기호 행 표시 여부를 저장한다. */
    public void setShowQuickSymbolRow(boolean v) {
        prefs.edit().putBoolean(KEY_SHOW_QUICK_SYMBOL_ROW, v).apply();
    }

    /** 이메일·URL 입력창 진입 시 자동 영문 전환 옵션을 저장한다. */
    public void setAutoEnglishOnEmailUrl(boolean v) {
        prefs.edit().putBoolean(KEY_AUTO_ENGLISH_EMAIL_URL, v).apply();
    }

    /** 한영 전환 시 토스트 안내 표시 여부를 저장한다. */
    public void setShowLangToast(boolean v) {
        prefs.edit().putBoolean(KEY_SHOW_LANG_TOAST, v).apply();
    }

    /** 키 입력 햅틱 피드백 활성화 여부를 저장한다. */
    public void setHapticFeedback(boolean v) {
        prefs.edit().putBoolean(KEY_HAPTIC_FEEDBACK, v).apply();
    }

    /** 사용자 지정 기호 원본 문자열을 저장한다. */
    public void setCustomSymbolsRaw(String raw) {
        String value = raw != null ? raw : ImeConfig.DEFAULT_CUSTOM_SYMBOLS;
        prefs.edit().putString(KEY_CUSTOM_SYMBOLS_RAW, value).apply();
    }

    /** 사용자 지정 기호 목록을 기본값으로 복원한다. */
    public void resetCustomSymbols() {
        setCustomSymbolsRaw(ImeConfig.DEFAULT_CUSTOM_SYMBOLS);
    }

    /** 테마 프리셋과 사용자 지정 3색 명세를 단일 트랜잭션으로 저장한다. */
    public void setThemeSpec(UiTheme.Spec spec) {
        UiTheme.Spec safe = spec != null ? spec : UiTheme.Spec.defaults();
        prefs.edit()
                .putString(KEY_THEME_PRESET, safe.preset().name())
                .putString(KEY_THEME_CUSTOM_BG, UiTheme.formatHex(safe.customBg()))
                .putString(KEY_THEME_CUSTOM_KEY, UiTheme.formatHex(safe.customKey()))
                .putString(KEY_THEME_CUSTOM_ACCENT, UiTheme.formatHex(safe.customAccent()))
                .apply();
    }

    /** 테마 프리셋 선택값을 저장한다. */
    public void setThemePreset(UiTheme.Preset preset) {
        UiTheme.Preset safe = preset != null ? preset : UiTheme.Preset.MONOCHROME;
        prefs.edit().putString(KEY_THEME_PRESET, safe.name()).apply();
    }

    /**
     * 모든 IME 설정 항목을 기본값으로 초기화한다.
     * Android API 26~29에서 {@code editor.clear()}가 변경 리스너를 호출하지 않거나
     * {@code dict_reload_ts} 키까지 삭제하는 문제를 피하기 위해 19개 설정 키를 명시적으로 덮어쓴다.
     */
    public void resetAll() {
        ImeConfig d = ImeConfig.defaults();
        UiTheme.Spec theme = d.themeSpec();
        prefs.edit()
                .putString(KEY_TOGGLE_KEY, d.toggleKey().name())
                .putBoolean(KEY_LONG_PRESS_DOUBLE, d.longPressDouble())
                .putBoolean(KEY_DOUBLE_TAP_CONSONANT, d.doubleTapConsonant())
                .putBoolean(KEY_SPACE_DOUBLE_PERIOD, d.spaceDoublePeriod())
                .putBoolean(KEY_FN_AS_CTRL, d.fnAsCtrl())
                .putBoolean(KEY_SYM_LONG_PRESS_VOICE, d.symLongPressVoice())
                .putBoolean(KEY_SHOW_CANDIDATE_BAR, d.showCandidateBar())
                .putBoolean(KEY_SHOW_NUMBER_ROW, d.showNumberRow())
                .putBoolean(KEY_SHOW_QUICK_SYMBOL_ROW, d.showQuickSymbolRow())
                .putBoolean(KEY_ALT_WER_CANDIDATE_SELECT, d.altWerCandidateSelect())
                .putString(KEY_CUSTOM_SYMBOLS_RAW, d.customSymbolsRaw())
                .putString(KEY_BAR_SIZE, d.barSize().name())
                .putBoolean(KEY_AUTO_ENGLISH_EMAIL_URL, d.autoEnglishOnEmailUrl())
                .putBoolean(KEY_SHOW_LANG_TOAST, d.showLangToast())
                .putBoolean(KEY_HAPTIC_FEEDBACK, d.hapticFeedback())
                .putString(KEY_THEME_PRESET, theme.preset().name())
                .putString(KEY_THEME_CUSTOM_BG, UiTheme.formatHex(theme.customBg()))
                .putString(KEY_THEME_CUSTOM_KEY, UiTheme.formatHex(theme.customKey()))
                .putString(KEY_THEME_CUSTOM_ACCENT, UiTheme.formatHex(theme.customAccent()))
                .apply();
    }

    /** 프리퍼런스 변경 리스너를 등록한다. */
    public void registerListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        if (listener != null) {
            prefs.registerOnSharedPreferenceChangeListener(listener);
        }
    }

    /** 등록된 프리퍼런스 변경 리스너를 해제한다. */
    public void unregisterListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        if (listener != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(listener);
        }
    }

    private static ImeConfig.ToggleKey parseToggleKey(String raw) {
        if (raw == null || raw.isEmpty()) {
            return ImeConfig.ToggleKey.ALT_SPACE;
        }
        try {
            return ImeConfig.ToggleKey.valueOf(raw);
        } catch (IllegalArgumentException ignored) {
            return ImeConfig.ToggleKey.ALT_SPACE;
        }
    }

    private static ImeConfig.BarSize parseBarSize(String raw) {
        if (raw == null || raw.isEmpty()) {
            return ImeConfig.BarSize.STANDARD;
        }
        try {
            return ImeConfig.BarSize.valueOf(raw);
        } catch (IllegalArgumentException ignored) {
            return ImeConfig.BarSize.STANDARD;
        }
    }
}
