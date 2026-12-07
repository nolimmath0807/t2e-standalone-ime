// T2eImeService의 사전 I/O, 설정 액티비티 실행, KeyEvent 변환, IME 윈도우 테마 및 음성 입력기 전환을 전담하는 헬퍼
package kr.t2e.koreanime;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetManager;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import kr.t2e.koreanime.dict.BuiltInDictionary;
import kr.t2e.koreanime.dict.ShortcutDictionary;
import kr.t2e.koreanime.dict.UserDictionary;
import kr.t2e.koreanime.input.FieldContext;
import kr.t2e.koreanime.input.KeyInput;
import kr.t2e.koreanime.settings.SettingsActivity;
import kr.t2e.koreanime.settings.UiTheme;

/** T2eImeService에서 사전 파일 입출력, 설정 실행, 키 변환, IME 윈도우 테마, 음성 입력기 전환 책임을 분리한 정적 헬퍼. */
public final class ImeServiceHelper {

    private static final String ASSET_DICT_KO = "dict_ko.txt";
    private static final String ASSET_DICT_EN = "dict_en.txt";
    private static final String VOICE_SUBTYPE_MODE = "voice";

    private ImeServiceHelper() {}

    /** assets의 내장 한국어·영문 사전 파일을 읽어 BuiltInDictionary에 적재한다. */
    public static void loadBuiltInDictionaries(Context context, BuiltInDictionary dict) {
        if (context == null || dict == null) return;
        AssetManager assets = context.getAssets();
        if (assets == null) return;
        try (InputStream in = assets.open(ASSET_DICT_KO)) {
            dict.loadKo(in);
        } catch (IOException ignored) { }
        try (InputStream in = assets.open(ASSET_DICT_EN)) {
            dict.loadEn(in);
        } catch (IOException ignored) { }
    }

    /** 앱 내부 저장소의 사용자 학습 사전과 단축어 파일을 다시 읽고, 파일이 없으면 사전을 비운다. */
    public static void reloadUserFiles(
            Context context, UserDictionary userDict, ShortcutDictionary shortcutDict) {
        if (context == null) return;
        File filesDir = context.getFilesDir();
        if (filesDir == null) return;
        if (userDict != null) {
            File userDictFile = new File(filesDir, SettingsActivity.USER_DICT_FILE);
            if (userDictFile.exists()) {
                try { userDict.loadFromFile(userDictFile); } catch (IOException ignored) { }
            } else {
                userDict.clear();
            }
        }
        if (shortcutDict != null) {
            File shortcutsFile = new File(filesDir, SettingsActivity.SHORTCUTS_FILE);
            if (shortcutsFile.exists()) {
                try { shortcutDict.loadFromFile(shortcutsFile); } catch (IOException ignored) { }
            } else {
                shortcutDict.clear();
            }
        }
    }

    /** 사용자 학습 사전이 비어 있고 기존 파일도 없으면 생략하며, 그 외에는 내부 저장소에 안전하게 저장한다. */
    public static void saveUserDictQuietly(Context context, UserDictionary userDict) {
        if (context == null || userDict == null) return;
        File filesDir = context.getFilesDir();
        if (filesDir == null) return;
        File userDictFile = new File(filesDir, SettingsActivity.USER_DICT_FILE);
        if (userDict.size() == 0 && !userDictFile.exists()) return;
        try { userDict.saveToFile(userDictFile); } catch (IOException ignored) { }
    }

    /** 설정 액티비티를 새 태스크로 실행하며 실행 불가 예외는 안전하게 무시한다. */
    public static void openSettingsActivity(Context context) {
        if (context == null) return;
        Intent intent = new Intent(context, SettingsActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { context.startActivity(intent); } catch (ActivityNotFoundException ignored) { }
    }

    /** Android KeyEvent를 순수 Java 입력 계층의 불변 KeyInput으로 변환한다. */
    public static KeyInput toKeyInput(KeyEvent event) {
        if (event == null) return null;
        return new KeyInput(
                event.getAction(), event.getKeyCode(), event.getScanCode(),
                event.getMetaState(), event.getRepeatCount(),
                event.getEventTime(), event.getDownTime(), event.getUnicodeChar());
    }

    /** EditorInfo가 null이 아니고 TYPE_NULL이 아닌 실제 텍스트 입력 필드인지 판별한다. */
    public static boolean hasRealTextEditor(EditorInfo info) {
        return info != null && info.inputType != InputType.TYPE_NULL;
    }

    /** EditorInfo가 null이 아니고 런처 등에 대기 상태로 붙는 익명 필터 입력란인지 판별한다. */
    public static boolean isPassiveFilterEditor(EditorInfo info) {
        return info != null && FieldContext.isPassiveFilterField(info.inputType, info.fieldId);
    }

    /** API 30 이상에서 동기 IPC 없이 EditorInfo의 초기 커서 앞 텍스트를 안전하게 가져온다. */
    public static String getInitialTextBeforeCursor(EditorInfo info, int length) {
        if (info == null || length <= 0) return "";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                CharSequence initial = info.getInitialTextBeforeCursor(length, 0);
                return initial != null ? initial.toString() : "";
            } catch (RuntimeException ignored) {
                return "";
            }
        }
        return "";
    }

    /** IME 윈도우 내비게이션 바 배경색과 라이트·다크 아이콘 외관을 팔레트에 맞춰 적용한다. */
    public static void applyImeWindowTheme(Window window, UiTheme.Palette palette) {
        if (window == null || palette == null) return;
        try {
            setNavigationBarColorCompat(window, palette.bgBar());
            boolean light = palette.isLightTheme();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowInsetsController controller = window.getInsetsController();
                if (controller != null) {
                    int appearance = light ? WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS : 0;
                    controller.setSystemBarsAppearance(
                            appearance, WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                }
            } else {
                View decor = window.getDecorView();
                if (decor != null) applyLegacyLightNavBar(decor, light);
            }
        } catch (RuntimeException ignored) { }
    }

    @SuppressWarnings("deprecation")
    private static void setNavigationBarColorCompat(Window window, int color) {
        window.setNavigationBarColor(color);
    }

    @SuppressWarnings("deprecation")
    private static void applyLegacyLightNavBar(View decor, boolean light) {
        int flags = decor.getSystemUiVisibility();
        int updated = light
                ? (flags | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR)
                : (flags & ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        decor.setSystemUiVisibility(updated);
    }

    /** 활성화된 입력기 목록에서 음성 서브타입을 찾아 전환하고 성공 여부를 반환한다. */
    public static boolean switchToEnabledVoiceIme(
            InputMethodService service, InputMethodManager imm) {
        if (service == null || imm == null) return false;
        List<InputMethodInfo> enabledMethods = imm.getEnabledInputMethodList();
        if (enabledMethods == null) return false;
        for (InputMethodInfo imi : enabledMethods) {
            if (imi == null || imi.getId() == null) continue;
            List<InputMethodSubtype> subtypes = imm.getEnabledInputMethodSubtypeList(imi, true);
            if (subtypes == null) continue;
            for (InputMethodSubtype subtype : subtypes) {
                if (subtype != null && VOICE_SUBTYPE_MODE.equalsIgnoreCase(subtype.getMode())
                        && switchToSubtype(service, imi.getId(), subtype)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean switchToSubtype(
            InputMethodService service, String imiId, InputMethodSubtype subtype) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                service.switchInputMethod(imiId, subtype);
            } else {
                service.switchInputMethod(imiId);
            }
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }
}
