package me.toidicakhia.extension.player;

import android.app.Activity;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.ActionMode;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.KeyboardShortcutGroup;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SearchEvent;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ImageView;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Unlocks the FullHD entry of VTVGo's own Flutter quality menu.
 *
 * VTVGo renders the player controls and the quality picker in Dart. There is
 * no public API that lets a Java extension add a widget to that tree, so the
 * extension does not draw another button on top of the player. Instead it
 * watches taps on the Flutter quality list (the nodes are exposed through the
 * Flutter semantics bridge), applies the 1080p track limits directly to
 * BetterPlayer and dismisses the premium upsell that the app would show for
 * the same selection.
 *
 * For VTV live channels the free master playlist is upgraded to the paid
 * master, which keeps 720p/480p/360p and adds the 1080p variants. The default
 * live cap stays at 720p, so the lower presets keep working; the FullHD entry
 * raises the cap to 1920x1080.
 *
 * The result is the app's real Flutter button and menu, with the same
 * show/hide animation and hit box, while the selected quality can exceed the
 * limit of the current package.
 */
public final class VideoQualityControl {

    private static final int[] WIDTHS = {0, 1920, 1280, 854, 640};
    private static final int[] HEIGHTS = {0, 1080, 720, 480, 360};
    private static final int FULL_HD_INDEX = 1;
    private static final int APP_DEFAULT_INDEX = 0;

    private static final List<WeakReference<Object>> PLAYERS = new CopyOnWriteArrayList<>();
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static final Runnable DISMISS_UPSELL = VideoQualityControl::dismissUpsell;
    private static final Runnable KEEP_CALLBACK = new Runnable() {
        @Override
        public void run() {
            Activity activity = activityRef.get();
            if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            installTouchCallback(activity);
            keepSemanticsAlive(activity);
            HANDLER.postDelayed(this, 1000);
        }
    };
    private static final int MAX_DISMISS_ATTEMPTS = 30;
    private static final Pattern FREE_LIVE_MASTER = Pattern.compile(
        "(/hls/vtv/live/[^/]+)/free/(master\\.m3u8)"
    );
    private static final Map<Object, Boolean> LIVE_PLAYERS =
        Collections.synchronizedMap(new WeakHashMap<>());

    private static WeakReference<Activity> activityRef = new WeakReference<>(null);
    private static volatile int qualityIndex = APP_DEFAULT_INDEX;
    private static volatile int appWidth;
    private static volatile int appHeight;
    private static volatile int appBitrate;
    private static boolean internalChange;

    private static Object semanticsBridge;
    private static Object flutterJni;
    private static long lastSemanticsAttempt;

    private static final Rect fullHdRow = new Rect();
    private static final List<Rect> otherQualityRows = new ArrayList<>();
    private static final Rect upsellDismiss = new Rect();
    private static int dismissAttempts;
    private static boolean loginPrompt;
    private static boolean premiumPrompt;

    private VideoQualityControl() {
    }

    /**
     * Upgrades a free VTV live master playlist to the paid master. The paid
     * master keeps every quality (1080p, 720p, 480p, 360p), so the app's own
     * quality menu and lower presets keep working.
     */
    public static String rewriteStreamUrl(Object player, String url) {
        if (url == null || !url.contains("/hls/vtv/live/")) {
            return url;
        }
        Matcher matcher = FREE_LIVE_MASTER.matcher(url);
        if (!matcher.find()) {
            return url;
        }
        if (player != null) {
            LIVE_PLAYERS.put(player, Boolean.TRUE);
            applyDefaultCap(player);
        }
        return matcher.replaceFirst("$1/$2");
    }

    /**
     * Returns the parameters that the patched BetterPlayer.setTrackParameters
     * call should apply.
     *
     * "Tự động" keeps the values requested by the app, so its own quality menu
     * and limits keep working. For an upgraded VTV live stream the free 720p
     * ceiling is kept as the default, and the 1080p entry raises it.
     */
    public static int[] resolve(Object player, int width, int height, int bitrate) {
        if (!internalChange && width > 0 && height > 0) {
            appWidth = width;
            appHeight = height;
            appBitrate = bitrate;
        }
        int index = qualityIndex;
        if (index == APP_DEFAULT_INDEX) {
            if (width == 0 && height == 0 && LIVE_PLAYERS.containsKey(player)) {
                return new int[]{1280, 720, 0};
            }
            return new int[]{width, height, bitrate};
        }
        return new int[]{WIDTHS[index], HEIGHTS[index], 0};
    }

    private static void applyDefaultCap(Object player) {
        try {
            Method method = player.getClass().getMethod(
                "setTrackParameters", int.class, int.class, int.class
            );
            internalChange = true;
            try {
                method.invoke(player, 1280, 720, 0);
            } finally {
                internalChange = false;
            }
        } catch (Throwable ignored) {
        }
    }

    public static void install(Activity activity) {
        if (activity == null) {
            return;
        }
        activityRef = new WeakReference<>(activity);
        semanticsBridge = null;
        lastSemanticsAttempt = 0;
        HANDLER.removeCallbacks(KEEP_CALLBACK);
        HANDLER.post(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            installTouchCallback(activity);
            enableSemantics(activity);
            HANDLER.postDelayed(KEEP_CALLBACK, 1000);
        });
    }

    public static void register(Object player) {
        if (player == null) {
            return;
        }
        for (WeakReference<Object> reference : PLAYERS) {
            if (reference.get() == player) {
                return;
            }
        }
        PLAYERS.add(new WeakReference<>(player));
    }

    public static void unregister(Object player) {
        for (Iterator<WeakReference<Object>> iterator = PLAYERS.iterator(); iterator.hasNext(); ) {
            Object registered = iterator.next().get();
            if (registered == null || registered == player) {
                iterator.remove();
            }
        }
    }

    /**
     * Wraps the window callback once so every touch passes through the helper
     * before Flutter receives it. The callback is restored on the next resume
     * if another part of the app replaces it.
     */
    private static void installTouchCallback(Activity activity) {
        Window window = activity.getWindow();
        if (window == null) {
            return;
        }
        Window.Callback current = window.getCallback();
        if (current instanceof TouchCallback) {
            ((TouchCallback) current).activityRef = new WeakReference<>(activity);
            return;
        }
        Window.Callback delegate = current != null ? current : activity;
        window.setCallback(new TouchCallback(delegate, activity));
    }

    private static final class TouchCallback implements Window.Callback {

        private final Window.Callback delegate;
        private WeakReference<Activity> activityRef;

        TouchCallback(Window.Callback delegate, Activity activity) {
            this.delegate = delegate;
            this.activityRef = new WeakReference<>(activity);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            Activity activity = activityRef.get();
            if (activity == null
                || activity.isFinishing()
                || activity.isDestroyed()
                || activity.isInPictureInPictureMode()) {
                return delegate.dispatchTouchEvent(event);
            }
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                observeTap(activity, event);
            }
            return delegate.dispatchTouchEvent(event);
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            return delegate.dispatchKeyEvent(event);
        }

        @Override
        public boolean dispatchKeyShortcutEvent(KeyEvent event) {
            return delegate.dispatchKeyShortcutEvent(event);
        }

        @Override
        public boolean dispatchTrackballEvent(MotionEvent event) {
            return delegate.dispatchTrackballEvent(event);
        }

        @Override
        public boolean dispatchGenericMotionEvent(MotionEvent event) {
            return delegate.dispatchGenericMotionEvent(event);
        }

        @Override
        public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) {
            return delegate.dispatchPopulateAccessibilityEvent(event);
        }

        @Override
        public View onCreatePanelView(int featureId) {
            return delegate.onCreatePanelView(featureId);
        }

        @Override
        public boolean onCreatePanelMenu(int featureId, Menu menu) {
            return delegate.onCreatePanelMenu(featureId, menu);
        }

        @Override
        public boolean onPreparePanel(int featureId, View view, Menu menu) {
            return delegate.onPreparePanel(featureId, view, menu);
        }

        @Override
        public boolean onMenuOpened(int featureId, Menu menu) {
            return delegate.onMenuOpened(featureId, menu);
        }

        @Override
        public boolean onMenuItemSelected(int featureId, MenuItem item) {
            return delegate.onMenuItemSelected(featureId, item);
        }

        @Override
        public void onWindowAttributesChanged(WindowManager.LayoutParams attrs) {
            delegate.onWindowAttributesChanged(attrs);
        }

        @Override
        public void onContentChanged() {
            delegate.onContentChanged();
        }

        @Override
        public void onWindowFocusChanged(boolean hasFocus) {
            delegate.onWindowFocusChanged(hasFocus);
        }

        @Override
        public void onAttachedToWindow() {
            delegate.onAttachedToWindow();
        }

        @Override
        public void onDetachedFromWindow() {
            delegate.onDetachedFromWindow();
        }

        @Override
        public void onPanelClosed(int featureId, Menu menu) {
            delegate.onPanelClosed(featureId, menu);
        }

        @Override
        public boolean onSearchRequested() {
            return delegate.onSearchRequested();
        }

        @Override
        public boolean onSearchRequested(SearchEvent searchEvent) {
            return delegate.onSearchRequested(searchEvent);
        }

        @Override
        public ActionMode onWindowStartingActionMode(ActionMode.Callback callback) {
            return delegate.onWindowStartingActionMode(callback);
        }

        @Override
        public ActionMode onWindowStartingActionMode(ActionMode.Callback callback, int type) {
            return delegate.onWindowStartingActionMode(callback, type);
        }

        @Override
        public void onActionModeStarted(ActionMode mode) {
            delegate.onActionModeStarted(mode);
        }

        @Override
        public void onActionModeFinished(ActionMode mode) {
            delegate.onActionModeFinished(mode);
        }

        @Override
        public void onPointerCaptureChanged(boolean hasCapture) {
            delegate.onPointerCaptureChanged(hasCapture);
        }

        @Override
        public void onProvideKeyboardShortcuts(
            List<KeyboardShortcutGroup> data,
            Menu menu,
            int deviceId
        ) {
            delegate.onProvideKeyboardShortcuts(data, menu, deviceId);
        }
    }

    /**
     * The app's quality list is a Flutter overlay, not an Android dialog. Its
     * rows are clickable semantics nodes, so the extension can recognise the
     * FullHD row without changing the widget tree. The tap is allowed to reach
     * Flutter so the app closes the list normally; the quality override is
     * applied on the side and the premium sheet that follows is dismissed.
     */
    private static void observeTap(Activity activity, MotionEvent event) {
        boolean active = hasActivePlayer();
        if (!active) {
            return;
        }
        readNodes(activity);
        int x = (int) event.getRawX();
        int y = (int) event.getRawY();
        if (fullHdRow.contains(x, y)) {
            qualityIndex = FULL_HD_INDEX;
            applyToAll();
            scheduleUpsellDismiss();
            return;
        }
        for (Rect row : otherQualityRows) {
            if (row.contains(x, y)) {
                qualityIndex = APP_DEFAULT_INDEX;
                return;
            }
        }
    }

    private static void scheduleUpsellDismiss() {
        dismissAttempts = 0;
        upsellDismiss.setEmpty();
        HANDLER.removeCallbacks(DISMISS_UPSELL);
        HANDLER.postDelayed(DISMISS_UPSELL, 120);
    }

    private static void dismissUpsell() {
        Activity activity = activityRef.get();
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        if (dismissAttempts++ >= MAX_DISMISS_ATTEMPTS) {
            return;
        }
        readNodes(activity);
        if (loginPrompt || premiumPrompt) {
            sendBack(activity);
            return;
        }
        if (upsellDismiss.isEmpty()) {
            HANDLER.postDelayed(DISMISS_UPSELL, 100);
            return;
        }
        tap(activity, upsellDismiss.centerX(), upsellDismiss.centerY());
        HANDLER.postDelayed(DISMISS_UPSELL, 180);
    }

    private static void sendBack(Activity activity) {
        long now = SystemClock.uptimeMillis();
        KeyEvent down = new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0);
        KeyEvent up = new KeyEvent(now, now + 30, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0);
        activity.dispatchKeyEvent(down);
        activity.dispatchKeyEvent(up);
    }

    private static void tap(Activity activity, int screenX, int screenY) {
        View decor = activity.getWindow() == null
            ? null
            : activity.getWindow().getDecorView();
        if (decor == null) {
            return;
        }
        int[] location = new int[2];
        decor.getLocationOnScreen(location);
        float x = screenX - location[0];
        float y = screenY - location[1];
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, x, y, 0);
        down.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        up.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        activity.dispatchTouchEvent(down);
        activity.dispatchTouchEvent(up);
        down.recycle();
        up.recycle();
    }

    private static void readNodes(Activity activity) {
        fullHdRow.setEmpty();
        otherQualityRows.clear();
        upsellDismiss.setEmpty();
        loginPrompt = false;
        premiumPrompt = false;
        ensureSemantics(activity);
        if (semanticsBridge == null) {
            return;
        }
        try {
            HashMap<?, ?> nodes = findSemanticsNodes();
            if (nodes == null) {
                reenableSemantics();
                return;
            }
            Method create = semanticsBridge.getClass().getMethod(
                "createAccessibilityNodeInfo", int.class
            );
            Rect rect = new Rect();
            for (Object key : nodes.keySet()) {
                AccessibilityNodeInfo node = null;
                try {
                    node = (AccessibilityNodeInfo) create.invoke(
                        semanticsBridge, (Integer) key
                    );
                    if (node == null) {
                        continue;
                    }
                    CharSequence description = node.getContentDescription();
                    if (description == null) {
                        continue;
                    }
                    String text = description.toString();
                    node.getBoundsInScreen(rect);
                    if (text.contains("Bạn phải đăng nhập")) {
                        loginPrompt = true;
                    }
                    if (text.contains("Nâng cấp gói dịch vụ") || text.equals("Nâng cấp ngay")) {
                        premiumPrompt = true;
                    }
                    if (text.equals("Để sau")) {
                        upsellDismiss.set(rect);
                    }
                    if (!node.isClickable()) {
                        continue;
                    }
                    if (isFullHd(text)) {
                        fullHdRow.set(rect);
                    } else if (isOtherQuality(text)) {
                        otherQualityRows.add(new Rect(rect));
                    }
                } catch (Throwable ignored) {
                } finally {
                    if (node != null) {
                        node.recycle();
                    }
                }
            }
        } catch (Throwable ignored) {
            semanticsBridge = null;
        }
    }

    private static boolean isFullHd(String text) {
        return text.startsWith("FullHD") || text.contains("1080p");
    }

    private static boolean isOtherQuality(String text) {
        if (text.contains("Chất lượng")) {
            return false;
        }
        return text.startsWith("Tự động")
            || text.startsWith("HD")
            || text.startsWith("SD")
            || text.startsWith("360")
            || text.startsWith("480")
            || text.startsWith("720");
    }

    private static HashMap<?, ?> findSemanticsNodes() throws Exception {
        for (Field field : semanticsBridge.getClass().getDeclaredFields()) {
            field.setAccessible(true);
            Object value = field.get(semanticsBridge);
            if (value instanceof HashMap && !((HashMap<?, ?>) value).isEmpty()) {
                Object first = ((HashMap<?, ?>) value).values().iterator().next();
                if (first != null && isNamed(first.getClass(), "io.flutter.view.c")) {
                    return (HashMap<?, ?>) value;
                }
            }
        }
        return null;
    }

    /**
     * Turns Flutter semantics on through the engine, so the quality rows are
     * available even when no accessibility service is running.
     */
    private static void ensureSemantics(Activity activity) {
        if (semanticsBridge != null) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (now - lastSemanticsAttempt < 1500) {
            return;
        }
        lastSemanticsAttempt = now;
        enableSemantics(activity);
    }

    private static void enableSemantics(Activity activity) {
        try {
            ViewGroup content = activity.findViewById(android.R.id.content);
            ViewGroup flutterView = content == null ? null : findFlutterView(content);
            if (flutterView == null) {
                return;
            }
            for (Field field : flutterView.getClass().getDeclaredFields()) {
                field.setAccessible(true);
                Object value = field.get(flutterView);
                if (value != null && isNamed(value.getClass(), "io.flutter.view.d")) {
                    semanticsBridge = value;
                    break;
                }
            }
            flutterJni = findNestedFieldValue(
                flutterView, "io.flutter.embedding.engine.FlutterJNI"
            );
            if (flutterJni != null) {
                Method method = flutterJni.getClass().getMethod(
                    "setSemanticsEnabled", boolean.class
                );
                method.invoke(flutterJni, true);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Flutter turns the semantics tree off when no accessibility client is
     * connected. The quality rows are only exposed through that tree, so the
     * heartbeat keeps it enabled while the player is in the foreground.
     */
    private static void keepSemanticsAlive(Activity activity) {
        try {
            if (flutterJni == null) {
                enableSemantics(activity);
            }
            if (flutterJni != null) {
                Method method = flutterJni.getClass().getMethod(
                    "setSemanticsEnabled", boolean.class
                );
                method.invoke(flutterJni, true);
            }
            if (semanticsBridge != null && findSemanticsNodes() == null) {
                reenableSemantics();
            }
        } catch (Throwable ignored) {
        }
    }

    private static void reenableSemantics() {
        long now = SystemClock.uptimeMillis();
        if (now - lastSemanticsAttempt < 2000 || flutterJni == null) {
            return;
        }
        lastSemanticsAttempt = now;
        try {
            Method method = flutterJni.getClass().getMethod(
                "setSemanticsEnabled", boolean.class
            );
            method.invoke(flutterJni, true);
        } catch (Throwable ignored) {
        }
    }

    private static Object findNestedFieldValue(Object target, String typeName) {
        Class<?> type = target.getClass();
        while (type != null) {
            for (Field field : type.getDeclaredFields()) {
                try {
                    field.setAccessible(true);
                    Object value = field.get(target);
                    if (value == null) {
                        continue;
                    }
                    if (isNamed(value.getClass(), typeName)) {
                        return value;
                    }
                    Class<?> innerType = value.getClass();
                    while (innerType != null) {
                        for (Field inner : innerType.getDeclaredFields()) {
                            try {
                                inner.setAccessible(true);
                                Object nested = inner.get(value);
                                if (nested != null && isNamed(nested.getClass(), typeName)) {
                                    return nested;
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                        innerType = innerType.getSuperclass();
                    }
                } catch (Throwable ignored) {
                }
            }
            type = type.getSuperclass();
        }
        return null;
    }

    private static boolean isNamed(Class<?> type, String name) {
        while (type != null) {
            if (name.equals(type.getName())) {
                return true;
            }
            type = type.getSuperclass();
        }
        return false;
    }

    /**
     * The Flutter view class name is obfuscated in release builds, so it is
     * identified by its rendering surface child instead.
     */
    private static ViewGroup findFlutterView(ViewGroup root) {
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (!(child instanceof ViewGroup)) {
                continue;
            }
            ViewGroup group = (ViewGroup) child;
            for (int j = 0; j < group.getChildCount(); j++) {
                View surface = group.getChildAt(j);
                if (surface instanceof SurfaceView
                    || surface instanceof TextureView
                    || surface instanceof ImageView) {
                    return group;
                }
            }
        }
        return null;
    }

    private static boolean hasActivePlayer() {
        for (Iterator<WeakReference<Object>> iterator = PLAYERS.iterator(); iterator.hasNext(); ) {
            Object player = iterator.next().get();
            if (player == null) {
                iterator.remove();
            } else if (isPlayerActive(player)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPlayerActive(Object player) {
        try {
            Object exoPlayer = getExoPlayer(player);
            if (exoPlayer == null) {
                return false;
            }
            int state = getPlaybackState(exoPlayer);
            if (state == 2 || state == 3) { // BUFFERING or READY
                return true;
            }
            Method playWhenReadyMethod = exoPlayer.getClass().getMethod("getPlayWhenReady");
            return (Boolean) playWhenReadyMethod.invoke(exoPlayer);
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static Object getExoPlayer(Object player) throws Exception {
        Field field = player.getClass().getDeclaredField("exoPlayer");
        field.setAccessible(true);
        return field.get(player);
    }

    private static int getPlaybackState(Object exoPlayer) throws Exception {
        Method stateMethod = exoPlayer.getClass().getMethod("getPlaybackState");
        return (Integer) stateMethod.invoke(exoPlayer);
    }

    private static void applyToAll() {
        for (WeakReference<Object> reference : PLAYERS) {
            Object player = reference.get();
            if (player != null) {
                applyTo(player);
            }
        }
    }

    private static void applyTo(Object player) {
        try {
            int index = qualityIndex;
            Method method = player.getClass().getMethod(
                "setTrackParameters", int.class, int.class, int.class
            );
            internalChange = true;
            try {
                if (index == APP_DEFAULT_INDEX && appWidth > 0 && appHeight > 0) {
                    method.invoke(player, appWidth, appHeight, appBitrate);
                } else if (index == APP_DEFAULT_INDEX) {
                    method.invoke(player, 0, 0, 0);
                } else {
                    method.invoke(player, WIDTHS[index], HEIGHTS[index], 0);
                }
            } finally {
                internalChange = false;
            }
        } catch (Throwable ignored) {
        }
    }
}
