package me.toidicakhia.extension.locket.camera;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.MetricAffectingSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;
import me.toidicakhia.extension.locket.LocketFonts;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.ui.LocketUiKit;

/**
 * Compact bottom-center zoom selector matching Locket iOS: a 44dp pill holding three 38dp cells,
 * with a darker circle behind the active ratio. Sits level with the viewfinder drawer's {@code ^}
 * circle and the film button, and shrinks with them on tight cover viewfinders.
 */
public final class LocketZoomPill extends LinearLayout {
    private static final String TAG = "locket_zoom_pill";
    private static final long REFRESH_MS = 150L;
    private static final long SLIDE_MS = 180L;

    private static final int PILL_HEIGHT_DP = 44;
    private static final int CELL_DP = 38;
    private static final int EDGE_DP = 2;
    private static final float ACTIVE_TEXT_DP = 18f;
    private static final float IDLE_TEXT_DP = 14f;

    // The drawer's 0x33000000 scrim plus a faint lift, so the pill still reads over a dark scene.
    private static final int COLOR_PILL = 0x44515151;
    private static final int COLOR_ACTIVE_CELL = 0x6E000000;
    private static final int COLOR_ACTIVE_TEXT = 0xFFFFFFFF;
    private static final int COLOR_IDLE_TEXT = 0xA3FFFFFF;

    private final TextView[] buttons = new TextView[3];
    private final Runnable refresh = this::refresh;
    private final FrameLayout content;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator slide;
    private float cellLeft;
    private float cellRight;
    private float anchorX;
    private float anchorY;
    private int selected = -1;
    private int drawnSelected = -1;
    private boolean overMax;

    private LocketZoomPill(Activity activity, FrameLayout content) {
        super(activity);
        this.content = content;
        setTag(TAG);
        setGravity(Gravity.CENTER);
        setWillNotDraw(false);
        setPadding(dp(EDGE_DP), 0, dp(EDGE_DP), 0);
        for (int i = 0; i < buttons.length; i++) {
            final int slot = i;
            TextView button = new TextView(activity);
            button.setGravity(Gravity.CENTER);
            button.setIncludeFontPadding(false);
            button.setMaxLines(1);
            button.setMinimumWidth(dp(CELL_DP));
            button.setPadding(dp(3), 0, dp(3), 0);
            button.setTypeface(LocketFonts.resolveUiTypeface(activity, LocketFonts.WEIGHT_BOLD));
            button.setShadowLayer(dp(3), 0f, 0f, 0x99000000);
            LocketUiKit.setButtonRole(button);
            button.setOnClickListener(view -> LocketZoomPicker.applyStop(overMax ? 1f : stops()[slot]));
            buttons[i] = button;
            addView(button, new LayoutParams(LayoutParams.WRAP_CONTENT, dp(LocketUiKit.TOUCH_TARGET_DP)));
        }
        setVisibility(INVISIBLE);
    }

    public static void install(Activity activity) {
        if (!LocketSettings.ZOOM_PILL_STOPS.isApplied()) return;
        View root = activity.findViewById(android.R.id.content);
        if (!(root instanceof FrameLayout) || root.findViewWithTag(TAG) != null) return;
        FrameLayout content = (FrameLayout) root;
        content.addView(new LocketZoomPill(activity, content),
                new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT));
    }

    private int dp(int value) { return LocketUiKit.dp(getContext(), value); }

    static float[] parseStops(String text) {
        String[] values = text.split(",", -1);
        if (values.length != 3) throw new IllegalArgumentException();
        float[] result = new float[3];
        for (int i = 0; i < 3; i++) {
            result[i] = Float.parseFloat(values[i].trim());
            if (!Float.isFinite(result[i]) || result[i] <= 0 || result[i] > 100
                    || (i > 0 && result[i] <= result[i - 1])) throw new IllegalArgumentException();
        }
        return result;
    }

    static boolean isOverMax(float current, float[] stops) {
        return current > stops[stops.length - 1] + .05f;
    }

    private static float[] stops() {
        try { return parseStops(LocketSettings.ZOOM_PILL_STOPS.get()); }
        catch (IllegalArgumentException error) { return new float[] {0.5f, 1f, 2f}; }
    }

    static String label(float value) {
        return String.format(Locale.US, "%s×", new java.math.BigDecimal(Float.toString(value))
                .stripTrailingZeros().toPlainString());
    }

    /** iOS-style visible label: {@code ".5×"} rather than {@code "0.5×"}, with a centered sign. */
    static String compactLabel(String label) {
        return label.startsWith("0.") ? label.substring(1) : label;
    }

    private static CharSequence styledLabel(String label) {
        SpannableString text = new SpannableString(compactLabel(label));
        text.setSpan(new TimesSignSpan(), text.length() - 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    /** Sizes the sign to Locket iOS's proportions and centers it on the digits. */
    private static final class TimesSignSpan extends MetricAffectingSpan {
        @Override public void updateDrawState(TextPaint paint) { adjust(paint); }

        @Override public void updateMeasureState(TextPaint paint) { adjust(paint); }

        private static void adjust(TextPaint paint) {
            float size = paint.getTextSize();
            paint.setTextSize(size * 1.08f);
            paint.baselineShift += Math.round(size * .035f);
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        post(refresh);
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(refresh);
        cancelSlide();
        super.onDetachedFromWindow();
    }

    private void refresh() {
        Rect preview = LocketCameraControls.findNamedPreviewRect(content, this);
        boolean show = !LocketSettings.isPaused() && LocketCameraControls.isControlsVisible()
                && preview != null && preview.width() >= dp(200) && hasWindowFocus();
        setVisibility(show ? VISIBLE : INVISIBLE);
        if (show) {
            anchorTo(preview);
            bindStops(LocketZoomPicker.displayedRatio(), stops());
        }
        postDelayed(refresh, REFRESH_MS);
    }

    private void anchorTo(Rect preview) {
        float density = getResources().getDisplayMetrics().density;
        float heightDp = preview.height() / density;
        float scale = LocketViewfinderDrawer.resolveDrawerCollapsedSizeDp(heightDp, 1f)
                / LocketViewfinderDrawer.BTN_SIZE_DP;
        setScaleX(scale);
        setScaleY(scale);
        int[] origin = new int[2];
        content.getLocationOnScreen(origin);
        anchorX = preview.exactCenterX() - origin[0];
        anchorY = preview.bottom - origin[1]
                - LocketViewfinderDrawer.computeAnchorCenterBottomDp(heightDp) * density;
        place();
    }

    private void place() {
        setX(anchorX - getWidth() / 2f);
        setY(anchorY - getHeight() / 2f);
    }

    private void bindStops(float current, float[] values) {
        overMax = isOverMax(current, values);
        int active = -1;
        for (int i = 0; i < buttons.length; i++) {
            boolean last = i == buttons.length - 1;
            buttons[i].setVisibility(!overMax || last ? VISIBLE : GONE);
            boolean isActive = overMax ? last : Math.abs(values[i] - current) < .03f;
            if (isActive) active = i;
            float value = overMax ? Math.round(current * 10f) / 10f : values[i];
            bindCell(buttons[i], label(value), isActive, overMax || LocketZoomPicker.supportsStop(values[i]));
        }
        if (active != selected) {
            selected = active;
            requestLayout();
        }
    }

    private static void bindCell(TextView button, String label, boolean active, boolean enabled) {
        if (!label.contentEquals(button.getContentDescription() == null ? "" : button.getContentDescription())) {
            button.setText(styledLabel(label));
            button.setContentDescription(label);
        }
        button.setTextSize(TypedValue.COMPLEX_UNIT_DIP, active ? ACTIVE_TEXT_DP : IDLE_TEXT_DP);
        button.setTextColor(active ? COLOR_ACTIVE_TEXT : COLOR_IDLE_TEXT);
        button.setSelected(active);
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : .4f);
    }

    @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        place();
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        cancelSlide();
        if (selected >= 0) {
            View cell = buttons[selected];
            // Glide between stops; snap when appearing or when the pill collapses to one cell.
            if (drawnSelected >= 0 && drawnSelected != selected && !changed) {
                slideTo(cell.getLeft(), cell.getRight());
            } else {
                cellLeft = cell.getLeft();
                cellRight = cell.getRight();
            }
        }
        drawnSelected = selected;
        invalidate();
    }

    private void slideTo(float left, float right) {
        float fromLeft = cellLeft;
        float fromRight = cellRight;
        slide = ValueAnimator.ofFloat(0f, 1f).setDuration(SLIDE_MS);
        slide.addUpdateListener(animation -> {
            float t = animation.getAnimatedFraction();
            cellLeft = fromLeft + (left - fromLeft) * t;
            cellRight = fromRight + (right - fromRight) * t;
            invalidate();
        });
        slide.start();
    }

    private void cancelSlide() {
        if (slide != null) {
            slide.cancel();
            slide = null;
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        float centerY = getHeight() / 2f;
        drawCapsule(canvas, 0f, getWidth(), centerY, dp(PILL_HEIGHT_DP), COLOR_PILL);
        if (selected >= 0) drawCapsule(canvas, cellLeft, cellRight, centerY, dp(CELL_DP), COLOR_ACTIVE_CELL);
    }

    private void drawCapsule(Canvas canvas, float left, float right, float centerY, float height, int color) {
        float radius = height / 2f;
        paint.setColor(color);
        canvas.drawRoundRect(left, centerY - radius, right, centerY + radius, radius, radius, paint);
    }

    public static void edit(Activity activity, Runnable onSaved) {
        LinearLayout form = new LinearLayout(activity);
        form.setOrientation(VERTICAL);
        int padding = LocketUiKit.dp(activity, 24);
        form.setPadding(padding, padding, padding, 0);
        EditText[] inputs = new EditText[3];
        float[] values = stops();
        for (int i = 0; i < 3; i++) {
            EditText input = new EditText(activity);
            input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            input.setText(Float.toString(values[i]));
            input.setContentDescription(LocketStrings.t("locket.zoom_stop") + " " + (i + 1));
            inputs[i] = input;
            form.addView(input);
        }
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle(LocketStrings.t("locket.zoom_pill"))
                .setView(form).setNegativeButton(LocketStrings.t("locket.cancel"), null)
                .setPositiveButton(LocketStrings.t("locket.save"), null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String value = inputs[0].getText() + "," + inputs[1].getText() + "," + inputs[2].getText();
            try {
                parseStops(value);
                LocketSettings.ZOOM_PILL_STOPS.set(activity, value);
                onSaved.run();
                dialog.dismiss();
            } catch (IllegalArgumentException error) {
                inputs[2].setError(LocketStrings.t("locket.zoom_three_valid"));
            }
        }));
        LocketUiKit.showIfAlive(activity, dialog);
    }
}
