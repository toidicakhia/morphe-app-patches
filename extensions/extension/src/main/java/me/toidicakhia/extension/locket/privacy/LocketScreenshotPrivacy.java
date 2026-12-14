// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "screenshot-privacy-9bcef0": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.extension.locket.privacy;

import android.app.Activity;
import android.view.WindowManager;

import me.toidicakhia.extension.locket.LocketSettings;

@SuppressWarnings("unused")
public final class LocketScreenshotPrivacy {

    private LocketScreenshotPrivacy() {
    }

    public static void apply(Activity activity) {
        if (activity == null) {
            return;
        }
        LocketSettings.init(activity);
        if (!LocketSettings.isScreenshotPrivacyActive()) {
            if (LocketSettings.isScreenshotPrivacyPatchApplied()) {

                activity.getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE);
            }
            return;
        }
        activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
}
