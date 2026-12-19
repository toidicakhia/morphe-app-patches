/*
 * Copyright (C) 2026 toidicakhia, RyuuseiAkira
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
package me.toidicakhia.extension.locket.friends;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.ui.LocketUiKit;

/**
 * Captures deserialized Locket User objects (Lmc5) so the Friends list can
 * display @username + UID and tapping a friend opens a User Info dialog.
 */
@SuppressWarnings("unused")
public final class LocketFriendInfo {
    private static final String TAG = "LocketFriendInfo";
    static final long LAYOUT_SCAN_DEBOUNCE_MS = 250L;
    private static volatile String lastBadgeSignature = "";
    private static final Map<Activity, InstallSession> SESSIONS = new WeakHashMap<>();
    private static volatile boolean lifecycleRegistered;
    private static volatile Handler cachedMainHandler;

    interface Scheduler {
        void removeCallbacks(Runnable runnable);

        void postDelayed(Runnable runnable, long delayMs);
    }

    static final class ScanDebouncer {
        private final Scheduler scheduler;
        private final long delayMs;
        private final Runnable scanTask;
        private boolean paused;
        private boolean cancelled;
        private boolean pending;

        ScanDebouncer(Scheduler scheduler, long delayMs, Runnable action) {
            this.scheduler = scheduler;
            this.delayMs = Math.max(0L, delayMs);
            this.scanTask = () -> {
                if (paused || cancelled) {
                    pending = false;
                    return;
                }
                pending = false;
                if (action != null) {
                    action.run();
                }
            };
        }

        void onLayout() {
            if (paused || cancelled || scheduler == null) {
                return;
            }
            scheduler.removeCallbacks(scanTask);
            pending = true;
            scheduler.postDelayed(scanTask, delayMs);
        }

        void onPause() {
            paused = true;
            cancelPending();
        }

        void onResume() {
            if (cancelled) {
                return;
            }
            paused = false;
        }

        void cancel() {
            cancelled = true;
            cancelPending();
        }

        void cancelPending() {
            pending = false;
            if (scheduler != null) {
                scheduler.removeCallbacks(scanTask);
            }
        }

        boolean isPending() {
            return pending;
        }

        boolean isPaused() {
            return paused;
        }

        boolean isCancelled() {
            return cancelled;
        }
    }

    private static final class InstallSession {
        final WeakReference<FrameLayout> decorRef;
        final ScanDebouncer debouncer;
        final ViewTreeObserver.OnGlobalLayoutListener layoutListener;
        ViewTreeObserver observedTree;
        View.OnAttachStateChangeListener attachListener;

        InstallSession(FrameLayout decor, ScanDebouncer debouncer) {
            this.decorRef = new WeakReference<>(decor);
            this.debouncer = debouncer;
            this.layoutListener = debouncer::onLayout;
        }

        void detach() {
            debouncer.cancel();
            FrameLayout decor = decorRef.get();
            ViewTreeObserver vto = observedTree != null && observedTree.isAlive()
                    ? observedTree
                    : (decor != null ? decor.getViewTreeObserver() : null);
            if (vto != null && vto.isAlive()) {
                vto.removeOnGlobalLayoutListener(layoutListener);
            }
            observedTree = null;
            if (decor != null && attachListener != null) {
                decor.removeOnAttachStateChangeListener(attachListener);
            }
            attachListener = null;
        }
    }

    public static final class UserRecord {
        public final String uid;
        public final String firstName;
        public final String lastName;
        public final String username;
        public final String profilePictureUrl;
        public final String badge;
        public final String celebrity;

        UserRecord(String uid, String firstName, String lastName, String username,
                   String profilePictureUrl, String badge, String celebrity) {
            this.uid = uid == null ? "" : uid;
            this.firstName = firstName == null ? "" : firstName;
            this.lastName = lastName == null ? "" : lastName;
            this.username = username == null ? "" : username;
            this.profilePictureUrl = profilePictureUrl == null ? "" : profilePictureUrl;
            this.badge = badge == null ? "" : badge;
            this.celebrity = celebrity == null ? "" : celebrity;
        }

        public String displayName() {
            String full = (firstName + " " + lastName).trim();
            if (!full.isEmpty()) return full;
            if (!username.isEmpty()) return "@" + username;
            return uid;
        }
    }

    private static final Map<String, UserRecord> BY_UID =
            Collections.synchronizedMap(new LinkedHashMap<>());

    private LocketFriendInfo() {
    }

    /** Hooked on Lkc5;->c(Lgz3;)Ljava/lang/Object; (User deserializer). */
    public static void recordUser(Object fb5) {
        if (fb5 == null) return;
        try {
            String uid = readString(fb5, "a");
            if (uid == null || uid.isEmpty()) return;
            String first = readString(fb5, "b");
            String last = readString(fb5, "c");
            String username = unwrapFogString(fb5, "e");
            String picUrl = unwrapFogString(fb5, "f");
            String badge = unwrapFogString(fb5, "h");
            String celeb = unwrapFogString(fb5, "i");
            BY_UID.put(uid, new UserRecord(uid, first, last, username, picUrl, badge, celeb));
        } catch (Throwable t) {
            LocketLogger.d(TAG, "recordUser skipped: " + t.getMessage());
        }
    }

    public static UserRecord findByUid(String uid) {
        return uid == null ? null : BY_UID.get(uid);
    }

    public static UserRecord findByDisplayName(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        String needle = text.trim().toLowerCase(Locale.ROOT);
        synchronized (BY_UID) {
            for (UserRecord u : BY_UID.values()) {
                if (u.displayName().toLowerCase(Locale.ROOT).equals(needle)
                        || (!u.username.isEmpty() && u.username.toLowerCase(Locale.ROOT).equals(needle))
                        || (!u.firstName.isEmpty() && u.firstName.toLowerCase(Locale.ROOT).equals(needle))) {
                    return u;
                }
            }
        }
        return null;
    }

    public static List<UserRecord> allUsers() {
        synchronized (BY_UID) {
            return new ArrayList<>(BY_UID.values());
        }
    }

    public static void install(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        android.view.Window window = activity.getWindow();
        if (window == null) return;
        android.view.View decorView = window.getDecorView();
        if (!(decorView instanceof FrameLayout)) return;
        registerLifecycleCallbacks(activity);
        FrameLayout decor = (FrameLayout) decorView;
        decor.post(() -> attachDebouncedListener(activity, decor));
    }

    private static Handler mainHandler() {
        Handler h = cachedMainHandler;
        if (h == null) {
            try {
                Looper looper = Looper.getMainLooper();
                if (looper == null) {
                    return null;
                }
                h = new Handler(looper);
                cachedMainHandler = h;
            } catch (Throwable ignored) {
                // Pure-JVM unit tests have no Android Looper.
                return null;
            }
        }
        return h;
    }

    private static Scheduler createMainScheduler() {
        Handler h = mainHandler();
        if (h == null) {
            return null;
        }
        return new Scheduler() {
            @Override
            public void removeCallbacks(Runnable runnable) {
                h.removeCallbacks(runnable);
            }

            @Override
            public void postDelayed(Runnable runnable, long delayMs) {
                h.postDelayed(runnable, delayMs);
            }
        };
    }

    private static void attachDebouncedListener(Activity activity, FrameLayout decor) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || decor == null || !decor.isAttachedToWindow()) {
            return;
        }
        InstallSession previous;
        synchronized (SESSIONS) {
            InstallSession existing = SESSIONS.get(activity);
            if (existing != null
                    && existing.decorRef.get() == decor
                    && !existing.debouncer.isCancelled()) {
                return;
            }
            previous = existing;
            SESSIONS.remove(activity);
        }
        if (previous != null) {
            previous.detach();
        }
        Scheduler scheduler = createMainScheduler();
        if (scheduler == null) {
            return;
        }
        ScanDebouncer debouncer = new ScanDebouncer(
                scheduler,
                LAYOUT_SCAN_DEBOUNCE_MS,
                () -> {
                    if (activity.isFinishing() || activity.isDestroyed()
                            || !decor.isAttachedToWindow()) {
                        return;
                    }
                    syncFriendListBadges(activity, decor);
                });
        InstallSession session = new InstallSession(decor, debouncer);
        ViewTreeObserver vto = decor.getViewTreeObserver();
        if (vto == null || !vto.isAlive()) {
            debouncer.cancel();
            return;
        }
        session.observedTree = vto;
        vto.addOnGlobalLayoutListener(session.layoutListener);
        View.OnAttachStateChangeListener attachListener = new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                synchronized (SESSIONS) {
                    if (SESSIONS.get(activity) == session) {
                        SESSIONS.remove(activity);
                    }
                }
                session.detach();
            }
        };
        session.attachListener = attachListener;
        decor.addOnAttachStateChangeListener(attachListener);
        synchronized (SESSIONS) {
            SESSIONS.put(activity, session);
        }
    }

    private static void registerLifecycleCallbacks(Activity activity) {
        Application app = activity.getApplication();
        if (app == null) {
            return;
        }
        synchronized (LocketFriendInfo.class) {
            if (lifecycleRegistered) {
                return;
            }
            lifecycleRegistered = true;
        }
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityPaused(Activity paused) {
                if (paused == null) return;
                InstallSession session;
                synchronized (SESSIONS) {
                    session = SESSIONS.get(paused);
                }
                if (session != null) {
                    session.debouncer.onPause();
                }
            }

            @Override
            public void onActivityResumed(Activity resumed) {
                if (resumed == null) return;
                InstallSession session;
                synchronized (SESSIONS) {
                    session = SESSIONS.get(resumed);
                }
                if (session != null) {
                    session.debouncer.onResume();
                }
            }

            @Override
            public void onActivityDestroyed(Activity destroyed) {
                if (destroyed == null) return;
                InstallSession session;
                synchronized (SESSIONS) {
                    session = SESSIONS.remove(destroyed);
                }
                if (session != null) {
                    session.detach();
                }
            }

            @Override
            public void onActivityCreated(Activity a, Bundle b) {
            }

            @Override
            public void onActivityStarted(Activity a) {
            }

            @Override
            public void onActivityStopped(Activity a) {
            }

            @Override
            public void onActivitySaveInstanceState(Activity a, Bundle b) {
            }
        });
    }

    private static void syncFriendListBadges(Activity activity, FrameLayout decor) {
        if (LocketSettings.isPaused() || Build.VERSION.SDK_INT < 21 || BY_UID.isEmpty()) {
            return;
        }
        try {
            AccessibilityNodeInfo root = decor.createAccessibilityNodeInfo();
            if (root == null) return;
            List<MatchedRow> matches = new ArrayList<>();
            boolean inFriendsSheet = scanFriendsSheet(root, matches);
            root.recycle();
            if (!inFriendsSheet || matches.isEmpty()) {
                View existing = decor.findViewWithTag(BADGE_LAYER_TAG);
                if (existing instanceof FrameLayout) {
                    FrameLayout badgeLayer = (FrameLayout) existing;
                    if (badgeLayer.getChildCount() > 0) badgeLayer.removeAllViews();
                    if (badgeLayer.getVisibility() != View.GONE) badgeLayer.setVisibility(View.GONE);
                }
                lastBadgeSignature = "";
                return;
            }
            FrameLayout badgeLayer = findOrCreateBadgeLayer(activity, decor);
            String sig = buildLayoutSignature(matches);
            if (sig.equals(lastBadgeSignature) && badgeLayer.getChildCount() == matches.size()) {
                return;
            }
            lastBadgeSignature = sig;
            badgeLayer.removeAllViews();
            if (badgeLayer.getVisibility() != View.VISIBLE) {
                badgeLayer.setVisibility(View.VISIBLE);
            }
            int[] loc = new int[2];
            decor.getLocationInWindow(loc);
            float d = activity.getResources().getDisplayMetrics().density;
            for (MatchedRow row : matches) {
                TextView chip = new TextView(activity);
                String label = (row.user.username.isEmpty() ? "" : "@" + row.user.username + " · ")
                        + row.user.uid;
                chip.setText(label);
                chip.setTextSize(10.5f);
                chip.setTextColor(0xFFE8B84B);
                chip.setBackgroundColor(0xCC161616);
                int padH = Math.round(6 * d);
                int padV = Math.round(2 * d);
                chip.setPadding(padH, padV, padH, padV);
                chip.setClickable(true);
                chip.setOnClickListener(v -> showUserInfoDialog(activity, row.user));
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.LEFT | Gravity.TOP);
                lp.leftMargin = Math.max(0, row.bounds.left - loc[0]);
                lp.topMargin = Math.max(0, row.bounds.bottom - loc[1]);
                badgeLayer.addView(chip, lp);
            }
        } catch (Throwable ignored) {
        }
    }

    private static String buildLayoutSignature(List<MatchedRow> matches) {
        StringBuilder sb = new StringBuilder();
        for (MatchedRow row : matches) {
            sb.append(row.user.uid).append('@')
                    .append(row.bounds.left).append(',')
                    .append(row.bounds.top).append(',')
                    .append(row.bounds.right).append(',')
                    .append(row.bounds.bottom).append(';');
        }
        return sb.toString();
    }

    private static final Object BADGE_LAYER_TAG = new Object();

    private static FrameLayout findOrCreateBadgeLayer(Activity activity, FrameLayout decor) {
        View existing = decor.findViewWithTag(BADGE_LAYER_TAG);
        if (existing instanceof FrameLayout) {
            return (FrameLayout) existing;
        }
        FrameLayout layer = new FrameLayout(activity);
        layer.setTag(BADGE_LAYER_TAG);
        layer.setClickable(false);
        layer.setFocusable(false);
        decor.addView(layer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return layer;
    }

    private static final class MatchedRow {
        final UserRecord user;
        final Rect bounds;
        MatchedRow(UserRecord user, Rect bounds) {
            this.user = user;
            this.bounds = bounds;
        }
    }

    private static boolean scanFriendsSheet(AccessibilityNodeInfo node, List<MatchedRow> out) {
        if (node == null) return false;
        boolean foundHeader = false;
        try {
            CharSequence text = node.getText();
            if (text != null) {
                String s = text.toString();
                if (s.contains("Your Friends") || s.contains("Bạn bè")
                        || (s.contains("Friends") && s.contains("20"))) {
                    foundHeader = true;
                }
                UserRecord u = findByDisplayName(s);
                if (u != null) {
                    Rect r = new Rect();
                    node.getBoundsInScreen(r);
                    if (!r.isEmpty() && r.top > 200) {
                        out.add(new MatchedRow(u, r));
                    }
                }
            }
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) {
                    if (scanFriendsSheet(child, out)) {
                        foundHeader = true;
                    }
                    child.recycle();
                }
            }
        } catch (Throwable ignored) {
        }
        return foundHeader;
    }

    public static void showUserInfoDialog(Activity activity, UserRecord user) {
        if (!LocketUiKit.isActivityAlive(activity) || user == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append("Name: ").append(user.displayName()).append("\n");
        String nickname = LocketFriendExtras.resolveDisplayName(user.uid, user.displayName());
        if (nickname != null && !nickname.equals(user.displayName())) {
            sb.append("Nickname: ").append(nickname).append("\n");
        }
        sb.append("Username: ").append(user.username.isEmpty() ? "(none)" : "@" + user.username).append("\n");
        sb.append("UID: ").append(user.uid);
        if (!user.badge.isEmpty()) {
            sb.append("\nBadge: ").append(user.badge);
        }
        if (!user.celebrity.isEmpty()) {
            sb.append("\nCelebrity: ").append(user.celebrity);
        }
        if (!user.profilePictureUrl.isEmpty()) {
            sb.append("\nAvatar: ").append(user.profilePictureUrl);
        }
        final String fullInfo = sb.toString();
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(user.displayName())
                .setMessage(fullInfo)
                .setPositiveButton("Copy UID", (d, w) -> copy(activity, "UID", user.uid))
                .setNeutralButton("Copy @user", (d, w) -> copy(activity, "Username",
                        user.username.isEmpty() ? user.uid : "@" + user.username))
                .setNegativeButton("Close", null);
        LocketUiKit.showIfAlive(activity, builder.create());
    }

    private static void copy(Context context, String label, String value) {
        ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, value));
            Toast.makeText(context, "Copied " + label, Toast.LENGTH_SHORT).show();
        }
    }

    private static String readString(Object obj, String field) {
        try {
            Field f = obj.getClass().getField(field);
            Object v = f.get(obj);
            return v instanceof String ? (String) v : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String unwrapFogString(Object obj, String field) {
        try {
            Field f = obj.getClass().getField(field);
            Object fog = f.get(obj);
            if (fog == null) return "";
            Field val = fog.getClass().getField("a");
            Object inner = val.get(fog);
            return inner == null ? "" : String.valueOf(inner);
        } catch (Throwable ignored) {
            return "";
        }
    }
}
