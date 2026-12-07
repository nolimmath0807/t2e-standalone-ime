// 7종 테마 프리셋, 불변 Spec, WCAG 2.1 기반 Palette 파생 엔진 및 HEX 유틸리티를 제공한다.
package kr.t2e.koreanime.settings;

import java.util.Locale;
import java.util.Objects;

/** 한국어 IME 보조 바와 설정 화면의 플랫폼 독립 테마 색상 엔진. */
public final class UiTheme {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int BLACK = 0xFF000000;
    private static final int DARK_ON_ACCENT = 0xFF111113;

    private UiTheme() {}

    /** 내장 테마 프리셋 7종. */
    public enum Preset {
        MONOCHROME("모노크롬", 0xFF0E0E10, 0xFF1C1C1F, 0xFFEDEDED),
        OLED_BLACK("퓨어 블랙", 0xFF000000, 0xFF141416, 0xFFE4E4E7),
        LIGHT("라이트", 0xFFF4F4F5, 0xFFFFFFFF, 0xFF18181B),
        FOREST("포레스트", 0xFF0E1411, 0xFF19231E, 0xFF3FA672),
        AMBER("앰버", 0xFF13110E, 0xFF211D18, 0xFFE09F3E),
        SLATE("슬레이트", 0xFF0F131A, 0xFF1B222E, 0xFF5B9BD5),
        CUSTOM("직접 지정", 0xFF0E0E10, 0xFF1C1C1F, 0xFFEDEDED);

        private final String label;
        private final int defaultBg, defaultKey, defaultAccent;

        Preset(String label, int defaultBg, int defaultKey, int defaultAccent) {
            this.label = label;
            this.defaultBg = opaque(defaultBg);
            this.defaultKey = opaque(defaultKey);
            this.defaultAccent = opaque(defaultAccent);
        }

        public String label() { return label; }
        public int defaultBg() { return defaultBg; }
        public int defaultKey() { return defaultKey; }
        public int defaultAccent() { return defaultAccent; }

        /** 문자열에서 프리셋을 파싱하며 null 또는 미지원 값은 MONOCHROME으로 폴백한다. */
        public static Preset parse(String raw) {
            if (raw == null) return MONOCHROME;
            String normalized = raw.trim().toUpperCase(Locale.ROOT);
            if (normalized.isEmpty()) return MONOCHROME;
            try { return Preset.valueOf(normalized); }
            catch (IllegalArgumentException e) { return MONOCHROME; }
        }
    }

    /** 선택된 프리셋과 사용자 지정 3색을 보관하는 불변 테마 명세. */
    public static final class Spec {
        private static final Spec DEFAULTS = new Spec(Preset.MONOCHROME,
                Preset.MONOCHROME.defaultBg(), Preset.MONOCHROME.defaultKey(), Preset.MONOCHROME.defaultAccent());

        private final Preset preset;
        private final int customBg, customKey, customAccent;

        public Spec(Preset preset, int customBg, int customKey, int customAccent) {
            this.preset = preset == null ? Preset.MONOCHROME : preset;
            this.customBg = opaque(customBg);
            this.customKey = opaque(customKey);
            this.customAccent = opaque(customAccent);
        }

        public static Spec defaults() { return DEFAULTS; }
        public Preset preset() { return preset; }
        public int customBg() { return customBg; }
        public int customKey() { return customKey; }
        public int customAccent() { return customAccent; }
        public int effectiveBg() { return preset == Preset.CUSTOM ? customBg : preset.defaultBg(); }
        public int effectiveKey() { return preset == Preset.CUSTOM ? customKey : preset.defaultKey(); }
        public int effectiveAccent() { return preset == Preset.CUSTOM ? customAccent : preset.defaultAccent(); }

        public Spec withPreset(Preset next) {
            Preset target = next == null ? Preset.MONOCHROME : next;
            return target == preset ? this : new Spec(target, customBg, customKey, customAccent);
        }

        public Spec withCustomColors(int bg, int key, int accent) { return new Spec(Preset.CUSTOM, bg, key, accent); }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Spec)) return false;
            Spec s = (Spec) o;
            return preset == s.preset && customBg == s.customBg
                    && customKey == s.customKey && customAccent == s.customAccent;
        }

        @Override public int hashCode() { return Objects.hash(preset, customBg, customKey, customAccent); }
        @Override public String toString() {
            return "Spec{preset=" + preset + ", customBg=" + formatHex(customBg)
                    + ", customKey=" + formatHex(customKey) + ", customAccent=" + formatHex(customAccent) + "}";
        }
    }

    /** 3원색에서 WCAG 2.1 대비 기준으로 파생된 불변 UI 색상 팔레트. */
    public static final class Palette {
        private final int bgBar, bgPanel, bgSettings, bgCard, bgKey, bgKeyPressed, bgInput;
        private final int borderSubtle, borderStrong, divider;
        private final int textPrimary, textSecondary, textMuted;
        private final int accent, accentPressed, onAccent, accentText;
        private final int modActiveBg, modLockedBg, modLockedBorder;
        private final int switchTrackOff, switchThumbOff;
        private final int statusActive, statusStandby, danger;
        private final boolean lightTheme;

        private Palette(int bgColor, int keyColor, int accentColor) {
            int bg = opaque(bgColor), key = opaque(keyColor), acc = opaque(accentColor);
            this.lightTheme = relativeLuminance(bg) > 0.35;
            this.bgBar = bg;
            this.bgSettings = lightTheme ? bg : mix(bg, BLACK, 0.25f);
            this.bgCard = lightTheme ? WHITE : mix(bgSettings, WHITE, 0.055f);
            this.bgPanel = lightTheme ? mix(bg, BLACK, 0.03f) : mix(bg, WHITE, 0.025f);
            this.bgKey = key;
            this.bgKeyPressed = lightTheme ? mix(key, BLACK, 0.08f) : mix(key, WHITE, 0.12f);
            this.bgInput = lightTheme ? mix(bgCard, BLACK, 0.04f) : mix(bgCard, WHITE, 0.05f);
            this.textPrimary = lightTheme ? 0xFF171717 : 0xFFEDEDED;
            this.textSecondary = lightTheme ? 0xFF52525B : 0xFFA1A1A6;
            this.textMuted = lightTheme ? 0xFF71717A : 0xFF787880;
            this.borderSubtle = mix(key, textPrimary, 0.10f);
            this.borderStrong = mix(key, textPrimary, 0.22f);
            this.divider = mix(bg, textPrimary, 0.08f);
            this.accent = acc;
            this.accentPressed = relativeLuminance(acc) < 0.08 ? mix(acc, WHITE, 0.16f) : mix(acc, BLACK, 0.14f);
            this.onAccent = contrastRatio(acc, WHITE) >= contrastRatio(acc, DARK_ON_ACCENT) ? WHITE : DARK_ON_ACCENT;
            this.accentText = deriveAccentText(acc, key, bg, textPrimary);
            this.modActiveBg = mix(key, acc, 0.14f);
            if (contrastRatio(acc, WHITE) >= 4.5) {
                this.modLockedBg = acc;
                this.modLockedBorder = mix(acc, WHITE, 0.18f);
            } else if (saturation(acc) >= 0.18) {
                this.modLockedBg = darkenForWhiteContrast(acc, 4.8);
                this.modLockedBorder = acc;
            } else {
                this.modLockedBg = lightTheme ? 0xFF18181B : 0xFF2C2C30;
                this.modLockedBorder = acc;
            }
            this.switchTrackOff = lightTheme ? 0xFFD4D4D8 : 0xFF2C2C30;
            this.switchThumbOff = lightTheme ? WHITE : 0xFFA1A1A6;
            this.statusActive = lightTheme ? 0xFF16A34A : 0xFF4CC38A;
            this.statusStandby = lightTheme ? 0xFFD97706 : 0xFFE5A93C;
            this.danger = lightTheme ? 0xFFDC2626 : 0xFFE5484D;
        }

        public int bgBar() { return bgBar; }
        public int bgPanel() { return bgPanel; }
        public int bgSettings() { return bgSettings; }
        public int bgCard() { return bgCard; }
        public int bgKey() { return bgKey; }
        public int bgKeyPressed() { return bgKeyPressed; }
        public int bgInput() { return bgInput; }
        public int borderSubtle() { return borderSubtle; }
        public int borderStrong() { return borderStrong; }
        public int divider() { return divider; }
        public int textPrimary() { return textPrimary; }
        public int textSecondary() { return textSecondary; }
        public int textMuted() { return textMuted; }
        public int accent() { return accent; }
        public int accentPressed() { return accentPressed; }
        public int onAccent() { return onAccent; }
        public int accentText() { return accentText; }
        public int modActiveBg() { return modActiveBg; }
        public int modActiveBorder() { return accentText; }
        public int modActiveFg() { return accentText; }
        public int modLockedBg() { return modLockedBg; }
        public int modLockedBorder() { return modLockedBorder; }
        public int modLockedFg() { return WHITE; }
        public int modLockedIcon() { return WHITE; }
        public int switchTrackOn() { return accent; }
        public int switchTrackOff() { return switchTrackOff; }
        public int switchThumbOn() { return onAccent; }
        public int switchThumbOff() { return switchThumbOff; }
        public int statusActive() { return statusActive; }
        public int statusStandby() { return statusStandby; }
        public int danger() { return danger; }
        public boolean isLightTheme() { return lightTheme; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Palette)) return false;
            Palette p = (Palette) o;
            return lightTheme == p.lightTheme && bgBar == p.bgBar && bgPanel == p.bgPanel
                    && bgSettings == p.bgSettings && bgCard == p.bgCard && bgKey == p.bgKey
                    && bgKeyPressed == p.bgKeyPressed && bgInput == p.bgInput
                    && borderSubtle == p.borderSubtle && borderStrong == p.borderStrong && divider == p.divider
                    && textPrimary == p.textPrimary && textSecondary == p.textSecondary && textMuted == p.textMuted
                    && accent == p.accent && accentPressed == p.accentPressed && onAccent == p.onAccent
                    && accentText == p.accentText && modActiveBg == p.modActiveBg && modLockedBg == p.modLockedBg
                    && modLockedBorder == p.modLockedBorder && switchTrackOff == p.switchTrackOff
                    && switchThumbOff == p.switchThumbOff && statusActive == p.statusActive
                    && statusStandby == p.statusStandby && danger == p.danger;
        }

        @Override
        public int hashCode() {
            return Objects.hash(bgBar, bgPanel, bgSettings, bgCard, bgKey, bgKeyPressed, bgInput,
                    borderSubtle, borderStrong, divider, textPrimary, textSecondary, textMuted,
                    accent, accentPressed, onAccent, accentText, modActiveBg, modLockedBg, modLockedBorder,
                    switchTrackOff, switchThumbOff, statusActive, statusStandby, danger, lightTheme);
        }
    }

    public static Palette resolve(Spec spec) {
        Spec s = spec == null ? Spec.defaults() : spec;
        return fromColors(s.effectiveBg(), s.effectiveKey(), s.effectiveAccent());
    }
    public static Palette resolve(Preset preset, int customBg, int customKey, int customAccent) {
        return resolve(new Spec(preset, customBg, customKey, customAccent));
    }
    public static Palette fromColors(int bg, int key, int accent) { return new Palette(bg, key, accent); }

    /** #RGB 또는 #RRGGBB 문자열을 불투명 ARGB로 파싱하며 실패 시 fallback을 반환한다. */
    public static int parseHex(String raw, int fallback) {
        int rgb = parseRgbOrNegative(raw);
        return rgb < 0 ? fallback : (0xFF000000 | rgb);
    }
    public static boolean isValidHex(String raw) { return parseRgbOrNegative(raw) >= 0; }
    public static String formatHex(int argb) { return String.format(Locale.ROOT, "#%06X", argb & 0x00FFFFFF); }
    public static int opaque(int argb) { return 0xFF000000 | argb; }

    /** WCAG 2.1 sRGB 선형화(임계값 0.04045) 기준 상대휘도를 계산한다. */
    public static double relativeLuminance(int argb) {
        return 0.2126 * linearizeChannel((argb >> 16) & 0xFF)
                + 0.7152 * linearizeChannel((argb >> 8) & 0xFF)
                + 0.0722 * linearizeChannel(argb & 0xFF);
    }

    /** 두 색상의 WCAG 2.1 대비율(1.0~21.0)을 반환한다. */
    public static double contrastRatio(int a, int b) {
        double la = relativeLuminance(a), lb = relativeLuminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** base와 target을 ratio(0.0~1.0) 비율로 선형 혼합해 불투명 ARGB를 반환한다. */
    public static int mix(int base, int target, float ratio) {
        float t = Float.isNaN(ratio) ? 0.0f : Math.max(0.0f, Math.min(1.0f, ratio));
        int br = (base >> 16) & 0xFF, bg = (base >> 8) & 0xFF, bb = base & 0xFF;
        int tr = (target >> 16) & 0xFF, tg = (target >> 8) & 0xFF, tb = target & 0xFF;
        return 0xFF000000 | (clampByte(Math.round(br + (tr - br) * t)) << 16)
                | (clampByte(Math.round(bg + (tg - bg) * t)) << 8)
                | clampByte(Math.round(bb + (tb - bb) * t));
    }

    private static int deriveAccentText(int accent, int bgKey, int bgBar, int textPrimary) {
        if (contrastRatio(accent, bgKey) >= 4.2 && contrastRatio(accent, bgBar) >= 4.2) return accent;
        for (int step = 1; step <= 20; step++) {
            int cand = mix(accent, textPrimary, step / 20.0f);
            if (contrastRatio(cand, bgKey) >= 4.5 && contrastRatio(cand, bgBar) >= 4.5) return cand;
        }
        return textPrimary;
    }

    private static int darkenForWhiteContrast(int accent, double minContrast) {
        for (int step = 1; step <= 40; step++) {
            int cand = mix(accent, BLACK, step / 40.0f);
            if (contrastRatio(cand, WHITE) >= minContrast) return cand;
        }
        return BLACK;
    }

    private static double saturation(int argb) {
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        return max == 0 ? 0.0 : (max - min) / (double) max;
    }

    private static double linearizeChannel(int channel) {
        double srgb = channel / 255.0;
        return srgb <= 0.04045 ? (srgb / 12.92) : Math.pow((srgb + 0.055) / 1.055, 2.4);
    }

    private static int parseRgbOrNegative(String raw) {
        if (raw == null) return -1;
        String s = raw.trim();
        if (s.startsWith("#")) s = s.substring(1);
        int len = s.length();
        if (len != 3 && len != 6) return -1;
        int rgb = 0;
        for (int i = 0; i < len; i++) {
            int n = hexNibble(s.charAt(i));
            if (n < 0) return -1;
            rgb = len == 3 ? ((rgb << 8) | (n << 4) | n) : ((rgb << 4) | n);
        }
        return rgb;
    }

    private static int hexNibble(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        return (c >= 'A' && c <= 'F') ? c - 'A' + 10 : -1;
    }

    private static int clampByte(int v) { return v < 0 ? 0 : Math.min(255, v); }
}
