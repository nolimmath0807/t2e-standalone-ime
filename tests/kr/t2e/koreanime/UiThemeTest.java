// UiTheme의 7종 프리셋·Spec·Palette·WCAG 대비율·HEX 유틸리티를 검증하는 단위 테스트
package kr.t2e.koreanime;

import java.util.Locale;
import kr.t2e.koreanime.settings.UiTheme;
import kr.t2e.koreanime.settings.UiTheme.Palette;
import kr.t2e.koreanime.settings.UiTheme.Preset;
import kr.t2e.koreanime.settings.UiTheme.Spec;

public final class UiThemeTest {

    private static final int WHITE = 0xFFFFFFFF;
    private static final double EPS = 1e-9;

    private static final int[] EXTREME_COLORS = {
        0xFFFFFFFF, 0xFF000000, 0xFFFACC15, 0xFF22D3EE,
        0xFFFF0000, 0xFFD4D4D8, 0xFF808080, 0xFF00FF00
    };

    private UiThemeTest() {
    }

    public static void main(String[] args) {
        TestAssert.requireAssertionsEnabled();
        TestAssert.resetCount();

        testPresetsAndParsing();
        testSpecDefaultsNormalizationAndMutations();
        testAllPresetsAndExtremeCustomPalettes();
        testPaletteEqualityAndHashCode();
        testWcagLuminanceAndContrastRatio();
        testHexAndColorUtilities();

        TestAssert.printSummary("UiThemeTest");
    }

    private static void testPresetsAndParsing() {
        Preset[] presets = Preset.values();
        TestAssert.assertEquals("내장 프리셋은 정확히 7종", 7, presets.length);

        assertPreset(Preset.MONOCHROME, "모노크롬", 0xFF0E0E10, 0xFF1C1C1F, 0xFFEDEDED);
        assertPreset(Preset.OLED_BLACK, "퓨어 블랙", 0xFF000000, 0xFF141416, 0xFFE4E4E7);
        assertPreset(Preset.LIGHT, "라이트", 0xFFF4F4F5, 0xFFFFFFFF, 0xFF18181B);
        assertPreset(Preset.FOREST, "포레스트", 0xFF0E1411, 0xFF19231E, 0xFF3FA672);
        assertPreset(Preset.AMBER, "앰버", 0xFF13110E, 0xFF211D18, 0xFFE09F3E);
        assertPreset(Preset.SLATE, "슬레이트", 0xFF0F131A, 0xFF1B222E, 0xFF5B9BD5);
        assertPreset(Preset.CUSTOM, "직접 지정", 0xFF0E0E10, 0xFF1C1C1F, 0xFFEDEDED);

        for (Preset preset : presets) {
            TestAssert.assertEquals("프리셋 이름 대문자 파싱 " + preset, preset, Preset.parse(preset.name()));
            TestAssert.assertEquals("프리셋 이름 소문자 파싱 " + preset, preset,
                    Preset.parse(preset.name().toLowerCase(Locale.ROOT)));
        }
        TestAssert.assertEquals("혼합 대소문자 파싱", Preset.OLED_BLACK, Preset.parse("Oled_Black"));
        TestAssert.assertEquals("앞뒤 공백 포함 파싱", Preset.FOREST, Preset.parse(" \t forest \n "));
        TestAssert.assertEquals("앞뒤 공백 대문자 파싱", Preset.AMBER, Preset.parse("  AMBER  "));
        TestAssert.assertEquals("CUSTOM 공백 혼합 파싱", Preset.CUSTOM, Preset.parse(" CuStOm "));

        String[] invalidInputs = {null, "", "   ", "\t\n", "UNKNOWN", "DARK", "MONO", "OLED BLACK", "LIGHT!"};
        for (String raw : invalidInputs) {
            TestAssert.assertEquals("잘못된 프리셋 문자열 폴백 (" + raw + ")", Preset.MONOCHROME, Preset.parse(raw));
        }
    }

    private static void testSpecDefaultsNormalizationAndMutations() {
        Spec defaults = Spec.defaults();
        TestAssert.assertTrue("defaults는 싱글톤 인스턴스 재사용", defaults == Spec.defaults());
        TestAssert.assertEquals("defaults 프리셋", Preset.MONOCHROME, defaults.preset());
        TestAssert.assertEquals("defaults customBg", Preset.MONOCHROME.defaultBg(), defaults.customBg());
        TestAssert.assertEquals("defaults customKey", Preset.MONOCHROME.defaultKey(), defaults.customKey());
        TestAssert.assertEquals("defaults customAccent", Preset.MONOCHROME.defaultAccent(), defaults.customAccent());
        TestAssert.assertEquals("defaults effectiveBg", Preset.MONOCHROME.defaultBg(), defaults.effectiveBg());
        TestAssert.assertEquals("defaults effectiveKey", Preset.MONOCHROME.defaultKey(), defaults.effectiveKey());
        TestAssert.assertEquals("defaults effectiveAccent", Preset.MONOCHROME.defaultAccent(), defaults.effectiveAccent());

        Spec normalized = new Spec(null, 0x00112233, 0x80445566, 0x10778899);
        TestAssert.assertEquals("null 프리셋 생성자는 MONOCHROME 폴백", Preset.MONOCHROME, normalized.preset());
        TestAssert.assertEquals("customBg 알파 정규화", 0xFF112233, normalized.customBg());
        TestAssert.assertEquals("customKey 알파 정규화", 0xFF445566, normalized.customKey());
        TestAssert.assertEquals("customAccent 알파 정규화", 0xFF778899, normalized.customAccent());
        TestAssert.assertEquals("일반 프리셋 effectiveBg는 프리셋 기본값", Preset.MONOCHROME.defaultBg(), normalized.effectiveBg());
        TestAssert.assertEquals("일반 프리셋 effectiveKey는 프리셋 기본값", Preset.MONOCHROME.defaultKey(), normalized.effectiveKey());
        TestAssert.assertEquals("일반 프리셋 effectiveAccent는 프리셋 기본값", Preset.MONOCHROME.defaultAccent(), normalized.effectiveAccent());

        for (Preset preset : Preset.values()) {
            Spec spec = new Spec(preset, 0x00123456, 0x7F654321, 0x33ABCDEF);
            if (preset == Preset.CUSTOM) {
                TestAssert.assertEquals("CUSTOM effectiveBg는 customBg", 0xFF123456, spec.effectiveBg());
                TestAssert.assertEquals("CUSTOM effectiveKey는 customKey", 0xFF654321, spec.effectiveKey());
                TestAssert.assertEquals("CUSTOM effectiveAccent는 customAccent", 0xFFABCDEF, spec.effectiveAccent());
            } else {
                TestAssert.assertEquals("프리셋 effectiveBg " + preset, preset.defaultBg(), spec.effectiveBg());
                TestAssert.assertEquals("프리셋 effectiveKey " + preset, preset.defaultKey(), spec.effectiveKey());
                TestAssert.assertEquals("프리셋 effectiveAccent " + preset, preset.defaultAccent(), spec.effectiveAccent());
            }
        }

        Spec forest = normalized.withPreset(Preset.FOREST);
        TestAssert.assertEquals("withPreset 프리셋 변경", Preset.FOREST, forest.preset());
        TestAssert.assertEquals("withPreset customBg 보존", 0xFF112233, forest.customBg());
        TestAssert.assertEquals("withPreset customKey 보존", 0xFF445566, forest.customKey());
        TestAssert.assertEquals("withPreset customAccent 보존", 0xFF778899, forest.customAccent());
        TestAssert.assertTrue("동일 프리셋 withPreset은 동일 인스턴스 반환", forest == forest.withPreset(Preset.FOREST));
        TestAssert.assertEquals("withPreset(null)은 MONOCHROME 폴백", Preset.MONOCHROME, forest.withPreset(null).preset());
        TestAssert.assertTrue("MONOCHROME에서 withPreset(null)은 동일 인스턴스", normalized == normalized.withPreset(null));

        Spec custom = forest.withCustomColors(0x00102030, 0x44405060, 0x88708090);
        TestAssert.assertEquals("withCustomColors는 CUSTOM 전환", Preset.CUSTOM, custom.preset());
        TestAssert.assertEquals("withCustomColors effectiveBg 정규화", 0xFF102030, custom.effectiveBg());
        TestAssert.assertEquals("withCustomColors effectiveKey 정규화", 0xFF405060, custom.effectiveKey());
        TestAssert.assertEquals("withCustomColors effectiveAccent 정규화", 0xFF708090, custom.effectiveAccent());

        Spec customSame = new Spec(Preset.CUSTOM, 0xFF102030, 0xFF405060, 0xFF708090);
        TestAssert.assertTrue("Spec 반사성", custom.equals(custom));
        TestAssert.assertFalse("Spec null 비교", custom.equals(null));
        TestAssert.assertFalse("Spec 타 타입 비교", custom.equals("spec"));
        TestAssert.assertEquals("Spec 동등성", customSame, custom);
        TestAssert.assertEquals("Spec hashCode 일치", customSame.hashCode(), custom.hashCode());
        TestAssert.assertFalse("preset 상이", custom.equals(custom.withPreset(Preset.SLATE)));
        TestAssert.assertFalse("customBg 상이", custom.equals(new Spec(Preset.CUSTOM, 0xFF102031, 0xFF405060, 0xFF708090)));
        TestAssert.assertFalse("customKey 상이", custom.equals(new Spec(Preset.CUSTOM, 0xFF102030, 0xFF405061, 0xFF708090)));
        TestAssert.assertFalse("customAccent 상이", custom.equals(new Spec(Preset.CUSTOM, 0xFF102030, 0xFF405060, 0xFF708091)));
        TestAssert.assertEquals("Spec toString 형식",
                "Spec{preset=CUSTOM, customBg=#102030, customKey=#405060, customAccent=#708090}",
                custom.toString());
    }

    private static void testAllPresetsAndExtremeCustomPalettes() {
        TestAssert.assertEquals("resolve(null)은 defaults 팔레트", UiTheme.resolve(Spec.defaults()), UiTheme.resolve(null));
        TestAssert.assertEquals("resolve 오버로드 동등성",
                UiTheme.resolve(new Spec(Preset.SLATE, 0xFF000000, 0xFF111111, 0xFF222222)),
                UiTheme.resolve(Preset.SLATE, 0xFF000000, 0xFF111111, 0xFF222222));

        for (Preset preset : Preset.values()) {
            Palette palette = UiTheme.resolve(preset, preset.defaultBg(), preset.defaultKey(), preset.defaultAccent());
            assertPaletteInvariants("프리셋 " + preset, palette, preset.defaultBg(), preset.defaultKey(), preset.defaultAccent());
            TestAssert.assertEquals("프리셋 라이트 테마 판정 " + preset, preset == Preset.LIGHT, palette.isLightTheme());
        }

        for (int bg : EXTREME_COLORS) {
            boolean expectedLight = UiTheme.relativeLuminance(bg) > 0.35;
            int key = expectedLight ? 0xFFFFFFFF : 0xFF18181B;
            for (int accent : EXTREME_COLORS) {
                Palette palette = UiTheme.resolve(Preset.CUSTOM, bg, key, accent);
                String tag = "커스텀 bg=" + UiTheme.formatHex(bg) + " accent=" + UiTheme.formatHex(accent);
                assertPaletteInvariants(tag, palette, bg, key, accent);
                TestAssert.assertEquals("극단색 라이트 판정 " + tag, expectedLight, palette.isLightTheme());
            }
        }

        TestAssert.assertFalse("검정 배경은 다크 테마", UiTheme.fromColors(0xFF000000, 0xFF111111, 0xFFEDEDED).isLightTheme());
        TestAssert.assertFalse("중간 회색(#808080) 배경은 다크 테마", UiTheme.fromColors(0xFF808080, 0xFF222222, 0xFFFFFFFF).isLightTheme());
        TestAssert.assertFalse("빨강(#FF0000) 배경은 다크 테마", UiTheme.fromColors(0xFFFF0000, 0xFF222222, 0xFFFFFFFF).isLightTheme());
        TestAssert.assertFalse("임계값 직하(#9F9F9F) 배경은 다크 테마", UiTheme.fromColors(0xFF9F9F9F, 0xFF222222, 0xFFFFFFFF).isLightTheme());
        TestAssert.assertTrue("임계값 직상(#A0A0A0) 배경은 라이트 테마", UiTheme.fromColors(0xFFA0A0A0, 0xFFFFFFFF, 0xFF18181B).isLightTheme());
        TestAssert.assertTrue("흰색 배경은 라이트 테마", UiTheme.fromColors(0xFFFFFFFF, 0xFFF4F4F5, 0xFF18181B).isLightTheme());
        TestAssert.assertTrue("연회색(#D4D4D8) 배경은 라이트 테마", UiTheme.fromColors(0xFFD4D4D8, 0xFFFFFFFF, 0xFF18181B).isLightTheme());
        TestAssert.assertTrue("노랑(#FACC15) 배경은 라이트 테마", UiTheme.fromColors(0xFFFACC15, 0xFFFFFFFF, 0xFF000000).isLightTheme());
        TestAssert.assertTrue("초록(#00FF00) 배경은 라이트 테마", UiTheme.fromColors(0xFF00FF00, 0xFFFFFFFF, 0xFF000000).isLightTheme());

        Palette darkNeutral = UiTheme.fromColors(0xFF000000, 0xFF141416, 0xFFFFFFFF);
        Palette lightNeutral = UiTheme.fromColors(0xFFFFFFFF, 0xFFF4F4F5, 0xFFD4D4D8);
        Palette darkAccent = UiTheme.fromColors(0xFFFFFFFF, 0xFFF4F4F5, 0xFF000000);
        TestAssert.assertEquals("다크 무채색 잠금 배경 분기", 0xFF2C2C30, darkNeutral.modLockedBg());
        TestAssert.assertEquals("라이트 무채색 잠금 배경 분기", 0xFF18181B, lightNeutral.modLockedBg());
        TestAssert.assertEquals("고대비 어두운 강조색 잠금 배경 유지", 0xFF000000, darkAccent.modLockedBg());
    }

    private static void testPaletteEqualityAndHashCode() {
        Palette p1 = UiTheme.resolve(Spec.defaults());
        Palette p2 = UiTheme.fromColors(0x000E0E10, 0x7F1C1C1F, 0x11EDEDED);
        Palette diffBg = UiTheme.fromColors(0xFF000000, 0xFF1C1C1F, 0xFFEDEDED);
        Palette diffKey = UiTheme.fromColors(0xFF0E0E10, 0xFF2A2A2E, 0xFFEDEDED);
        Palette diffAccent = UiTheme.fromColors(0xFF0E0E10, 0xFF1C1C1F, 0xFF3FA672);
        Palette light = UiTheme.resolve(Preset.LIGHT, 0, 0, 0);

        TestAssert.assertTrue("Palette 반사성", p1.equals(p1));
        TestAssert.assertFalse("Palette null 비교", p1.equals(null));
        TestAssert.assertFalse("Palette 타 타입 비교", p1.equals("palette"));
        TestAssert.assertEquals("동일 색 Palette equals", p1, p2);
        TestAssert.assertEquals("동일 색 Palette hashCode", p1.hashCode(), p2.hashCode());
        TestAssert.assertFalse("bg 상이 시 Palette 불일치", p1.equals(diffBg));
        TestAssert.assertFalse("key 상이 시 Palette 불일치", p1.equals(diffKey));
        TestAssert.assertFalse("accent 상이 시 Palette 불일치", p1.equals(diffAccent));
        TestAssert.assertFalse("라이트와 다크 Palette 불일치", p1.equals(light));
    }

    private static void testWcagLuminanceAndContrastRatio() {
        assertApprox("검정 상대휘도는 0.0", 0.0, UiTheme.relativeLuminance(0xFF000000), EPS);
        assertApprox("흰색 상대휘도는 1.0", 1.0, UiTheme.relativeLuminance(0xFFFFFFFF), EPS);
        assertApprox("알파 무시 흰색 상대휘도", 1.0, UiTheme.relativeLuminance(0x00FFFFFF), EPS);
        assertApprox("알파 무시 검정 상대휘도", 0.0, UiTheme.relativeLuminance(0x55000000), EPS);
        assertApprox("순수 빨강 상대휘도", 0.2126, UiTheme.relativeLuminance(0xFFFF0000), EPS);
        assertApprox("순수 초록 상대휘도", 0.7152, UiTheme.relativeLuminance(0xFF00FF00), EPS);
        assertApprox("순수 파랑 상대휘도", 0.0722, UiTheme.relativeLuminance(0xFF0000FF), EPS);

        double expectedLinear = (10.0 / 255.0) / 12.92;
        double expectedGamma = Math.pow(((11.0 / 255.0) + 0.055) / 1.055, 2.4);
        double lum10 = UiTheme.relativeLuminance(0xFF0A0A0A);
        double lum11 = UiTheme.relativeLuminance(0xFF0B0B0B);
        assertApprox("WCAG 0.04045 이하 선형 구간(채널 10)", expectedLinear, lum10, EPS);
        assertApprox("WCAG 0.04045 초과 감마 구간(채널 11)", expectedGamma, lum11, EPS);
        TestAssert.assertTrue("상대휘도 단조 증가 검증",
                lum10 > 0.0 && lum11 > lum10 && UiTheme.relativeLuminance(0xFF808080) > lum11);

        assertApprox("흑백 대비율은 21.0", 21.0, UiTheme.contrastRatio(0xFF000000, 0xFFFFFFFF), EPS);
        assertApprox("백흑 대비율도 21.0", 21.0, UiTheme.contrastRatio(0xFFFFFFFF, 0xFF000000), EPS);
        for (int color : EXTREME_COLORS) {
            assertApprox("동일색 대비율은 1.0 " + UiTheme.formatHex(color), 1.0, UiTheme.contrastRatio(color, color), EPS);
        }
        assertApprox("알파만 다른 동일색 대비율 1.0", 1.0, UiTheme.contrastRatio(0x00123456, 0xFF123456), EPS);

        int[] samplePairs = {0xFF0E0E10, 0xFF3FA672, 0xFFE09F3E, 0xFF5B9BD5, 0xFF808080};
        for (int i = 0; i < samplePairs.length; i++) {
            for (int j = i + 1; j < samplePairs.length; j++) {
                double ab = UiTheme.contrastRatio(samplePairs[i], samplePairs[j]);
                double ba = UiTheme.contrastRatio(samplePairs[j], samplePairs[i]);
                assertApprox("대비율 대칭성", ab, ba, EPS);
                TestAssert.assertTrue("대비율 범위 [1.0, 21.0]", ab >= 1.0 && ab <= 21.0);
            }
        }
    }

    private static void testHexAndColorUtilities() {
        int fallback = 0x12345678;
        TestAssert.assertEquals("parseHex #RRGGBB", 0xFF1A2B3C, UiTheme.parseHex("#1A2B3C", fallback));
        TestAssert.assertEquals("parseHex RRGGBB", 0xFF1A2B3C, UiTheme.parseHex("1A2B3C", fallback));
        TestAssert.assertEquals("parseHex #RGB 확장", 0xFF00FF88, UiTheme.parseHex("#0F8", fallback));
        TestAssert.assertEquals("parseHex RGB 소문자 확장", 0xFFAABBCC, UiTheme.parseHex("aBc", fallback));
        TestAssert.assertEquals("parseHex 공백과 소문자", 0xFFFF00AA, UiTheme.parseHex(" \t #ff00aa \n ", fallback));
        TestAssert.assertEquals("parseHex 공백 3자리", 0xFF0099FF, UiTheme.parseHex("  09f  ", fallback));

        String[] validHexes = {"#000000", "FFFFFF", "#abc", "Def", " #12aB3c ", "\t0f8\n"};
        for (String valid : validHexes) {
            TestAssert.assertTrue("isValidHex 유효 (" + valid + ")", UiTheme.isValidHex(valid));
        }
        String[] invalidHexes = {
            null, "", "   ", "#", "#12", "#1234", "#12345", "#1234567",
            "#12345678", "#GGGGGG", "##112233", "#12 345", "12-456"
        };
        for (String invalid : invalidHexes) {
            TestAssert.assertFalse("isValidHex 무효 (" + invalid + ")", UiTheme.isValidHex(invalid));
            TestAssert.assertEquals("parseHex 무효 폴백 (" + invalid + ")", fallback, UiTheme.parseHex(invalid, fallback));
        }

        TestAssert.assertEquals("formatHex 검정", "#000000", UiTheme.formatHex(0xFF000000));
        TestAssert.assertEquals("formatHex 흰색", "#FFFFFF", UiTheme.formatHex(0xFFFFFFFF));
        TestAssert.assertEquals("formatHex 선행 0과 대문자", "#0A0B0C", UiTheme.formatHex(0xFF0A0B0C));
        TestAssert.assertEquals("formatHex 알파 마스킹", "#123456", UiTheme.formatHex(0x00123456));
        TestAssert.assertEquals("formatHex 반투명 마스킹", "#ABCDEF", UiTheme.formatHex(0x80ABCDEF));

        TestAssert.assertEquals("opaque 0 알파", 0xFF123456, UiTheme.opaque(0x00123456));
        TestAssert.assertEquals("opaque 반투명", 0xFFABCDEF, UiTheme.opaque(0x7FABCDEF));
        TestAssert.assertEquals("opaque 불투명 유지", 0xFF000000, UiTheme.opaque(0xFF000000));

        TestAssert.assertEquals("mix ratio 0.0", 0xFF102030, UiTheme.mix(0x00102030, 0xFF90A0B0, 0.0f));
        TestAssert.assertEquals("mix ratio 1.0", 0xFF90A0B0, UiTheme.mix(0xFF102030, 0x0090A0B0, 1.0f));
        TestAssert.assertEquals("mix ratio 0.5 흑백", 0xFF808080, UiTheme.mix(0xFF000000, 0xFFFFFFFF, 0.5f));
        TestAssert.assertEquals("mix ratio 0.5 채널별", 0xFF326419, UiTheme.mix(0xFF000000, 0xFF64C832, 0.5f));
        TestAssert.assertEquals("mix 음수 클램핑", 0xFF102030, UiTheme.mix(0x00102030, 0xFFFFFFFF, -0.5f));
        TestAssert.assertEquals("mix -Infinity 클램핑", 0xFF102030, UiTheme.mix(0x00102030, 0xFFFFFFFF, Float.NEGATIVE_INFINITY));
        TestAssert.assertEquals("mix 1 초과 클램핑", 0xFF90A0B0, UiTheme.mix(0xFF102030, 0x0090A0B0, 1.5f));
        TestAssert.assertEquals("mix +Infinity 클램핑", 0xFF90A0B0, UiTheme.mix(0xFF102030, 0x0090A0B0, Float.POSITIVE_INFINITY));
        TestAssert.assertEquals("mix NaN 폴백", 0xFF102030, UiTheme.mix(0x00102030, 0xFFFFFFFF, Float.NaN));
    }

    private static void assertPreset(Preset preset, String label, int bg, int key, int accent) {
        TestAssert.assertEquals("프리셋 라벨 " + preset, label, preset.label());
        TestAssert.assertEquals("프리셋 defaultBg " + preset, bg, preset.defaultBg());
        TestAssert.assertEquals("프리셋 defaultKey " + preset, key, preset.defaultKey());
        TestAssert.assertEquals("프리셋 defaultAccent " + preset, accent, preset.defaultAccent());
        TestAssert.assertEquals("프리셋 defaultBg 불투명 " + preset, 0xFF, preset.defaultBg() >>> 24);
        TestAssert.assertEquals("프리셋 defaultKey 불투명 " + preset, 0xFF, preset.defaultKey() >>> 24);
        TestAssert.assertEquals("프리셋 defaultAccent 불투명 " + preset, 0xFF, preset.defaultAccent() >>> 24);
    }

    private static void assertPaletteInvariants(String tag, Palette p, int bg, int key, int accent) {
        TestAssert.assertEquals("bgBar 일치 " + tag, UiTheme.opaque(bg), p.bgBar());
        TestAssert.assertEquals("bgKey 일치 " + tag, UiTheme.opaque(key), p.bgKey());
        TestAssert.assertEquals("accent 일치 " + tag, UiTheme.opaque(accent), p.accent());
        TestAssert.assertEquals("modLockedFg는 순수 흰색 " + tag, WHITE, p.modLockedFg());
        TestAssert.assertEquals("modLockedIcon은 순수 흰색 " + tag, WHITE, p.modLockedIcon());
        TestAssert.assertEquals("modActiveBorder는 accentText " + tag, p.accentText(), p.modActiveBorder());
        TestAssert.assertEquals("modActiveFg는 accentText " + tag, p.accentText(), p.modActiveFg());
        TestAssert.assertEquals("switchTrackOn은 accent " + tag, p.accent(), p.switchTrackOn());
        TestAssert.assertEquals("switchThumbOn은 onAccent " + tag, p.onAccent(), p.switchThumbOn());

        double lockContrast = UiTheme.contrastRatio(p.modLockedBg(), p.modLockedIcon());
        TestAssert.assertTrue("잠금 자물쇠 대비 >= 4.5 (" + tag + ", ratio=" + lockContrast + ")", lockContrast >= 4.5);

        double accentContrast = UiTheme.contrastRatio(p.accent(), p.onAccent());
        TestAssert.assertTrue("강조 위 텍스트 대비 >= 4.5 (" + tag + ", ratio=" + accentContrast + ")", accentContrast >= 4.5);
    }

    private static void assertApprox(String label, double expected, double actual, double eps) {
        boolean ok = !Double.isNaN(actual) && Math.abs(expected - actual) <= eps;
        TestAssert.assertTrue(label + " (기대값=" + expected + ", 실제값=" + actual + ")", ok);
    }
}
