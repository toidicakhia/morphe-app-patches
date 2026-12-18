package me.toidicakhia.extension.patchesmenu;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * Colours, dimensions and small drawable helpers for a patch settings menu.
 *
 * <p>This is a deliberately small reimplementation of the layout used by
 * hxreborn's patches menu (GPL-3.0), not a copy of its shared library.
 */
public final class SettingsStyle {

    public static final int SCREEN_INSET_DP = 16;
    public static final int CARD_RADIUS_DP = 16;
    public static final int ICON_DP = 24;
    public static final int APP_BAR_HEIGHT_DP = 64;
    public static final int BACK_TOUCH_TARGET_DP = 48;

    private final Context context;
    private final float density;
    private final java.util.Map<Integer, Drawable.ConstantState> iconStateCache =
            new java.util.HashMap<>();
    public final boolean dark;
    public final int screenBackground;
    public final int cardSurface;
    public final int divider;
    public final int primaryText;
    public final int secondaryText;
    public final int accent;
    private final Typeface regularTypeface;
    public final Typeface mediumTypeface;

    private final int rippleColor;

    public SettingsStyle(Context context,
                         boolean dark,
                         int screenBackground,
                         int cardSurface,
                         int divider,
                         int primaryText,
                         int secondaryText,
                         int accent,
                         Typeface regularTypeface,
                         Typeface mediumTypeface) {
        this.context = context;
        this.dark = dark;
        this.density = context.getResources().getDisplayMetrics().density;
        this.screenBackground = screenBackground;
        this.cardSurface = cardSurface;
        this.divider = divider;
        this.primaryText = primaryText;
        this.secondaryText = secondaryText;
        this.accent = accent;
        this.regularTypeface = regularTypeface;
        this.mediumTypeface = mediumTypeface;
        this.rippleColor = dark ? 0x33FFFFFF : 0x1F000000;
    }

    public Typeface regularTypeface() {
        return regularTypeface;
    }

    public int dp(float value) {
        // Same conversion as TypedValue.applyDimension(DIP, ...) but without
        // re-reading DisplayMetrics on every call: building one menu issues
        // thousands of dp() calls on the UI thread.
        return Math.round(value * density);
    }

    public TextView text(String value, float sizeSp, int color, Typeface typeface) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color);
        view.setTypeface(typeface != null ? typeface : regularTypeface);
        view.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return view;
    }

    /**
     * Builds a section heading visually separated from 14sp body descriptions
     * via accent colour, uppercase tracking, and semibold weight.
     */
    public TextView sectionHeaderText(String title) {
        Typeface base = mediumTypeface != null ? mediumTypeface : regularTypeface;
        Typeface headingTypeface = base;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && base != null) {
            try {
                headingTypeface = Typeface.create(base, 600, false);
            } catch (RuntimeException ignored) {
                headingTypeface = base;
            }
        }
        TextView header = text(title, 12.5f, accent, headingTypeface);
        header.setAllCaps(true);
        header.setLetterSpacing(0.08f);
        header.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        markHeading(header);
        return header;
    }

    public GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    public GradientDrawable rounded(int color, int radiusDp, int strokeWidthDp, int strokeColor) {
        GradientDrawable drawable = rounded(color, radiusDp);
        if (strokeWidthDp > 0) {
            drawable.setStroke(dp(strokeWidthDp), strokeColor);
        }
        return drawable;
    }

    public Drawable ripple(int radiusDp) {
        return new RippleDrawable(
                ColorStateList.valueOf(rippleColor),
                null,
                rounded(0xFFFFFFFF, radiusDp)
        );
    }

    public void setPaddingRelativeDp(
            View view, float startDp, float topDp, float endDp, float bottomDp) {
        if (view == null) {
            return;
        }
        view.setPaddingRelative(dp(startDp), dp(topDp), dp(endDp), dp(bottomDp));
    }

    public void setMarginsRelativeDp(
            ViewGroup.MarginLayoutParams params,
            float startDp,
            float topDp,
            float endDp,
            float bottomDp
    ) {
        if (params == null) {
            return;
        }
        params.setMarginStart(dp(startDp));
        params.topMargin = dp(topDp);
        params.setMarginEnd(dp(endDp));
        params.bottomMargin = dp(bottomDp);
    }

    public Drawable icon(int resourceId, int tint) {
        if (resourceId == 0) {
            return null;
        }
        // Cache immutable ConstantState instead of a live mutable Drawable so each
        // ImageView receives its own independent mutated instance (no bounds/tint bleed).
        Drawable drawable;
        Drawable.ConstantState cachedState = iconStateCache.get(resourceId);
        if (cachedState != null) {
            drawable = cachedState.newDrawable(context.getResources());
        } else {
            drawable = context.getDrawable(resourceId);
            if (drawable == null) {
                return null;
            }
            Drawable.ConstantState state = drawable.getConstantState();
            if (state != null) {
                iconStateCache.put(resourceId, state);
                drawable = state.newDrawable(context.getResources());
            }
        }
        if (drawable == null) {
            return null;
        }
        drawable = drawable.mutate();
        if (tint != 0) {
            drawable.setTint(tint);
        }
        return drawable;
    }

    public static void markHeading(View view) {
        if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            view.setAccessibilityHeading(true);
        }
    }

    public static int withAlpha(int color, float alpha) {
        int clamped = Math.max(0, Math.min(255, Math.round(alpha * 255f)));
        return (color & 0x00FFFFFF) | (clamped << 24);
    }
}
