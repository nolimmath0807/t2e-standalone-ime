// 설정 화면 전체 뷰, 시스템 바, 7종 테마 프리셋 칩 및 커스텀 3색 도트에 동적 테마 팔레트를 적용한다.
package kr.t2e.koreanime.settings;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import java.util.function.Consumer;

import kr.t2e.koreanime.R;
import kr.t2e.koreanime.ui.ThemeStyler;

/** {@link SettingsActivity}의 모든 정적 뷰와 시스템 바에 {@link UiTheme} 색상을 실시간 반영한다. */
public final class SettingsThemeApplier {

    private static final int RADIUS_CARD_DP = 12;
    private static final int RADIUS_BUTTON_DP = 8;
    private static final int RADIUS_CHIP_DP = 8;
    private static final int RADIUS_INPUT_DP = 8;
    private static final int PRESET_SWATCH_DP = 10;
    private static final int CUSTOM_DOT_DP = 12;

    private static final UiTheme.Preset[] PRESETS = {
            UiTheme.Preset.MONOCHROME,
            UiTheme.Preset.OLED_BLACK,
            UiTheme.Preset.LIGHT,
            UiTheme.Preset.FOREST,
            UiTheme.Preset.AMBER,
            UiTheme.Preset.SLATE,
            UiTheme.Preset.CUSTOM
    };

    private static final int[] PRESET_CHIP_IDS = {
            R.id.preset_monochrome, R.id.preset_oled_black, R.id.preset_light, R.id.preset_forest,
            R.id.preset_amber, R.id.preset_slate, R.id.preset_custom
    };

    private static final int[] PRESET_SWATCH_IDS = {
            R.id.swatch_monochrome, R.id.swatch_oled_black, R.id.swatch_light, R.id.swatch_forest,
            R.id.swatch_amber, R.id.swatch_slate, R.id.swatch_custom
    };

    private static final int[] PRESET_LABEL_IDS = {
            R.id.label_preset_monochrome, R.id.label_preset_oled_black, R.id.label_preset_light,
            R.id.label_preset_forest, R.id.label_preset_amber, R.id.label_preset_slate,
            R.id.label_preset_custom
    };

    private static final int[] CARD_IDS = {
            R.id.card_status, R.id.card_theme, R.id.card_input, R.id.card_bar,
            R.id.card_data, R.id.card_test, R.id.card_cheatsheet
    };

    private static final int[] DIVIDER_IDS = {
            R.id.div_theme_custom, R.id.div_input_1, R.id.div_bar_1,
            R.id.div_data_1, R.id.div_data_2, R.id.div_data_3
    };

    private static final int[] PRIMARY_TEXT_IDS = {
            R.id.tv_header_title, R.id.tv_custom_colors_title,
            R.id.tv_label_toggle_key, R.id.tv_label_bar_size,
            R.id.tv_title_shortcuts, R.id.tv_title_symbols, R.id.tv_title_user_dict
    };

    private static final int[] SECONDARY_TEXT_IDS = {
            R.id.tv_custom_colors_action,
            R.id.tv_count_shortcuts, R.id.tv_count_symbols, R.id.tv_count_user_dict
    };

    private static final int[] MUTED_TEXT_IDS = {
            R.id.lbl_section_status, R.id.lbl_section_theme, R.id.lbl_section_input,
            R.id.lbl_section_bar, R.id.lbl_section_data, R.id.lbl_section_test,
            R.id.lbl_section_cheatsheet, R.id.tv_tip_shortcut, R.id.tv_version_footer,
            R.id.tv_chev_shortcuts, R.id.tv_chev_symbols
    };

    private static final int[] SWITCH_IDS = {
            R.id.sw_long_press_double, R.id.sw_double_tap_consonant, R.id.sw_space_double_period,
            R.id.sw_fn_as_ctrl, R.id.sw_sym_long_voice, R.id.sw_auto_english_email_url,
            R.id.sw_show_lang_toast, R.id.sw_haptic_feedback, R.id.sw_show_candidate_bar,
            R.id.sw_show_number_row, R.id.sw_show_quick_symbol_row, R.id.sw_alt_wer_select
    };

    private SettingsThemeApplier() {}

    /** 설정 액티비티 전체 뷰와 시스템 바에 지정된 테마 명세와 파생 팔레트를 즉시 적용한다. */
    public static void apply(Activity activity, UiTheme.Spec spec, UiTheme.Palette palette) {
        if (activity == null) return;
        UiTheme.Spec safeSpec = spec != null ? spec : UiTheme.Spec.defaults();
        UiTheme.Palette pal = palette != null ? palette : UiTheme.resolve(safeSpec);

        applySystemBars(activity, pal);
        applySurfacesAndText(activity, pal);
        applyActionButtons(activity, pal);
        applyPresetChips(activity, safeSpec, pal);
        applyCustomDots(activity, safeSpec, pal);
        applyInputControls(activity, pal);
        applyTestInput(activity, pal);
    }

    /** 7종 테마 프리셋 칩 클릭 리스너를 바인딩해 선택된 프리셋을 콜백으로 전달한다. */
    public static void bindPresetChips(Activity activity, Consumer<UiTheme.Preset> onPresetSelected) {
        if (activity == null) return;
        for (int i = 0; i < PRESETS.length; i++) {
            View chip = activity.findViewById(PRESET_CHIP_IDS[i]);
            if (chip == null) continue;
            final UiTheme.Preset preset = PRESETS[i];
            chip.setOnClickListener(v -> {
                if (onPresetSelected != null) onPresetSelected.accept(preset);
            });
        }
    }

    private static void applySystemBars(Activity activity, UiTheme.Palette pal) {
        Window window = activity.getWindow();
        if (window == null) return;
        window.setBackgroundDrawable(new ColorDrawable(pal.bgSettings()));
        setSystemBarColors(window, pal.bgSettings());
        boolean light = pal.isLightTheme();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(light ? mask : 0, mask);
            }
        } else {
            applyLegacySystemBarAppearance(window, light);
        }
    }

    @SuppressWarnings("deprecation")
    private static void setSystemBarColors(Window window, int color) {
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setStatusBarColor(color);
        window.setNavigationBarColor(color);
    }

    @SuppressWarnings("deprecation")
    private static void applyLegacySystemBarAppearance(Window window, boolean light) {
        View decor = window.getDecorView();
        if (decor == null) return;
        int lightFlags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        int flags = decor.getSystemUiVisibility();
        decor.setSystemUiVisibility(light ? (flags | lightFlags) : (flags & ~lightFlags));
    }

    private static void applySurfacesAndText(Activity activity, UiTheme.Palette pal) {
        View root = activity.findViewById(R.id.settings_scroll_root);
        if (root != null) root.setBackgroundColor(pal.bgSettings());

        for (int cardId : CARD_IDS) {
            View card = activity.findViewById(cardId);
            if (card != null) card.setBackground(ThemeStyler.cardDrawable(activity, pal, RADIUS_CARD_DP));
        }
        for (int divId : DIVIDER_IDS) {
            View divider = activity.findViewById(divId);
            if (divider != null) divider.setBackgroundColor(pal.divider());
        }
        setTextColors(activity, PRIMARY_TEXT_IDS, pal.textPrimary());
        setTextColors(activity, SECONDARY_TEXT_IDS, pal.textSecondary());
        setTextColors(activity, MUTED_TEXT_IDS, pal.textMuted());

        TextView resetTitle = activity.findViewById(R.id.tv_title_reset);
        if (resetTitle != null) resetTitle.setTextColor(pal.danger());
    }

    private static void applyActionButtons(Activity activity, UiTheme.Palette pal) {
        styleButton(activity, R.id.btn_open_ime_settings,
                ThemeStyler.secondaryButtonDrawable(activity, pal, RADIUS_BUTTON_DP), pal.textPrimary());
        styleButton(activity, R.id.btn_pick_ime,
                ThemeStyler.primaryButtonDrawable(activity, pal, RADIUS_BUTTON_DP), pal.onAccent());
        styleButton(activity, R.id.btn_grant_notification,
                ThemeStyler.secondaryButtonDrawable(activity, pal, RADIUS_BUTTON_DP), pal.accentText());
    }

    private static void applyPresetChips(Activity activity, UiTheme.Spec spec, UiTheme.Palette pal) {
        UiTheme.Preset activePreset = spec.preset();
        Typeface normalFace = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        Typeface selectedFace = Typeface.create("sans-serif-medium", Typeface.BOLD);
        for (int i = 0; i < PRESETS.length; i++) {
            UiTheme.Preset preset = PRESETS[i];
            boolean selected = preset == activePreset;

            View chip = activity.findViewById(PRESET_CHIP_IDS[i]);
            if (chip != null) {
                chip.setSelected(selected);
                chip.setBackground(ThemeStyler.chipDrawable(activity, pal, selected, RADIUS_CHIP_DP));
            }
            View swatch = activity.findViewById(PRESET_SWATCH_IDS[i]);
            if (swatch != null) {
                int borderColor = selected ? pal.onAccent() : pal.borderStrong();
                swatch.setBackground(ThemeStyler.createSwatchDotDrawable(
                        activity, presetSwatchColor(preset, spec), borderColor, PRESET_SWATCH_DP));
            }
            TextView label = activity.findViewById(PRESET_LABEL_IDS[i]);
            if (label != null) {
                label.setTextColor(selected ? pal.onAccent() : pal.textSecondary());
                label.setTypeface(selected ? selectedFace : normalFace);
            }
        }
    }

    private static void applyCustomDots(Activity activity, UiTheme.Spec spec, UiTheme.Palette pal) {
        int borderColor = pal.borderStrong();
        setSwatchDot(activity, R.id.dot_custom_bg, spec.effectiveBg(), borderColor);
        setSwatchDot(activity, R.id.dot_custom_key, spec.effectiveKey(), borderColor);
        setSwatchDot(activity, R.id.dot_custom_accent, spec.effectiveAccent(), borderColor);
    }

    private static void applyInputControls(Activity activity, UiTheme.Palette pal) {
        Spinner toggleSpinner = activity.findViewById(R.id.spinner_toggle_key);
        if (toggleSpinner != null) {
            toggleSpinner.setBackground(ThemeStyler.inputDrawable(activity, pal, RADIUS_INPUT_DP));
            toggleSpinner.setPopupBackgroundDrawable(ThemeStyler.cardDrawable(activity, pal, RADIUS_INPUT_DP));
            View selectedView = toggleSpinner.getSelectedView();
            if (selectedView instanceof TextView) {
                ((TextView) selectedView).setTextColor(pal.textPrimary());
            }
        }
        View segBarSize = activity.findViewById(R.id.seg_bar_size);
        if (segBarSize != null) {
            segBarSize.setBackground(ThemeStyler.segmentContainerDrawable(activity, pal));
        }
        for (int switchId : SWITCH_IDS) {
            Switch sw = activity.findViewById(switchId);
            if (sw != null) ThemeStyler.styleSwitch(activity, sw, pal);
        }
    }

    private static void applyTestInput(Activity activity, UiTheme.Palette pal) {
        EditText testInput = activity.findViewById(R.id.et_test_input);
        if (testInput == null) return;
        testInput.setBackground(ThemeStyler.inputDrawable(activity, pal, RADIUS_INPUT_DP));
        testInput.setTextColor(pal.textPrimary());
        testInput.setHintTextColor(pal.textMuted());
    }

    private static void styleButton(Activity activity, int viewId, Drawable background, int textColor) {
        Button button = activity.findViewById(viewId);
        if (button == null) return;
        button.setBackground(background);
        button.setTextColor(textColor);
    }

    private static void setSwatchDot(Activity activity, int viewId, int fillColor, int borderColor) {
        View dot = activity.findViewById(viewId);
        if (dot != null) {
            dot.setBackground(ThemeStyler.createSwatchDotDrawable(activity, fillColor, borderColor, CUSTOM_DOT_DP));
        }
    }

    private static void setTextColors(Activity activity, int[] viewIds, int color) {
        for (int viewId : viewIds) {
            TextView tv = activity.findViewById(viewId);
            if (tv != null) tv.setTextColor(color);
        }
    }

    private static int presetSwatchColor(UiTheme.Preset preset, UiTheme.Spec spec) {
        switch (preset) {
            case MONOCHROME:
                return UiTheme.mix(preset.defaultKey(), preset.defaultAccent(), 0.30f);
            case OLED_BLACK:
            case LIGHT:
                return preset.defaultBg();
            case CUSTOM:
                return spec.customAccent();
            case FOREST:
            case AMBER:
            case SLATE:
            default:
                return preset.defaultAccent();
        }
    }
}
