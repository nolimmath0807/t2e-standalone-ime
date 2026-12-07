// 시스템 클립보드 변경을 감지해 민감 항목을 제외하고 히스토리에 반영하는 모니터
package kr.t2e.koreanime.clipboard;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.PersistableBundle;

import java.util.List;

/**
 * 안드로이드 시스템 클립보드의 변경 사항을 구독해 {@link ClipboardHistory}에 반영하는 모니터.
 */
public class ClipboardMonitor {

    /**
     * 클립보드 히스토리 내용이 변경될 때 알림을 받는 리스너.
     */
    public interface Listener {
        /**
         * 히스토리가 갱신되었을 때 최신 스냅샷 목록을 전달한다.
         *
         * @param items 최신순 클립보드 히스토리 불변 스냅샷
         */
        void onHistoryChanged(List<String> items);
    }

    private final ClipboardManager clipboardManager;
    private final ClipboardHistory history;
    private final Object lock = new Object();
    private final ClipboardManager.OnPrimaryClipChangedListener primaryClipListener =
            new ClipboardManager.OnPrimaryClipChangedListener() {
                @Override
                public void onPrimaryClipChanged() {
                    syncLatest();
                }
            };

    private boolean started;
    private volatile Listener listener;

    /**
     * 시스템 클립보드 서비스와 히스토리 저장소를 연결해 모니터를 생성한다.
     *
     * @param context 시스템 서비스 조회에 사용할 컨텍스트
     * @param history 복사 텍스트를 저장할 히스토리 저장소
     */
    public ClipboardMonitor(Context context, ClipboardHistory history) {
        if (context == null) {
            throw new IllegalArgumentException("context must not be null");
        }
        if (history == null) {
            throw new IllegalArgumentException("history must not be null");
        }
        this.clipboardManager = resolveClipboardManager(context);
        this.history = history;
    }

    /**
     * 시스템 클립보드 변경 감지를 시작한다. 이미 시작된 상태이면 중복 등록하지 않는다.
     */
    public void start() {
        synchronized (lock) {
            if (started || clipboardManager == null) {
                return;
            }
            try {
                clipboardManager.addPrimaryClipChangedListener(primaryClipListener);
                started = true;
            } catch (Exception ignored) {
                // 시스템 서비스 등록 예외는 안전하게 무시한다.
            }
        }
    }

    /**
     * 시스템 클립보드 변경 감지를 중지한다. 시작되지 않은 상태이면 중복 해제하지 않는다.
     */
    public void stop() {
        synchronized (lock) {
            if (!started || clipboardManager == null) {
                return;
            }
            started = false;
            try {
                clipboardManager.removePrimaryClipChangedListener(primaryClipListener);
            } catch (Exception ignored) {
                // 시스템 서비스 해제 예외는 안전하게 무시한다.
            }
        }
    }

    /**
     * 현재 시스템 클립보드의 최신 항목을 읽어 민감 데이터가 아니면 히스토리에 추가한다.
     */
    public void syncLatest() {
        String text = readPrimaryClipText();
        if (text == null) {
            return;
        }
        boolean changed = history.add(text);
        if (changed) {
            notifyListener();
        }
    }

    /**
     * 히스토리 변경 알림을 받을 리스너를 설정한다.
     *
     * @param listener 변경 알림 리스너 (해제 시 null)
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * 연결된 클립보드 히스토리 저장소를 반환한다.
     *
     * @return 클립보드 히스토리 저장소
     */
    public ClipboardHistory history() {
        return history;
    }

    private String readPrimaryClipText() {
        if (clipboardManager == null) {
            return null;
        }
        try {
            if (isPrimaryClipDescriptionSensitive()) {
                return null;
            }
            ClipData clip = clipboardManager.getPrimaryClip();
            if (clip == null || clip.getItemCount() <= 0) {
                return null;
            }
            if (isSensitive(clip.getDescription())) {
                return null;
            }
            return extractText(clip);
        } catch (Exception ignored) {
            return null;
        }
    }

    private boolean isPrimaryClipDescriptionSensitive() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return false;
        }
        try {
            return isSensitive(clipboardManager.getPrimaryClipDescription());
        } catch (Exception ignored) {
            return false;
        }
    }

    private static boolean isSensitive(ClipDescription description) {
        if (description == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return false;
        }
        PersistableBundle extras = description.getExtras();
        return extras != null && extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false);
    }

    private static String extractText(ClipData clip) {
        int count = clip.getItemCount();
        for (int i = 0; i < count; i++) {
            ClipData.Item item = clip.getItemAt(i);
            if (item == null) {
                continue;
            }
            CharSequence raw = item.getText();
            if (raw != null) {
                String value = raw.toString();
                if (!value.trim().isEmpty()) {
                    return value;
                }
            }
        }
        return null;
    }

    private void notifyListener() {
        Listener current = this.listener;
        if (current != null) {
            current.onHistoryChanged(history.items());
        }
    }

    private static ClipboardManager resolveClipboardManager(Context context) {
        Context appContext = context.getApplicationContext();
        Context target = appContext != null ? appContext : context;
        try {
            Object service = target.getSystemService(Context.CLIPBOARD_SERVICE);
            return service instanceof ClipboardManager ? (ClipboardManager) service : null;
        } catch (Exception ignored) {
            return null;
        }
    }
}
