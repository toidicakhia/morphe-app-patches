/*
 * Copyright (C) 2026 toidicakhia
 *
 * This file is part of morphe-app-patches.
 *
 * morphe-app-patches is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * morphe-app-patches is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with morphe-app-patches.  If not, see <https://www.gnu.org/licenses/>.
 */
package me.toidicakhia.extension.proxyman;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import me.toidicakhia.extension.shared.settings.BoolSetting;

/**
 * Proxyman Extra settings screen styled like the app's own App Settings page
 * (light surface, rounded section cards, Material 3 switches, section captions
 * and helper text).
 */
public final class ProxymanExtraActivity extends Activity {

    private static final int COLOR_BACKGROUND = 0xFFFAF8FF;
    private static final int COLOR_CARD = 0xFFEEEDF4;
    private static final int COLOR_TEXT_PRIMARY = 0xFF1A1B20;
    private static final int COLOR_TEXT_SECONDARY = 0xFF44464F;
    private static final int COLOR_SWITCH_OUTLINE = 0xFF757780;
    private static final int COLOR_SWITCH_TRACK_OFF = 0xFFE2E2E9;
    private static final int COLOR_SWITCH_ON = 0xFF367CED;
    private static final int COLOR_RESET_TEXT = 0xFFB3261E;
    private static final int COLOR_BUTTON_STROKE = 0xFFC5C6D0;
    private static final int COLOR_RIPPLE = 0x1F1A1B20;

    private final List<ToggleRow> toggleRows = new ArrayList<>();

    private static final class ToggleRow {
        final BoolSetting setting;
        final MaterialSwitch toggle;

        ToggleRow(BoolSetting setting, MaterialSwitch toggle) {
            this.setting = setting;
            this.toggle = toggle;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ProxymanExtraPreferences.init(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(COLOR_BACKGROUND);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int top = insets.getInsets(WindowInsets.Type.systemBars()).top;
            int bottom = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
            view.setPadding(0, top, 0, bottom);
            return insets;
        });

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        column.addView(buildTopBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        column.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(8), dp(16), dp(32));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addToggleSection(content, "Analytics & telemetry", "Disable analytics / telemetry",
                "Blocks Firebase Analytics, Crashlytics and Sentry reporting. Turn off to share anonymous diagnostics and crash reports with Proxyman.",
                ProxymanExtraSettings.DISABLE_TELEMETRY);
        addToggleSection(content, "Onboarding", "Skip onboarding",
                "Opens Proxyman straight to the capture screen on first launch instead of showing the welcome tour.",
                ProxymanExtraSettings.SKIP_ONBOARDING);
        addToggleSection(content, "Pro upsell & billing", "Hide Pro upsell & billing dialog",
                "Hides the Proxyman PRO and Manage Subscription rows and suppresses Play Billing error dialogs.",
                ProxymanExtraSettings.HIDE_PRO_UPSELL);
        addToggleSection(content, "Automatic paywall", "Disable auto paywall",
                "Stops the automatic Pro paywall and Black Friday sheet from appearing when the app comes to the foreground.",
                ProxymanExtraSettings.DISABLE_AUTO_PAYWALL);
        addToggleSection(content, "Rating prompt", "Hide rate prompt",
                "Removes the \"Enjoy using Proxyman?\" rating row from the More tab.",
                ProxymanExtraSettings.HIDE_RATE_PROMPT);
        addResetSection(content);

        setContentView(root);
        applySystemBars();
    }

    private void applySystemBars() {
        try {
            if (getWindow() == null) {
                return;
            }
            getWindow().setStatusBarColor(Color.TRANSPARENT);
            getWindow().setNavigationBarColor(Color.TRANSPARENT);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                View decor = getWindow().getDecorView();
                if (decor != null && decor.isAttachedToWindow()) {
                    WindowInsetsController controller = decor.getWindowInsetsController();
                    if (controller != null) {
                        int appearance = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                        controller.setSystemBarsAppearance(appearance, appearance);
                    }
                } else if (decor != null) {
                    decor.post(this::applySystemBars);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private View buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(4), 0, dp(16), 0);

        ImageButton back = new ImageButton(this);
        back.setBackground(null);
        back.setPadding(dp(12), dp(12), dp(12), dp(12));
        back.setImageDrawable(new BackArrowDrawable(dp(24)));
        back.setContentDescription("Back");
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));

        TextView title = new TextView(this);
        title.setText("Proxyman Extra");
        title.setTextColor(COLOR_TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setIncludeFontPadding(false);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.leftMargin = dp(4);
        bar.addView(title, titleParams);
        return bar;
    }

    private void addToggleSection(LinearLayout parent, String heading, String label,
            String description, BoolSetting setting) {
        parent.addView(buildSectionHeading(heading, parent.getChildCount() == 0));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(rounded(COLOR_CARD, 16, 0, 0));
        card.setMinimumHeight(dp(60));
        card.setPadding(dp(16), dp(8), dp(16), dp(8));

        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextColor(COLOR_TEXT_PRIMARY);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        labelView.setIncludeFontPadding(false);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelParams.rightMargin = dp(12);
        card.addView(labelView, labelParams);

        MaterialSwitch toggle = new MaterialSwitch(this);
        toggle.setContentDescription(label);
        toggle.setChecked(setting.get(), false);
        toggle.setOnCheckedChangeListener((button, checked) -> setting.set(this, checked));
        card.addView(toggle, new LinearLayout.LayoutParams(dp(52), dp(32)));

        parent.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(buildDescription(description));
        toggleRows.add(new ToggleRow(setting, toggle));
    }

    private void addResetSection(LinearLayout parent) {
        parent.addView(buildSectionHeading("Reset", false));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(COLOR_CARD, 16, 0, 0));
        card.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView reset = new TextView(this);
        reset.setText("Reset to defaults");
        reset.setTextColor(COLOR_RESET_TEXT);
        reset.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        reset.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        reset.setGravity(Gravity.CENTER);
        reset.setIncludeFontPadding(false);
        reset.setMinHeight(dp(44));
        reset.setClickable(true);
        reset.setFocusable(true);
        GradientDrawable outline = rounded(0x00000000, 22, COLOR_BUTTON_STROKE, 1);
        reset.setBackground(new RippleDrawable(
                ColorStateList.valueOf(COLOR_RIPPLE), outline, null));
        reset.setOnClickListener(v -> {
            ProxymanExtraSettings.reset(this);
            for (ToggleRow row : toggleRows) {
                row.toggle.setChecked(row.setting.get(), true);
            }
        });
        card.addView(reset, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        parent.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(buildDescription(
                "Restores every Proxyman Extra switch to its default (on). Changes apply the next time the app checks a feature."));
    }

    private TextView buildSectionHeading(String text, boolean first) {
        TextView heading = new TextView(this);
        heading.setText(text);
        heading.setTextColor(COLOR_TEXT_SECONDARY);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        heading.setIncludeFontPadding(false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = dp(16);
        params.rightMargin = dp(16);
        params.topMargin = dp(first ? 16 : 24);
        params.bottomMargin = dp(10);
        heading.setLayoutParams(params);
        return heading;
    }

    private TextView buildDescription(String text) {
        TextView description = new TextView(this);
        description.setText(text);
        description.setTextColor(COLOR_TEXT_SECONDARY);
        description.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        description.setLineSpacing(dp(4), 1f);
        description.setIncludeFontPadding(false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = dp(16);
        params.rightMargin = dp(16);
        params.topMargin = dp(8);
        description.setLayoutParams(params);
        return description;
    }

    private GradientDrawable rounded(int fill, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) {
            drawable.setStroke(dp(strokeDp), strokeColor);
        }
        return drawable;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,
                value, getResources().getDisplayMetrics()));
    }

    /** Material 3 style switch matching the app's Compose switches. */
    private static final class MaterialSwitch extends View {

        interface OnCheckedChangeListener {
            void onCheckedChanged(MaterialSwitch button, boolean checked);
        }

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private boolean checked;
        private float fraction;
        private OnCheckedChangeListener listener;
        private ValueAnimator animator;

        MaterialSwitch(Activity activity) {
            super(activity);
            setClickable(true);
            setFocusable(true);
            paint.setStyle(Paint.Style.FILL);
        }

        void setOnCheckedChangeListener(OnCheckedChangeListener listener) {
            this.listener = listener;
        }

        void setChecked(boolean checked, boolean animate) {
            if (this.checked == checked && (animate || fraction == (checked ? 1f : 0f))) {
                this.checked = checked;
                if (!animate) {
                    fraction = checked ? 1f : 0f;
                    invalidate();
                }
                return;
            }
            this.checked = checked;
            float target = checked ? 1f : 0f;
            if (!animate) {
                if (animator != null) {
                    animator.cancel();
                }
                fraction = target;
                invalidate();
                return;
            }
            if (animator != null) {
                animator.cancel();
            }
            animator = ValueAnimator.ofFloat(fraction, target);
            animator.setDuration(160L);
            animator.addUpdateListener(animation -> {
                fraction = (float) animation.getAnimatedValue();
                invalidate();
            });
            animator.start();
        }

        @Override
        public boolean performClick() {
            super.performClick();
            toggle();
            return true;
        }

        @Override
        public CharSequence getAccessibilityClassName() {
            return "android.widget.Switch";
        }

        @Override
        public void onInitializeAccessibilityEvent(AccessibilityEvent event) {
            super.onInitializeAccessibilityEvent(event);
            event.setChecked(checked);
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setCheckable(true);
            info.setChecked(checked);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP && isPressed()) {
                playSoundEffect(android.view.SoundEffectConstants.CLICK);
                toggle();
                return true;
            }
            return super.onTouchEvent(event);
        }

        private void toggle() {
            boolean next = !checked;
            checked = next;
            float target = next ? 1f : 0f;
            if (animator != null) {
                animator.cancel();
            }
            animator = ValueAnimator.ofFloat(fraction, target);
            animator.setDuration(160L);
            animator.addUpdateListener(animation -> {
                fraction = (float) animation.getAnimatedValue();
                invalidate();
            });
            animator.start();
            sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_CLICKED);
            if (listener != null) {
                listener.onCheckedChanged(this, next);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float pad = h * 0.0625f; // 2dp on a 32dp track
            float radius = h / 2f;

            int trackColor = blend(COLOR_SWITCH_TRACK_OFF, COLOR_SWITCH_ON, fraction);
            int outlineColor = blend(COLOR_SWITCH_OUTLINE, COLOR_SWITCH_ON, fraction);

            rect.set(0f, 0f, w, h);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(trackColor);
            canvas.drawRoundRect(rect, radius, radius, paint);

            rect.set(pad, pad, w - pad, h - pad);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(pad);
            paint.setColor(outlineColor);
            canvas.drawRoundRect(rect, radius - pad, radius - pad, paint);

            float thumbRadius = lerp(h * 0.25f, h * 0.375f, fraction);
            float thumbCx = lerp(h * 0.5f, w - h * 0.5f, fraction);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(blend(COLOR_SWITCH_OUTLINE, Color.WHITE, fraction));
            canvas.drawCircle(thumbCx, h / 2f, thumbRadius, paint);
        }

        private static float lerp(float from, float to, float f) {
            return from + (to - from) * f;
        }

        private static int blend(int from, int to, float f) {
            int a = Math.round(Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * f);
            int r = Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * f);
            int g = Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * f);
            int b = Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * f);
            return Color.argb(a, r, g, b);
        }
    }

    /** Material back arrow drawn as a stroked path. */
    private static final class BackArrowDrawable extends Drawable {

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final int size;

        BackArrowDrawable(int size) {
            this.size = size;
            paint.setColor(COLOR_TEXT_PRIMARY);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, size * 0.09f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            float s = size;
            path.reset();
            path.moveTo(bounds.left + s * 0.80f, bounds.top + s * 0.50f);
            path.lineTo(bounds.left + s * 0.20f, bounds.top + s * 0.50f);
            path.moveTo(bounds.left + s * 0.50f, bounds.top + s * 0.20f);
            path.lineTo(bounds.left + s * 0.20f, bounds.top + s * 0.50f);
            path.lineTo(bounds.left + s * 0.50f, bounds.top + s * 0.80f);
            canvas.drawPath(path, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
