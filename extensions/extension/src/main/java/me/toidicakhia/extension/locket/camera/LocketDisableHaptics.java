// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "disable-haptics-5f5e7f": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.util.Log;

import me.toidicakhia.extension.locket.LocketSettings;

public final class LocketDisableHaptics {
    private LocketDisableHaptics() {
    }

    public static void apply(Activity activity) {
        if (activity == null) {
            return;
        }
        boolean disabled = !LocketSettings.isPaused() && LocketSettings.isDisableHapticsEnabled();
        activity.getWindow().getDecorView().setHapticFeedbackEnabled(!disabled);
        Log.i("LocketExtra", "Haptic feedback "
                + (disabled ? "disabled" : "enabled") + " on decor view");
    }
}
