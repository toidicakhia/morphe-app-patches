/*
 * Copyright (C) 2026 toidicakhia
 *
 * This file is part of morphe-app-patches.
 *
 * morphe-app-patches is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * morphe-app-patches is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with morphe-app-patches.  If not, see <https://www.gnu.org/licenses/>.
 */
package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.UUID;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.ui.LocketComposeBridge;
import me.toidicakhia.extension.locket.ui.LocketUiKit;

/**
 * Quick snap: the shutter sends the photo at once and only a short message shows.
 *
 * <p>The camera screen draws from the capture state ({@code Lum2;}). While a shutter photo is being
 * sent, the screen is given a copy without the photo, so the review page, its caption keyboard and
 * the send animation never open. The real state is used to call the stock Send action. If that does
 * not work in time, the copy is dropped and the normal review page opens with the photo intact.
 */
@SuppressWarnings("unused")
public final class LocketQuickSnap {

    interface Scheduler {
        void post(Runnable task, long delayMs);
    }

    interface Messenger {
        void show(String stringId);
    }

    /** Number of the Send lambda among those sharing the class {@code Lig;}. */
    static final byte SEND_KIND = 4;
    static final long RETRY_MS = 400L;
    /** The recipients may still be loading right after launch, and Send ignores taps until then. */
    static final int MAX_ATTEMPTS = 20;

    private static final String TAG = "LocketQuickSnap";
    private static final String FIELDS = "abcdefghijklmnopqr";

    private static volatile WeakReference<Activity> hostActivity = new WeakReference<>(null);
    private static volatile WeakReference<Object> sendReactor = new WeakReference<>(null);
    private static volatile Scheduler scheduler = LocketQuickSnap::postOnMain;
    private static volatile Messenger messenger = LocketQuickSnap::toast;

    // Composition and the scheduled tasks both run on the main thread.
    private static UUID session;
    private static UUID givenUp;
    private static Object latest;
    private static Object maskedFrom;
    private static Object masked;
    private static int attempts;
    private static boolean sending;
    private static boolean finishing;
    private static boolean invoking;

    private LocketQuickSnap() {}

    public static void setHostActivity(Activity activity) {
        hostActivity = new WeakReference<>(activity);
    }

    /** Hook on the {@code Lig;} constructor: (this, capture state, send action, capture model, user, pending flag). */
    public static void captureSendReactor(Object thiz, Object arg1, Object arg2, Object arg3, Object arg4,
            Object arg5, byte kind) {
        if (kind == SEND_KIND && thiz != null && !invoking) {
            sendReactor = new WeakReference<>(thiz);
        }
    }

    /** Hook on the camera screen: returns the capture state it should draw. */
    public static Object uiState(Object state) {
        try {
            return next(state);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Quick snap unavailable", error);
            reset();
            return state;
        }
    }

    private static Object next(Object state) throws ReflectiveOperationException {
        if (state == null || !LocketSettings.QUICK_SNAP.isActive()) {
            reset();
            return state;
        }
        LocketComposeBridge.observeCameraTick();
        Object id = read(state, "k");
        // Only the shutter's photo capture carries an id. Imports, restored drafts and videos do not.
        if (!(id instanceof UUID) || !"NONE".equals(String.valueOf(read(state, "p")))) {
            if (session != null && Boolean.TRUE.equals(read(state, "e"))) {
                messenger.show("locket.quick_snap_failed");
            }
            reset();
            return state;
        }
        if (id.equals(givenUp)) {
            return state;
        }
        if (!id.equals(session)) {
            reset();
            session = (UUID) id;
        }
        latest = state;
        if (Boolean.TRUE.equals(read(state, "b"))) {
            if (!finishing) {
                finishing = true;
                scheduler.post(() -> finish((UUID) id), 0L);
            }
        } else if (read(state, "d") != null && !sending) {
            sending = true;
            scheduler.post(() -> send((UUID) id), 0L);
        }
        if (maskedFrom != state) {
            masked = withoutPhoto(state);
            maskedFrom = state;
        }
        return masked;
    }

    private static void send(UUID id) {
        if (!id.equals(session) || finishing) {
            return;
        }
        if (!LocketSettings.QUICK_SNAP.isActive() || attempts >= MAX_ATTEMPTS) {
            giveUp(id);
            return;
        }
        try {
            if (attempts++ == 0) {
                messenger.show("locket.quick_snap_uploading");
                watchUpload();
            }
            // Repeating is safe: Send ignores a draft that is being sent or was sent already.
            invokeSend();
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Send action failed",
                    error instanceof InvocationTargetException ? error.getCause() : error);
            giveUp(id);
            return;
        }
        scheduler.post(() -> send(id), RETRY_MS);
    }

    private static void watchUpload() throws ReflectiveOperationException {
        Object draftId = read(read(latest, "d"), "a");
        if (draftId instanceof UUID) {
            LocketUploadStage.watch((UUID) draftId, published -> scheduler.post(() -> messenger.show(
                    published ? "locket.quick_snap_sent" : "locket.quick_snap_not_sent"), 0L));
        }
    }

    /** Builds the stock Send lambda again, this time around the real capture state, and runs it. */
    private static void invokeSend() throws Exception {
        Object stock = sendReactor.get();
        if (stock == null || read(stock, "c") == null) {
            return;
        }
        for (Constructor<?> constructor : stock.getClass().getDeclaredConstructors()) {
            Class<?>[] types = constructor.getParameterTypes();
            if (types.length != 6 || types[0] != Object.class || types[5] != byte.class) {
                continue;
            }
            constructor.setAccessible(true);
            invoking = true;
            try {
                Object send = constructor.newInstance(latest, read(stock, "c"), read(stock, "d"),
                        read(stock, "e"), read(stock, "f"), SEND_KIND);
                LocketDraftReflect.invokeFunction0(send);
            } finally {
                invoking = false;
            }
            return;
        }
        throw new NoSuchMethodException("Send lambda constructor");
    }

    /** Puts the camera back in its idle state, as the stock screen does when its animation ends. */
    private static void finish(UUID id) {
        if (!id.equals(session)) {
            return;
        }
        try {
            Object stock = sendReactor.get();
            Object model = stock == null ? null : read(stock, "d");
            if (model == null) {
                throw new IllegalStateException("Capture model unavailable");
            }
            Object reset = model.getClass().getMethod("h", boolean.class, boolean.class).invoke(model, true, false);
            if (!Boolean.TRUE.equals(reset)) {
                throw new IllegalStateException("Capture state was not reset");
            }
            model.getClass().getMethod("j").invoke(model);
        } catch (Throwable error) {
            // The photo is on its way. Showing the real state lets the stock screen close itself.
            LocketLogger.w(TAG, "Could not return to the camera", error);
            givenUp = id;
            LocketComposeBridge.notifyCameraChanged();
        }
    }

    private static void giveUp(UUID id) {
        try {
            LocketUploadStage.forget((UUID) read(read(latest, "d"), "a"));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Nothing was watched.
        }
        reset();
        givenUp = id;
        messenger.show("locket.quick_snap_failed");
        LocketComposeBridge.notifyCameraChanged();
    }

    private static void reset() {
        session = null;
        latest = null;
        maskedFrom = null;
        masked = null;
        attempts = 0;
        sending = false;
        finishing = false;
    }

    /**
     * Copy of the capture state for the screen: busy, so the shutter stays off, and without the sent
     * flag (b), the return animation (c), the draft (d), the previews (l, m) and early review (n).
     */
    static Object withoutPhoto(Object state) throws ReflectiveOperationException {
        for (Constructor<?> constructor : state.getClass().getDeclaredConstructors()) {
            Class<?>[] types = constructor.getParameterTypes();
            if (types.length != FIELDS.length()) {
                continue;
            }
            Object[] values = new Object[types.length];
            for (int i = 0; i < values.length; i++) {
                values[i] = read(state, FIELDS.substring(i, i + 1));
            }
            values[0] = true;
            values[1] = false;
            values[2] = types[2].getEnumConstants()[0];
            values[3] = null;
            values[11] = null;
            values[12] = null;
            values[13] = false;
            constructor.setAccessible(true);
            return constructor.newInstance(values);
        }
        throw new NoSuchMethodException("Capture state constructor");
    }

    private static Object read(Object target, String name) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void postOnMain(Runnable task, long delayMs) {
        new Handler(Looper.getMainLooper()).postDelayed(task, delayMs);
    }

    private static void toast(String stringId) {
        Activity activity = hostActivity.get();
        if (activity != null) {
            LocketUiKit.toast(activity.getApplicationContext(), LocketStrings.t(stringId));
        }
    }

    static void setForTest(Scheduler testScheduler, Messenger testMessenger) {
        scheduler = testScheduler;
        messenger = testMessenger;
    }

    public static void resetForTest() {
        reset();
        givenUp = null;
        invoking = false;
        hostActivity = new WeakReference<>(null);
        sendReactor = new WeakReference<>(null);
        scheduler = LocketQuickSnap::postOnMain;
        messenger = LocketQuickSnap::toast;
        LocketUploadStage.resetForTest();
    }
}
