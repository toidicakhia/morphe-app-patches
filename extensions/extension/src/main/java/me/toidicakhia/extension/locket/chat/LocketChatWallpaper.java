/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.AtomicFile;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageButton;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.history.LocketVipStore;
import me.toidicakhia.extension.locket.settings.FeatureHandle;
import me.toidicakhia.extension.locket.settings.LocketPreferences;
import me.toidicakhia.extension.locket.ui.LocketComposeBridge;
import me.toidicakhia.extension.locket.ui.LocketFilePicker;
import me.toidicakhia.extension.locket.ui.LocketIcons;
import me.toidicakhia.extension.locket.ui.LocketUiKit;
import me.toidicakhia.extension.shared.settings.IntSetting;
import me.toidicakhia.extension.shared.reflect.Reflect;
import me.toidicakhia.extension.shared.reflect.ReflectField;
import me.toidicakhia.extension.shared.reflect.ReflectMethod;
import me.toidicakhia.extension.shared.reflect.ReflectProxy;
import kotlin.jvm.functions.Function1;

/** Local wallpaper drawn behind the stock conversation message list. */
public final class LocketChatWallpaper {
    public static final FeatureHandle FEATURE = new FeatureHandle("chatWallpaper");

    private static final IntSetting MODE = new IntSetting(
            "locket_extra_chat_wallpaper_mode", 0, LocketPreferences.PROVIDER);
    private static final String TITLE = "locket.chat_wallpaper";
    private static final String CHAT_MODE_PREFIX = "locket_extra_chat_wallpaper_chat_mode_";
    private static final String CHAT_IMAGE_PREFIX = "locket-chat-wallpaper-chat-";
    private static final int IMAGE_EDGE = 1440;
    private static final int BLUR_EDGE = 64;
    private static final int MAX_SNAP_BYTES = 4 * 1024 * 1024;
    private static final int BLACK = 0xFF000000;
    private static final int IMAGE_SCRIM = 0x99000000;
    private static final String TAG = "LocketChatWallpaper";
    private static final ExecutorService FILE_WORKER = Executors.newSingleThreadExecutor();
    private static final ExecutorService SNAP_WORKER = Executors.newSingleThreadExecutor();
    private static final Map<String, Bitmap> SNAP_CACHE = new LinkedHashMap<>(8, 0.75f, true);
    private static final Map<String, Bitmap> CHAT_IMAGES = new LinkedHashMap<>();
    private static final Set<String> CHAT_IMAGE_LOADS = new HashSet<>();

    // Accessed on the main thread. Workers publish changes there before invalidating Compose.
    private static Bitmap customImage;
    private static boolean customLoadStarted;
    private static int selectionVersion;
    private static boolean snapLoading;
    private static volatile String activeChatKey;

    private LocketChatWallpaper() {}

    enum Mode {
        STOCK(0, "stock"), CUSTOM_IMAGE(1, "custom_image"), AMOLED(2, "amoled"), BLURRED_SNAP(3, "blurred_snap");

        final int id;
        final String labelKey;

        Mode(int id, String label) {
            this.id = id;
            this.labelKey = TITLE + "_" + label;
        }

        static Mode fromId(int id) {
            return switch (id) {
                case 1 -> CUSTOM_IMAGE;
                case 2 -> AMOLED;
                case 3 -> BLURRED_SNAP;
                default -> STOCK;
            };
        }

        String label() {
            return LocketStrings.t(labelKey);
        }
    }

    public static void markApplied() {
        FEATURE.markApplied();
    }

    public static boolean hasOverride() {
        return savedMode() != Mode.STOCK;
    }

    public static String label() {
        return savedMode().label();
    }

    public static AlertDialog createPicker(Activity host, Runnable onSaved) {
        Mode[] modes = Mode.values();
        String[] labels = new String[modes.length];
        for (int i = 0; i < modes.length; i++) {
            labels[i] = modes[i].label();
        }

        return new AlertDialog.Builder(host)
                .setTitle(LocketStrings.t(TITLE))
                .setSingleChoiceItems(labels, savedMode().ordinal(), (dialog, which) -> {
                    dialog.dismiss();
                    Mode mode = modes[which];
                    if (mode == Mode.CUSTOM_IMAGE && !wallpaperFile(host).getBaseFile().isFile()) {
                        chooseImage(host, onSaved);
                    } else {
                        selectionVersion++;
                        saveMode(host, mode, onSaved);
                    }
                })
                .setNeutralButton(LocketStrings.t("locket.chat_wallpaper_choose_image"),
                        (dialog, which) -> chooseImage(host, onSaved))
                .setNegativeButton(LocketStrings.t("locket.cancel"), null)
                .create();
    }

    /** Hooked at the entry of the direct chat composable to key per-chat overrides. */
    public static void captureDirect(Object vm) {
        activeChatKey = chatKeyFor(vm, false);
    }

    /** Hooked at the entry of the group chat composable to key per-chat overrides. */
    public static void captureGroup(Object vm) {
        activeChatKey = chatKeyFor(vm, true);
    }

    static String chatKeyFor(Object vm, boolean group) {
        if (vm == null) return null;
        if (group) {
            String id = readString(vm, "b");
            return id == null || id.isEmpty() ? null : "g:" + id;
        }
        String peer = readString(vm, "d");
        if (peer != null && !peer.isEmpty()) return "p:" + peer;
        String conversation = readString(vm, "e");
        return conversation == null || conversation.isEmpty() ? null : "d:" + conversation;
    }

    static String activeChatKeyForTest() {
        return activeChatKey;
    }

    static void setActiveChatKeyForTest(String key) {
        activeChatKey = key;
    }

    static String readString(Object target, String field) {
        try {
            Object value = Reflect.field(target.getClass(), field).get(target);
            return value instanceof String ? (String) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static AlertDialog createChatPicker(Activity host, String key, Runnable onSaved) {
        Mode[] modes = Mode.values();
        String[] labels = new String[modes.length + 1];
        labels[0] = LocketStrings.t("locket.chat_wallpaper_use_default");
        for (int i = 0; i < modes.length; i++) {
            labels[i + 1] = modes[i].label();
        }
        Mode override = savedChatMode(key);
        int selected = override == null ? 0 : override.ordinal() + 1;
        return new AlertDialog.Builder(host)
                .setTitle(LocketStrings.t("locket.chat_wallpaper_chat_title"))
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 0) {
                        saveChatMode(host, key, null, onSaved);
                        return;
                    }
                    Mode mode = modes[which - 1];
                    if (mode == Mode.CUSTOM_IMAGE && !chatFile(host, key).getBaseFile().isFile()) {
                        chooseChatImage(host, key, onSaved);
                    } else {
                        selectionVersion++;
                        saveChatMode(host, key, mode, onSaved);
                    }
                })
                .setNeutralButton(LocketStrings.t("locket.chat_wallpaper_choose_image"),
                        (dialog, which) -> chooseChatImage(host, key, onSaved))
                .setNegativeButton(LocketStrings.t("locket.cancel"), null)
                .create();
    }

    /** Called while composing the message list, with the current conversation's GroupMessageView list. */
    public static Object background(Object modifier, List<?> messages) {
        if (!FEATURE.isApplied()) return modifier;
        LocketComposeBridge.observeSettingsTick();
        String chatKey = activeChatKey;
        Mode mode = modeFor(chatKey);
        Context context = LocketPreferences.getAppContext();
        Bitmap image = switch (mode) {
            case CUSTOM_IMAGE -> chatImage(context, chatKey);
            case BLURRED_SNAP -> blurredSnap(newestThumbnail(messages));
            default -> null;
        };
        if (mode != Mode.AMOLED && image == null) return modifier;

        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        RectF destination = new RectF();
        return LocketComposeBridge.drawBehind(modifier, (canvas, width, height, density) -> {
            if (image != null) {
                drawImage(canvas, width, height, image, paint, destination);
            } else {
                paint.setColor(BLACK);
                canvas.drawRect(0, 0, width, height, paint);
            }
        });
    }

    static Mode savedMode() {
        return Mode.fromId(MODE.get());
    }

    static Mode activeMode() {
        return FEATURE.isActive() ? savedMode() : Mode.STOCK;
    }

    static Mode savedChatMode(String key) {
        if (key == null || key.isEmpty()) return null;
        SharedPreferences preferences = LocketPreferences.get();
        if (preferences == null) return null;
        try {
            int id = preferences.getInt(CHAT_MODE_PREFIX + key, -1);
            return id < 0 ? null : Mode.fromId(id);
        } catch (Throwable ignored) {
            return null;
        }
    }

    static Mode modeFor(String key) {
        if (!FEATURE.isActive()) return Mode.STOCK;
        Mode override = savedChatMode(key);
        return override != null ? override : savedMode();
    }

    public static boolean hasChatOverride(String key) {
        return savedChatMode(key) != null;
    }

    static void writeChatMode(SharedPreferences preferences, String key, Mode mode) {
        if (preferences == null || key == null || key.isEmpty()) return;
        if (mode == null) {
            preferences.edit().remove(CHAT_MODE_PREFIX + key).apply();
        } else {
            preferences.edit().putInt(CHAT_MODE_PREFIX + key, mode.id).apply();
        }
    }

    private static void saveChatMode(Activity host, String key, Mode mode, Runnable onSaved) {
        if (key == null || key.isEmpty()) {
            notifySaved(onSaved);
            return;
        }
        SharedPreferences preferences = LocketPreferences.getForWrite(host);
        writeChatMode(preferences, key, mode);
        LocketPreferences.flush(host);
        LocketComposeBridge.notifySettingsChanged();
        notifySaved(onSaved);
    }

    private static AtomicFile chatFile(Context context, String key) {
        String name = CHAT_IMAGE_PREFIX + Integer.toHexString(key.hashCode()) + ".jpg";
        return new AtomicFile(new File(context.getFilesDir(), name));
    }

    private static void saveMode(Activity host, Mode mode, Runnable onSaved) {
        MODE.set(host, mode.id);
        LocketPreferences.flush(host);
        LocketComposeBridge.notifySettingsChanged();
        notifySaved(onSaved);
    }

    /** Completes a preference change even when the caller has no UI refresh callback. */
    static void notifySaved(Runnable onSaved) {
        if (onSaved != null) onSaved.run();
    }

    private static AtomicFile wallpaperFile(Context context) {
        return new AtomicFile(new File(context.getFilesDir(), "locket-chat-wallpaper.jpg"));
    }

    private static void chooseImage(Activity host, Runnable onSaved) {
        int version = ++selectionVersion;
        Context context = host.getApplicationContext();
        LocketFilePicker.open(host, "image/*", uri -> FILE_WORKER.execute(() -> {
            Bitmap image;
            try {
                image = importImage(context, uri, wallpaperFile(context));
            } catch (IOException | RuntimeException e) {
                host.runOnUiThread(() -> LocketUiKit.toast(host,
                        LocketStrings.t("locket.chat_wallpaper_import_failed")));
                return;
            }
            host.runOnUiThread(() -> {
                customImage = image;
                customLoadStarted = true;
                if (version == selectionVersion) {
                    saveMode(host, Mode.CUSTOM_IMAGE, onSaved);
                } else {
                    LocketComposeBridge.notifySettingsChanged();
                }
            });
        }));
    }

    private static void chooseChatImage(Activity host, String key, Runnable onSaved) {
        if (key == null || key.isEmpty()) return;
        int version = ++selectionVersion;
        Context context = host.getApplicationContext();
        LocketFilePicker.open(host, "image/*", uri -> FILE_WORKER.execute(() -> {
            Bitmap image;
            try {
                image = importImage(context, uri, chatFile(context, key));
            } catch (IOException | RuntimeException e) {
                host.runOnUiThread(() -> LocketUiKit.toast(host,
                        LocketStrings.t("locket.chat_wallpaper_import_failed")));
                return;
            }
            host.runOnUiThread(() -> {
                CHAT_IMAGES.put(key, image);
                if (CHAT_IMAGES.size() > 8) {
                    CHAT_IMAGES.remove(CHAT_IMAGES.keySet().iterator().next());
                }
                if (version == selectionVersion) {
                    saveChatMode(host, key, Mode.CUSTOM_IMAGE, onSaved);
                } else {
                    LocketComposeBridge.notifySettingsChanged();
                }
            });
        }));
    }

    private static Bitmap importImage(Context context, Uri uri, AtomicFile file) throws IOException {
        Bitmap image;
        if (Build.VERSION.SDK_INT >= 28) {
            image = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.getContentResolver(), uri),
                    (decoder, info, source) -> {
                        int width = info.getSize().getWidth();
                        int height = info.getSize().getHeight();
                        float scale = Math.min(1f, (float) IMAGE_EDGE / Math.max(width, height));
                        decoder.setTargetSize(Math.max(1, Math.round(width * scale)),
                                Math.max(1, Math.round(height * scale)));
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    });
        } else {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(stream, null, options);
            }
            prepareDecode(options, IMAGE_EDGE);
            try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
                image = BitmapFactory.decodeStream(stream, null, options);
            }
        }
        if (image == null) throw new IOException("Could not decode wallpaper image");

        FileOutputStream output = file.startWrite();
        boolean saved = false;
        try {
            saved = image.compress(Bitmap.CompressFormat.JPEG, 90, output);
            if (!saved) throw new IOException("Could not save wallpaper image");
        } finally {
            if (saved) {
                file.finishWrite(output);
            } else {
                file.failWrite(output);
            }
        }
        return image;
    }

    private static Bitmap chatImage(Context context, String key) {
        if (key == null || key.isEmpty()) return customImage(context);
        if (CHAT_IMAGES.containsKey(key)) return CHAT_IMAGES.get(key);
        if (context == null) return null;
        AtomicFile file = chatFile(context, key);
        if (!file.getBaseFile().isFile()) return customImage(context);
        if (CHAT_IMAGE_LOADS.add(key)) {
            Handler main = new Handler(Looper.getMainLooper());
            FILE_WORKER.execute(() -> {
                Bitmap image;
                try (InputStream stream = file.openRead()) {
                    image = BitmapFactory.decodeStream(stream);
                } catch (IOException | RuntimeException e) {
                    image = null;
                }
                Bitmap loaded = image;
                main.post(() -> {
                    CHAT_IMAGE_LOADS.remove(key);
                    if (loaded != null) {
                        CHAT_IMAGES.put(key, loaded);
                        if (CHAT_IMAGES.size() > 8) {
                            CHAT_IMAGES.remove(CHAT_IMAGES.keySet().iterator().next());
                        }
                    }
                    LocketComposeBridge.notifySettingsChanged();
                });
            });
        }
        return null;
    }

    private static Bitmap customImage(Context context) {
        if (context != null && !customLoadStarted) {
            customLoadStarted = true;
            Handler main = new Handler(Looper.getMainLooper());
            FILE_WORKER.execute(() -> {
                Bitmap image;
                try (InputStream stream = wallpaperFile(context).openRead()) {
                    image = BitmapFactory.decodeStream(stream);
                } catch (IOException | RuntimeException e) {
                    image = null;
                }
                Bitmap loaded = image;
                main.post(() -> {
                    customImage = loaded;
                    LocketComposeBridge.notifySettingsChanged();
                });
            });
        }
        return customImage;
    }

    private static Bitmap blurredSnap(String url) {
        if (url == null) return null;
        if (SNAP_CACHE.containsKey(url)) return SNAP_CACHE.get(url);
        if (!snapLoading) {
            snapLoading = true;
            Handler main = new Handler(Looper.getMainLooper());
            SNAP_WORKER.execute(() -> {
                Bitmap image;
                try {
                    image = loadSnap(url);
                } catch (IOException | RuntimeException e) {
                    image = null;
                }
                Bitmap loaded = image;
                main.post(() -> {
                    SNAP_CACHE.put(url, loaded);
                    if (SNAP_CACHE.size() > 8) {
                        SNAP_CACHE.remove(SNAP_CACHE.keySet().iterator().next());
                    }
                    snapLoading = false;
                    LocketComposeBridge.notifySettingsChanged();
                });
            });
        }
        return null;
    }

    static String newestThumbnail(List<?> messages) {
        if (messages == null || MessageFields.THUMBNAIL == null || MessageFields.SENT_AT == null) return null;
        String newest = null;
        long newestTime = Long.MIN_VALUE;
        try {
            for (Object message : messages) {
                if (message == null) continue;
                if (!MessageFields.THUMBNAIL.getDeclaringClass().isInstance(message)) continue;
                long sentAt = MessageFields.SENT_AT.getLong(message);
                if (newest != null && sentAt <= newestTime) continue;
                String url = (String) MessageFields.THUMBNAIL.get(message);
                if (LocketVipStore.isAllowedMediaUrl(url)) {
                    newest = url.trim();
                    newestTime = sentAt;
                }
            }
        } catch (Throwable e) {
            return null;
        }
        return newest;
    }

    /** Locket 2.6.2 GroupMessageView's thumbnail and sentAt fields. */
    private static final class MessageFields {
        static final ReflectField THUMBNAIL = Reflect.findDeclaredField(Reflect.findClass("l47"), "h");
        static final ReflectField SENT_AT = Reflect.findDeclaredField(Reflect.findClass("l47"), "d");
    }

    private static Bitmap loadSnap(String url) throws IOException {
        HttpURLConnection connection = LocketVipStore.openValidatedMediaConnection(url, 5000, 5000);
        if (connection == null) return null;
        byte[] bytes;
        try {
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK
                    || connection.getContentLength() > MAX_SNAP_BYTES) return null;
            try (InputStream stream = connection.getInputStream()) {
                ByteArrayOutputStream data = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int count;
                while ((count = stream.read(buffer)) != -1) {
                    if (count > MAX_SNAP_BYTES - data.size()) return null;
                    data.write(buffer, 0, count);
                }
                bytes = data.toByteArray();
            }
        } finally {
            connection.disconnect();
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        prepareDecode(options, BLUR_EDGE);
        Bitmap decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        if (decoded == null) return null;
        try {
            int width = decoded.getWidth();
            int height = decoded.getHeight();
            int[] pixels = new int[width * height];
            decoded.getPixels(pixels, 0, width, 0, 0, width, height);
            return Bitmap.createBitmap(blur(pixels, width, height), width, height, Bitmap.Config.ARGB_8888);
        } finally {
            decoded.recycle();
        }
    }

    private static void prepareDecode(BitmapFactory.Options options, int maxEdge) throws IOException {
        if (options.outWidth <= 0 || options.outHeight <= 0) throw new IOException("Invalid wallpaper image");
        int sample = 1;
        while (Math.max(options.outWidth, options.outHeight) / sample > maxEdge) sample *= 2;
        options.inSampleSize = sample;
        options.inJustDecodeBounds = false;
    }

    static int[] blur(int[] pixels, int width, int height) {
        int[] blurred = new int[pixels.length];
        int radius = 4;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int red = 0;
                int green = 0;
                int blue = 0;
                int count = 0;
                for (int row = Math.max(0, y - radius); row <= Math.min(height - 1, y + radius); row++) {
                    for (int col = Math.max(0, x - radius); col <= Math.min(width - 1, x + radius); col++) {
                        int color = pixels[row * width + col];
                        red += (color >> 16) & 0xFF;
                        green += (color >> 8) & 0xFF;
                        blue += color & 0xFF;
                        count++;
                    }
                }
                blurred[y * width + x] = BLACK | ((red / count) << 16) | ((green / count) << 8) | (blue / count);
            }
        }
        return blurred;
    }

    static float coverScale(float width, float height, int imageWidth, int imageHeight) {
        return Math.max(width / imageWidth, height / imageHeight);
    }

    private static void drawImage(Canvas canvas, float width, float height, Bitmap image, Paint paint, RectF dest) {
        if (width <= 0 || height <= 0) return;
        float scale = coverScale(width, height, image.getWidth(), image.getHeight());
        float left = (width - image.getWidth() * scale) / 2f;
        float top = (height - image.getHeight() * scale) / 2f;
        dest.set(left, top, width - left, height - top);
        int saved = canvas.save();
        canvas.clipRect(0, 0, width, height);
        paint.setColor(BLACK);
        canvas.drawBitmap(image, null, dest, paint);
        paint.setColor(IMAGE_SCRIM);
        canvas.drawRect(0, 0, width, height, paint);
        canvas.restoreToCount(saved);
    }

    /** Installs the per-chat wallpaper button with the conversation composable's DisposableEffect lifecycle. */
    public static void bind(Object vm, Object composer) {
        if (!FEATURE.isApplied()) return;
        try {
            ClassLoader loader = composer.getClass().getClassLoader();
            Class<?> effects = Reflect.loadClass("jf8", loader, false);
            Class<?> disposal = Reflect.loadClass("el4", loader, false);
            Class<?> composerType = composer.getClass();
            Object localContext = Reflect.field(
                    Reflect.loadClass("dz", loader, false), "b").getStatic();
            ReflectMethod consume = Reflect.method(
                    composerType, "k", Reflect.loadClass("n4c", loader, false));
            Activity activity = LocketUiKit.findActivity((Context) consume.invoke(composer, localContext));
            ReflectMethod effect = Reflect.method(effects, "g", Object.class, Function1.class, composerType);
            effect.invoke(null, vm, (Function1<Object, Object>) scope -> {
                Action action = new Action(activity, vm);
                Object onDispose = ReflectProxy.newProxy(loader, disposal, (proxy, method, args) -> {
                    if ("a".equals(method.getName())) action.detach();
                    return null;
                });
                try {
                    action.attach();
                } catch (RuntimeException error) {
                    LocketLogger.w(TAG, "Could not show chat wallpaper action", error);
                }
                return onDispose;
            }, composer);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not bind chat wallpaper action", error);
        }
    }

    private static final class Action {
        private final Activity activity;
        private final Object vm;
        private ImageButton button;

        Action(Activity activity, Object vm) {
            this.activity = activity;
            this.vm = vm;
        }

        void attach() {
            if (!FEATURE.isActive() || !LocketUiKit.isActivityAlive(activity)) return;
            View content = activity.findViewById(android.R.id.content);
            if (!(content instanceof FrameLayout)) return;
            String key = chatKeyFor(vm, "d87".equals(vm.getClass().getName()));
            if (key == null) return;

            button = new ImageButton(activity);
            String label = LocketStrings.t("locket.chat_wallpaper");
            button.setContentDescription(label);
            button.setTooltipText(label);
            button.setImageDrawable(LocketIcons.create("ic_photo_library",
                    activity.getResources().getDisplayMetrics().density, 0xD6FFFFFF));
            int size = LocketUiKit.dp(activity, 36);
            int padding = LocketUiKit.dp(activity, 8);
            button.setPadding(padding, padding, padding, padding);
            button.setBackground(LocketUiKit.roundedRect(0x1FFFFFFF, size / 2,
                    Math.max(1, LocketUiKit.dp(activity, 1)), 0x2EFFFFFF));
            button.setElevation(LocketUiKit.dp(activity, 8));
            button.setOnClickListener(view -> openPicker(key));

            // Third slot below the chat export and search buttons.
            int baseTop = LocketUiKit.dp(activity, 10 + 36 + 8 + 36 + 8);
            FrameLayout.LayoutParams layout = new FrameLayout.LayoutParams(size, size, Gravity.TOP | Gravity.END);
            layout.setMarginEnd(LocketUiKit.dp(activity, 12));
            layout.topMargin = baseTop;
            button.setOnApplyWindowInsetsListener((view, insets) -> {
                int[] position = new int[2];
                content.getLocationInWindow(position);
                int statusTop = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()).top;
                int topMargin = baseTop + Math.max(0, statusTop - position[1]);
                if (layout.topMargin != topMargin) {
                    layout.topMargin = topMargin;
                    view.setLayoutParams(layout);
                }
                return insets;
            });
            ((FrameLayout) content).addView(button, layout);
            button.requestApplyInsets();
        }

        void detach() {
            if (button != null && button.getParent() instanceof ViewGroup) {
                ((ViewGroup) button.getParent()).removeView(button);
            }
            button = null;
        }

        private void openPicker(String key) {
            if (!LocketUiKit.isActivityAlive(activity)) return;
            try {
                AlertDialog dialog = createChatPicker(activity, key, null);
                LocketUiKit.showIfAlive(activity, dialog);
            } catch (RuntimeException error) {
                LocketLogger.w(TAG, "Could not show chat wallpaper picker", error);
            }
        }
    }
}
