package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;

import me.toidicakhia.extension.locket.LocketSettings;

/**
 * Scales the whole camera decor down on short cover displays so every
 * control (including the fixed-size shutter/gallery/flip buttons, which
 * the layout budget patch cannot resize) renders smaller and fits with
 * margin. Each decor child is scaled individually toward the top-center;
 * scaling the decor itself left stale unscaled layers on this build.
 * Tall screens are left untouched.
 */
public final class LocketCompactPreviewScale {
    private static final float SCALE = 0.7f;

    private LocketCompactPreviewScale() {
    }

    public static void apply(Activity activity) {
        if (activity == null || !LocketSettings.isCompactPreviewPatchApplied()) {
            return;
        }
        DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        int widthPx = metrics.widthPixels;
        int heightPx = metrics.heightPixels;
        if (widthPx <= 0 || heightPx <= 0) {
            return;
        }
        float aspect = heightPx / (float) widthPx;
        if (aspect >= 1.5f) {
            return;
        }
        View decorView = activity.getWindow().getDecorView();
        float offsetY = heightPx * 0.04f;
        decorView.post(() -> {
            if (decorView instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) decorView;
                for (int i = 0; i < group.getChildCount(); i++) {
                    View child = group.getChildAt(i);
                    child.setPivotX(widthPx / 2f - child.getLeft());
                    child.setPivotY(-child.getTop());
                    child.setScaleX(SCALE);
                    child.setScaleY(SCALE);
                    child.setTranslationY(offsetY);
                }
            }
            Log.i("LocketExtra", "Compact preview scale " + SCALE + " (aspect " + aspect + ")");
        });
    }
}
