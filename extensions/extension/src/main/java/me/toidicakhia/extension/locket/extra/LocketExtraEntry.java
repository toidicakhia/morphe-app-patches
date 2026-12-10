package me.toidicakhia.extension.locket.extra;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;

import java.lang.ref.WeakReference;
import java.util.Collections;

import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.debug.LocketLogger;

/**
 * Opens the Locket Extra dialog from a floating button overlaid on the host
 * activity (Locket 2.2.0 renders its settings with Jetpack Compose, so there
 * is no settings row to extend).
 *
 * <p>The button is installed from MainActivity.onResume. The
 * {@code com.locket.locket://x/extras} deep link is still handled as a
 * fallback entry point: an exported alias targets MainActivity, which is
 * singleTask, so the intent arrives through onNewIntent while Locket is
 * running; onResume is kept as a fallback for the cold-start path.
 */
@SuppressWarnings("unused")
public final class LocketExtraEntry {

    private static final String LEGACY_SHORTCUT_ID = "locket_extra_menu";

    private static WeakReference<LocketExtraDialog> dialogRef = new WeakReference<>(null);

    private LocketExtraEntry() {
    }

    private static final String FLOATING_BUTTON_TAG = "locket_extra_floating_button";

    /** Called from MainActivity.onResume by the bytecode patch. */
    public static void install(Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        LocketSettings.init(activity);
        removeLegacyShortcut(activity);
        installFloatingButton(activity);
        // Firebase is initialized by the time the activity resumes; warm the
        // username-search auth token cache on a background thread.
        try {
            me.toidicakhia.extension.locket.friends.LocketUsernameLookup.warmUp();
        } catch (Throwable ignored) {
            // Username lookup patch absent or already warm.
        }
        handleIntent(activity, activity.getIntent());
    }

    /**
     * Adds a small floating button at the top-end of the activity window
     * that opens the Extra dialog. Idempotent: onResume fires on every
     * foreground return, and the Compose content may be re-created between
     * visits, so an existing button is only re-attached when missing.
     */
    private static void installFloatingButton(Activity activity) {
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        if (decor == null) {
            return;
        }
        // Post so the button lands above the Compose content installed by
        // onCreate rather than underneath a view added afterwards.
        decor.post(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            if (decor.findViewWithTag(FLOATING_BUTTON_TAG) != null) {
                return;
            }

            float density = activity.getResources().getDisplayMetrics().density;
            Button button = new Button(activity);
            button.setTag(FLOATING_BUTTON_TAG);
            button.setText("Extra");
            button.setTextSize(12);
            button.setTypeface(Typeface.DEFAULT_BOLD);
            button.setTextColor(Color.WHITE);
            button.setAllCaps(false);
            button.setMinWidth(0);
            button.setMinHeight(0);
            GradientDrawable background = new GradientDrawable();
            background.setShape(GradientDrawable.RECTANGLE);
            background.setCornerRadius(18 * density);
            background.setColor(0xCCFFB000);
            background.setStroke((int) (1 * density), 0xFFFFFFFF);
            button.setBackground(background);
            button.setAlpha(0.92f);
            button.setOnClickListener(ignored -> show(activity));

            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    (int) (36 * density));
            params.gravity = Gravity.TOP | Gravity.END;
            int margin = (int) (12 * density);
            params.setMargins(margin, (int) (44 * density), margin, 0);
            decor.addView(button, params);
        });
    }

    /** Called from MainActivity.onNewIntent and from install() on a cold start. */
    public static void handleIntent(Activity activity, Intent intent) {
        if (activity == null || intent == null) {
            return;
        }

        Uri data = intent.getData();
        boolean requested = data != null
                && "com.locket.locket".equals(data.getScheme())
                && "x".equals(data.getHost())
                && "/extras".equals(data.getPath());
        if (!requested) {
            return;
        }

        // Clear the synthetic URL before MainActivity.onNewIntent calls super,
        // so React Native's Linking module does not also process it.
        intent.setData(null);
        intent.setAction(null);
        show(activity);
    }

    /** Shows the menu unless a dialog for this activity is already open. */
    public static void show(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        LocketSettings.init(activity);

        LocketExtraDialog current = dialogRef.get();
        if (current != null && current.isShowing()) {
            return;
        }
        LocketLogger.d("LocketExtra", "Opened the Extra menu");

        LocketExtraDialog dialog = new LocketExtraDialog(activity);
        dialog.setOnDismissListener(ignored -> {
            if (dialogRef.get() == dialog) {
                dialogRef.clear();
            }
        });
        dialogRef = new WeakReference<>(dialog);
        try {
            dialog.show();
        } catch (RuntimeException ignored) {
            dialogRef.clear();
        }
    }

    /** Removes the shortcut published by older builds of this bundle. */
    private static void removeLegacyShortcut(Context context) {
        ShortcutManager manager = context.getSystemService(ShortcutManager.class);
        if (manager == null) {
            return;
        }
        try {
            manager.removeDynamicShortcuts(Collections.singletonList(LEGACY_SHORTCUT_ID));
        } catch (RuntimeException ignored) {
            // The shortcut was already gone, or the launcher does not support them.
        }
    }
}
