package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.content.ComponentCallbacks2;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.util.Log;

import me.toidicakhia.extension.locket.LocketSettings;

/**
 * Shrinks every dp-sized control (dock pill, Friends pill, avatars,
 * shutter touch targets) on short cover displays by lowering the
 * activity resource density to 80%. The px/aspect-driven preview
 * keeps its size and stays full-bleed; only dp-based elements shrink.
 * Tall screens are left untouched. Folding or unfolding the device
 * fires a configuration change without recreating the activity, so
 * the density override is reapplied (or restored) from there.
 */
public final class LocketCompactPreviewScale {
    private static final float DENSITY_FACTOR = 0.8f;
    private static boolean densityApplied;
    private static boolean callbacksRegistered;
    private static int appliedDensityDpi;
    private static volatile boolean coverLayout;

    private LocketCompactPreviewScale() {
    }

    /**
     * Called from the camera layout calculation with the stock
     * short-screen flag (maxHeight/maxWidth below 1.8). The shutter
     * row reads it back to stack its buttons vertically on cover
     * screens instead of laying them out in a row. The flag is also
     * refreshed from the window aspect in {@link #applyDensity}.
     */
    public static void setCoverLayout(boolean cover) {
        coverLayout = cover;
    }

    /** Whether the camera screen last composed on a short cover viewport. */
    public static boolean isCoverLayout() {
        return coverLayout;
    }

    public static void apply(Activity activity) {
        if (activity == null || !LocketSettings.isCompactPreviewPatchApplied()) {
            return;
        }
        applyDensity(activity);
        if (!callbacksRegistered) {
            callbacksRegistered = true;
            activity.getApplication().registerComponentCallbacks(new ComponentCallbacks2() {
                @Override
                public void onConfigurationChanged(Configuration newConfig) {
                    if (!LocketSettings.isPaused()) {
                        applyDensity(activity);
                    }
                }

                @Override
                public void onLowMemory() {
                }

                @Override
                public void onTrimMemory(int level) {
                }
            });
        }
    }

    private static void applyDensity(Activity activity) {
        Resources resources = activity.getResources();
        DisplayMetrics metrics = resources.getDisplayMetrics();
        int widthPx = metrics.widthPixels;
        int heightPx = metrics.heightPixels;
        if (widthPx <= 0 || heightPx <= 0) {
            return;
        }
        // Always derive from the system density so repeated calls (for
        // example after a fold) cannot compound the scaling.
        int systemDensityDpi = Resources.getSystem().getDisplayMetrics().densityDpi;
        float aspect = heightPx / (float) widthPx;
        // Mirror the stock camera short-screen criterion so the shutter
        // row stacks vertically exactly when the camera layout flips.
        coverLayout = aspect < 1.8f;
        if (aspect >= 1.5f) {
            if (densityApplied) {
                Configuration configuration = new Configuration(resources.getConfiguration());
                configuration.densityDpi = systemDensityDpi;
                resources.updateConfiguration(configuration, metrics);
                densityApplied = false;
                appliedDensityDpi = 0;
                Log.i("LocketExtra", "Compact preview density restored " + systemDensityDpi);
            }
            return;
        }
        int newDensityDpi = Math.round(systemDensityDpi * DENSITY_FACTOR);
        if (densityApplied && appliedDensityDpi == newDensityDpi) {
            return;
        }
        Configuration configuration = new Configuration(resources.getConfiguration());
        configuration.densityDpi = newDensityDpi;
        resources.updateConfiguration(configuration, metrics);
        densityApplied = true;
        appliedDensityDpi = newDensityDpi;
        Log.i("LocketExtra", "Compact preview density " + systemDensityDpi
                + " -> " + newDensityDpi + " (aspect " + aspect + ")");
    }
}
