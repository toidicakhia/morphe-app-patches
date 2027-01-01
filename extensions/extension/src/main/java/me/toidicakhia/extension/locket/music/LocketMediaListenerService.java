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
// Reads active media sessions and media notifications for other music apps.

package me.toidicakhia.extension.locket.music;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import me.toidicakhia.extension.locket.debug.LocketLogger;

@SuppressWarnings("unused")
public final class LocketMediaListenerService extends NotificationListenerService {

    private static final String TAG = "LocketNowPlaying";

    private static final ExecutorService QUERY_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "locket-now-playing-query");
        t.setDaemon(true);
        return t;
    });

    static final class Candidate {
        final String packageName;
        final String title;
        final String artist;
        final String album;
        final String artUri;
        final boolean playing;
        final int score;

        Candidate(String packageName, String title, String artist, String album, String artUri,
                boolean playing, int score) {
            this.packageName = packageName == null ? "" : packageName;
            this.title = title == null ? "" : title;
            this.artist = artist == null ? "" : artist;
            this.album = album == null ? "" : album;
            this.artUri = artUri == null ? "" : artUri;
            this.playing = playing;
            this.score = score;
        }

        boolean hasText() {
            return !title.isEmpty() || !artist.isEmpty();
        }
    }

    private volatile HandlerThread thread;
    private volatile Handler handler;
    private volatile MediaSessionManager sessionManager;
    private ComponentName component;
    // Only touched on the handler thread after startListening posts bindOnHandler.
    private final List<MediaController> controllers = new ArrayList<>();
    private final List<MediaController.Callback> callbacks = new ArrayList<>();
    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsListener =
            this::bindControllers;

    public LocketMediaListenerService() {}

    static ComponentName component(Context context) {
        return new ComponentName(context, LocketMediaListenerService.class);
    }

    public static boolean isGranted(Context context) {
        if (context == null) {
            return false;
        }
        try {
            NotificationManager manager =
                    (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            return manager != null && manager.isNotificationListenerAccessGranted(component(context));
        } catch (Throwable ignored) {
            return false;
        }
    }

    static void queryAsync(Context context) {
        if (context == null) {
            return;
        }
        Context app = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        QUERY_EXECUTOR.execute(() -> {
            try {
                if (!isGranted(app)) {
                    LocketNowPlaying.onTrackChanged(null);
                    return;
                }
                ComponentName cn = component(app);
                try {
                    NotificationListenerService.requestRebind(cn);
                } catch (Throwable ignored) {
                }
                MediaSessionManager manager =
                        (MediaSessionManager) app.getSystemService(Context.MEDIA_SESSION_SERVICE);
                if (manager == null) {
                    return;
                }
                List<MediaController> active = manager.getActiveSessions(cn);
                List<Candidate> candidates = new ArrayList<>();
                if (active != null) {
                    for (MediaController controller : active) {
                        Candidate candidate = fromController(controller, app.getPackageName());
                        if (candidate != null) {
                            candidates.add(candidate);
                        }
                    }
                }
                Candidate best = chooseCandidate(candidates, app.getPackageName());
                LocketNowPlaying.onTrackChanged(best == null ? null : toTrack(best));
            } catch (Throwable error) {
                LocketLogger.w(TAG, "Media session query failed", error);
            }
        });
    }

    private static LocketNowPlaying.Track toTrack(Candidate candidate) {
        return new LocketNowPlaying.Track(candidate.packageName, candidate.title, candidate.artist,
                candidate.album, candidate.artUri, candidate.playing);
    }

    static Candidate chooseCandidate(List<Candidate> candidates, String ownPackage) {
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        Candidate best = null;
        for (Candidate candidate : candidates) {
            if (candidate == null || !candidate.hasText()) {
                continue;
            }
            if (ownPackage != null && ownPackage.equals(candidate.packageName)) {
                continue;
            }
            if (best == null || candidate.score > best.score) {
                best = candidate;
            }
        }
        return best;
    }

    private static Candidate fromController(MediaController controller, String ownPackage) {
        try {
            if (controller == null) {
                return null;
            }
            String pkg = controller.getPackageName();
            if (ownPackage != null && ownPackage.equals(pkg)) {
                return null;
            }
            MediaMetadata metadata = controller.getMetadata();
            if (metadata == null) {
                return null;
            }
            String title = firstText(
                    metadata.getText(MediaMetadata.METADATA_KEY_TITLE),
                    metadata.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE));
            String artist = firstText(
                    metadata.getText(MediaMetadata.METADATA_KEY_ARTIST),
                    metadata.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST));
            if (title.isEmpty() || artist.isEmpty()) {
                MediaDescription description = metadata.getDescription();
                if (description != null) {
                    if (title.isEmpty()) {
                        title = firstText(description.getTitle());
                    }
                    if (artist.isEmpty()) {
                        artist = firstText(description.getSubtitle(), description.getDescription());
                    }
                }
            }
            if (title.isEmpty() && artist.isEmpty()) {
                return null;
            }
            String album = firstText(metadata.getText(MediaMetadata.METADATA_KEY_ALBUM));
            String artUri = firstText(
                    metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI),
                    metadata.getString(MediaMetadata.METADATA_KEY_ART_URI),
                    metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI));
            PlaybackState playbackState = controller.getPlaybackState();
            boolean playing = playbackState != null
                    && playbackState.getState() == PlaybackState.STATE_PLAYING;
            return new Candidate(pkg, title, artist, album, artUri, playing, playing ? 3 : 1);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not read media session metadata", error);
            return null;
        }
    }

    private static String firstText(CharSequence... values) {
        if (values == null) {
            return "";
        }
        for (CharSequence value : values) {
            if (value != null) {
                String text = value.toString().trim();
                if (!text.isEmpty()) {
                    return text;
                }
            }
        }
        return "";
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        LocketLogger.d(TAG, "Notification listener connected");
        startListening();
    }

    @Override
    public void onListenerDisconnected() {
        stopListening();
        LocketNowPlaying.onTrackChanged(null);
        super.onListenerDisconnected();
    }

    @Override
    public void onDestroy() {
        stopListening();
        super.onDestroy();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        Handler current = handler;
        if (current != null) {
            current.post(this::publish);
        }
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        Handler current = handler;
        if (current != null) {
            current.post(this::publish);
        }
    }

    private synchronized void startListening() {
        if (handler != null) {
            return;
        }
        try {
            component = component(this);
            MediaSessionManager manager =
                    (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
            if (manager == null) {
                return;
            }
            sessionManager = manager;
            HandlerThread createdThread = new HandlerThread("locket-now-playing");
            createdThread.start();
            Handler createdHandler = new Handler(createdThread.getLooper());
            thread = createdThread;
            handler = createdHandler;
            ComponentName cn = component;
            createdHandler.post(() -> {
                try {
                    manager.addOnActiveSessionsChangedListener(sessionsListener, cn, createdHandler);
                    bindControllers(manager.getActiveSessions(cn));
                } catch (Throwable error) {
                    LocketLogger.w(TAG, "Could not start media session listener", error);
                    publish();
                }
            });
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not start notification listener", error);
        }
    }

    private void stopListening() {
        final Handler currentHandler;
        final HandlerThread currentThread;
        final MediaSessionManager manager;
        final ComponentName cn;
        synchronized (this) {
            currentHandler = handler;
            currentThread = thread;
            manager = sessionManager;
            cn = component;
            handler = null;
            thread = null;
        }
        if (currentHandler != null) {
            // Serialize teardown with any posted bind/publish work on the handler thread.
            currentHandler.post(() -> {
                try {
                    if (manager != null) {
                        manager.removeOnActiveSessionsChangedListener(sessionsListener);
                    }
                } catch (Throwable ignored) {
                }
                unbindControllers();
                if (currentThread != null) {
                    currentThread.quitSafely();
                }
            });
        } else if (currentThread != null) {
            currentThread.quitSafely();
        }
    }

    private void bindControllers(List<MediaController> active) {
        LocketLogger.d(TAG, "Active media sessions: " + (active == null ? 0 : active.size()));
        unbindControllers();
        if (active != null) {
            for (MediaController controller : active) {
                if (controller == null) {
                    continue;
                }
                MediaController.Callback callback = new MediaController.Callback() {
                    @Override
                    public void onMetadataChanged(MediaMetadata metadata) {
                        Handler current = handler;
                        if (current != null) {
                            current.post(LocketMediaListenerService.this::publish);
                        }
                    }

                    @Override
                    public void onPlaybackStateChanged(PlaybackState state) {
                        Handler current = handler;
                        if (current != null) {
                            current.post(LocketMediaListenerService.this::publish);
                        }
                    }

                    @Override
                    public void onSessionDestroyed() {
                        Handler current = handler;
                        if (current != null) {
                            current.post(LocketMediaListenerService.this::publish);
                        }
                    }
                };
                controller.registerCallback(callback, handler);
                controllers.add(controller);
                callbacks.add(callback);
            }
        }
        publish();
    }

    private void unbindControllers() {
        for (int i = 0; i < controllers.size() && i < callbacks.size(); i++) {
            try {
                controllers.get(i).unregisterCallback(callbacks.get(i));
            } catch (Throwable ignored) {
            }
        }
        controllers.clear();
        callbacks.clear();
    }

    private void publish() {
        try {
            String ownPackage = getPackageName();
            List<Candidate> candidates = new ArrayList<>();
            for (MediaController controller : new ArrayList<>(controllers)) {
                Candidate candidate = fromController(controller, ownPackage);
                if (candidate != null) {
                    candidates.add(candidate);
                }
            }
            Candidate best = chooseCandidate(candidates, ownPackage);
            if (best == null || best.score < 3) {
                Candidate fromNotifications = notificationCandidate(ownPackage);
                if (fromNotifications != null
                        && (best == null || fromNotifications.score > best.score)) {
                    best = fromNotifications;
                }
            }
            LocketNowPlaying.onTrackChanged(best == null ? null : toTrack(best));
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not publish media session state", error);
        }
    }

    private Candidate notificationCandidate(String ownPackage) {
        try {
            StatusBarNotification[] active = getActiveNotifications();
            if (active == null) {
                return null;
            }
            Candidate best = null;
            for (StatusBarNotification sbn : active) {
                if (sbn == null || (ownPackage != null && ownPackage.equals(sbn.getPackageName()))) {
                    continue;
                }
                Notification notification = sbn.getNotification();
                if (notification == null) {
                    continue;
                }
                Bundle extras = notification.extras;
                if (extras == null) {
                    continue;
                }
                boolean media = Notification.CATEGORY_TRANSPORT.equals(notification.category)
                        || extras.containsKey(Notification.EXTRA_MEDIA_SESSION);
                if (!media) {
                    continue;
                }
                CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
                CharSequence artist = extras.getCharSequence(Notification.EXTRA_TEXT);
                if (TextUtils.isEmpty(artist)) {
                    artist = extras.getCharSequence(Notification.EXTRA_SUB_TEXT);
                }
                if (TextUtils.isEmpty(artist)) {
                    artist = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
                }
                if (TextUtils.isEmpty(title) && TextUtils.isEmpty(artist)) {
                    continue;
                }
                boolean playing = sbn.isOngoing();
                Candidate candidate = new Candidate(
                        sbn.getPackageName(),
                        title == null ? "" : title.toString(),
                        artist == null ? "" : artist.toString(),
                        "",
                        "",
                        playing,
                        playing ? 2 : 1);
                if (best == null || candidate.score > best.score) {
                    best = candidate;
                }
            }
            return best;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
