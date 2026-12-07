// 사용자 단축어 목록을 조회·추가·수정·삭제하는 설정 다이얼로그
package kr.t2e.koreanime.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import kr.t2e.koreanime.dict.ShortcutDictionary;
import kr.t2e.koreanime.ui.ThemeStyler;

/**
 * 설정 화면에서 사용자 단축어를 조회, 추가, 수정, 삭제하는 다이얼로그 유틸리티.
 */
public final class ShortcutManageDialog {

    private static final String TITLE_MANAGE = "사용자 단축어 관리";
    private static final String TITLE_ADD = "단축어 추가";
    private static final String TITLE_EDIT = "단축어 편집";
    private static final String MSG_EMPTY = "등록된 단축어가 없습니다.";
    private static final String MSG_EMPTY_INPUT = "트리거와 확장 문구를 모두 입력해 주세요.";
    private static final String MSG_INVALID_INPUT =
            "탭이나 줄바꿈 없이 트리거 32자, 확장 문구 500자 이하로 입력해 주세요.";
    private static final String MSG_SAVED = "단축어를 저장했습니다.";
    private static final String MSG_DELETED = "단축어를 삭제했습니다.";
    private static final String MSG_SAVE_FAILED = "단축어 저장에 실패했습니다.";
    private static final String BTN_ADD = "추가";
    private static final String BTN_SAVE = "저장";
    private static final String BTN_DELETE = "삭제";
    private static final String BTN_CLOSE = "닫기";
    private static final String BTN_CANCEL = "취소";
    private static final String LABEL_TRIGGER = "트리거";
    private static final String LABEL_EXPANSION = "확장 문구";
    private static final String HINT_TRIGGER = "예, ㅇㅎ 또는 주소";
    private static final String HINT_EXPANSION = "확장할 문구를 입력하세요.";
    private static final String ARROW = " \u2192 ";
    private static final float LABEL_TEXT_SP = 12f;
    private static final float INPUT_TEXT_SP = 14f;

    private ShortcutManageDialog() {
    }

    /**
     * 기본 테마 팔레트로 현재 등록된 단축어 목록 다이얼로그를 표시한다.
     *
     * @param context 다이얼로그를 띄울 액티비티 컨텍스트
     * @param dict 관리할 단축어 사전
     * @param saveFile 변경 내용을 저장할 파일 (null이면 파일 저장 생략)
     * @param onChanged 단축어 변경 및 저장 완료 후 실행할 콜백 (null 허용)
     */
    public static void show(
            Context context, ShortcutDictionary dict, File saveFile, Runnable onChanged) {
        show(context, dict, saveFile, UiTheme.resolve(UiTheme.Spec.defaults()), onChanged);
    }

    /**
     * 지정 테마 팔레트를 적용해 현재 등록된 단축어 목록 다이얼로그를 표시한다.
     *
     * @param context 다이얼로그를 띄울 액티비티 컨텍스트
     * @param dict 관리할 단축어 사전
     * @param saveFile 변경 내용을 저장할 파일 (null이면 파일 저장 생략)
     * @param palette 다이얼로그와 입력란에 적용할 테마 팔레트 (null이면 기본 팔레트 사용)
     * @param onChanged 단축어 변경 및 저장 완료 후 실행할 콜백 (null 허용)
     */
    public static void show(
            Context context, ShortcutDictionary dict, File saveFile,
            UiTheme.Palette palette, Runnable onChanged) {
        if (context == null || dict == null) {
            return;
        }
        UiTheme.Palette resolved = palette != null
                ? palette : UiTheme.resolve(UiTheme.Spec.defaults());
        Map<String, String> entries = dict.all();
        AlertDialog.Builder builder = new AlertDialog.Builder(
                context, ThemeStyler.dialogThemeRes(resolved));
        builder.setTitle(TITLE_MANAGE);

        if (entries.isEmpty()) {
            builder.setMessage(MSG_EMPTY);
        } else {
            final String[] triggers = new String[entries.size()];
            final String[] expansions = new String[entries.size()];
            final String[] labels = new String[entries.size()];
            int index = 0;
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                triggers[index] = entry.getKey();
                expansions[index] = entry.getValue();
                labels[index] = entry.getKey() + ARROW + entry.getValue();
                index++;
            }
            builder.setItems(labels, (dialog, which) -> showEditorDialog(
                    context, dict, saveFile, resolved, onChanged,
                    triggers[which], expansions[which]));
        }

        builder.setPositiveButton(BTN_ADD, (dialog, which) ->
                showEditorDialog(context, dict, saveFile, resolved, onChanged, null, null));
        builder.setNegativeButton(BTN_CLOSE, null);
        builder.show();
    }

    private static void showEditorDialog(
            Context context, ShortcutDictionary dict, File saveFile,
            UiTheme.Palette palette, Runnable onChanged,
            String existingTrigger, String existingExpansion) {
        boolean isEdit = existingTrigger != null;
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        int padH = dp(context, 20);
        int padV = dp(context, 12);
        container.setPadding(padH, padV, padH, padV);

        EditText triggerInput = createSingleLineInput(
                context, palette, HINT_TRIGGER, ShortcutDictionary.MAX_TRIGGER_LENGTH);
        EditText expansionInput = createSingleLineInput(
                context, palette, HINT_EXPANSION, ShortcutDictionary.MAX_EXPANSION_LENGTH);
        if (isEdit) {
            triggerInput.setText(existingTrigger);
            triggerInput.setSelection(readText(triggerInput).length());
            if (existingExpansion != null) {
                expansionInput.setText(existingExpansion);
                expansionInput.setSelection(readText(expansionInput).length());
            }
        }

        container.addView(createFieldLabel(context, palette, LABEL_TRIGGER, 0));
        container.addView(triggerInput);
        container.addView(createFieldLabel(context, palette, LABEL_EXPANSION, dp(context, 12)));
        container.addView(expansionInput);

        AlertDialog.Builder builder = new AlertDialog.Builder(
                context, ThemeStyler.dialogThemeRes(palette))
                .setTitle(isEdit ? TITLE_EDIT : TITLE_ADD)
                .setView(container)
                .setPositiveButton(BTN_SAVE, null)
                .setNegativeButton(BTN_CANCEL,
                        (d, which) -> show(context, dict, saveFile, palette, onChanged));
        if (isEdit) {
            builder.setNeutralButton(BTN_DELETE, (d, which) ->
                    handleDelete(context, dict, saveFile, palette, onChanged, existingTrigger));
        }

        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> {
            Button saveButton = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
            if (saveButton != null) {
                saveButton.setOnClickListener(v -> handleEditorSubmit(
                        context, dict, saveFile, palette, onChanged,
                        dialog, triggerInput, expansionInput, existingTrigger));
            }
        });
        dialog.show();
    }

    private static void handleEditorSubmit(
            Context context, ShortcutDictionary dict, File saveFile,
            UiTheme.Palette palette, Runnable onChanged, AlertDialog dialog,
            EditText triggerInput, EditText expansionInput, String existingTrigger) {
        String rawTrigger = readText(triggerInput);
        String rawExpansion = readText(expansionInput);
        String newTrigger = rawTrigger.trim();
        if (newTrigger.isEmpty() || rawExpansion.trim().isEmpty()) {
            showToast(context, MSG_EMPTY_INPUT);
            return;
        }

        Map<String, String> snapshot = dict.all();
        if (!dict.put(rawTrigger, rawExpansion)) {
            showToast(context, MSG_INVALID_INPUT);
            return;
        }
        String oldTrigger = existingTrigger != null ? existingTrigger.trim() : null;
        if (oldTrigger != null && !oldTrigger.equals(newTrigger)) {
            dict.remove(oldTrigger);
        }
        if (!saveSafely(context, dict, saveFile)) {
            restoreSnapshot(dict, snapshot);
            return;
        }

        dialog.dismiss();
        notifyChanged(onChanged);
        showToast(context, MSG_SAVED);
        show(context, dict, saveFile, palette, onChanged);
    }

    private static void handleDelete(
            Context context, ShortcutDictionary dict, File saveFile,
            UiTheme.Palette palette, Runnable onChanged, String trigger) {
        Map<String, String> snapshot = dict.all();
        if (!dict.remove(trigger)) {
            show(context, dict, saveFile, palette, onChanged);
            return;
        }
        if (!saveSafely(context, dict, saveFile)) {
            restoreSnapshot(dict, snapshot);
            show(context, dict, saveFile, palette, onChanged);
            return;
        }
        notifyChanged(onChanged);
        showToast(context, MSG_DELETED);
        show(context, dict, saveFile, palette, onChanged);
    }

    private static TextView createFieldLabel(
            Context context, UiTheme.Palette palette, String text, int topMarginPx) {
        TextView label = new TextView(context);
        label.setText(text);
        label.setTextColor(palette.textSecondary());
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, LABEL_TEXT_SP);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = topMarginPx;
        params.bottomMargin = dp(context, 4);
        label.setLayoutParams(params);
        return label;
    }

    private static EditText createSingleLineInput(
            Context context, UiTheme.Palette palette, String hint, int maxLength) {
        EditText editText = new EditText(context);
        editText.setHint(hint);
        editText.setSingleLine(true);
        editText.setInputType(InputType.TYPE_CLASS_TEXT);
        editText.setFilters(new InputFilter[] { new InputFilter.LengthFilter(maxLength) });
        editText.setBackground(ThemeStyler.inputDrawable(context, palette, 8));
        editText.setTextColor(palette.textPrimary());
        editText.setHintTextColor(palette.textMuted());
        editText.setTextSize(TypedValue.COMPLEX_UNIT_SP, INPUT_TEXT_SP);
        int pad = dp(context, 12);
        editText.setPadding(pad, pad, pad, pad);
        editText.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return editText;
    }

    private static void restoreSnapshot(ShortcutDictionary dict, Map<String, String> snapshot) {
        dict.clear();
        for (Map.Entry<String, String> entry : snapshot.entrySet()) {
            dict.put(entry.getKey(), entry.getValue());
        }
    }

    private static String readText(EditText input) {
        return input.getText() != null ? input.getText().toString() : "";
    }

    private static boolean saveSafely(Context context, ShortcutDictionary dict, File saveFile) {
        if (saveFile == null) {
            return true;
        }
        try {
            dict.saveToFile(saveFile);
            return true;
        } catch (IOException e) {
            showToast(context, MSG_SAVE_FAILED);
            return false;
        }
    }

    private static void notifyChanged(Runnable onChanged) {
        if (onChanged != null) {
            onChanged.run();
        }
    }

    private static void showToast(Context context, String message) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
    }

    private static int dp(Context context, int value) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }
}
