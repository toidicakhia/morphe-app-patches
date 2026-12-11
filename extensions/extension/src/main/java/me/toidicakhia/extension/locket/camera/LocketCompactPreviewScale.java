package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.util.Log;

import me.toidicakhia.extension.locket.LocketSettings;

/**
 * Shrinks every dp-sized control (dock pill, Friends pill, avatar,
 * Rollcall, shutter touch targets) on short cover displays by lowering
 * the activity resource density to 80%. The px/aspect-driven preview
 * keeps its size and stays full-bleed; only dp-based elements shrink.
 * Tall screens are left untouched.
 */
public final class LocketCompactPreviewScale {
    private static final float DENSITY_FACTOR = 0.8f;

    private LocketCompactPreviewScale() {
    }

    public static void apply(Activity activity) {
        if (activity == null || !LocketSettings.isCompactPreviewPatchApplied()) {
            return;
        }
        Resources resources = activity.getResources();
        DisplayMetrics metrics = resources.getDisplayMetrics();
        int widthPx = metrics.widthPixels;
        int heightPx = metrics.heightPixels;
        if (widthPx <= 0 || heightPx <= 0) {
            return;
        }
        float aspect = heightPx / (float) widthPx;
        if (aspect >= 1.5f) {
            return;
        }
        int oldDensityDpi = metrics.densityDpi;
        int newDensityDpi = Math.round(oldDensityDpi * DENSITY_FACTOR);
        Configuration configuration = new Configuration(resources.getConfiguration());
        configuration.densityDpi = newDensityDpi;
        resources.updateConfiguration(configuration, metrics);
        Log.i("LocketExtra", "Compact preview density " + oldDensityDpi
                + " -> " + newDensityDpi + " (aspect " + aspect + ")");
    }
}
