package me.toidicakhia.extension.locket.camera;

import static me.toidicakhia.extension.locket.camera.LocketSendGate.field;
import static me.toidicakhia.extension.locket.camera.LocketSendGate.value;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.debug.LocketLogger;

public final class LocketRetake {
    private static WeakReference<Object> reactor = new WeakReference<>(null);
    private static Saved saved;
    private static Saved beforeReset;

    private LocketRetake() {}

    public static void captureReactor(Object callback) {
        if (!enabled()) return;
        try {
            if (Byte.valueOf((byte) 4).equals(field(callback, "a"))) reactor = new WeakReference<>(callback);
        } catch (ReflectiveOperationException e) {
            LocketLogger.e("LocketRetake", "Could not identify Send callback", e);
        }
    }

    public static void clear() {
        saved = null;
        beforeReset = null;
    }

    public static void beforeReset(Object composer) {
        beforeReset = null;
        if (!enabled()) return;
        try {
            Object capture = field(composer, "r");
            if (capture != null) {
                beforeReset = new Saved(composer, capture, account(composer), value(field(composer, "i")));
            }
        } catch (Exception e) {
            LocketLogger.e("LocketRetake", "Could not read the previous caption", e);
        }
    }

    public static void onClose(Object camera, Object reason) {
        Saved reset = beforeReset;
        beforeReset = null;
        saved = null;
        if (!enabled() || !(reason instanceof Enum<?>) || !"RETAKE".equals(((Enum<?>) reason).name())) return;
        Object callback = reactor.get();
        if (callback == null) return;
        try {
            if (field(callback, "d") != camera) return;
            Object composer = field(field(callback, "c"), "c");
            Object media = field(value(field(camera, "m")), "d");
            if (media == null) return;
            Object capture = field(media, "a");
            if (capture == null) return;
            if (capture.equals(field(composer, "r"))) {
                saved = new Saved(composer, capture, account(composer), value(field(composer, "i")));
            } else if (reset != null && reset.composer == composer && capture.equals(reset.capture)
                    && reset.account == account(composer)) {
                saved = reset;
            }
        } catch (Exception e) {
            LocketLogger.e("LocketRetake", "Could not save the retake caption", e);
        }
    }

    public static void onCapture(Object composer, Object capture) {
        beforeReset = null;
        Saved draft = saved;
        saved = null;
        if (draft == null || !enabled() || draft.composer != composer || draft.capture.equals(capture)) return;
        try {
            if (!Objects.equals(draft.account, account(composer))) return;
            Object flow = field(composer, "i");
            Object state = value(flow);
            Object previous = draft.state;
            Set<Object> available = new HashSet<>();
            for (Object friend : (Collection<?>) field(state, "a")) available.add(field(friend, "a"));
            Set<?> recipients = validSelection((Collection<?>) field(previous, "b"), available);
            Object group = availableId((Collection<?>) field(state, "t"), field(previous, "u"));
            Object preset = availableId((Collection<?>) state.getClass().getMethod("c").invoke(state), field(previous, "r"));
            if (preset == null) preset = field(state, "r");

            // Kotlin's stock copy helper keeps the new capture's settings and replaces only these fields.
            int mask = 0x3fffff & ~(2 | 8 | 512 | 1024 | 2048 | 262144 | 2097152);
            for (Method method : state.getClass().getMethods()) {
                if (!method.getName().equals("a") || method.getParameterTypes().length != 22) continue;
                Object updated = method.invoke(null, state, null, recipients, field(previous, "c"),
                        false, false, false, false, false, field(previous, "i"), field(previous, "j"),
                        field(previous, "k"), 0L, null, null, null, false, null, preset, null, group, mask);
                flow.getClass().getMethod("m", Object.class, Object.class).invoke(flow, state, updated);
                return;
            }
        } catch (Exception e) {
            LocketLogger.e("LocketRetake", "Could not restore the retake caption", e);
        }
    }

    static Set<?> validSelection(Collection<?> selected, Collection<?> available) {
        Set<?> valid = new HashSet<>(selected);
        valid.retainAll(available);
        return valid;
    }

    private static Object availableId(Collection<?> options, Object id) throws ReflectiveOperationException {
        if (options != null && id != null) {
            for (Object option : options) if (id.equals(field(option, "a"))) return id;
        }
        return null;
    }

    private static Object account(Object composer) throws ReflectiveOperationException {
        return field(field(composer, "a"), "i");
    }

    private static boolean enabled() {
        return LocketSettings.KEEP_CAPTION_ON_RETAKE.isActive();
    }

    private static final class Saved {
        final Object composer, capture, account, state;

        Saved(Object composer, Object capture, Object account, Object state) {
            this.composer = composer;
            this.capture = capture;
            this.account = account;
            this.state = state;
        }
    }
}
