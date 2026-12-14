// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "keep-awake-55ed2f": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.view.WindowManager;

import me.toidicakhia.extension.locket.LocketSettings;

public final class LocketKeepAwake {
    private LocketKeepAwake() {
    }

    public static void apply(Activity activity) {
        if (activity == null) {
            return;
        }
        if (!LocketSettings.isPaused() && LocketSettings.isKeepScreenAwakeEnabled()) {
            activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }
}
