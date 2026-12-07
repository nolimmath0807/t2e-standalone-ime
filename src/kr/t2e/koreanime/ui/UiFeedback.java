// 하단 IME 뷰와 패널이 공유하는 햅틱 피드백과 dp·높이 유틸리티를 제공한다.
package kr.t2e.koreanime.ui;

import android.content.Context;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;

/**
 * 하단 IME 뷰와 보조 패널이 공유하는 햅틱 피드백, dp 변환, 뷰 높이 갱신 유틸리티.
 */
public final class UiFeedback {

    private UiFeedback() {}

    /**
     * 햅틱 피드백이 켜져 있고 뷰가 유효할 때 키보드 탭 햅틱을 실행한다.
     */
    public static void tap(View view, boolean enabled) {
        if (enabled && view != null) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
    }

    /**
     * dp 값을 현재 화면 밀도 기준 픽셀(px)로 반올림해 반환한다.
     */
    public static int dpToPx(Context context, float dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    /**
     * 대상 뷰의 레이아웃 높이를 지정한 dp 값으로 갱신한다.
     */
    public static void setViewHeightDp(View view, int dp) {
        if (view == null) {
            return;
        }
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp != null) {
            lp.height = dpToPx(view.getContext(), dp);
            view.setLayoutParams(lp);
        }
    }
}
