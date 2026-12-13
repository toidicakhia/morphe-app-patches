package me.toidicakhia.extension.locket.lock;

import android.app.Activity;
import android.app.Application;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;

import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.debug.LocketLogger;

/**
 * Optional app lock: after the configured timeout in the background,
 * Locket shows a lock screen on resume that needs fingerprint, face, or
 * the device credential. Registered from MainActivity.onCreate by the
 * App biometric lock patch; does nothing while the switch is off.
 */
public final class LocketBiometricLock {

    private static final Object TAG = new Object();
    private static boolean callbacksRegistered;
    private static volatile long lastUnlockAtMs;
    private static volatile long lastBackgroundAtMs;
    private static volatile WeakReference<Activity> lockedActivity;

    private LocketBiometricLock() {
    }

    public static void apply(Activity activity) {
        if (activity == null || Build.VERSION.SDK_INT < 28) {
            return;
        }
        synchronized (LocketBiometricLock.class) {
            if (!callbacksRegistered) {
                callbacksRegistered = true;
                activity.getApplication().registerActivityLifecycleCallbacks(
                        new Application.ActivityLifecycleCallbacks() {
                            @Override
                            public void onActivityResumed(Activity resumed) {
                                lockIfTimedOut(resumed);
                            }

                            @Override
                            public void onActivityCreated(Activity a, Bundle b) {
                            }

                            @Override
                            public void onActivityStarted(Activity a) {
                            }

                            @Override
                            public void onActivityPaused(Activity a) {
                            }

                            @Override
                            public void onActivityStopped(Activity a) {
                                lastBackgroundAtMs = System.currentTimeMillis();
                            }

                            @Override
                            public void onActivitySaveInstanceState(Activity a, Bundle b) {
                            }

                            @Override
                            public void onActivityDestroyed(Activity a) {
                            }
                        });
            }
        }
        lockIfTimedOut(activity);
    }

    private static void lockIfTimedOut(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || !LocketSettings.isBiometricLockActive()) {
            return;
        }
        long timeoutMs = Math.max(0, LocketSettings.getBiometricTimeoutSec()) * 1000L;
        long now = System.currentTimeMillis();
        if (lastUnlockAtMs != 0) {
            // Only lock again after the app was actually backgrounded for
            // longer than the timeout. A resume that never backgrounded the
            // app (rotation, returning from the biometric prompt, an
            // incidental activity switch) must not re-lock mid-session.
            if (lastBackgroundAtMs == 0 || now - lastBackgroundAtMs <= timeoutMs) {
                return;
            }
        }
        if (lockedActivity != null && lockedActivity.get() == activity
                && findOverlay(activity) != null) {
            return;
        }
        showLock(activity);
    }

    private static View findOverlay(Activity activity) {
        View decor = activity.getWindow().getDecorView();
        return decor instanceof ViewGroup ? decor.findViewWithTag(TAG) : null;
    }

    private static void showLock(Activity activity) {
        lockedActivity = new WeakReference<>(activity);
        FrameLayout decor = (FrameLayout) activity.getWindow().getDecorView();
        decor.post(() -> {
            if (findOverlay(activity) != null || !LocketSettings.isBiometricLockActive()) {
                return;
            }
            LinearLayout column = new LinearLayout(activity);
            column.setOrientation(LinearLayout.VERTICAL);
            column.setGravity(Gravity.CENTER);
            column.setBackgroundColor(0xFF000000);
            float density = activity.getResources().getDisplayMetrics().density;
            column.setPadding((int) (32 * density), 0, (int) (32 * density), 0);

            TextView title = new TextView(activity);
            title.setText("Locket is locked");
            title.setTextColor(0xFFFFFFFF);
            title.setTextSize(22);
            title.setGravity(Gravity.CENTER);
            column.addView(title);

            TextView hint = new TextView(activity);
            hint.setText("Unlock with fingerprint, face, or your device PIN.");
            hint.setTextColor(0xFFAAAAAA);
            hint.setTextSize(14);
            hint.setGravity(Gravity.CENTER);
            column.addView(hint);

            Button unlock = new Button(activity);
            unlock.setText("Unlock");
            unlock.setOnClickListener(view -> prompt(activity));
            LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            buttonParams.topMargin = (int) (24 * density);
            column.addView(unlock, buttonParams);

            FrameLayout overlay = new FrameLayout(activity);
            overlay.setTag(TAG);
            overlay.addView(column, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            decor.addView(overlay, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            LocketLogger.d("LocketBiometricLock", "Lock screen shown");
            prompt(activity);
        });
    }

    private static void unlock(Activity activity) {
        lastUnlockAtMs = System.currentTimeMillis();
        lastBackgroundAtMs = 0;
        lockedActivity = new WeakReference<>(activity);
        View overlay = findOverlay(activity);
        if (overlay != null && overlay.getParent() instanceof ViewGroup) {
            ((ViewGroup) overlay.getParent()).removeView(overlay);
        }
        LocketLogger.d("LocketBiometricLock", "Unlocked");
    }

    private static void prompt(Activity activity) {
        if (Build.VERSION.SDK_INT < 28 || activity.isFinishing()) {
            return;
        }
        BiometricPrompt.Builder builder = new BiometricPrompt.Builder(activity)
                .setTitle("Unlock Locket")
                .setSubtitle("Use fingerprint, face, or device PIN");
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setAllowedAuthenticators(
                    android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK
                            | android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        } else {
            builder.setNegativeButton("Cancel", activity.getMainExecutor(),
                    (executor, click) -> {
                    });
        }
        builder.build().authenticate(new CancellationSignal(),
                activity.getMainExecutor(),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(
                            BiometricPrompt.AuthenticationResult result) {
                        activity.runOnUiThread(() -> unlock(activity));
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, CharSequence errString) {
                        LocketLogger.w("LocketBiometricLock",
                                "Auth error " + errorCode + ": " + errString);
                        // With no usable authenticator the prompt can never
                        // succeed; keeping the overlay would trap the user
                        // out of the app. Drop the lock and turn the switch
                        // off (the unlock button can retry for transient
                        // errors such as cancel or lockout).
                        // Error codes with no usable authenticator (the
                        // NONE_ENROLLED/NO_HARDWARE constants live on
                        // BiometricManager, not BiometricPrompt).
                        boolean noAuthenticator = errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE
                                || errorCode == 11 // NONE_ENROLLED
                                || errorCode == 12 // NO_HARDWARE
                                || errorCode == BiometricPrompt.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED
                                || (Build.VERSION.SDK_INT >= 30 && errorCode == 14); // NO_DEVICE_CREDENTIAL
                        if (noAuthenticator) {
                            LocketSettings.setBiometricLockEnabled(activity, false);
                            activity.runOnUiThread(() -> unlock(activity));
                        }
                    }
                });
    }
}
