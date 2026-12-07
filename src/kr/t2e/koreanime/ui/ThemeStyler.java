// UiTheme 팔레트 기반 런타임 드로어블, 자물쇠 아이콘 틴트, 모디파이어 배지 및 미니 IME 프리뷰를 제공하는 스타일 팩토리.
package kr.t2e.koreanime.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import kr.t2e.koreanime.R;
import kr.t2e.koreanime.settings.UiTheme;

/** UiTheme.Palette 기반 동적 드로어블·배지·스위치·실시간 미니 프리뷰 빌더. */
public final class ThemeStyler {

    private static final int[] STATE_PRESSED = { android.R.attr.state_pressed };
    private static final int[] STATE_CHECKED = { android.R.attr.state_checked };
    private static final int[] STATE_DEFAULT = {};

    private static final String LOCK_EMOJI = "\uD83D\uDD12";
    private static final String PREVIEW_MOD_LOCKED = "Alt" + LOCK_EMOJI;
    private static final String[] PREVIEW_DIGITS = { "1", "2", "3", "4", "5" };
    private static final String TAG_KEY = "key", TAG_DIV = "div", TAG_LANG = "lang", TAG_MOD = "mod", TAG_TOOL = "tool";

    private ThemeStyler() {}

    /** 기본·눌림 상태 테두리와 배경이 반영된 키 버튼 드로어블을 생성한다. */
    public static Drawable keyDrawable(Context ctx, UiTheme.Palette p, int radiusDp) {
        UiTheme.Palette pal = paletteOrDefault(p);
        return selector(STATE_PRESSED, rect(ctx, pal.bgKeyPressed(), 1, pal.borderStrong(), radiusDp),
                rect(ctx, pal.bgKey(), 1, pal.borderSubtle(), radiusDp));
    }

    /** 카드 컨테이너용 배경·테두리 드로어블을 생성한다. */
    public static Drawable cardDrawable(Context ctx, UiTheme.Palette p, int radiusDp) {
        UiTheme.Palette pal = paletteOrDefault(p); return rect(ctx, pal.bgCard(), 1, pal.borderSubtle(), radiusDp);
    }

    /** 입력 필드용 배경·테두리 드로어블을 생성한다. */
    public static Drawable inputDrawable(Context ctx, UiTheme.Palette p, int radiusDp) {
        UiTheme.Palette pal = paletteOrDefault(p); return rect(ctx, pal.bgInput(), 1, pal.borderSubtle(), radiusDp);
    }

    /** 강조색 기본·눌림 상태를 갖는 주 액션 버튼 드로어블을 생성한다. */
    public static Drawable primaryButtonDrawable(Context ctx, UiTheme.Palette p, int radiusDp) {
        UiTheme.Palette pal = paletteOrDefault(p);
        return selector(STATE_PRESSED, rect(ctx, pal.accentPressed(), 0, 0, radiusDp), rect(ctx, pal.accent(), 0, 0, radiusDp));
    }

    /** 보조 액션 버튼용 키 스타일 드로어블을 생성한다. */
    public static Drawable secondaryButtonDrawable(Context ctx, UiTheme.Palette p, int radiusDp) { return keyDrawable(ctx, p, radiusDp); }

    /** 선택 여부에 따라 강조색 또는 입력 배경 스타일을 적용한 칩 드로어블을 생성한다. */
    public static Drawable chipDrawable(Context ctx, UiTheme.Palette p, boolean selected, int radiusDp) {
        UiTheme.Palette pal = paletteOrDefault(p);
        if (selected) return rect(ctx, pal.accent(), 1, pal.accent(), radiusDp);
        return selector(STATE_PRESSED, rect(ctx, pal.bgKeyPressed(), 1, pal.borderStrong(), radiusDp),
                rect(ctx, pal.bgInput(), 1, pal.borderSubtle(), radiusDp));
    }

    /** 세그먼트 컨트롤 외곽 컨테이너 드로어블(8dp 반경)을 생성한다. */
    public static Drawable segmentContainerDrawable(Context ctx, UiTheme.Palette p) {
        UiTheme.Palette pal = paletteOrDefault(p); return rect(ctx, pal.bgInput(), 1, pal.borderSubtle(), 8);
    }

    /** 세그먼트 항목 선택 시 6dp 강조색 배경, 미선택 시 투명 배경을 반환한다. */
    public static Drawable segmentItemDrawable(Context ctx, UiTheme.Palette p, boolean selected) {
        return selected ? rect(ctx, paletteOrDefault(p).accent(), 0, 0, 6) : new ColorDrawable(Color.TRANSPARENT);
    }

    /** 모디파이어 원탭·홀드 활성 배지용 상태별 드로어블을 생성한다. */
    public static Drawable modActiveDrawable(Context ctx, UiTheme.Palette p) {
        UiTheme.Palette pal = paletteOrDefault(p);
        return selector(STATE_PRESSED, rect(ctx, pal.bgKeyPressed(), 1, pal.modActiveBorder(), 4),
                rect(ctx, pal.modActiveBg(), 1, pal.modActiveBorder(), 4));
    }

    /** 모디파이어 락 배지용 상태별 드로어블을 생성한다. */
    public static Drawable modLockedDrawable(Context ctx, UiTheme.Palette p) {
        UiTheme.Palette pal = paletteOrDefault(p);
        int pressedBg = UiTheme.mix(pal.modLockedBg(), 0xFFFFFFFF, 0.12f);
        return selector(STATE_PRESSED, rect(ctx, pressedBg, 1, pal.modLockedBorder(), 4),
                rect(ctx, pal.modLockedBg(), 1, pal.modLockedBorder(), 4));
    }

    /** 하얀 선 자물쇠 벡터 리소스를 지정 색상과 크기로 틴트·바운드 설정해 반환한다. */
    public static Drawable createLockDrawable(Context ctx, int tintColor, int sizeDp) {
        if (ctx == null) return null;
        Drawable raw = ctx.getDrawable(R.drawable.ic_lock_line);
        if (raw == null) return null;
        Drawable drawable = raw.mutate();
        drawable.setTint(tintColor);
        int px = Math.max(1, dp(ctx, sizeDp));
        drawable.setBounds(0, 0, px, px);
        return drawable;
    }

    /** 상태 표시용 6dp 원형 닷 및 색상 스워치용 1dp 테두리 원형 드로어블을 생성한다. */
    public static Drawable createStatusDotDrawable(Context ctx, int fillColor) { return oval(ctx, fillColor, 0, 0, 6); }
    public static Drawable createSwatchDotDrawable(Context ctx, int fillColor, int borderColor, int sizeDp) { return oval(ctx, fillColor, 1, borderColor, sizeDp); }

    /** 스위치 체크·해제 상태별 44x24dp 트랙 드로어블을 생성한다. */
    public static Drawable createSwitchTrackDrawable(Context ctx, UiTheme.Palette p) {
        UiTheme.Palette pal = paletteOrDefault(p);
        return selector(STATE_CHECKED, sizedRect(ctx, pal.switchTrackOn(), 0, 0, 12, 44, 24),
                sizedRect(ctx, pal.switchTrackOff(), 1, pal.borderStrong(), 12, 44, 24));
    }

    /** 스위치 체크·해제 상태별 20x20dp 원형 썸 드로어블을 생성한다. */
    public static Drawable createSwitchThumbDrawable(Context ctx, UiTheme.Palette p) {
        UiTheme.Palette pal = paletteOrDefault(p);
        return selector(STATE_CHECKED, oval(ctx, pal.switchThumbOn(), 2, Color.TRANSPARENT, 20),
                oval(ctx, pal.switchThumbOff(), 2, Color.TRANSPARENT, 20));
    }

    /** Switch 위젯에 현재 팔레트의 트랙·썸 드로어블과 본문 텍스트 색상을 적용한다. */
    public static void styleSwitch(Context ctx, Switch sw, UiTheme.Palette p) {
        if (ctx == null || sw == null) return;
        UiTheme.Palette pal = paletteOrDefault(p);
        sw.setTrackDrawable(createSwitchTrackDrawable(ctx, pal));
        sw.setThumbDrawable(createSwitchThumbDrawable(ctx, pal));
        sw.setTextColor(pal.textPrimary());
    }

    /** 모디파이어 배지 문자열을 파싱해 락 자물쇠 아이콘·배경·전경색 및 가시성을 적용한다. */
    public static void applyModifierBadge(Context ctx, TextView badge, String rawBadge, UiTheme.Palette p) {
        if (badge == null) return;
        if (rawBadge == null || rawBadge.isEmpty()) {
            badge.setText("");
            badge.setCompoundDrawablesRelative(null, null, null, null);
            badge.setVisibility(View.GONE);
            return;
        }
        Context safeCtx = ctx != null ? ctx : badge.getContext();
        UiTheme.Palette pal = paletteOrDefault(p);
        boolean locked = rawBadge.contains(LOCK_EMOJI);
        badge.setText(rawBadge.replace(LOCK_EMOJI, "").trim());
        if (locked) {
            badge.setBackground(modLockedDrawable(safeCtx, pal));
            badge.setTextColor(pal.modLockedFg());
            badge.setCompoundDrawablesRelative(null, null, createLockDrawable(safeCtx, pal.modLockedIcon(), 12), null);
            badge.setCompoundDrawablePadding(dp(safeCtx, 4));
        } else {
            badge.setBackground(modActiveDrawable(safeCtx, pal));
            badge.setTextColor(pal.modActiveFg());
            badge.setCompoundDrawablesRelative(null, null, null, null);
        }
        badge.setVisibility(View.VISIBLE);
    }

    /** 팔레트 명도에 맞는 다이얼로그 테마 리소스 식별자를 반환한다. */
    public static int dialogThemeRes(UiTheme.Palette p) {
        return p != null && p.isLightTheme() ? R.style.LightDialogTheme : R.style.LinearDialogTheme;
    }

    /** 다이얼로그 상단에 표시할 실시간 미니 IME 바 프리뷰 뷰 트리를 생성한다. */
    public static LinearLayout buildMiniPreview(Context ctx, UiTheme.Palette p) {
        LinearLayout preview = new LinearLayout(ctx);
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout topRow = createPreviewRow(ctx);
        for (String digit : PREVIEW_DIGITS) topRow.addView(createPreviewItem(ctx, digit, TAG_KEY, true, 12f, 26, 0, 2, 2));
        preview.addView(topRow);

        View divider = new View(ctx);
        divider.setTag(TAG_DIV);
        divider.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(ctx, 1))));
        preview.addView(divider);

        LinearLayout bottomRow = createPreviewRow(ctx);
        TextView langView = createPreviewItem(ctx, "한", TAG_LANG, false, 11f, 26, 8, 0, 4);
        langView.setMinWidth(dp(ctx, 30));
        bottomRow.addView(langView);
        bottomRow.addView(createPreviewItem(ctx, "", TAG_MOD, false, 10f, 24, 7, 0, 4));
        bottomRow.addView(createPreviewItem(ctx, ",", TAG_KEY, true, 12f, 26, 0, 2, 2));
        bottomRow.addView(createPreviewItem(ctx, "?", TAG_KEY, true, 12f, 26, 0, 2, 2));
        bottomRow.addView(createPreviewItem(ctx, "기호", TAG_TOOL, false, 11f, 26, 8, 4, 0));

        preview.addView(bottomRow);
        updateMiniPreview(preview, p);
        return preview;
    }

    /** 미니 IME 바 프리뷰 내부의 배경·테두리·구분선·키·배지·툴바 색상을 즉시 갱신한다. */
    public static void updateMiniPreview(LinearLayout preview, UiTheme.Palette p) {
        if (preview == null) return;
        Context ctx = preview.getContext();
        UiTheme.Palette pal = paletteOrDefault(p);
        preview.setBackground(rect(ctx, pal.bgBar(), 1, pal.borderSubtle(), 8));
        applyPreviewStyles(ctx, preview, pal);
    }

    private static void applyPreviewStyles(Context ctx, ViewGroup group, UiTheme.Palette pal) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            Object tag = child.getTag();
            if (TAG_DIV.equals(tag)) {
                child.setBackgroundColor(pal.divider());
            } else if (child instanceof TextView) {
                TextView tv = (TextView) child;
                if (TAG_KEY.equals(tag)) {
                    tv.setBackground(keyDrawable(ctx, pal, 4));
                    tv.setTextColor(pal.textPrimary());
                } else if (TAG_LANG.equals(tag)) {
                    tv.setBackground(keyDrawable(ctx, pal, 4));
                    tv.setTextColor(pal.accentText());
                } else if (TAG_MOD.equals(tag)) {
                    applyModifierBadge(ctx, tv, PREVIEW_MOD_LOCKED, pal);
                } else if (TAG_TOOL.equals(tag)) {
                    tv.setBackground(null);
                    tv.setTextColor(pal.textSecondary());
                }
            }
            if (child instanceof ViewGroup) applyPreviewStyles(ctx, (ViewGroup) child, pal);
        }
    }

    private static LinearLayout createPreviewRow(Context ctx) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(ctx, 6);
        row.setPadding(pad, pad, pad, pad);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private static TextView createPreviewItem(
            Context ctx, String text, String tag, boolean weighted, float textSp,
            int heightDp, int padHDp, int marginStartDp, int marginEndDp) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTag(tag);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        if (padHDp > 0) tv.setPaddingRelative(dp(ctx, padHDp), 0, dp(ctx, padHDp), 0);
        LinearLayout.LayoutParams lp = weighted
                ? new LinearLayout.LayoutParams(0, dp(ctx, heightDp), 1f)
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(ctx, heightDp));
        lp.setMarginStart(dp(ctx, marginStartDp));
        lp.setMarginEnd(dp(ctx, marginEndDp));
        tv.setLayoutParams(lp);
        return tv;
    }

    private static UiTheme.Palette paletteOrDefault(UiTheme.Palette p) { return p != null ? p : UiTheme.resolve(UiTheme.Spec.defaults()); }
    private static int dp(Context ctx, int value) { return ctx != null ? UiFeedback.dpToPx(ctx, value) : value; }

    private static GradientDrawable rect(Context ctx, int fillColor, int strokeDp, int strokeColor, int radiusDp) {
        GradientDrawable d = shape(GradientDrawable.RECTANGLE, ctx, fillColor, strokeDp, strokeColor);
        if (radiusDp > 0) d.setCornerRadius(dp(ctx, radiusDp));
        return d;
    }

    private static GradientDrawable sizedRect(
            Context ctx, int fillColor, int strokeDp, int strokeColor, int radiusDp, int widthDp, int heightDp) {
        GradientDrawable d = rect(ctx, fillColor, strokeDp, strokeColor, radiusDp);
        d.setSize(Math.max(1, dp(ctx, widthDp)), Math.max(1, dp(ctx, heightDp)));
        return d;
    }

    private static GradientDrawable oval(Context ctx, int fillColor, int strokeDp, int strokeColor, int sizeDp) {
        GradientDrawable d = shape(GradientDrawable.OVAL, ctx, fillColor, strokeDp, strokeColor);
        int px = Math.max(1, dp(ctx, sizeDp));
        d.setSize(px, px);
        return d;
    }

    private static GradientDrawable shape(int shapeType, Context ctx, int fillColor, int strokeDp, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(shapeType);
        d.setColor(fillColor);
        if (strokeDp > 0) d.setStroke(Math.max(1, dp(ctx, strokeDp)), strokeColor);
        return d;
    }

    private static StateListDrawable selector(int[] activeState, Drawable activeDrawable, Drawable normalDrawable) {
        StateListDrawable s = new StateListDrawable();
        s.addState(activeState, activeDrawable);
        s.addState(STATE_DEFAULT, normalDrawable);
        return s;
    }
}
