package me.toidicakhia.extension.calc991;

import android.util.Log;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Restores the PairIP VM state that the startup program would normally build.
 *
 * <p>The patch bakes the 1,475 VM-populated strings into the dex as static
 * field initial values, so the only runtime state left is the 16 reflective
 * {@link Method} handles. They point at the VM-generated bridge classes
 * ({@code ...$c20200603xx}), shipped as an extra extension dex so they
 * resolve through the app class loader.</p>
 */
public final class Calc991Helper {

    private static final String TAG = "Calc991";

    private static final String HOLDER_QDQSZKKO = "ygffpsehbd.yc.Hghb.qdqszkKo";
    private static final String HOLDER_FEBABD = "ygffpsehbd.vs0.st.fEbabd";
    private static final String HOLDER_TLBS = "ygffpsehbd.fi.yPXM.tLbsDhgOWYRBPX";
    private static final String HOLDER_RWDNN = "com.iab.omid.library.fyber.processor.KgGJ.rWDNN";

    private static volatile boolean initialized;

    private Calc991Helper() {}

    /**
     * Binds the 16 reflective lifecycle handles. Idempotent; called from
     * {@code StartupLauncher.launch()} and from the stubbed
     * {@code SignatureCheck.verifyIntegrity()}.
     */
    public static void initVmState() {
        if (initialized) {
            return;
        }
        synchronized (Calc991Helper.class) {
            if (initialized) {
                return;
            }
            ClassLoader loader = Calc991Helper.class.getClassLoader();
            boolean allBound = true;

            allBound &= bind(loader, HOLDER_QDQSZKKO, "TSEiOlen",
                    "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity$c2020060320", "onResume", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity");
            allBound &= bind(loader, HOLDER_QDQSZKKO, "lYNa",
                    "advanced.scientific.calculator.calc991.plus.main.GlobalClustererRowShapeEmphasizerActivity$c2020060318", "onStart", "advanced.scientific.calculator.calc991.plus.main.GlobalClustererRowShapeEmphasizerActivity");
            allBound &= bind(loader, HOLDER_QDQSZKKO, "mrhiUTpdbVAVwap",
                    "com.google.firebase.auth.internal.GenericIdpActivity$c2020060318", "onResume", "com.google.firebase.auth.internal.GenericIdpActivity");
            allBound &= bind(loader, HOLDER_QDQSZKKO, "ufRLN",
                    "advanced.scientific.calculator.calc991.plus.main.GlobalClustererRowShapeEmphasizerActivity$c2020060317", "onCreate", "advanced.scientific.calculator.calc991.plus.main.GlobalClustererRowShapeEmphasizerActivity", "android.os.Bundle");

            allBound &= bind(loader, HOLDER_FEBABD, "jSG",
                    "com.google.android.gms.auth.api.signin.RevocationBoundService$c2020060317", "onBind", "com.google.android.gms.auth.api.signin.RevocationBoundService", "android.content.Intent");

            allBound &= bind(loader, HOLDER_TLBS, "Kaaurz",
                    "com.google.firebase.auth.internal.RecaptchaActivity$c2020060318", "onResume", "com.google.firebase.auth.internal.RecaptchaActivity");
            allBound &= bind(loader, HOLDER_TLBS, "Ojaz",
                    "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity$c2020060319", "onPause", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity");
            allBound &= bind(loader, HOLDER_TLBS, "gpxzMZXAHHv",
                    "advanced.scientific.calculator.calc991.plus.PatternEvaluatorMacroTextAdminister$c2020060317", "onCreate", "advanced.scientific.calculator.calc991.plus.PatternEvaluatorMacroTextAdminister");
            allBound &= bind(loader, HOLDER_TLBS, "rxiWkystXLxKss",
                    "loggerzipper.partitioner.refereeresumer.BackgroundSelectorActivity$c2020060317", "onCreate", "loggerzipper.partitioner.refereeresumer.BackgroundSelectorActivity", "android.os.Bundle");
            allBound &= bind(loader, HOLDER_TLBS, "tGdOOHocjISTU",
                    "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity$c2020060317", "onCreate", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity", "android.os.Bundle");
            allBound &= bind(loader, HOLDER_TLBS, "uBQodbKVhQ",
                    "com.google.firebase.auth.internal.RecaptchaActivity$c2020060317", "onCreate", "com.google.firebase.auth.internal.RecaptchaActivity", "android.os.Bundle");

            allBound &= bind(loader, HOLDER_RWDNN, "GlEaWoZCtYy",
                    "checksumkeyboard.brokercursor.ArbitratorSelectorSpeakerSignerArrangerActivity$c2020060317", "onCreate", "checksumkeyboard.brokercursor.ArbitratorSelectorSpeakerSignerArrangerActivity", "android.os.Bundle");
            allBound &= bind(loader, HOLDER_RWDNN, "XxTzTzfLzfbmq",
                    "com.google.firebase.auth.internal.GenericIdpActivity$c2020060317", "onCreate", "com.google.firebase.auth.internal.GenericIdpActivity", "android.os.Bundle");
            allBound &= bind(loader, HOLDER_RWDNN, "YkVoTyQrXExROdd",
                    "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity$c2020060322", "onStop", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity");
            allBound &= bind(loader, HOLDER_RWDNN, "dYIcIalhyNyzLq",
                    "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity$c2020060318", "onDestroy", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity");
            allBound &= bind(loader, HOLDER_RWDNN, "vFzYIZkN",
                    "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity$c2020060321", "onStart", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity");

            if (allBound) {
                initialized = true;
            }
        }
    }

    private static boolean bind(ClassLoader loader, String holder, String fieldName, String bridgeClass,
            String methodName, String... parameterTypes) {
        try {
            Class<?>[] parameters = new Class<?>[parameterTypes.length];
            for (int i = 0; i < parameterTypes.length; i++) {
                parameters[i] = Class.forName(parameterTypes[i], false, loader);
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
}
