package me.toidicakhia.extension.locket.camera;

import android.hardware.camera2.CameraCharacteristics;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;

import me.toidicakhia.extension.locket.debug.LocketLogger;

/**
 * Clamps camera zoom requests to the active lens's hardware range and keeps
 * the per-lens controllers the zoom button drives.
 *
 * <p>Locket recreates CameraX controllers when the preview flips lenses or
 * changes mode, and a controller from the previous lens rejects every zoom
 * request. Controllers are therefore remembered by lens facing and open
 * capture session, and the button tries the live one first. The clamp itself
 * keeps out-of-range requests from leaving the preview stuck or wedging the
 * camera session.
 */
@SuppressWarnings("unused")
public final class LocketCameraZoom {

    private static final String TAG = "LocketCameraZoom";
    private static final Map<Class<?>, Method[]> METHODS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> SETTERS = new ConcurrentHashMap<>();
    /** Set while the button invokes a setter, so failed probes do not stick. */
    private static final ThreadLocal<Boolean> APPLYING = new ThreadLocal<>();

    /**
     * A CameraX zoom controller with the lens range it reported. Locket
     * recreates controllers when the camera flips or the mode changes, so
     * the button picks the one matching the preview instead of always using
     * the last constructed instance.
     */
    private static final class ZoomController {
        final Object instance;
        final float minZoom;
        final float maxZoom;
        final int facing;

        ZoomController(Object instance, float minZoom, float maxZoom, int facing) {
            this.instance = instance;
            this.minZoom = minZoom;
            this.maxZoom = maxZoom;
            this.facing = facing;
        }
    }

    /** Most recently constructed controller (possibly for another lens). */
    private static volatile ZoomController lastController;
    /** Controller that last accepted a zoom request from Locket or the button. */
    private static volatile ZoomController activeController;
    private static volatile ZoomController frontController;
    private static volatile ZoomController backController;
    private static volatile Field stateHolderField;
    private static volatile boolean stateHolderResolved;
    private static volatile Field ratioReferenceField;
    private static volatile boolean ratioReferenceResolved;
    private static volatile Field zoomValueField;
    private static volatile boolean zoomValueResolved;

    private LocketCameraZoom() {
    }

    /**
     * Clamps a zoom ratio request to the lens range reported by CameraX
     * (Locket 2.2.0). Out-of-range requests are rejected by CameraX and can
     * leave the preview stuck, so every request is pulled into range here.
     */
    public static float clampRatio(float requested, float minZoom, float maxZoom) {
        if (Float.isNaN(requested) || Float.isInfinite(requested)
                || Float.isNaN(minZoom) || Float.isNaN(maxZoom)
                || !(maxZoom >= minZoom)) {
            return requested;
        }
        if (requested < minZoom) {
            LocketLogger.d(TAG, "Zoom " + requested + " clamped to " + minZoom
                    + " (range " + minZoom + "-" + maxZoom + ")");
            return minZoom;
        }
        if (requested > maxZoom) {
            LocketLogger.d(TAG, "Zoom " + requested + " clamped to " + maxZoom
                    + " (range " + minZoom + "-" + maxZoom + ")");
            return maxZoom;
        }
        return requested;
    }

    /**
     * Remembers a controller seen at construction, keyed by its lens facing.
     * Called from the clamp patch's constructor hook.
     */
    public static void capture(Object controller, float minZoom, float maxZoom) {
        remember(controller, minZoom, maxZoom, false);
    }

    /**
     * Remembers a controller that Locket (or the button) is actually driving.
     * Called from the clamp site in CameraX's setter so the button can prefer
     * the lens that just zoomed.
     */
    public static void captureActive(Object controller, float minZoom, float maxZoom) {
        remember(controller, minZoom, maxZoom, true);
    }

    private static void remember(
            Object controller, float minZoom, float maxZoom, boolean active) {
        if (controller == null || Boolean.TRUE.equals(APPLYING.get())) {
            // The button's own probe should not replace the known-good lens
            // slots when CameraX rejects it.
            return;
        }
        ZoomController captured = new ZoomController(
                controller, minZoom, maxZoom, lensFacing(controller));
        if (!active && activeController != null
                && activeController.facing == captured.facing) {
            // The old session for this lens was replaced; do not read its
            // stale ratio or drive it again.
            activeController = null;
        }
        lastController = captured;
        if (captured.facing == CameraCharacteristics.LENS_FACING_FRONT) {
            frontController = captured;
        } else if (captured.facing == CameraCharacteristics.LENS_FACING_BACK) {
            backController = captured;
        }
        if (active) {
            activeController = captured;
        }
    }

    public static float capturedMinZoom(boolean frontFacing) {
        ZoomController controller = selectController(frontFacing);
        return controller != null ? controller.minZoom : 0f;
    }

    public static float capturedMaxZoom(boolean frontFacing) {
        ZoomController controller = selectController(frontFacing);
        return controller != null ? controller.maxZoom : 0f;
    }

    /**
     * Applies a zoom ratio through the controller matching the visible lens.
     * Requests are only tried on that lens (or controllers whose facing could
     * not be read); the other lens is used only when Locket's facing is
     * unknown. A synchronous CameraX rejection (inactive camera,
     * out-of-range) moves on to the next candidate instead of leaving the
     * button label lying.
     */
    public static boolean applyRatio(float ratio, boolean frontFacing) {
        if (Float.isNaN(ratio) || Float.isInfinite(ratio)) {
            return false;
        }
        ZoomController previousActive = activeController;
        for (ZoomController controller : candidates(frontFacing)) {
            Boolean accepted = invokeSetter(controller, ratio);
            if (Boolean.TRUE.equals(accepted)) {
                activeController = controller;
                return true;
            }
            if (Boolean.FALSE.equals(accepted)) {
                LocketLogger.d(TAG, "Zoom " + ratio + " rejected by lens "
                        + controller.facing + "; trying another controller");
            }
        }
        activeController = previousActive;
        return false;
    }

    private static Boolean invokeSetter(ZoomController controller, float ratio) {
        if (controller == null) {
            return null;
        }
        Method setter = setterFor(controller.instance.getClass());
        if (setter == null) {
            return Boolean.FALSE;
        }
        Object result;
        APPLYING.set(Boolean.TRUE);
        try {
            result = setter.invoke(controller.instance, ratio);
        } catch (Throwable failed) {
            return Boolean.FALSE;
        } finally {
            APPLYING.remove();
        }
        try {
            if (!(result instanceof Future)) {
                return Boolean.TRUE;
            }
            Future<?> future = (Future<?>) result;
            if (!future.isDone()) {
                return Boolean.TRUE;
            }
            try {
                future.get();
                return Boolean.TRUE;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return Boolean.FALSE;
            } catch (Throwable failed) {
                return Boolean.FALSE;
            }
        } catch (Throwable failed) {
            return Boolean.FALSE;
        }
    }

    /** Current ratio from the selected controller, or NaN when unknown. */
    public static float currentRatio(boolean frontFacing) {
        ZoomController controller = selectController(frontFacing);
        if (controller == null) {
            return Float.NaN;
        }
        try {
            Field holder = stateHolderField(controller.instance.getClass());
            Object state = holder != null ? holder.get(controller.instance) : null;
            if (state == null) {
                return Float.NaN;
            }
            Field reference = ratioReferenceField(state.getClass());
            Object holder2 = reference != null ? reference.get(state) : null;
            Object value = holder2 instanceof AtomicReference
                    ? ((AtomicReference<?>) holder2).get()
                    : holder2;
            if (value == null) {
                return Float.NaN;
            }
            Field ratio = zoomValueField(value.getClass());
            return ratio != null && ratio.getType() == float.class
                    ? ratio.getFloat(value)
                    : Float.NaN;
        } catch (Throwable ignored) {
            return Float.NaN;
        }
    }

    private static ZoomController selectController(boolean frontFacing) {
        for (ZoomController controller : candidates(frontFacing)) {
            if (controller != null) {
                return controller;
            }
        }
        return null;
    }

    /** Candidates in preference order, without duplicates or nulls. */
    private static ZoomController[] candidates(boolean frontFacing) {
        int desired = frontFacing
                ? CameraCharacteristics.LENS_FACING_FRONT
                : CameraCharacteristics.LENS_FACING_BACK;
        ZoomController facing = frontFacing ? frontController : backController;
        ZoomController other = frontFacing ? backController : frontController;
        ZoomController[] all = {facing, activeController, lastController, other};
        ZoomController[] unique = new ZoomController[all.length];
        int count = 0;
        for (ZoomController candidate : all) {
            if (candidate == null) {
                continue;
            }
            boolean seen = false;
            for (int i = 0; i < count; i++) {
                if (unique[i] == candidate) {
                    seen = true;
                    break;
                }
            }
            if (!seen) {
                unique[count++] = candidate;
            }
        }
        // Drive the lens Locket reports; a controller for the other lens
        // accepts zoom requests on a camera that is not in the preview, so
        // only fall back to it when the active lens is unknown.
        int eligibleCount = 0;
        for (int i = 0; i < count; i++) {
            if (isLens(unique[i], desired)) {
                eligibleCount++;
            }
        }
        boolean anyLensKnown = eligibleCount > 0;
        ZoomController[] eligible = new ZoomController[anyLensKnown ? eligibleCount : count];
        int index = 0;
        for (int i = 0; i < count; i++) {
            if (!anyLensKnown || isLens(unique[i], desired)) {
                eligible[index++] = unique[i];
            }
        }
        // Controllers with an open capture session are driven first; a
        // closed controller (old lens after a flip) rejects every request.
        ZoomController[] ordered = new ZoomController[eligible.length];
        int next = 0;
        for (ZoomController candidate : eligible) {
            if (hasOpenSession(candidate)) {
                ordered[next++] = candidate;
            }
        }
        for (ZoomController candidate : eligible) {
            if (!hasOpenSession(candidate)) {
                ordered[next++] = candidate;
            }
        }
        return ordered;
    }

    private static boolean isLens(ZoomController controller, int facing) {
        return controller.facing == facing || controller.facing == -1;
    }

    /** Whether the controller's CameraX capture session is still open. */
    private static boolean hasOpenSession(ZoomController controller) {
        if (controller == null) {
            return false;
        }
        try {
            Object state = readField(controller.instance, "i");
            return state != null && readField(state, "Z") != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Lens facing of a CameraX controller, or -1 when it cannot be read. */
    private static int lensFacing(Object controller) {
        try {
            Object cameraInfo = readField(controller, "b");
            Object internal = cameraInfo != null ? readField(cameraInfo, "b") : null;
            if (internal == null) {
                return -1;
            }
            Method method = internal.getClass().getMethod("h", Class.class);
            Object characteristics = method.invoke(internal, CameraCharacteristics.class);
            if (!(characteristics instanceof CameraCharacteristics)) {
                return -1;
            }
            Integer facing = ((CameraCharacteristics) characteristics)
                    .get(CameraCharacteristics.LENS_FACING);
            return facing != null ? facing : -1;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private static Object readField(Object instance, String name) throws Exception {
        Field field = findField(instance.getClass(), name);
        return field != null ? field.get(instance) : null;
    }

    private static Method setterFor(Class<?> type) {
        Method cached = SETTERS.get(type);
        if (cached != null) {
            return cached;
        }
        Method found = null;
        try {
            found = type.getMethod("e", float.class);
        } catch (Throwable ignored) {
            for (Method method : type.getDeclaredMethods()) {
                if (method.getParameterCount() == 1
                        && method.getParameterTypes()[0] == float.class) {
                    method.setAccessible(true);
                    found = method;
                    break;
                }
            }
        }
        if (found != null) {
            SETTERS.put(type, found);
        }
        return found;
    }

    private static Field stateHolderField(Class<?> cls) {
        if (!stateHolderResolved) {
            stateHolderField = findField(cls, "i");
            stateHolderResolved = true;
        }
        return stateHolderField;
    }

    private static Field ratioReferenceField(Class<?> cls) {
        if (!ratioReferenceResolved) {
            ratioReferenceField = findField(cls, "i");
            ratioReferenceResolved = true;
        }
        return ratioReferenceField;
    }

    private static Field zoomValueField(Class<?> cls) {
        if (!zoomValueResolved) {
            zoomValueField = findField(cls, "a");
            zoomValueResolved = true;
        }
        return zoomValueField;
    }

    private static Field findField(Class<?> cls, String name) {
        try {
            Field field = cls.getField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException | SecurityException e) {
            return null;
        }
    }

    /** Hooked at the start of {@code HybridCameraController.setZoom(double)}. */
    public static double clamp(Object controller, double requested) {
        if (controller == null || Double.isNaN(requested) || Double.isInfinite(requested)) {
            return requested;
        }

        Method[] methods = methodsFor(controller.getClass());
        if (methods == null) {
            return requested;
        }

        try {
            double minZoom = ((Double) methods[0].invoke(controller)).doubleValue();
            double maxZoom = ((Double) methods[1].invoke(controller)).doubleValue();
            if (!(maxZoom > 1.0) || !(minZoom >= 0.0) || !(maxZoom >= minZoom)) {
                return requested;
            }
            if (requested < minZoom) {
                LocketLogger.d(TAG, "Zoom " + requested + " clamped to " + minZoom
                        + " (range " + minZoom + "-" + maxZoom + ")");
                return minZoom;
            }
            if (requested > maxZoom) {
                LocketLogger.d(TAG, "Zoom " + requested + " clamped to " + maxZoom
                        + " (range " + minZoom + "-" + maxZoom + ")");
                return maxZoom;
            }
            return requested;
        } catch (Throwable ignored) {
            return requested;
        }
    }

    private static Method[] methodsFor(Class<?> type) {
        Method[] cached = METHODS.get(type);
        if (cached != null) {
            return cached.length == 0 ? null : cached;
        }
        try {
            Method min = type.getMethod("getMinZoom");
            Method max = type.getMethod("getMaxZoom");
            Method[] methods = new Method[]{min, max};
            METHODS.put(type, methods);
            return methods;
        } catch (Throwable ignored) {
            METHODS.put(type, new Method[0]);
            return null;
        }
    }
}
