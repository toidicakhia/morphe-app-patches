package me.toidicakhia.extension.locket.camera;

import com.facebook.react.bridge.NativeModule;
import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.ReactContextBaseJavaModule;
import com.facebook.react.bridge.ReactMethod;

import java.util.List;

import me.toidicakhia.extension.locket.LocketSettings;

/**
 * React Native bridge for the camera-screen microphone button.
 *
 * <p>The button is a normal React component; this module only exposes the
 * Locket Extra mic preference synchronously for the initial button state and
 * writes it when the button is toggled.
 */
public final class LocketMicModule extends ReactContextBaseJavaModule {

    public LocketMicModule(ReactApplicationContext context) {
        super(context);
        LocketSettings.init(context);
    }

    /** Adds the module to Locket's existing React package. */
    public static void install(List<NativeModule> modules, ReactApplicationContext context) {
        modules.add(new LocketMicModule(context));
    }

    @Override
    public String getName() {
        return "LocketMic";
    }

    @ReactMethod(isBlockingSynchronousMethod = true)
    public boolean isEnabled() {
        LocketSettings.init(getReactApplicationContext());
        return LocketSettings.isMicrophoneEnabled();
    }

    @ReactMethod
    public void setEnabled(boolean enabled) {
        ReactApplicationContext context = getReactApplicationContext();
        LocketSettings.init(context);
        LocketSettings.setMicrophoneEnabled(context, enabled);
        if (enabled) {
            LocketMicrophone.requestIfNeeded(context.getCurrentActivity());
        }
    }
}
