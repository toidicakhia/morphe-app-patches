package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.content.ComponentCallbacks2;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.util.Log;

import me.toidicakhia.extension.locket.LocketSettings;

/**
 * Shrinks every dp-sized control (dock pill, Friends pill, avatar,
 * Rollcall, shutter touch targets) on short cover displays by lowering
 * the activity resource density to a user-set percentage. The px/aspect-driven preview
 * keeps its size and stays full-bleed; only dp-based elements shrink.
 * Tall screens are left untouched.
 */
public final class LocketCompactPreviewScale {
    private static boolean densityApplied;

    private LocketCompactPreviewScale() {
    }

    public static void apply(Activity activity) {
        if (activity == null || !LocketSettings.isCompactPreviewPatchApplied()) {
            return;
        }
        applyDensity(activity);
        // Fold/unfold changes the configuration without recreating the
        // activity (configChanges manifest patch); reapply the density
        // override whenever the system configuration changes.
        activity.getApplication().registerComponentCallbacks(new ComponentCallbacks2() {
            @Override
            public void onConfigurationChanged(Configuration newConfig) {
                applyDensity(activity);
            }

            @Override
            public void onLowMemory() {
            }

            @Override
            public void onTrimMemory(int level) {
            }
        });
    }

    private static void applyDensity(Activity activity) {
        Resources resources = activity.getResources();
        DisplayMetrics metrics = resources.getDisplayMetrics();
        int widthPx = metrics.widthPixels;
        int heightPx = metrics.heightPixels;
        if (widthPx <= 0 || heightPx <= 0) {
            return;
        }
        float aspect = heightPx / (float) widthPx;
        if (aspect >= 1.5f) {
            if (densityApplied) {
                int systemDensityDpi = Resources.getSystem().getDisplayMetrics().densityDpi;
                Configuration configuration = new Configuration(resources.getConfiguration());
                configuration.densityDpi = systemDensityDpi;
                resources.updateConfiguration(configuration, metrics);
                densityApplied = false;
                Log.i("LocketExtra", "Compact preview density restored " + systemDensityDpi);
            }
            return;
        }
        int oldDensityDpi = metrics.densityDpi;
        int newDensityDpi = Math.round(oldDensityDpi
                * (LocketSettings.getCompactDensityPercent() / 100f));
        Configuration configuration = new Configuration(resources.getConfiguration());
        configuration.densityDpi = newDensityDpi;
        resources.updateConfiguration(configuration, metrics);
        densityApplied = true;
        Log.i("LocketExtra", "Compact preview density " + oldDensityDpi
                + " -> " + newDensityDpi + " (aspect " + aspect + ")");
    }
}
