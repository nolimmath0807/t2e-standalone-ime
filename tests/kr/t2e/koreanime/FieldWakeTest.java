// FieldContext.shouldWakeBarOnKey, isPassiveFilterField와 ImeConfig.themeSpec 옵션을 검증하는 단위 테스트
package kr.t2e.koreanime;

import kr.t2e.koreanime.input.FieldContext;
import kr.t2e.koreanime.input.T2eKeyMap;
import kr.t2e.koreanime.settings.ImeConfig;
import kr.t2e.koreanime.settings.UiTheme;

/**
 * 물리 키 입력 시 숨겨진 IME 바 기상 판정, 익명 필터 입력란 판별과 ImeConfig의 테마 명세 옵션을 검증한다.
 */
public final class FieldWakeTest {

    private static final int[] NON_WAKE_KEY_CODES = {
        FieldContext.KEYCODE_HOME,
        FieldContext.KEYCODE_BACK,
        FieldContext.KEYCODE_APP_SWITCH,
        FieldContext.KEYCODE_MENU,
        T2eKeyMap.KEYCODE_ESCAPE,
        T2eKeyMap.KEYCODE_ENTER,
        FieldContext.KEYCODE_NUMPAD_ENTER,
        T2eKeyMap.KEYCODE_TAB,
        FieldContext.KEYCODE_DPAD_UP,
        FieldContext.KEYCODE_DPAD_DOWN,
        FieldContext.KEYCODE_DPAD_LEFT,
        FieldContext.KEYCODE_DPAD_RIGHT,
        FieldContext.KEYCODE_DPAD_CENTER,
        FieldContext.KEYCODE_VOLUME_UP,
        FieldContext.KEYCODE_VOLUME_DOWN,
        FieldContext.KEYCODE_VOLUME_MUTE,
        FieldContext.KEYCODE_POWER,
        FieldContext.KEYCODE_CAMERA,
        FieldContext.KEYCODE_HEADSETHOOK
    };

    private static final String[] NON_WAKE_KEY_NAMES = {
        "HOME", "BACK", "APP_SWITCH", "MENU", "ESCAPE", "ENTER", "NUMPAD_ENTER", "TAB",
        "DPAD_UP", "DPAD_DOWN", "DPAD_LEFT", "DPAD_RIGHT", "DPAD_CENTER",
        "VOLUME_UP", "VOLUME_DOWN", "VOLUME_MUTE", "POWER", "CAMERA", "HEADSETHOOK"
    };

    private static final boolean[][] FLAG_COMBINATIONS = {
        { false, false },
        { true, false },
        { false, true },
        { true, true }
    };

    private FieldWakeTest() {
    }

    public static void main(String[] args) {
        TestAssert.requireAssertionsEnabled();
        TestAssert.resetCount();

        testNonWakeControlKeys();
        testWakeKeysWithoutPrintingOrRouter();
        testUnknownAndBoundaryKeyCodes();
        testIsPassiveFilterField();
        testImeConfigThemeSpec();

        TestAssert.printSummary("FieldWakeTest");
    }

    private static void testNonWakeControlKeys() {
        TestAssert.assertEquals("비-wake 제어 키 19종 개수", 19, NON_WAKE_KEY_CODES.length);
        TestAssert.assertEquals("비-wake 제어 키 이름 배열 일치",
                NON_WAKE_KEY_CODES.length, NON_WAKE_KEY_NAMES.length);

        for (int i = 0; i < NON_WAKE_KEY_CODES.length; i++) {
            int keyCode = NON_WAKE_KEY_CODES[i];
            String name = NON_WAKE_KEY_NAMES[i];
            for (boolean[] flags : FLAG_COMBINATIONS) {
                boolean printingKey = flags[0];
                boolean routerHandled = flags[1];
                String label = "비-wake 제어 키 " + name
                        + " (printing=" + printingKey + ", router=" + routerHandled + ")";
                TestAssert.assertFalse(label,
                        FieldContext.shouldWakeBarOnKey(keyCode, 0, printingKey, routerHandled));
            }
            // Fn/Sym 스캔코드가 함께 전달되어도 비-wake 제어 키 차단이 우선한다.
            TestAssert.assertFalse("비-wake 제어 키 " + name + " + Fn 스캔코드 차단",
                    FieldContext.shouldWakeBarOnKey(keyCode, T2eKeyMap.SCANCODE_FUNC3, true, true));
            TestAssert.assertFalse("비-wake 제어 키 " + name + " + Sym 스캔코드 차단",
                    FieldContext.shouldWakeBarOnKey(keyCode, T2eKeyMap.SCANCODE_AGUI_SYM, true, true));
        }
    }

    private static void testWakeKeysWithoutPrintingOrRouter() {
        int letterCount = 0;
        for (int code = T2eKeyMap.KEYCODE_A; code <= T2eKeyMap.KEYCODE_Z; code++) {
            char letter = (char) ('A' + (code - T2eKeyMap.KEYCODE_A));
            TestAssert.assertTrue("알파벳 " + letter + " 기상",
                    FieldContext.shouldWakeBarOnKey(code, 0, false, false));
            letterCount++;
        }
        TestAssert.assertEquals("알파벳 키 검증 개수", 26, letterCount);

        int digitCount = 0;
        for (int code = T2eKeyMap.KEYCODE_0; code <= T2eKeyMap.KEYCODE_9; code++) {
            int digit = code - T2eKeyMap.KEYCODE_0;
            TestAssert.assertTrue("숫자 " + digit + " 기상",
                    FieldContext.shouldWakeBarOnKey(code, 0, false, false));
            digitCount++;
        }
        TestAssert.assertEquals("숫자 키 검증 개수", 10, digitCount);

        int[] specialWakeCodes = {
            T2eKeyMap.KEYCODE_SPACE,
            T2eKeyMap.KEYCODE_DEL,
            FieldContext.KEYCODE_FORWARD_DEL,
            T2eKeyMap.KEYCODE_SHIFT_LEFT,
            T2eKeyMap.KEYCODE_SHIFT_RIGHT,
            T2eKeyMap.KEYCODE_ALT_LEFT,
            T2eKeyMap.KEYCODE_ALT_RIGHT
        };
        String[] specialWakeNames = {
            "SPACE", "DEL", "FORWARD_DEL", "SHIFT_LEFT", "SHIFT_RIGHT", "ALT_LEFT", "ALT_RIGHT"
        };
        for (int i = 0; i < specialWakeCodes.length; i++) {
            TestAssert.assertTrue(specialWakeNames[i] + " 키 기상",
                    FieldContext.shouldWakeBarOnKey(specialWakeCodes[i], 0, false, false));
        }

        TestAssert.assertEquals("Fn 스캔코드 상수 값", 251, T2eKeyMap.SCANCODE_FUNC3);
        TestAssert.assertEquals("Sym 스캔코드 상수 값", 253, T2eKeyMap.SCANCODE_AGUI_SYM);

        TestAssert.assertTrue("Fn 키코드(KEYCODE_FUNCTION) 기상",
                FieldContext.shouldWakeBarOnKey(T2eKeyMap.KEYCODE_FUNCTION, 0, false, false));
        TestAssert.assertTrue("Fn 스캔코드(251, keyCode=0) 기상",
                FieldContext.shouldWakeBarOnKey(0, 251, false, false));
        TestAssert.assertTrue("Fn 스캔코드(251, 미지 키코드) 기상",
                FieldContext.shouldWakeBarOnKey(999, 251, false, false));

        TestAssert.assertTrue("Sym 키코드(KEYCODE_SYM) 기상",
                FieldContext.shouldWakeBarOnKey(T2eKeyMap.KEYCODE_SYM, 0, false, false));
        TestAssert.assertTrue("Sym 스캔코드(253, keyCode=0) 기상",
                FieldContext.shouldWakeBarOnKey(0, 253, false, false));
        TestAssert.assertTrue("Sym 스캔코드(253, 미지 키코드) 기상",
                FieldContext.shouldWakeBarOnKey(999, 253, false, false));

        // 대표 기상 키는 플래그가 켜진 4조합 전체에서도 true를 유지한다.
        for (boolean[] flags : FLAG_COMBINATIONS) {
            TestAssert.assertTrue("KEYCODE_A 플래그 조합 유지",
                    FieldContext.shouldWakeBarOnKey(T2eKeyMap.KEYCODE_A, 0, flags[0], flags[1]));
            TestAssert.assertTrue("KEYCODE_SPACE 플래그 조합 유지",
                    FieldContext.shouldWakeBarOnKey(T2eKeyMap.KEYCODE_SPACE, 0, flags[0], flags[1]));
            TestAssert.assertTrue("KEYCODE_FUNCTION 플래그 조합 유지",
                    FieldContext.shouldWakeBarOnKey(T2eKeyMap.KEYCODE_FUNCTION, 0, flags[0], flags[1]));
        }
    }

    private static void testUnknownAndBoundaryKeyCodes() {
        assertFlagDependentWake("미지 키코드 999", 999);

        int[] boundaryCodes = {
            0,
            T2eKeyMap.KEYCODE_0 - 1,
            T2eKeyMap.KEYCODE_9 + 1,
            T2eKeyMap.KEYCODE_A - 1,
            T2eKeyMap.KEYCODE_Z + 1,
            T2eKeyMap.KEYCODE_CTRL_LEFT,
            T2eKeyMap.KEYCODE_CTRL_RIGHT,
            T2eKeyMap.KEYCODE_CAPS_LOCK
        };
        for (int code : boundaryCodes) {
            assertFlagDependentWake("경계 키코드 " + code, code);
        }
    }

    private static void assertFlagDependentWake(String label, int keyCode) {
        TestAssert.assertFalse(label + " (false, false)는 비기상",
                FieldContext.shouldWakeBarOnKey(keyCode, 0, false, false));
        TestAssert.assertTrue(label + " (true, false)는 기상",
                FieldContext.shouldWakeBarOnKey(keyCode, 0, true, false));
        TestAssert.assertTrue(label + " (false, true)는 기상",
                FieldContext.shouldWakeBarOnKey(keyCode, 0, false, true));
        TestAssert.assertTrue(label + " (true, true)는 기상",
                FieldContext.shouldWakeBarOnKey(keyCode, 0, true, true));
    }

    private static void testIsPassiveFilterField() {
        int niagaraHiddenFilter = FieldContext.TYPE_CLASS_TEXT
                | FieldContext.TYPE_TEXT_VARIATION_FILTER
                | 0x80000;
        TestAssert.assertEquals("Niagara 홈 필터 inputType 비트 조합", 0x800b1, niagaraHiddenFilter);
        TestAssert.assertTrue("Niagara 홈 숨겨진 필터 뷰(0x800b1, fieldId=-1)는 수동 필터 입력란",
                FieldContext.isPassiveFilterField(niagaraHiddenFilter, -1));

        int pureFilter = FieldContext.TYPE_CLASS_TEXT | FieldContext.TYPE_TEXT_VARIATION_FILTER;
        TestAssert.assertTrue("순수 TEXT|FILTER(fieldId=-1)는 수동 필터 입력란",
                FieldContext.isPassiveFilterField(pureFilter, -1));

        TestAssert.assertFalse("동일 0x800b1이라도 실제 XML ID(0x7f0a0331)가 있으면 제외",
                FieldContext.isPassiveFilterField(0x800b1, 0x7f0a0331));
        TestAssert.assertFalse("동일 0x800b1이라도 fieldId=0이면 제외",
                FieldContext.isPassiveFilterField(0x800b1, 0));

        TestAssert.assertFalse("일반 텍스트 0x4001(FLAG_CAP_SENTENCES, fieldId=-1)은 제외",
                FieldContext.isPassiveFilterField(0x4001, -1));
        TestAssert.assertFalse("TYPE_NULL(0, fieldId=-1)은 제외",
                FieldContext.isPassiveFilterField(0, -1));
        TestAssert.assertFalse("TYPE_CLASS_NUMBER|VARIATION_FILTER(fieldId=-1)은 제외",
                FieldContext.isPassiveFilterField(
                        FieldContext.TYPE_CLASS_NUMBER | FieldContext.TYPE_TEXT_VARIATION_FILTER, -1));
    }

    private static void testImeConfigThemeSpec() {
        UiTheme.Spec defaultSpec = UiTheme.Spec.defaults();
        ImeConfig defaults = ImeConfig.defaults();
        ImeConfig builtDefault = new ImeConfig.Builder().build();

        TestAssert.assertEquals("기본 ImeConfig.themeSpec()", defaultSpec, defaults.themeSpec());
        TestAssert.assertEquals("신규 Builder 기본 themeSpec()", defaultSpec, builtDefault.themeSpec());
        TestAssert.assertEquals("defaults와 신규 Builder equals", defaults, builtDefault);
        TestAssert.assertEquals("defaults와 신규 Builder hashCode", defaults.hashCode(), builtDefault.hashCode());
        TestAssert.assertTrue("defaults toString에 themeSpec 포함",
                defaults.toString().contains("themeSpec=" + defaultSpec));

        UiTheme.Spec custom = new UiTheme.Spec(UiTheme.Preset.CUSTOM, 0xFF102030, 0xFF203040, 0xFFAA5500);
        UiTheme.Spec customDiffAccent = new UiTheme.Spec(UiTheme.Preset.CUSTOM, 0xFF102030, 0xFF203040, 0xFFBB6600);
        UiTheme.Spec forest = defaultSpec.withPreset(UiTheme.Preset.FOREST);

        ImeConfig cfgCustom = defaults.toBuilder().themeSpec(custom).build();
        ImeConfig cfgCustomNew = new ImeConfig.Builder().themeSpec(custom).build();
        ImeConfig cfgDiffAccent = defaults.toBuilder().themeSpec(customDiffAccent).build();
        ImeConfig cfgForest = defaults.toBuilder().themeSpec(forest).build();

        TestAssert.assertEquals("toBuilder.themeSpec(custom) 반영", custom, cfgCustom.themeSpec());
        TestAssert.assertEquals("new Builder.themeSpec(custom) 반영", custom, cfgCustomNew.themeSpec());
        TestAssert.assertEquals("FOREST 프리셋 themeSpec 반영", forest, cfgForest.themeSpec());

        // Builder.themeSpec(null) 기본값 폴백 검증
        ImeConfig nullFromNew = new ImeConfig.Builder().themeSpec(null).build();
        ImeConfig nullFromCustom = cfgCustom.toBuilder().themeSpec(null).build();
        TestAssert.assertEquals("신규 Builder.themeSpec(null) 기본값 폴백", defaultSpec, nullFromNew.themeSpec());
        TestAssert.assertEquals("기존 설정에서 themeSpec(null) 기본값 폴백", defaultSpec, nullFromCustom.themeSpec());
        TestAssert.assertEquals("themeSpec(null) 폴백 시 defaults equals", defaults, nullFromCustom);
        TestAssert.assertEquals("themeSpec(null) 폴백 시 defaults hashCode",
                defaults.hashCode(), nullFromCustom.hashCode());

        // toBuilder() 호출 시 themeSpec 보존 검증
        ImeConfig copied = cfgCustom.toBuilder().build();
        ImeConfig otherOptionChanged = cfgCustom.toBuilder().showLangToast(false).build();
        TestAssert.assertEquals("toBuilder() 복사 시 themeSpec 보존", custom, copied.themeSpec());
        TestAssert.assertEquals("다른 옵션 변경 시 themeSpec 보존", custom, otherOptionChanged.themeSpec());

        // equals, hashCode, toString 반영 검증
        TestAssert.assertEquals("동일 themeSpec 설정 equals", cfgCustom, cfgCustomNew);
        TestAssert.assertEquals("동일 themeSpec 설정 hashCode", cfgCustom.hashCode(), cfgCustomNew.hashCode());
        TestAssert.assertEquals("toBuilder 복사본 equals", cfgCustom, copied);
        TestAssert.assertEquals("toBuilder 복사본 hashCode", cfgCustom.hashCode(), copied.hashCode());

        TestAssert.assertFalse("defaults와 custom themeSpec 불일치", defaults.equals(cfgCustom));
        TestAssert.assertFalse("defaults와 forest themeSpec 불일치", defaults.equals(cfgForest));
        TestAssert.assertFalse("서로 다른 프리셋 themeSpec 불일치", cfgCustom.equals(cfgForest));
        TestAssert.assertFalse("커스텀 색상 일부 차이 불일치", cfgCustom.equals(cfgDiffAccent));

        ImeConfig restored = cfgCustom.toBuilder().themeSpec(defaultSpec).build();
        TestAssert.assertEquals("기본 themeSpec 원복 equals", defaults, restored);
        TestAssert.assertEquals("기본 themeSpec 원복 hashCode", defaults.hashCode(), restored.hashCode());

        String customStr = cfgCustom.toString();
        TestAssert.assertTrue("custom toString에 themeSpec 문자열 포함",
                customStr.contains("themeSpec=" + custom));
        TestAssert.assertTrue("custom toString에 preset=CUSTOM 포함", customStr.contains("preset=CUSTOM"));
        TestAssert.assertTrue("custom toString에 customBg 포함", customStr.contains("customBg=#102030"));
        TestAssert.assertTrue("custom toString에 customKey 포함", customStr.contains("customKey=#203040"));
        TestAssert.assertTrue("custom toString에 customAccent 포함", customStr.contains("customAccent=#AA5500"));

        String forestStr = cfgForest.toString();
        TestAssert.assertTrue("forest toString에 themeSpec 문자열 포함",
                forestStr.contains("themeSpec=" + forest));
        TestAssert.assertTrue("forest toString에 preset=FOREST 포함", forestStr.contains("preset=FOREST"));
    }
}
