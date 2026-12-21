package me.toidicakhia.extension.locket.camera;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.Window;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.ref.WeakReference;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;

import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.debug.LocketLogger;

public final class LocketSendGate {
    private static WeakReference<Activity> host = new WeakReference<>(null);
    private static boolean resumed;
    private static Request current;
    private static Object releasing;
    private static Object lastDispatched;

    private LocketSendGate() {}

    static boolean enabled() {
        return LocketSettings.SEND_CONFIRMATION.isActive() || LocketSettings.UNDO_SEND.isActive();
    }

    public static void setHost(Activity activity) {
        if (host.get() == activity) return;
        host = new WeakReference<>(activity);
        resumed = false;
        Application application = activity.getApplication();
        WeakReference<Activity> registeredHost = host;
        application.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            public void onActivityResumed(Activity a) { if (host.get() == a) resumed = true; }
            public void onActivityPaused(Activity a) {
                if (host.get() == a) {
                    resumed = false;
                    if (current != null) current.cancel();
                }
            }
            public void onActivityCreated(Activity a, Bundle state) {}
            public void onActivityStarted(Activity a) {}
            public void onActivityStopped(Activity a) {}
            public void onActivitySaveInstanceState(Activity a, Bundle state) {}
            public void onActivityDestroyed(Activity a) {
                if (registeredHost.get() == a) application.unregisterActivityLifecycleCallbacks(this);
            }
        });
    }

    public static boolean intercept(Object reactor) {
        if (releasing == reactor) return false;
        boolean confirm = LocketSettings.SEND_CONFIRMATION.isActive();
        boolean undo = LocketSettings.UNDO_SEND.isActive();
        if (!confirm && !undo) return false;
        Activity activity = host.get();
        if (activity == null || !resumed || activity.isFinishing()) return true;
        try {
            Object media = field(field(reactor, "b"), "d");
            Object action = field(reactor, "c");
            if (media == null || action == null) return false;
            Object capture = field(media, "a");
            Object composer = field(action, "c");
            Object camera = field(reactor, "d");
            Object state = value(field(composer, "i"));
            if (!Boolean.TRUE.equals(state.getClass().getMethod("b").invoke(state))) return true;
            if (Objects.equals(capture, lastDispatched) || Objects.equals(capture, field(composer, "t"))) return true;
            if (current != null) {
                if (current.valid()) return true;
                current.cancel();
            }
            Request request = new Request(activity, reactor, composer, camera, capture, state);
            if (!request.valid()) return true;
            Object group = field(state, "u");
            boolean everyone = group == null && Boolean.TRUE.equals(field(state, "c"));
            int count = recipientCount(state, everyone, group);
            boolean needsConfirmation = confirm && (count < 0 || confirmationRequired(everyone, count,
                    LocketSettings.SEND_CONFIRMATION_THRESHOLD.get()));
            if (!needsConfirmation && !undo) return false;
            current = request;
            if (needsConfirmation) request.confirm(everyone, count);
            else request.continueSend();
        } catch (Exception e) {
            if (current != null) current.cancel();
            LocketLogger.e("LocketSendGate", "Could not check the send", e);
            Toast.makeText(activity, "Couldn't check this send. Try again.", Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    static boolean confirmationRequired(boolean everyone, int count, int threshold) {
        return everyone || count >= threshold;
    }

    static Object field(Object object, String name) throws ReflectiveOperationException {
        return object.getClass().getField(name).get(object);
    }

    static Object value(Object flow) throws ReflectiveOperationException {
        return flow.getClass().getMethod("getValue").invoke(flow);
    }

    private static int recipientCount(Object state, boolean everyone, Object group) throws ReflectiveOperationException {
        if (group != null) {
            Object groups = field(state, "t");
            if (groups instanceof Collection<?>) {
                for (Object entry : (Collection<?>) groups) {
                    if (group.equals(field(entry, "a"))) {
                        Collection<?> members = (Collection<?>) field(entry, "e");
                        return members == null ? -1 : new HashSet<>(members).size();
                    }
                }
            }
            return -1;
        }
        return ((Collection<?>) field(state, everyone ? "a" : "b")).size();
    }

    static final class Pending {
        private Runnable action;

        Pending(Runnable action) { this.action = action; }

        void cancel() { action = null; }

        void send() {
            Runnable send = action;
            cancel();
            if (send != null) send.run();
        }
    }

    private static final class Request {
        private final Activity activity;
        private final Object reactor, composer, camera, capture, state;
        private final Pending pending = new Pending(this::dispatch);
        private final Handler handler = new Handler(Looper.getMainLooper());
        private AlertDialog confirmation;
        private LinearLayout bar;
        private TextView countdown;
        private long deadline;

        Request(Activity activity, Object reactor, Object composer, Object camera, Object capture, Object state) {
            this.activity = activity;
            this.reactor = reactor;
            this.composer = composer;
            this.camera = camera;
            this.capture = capture;
            this.state = state;
        }

        boolean valid() {
            if (!resumed || host.get() != activity || activity.isFinishing() || capture == null) return false;
            try {
                Object media = field(value(field(camera, "m")), "d");
                return media != null && capture.equals(field(media, "a")) && capture.equals(field(composer, "r"))
                        && !capture.equals(field(composer, "t")) && state == value(field(composer, "i"));
            } catch (Exception e) {
                return false;
            }
        }

        void confirm(boolean everyone, int count) {
            String audience = everyone ? "Everyone" : count < 0 ? "the selected audience"
                    : count + (count == 1 ? " friend" : " friends");
            confirmation = new AlertDialog.Builder(activity)
                    .setTitle("Send to " + audience + "?")
                    .setMessage(everyone && count > 0 ? count + (count == 1 ? " friend will" : " friends will")
                            + " receive this Locket." : "This Locket will be shared with " + audience + ".")
                    .setNegativeButton("Cancel", (dialog, which) -> cancel())
                    .setPositiveButton("Send", (dialog, which) -> {
                        confirmation = null;
                        continueSend();
                    })
                    .create();
            confirmation.setOnCancelListener(dialog -> cancel());
            Window window = confirmation.getWindow();
            if (window != null) window.setGravity(Gravity.BOTTOM);
            confirmation.show();
            handler.postDelayed(this::checkConfirmation, 250);
        }

        void checkConfirmation() {
            if (confirmation == null || current != this) return;
            if (!valid()) cancel();
            else handler.postDelayed(this::checkConfirmation, 250);
        }

        void continueSend() {
            if (!valid()) {
                cancel();
                return;
            }
            if (!LocketSettings.UNDO_SEND.isActive()) {
                pending.send();
                return;
            }
            FrameLayout content = activity.findViewById(android.R.id.content);
            bar = new LinearLayout(activity);
            bar.setOrientation(LinearLayout.VERTICAL);
            bar.setBackgroundColor(0xff232323);
            bar.setPadding(dp(16), dp(8), dp(16), dp(8));
            bar.setElevation(dp(6));
            countdown = new TextView(activity);
            countdown.setTextColor(0xffffffff);
            countdown.setTextSize(16);
            bar.addView(countdown);
            LinearLayout actions = new LinearLayout(activity);
            Button undo = new Button(activity);
            undo.setText("Undo");
            undo.setOnClickListener(view -> cancel());
            actions.addView(undo, new LinearLayout.LayoutParams(0, -2, 1));
            Button send = new Button(activity);
            send.setText("Send now");
            send.setOnClickListener(view -> pending.send());
            actions.addView(send, new LinearLayout.LayoutParams(0, -2, 1));
            bar.addView(actions);
            FrameLayout.LayoutParams layout = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
            layout.setMargins(dp(12), 0, dp(12), dp(32));
            content.addView(bar, layout);
            deadline = SystemClock.uptimeMillis() + LocketSettings.UNDO_SEND_DURATION.get() * 1000L;
            tick();
            if (bar.getParent() != null) bar.announceForAccessibility(countdown.getText());
        }

        int dp(int value) {
            return Math.round(value * activity.getResources().getDisplayMetrics().density);
        }

        void tick() {
            if (!valid()) {
                cancel();
                return;
            }
            long remaining = deadline - SystemClock.uptimeMillis();
            if (remaining <= 0) pending.send();
            else {
                countdown.setText("Sending in " + ((remaining + 999) / 1000) + "s");
                handler.postDelayed(this::tick, Math.min(remaining, 200));
            }
        }

        void cancel() {
            pending.cancel();
            if (current == this) current = null;
            handler.removeCallbacksAndMessages(null);
            if (confirmation != null) confirmation.dismiss();
            if (bar != null && bar.getParent() instanceof FrameLayout) {
                ((FrameLayout) bar.getParent()).removeView(bar);
            }
        }

        void dispatch() {
            boolean canSend = valid();
            cancel();
            if (!canSend) return;
            releasing = reactor;
            lastDispatched = capture;
            try {
                reactor.getClass().getMethod("invoke").invoke(reactor);
            } catch (Exception e) {
                LocketLogger.e("LocketSendGate", "Stock Send failed", e);
                Toast.makeText(activity, "Couldn't send this Locket.", Toast.LENGTH_SHORT).show();
            } finally {
                releasing = null;
            }
        }
    }
}
