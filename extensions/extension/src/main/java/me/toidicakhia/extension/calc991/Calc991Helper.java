package me.toidicakhia.extension.calc991;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.pm.InstallSourceInfo;
import android.content.pm.PackageInfo;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Map;

/**
 * Installed from StartupLauncher.launch() before the PairIP startup VM
 * program runs. The program populates the app's encrypted string constants
 * and then verifies the signing certificate and the Play installer, so it
 * must see the original values after repackaging. This helper proxies
 * IPackageManager and reports the original certificate (and the Play Store
 * as installer) for this package only. Every failure is swallowed: a broken
 * spoof must never take the app down during class initialization.
 */
public class Calc991Helper {

    private static final String PACKAGE_NAME = "advanced.scientific.calculator.calc991.plus";
    private static final String INSTALLER = "com.android.vending";
    private static final String TAG = "Calc991";
    private static volatile boolean installed = false;
    private static Object packageManagerProxy = null;
    private static boolean startupLaunched = false;
    private static volatile boolean diagnosticsInstalled = false;
    private static final boolean THROW_ON_REDIRECT = true;
    private static int pmLogCount = 0;

    private static final String ORIGINAL_CERT_HEX =
            "3082058830820370a00302010202146b771404c07d9614d012e69a38c6a9851036be0c300d06092a864886f70d01010b05003074310b3009060355040613025553311330110603550408130a43616c69666f726e6961311630140603550407130d4d6f756e7461696e205669657731143012060355040a130b476f6f676c6520496e632e3110300e060355040b1307416e64726f69643110300e06035504031307416e64726f69643020170d3230303530323035303631385a180f32303530303530323035303631385a3074310b3009060355040613025553311330110603550408130a43616c69666f726e6961311630140603550407130d4d6f756e7461696e205669657731143012060355040a130b476f6f676c6520496e632e3110300e060355040b1307416e64726f69643110300e06035504031307416e64726f696430820222300d06092a864886f70d01010105000382020f003082020a0282020100a174ff721f62ceb7e676fcc5649b9ec55e81333b555a34b5a1d0eae447051e088c7a8fb48f1b1d2367b411316697e5b882f9c1b8c5060bb6a565b6283148d693bedb0585dcacf972c851664d1e50a58169152bff6c066f6d35981806cb76610b4b4726e404a51de4826fd50ba882dd95ae87bf637f106d93a5d35ec7b0d565959ba51858880f07fb0522b9d58d58f128a0ef1321755d7350f513d71c359192bf66216504856196d69948a4065eb6cb4e5ca614c65f6251f7cfd2a8cc2b4a095f907c9ea9e51e8d0947f2415a69510d8cbd34fead14dff336a6306e25890827d1288a2fb9d062ea69f8e00cb3f8872118bf559cb74ca3072b018835ea34fd323ea0ef370ba6fb399682eff5ef5b986253260089b790de3095c1f7be3cf7aef2e77dcac0bdc2344e4d94af164c8a62ba4194db282882fd143849a452b8fdacc42337349a25c2921d7ef8128057f2ab0fe21f93540f0dea32772a82f708f44fef563cbb36641ae7e4957f7a7f2e9686274fd65a7f0bc88b6a90b37c6194ce477f1dca20eed7341a7cfd87c1756cb1a372909d219fec7e0c15b65a3a2c2a968bbcea33325dbf16a64907f3ea3ad07cee4ee7a0d9a5f2613edfd2a1020a37ab9cd9e0156762d0064a45f3fe9d9099a02014d2e3e409a7274e859838492e4aca40cddf844bc9d1c085dd08a67785a81a930643d3c0055451dcf6a791943a0ccd87e8670203010001a310300e300c0603551d13040530030101ff300d06092a864886f70d01010b0500038202010092f604982ebc4f3048de3eea4484de6580333d17de211ccc699ba340fa5814a4eb2033fa07ea29e0f912d104a480c4a5ba37e9f90787a67da2dbee7158cc62aec5deb6295e13efe6aae983fbe92b271600451c5b739473732947c7911977c795dda378c6f080e36f419465f3662f302854cf7bc6267770c44967eacd754962049ab82aa9628a3da553773f8c84bace8ff99d8b33f9d787958181b6228b875a07b9df10a40ea5f41d52937af38716ff9b55f2c06b85028e3a9276a5a32adae9250ef0600698971cb886ae6a00c0357de186410e371924b2937336f45934f6acb30c3f8e4b7d8ebb609192e71862054898a9f1d72ed4b7ee130637dc0892196c1ffa43f8fede8712cc1348f5f18fc187da468e332268edff315dc19aa42267928da724db18f9eeefbcb0d3f75fdcbd843069b532bcda551611f694a0018eb3c4f412f25f8ad2dcdab99e143da98f8d525bac6f0d33d0c3f7d4da51d2c519ca75d61e2f12e9ff1f61505077081a4d953daa6c8d3b941cb34ba99e3c7fbed009eb6c64d14491f14e4b289082444bcdfac4f99c0b0dee0d4edd3513a29d6db4d380f073559e5197618616e0abae3952c249615bcaf116414797b2ec24a322187536a32119eea2db8fe956f09fb9acf4d00208d6b70ac63ad3e226cc9def41cae9e120e20db1066067a5c294981ee51e54cc0776abe1aab4081b54a8dd6a023b588994";

    private static volatile boolean vmStateReady = false;

    /**
     * Restores the runtime state that the PairIP startup VM would normally
     * populate before the first activity launches. The static strings are
     * baked into the dex as field initial values; this method only rebuilds
     * the 16 reflective Method handles that lived in the VM-generated
     * bridge classes shipped as an extra extension dex.
     */
    public static void initVmState() {
        if (vmStateReady) {
            return;
        }
        synchronized (Calc991Helper.class) {
            if (vmStateReady) {
                return;
            }
            ClassLoader cl = Calc991Helper.class.getClassLoader();
            setReflectMethod(cl, "com.fyber.inneractive.sdk.player.ui.remote.XLcs.DCAvK", "XrerexyDxwCtthG", "com.google.firebase.auth.internal.RecaptchaActivity$c2020060317", "onCreate", "com.google.firebase.auth.internal.RecaptchaActivity", "android.os.Bundle");
            setReflectMethod(cl, "com.fyber.inneractive.sdk.player.ui.remote.XLcs.DCAvK", "afx", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity$c2020060322", "onStop", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity");
            setReflectMethod(cl, "com.fyber.inneractive.sdk.player.ui.remote.XLcs.DCAvK", "cMkFzFarkYCA", "advanced.scientific.calculator.calc991.plus.PatternEvaluatorMacroTextAdminister$c2020060317", "onCreate", "advanced.scientific.calculator.calc991.plus.PatternEvaluatorMacroTextAdminister");
            setReflectMethod(cl, "com.fyber.inneractive.sdk.player.ui.remote.XLcs.DCAvK", "rjA", "loggerzipper.partitioner.refereeresumer.BackgroundSelectorActivity$c2020060317", "onCreate", "loggerzipper.partitioner.refereeresumer.BackgroundSelectorActivity", "android.os.Bundle");
            setReflectMethod(cl, "com.fyber.inneractive.sdk.player.ui.remote.XLcs.DCAvK", "xFiue", "com.google.firebase.auth.internal.RecaptchaActivity$c2020060318", "onResume", "com.google.firebase.auth.internal.RecaptchaActivity");
            setReflectMethod(cl, "ygffpsehbd.b80.Zkw.CmSULAnHQEaSl", "dJHbsCzKloJ", "com.google.android.gms.auth.api.signin.RevocationBoundService$c2020060317", "onBind", "com.google.android.gms.auth.api.signin.RevocationBoundService", "android.content.Intent");
            setReflectMethod(cl, "ygffpsehbd.b80.Zkw.CmSULAnHQEaSl", "nAxJYWJYsrFb", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity$c2020060317", "onCreate", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity", "android.os.Bundle");
            setReflectMethod(cl, "ygffpsehbd.b80.Zkw.CmSULAnHQEaSl", "ssr", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity$c2020060320", "onResume", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity");
            setReflectMethod(cl, "ygffpsehbd.f2.SRI.cDfIPPCvFaRjki", "ACeeAFwyRS", "com.google.firebase.auth.internal.GenericIdpActivity$c2020060318", "onResume", "com.google.firebase.auth.internal.GenericIdpActivity");
            setReflectMethod(cl, "ygffpsehbd.f2.SRI.cDfIPPCvFaRjki", "CwNabIK", "advanced.scientific.calculator.calc991.plus.main.GlobalClustererRowShapeEmphasizerActivity$c2020060318", "onStart", "advanced.scientific.calculator.calc991.plus.main.GlobalClustererRowShapeEmphasizerActivity");
            setReflectMethod(cl, "ygffpsehbd.f2.SRI.cDfIPPCvFaRjki", "bzkqreLMBojrKj", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity$c2020060318", "onDestroy", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity");
            setReflectMethod(cl, "ygffpsehbd.f2.SRI.cDfIPPCvFaRjki", "vnyZbzlbffY", "advanced.scientific.calculator.calc991.plus.main.GlobalClustererRowShapeEmphasizerActivity$c2020060317", "onCreate", "advanced.scientific.calculator.calc991.plus.main.GlobalClustererRowShapeEmphasizerActivity", "android.os.Bundle");
            setReflectMethod(cl, "ygffpsehbd.f2.SRI.cDfIPPCvFaRjki", "wVoyHZ", "com.google.firebase.auth.internal.GenericIdpActivity$c2020060317", "onCreate", "com.google.firebase.auth.internal.GenericIdpActivity", "android.os.Bundle");
            setReflectMethod(cl, "ygffpsehbd.z00.Yr.QYqwpcaituI", "EbFyuWKvOBfm", "advanced.scientific.calculator.calc991.plus.main.GlobalClustererRowShapeEmphasizerActivity$c2020060319", "onStop", "advanced.scientific.calculator.calc991.plus.main.GlobalClustererRowShapeEmphasizerActivity");
            setReflectMethod(cl, "ygffpsehbd.z00.Yr.QYqwpcaituI", "PYSDHwyZa", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity$c2020060321", "onStart", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity");
            setReflectMethod(cl, "ygffpsehbd.z00.Yr.QYqwpcaituI", "vTFNtl", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity$c2020060319", "onPause", "advanced.scientific.calculator.calc991.plus.main.BoardCameraActivity");
            vmStateReady = true;
        }
    }

    private static void setReflectMethod(ClassLoader cl, String holder, String fieldName, String decl, String methodName, String... paramNames) {
        try {
            Class<?>[] params = new Class<?>[paramNames.length];
            for (int i = 0; i < paramNames.length; i++) {
                params[i] = Class.forName(paramNames[i], false, cl);
            }
            Method method = Class.forName(decl, false, cl).getDeclaredMethod(methodName, params);
            method.setAccessible(true);
            Field field = Class.forName(holder, false, cl).getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(null, method);
        } catch (Throwable t) {
            Log.e(TAG, "initVmState failed for " + holder + "." + fieldName, t);
        }
    }

    public static void init() {
        if (installed) {
            return;
        }
        synchronized (Calc991Helper.class) {
            if (installed) {
                return;
            }
            doInit();
            installed = packageManagerProxy != null;
        }
    }

    private static void doInit() {
        installDiagnostics();
        try {
            try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    org.lsposed.hiddenapibypass.HiddenApiBypass.addHiddenApiExemptions("L");
                }
            } catch (Throwable t) {
                Log.e(TAG, "HiddenApiBypass failed", t);
            }

            Class<?> activityThreadClass = Class.forName("android.app.ActivityThread");
            Field sPackageManagerField = activityThreadClass.getDeclaredField("sPackageManager");
            sPackageManagerField.setAccessible(true);

            Object currentPackageManager = sPackageManagerField.get(null);
            if (currentPackageManager == null) {
                Method getPackageManagerMethod = activityThreadClass.getDeclaredMethod("getPackageManager");
                getPackageManagerMethod.setAccessible(true);
                getPackageManagerMethod.invoke(null);
                currentPackageManager = sPackageManagerField.get(null);
            }
            Log.i(TAG, "doInit sPackageManager=" + (currentPackageManager == null
                    ? "null" : currentPackageManager.getClass().getName()));
            if (currentPackageManager == null) {
                return;
            }

            final Object originalPackageManager = currentPackageManager;
            Class<?> iPackageManagerClass = Class.forName("android.content.pm.IPackageManager");
            final Object proxy = Proxy.newProxyInstance(
                    iPackageManagerClass.getClassLoader(),
                    new Class<?>[]{iPackageManagerClass},
                    new InvocationHandler() {
                        @Override
                        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                            String methodName = method.getName();
                            boolean forThisPackage = args != null && args.length > 0
                                    && PACKAGE_NAME.equals(args[0]);
                            boolean diagnosticMethod = methodName.contains("PackageInfo")
                                    || methodName.contains("Package")
                                    || methodName.contains("Install")
                                    || methodName.contains("Sign")
                                    || methodName.contains("ApplicationInfo")
                                    || methodName.contains("Permission");
                            boolean logCall = diagnosticMethod && args != null && args.length > 0
                                    && pmLogCount < 400;
                            if (logCall) {
                                pmLogCount++;
                                Object first = args[0];
                                String firstText = first == null ? "null"
                                        : (first instanceof String ? (String) first
                                        : first.getClass().getName() + ":" + first);
                                Log.i(TAG, "PM " + methodName + "(" + firstText + ")");
                            }
                            if (forThisPackage) {
                                if ("getPackageInfo".equals(methodName)
                                        || "getPackageInfoAsUser".equals(methodName)) {
                                    PackageInfo info = (PackageInfo) invokeOriginal(originalPackageManager, method, args);
                                    if (info != null) {
                                        spoofSignature(info);
                                        Log.i(TAG, "PM getPackageInfo -> sigs="
                                                + (info.signatures == null ? "null" : info.signatures.length)
                                                + " signingInfo=" + info.signingInfo);
                                    }
                                    return info;
                                }
                                if ("getInstallSourceInfo".equals(methodName)) {
                                    Object spoofed = makeInstallSourceInfo(originalPackageManager, method, args);
                                    if (spoofed != null) {
                                        Log.i(TAG, "PM getInstallSourceInfo -> "
                                                + getInstallingPackageName(spoofed));
                                        return spoofed;
                                    }
                                } else if ("getInstallerPackageName".equals(methodName)
                                        || "getInitiatingPackageName".equals(methodName)) {
                                    Log.i(TAG, "PM " + methodName + " -> " + INSTALLER);
                                    return INSTALLER;
                                }
                            }
                            return invokeOriginal(originalPackageManager, method, args);
                        }
                    });

            packageManagerProxy = proxy;
            sPackageManagerField.set(null, proxy);
            Log.i(TAG, "doInit PM proxy installed");

            try {
                Class<?> serviceManagerClass = Class.forName("android.os.ServiceManager");
                Field sCacheField = serviceManagerClass.getDeclaredField("sCache");
                sCacheField.setAccessible(true);
                @SuppressWarnings("unchecked")
                Map<String, android.os.IBinder> sCache =
                        (Map<String, android.os.IBinder>) sCacheField.get(null);
                final android.os.IBinder originalBinder =
                        (android.os.IBinder) serviceManagerClass.getMethod("getService", String.class).invoke(null, "package");
                if (originalBinder != null && sCache != null) {
                    android.os.IBinder proxiedBinder = (android.os.IBinder) Proxy.newProxyInstance(
                            android.os.IBinder.class.getClassLoader(),
                            new Class<?>[]{android.os.IBinder.class},
                            new InvocationHandler() {
                                @Override
                                public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                                    if ("queryLocalInterface".equals(method.getName())) {
                                        return packageManagerProxy;
                                    }
                                    return invokeOriginal(originalBinder, method, args);
                                }
                            });
                    sCache.put("package", proxiedBinder);
                }
            } catch (Throwable t) {
                Log.e(TAG, "doInit ServiceManager hook failed", t);
            }
        } catch (Throwable t) {
            Log.e(TAG, "doInit failed", t);
        }
    }

    /**
     * Diagnostic instrumentation kept in the patch while the PairIP VM
     * failure path is being narrowed down. It logs uncaught exceptions and,
     * when the process starts exiting (System.exit / Process.killProcess),
     * dumps the stacks of the interesting threads; the thread parked inside
     * Runtime.exit shows the caller.
     */
    private static void installDiagnostics() {
        if (diagnosticsInstalled) {
            return;
        }
        diagnosticsInstalled = true;
        try {
            final Thread.UncaughtExceptionHandler previous =
                    Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
                @Override
                public void uncaughtException(Thread thread, Throwable throwable) {
                    Log.e(TAG, "UNCAUGHT in " + thread.getName(), throwable);
                    if (previous != null) {
                        previous.uncaughtException(thread, throwable);
                    }
                }
            });
        } catch (Throwable ignored) {
        }
        try {
            Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
                @Override
                public void run() {
                    Log.e(TAG, "PROCESS EXITING");
                    try {
                        for (Map.Entry<Thread, StackTraceElement[]> entry
                                : Thread.getAllStackTraces().entrySet()) {
                            Thread thread = entry.getKey();
                            if (thread == Thread.currentThread()) {
                                continue;
                            }
                            StackTraceElement[] stack = entry.getValue();
                            if (!interestingThread(thread, stack)) {
                                continue;
                            }
                            Log.e(TAG, "THREAD " + thread.getName() + " state=" + thread.getState());
                            for (StackTraceElement element : stack) {
                                Log.e(TAG, "  at " + element);
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }, "Calc991-exit-watch"));
        } catch (Throwable ignored) {
        }
    }

    private static boolean interestingThread(Thread thread, StackTraceElement[] stack) {
        if ("main".equals(thread.getName())) {
            return true;
        }
        for (StackTraceElement element : stack) {
            String text = element.toString();
            if (text.contains("System.exit")
                    || text.contains("Runtime.exit")
                    || text.contains("killProcess")
                    || text.contains("VMRunner")
                    || text.contains("pairip")) {
                return true;
            }
        }
        return false;
    }

    public static void onInvoke(String program) {
        Log.i(TAG, "VMRunner.invoke(" + program + ")");
    }

    public static void onVmMethod(String method) {
        Log.i(TAG, "VMRunner.method " + method);
    }

    /**
     * Invoked from the patched VMRunner.setContext(). The PairIP startup VM
     * program runs from a static initializer, before Application
     * .attachBaseContext(), and InitContextProvider creates a bare app
     * context for it. The program resolves the Play installer/signature
     * through that context and, on failure, calls Context.startActivity()
     * with an ACTION_VIEW Play Store intent (InitContextProvider even
     * installs a dummy Instrumentation so this works outside an Activity).
     * Wrapping the context closes that last channel: store redirects are
     * dropped before they reach the system, and the cached
     * ApplicationPackageManager gets the spoofing IPackageManager as well
     * (its mPM field is captured at construction and ignores the
     * ActivityThread.sPackageManager replacement otherwise).
     */
    public static Context onSetContext(Context context) {
        try {
            Log.i(TAG, "setContext: " + (context == null ? "null" : context.getClass().getName()));
            init();
            patchPackageManagerInstance(context);
            return wrapContext(context);
        } catch (Throwable ignored) {
            // A broken sandbox must never take down class initialization.
            return context;
        }
    }

    public static Context wrapContext(Context context) {
        if (context == null || context instanceof SandboxContext) {
            return context;
        }
        try {
            return new SandboxContext(context);
        } catch (Throwable ignored) {
            return context;
        }
    }

    /** Replaces mPM in the already-created ApplicationPackageManager. */
    private static void patchPackageManagerInstance(Context context) {
        if (context == null || packageManagerProxy == null) {
            return;
        }
        try {
            Object pm = context.getPackageManager();
            if (pm == null) {
                return;
            }
            Field field = Class.forName("android.app.ApplicationPackageManager")
                    .getDeclaredField("mPM");
            field.setAccessible(true);
            field.set(pm, packageManagerProxy);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Context given to PairIP only. Everything not overridden falls through
     * to the real base context, so VMRunner can still open the APK asset and
     * read package metadata. The Play Store redirect channel is closed.
     */
    private static final class SandboxContext extends ContextWrapper {
        private final java.util.Set<String> logged = new java.util.HashSet<>();

        SandboxContext(Context base) {
            super(base);
        }

        private void logOnce(String name) {
            try {
                if (logged.add(name)) {
                    Log.i(TAG, "Sandbox." + name);
                }
            } catch (Throwable ignored) {
            }
        }

        @Override
        public Context getApplicationContext() {
            // Do not let PairIP escape to the real Application instance.
            logOnce("getApplicationContext");
            return this;
        }

        @Override
        public android.content.pm.PackageManager getPackageManager() {
            logOnce("getPackageManager");
            return super.getPackageManager();
        }

        @Override
        public android.content.pm.ApplicationInfo getApplicationInfo() {
            logOnce("getApplicationInfo");
            try {
                android.content.pm.ApplicationInfo info = super.getApplicationInfo();
                if (info != null) {
                    Log.i(TAG, "Sandbox.sourceDir=" + info.sourceDir + " pkg=" + info.packageName);
                }
                return info;
            } catch (Throwable t) {
                return null;
            }
        }

        @Override
        public String getPackageName() {
            logOnce("getPackageName");
            return super.getPackageName();
        }

        @Override
        public String getPackageCodePath() {
            logOnce("getPackageCodePath");
            String path = super.getPackageCodePath();
            Log.i(TAG, "Sandbox.packageCodePath=" + path);
            return path;
        }

        @Override
        public String getPackageResourcePath() {
            logOnce("getPackageResourcePath");
            String path = super.getPackageResourcePath();
            Log.i(TAG, "Sandbox.packageResourcePath=" + path);
            return path;
        }

        @Override
        public android.content.res.AssetManager getAssets() {
            logOnce("getAssets");
            return super.getAssets();
        }

        @Override
        public android.content.res.Resources getResources() {
            logOnce("getResources");
            return super.getResources();
        }

        @Override
        public android.content.ContentResolver getContentResolver() {
            logOnce("getContentResolver");
            return super.getContentResolver();
        }

        @Override
        public ClassLoader getClassLoader() {
            logOnce("getClassLoader");
            return super.getClassLoader();
        }

        @Override
        public java.io.File getFilesDir() {
            logOnce("getFilesDir");
            return super.getFilesDir();
        }

        @Override
        public java.io.File getCacheDir() {
            logOnce("getCacheDir");
            return super.getCacheDir();
        }

        @Override
        public java.io.File getDataDir() {
            logOnce("getDataDir");
            return super.getDataDir();
        }

        @Override
        public java.io.File getNoBackupFilesDir() {
            logOnce("getNoBackupFilesDir");
            return super.getNoBackupFilesDir();
        }

        @Override
        public java.io.File getExternalFilesDir(String type) {
            logOnce("getExternalFilesDir");
            return super.getExternalFilesDir(type);
        }

        @Override
        public java.io.File getObbDir() {
            logOnce("getObbDir");
            return super.getObbDir();
        }

        @Override
        public android.content.SharedPreferences getSharedPreferences(String name, int mode) {
            logOnce("getSharedPreferences:" + name);
            return super.getSharedPreferences(name, mode);
        }

        @Override
        public Object getSystemService(String name) {
            logOnce("getSystemService:" + name);
            return super.getSystemService(name);
        }

        @Override
        public Context createPackageContext(String packageName, int flags)
                throws android.content.pm.PackageManager.NameNotFoundException {
            logOnce("createPackageContext:" + packageName);
            return super.createPackageContext(packageName, flags);
        }

        @Override
        public void sendBroadcast(Intent intent) {
            logOnce("sendBroadcast");
            super.sendBroadcast(intent);
        }

        @Override
        public boolean bindService(Intent service, android.content.ServiceConnection conn, int flags) {
            logOnce("bindService:" + service);
            return super.bindService(service, conn, flags);
        }

        @Override
        public boolean bindService(Intent service, int flags,
                java.util.concurrent.Executor executor, android.content.ServiceConnection conn) {
            logOnce("bindService(executor):" + service);
            return super.bindService(service, flags, executor, conn);
        }

        @Override
        public java.io.FileInputStream openFileInput(String name) throws java.io.FileNotFoundException {
            logOnce("openFileInput:" + name);
            return super.openFileInput(name);
        }

        @Override
        public java.io.FileOutputStream openFileOutput(String name, int mode)
                throws java.io.FileNotFoundException {
            logOnce("openFileOutput:" + name);
            return super.openFileOutput(name, mode);
        }

        @Override
        public void startActivity(Intent intent) {
            if (!blocked(intent)) {
                super.startActivity(intent);
            }
        }

        @Override
        public void startActivity(Intent intent, Bundle options) {
            if (!blocked(intent)) {
                super.startActivity(intent, options);
            }
        }

        @Override
        public void startActivities(Intent[] intents) {
            if (!blocked(intents)) {
                super.startActivities(intents);
            }
        }

        @Override
        public void startActivities(Intent[] intents, Bundle options) {
            if (!blocked(intents)) {
                super.startActivities(intents, options);
            }
        }

        private static boolean blocked(Intent[] intents) {
            if (intents != null) {
                for (Intent intent : intents) {
                    if (blocked(intent)) {
                        return true;
                    }
                }
            }
            return false;
        }

        private static boolean blocked(Intent intent) {
            if (intent == null) {
                return false;
            }
            Uri data = intent.getData();
            String target = data != null ? data.toString() : null;
            String pkg = intent.getPackage();
            boolean storeTarget = (pkg != null
                    && (pkg.equals("com.android.vending") || pkg.equals("com.google.android.gms")))
                    || (target != null
                    && (target.startsWith("market://") || target.contains("play.google.com")));
            // Only Play Store / market targets are blocked. Other ACTION_VIEW
            // intents are legitimate VM-implemented app code (ads, deep
            // links), and blocking them would break those features.
            if (storeTarget) {
                Log.i(TAG, "Blocked PairIP redirect: " + intent.getAction() + " " + target
                        + " pkg=" + pkg, new Throwable("blocked at"));
                if (THROW_ON_REDIRECT) {
                    // Abort the VM program instead of letting it continue into
                    // its anti-tamper path: the exception unwinds through the
                    // JNI call and is swallowed by launchStartup().
                    throw new ActivityNotFoundException("PairIP redirect blocked");
                }
                return true;
            }
            return false;
        }
    }

    /**
     * Runs the PairIP startup VM program with its license check failures
     * swallowed. The program first populates the app's encrypted string
     * constants (the app crashes without them), then verifies the
     * signature/installer. If that verification throws on a repacked APK,
     * the exception is swallowed here so startup continues; the
     * PackageManager spoof installed by init() is the first line of
     * defense, this catch is the safety net. Finally the original
     * launchCalled flag is set so the remaining launch() body skips its
     * own invoke.
     */
    public static synchronized void launchStartup() {
        Log.i(TAG, "Calc991Helper v5 active (throw+diag)");
        init();
        if (startupLaunched) {
            return;
        }
        startupLaunched = true;
        try {
            Class<?> vmRunner = Class.forName("com.pairip.VMRunner");
            String program = null;
            try {
                Field f = Class.forName("com.pairip.StartupLauncher").getDeclaredField("startupProgramName");
                f.setAccessible(true);
                program = (String) f.get(null);
            } catch (Throwable ignored) {
            }
            if (program == null) {
                program = "CwOtXTu4hWXEa2Ob";
            }
            Method invoke = vmRunner.getMethod("invoke", String.class, Object[].class);
            Log.i(TAG, "startup VM begin: " + program);
            invoke.invoke(null, program, null);
            Log.i(TAG, "startup VM end: " + program);
        } catch (Throwable t) {
            Log.e(TAG, "startup VM failed", t);
        } finally {
            try {
                Field f = Class.forName("com.pairip.StartupLauncher").getDeclaredField("launchCalled");
                f.setAccessible(true);
                f.setBoolean(null, true);
            } catch (Throwable ignored) {
            }
        }
    }

    private static Object invokeOriginal(Object target, Method method, Object[] args) throws Throwable {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getTargetException();
        }
    }

    private static Object makeInstallSourceInfo(Object originalPackageManager, Method method, Object[] args) {
        // 1) Clone the genuine install source of a Play-installed package.
        //    InstallSourceInfo carries no package name, so the object is
        //    valid for this package as-is (correct packageSource included).
        String[] candidates = {INSTALLER, "com.google.android.gms"};
        for (String pkg : candidates) {
            try {
                Object[] callArgs = args.clone();
                callArgs[0] = pkg;
                Object info = invokeOriginal(originalPackageManager, method, callArgs);
                if (info != null && INSTALLER.equals(getInstallingPackageName(info))) {
                    return info;
                }
            } catch (Throwable ignored) {
            }
        }

        // 2) Modern constructors (Android 14+):
        //    (initiating, initiatingSigningInfo, originating, installing) and
        //    (initiating, initiatingSigningInfo, originating, installing, updateOwner, packageSource)
        try {
            Constructor<InstallSourceInfo> c4 = InstallSourceInfo.class.getDeclaredConstructor(
                    String.class, SigningInfo.class, String.class, String.class);
            c4.setAccessible(true);
            return c4.newInstance(INSTALLER, null, null, INSTALLER);
        } catch (Throwable ignored) {
        }
        try {
            Constructor<InstallSourceInfo> c6 = InstallSourceInfo.class.getDeclaredConstructor(
                    String.class, SigningInfo.class, String.class, String.class, String.class, int.class);
            c6.setAccessible(true);
            // PackageInstaller.PACKAGE_SOURCE_STORE (2)
            return c6.newInstance(INSTALLER, null, null, INSTALLER, null, 2);
        } catch (Throwable ignored) {
        }

        // 3) Legacy all-String constructors (Android <= 13).
        try {
            for (Constructor<?> c : InstallSourceInfo.class.getDeclaredConstructors()) {
                Class<?>[] p = c.getParameterTypes();
                boolean allStrings = p.length >= 3;
                for (Class<?> t : p) {
                    if (t != String.class && t != int.class) {
                        allStrings = false;
                        break;
                    }
                }
                if (allStrings) {
                    c.setAccessible(true);
                    Object[] callArgs = new Object[p.length];
                    for (int i = 0; i < p.length; i++) {
                        callArgs[i] = p[i] == int.class ? 2 : INSTALLER;
                    }
                    return c.newInstance(callArgs);
                }
            }
        } catch (Throwable ignored) {
        }

        // 4) Last resort: patch the fields of the real object for this package.
        try {
            Object info = invokeOriginal(originalPackageManager, method, args);
            if (info != null) {
                setFieldIfPresent(info, "mInstallingPackageName", INSTALLER);
                setFieldIfPresent(info, "mInitiatingPackageName", INSTALLER);
                setFieldIfPresent(info, "mOriginatingPackageName", null);
                return info;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static String getInstallingPackageName(Object info) {
        try {
            return (String) info.getClass().getMethod("getInstallingPackageName").invoke(info);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void setFieldIfPresent(Object target, String name, Object value) {
        try {
            Field f = target.getClass().getDeclaredField(name);
            f.setAccessible(true);
            f.set(target, value);
        } catch (Throwable ignored) {
        }
    }

    private static void spoofSignature(PackageInfo info) {
        try {
            Signature sig = new Signature(hexToBytes(ORIGINAL_CERT_HEX));
            info.signatures = new Signature[]{sig};
            try {
                Class<?> sdClass = Class.forName("android.content.pm.SigningDetails");
                Object signingDetails = null;
                try {
                    Class<?> builderClass = Class.forName("android.content.pm.SigningDetails$Builder");
                    Object builder = builderClass.getConstructor().newInstance();
                    Method setSigs = builderClass.getDeclaredMethod("setSignatures", Signature[].class);
                    setSigs.setAccessible(true);
                    setSigs.invoke(builder, (Object) new Signature[]{sig});
                    Method setScheme = builderClass.getDeclaredMethod("setSignatureSchemeVersion", int.class);
                    setScheme.setAccessible(true);
                    setScheme.invoke(builder, 1);
                    Method buildMethod = builderClass.getDeclaredMethod("build");
                    buildMethod.setAccessible(true);
                    signingDetails = buildMethod.invoke(builder);
                } catch (Throwable t) {
                    for (Constructor<?> c : sdClass.getDeclaredConstructors()) {
                        c.setAccessible(true);
                        Class<?>[] p = c.getParameterTypes();
                        try {
                            if (p.length == 2 && p[0] == Signature[].class && p[1] == int.class) {
                                signingDetails = c.newInstance(new Signature[]{sig}, 1);
                                break;
                            }
                        } catch (Throwable ignored) {
                        }
                    }
                }
                if (signingDetails != null) {
                    SigningInfo si;
                    try {
                        Constructor<SigningInfo> c = SigningInfo.class.getDeclaredConstructor(sdClass);
                        c.setAccessible(true);
                        si = c.newInstance(signingDetails);
                    } catch (Throwable t) {
                        si = new SigningInfo();
                        Field f = SigningInfo.class.getDeclaredField("mSigningDetails");
                        f.setAccessible(true);
                        f.set(si, signingDetails);
                    }
                    info.signingInfo = si;
                }
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
        }
    }

    private static byte[] hexToBytes(String s) {
        int len = s.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(s.charAt(i), 16) << 4)
                    + Character.digit(s.charAt(i + 1), 16));
        }
        return data;
    }
}
