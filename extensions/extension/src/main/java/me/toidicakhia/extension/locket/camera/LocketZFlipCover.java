package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.util.Log;

import me.toidicakhia.extension.locket.LocketSettings;

/**
 * Fits Locket's tall-phone layout onto short, near-square displays such as the
 * Galaxy Z Flip cover screen, where the capture and gallery buttons otherwise
 * fall below the visible area. Lowers the resource density just enough for an
 * effective aspect of about 1.9; normal tall screens are left untouched.
 */
public final class LocketZFlipCover {
    private LocketZFlipCover() {
    }

    public static void apply(Activity activity) {
        if (activity == null || !LocketSettings.isZFlipCoverEnabled()) {
            return;
        }
        Resources resources = activity.getResources();
        DisplayMetrics metrics = resources.getDisplayMetrics();
        int widthPx = metrics.widthPixels;
        int heightPx = metrics.heightPixels;
        if (widthPx <= 0 || heightPx <= 0 || metrics.density <= 0) {
            return;
        }
        float aspect = heightPx / (float) widthPx;
        if (aspect >= 1.5f) {
            return;
        }
        float widthDp = widthPx / metrics.density;
        float heightDp = heightPx / metrics.density;
        float factor = heightDp / (widthDp * 1.9f);
        if (factor >= 0.95f) {
            return;
        }
        factor = Math.max(factor, 0.5f);
        int oldDensityDpi = metrics.densityDpi;
        int newDensityDpi = Math.max(120, Math.round(oldDensityDpi * factor));
        Configuration configuration = new Configuration(resources.getConfiguration());
        configuration.densityDpi = newDensityDpi;
        resources.updateConfiguration(configuration, metrics);
        Log.i("LocketExtra", "Cover screen fit: density " + oldDensityDpi
                + " -> " + newDensityDpi + " (aspect " + aspect + ")");
    }
}
