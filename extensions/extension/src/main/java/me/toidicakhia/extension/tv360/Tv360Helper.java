package me.toidicakhia.extension.tv360;

import android.app.Activity;
import android.util.Log;
import android.view.WindowManager;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Restores the PairIP VM state that the startup program would normally build.
 *
 * <p>The patch bakes the 1,553 VM-populated strings into the dex as static
 * field initial values, so the only runtime state left is the 20 reflective
 * {@link Method} handles. They point at the VM-generated bridge classes
 * ({@code ...$c20200603xx}), shipped as an extra extension dex so they
 * resolve through the app class loader.</p>
 */
public final class Tv360Helper {

    private static final String TAG = "Tv360Helper";

    private static final String HOLDER_RWBR = "com.viettel.tv360.ui.download.Rwbr.kqjxQmykWYH";
    private static final String HOLDER_WIINVENT = "tv.wiinvent.wiinventsdk.cache.Am.LJoNkptcs";
    private static final String HOLDER_GMS = "com.google.android.gms.signin.internal.GKHr.PcyVhxFf";
    private static final String HOLDER_IMAGEPICKER = "com.github.dhaval2404.imagepicker.IV.XTtJiy";

    private static volatile boolean initialized;

    private Tv360Helper() {}

    /**
     * Binds the 20 reflective lifecycle handles. Idempotent; called from
     * {@code StartupLauncher.launch()} and from the stubbed
     * {@code SignatureCheck.verifyIntegrity()}.
     */
    public static void initVmState() {
        if (initialized) {
            return;
        }
        synchronized (Tv360Helper.class) {
            if (initialized) {
                return;
            }
            ClassLoader loader = Tv360Helper.class.getClassLoader();
            boolean allBound = true;

            allBound &= bind(loader, HOLDER_WIINVENT, "hLoT",
                    "com.viettel.tv360.App$c2020060317", "onCreate", "com.viettel.tv360.App");

            allBound &= bind(loader, HOLDER_RWBR, "pVjcOHLcu",
                    "com.viettel.tv360.ui.login.SplashActivity$c2020060317", "onCreate",
                    "com.viettel.tv360.ui.login.SplashActivity", "android.os.Bundle");
            allBound &= bind(loader, HOLDER_RWBR, "VbuAzMt",
                    "com.viettel.tv360.ui.login.SplashActivity$c2020060318", "onDestroy",
                    "com.viettel.tv360.ui.login.SplashActivity");

            allBound &= bind(loader, HOLDER_WIINVENT, "Vul",
                    "com.viettel.tv360.ui.home.HomeBoxActivity$c2020060317", "onCreate",
                    "com.viettel.tv360.ui.home.HomeBoxActivity", "android.os.Bundle");
            allBound &= bind(loader, HOLDER_RWBR, "FjQQsZgZmiFhBp",
                    "com.viettel.tv360.ui.home.HomeBoxActivity$c2020060318", "onDestroy",
                    "com.viettel.tv360.ui.home.HomeBoxActivity");
            allBound &= bind(loader, HOLDER_IMAGEPICKER, "QNnOGPN",
                    "com.viettel.tv360.ui.home.HomeBoxActivity$c2020060319", "onPause",
                    "com.viettel.tv360.ui.home.HomeBoxActivity");
            allBound &= bind(loader, HOLDER_IMAGEPICKER, "YRWxZbnZGd",
                    "com.viettel.tv360.ui.home.HomeBoxActivity$c2020060320", "onResume",
                    "com.viettel.tv360.ui.home.HomeBoxActivity");
            allBound &= bind(loader, HOLDER_GMS, "bKPnvPLLk",
                    "com.viettel.tv360.ui.home.HomeBoxActivity$c2020060321", "onStart",
                    "com.viettel.tv360.ui.home.HomeBoxActivity");
            allBound &= bind(loader, HOLDER_GMS, "FPSsgBTbuHdxS",
                    "com.viettel.tv360.ui.home.HomeBoxActivity$c2020060322", "onStop",
                    "com.viettel.tv360.ui.home.HomeBoxActivity");

            allBound &= bind(loader, HOLDER_RWBR, "EBeGZitjsBFt",
                    "com.viettel.tv360.ui.download.DownloadService$c2020060319", "onCreate",
                    "com.viettel.tv360.ui.download.DownloadService");
            allBound &= bind(loader, HOLDER_RWBR, "hAqdMHagWXHei",
                    "com.viettel.tv360.ui.download.DownloadService$c2020060317", "onBind",
                    "com.viettel.tv360.ui.download.DownloadService", "android.content.Intent");
            allBound &= bind(loader, HOLDER_WIINVENT, "evMsj",
                    "com.viettel.tv360.ui.download.DownloadService$c2020060318", "onStartCommand",
                    "com.viettel.tv360.ui.download.DownloadService", "android.content.Intent", "int", "int");
            allBound &= bind(loader, HOLDER_IMAGEPICKER, "kExOsyW",
                    "com.viettel.tv360.ui.download.DownloadService$c2020060320", "onDestroy",
                    "com.viettel.tv360.ui.download.DownloadService");

            allBound &= bind(loader, HOLDER_IMAGEPICKER, "yrLL",
                    "com.viettel.tv360.cast.ExpandedControlsActivity$c2020060317", "onCreate",
                    "com.viettel.tv360.cast.ExpandedControlsActivity", "android.os.Bundle");
            allBound &= bind(loader, HOLDER_IMAGEPICKER, "FJyVbkvgBXCUMdB",
                    "com.google.android.gms.auth.api.signin.RevocationBoundService$c2020060317", "onBind",
                    "com.google.android.gms.auth.api.signin.RevocationBoundService", "android.content.Intent");

            allBound &= bind(loader, HOLDER_WIINVENT, "KvkGkiw",
                    "com.facebook.CustomTabActivity$c2020060317", "onCreate",
                    "com.facebook.CustomTabActivity", "android.os.Bundle");
            allBound &= bind(loader, HOLDER_WIINVENT, "GDOjctNMNbDC",
                    "com.facebook.CustomTabActivity$c2020060318", "onDestroy",
                    "com.facebook.CustomTabActivity");

            allBound &= bind(loader, HOLDER_WIINVENT, "wKyaHNlBEkx",
                    "com.canhub.cropper.CropImageActivity$c2020060317", "onCreate",
                    "com.canhub.cropper.CropImageActivity", "android.os.Bundle");
            allBound &= bind(loader, HOLDER_RWBR, "abrNgHXg",
                    "com.canhub.cropper.CropImageActivity$c2020060318", "onStart",
                    "com.canhub.cropper.CropImageActivity");
            allBound &= bind(loader, HOLDER_WIINVENT, "GulIv",
                    "com.canhub.cropper.CropImageActivity$c2020060319", "onStop",
                    "com.canhub.cropper.CropImageActivity");

            if (allBound) {
                initialized = true;
            }
        }
    }

    /** Keeps the screen on while the home/player activity is in the foreground. */
    public static void keepScreenOn(Activity activity) {
        if (activity == null) {
            return;
        }
        try {
            if (activity.getWindow() != null) {
                activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean bind(ClassLoader loader, String holder, String fieldName, String bridgeClass,
            String methodName, String... parameterTypes) {
        try {
            Class<?>[] parameters = new Class<?>[parameterTypes.length];
            for (int i = 0; i < parameterTypes.length; i++) {
                parameters[i] = resolveParam(loader, parameterTypes[i]);
            }
            Method method = Class.forName(bridgeClass, false, loader).getDeclaredMethod(methodName, parameters);
            method.setAccessible(true);
            Field field = Class.forName(holder, false, loader).getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(null, method);
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "Could not bind " + holder + "." + fieldName, t);
            return false;
        }
    }

    private static Class<?> resolveParam(ClassLoader loader, String name) throws ClassNotFoundException {
        switch (name) {
            case "boolean":
                return boolean.class;
            case "byte":
                return byte.class;
            case "char":
                return char.class;
            case "short":
                return short.class;
            case "int":
                return int.class;
            case "long":
                return long.class;
            case "float":
                return float.class;
            case "double":
                return double.class;
            default:
                return Class.forName(name, false, loader);
        }
    }
}
