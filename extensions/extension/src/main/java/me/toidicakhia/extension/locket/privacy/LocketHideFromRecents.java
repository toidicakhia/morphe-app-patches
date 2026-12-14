// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "hide-from-recents-f3f4c1": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.extension.locket.privacy;

import android.app.Activity;
import android.os.Build;

import me.toidicakhia.extension.locket.LocketSettings;

public final class LocketHideFromRecents {
    private LocketHideFromRecents() {
    }

    public static void apply(Activity activity) {
        if (activity != null) {
            LocketSettings.init(activity);
        }
        if (activity != null && Build.VERSION.SDK_INT >= 34) {
            activity.setRecentsScreenshotEnabled(!LocketSettings.isHideFromRecentsEnabled());
        }
    }
}
