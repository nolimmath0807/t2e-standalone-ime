// FieldContext의 입력란 분류·기호·자동 영문 정책과 ImeConfig BarSize·옵션을 검증하는 단위 테스트
package kr.t2e.koreanime;

import java.util.Arrays;
import java.util.List;
import kr.t2e.koreanime.input.FieldContext;
import kr.t2e.koreanime.input.FieldContext.FieldKind;
import kr.t2e.koreanime.settings.ImeConfig;
import kr.t2e.koreanime.settings.ImeConfig.BarSize;
import kr.t2e.koreanime.settings.ImeConfig.ToggleKey;

public final class FieldContextTest {

    private static final int FLAG_TEXT_MULTI_LINE = 0x00020000;
    private static final int FLAG_TEXT_CAP_SENTENCES = 0x00004000;
    private static final int FLAG_TEXT_NO_SUGGESTIONS = 0x00080000;
    private static final int VARIATION_NUMBER_PASSWORD = 0x00000010;
    private static final int FLAG_NUMBER_DECIMAL = 0x00002000;

    private static final FieldKind[] ALL_KINDS = {
        FieldKind.GENERAL, FieldKind.EMAIL, FieldKind.URI,
        FieldKind.PASSWORD, FieldKind.NUMBER, FieldKind.PHONE, null
    };
    private static final String[] BAR_METRIC_NAMES = {
        "candidateRowHeightDp", "candidateButtonHeightDp", "candidateTextSp",
        "numberRowHeightDp", "numberButtonHeightDp", "numberTextSp",
        "mainBarHeightDp", "quickSymbolHeightDp", "quickSymbolTextSp",
        "numPadButtonHeightDp", "numPadDigitTextSp"
    };

    private FieldContextTest() {
    }

    public static void main(String[] args) {
        TestAssert.requireAssertionsEnabled();
        TestAssert.resetCount();

        testClassifyInputTypes();
        testQuickSymbolsAndLongPress();
        testNumberRowAndPadPolicies();
        testShouldShowBarMatrix();
        testShouldAutoEnglish();
        testBarSizePresets();
        testImeConfigNewOptions();
        testImeConfigV11Options();

        TestAssert.printSummary("FieldContextTest");
    }

    private static void testClassifyInputTypes() {
        int text = FieldContext.TYPE_CLASS_TEXT;
        int number = FieldContext.TYPE_CLASS_NUMBER;

        assertClassify("inputType 0은 GENERAL", FieldKind.GENERAL, 0);
        assertClassify("TYPE_CLASS_TEXT는 GENERAL", FieldKind.GENERAL, text);
        assertClassify("멀티라인 텍스트는 GENERAL", FieldKind.GENERAL, text | FLAG_TEXT_MULTI_LINE);
        assertClassify("멀티라인과 자동대문자 플래그 조합은 GENERAL", FieldKind.GENERAL,
                text | FLAG_TEXT_MULTI_LINE | FLAG_TEXT_CAP_SENTENCES);

        assertClassify("EMAIL_ADDRESS 변형은 EMAIL", FieldKind.EMAIL, text | FieldContext.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        assertClassify("WEB_EMAIL_ADDRESS 변형은 EMAIL", FieldKind.EMAIL, text | FieldContext.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS);
        assertClassify("URI 변형은 URI", FieldKind.URI, text | FieldContext.TYPE_TEXT_VARIATION_URI);

        assertClassify("PASSWORD 변형은 PASSWORD", FieldKind.PASSWORD, text | FieldContext.TYPE_TEXT_VARIATION_PASSWORD);
        assertClassify("VISIBLE_PASSWORD 변형은 PASSWORD", FieldKind.PASSWORD, text | FieldContext.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        assertClassify("WEB_PASSWORD 변형은 PASSWORD", FieldKind.PASSWORD, text | FieldContext.TYPE_TEXT_VARIATION_WEB_PASSWORD);
        assertClassify("PASSWORD와 자동완성 끔 플래그 조합은 PASSWORD", FieldKind.PASSWORD,
                text | FieldContext.TYPE_TEXT_VARIATION_PASSWORD | FLAG_TEXT_NO_SUGGESTIONS);
        assertClassify("WEB_PASSWORD와 멀티라인 플래그 조합은 PASSWORD", FieldKind.PASSWORD,
                text | FieldContext.TYPE_TEXT_VARIATION_WEB_PASSWORD | FLAG_TEXT_MULTI_LINE);

        assertClassify("TYPE_CLASS_NUMBER는 NUMBER", FieldKind.NUMBER, number);
        assertClassify("숫자 비밀번호 변형은 NUMBER", FieldKind.NUMBER, number | VARIATION_NUMBER_PASSWORD);
        assertClassify("소수점 플래그 조합은 NUMBER", FieldKind.NUMBER, number | FLAG_NUMBER_DECIMAL);
        assertClassify("TYPE_CLASS_PHONE은 PHONE", FieldKind.PHONE, FieldContext.TYPE_CLASS_PHONE);
    }

    private static void testQuickSymbolsAndLongPress() {
        List<String> defaultExpected = Arrays.asList(",", "'", "!", "?", ".");
        List<String> emailExpected = Arrays.asList(",", "-", "@", "#", ".");
        List<String> uriExpected = Arrays.asList(",", ":", "/", "?", ".");

        FieldKind[] defaultKinds = { FieldKind.GENERAL, FieldKind.PASSWORD, FieldKind.NUMBER, FieldKind.PHONE, null };
        for (FieldKind kind : defaultKinds) {
            List<String> actual = FieldContext.quickSymbols(kind);
            TestAssert.assertEquals("기본 빠른 기호 목록(" + kind + ")", defaultExpected, actual);
            assertUnmodifiable("기본 빠른 기호 불변성(" + kind + ")", actual);
        }

        List<String> emailSymbols = FieldContext.quickSymbols(FieldKind.EMAIL);
        TestAssert.assertEquals("EMAIL 빠른 기호 목록", emailExpected, emailSymbols);
        assertUnmodifiable("EMAIL 빠른 기호 불변성", emailSymbols);

        List<String> uriSymbols = FieldContext.quickSymbols(FieldKind.URI);
        TestAssert.assertEquals("URI 빠른 기호 목록", uriExpected, uriSymbols);
        assertUnmodifiable("URI 빠른 기호 불변성", uriSymbols);

        String[][] defaultPairs = { { ",", ";" }, { "'", "\"" }, { "!", "~" }, { "?", "…" }, { ".", ":" } };
        String[][] emailPairs = { { ",", ";" }, { "-", "_" }, { "@", "&" }, { "#", "$" }, { ".", ":" } };
        String[][] uriPairs = { { ",", ";" }, { ":", "=" }, { "/", "\\" }, { "?", "&" }, { ".", "-" } };

        for (FieldKind kind : defaultKinds) {
            assertLongPressMappings("기본 맥락(" + kind + ")", kind, defaultPairs);
        }
        assertLongPressMappings("EMAIL 맥락", FieldKind.EMAIL, emailPairs);
        assertLongPressMappings("URI 맥락", FieldKind.URI, uriPairs);

        for (FieldKind kind : ALL_KINDS) {
            TestAssert.assertNull("미매칭 문자 길게 누름(" + kind + ")", FieldContext.longPressSymbol(kind, "a"));
            TestAssert.assertNull("null 기본 기호 길게 누름(" + kind + ")", FieldContext.longPressSymbol(kind, null));
        }
    }

    private static void testNumberRowAndPadPolicies() {
        for (FieldKind kind : ALL_KINDS) {
            boolean expectAutoRow = (kind == FieldKind.PASSWORD);
            boolean expectAutoPad = (kind == FieldKind.NUMBER || kind == FieldKind.PHONE);

            TestAssert.assertEquals("자동 숫자 줄(" + kind + ")", expectAutoRow, FieldContext.shouldAutoShowNumberRow(kind));
            TestAssert.assertEquals("자동 숫자패드(" + kind + ")", expectAutoPad, FieldContext.shouldAutoShowNumberPad(kind));
            TestAssert.assertFalse("패드 열림+상시 ON 숫자 줄 숨김(" + kind + ")", FieldContext.shouldShowNumberRow(kind, true, true));
            TestAssert.assertFalse("패드 열림+상시 OFF 숫자 줄 숨김(" + kind + ")", FieldContext.shouldShowNumberRow(kind, false, true));
            TestAssert.assertTrue("패드 닫힘+상시 ON 숫자 줄 표시(" + kind + ")", FieldContext.shouldShowNumberRow(kind, true, false));
            TestAssert.assertEquals("패드 닫힘+상시 OFF는 PASSWORD만 표시(" + kind + ")",
                    expectAutoRow, FieldContext.shouldShowNumberRow(kind, false, false));
        }
    }

    private static void testShouldShowBarMatrix() {
        ImeConfig allOff = ImeConfig.defaults().toBuilder()
                .showCandidateBar(false).showNumberRow(false).showQuickSymbolRow(false).build();

        for (FieldKind kind : ALL_KINDS) {
            TestAssert.assertTrue("전체 OFF+패널 열림 바 표시(" + kind + ")", FieldContext.shouldShowBar(kind, allOff, true));
            boolean autoRequired = (kind == FieldKind.PASSWORD || kind == FieldKind.NUMBER || kind == FieldKind.PHONE);
            TestAssert.assertEquals("전체 OFF+패널 닫힘 바 정책(" + kind + ")",
                    autoRequired, FieldContext.shouldShowBar(kind, allOff, false));
        }

        ImeConfig onlyCandidate = allOff.toBuilder().showCandidateBar(true).build();
        ImeConfig onlyNumber = allOff.toBuilder().showNumberRow(true).build();
        ImeConfig onlyQuick = allOff.toBuilder().showQuickSymbolRow(true).build();

        TestAssert.assertTrue("GENERAL 후보 바만 ON", FieldContext.shouldShowBar(FieldKind.GENERAL, onlyCandidate, false));
        TestAssert.assertTrue("GENERAL 숫자 줄만 ON", FieldContext.shouldShowBar(FieldKind.GENERAL, onlyNumber, false));
        TestAssert.assertTrue("GENERAL 빠른 기호만 ON", FieldContext.shouldShowBar(FieldKind.GENERAL, onlyQuick, false));
        TestAssert.assertTrue("config null이면 GENERAL 바 표시", FieldContext.shouldShowBar(FieldKind.GENERAL, null, false));
        TestAssert.assertTrue("config와 kind null이어도 바 표시", FieldContext.shouldShowBar(null, null, false));
    }

    private static void testShouldAutoEnglish() {
        ImeConfig defaults = ImeConfig.defaults();
        ImeConfig disabled = defaults.toBuilder().autoEnglishOnEmailUrl(false).build();
        for (FieldKind kind : ALL_KINDS) {
            boolean expectDefault = (kind == FieldKind.EMAIL || kind == FieldKind.URI);
            TestAssert.assertEquals("기본 자동 영문(" + kind + ")", expectDefault, FieldContext.shouldAutoEnglish(kind, defaults));
            TestAssert.assertFalse("옵션 OFF 자동 영문(" + kind + ")", FieldContext.shouldAutoEnglish(kind, disabled));
            TestAssert.assertFalse("config null 자동 영문(" + kind + ")", FieldContext.shouldAutoEnglish(kind, null));
        }
    }

    private static void testBarSizePresets() {
        TestAssert.assertEquals("BarSize 프리셋 개수", 3, BarSize.values().length);
        assertBarSize(BarSize.COMPACT, 34, 28, 13f, 44, 38, 16f, 44, 36, 15f, 40, 17f);
        assertBarSize(BarSize.STANDARD, 40, 34, 14f, 52, 46, 18f, 50, 40, 17f, 46, 19f);
        assertBarSize(BarSize.LARGE, 44, 38, 15f, 58, 52, 20f, 56, 46, 19f, 52, 21f);

        float[] compact = barSizeMetrics(BarSize.COMPACT);
        float[] standard = barSizeMetrics(BarSize.STANDARD);
        float[] large = barSizeMetrics(BarSize.LARGE);
        for (int i = 0; i < compact.length; i++) {
            TestAssert.assertTrue("COMPACT<STANDARD " + BAR_METRIC_NAMES[i], compact[i] < standard[i]);
            TestAssert.assertTrue("STANDARD<LARGE " + BAR_METRIC_NAMES[i], standard[i] < large[i]);
        }
    }

    private static void testImeConfigNewOptions() {
        ImeConfig defaults = ImeConfig.defaults();
        TestAssert.assertTrue("기본 showNumberRow는 true", defaults.showNumberRow());
        TestAssert.assertTrue("기본 showQuickSymbolRow는 true", defaults.showQuickSymbolRow());

        ImeConfig bothOff = defaults.toBuilder().showNumberRow(false).showQuickSymbolRow(false).build();
        ImeConfig bothOffCopy = defaults.toBuilder().showNumberRow(false).showQuickSymbolRow(false).build();
        ImeConfig onlyNumberOff = defaults.toBuilder().showNumberRow(false).build();
        ImeConfig onlyQuickOff = defaults.toBuilder().showQuickSymbolRow(false).build();
        ImeConfig restored = bothOff.toBuilder().showNumberRow(true).showQuickSymbolRow(true).build();

        TestAssert.assertFalse("변경 후 showNumberRow는 false", bothOff.showNumberRow());
        TestAssert.assertFalse("변경 후 showQuickSymbolRow는 false", bothOff.showQuickSymbolRow());
        TestAssert.assertEquals("동일 설정 equals 일치", bothOff, bothOffCopy);
        TestAssert.assertEquals("동일 설정 hashCode 일치", bothOff.hashCode(), bothOffCopy.hashCode());
        TestAssert.assertEquals("원복 설정 defaults equals 일치", defaults, restored);
        TestAssert.assertEquals("원복 설정 defaults hashCode 일치", defaults.hashCode(), restored.hashCode());
        TestAssert.assertFalse("defaults와 bothOff 불일치", defaults.equals(bothOff));
        TestAssert.assertFalse("defaults와 onlyNumberOff 불일치", defaults.equals(onlyNumberOff));
        TestAssert.assertFalse("defaults와 onlyQuickOff 불일치", defaults.equals(onlyQuickOff));
        assertContainsAll("defaults", defaults.toString(), "showNumberRow=true", "showQuickSymbolRow=true");
        assertContainsAll("bothOff", bothOff.toString(), "showNumberRow=false", "showQuickSymbolRow=false");
    }

    private static void testImeConfigV11Options() {
        ImeConfig d = ImeConfig.defaults();
        TestAssert.assertEquals("기본 barSize는 STANDARD", BarSize.STANDARD, d.barSize());
        TestAssert.assertTrue("기본 autoEnglishOnEmailUrl은 true", d.autoEnglishOnEmailUrl());
        TestAssert.assertTrue("기본 showLangToast는 true", d.showLangToast());
        TestAssert.assertTrue("기본 hapticFeedback은 true", d.hapticFeedback());
        assertContainsAll("defaults v1.1", d.toString(),
                "barSize=STANDARD", "autoEnglishOnEmailUrl=true", "showLangToast=true", "hapticFeedback=true");

        ImeConfig custom = d.toBuilder()
                .toggleKey(ToggleKey.CTRL_SPACE).barSize(BarSize.LARGE)
                .autoEnglishOnEmailUrl(false).showLangToast(false).hapticFeedback(false).build();
        ImeConfig rebuilt = custom.toBuilder().build();
        TestAssert.assertEquals("변경 후 toggleKey는 CTRL_SPACE", ToggleKey.CTRL_SPACE, custom.toggleKey());
        TestAssert.assertEquals("변경 후 barSize는 LARGE", BarSize.LARGE, custom.barSize());
        TestAssert.assertFalse("변경 후 autoEnglishOnEmailUrl은 false", custom.autoEnglishOnEmailUrl());
        TestAssert.assertFalse("변경 후 showLangToast는 false", custom.showLangToast());
        TestAssert.assertFalse("변경 후 hapticFeedback은 false", custom.hapticFeedback());
        TestAssert.assertEquals("v1.1 toBuilder 복사 equals", custom, rebuilt);
        TestAssert.assertEquals("v1.1 toBuilder 복사 hashCode", custom.hashCode(), rebuilt.hashCode());
        TestAssert.assertFalse("defaults와 v1.1 custom 불일치", d.equals(custom));
        assertContainsAll("custom v1.1", custom.toString(),
                "toggleKey=CTRL_SPACE", "barSize=LARGE", "autoEnglishOnEmailUrl=false",
                "showLangToast=false", "hapticFeedback=false");

        ImeConfig largeOnly = d.toBuilder().barSize(BarSize.LARGE).build();
        ImeConfig barFallback = largeOnly.toBuilder().barSize(null).build();
        TestAssert.assertEquals("barSize(null)은 STANDARD 폴백", BarSize.STANDARD, barFallback.barSize());
        TestAssert.assertEquals("barSize(null) 원복 equals", d, barFallback);
        TestAssert.assertEquals("barSize(null) 원복 hashCode", d.hashCode(), barFallback.hashCode());
        assertContainsAll("barFallback", barFallback.toString(), "barSize=STANDARD");

        ImeConfig restored = custom.toBuilder()
                .toggleKey(ToggleKey.ALT_SPACE).barSize(null)
                .autoEnglishOnEmailUrl(true).showLangToast(true).hapticFeedback(true).build();
        TestAssert.assertEquals("v1.1 전체 원복 equals", d, restored);
        TestAssert.assertEquals("v1.1 전체 원복 hashCode", d.hashCode(), restored.hashCode());

        TestAssert.assertFalse("toggleKey 단독 변경 불일치", d.equals(d.toBuilder().toggleKey(ToggleKey.CTRL_SPACE).build()));
        TestAssert.assertFalse("barSize 단독 변경 불일치", d.equals(largeOnly));
        TestAssert.assertFalse("autoEnglish 단독 변경 불일치", d.equals(d.toBuilder().autoEnglishOnEmailUrl(false).build()));
        TestAssert.assertFalse("showLangToast 단독 변경 불일치", d.equals(d.toBuilder().showLangToast(false).build()));
        TestAssert.assertFalse("hapticFeedback 단독 변경 불일치", d.equals(d.toBuilder().hapticFeedback(false).build()));
    }

    private static void assertClassify(String label, FieldKind expected, int inputType) {
        TestAssert.assertEquals(label, expected, FieldContext.classify(inputType));
    }

    private static void assertLongPressMappings(String label, FieldKind kind, String[][] pairs) {
        for (String[] pair : pairs) {
            TestAssert.assertEquals(label + " 길게 누름(" + pair[0] + ")", pair[1], FieldContext.longPressSymbol(kind, pair[0]));
        }
    }

    private static float[] barSizeMetrics(BarSize s) {
        return new float[] {
            s.candidateRowHeightDp(), s.candidateButtonHeightDp(), s.candidateTextSp(),
            s.numberRowHeightDp(), s.numberButtonHeightDp(), s.numberTextSp(),
            s.mainBarHeightDp(), s.quickSymbolHeightDp(), s.quickSymbolTextSp(),
            s.numPadButtonHeightDp(), s.numPadDigitTextSp()
        };
    }

    private static void assertBarSize(BarSize size, float... expected) {
        float[] actual = barSizeMetrics(size);
        TestAssert.assertEquals(size.name() + " 치수 개수", expected.length, actual.length);
        for (int i = 0; i < expected.length; i++) {
            TestAssert.assertEquals("BarSize." + size.name() + " " + BAR_METRIC_NAMES[i], expected[i], actual[i]);
        }
    }

    private static void assertContainsAll(String label, String text, String... tokens) {
        for (String token : tokens) {
            TestAssert.assertTrue(label + " toString " + token, text.contains(token));
        }
    }

    private static void assertUnmodifiable(String label, List<String> list) {
        try {
            list.add("x");
            TestAssert.assertTrue(label + " add 시 예외 기대", false);
        } catch (UnsupportedOperationException expected) {
            TestAssert.assertTrue(label + " add 차단 확인", true);
        }
        try {
            list.set(0, "x");
            TestAssert.assertTrue(label + " set 시 예외 기대", false);
        } catch (UnsupportedOperationException expected) {
            TestAssert.assertTrue(label + " set 차단 확인", true);
        }
    }
}
