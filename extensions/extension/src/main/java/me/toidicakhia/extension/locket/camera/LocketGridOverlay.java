package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import me.toidicakhia.extension.locket.LocketSettings;

/** Draws a rule-of-thirds grid over the activity window when the switch is on. */
public final class LocketGridOverlay {
    private static final Object TAG = new Object();

    private LocketGridOverlay() {
    }

    public static void apply(Activity activity) {
        if (activity == null || !LocketSettings.isCameraGridOverlayEnabled()) {
            return;
        }
        FrameLayout decor = (FrameLayout) activity.getWindow().getDecorView();
        decor.post(() -> {
            if (decor.findViewWithTag(TAG) == null) {
                GridView grid = new GridView(activity);
                grid.setTag(TAG);
                decor.addView(grid, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
        });
    }

    private static final class GridView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        GridView(Context context) {
            super(context);
            setClickable(false);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            paint.setColor(0x66FFFFFF);
            paint.setStrokeWidth(2f);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int width = getWidth();
            int height = getHeight();
            if (width == 0 || height == 0) return;
            for (int i = 1; i < 3; i++) {
                float x = width * i / 3f;
                canvas.drawLine(x, 0, x, height, paint);
                float y = height * i / 3f;
                canvas.drawLine(0, y, width, y, paint);
            }
        }
    }
}
