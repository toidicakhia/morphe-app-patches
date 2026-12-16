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
// Handles settings for Locket.

package me.toidicakhia.extension.locket;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import me.toidicakhia.extension.locket.camera.LocketAutoSave;
import me.toidicakhia.extension.locket.camera.LocketFilmStyle;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.shared.settings.BoolSetting;
import me.toidicakhia.extension.shared.settings.ChoiceSetting;
import me.toidicakhia.extension.shared.settings.IntSetting;
import me.toidicakhia.extension.shared.settings.LongSetting;
import me.toidicakhia.extension.shared.settings.StringSetting;

public final class LocketSettings {

    private static final String PREFERENCES_NAME = "morphe_extra";

    public static final String KEY_UNLOCK_GOLD = "locket_extra_unlock_gold";
    public static final String KEY_UNLOCK_SOCIAL = "locket_extra_unlock_social";
    public static final String KEY_KEEP_SCREEN_AWAKE = "locket_extra_keep_screen_awake";
    public static final String KEY_DISABLE_HAPTICS = "locket_extra_disable_haptics";
    public static final String KEY_HIGH_REFRESH_RATE = "locket_extra_high_refresh_rate";
    public static final String KEY_CAMERA_BRIGHTNESS_BOOST = "locket_extra_camera_brightness_boost";
    public static final String KEY_CAMERA_GRID_OVERLAY = "locket_extra_camera_grid_overlay";
    public static final String KEY_REMOVE_SHARE_WATERMARKS = "locket_extra_remove_share_watermarks";
    public static final String KEY_FEATURE_GATES = "locket_extra_feature_gates";
    public static final String KEY_FAST_CAMERA = "locket_extra_fast_camera";
    public static final String KEY_BACK_CAMERA = "locket_extra_back_camera";
    public static final String KEY_RECORD_VIDEO = "locket_extra_record_video";
    public static final String KEY_MICROPHONE = "locket_extra_microphone";
    public static final String KEY_MIC_PERMISSION_REQUESTED = "locket_extra_mic_permission_requested";
    public static final String KEY_PHOTO_QUALITY = "locket_extra_photo_quality";
    public static final String KEY_VIDEO_BITRATE = "locket_extra_video_bitrate";
    public static final String KEY_DISABLE_TELEMETRY = "locket_extra_disable_telemetry";
    public static final String KEY_DISABLE_HISTORY_ADS = "locket_extra_disable_history_ads";
    public static final String KEY_UNSEND_MESSAGE = "locket_extra_unsend_message";
    public static final String KEY_GHOST_CHAT = "locket_extra_ghost_chat";
    public static final String KEY_GHOST_LOCKETS = "locket_extra_ghost_lockets";
    public static final String KEY_SCREENSHOT_PRIVACY = "locket_extra_screenshot_privacy";
    public static final String KEY_QR_SCANNER = "locket_extra_qr_scanner";
    public static final String KEY_UPLOAD_DEBUG = "locket_extra_upload_debug";
    public static final String KEY_CUSTOM_FONT = "locket_extra_custom_font";
    public static final String KEY_DEFAULT_REACTION = "locket_extra_default_reaction";
    public static final String KEY_MIRROR_FRONT = "locket_extra_mirror_front";
    public static final String KEY_PAUSED = "locket_extra_paused";
    public static final String KEY_HIDE_FROM_RECENTS = "locket_extra_hide_from_recents";
    public static final String KEY_HIDE_UI_CLUTTER = "locket_extra_hide_ui_clutter";
    public static final String KEY_STREAK_SILENCER = "locket_extra_streak_silencer";
    public static final String KEY_GOLD_COLOR = "locket_extra_gold_color";
    public static final String KEY_WIDGET_REFRESH_MINUTES = "locket_extra_widget_refresh_minutes";
    public static final String KEY_VIDEO_SIZE = "locket_extra_video_size";
    public static final String KEY_VIDEO_NO_CROP = "locket_extra_video_no_crop";
    public static final String KEY_PHOTO_NO_CROP = "locket_extra_photo_no_crop";
    public static final String KEY_MOTION_PHOTO_VIDEO = "locket_extra_motion_photo_video";
    public static final String KEY_UNLOCK_ALL_GATED = "locket_extra_unlock_all_gated";
    public static final String KEY_CAMERA_FILM_STYLE = "locket_extra_camera_film_style";
    public static final String KEY_FILM_TOOLTIP_SHOWN = "locket_extra_film_tooltip_shown";
    public static final String KEY_FILM_BUTTON_ENABLED = "locket_extra_film_button_enabled";
    public static final String KEY_STREAK_SPOOF_ENABLED = "locket_extra_streak_spoof_enabled";
    public static final String KEY_STREAK_SPOOF_DAYS = "locket_extra_streak_spoof_days";
    public static final String KEY_LOCATION_SPOOF_ENABLED = "locket_extra_location_spoof_enabled";
    public static final String KEY_SPOOF_LATITUDE = "locket_extra_spoof_latitude";
    public static final String KEY_SPOOF_LONGITUDE = "locket_extra_spoof_longitude";
    public static final String KEY_TIME_SPOOF_ENABLED = "locket_extra_time_spoof_enabled";
    public static final String KEY_TIME_SPOOF_MILLIS = "locket_extra_time_spoof_millis";
    public static final String KEY_CAMERA_TIMER_ENABLED = "locket_extra_camera_timer_enabled";
    public static final String KEY_TIMER_SECONDS = "locket_extra_timer_seconds";
    public static final String KEY_HIDE_ACCOUNT_DETAILS = "locket_extra_hide_account_details";
    public static final String KEY_CONFIG_OVERRIDES = "locket_extra_config_overrides";
    public static final String KEY_CONFIG_OVERRIDES_ENABLED = "locket_extra_config_overrides_enabled";
    public static final String KEY_MAX_VIDEO_LENGTH_SECONDS = "locket_extra_max_video_length_seconds";
    public static final String KEY_ACCOUNT_DATA_EXPORT = "locket_extra_account_data_export";
    public static final String KEY_MONTHLY_REWIND = "locket_extra_monthly_rewind";
    public static final String KEY_BYPASS_RECAPTCHA = "locket_extra_bypass_recaptcha";
    public static final String KEY_CATCH_UP_DECK = "locket_extra_catch_up_deck";
    public static final String KEY_PRIVACY_CHOICES = "locket_extra_privacy_choices";
    public static final String KEY_RAISE_FRIEND_LIMIT = "locket_extra_raise_friend_limit";
    public static final String KEY_USERNAME_SUGGESTIONS = "locket_extra_username_suggestions";
    public static final String KEY_ULTRAWIDE_CAMERA = "locket_extra_ultrawide_camera";
    public static final String KEY_YEAR_OF_HORSE_ICON = "locket_extra_year_of_horse_icon";
    public static final String KEY_UPLOAD_FAILURE_NOTIFICATIONS =
            "locket_extra_upload_failure_notifications";
    public static final String KEY_HQ_THUMBNAILS = "locket_extra_hq_thumbnails";
    public static final String KEY_HISTORY_CACHE_BOOST = "locket_extra_history_cache_boost";
    public static final String KEY_HIDE_TIPS = "locket_extra_hide_tips";
    public static final String KEY_DAILY_REMINDER_SILENCER = "locket_extra_daily_reminder_silencer";
    public static final String KEY_STORE_REVIEW_SILENCER = "locket_extra_store_review_silencer";
    public static final String KEY_FOF_SUGGESTIONS = "locket_extra_fof_suggestions";
    public static final String KEY_CUSTOM_QUICK_REACTIONS = "locket_extra_custom_quick_reactions";
    public static final String KEY_CUSTOM_QUICK_REACTIONS_ENABLED =
            "locket_extra_custom_quick_reactions_enabled";
    public static final String KEY_UNLOCK_ALL_OVERLAYS = "locket_extra_unlock_all_overlays";
    public static final String KEY_HIDE_REFERRAL_POPUPS = "locket_extra_hide_referral_popups";
    public static final String KEY_HIDE_GOLD_BUTTON = "locket_extra_hide_gold_button";
    public static final String KEY_ALL_SHARE_DESTINATIONS =
            "locket_extra_all_share_destinations";
    public static final String KEY_FRESHER_CACHE = "locket_extra_fresher_cache";
    public static final String KEY_CAMERA_ROTATION = "locket_extra_camera_rotation";
    public static final String KEY_GROUPS_HEARTBEAT = "locket_extra_groups_heartbeat";
    public static final String KEY_AUTO_SAVE_SENT = "locket_extra_auto_save_sent";
    public static final String KEY_BIOMETRIC_LOCK = "locket_extra_biometric_lock";
    public static final String KEY_BIOMETRIC_TIMEOUT = "locket_extra_biometric_timeout_sec";
    public static final String KEY_ZOOM_TAP_STOPS = "locket_extra_zoom_tap_stops";
    public static final String KEY_VOLUME_ZOOM = "locket_extra_volume_zoom";
    public static final String KEY_FLASHLIGHT = "locket_extra_flashlight";
    public static final String KEY_NOTIFICATION_SHIELD = "locket_extra_notification_shield";
    public static final String KEY_WIDGET_HIDE_CAPTIONS = "locket_extra_widget_hide_captions";
    public static final String KEY_WIDGET_HIDE_SENDER_AVATAR =
            "locket_extra_widget_hide_sender_avatar";
    public static final String KEY_WIDGET_HIDE_BADGES = "locket_extra_widget_hide_badges";
    public static final String KEY_WIDGET_HIDE_FRAME = "locket_extra_widget_hide_frame";
    public static final String KEY_WIDGET_PRIVACY_BLUR = "locket_extra_widget_privacy_blur";
    public static final String KEY_WIDGET_BLUR_STRENGTH = "locket_extra_widget_blur_strength";
    public static final String KEY_FULL_RES_AVATAR = "locket_extra_full_res_avatar";
    public static final String KEY_MOMENT_DRAFTS = "locket_extra_moment_drafts";
    public static final String KEY_MOMENT_DRAFTS_SHOW_PILL =
            "locket_extra_moment_drafts_show_pill";
    public static final String KEY_CUSTOM_CAPTIONS_STUDIO =
            "locket_extra_custom_captions_studio";
    public static final String KEY_CUSTOM_CAPTIONS_SPEC = "locket_extra_custom_captions_spec";

    public static final int MIN_PHOTO_QUALITY = 50;
    public static final int MAX_PHOTO_QUALITY = 100;
    public static final int DEFAULT_PHOTO_QUALITY = 80;

    public static final int MIN_VIDEO_BITRATE_KBPS = 600;
    public static final int MAX_VIDEO_BITRATE_KBPS = 1200;
    public static final int VIDEO_BITRATE_STEP_KBPS = 50;
    public static final int DEFAULT_VIDEO_BITRATE_KBPS = 1000;

    public static final long STOCK_GOLD_ARGB = 0xFFFFB703L;
    public static final String STOCK_GOLD_COLOR = "#FFB703";

    public static final int MIN_WIDGET_REFRESH_MINUTES = 1;
    public static final int MAX_WIDGET_REFRESH_MINUTES = 60;
    public static final int DEFAULT_WIDGET_REFRESH_MINUTES = 8;

    public static final int MIN_WIDGET_BLUR_STRENGTH = 20;
    public static final int MAX_WIDGET_BLUR_STRENGTH = 100;
    public static final int DEFAULT_WIDGET_BLUR_STRENGTH = 70;

    public static final int VIDEO_SIZE_AUTO = 0;

    public static final int MIN_MAX_VIDEO_LENGTH_SECONDS = 1;
    public static final int MAX_MAX_VIDEO_LENGTH_SECONDS = 60;
    public static final int DEFAULT_MAX_VIDEO_LENGTH_SECONDS = 60;

    // ------------------------------------------------------------------
    // Settings registry: key + default (+ range/choices) defined once per value.
    // ------------------------------------------------------------------

    public static final BoolSetting EXIF_SCRUBBER = new BoolSetting("exif_scrubber", false);
    public static final BoolSetting ACCOUNT_DATA_EXPORT = new BoolSetting(KEY_ACCOUNT_DATA_EXPORT, true);
    public static final BoolSetting ALL_SHARE_DESTINATIONS = new BoolSetting(KEY_ALL_SHARE_DESTINATIONS, true);
    public static final BoolSetting AUTO_SAVE_SENT = new BoolSetting(KEY_AUTO_SAVE_SENT, false);
    public static final BoolSetting BACK_CAMERA = new BoolSetting(KEY_BACK_CAMERA, true);
    public static final BoolSetting BIOMETRIC_LOCK = new BoolSetting(KEY_BIOMETRIC_LOCK, false);
    public static final BoolSetting BYPASS_RECAPTCHA = new BoolSetting(KEY_BYPASS_RECAPTCHA, true);
    public static final BoolSetting CAMERA_BRIGHTNESS_BOOST = new BoolSetting(KEY_CAMERA_BRIGHTNESS_BOOST, false);
    public static final BoolSetting CAMERA_GRID_OVERLAY = new BoolSetting(KEY_CAMERA_GRID_OVERLAY, false);
    public static final BoolSetting CAMERA_ROTATION = new BoolSetting(KEY_CAMERA_ROTATION, true);
    public static final BoolSetting CAMERA_TIMER_ENABLED = new BoolSetting(KEY_CAMERA_TIMER_ENABLED, false);
    public static final BoolSetting CATCH_UP_DECK = new BoolSetting(KEY_CATCH_UP_DECK, true);
    public static final BoolSetting CONFIG_OVERRIDES_ENABLED = new BoolSetting(KEY_CONFIG_OVERRIDES_ENABLED, true);
    public static final BoolSetting CUSTOM_CAPTIONS_STUDIO = new BoolSetting(KEY_CUSTOM_CAPTIONS_STUDIO, true);
    public static final BoolSetting CUSTOM_QUICK_REACTIONS_ENABLED = new BoolSetting(KEY_CUSTOM_QUICK_REACTIONS_ENABLED, false);
    public static final BoolSetting DAILY_REMINDER_SILENCER = new BoolSetting(KEY_DAILY_REMINDER_SILENCER, true);
    public static final BoolSetting DISABLE_HAPTICS = new BoolSetting(KEY_DISABLE_HAPTICS, false);
    public static final BoolSetting DISABLE_HISTORY_ADS = new BoolSetting(KEY_DISABLE_HISTORY_ADS, true);
    public static final BoolSetting DISABLE_TELEMETRY = new BoolSetting(KEY_DISABLE_TELEMETRY, true);
    public static final BoolSetting FAST_CAMERA = new BoolSetting(KEY_FAST_CAMERA, true);
    public static final BoolSetting FEATURE_GATES = new BoolSetting(KEY_FEATURE_GATES, true);
    public static final BoolSetting FILM_BUTTON_ENABLED = new BoolSetting(KEY_FILM_BUTTON_ENABLED, false);
    public static final BoolSetting FILM_TOOLTIP_SHOWN = new BoolSetting(KEY_FILM_TOOLTIP_SHOWN, false);
    public static final BoolSetting FLASHLIGHT = new BoolSetting(KEY_FLASHLIGHT, false);
    public static final BoolSetting FOF_SUGGESTIONS = new BoolSetting(KEY_FOF_SUGGESTIONS, true);
    public static final BoolSetting FRESHER_CACHE = new BoolSetting(KEY_FRESHER_CACHE, true);
    public static final BoolSetting FULL_RES_AVATAR = new BoolSetting(KEY_FULL_RES_AVATAR, true);
    public static final BoolSetting GHOST_CHAT = new BoolSetting(KEY_GHOST_CHAT, false);
    public static final BoolSetting GHOST_LOCKETS = new BoolSetting(KEY_GHOST_LOCKETS, false);
    public static final BoolSetting GROUPS_HEARTBEAT = new BoolSetting(KEY_GROUPS_HEARTBEAT, true);
    public static final BoolSetting HIDE_ACCOUNT_DETAILS = new BoolSetting(KEY_HIDE_ACCOUNT_DETAILS, false);
    public static final BoolSetting HIDE_FROM_RECENTS = new BoolSetting(KEY_HIDE_FROM_RECENTS, false);
    public static final BoolSetting HIDE_GOLD_BUTTON = new BoolSetting(KEY_HIDE_GOLD_BUTTON, true);
    public static final BoolSetting HIDE_REFERRAL_POPUPS = new BoolSetting(KEY_HIDE_REFERRAL_POPUPS, true);
    public static final BoolSetting HIDE_TIPS = new BoolSetting(KEY_HIDE_TIPS, true);
    public static final BoolSetting HIDE_UI_CLUTTER = new BoolSetting(KEY_HIDE_UI_CLUTTER, true);
    public static final BoolSetting HIGH_REFRESH_RATE = new BoolSetting(KEY_HIGH_REFRESH_RATE, false);
    public static final BoolSetting HISTORY_CACHE_BOOST = new BoolSetting(KEY_HISTORY_CACHE_BOOST, true);
    public static final BoolSetting HQ_THUMBNAILS = new BoolSetting(KEY_HQ_THUMBNAILS, true);
    public static final BoolSetting KEEP_SCREEN_AWAKE = new BoolSetting(KEY_KEEP_SCREEN_AWAKE, true);
    public static final BoolSetting LOCATION_SPOOF_ENABLED = new BoolSetting(KEY_LOCATION_SPOOF_ENABLED, false);
    public static final BoolSetting MICROPHONE = new BoolSetting(KEY_MICROPHONE, true);
    public static final BoolSetting MIC_PERMISSION_REQUESTED = new BoolSetting(KEY_MIC_PERMISSION_REQUESTED, false);
    public static final BoolSetting MIRROR_FRONT = new BoolSetting(KEY_MIRROR_FRONT, true);
    public static final BoolSetting MOMENT_DRAFTS = new BoolSetting(KEY_MOMENT_DRAFTS, true);
    public static final BoolSetting MOMENT_DRAFTS_SHOW_PILL = new BoolSetting(KEY_MOMENT_DRAFTS_SHOW_PILL, true);
    public static final BoolSetting MONTHLY_REWIND = new BoolSetting(KEY_MONTHLY_REWIND, true);
    public static final BoolSetting MOTION_PHOTO_VIDEO = new BoolSetting(KEY_MOTION_PHOTO_VIDEO, false);
    public static final BoolSetting NOTIFICATION_SHIELD = new BoolSetting(KEY_NOTIFICATION_SHIELD, false);
    public static final BoolSetting PAUSED = new BoolSetting(KEY_PAUSED, false);
    public static final BoolSetting PHOTO_NO_CROP = new BoolSetting(KEY_PHOTO_NO_CROP, false);
    public static final BoolSetting PRIVACY_CHOICES = new BoolSetting(KEY_PRIVACY_CHOICES, true);
    public static final BoolSetting QR_SCANNER = new BoolSetting(KEY_QR_SCANNER, true);
    public static final BoolSetting RAISE_FRIEND_LIMIT = new BoolSetting(KEY_RAISE_FRIEND_LIMIT, true);
    public static final BoolSetting RECORD_VIDEO = new BoolSetting(KEY_RECORD_VIDEO, true);
    public static final BoolSetting REMOVE_SHARE_WATERMARKS = new BoolSetting(KEY_REMOVE_SHARE_WATERMARKS, true);
    public static final BoolSetting SCREENSHOT_PRIVACY = new BoolSetting(KEY_SCREENSHOT_PRIVACY, true);
    public static final BoolSetting STORE_REVIEW_SILENCER = new BoolSetting(KEY_STORE_REVIEW_SILENCER, true);
    public static final BoolSetting STREAK_SILENCER = new BoolSetting(KEY_STREAK_SILENCER, false);
    public static final BoolSetting STREAK_SPOOF_ENABLED = new BoolSetting(KEY_STREAK_SPOOF_ENABLED, false);
    public static final BoolSetting TIME_SPOOF_ENABLED = new BoolSetting(KEY_TIME_SPOOF_ENABLED, false);
    public static final BoolSetting ULTRAWIDE_CAMERA = new BoolSetting(KEY_ULTRAWIDE_CAMERA, true);
    public static final BoolSetting UNLOCK_ALL_GATED = new BoolSetting(KEY_UNLOCK_ALL_GATED, false);
    public static final BoolSetting UNLOCK_ALL_OVERLAYS = new BoolSetting(KEY_UNLOCK_ALL_OVERLAYS, true);
    public static final BoolSetting UNLOCK_GOLD = new BoolSetting(KEY_UNLOCK_GOLD, true);
    public static final BoolSetting UNLOCK_SOCIAL = new BoolSetting(KEY_UNLOCK_SOCIAL, true);
    public static final BoolSetting UNSEND_MESSAGE = new BoolSetting(KEY_UNSEND_MESSAGE, true);
    public static final BoolSetting UPLOAD_DEBUG = new BoolSetting(KEY_UPLOAD_DEBUG, false);
    public static final BoolSetting UPLOAD_FAILURE_NOTIFICATIONS = new BoolSetting(KEY_UPLOAD_FAILURE_NOTIFICATIONS, true);
    public static final BoolSetting USERNAME_SUGGESTIONS = new BoolSetting(KEY_USERNAME_SUGGESTIONS, true);
    public static final BoolSetting VIDEO_NO_CROP = new BoolSetting(KEY_VIDEO_NO_CROP, false);
    public static final BoolSetting VOLUME_ZOOM = new BoolSetting(KEY_VOLUME_ZOOM, false);
    public static final BoolSetting WIDGET_HIDE_BADGES = new BoolSetting(KEY_WIDGET_HIDE_BADGES, true);
    public static final BoolSetting WIDGET_HIDE_CAPTIONS = new BoolSetting(KEY_WIDGET_HIDE_CAPTIONS, true);
    public static final BoolSetting WIDGET_HIDE_FRAME = new BoolSetting(KEY_WIDGET_HIDE_FRAME, false);
    public static final BoolSetting WIDGET_HIDE_SENDER_AVATAR = new BoolSetting(KEY_WIDGET_HIDE_SENDER_AVATAR, false);
    public static final BoolSetting WIDGET_PRIVACY_BLUR = new BoolSetting(KEY_WIDGET_PRIVACY_BLUR, false);
    public static final BoolSetting YEAR_OF_HORSE_ICON = new BoolSetting(KEY_YEAR_OF_HORSE_ICON, true);

    public static final IntSetting PHOTO_QUALITY = new IntSetting(KEY_PHOTO_QUALITY, DEFAULT_PHOTO_QUALITY, MIN_PHOTO_QUALITY, MAX_PHOTO_QUALITY);
    public static final IntSetting VIDEO_BITRATE = new IntSetting(KEY_VIDEO_BITRATE, DEFAULT_VIDEO_BITRATE_KBPS, MIN_VIDEO_BITRATE_KBPS, MAX_VIDEO_BITRATE_KBPS);
    public static final IntSetting WIDGET_REFRESH_MINUTES = new IntSetting(KEY_WIDGET_REFRESH_MINUTES, DEFAULT_WIDGET_REFRESH_MINUTES, MIN_WIDGET_REFRESH_MINUTES, MAX_WIDGET_REFRESH_MINUTES);
    public static final IntSetting WIDGET_BLUR_STRENGTH = new IntSetting(KEY_WIDGET_BLUR_STRENGTH, DEFAULT_WIDGET_BLUR_STRENGTH, MIN_WIDGET_BLUR_STRENGTH, MAX_WIDGET_BLUR_STRENGTH);
    public static final IntSetting MAX_VIDEO_LENGTH_SECONDS = new IntSetting(KEY_MAX_VIDEO_LENGTH_SECONDS, DEFAULT_MAX_VIDEO_LENGTH_SECONDS, MIN_MAX_VIDEO_LENGTH_SECONDS, MAX_MAX_VIDEO_LENGTH_SECONDS);
    public static final IntSetting STREAK_SPOOF_DAYS = new IntSetting(KEY_STREAK_SPOOF_DAYS, 0, 0, 36500);
    public static final IntSetting BIOMETRIC_TIMEOUT = new IntSetting(KEY_BIOMETRIC_TIMEOUT, 60);
    public static final ChoiceSetting<Integer> VIDEO_SIZE = new ChoiceSetting<>(KEY_VIDEO_SIZE, VIDEO_SIZE_AUTO, VIDEO_SIZE_AUTO, 720, 576, 480, 368, 256, 176);
    public static final ChoiceSetting<Integer> TIMER_SECONDS = new ChoiceSetting<>(KEY_TIMER_SECONDS, 3, 3, 5, 10);
    public static final LongSetting TIME_SPOOF_MILLIS = new LongSetting(KEY_TIME_SPOOF_MILLIS, 0L);
    public static final StringSetting GOLD_COLOR = new StringSetting(KEY_GOLD_COLOR, STOCK_GOLD_COLOR);
    public static final StringSetting CAMERA_FILM_STYLE = new StringSetting(KEY_CAMERA_FILM_STYLE, LocketFilmStyle.ORIGINAL_ID);
    public static final StringSetting CUSTOM_CAPTIONS_SPEC = new StringSetting(KEY_CUSTOM_CAPTIONS_SPEC, "");
    public static final StringSetting DEFAULT_REACTION = new StringSetting(KEY_DEFAULT_REACTION, "");
    public static final StringSetting CUSTOM_FONT = new StringSetting(KEY_CUSTOM_FONT, "");
    public static final StringSetting CUSTOM_QUICK_REACTIONS = new StringSetting(KEY_CUSTOM_QUICK_REACTIONS, "");
    public static final StringSetting ZOOM_TAP_STOPS = new StringSetting(KEY_ZOOM_TAP_STOPS, "");
    public static final StringSetting CONFIG_OVERRIDES = new StringSetting(KEY_CONFIG_OVERRIDES, null);
    public static final StringSetting SPOOF_LATITUDE = new StringSetting(KEY_SPOOF_LATITUDE, "");
    public static final StringSetting SPOOF_LONGITUDE = new StringSetting(KEY_SPOOF_LONGITUDE, "");

    private static volatile Context appContext;
    private static volatile SharedPreferences cachedPreferences;
    private static volatile Map<String, String> lastSnapshot;
    static volatile Boolean pausedOverrideForTest;

    // ------------------------------------------------------------------
    // Applied-feature registry: feature id -> patch-applied flag.
    // The named mark*/is*PatchApplied methods below are compatibility
    // shims over this set (patched bytecode calls them by name).
    // ------------------------------------------------------------------

    private static final Set<String> APPLIED_FEATURES =
            Collections.synchronizedSet(new HashSet<String>());

    public static void markApplied(String featureId) {
        if (featureId != null) {
            APPLIED_FEATURES.add(featureId);
        }
    }

    public static boolean isApplied(String featureId) {
        return featureId != null && APPLIED_FEATURES.contains(featureId);
    }

    public static void unmarkApplied(String featureId) {
        if (featureId != null) {
            APPLIED_FEATURES.remove(featureId);
        }
    }

    private static final AtomicBoolean historyReactionPending = new AtomicBoolean(false);

    private static volatile boolean latestFrontFacing;
    private static volatile boolean latestFrontFacingKnown;

    private LocketSettings() {
    }

    public static void init(Context context) {
        if (context == null) {
            return;
        }
        Context application = context.getApplicationContext();
        Context resolved = application != null ? application : context;
        if (appContext != resolved) {
            appContext = resolved;
            cachedPreferences = null;
        }
        LocketLogger.init(appContext);
    }

    public static Context getAppContext() {
        return appContext;
    }

    // ------------------------------------------------------------------
    // Patch-applied flags
    // ------------------------------------------------------------------

    public static void markGoldPatchApplied() { markApplied("gold"); }
    public static boolean isGoldPatchApplied() { return isApplied("gold"); }

    public static void markUnlockSocialPatchApplied() { markApplied("unlockSocial"); }
    public static boolean isUnlockSocialPatchApplied() { return isApplied("unlockSocial"); }

    public static void markHideFromRecentsPatchApplied() { markApplied("hideFromRecents"); }

    public static void markHideClutterPatchApplied() { markApplied("hideClutter"); }
    public static boolean isHideClutterPatchApplied() { return isApplied("hideClutter"); }

    public static void markStreakSilencerPatchApplied() { markApplied("streakSilencer"); }
    public static boolean isStreakSilencerPatchApplied() { return isApplied("streakSilencer"); }

    public static void markAccountDataExportPatchApplied() { markApplied("accountDataExport"); }

    public static void markMonthlyRewindPatchApplied() { markApplied("monthlyRewind"); }

    public static void markBypassRecaptchaPatchApplied() { markApplied("bypassRecaptcha"); }

    public static void markCatchUpDeckPatchApplied() { markApplied("catchUpDeck"); }

    public static void markPrivacyChoicesPatchApplied() { markApplied("privacyChoices"); }

    public static void markRaiseFriendLimitPatchApplied() { markApplied("raiseFriendLimit"); }

    public static void markUsernameSuggestionsPatchApplied() { markApplied("usernameSuggestions"); }

    public static void markUltrawideCameraPatchApplied() { markApplied("ultrawideCamera"); }

    public static void markYearOfHorseIconPatchApplied() { markApplied("yearOfHorseIcon"); }

    public static void markUploadFailureNotificationsPatchApplied() { markApplied("uploadFailureNotifications"); }

    public static void markHqThumbnailsPatchApplied() { markApplied("hqThumbnails"); }

    public static void markHistoryCacheBoostPatchApplied() { markApplied("historyCacheBoost"); }

    public static void markHideTipsPatchApplied() { markApplied("hideTips"); }

    public static void markDailyReminderSilencerPatchApplied() { markApplied("dailyReminderSilencer"); }

    public static void markStoreReviewSilencerPatchApplied() { markApplied("storeReviewSilencer"); }

    public static void markFofSuggestionsPatchApplied() { markApplied("fofSuggestions"); }

    public static void markCustomQuickReactionsPatchApplied() { markApplied("customQuickReactions"); }

    public static void markUnlockAllOverlaysPatchApplied() { markApplied("unlockAllOverlays"); }

    public static void markHideReferralPopupsPatchApplied() { markApplied("hideReferralPopups"); }

    public static void markHideGoldButtonPatchApplied() { markApplied("hideGoldButton"); }

    public static void markAllShareDestinationsPatchApplied() { markApplied("allShareDestinations"); }

    public static void markFresherCachePatchApplied() { markApplied("fresherCache"); }

    public static void markCameraRotationPatchApplied() { markApplied("cameraRotation"); }

    public static void markGroupsHeartbeatPatchApplied() { markApplied("groupsHeartbeat"); }

    public static void markRemoteConfigExplorerPatchApplied() { markApplied("remoteConfigExplorer"); }

    public static void markAutoSaveSentPatchApplied() { markApplied("autoSaveSent"); }

    public static void markBiometricLockPatchApplied() { markApplied("biometricLock"); }

    public static void markZoomTapStopsPatchApplied() { markApplied("zoomTapStops"); }

    public static void markVolumeZoomPatchApplied() { markApplied("volumeZoom"); }
    public static boolean isVolumeZoomPatchApplied() { return isApplied("volumeZoom"); }

    public static void markFlashlightPatchApplied() { markApplied("flashlight"); }
    public static boolean isFlashlightPatchApplied() { return isApplied("flashlight"); }

    public static void markNotificationShieldPatchApplied() { markApplied("notificationShield"); }

    public static void markFastCameraPatchApplied() { markApplied("fastCamera"); }
    public static boolean isFastCameraPatchApplied() { return isApplied("fastCamera"); }

    public static void markKeepScreenAwakePatchApplied() { markApplied("keepScreenAwake"); }

    public static void markDisableHapticsPatchApplied() { markApplied("disableHaptics"); }
    public static boolean isDisableHapticsPatchApplied() { return isApplied("disableHaptics"); }

    public static void markHighRefreshRatePatchApplied() { markApplied("highRefreshRate"); }

    public static void markCameraBrightnessBoostPatchApplied() { markApplied("cameraBrightnessBoost"); }

    public static void markCameraGridOverlayPatchApplied() { markApplied("cameraGridOverlay"); }

    public static void markCompactPreviewPatchApplied() { markApplied("compactPreview"); }
    public static boolean isCompactPreviewPatchApplied() { return isApplied("compactPreview"); }

    public static void markRemoveShareWatermarksPatchApplied() { markApplied("removeShareWatermarks"); }

    public static void markBackCameraPatchApplied() { markApplied("backCamera"); }
    public static boolean isBackCameraPatchApplied() { return isApplied("backCamera"); }

    public static void markRecordVideoPatchApplied() { markApplied("recordVideo"); }
    public static boolean isRecordVideoPatchApplied() { return isApplied("recordVideo"); }

    public static void markPhotoQualityPatchApplied() { markApplied("photoQuality"); }
    public static boolean isPhotoQualityPatchApplied() { return isApplied("photoQuality"); }

    public static void markSilentShutterPatchApplied() { markApplied("silentShutter"); }
    public static boolean isSilentShutterPatchApplied() { return isApplied("silentShutter"); }

    public static void markPhotoResolutionPatchApplied() { markApplied("photoResolution"); }
    public static boolean isPhotoResolutionPatchApplied() { return isApplied("photoResolution"); }

    public static void markMusicCaptionPatchApplied() { markApplied("musicCaption"); }
    public static boolean isMusicCaptionPatchApplied() { return isApplied("musicCaption"); }

    public static void markUnsendAnyMessagePatchApplied() { markApplied("unsendAnyMessage"); }

    public static void markEmailLoginPatchApplied() { markApplied("emailLogin"); }
    public static boolean isEmailLoginPatchApplied() { return isApplied("emailLogin"); }

    public static void markPresetCaptionsPatchApplied() { markApplied("presetCaptions"); }
    public static boolean isPresetCaptionsPatchApplied() { return isApplied("presetCaptions"); }

    public static void markKeepHolidayCaptionsPatchApplied() { markApplied("keepHolidayCaptions"); }
    public static boolean isKeepHolidayCaptionsPatchApplied() { return isApplied("keepHolidayCaptions"); }

    public static void markHistoryReactionPatchApplied() { markApplied("historyReaction"); }

    public static void markGoldBadgePatchApplied() { markApplied("goldBadge"); }

    public static void markGoldColorPatchApplied() { markApplied("goldColor"); }

    public static void markWidgetRefreshPatchApplied() { markApplied("widgetRefresh"); }

    public static void markVideoCropPatchApplied() { markApplied("videoCrop"); }
    public static boolean isVideoCropPatchApplied() { return isApplied("videoCrop"); }

    public static void markPhotoNoCropPatchApplied() { markApplied("photoNoCrop"); }

    public static void markMotionPhotoVideoPatchApplied() { markApplied("motionPhotoVideo"); }

    public static void markCameraFilmStylePatchApplied() { markApplied("cameraFilmStyle"); }
    public static boolean isCameraFilmStylePatchApplied() { return isApplied("cameraFilmStyle"); }

    public static void markStreakSpoofPatchApplied() { markApplied("streakSpoof"); }

    public static void markLocationSpoofPatchApplied() { markApplied("locationSpoof"); }

    public static void markTimeSpoofPatchApplied() { markApplied("timeSpoof"); }

    public static void markCameraTimerPatchApplied() { markApplied("cameraTimer"); }
    public static boolean isCameraTimerPatchApplied() { return isApplied("cameraTimer"); }

    public static void markHideAccountDetailsPatchApplied() { markApplied("hideAccountDetails"); }
    public static boolean isHideAccountDetailsPatchApplied() { return isApplied("hideAccountDetails"); }

    public static void markConfigEditorPatchApplied() { markApplied("configEditor"); }

    public static void markUnlockAllGatedPatchApplied() { markApplied("unlockAllGated"); }

    public static void markTelemetryPatchApplied() { markApplied("telemetry"); }

    public static void markHistoryAdsPatchApplied() { markApplied("historyAds"); }
    public static boolean isHistoryAdsPatchApplied() { return isApplied("historyAds"); }

    public static void markUnsendMessagePatchApplied() { markApplied("unsendMessage"); }
    public static boolean isUnsendMessagePatchApplied() { return isApplied("unsendMessage"); }

    public static void markGhostChatPatchApplied() { markApplied("ghostChat"); }
    public static boolean isGhostChatPatchApplied() { return isApplied("ghostChat"); }

    public static void markGhostLocketsPatchApplied() { markApplied("ghostLockets"); }
    public static boolean isGhostLocketsPatchApplied() { return isApplied("ghostLockets"); }

    public static void markScreenshotPrivacyPatchApplied() { markApplied("screenshotPrivacy"); }
    public static boolean isScreenshotPrivacyPatchApplied() { return isApplied("screenshotPrivacy"); }

    public static void markQrScannerPatchApplied() { markApplied("qrScanner"); }
    public static boolean isQrScannerPatchApplied() { return isApplied("qrScanner"); }

    public static void markUploadDebugPatchApplied() { markApplied("uploadDebug"); }
    public static boolean isUploadDebugPatchApplied() { return isApplied("uploadDebug"); }

    public static void markMirrorFrontPatchApplied() { markApplied("mirrorFront"); }
    public static boolean isMirrorFrontPatchApplied() { return isApplied("mirrorFront"); }

    public static void markDefaultReactionPatchApplied() { markApplied("defaultReaction"); }
    public static boolean isDefaultReactionPatchApplied() { return isApplied("defaultReaction"); }

    public static void markCustomFontPatchApplied() { markApplied("customFont"); }

    public static void markExifScrubberPatchApplied() { markApplied("exifScrubber"); }

    // ------------------------------------------------------------------
    // Pause & snapshot
    // ------------------------------------------------------------------

    static void setPausedForTest(Boolean paused) {
        pausedOverrideForTest = paused;
    }

    public static boolean isPaused(Context context) {
        init(context);
        return isPaused();
    }

    public static boolean isPaused() {
        Boolean override = pausedOverrideForTest;
        return override != null ? override : PAUSED.get(preferences());
    }


    public static void captureSnapshot(Map<String, String> values) {
        if (values != null) {
            lastSnapshot = Collections.unmodifiableMap(new HashMap<>(values));
        }
    }

    public static Map<String, String> getLastSnapshot() {
        return lastSnapshot;
    }

    // ------------------------------------------------------------------
    // Boolean settings (default true / default false)
    // ------------------------------------------------------------------

    public static boolean isUnlockGold() { return UNLOCK_GOLD.get(preferences()); }

    public static boolean isUnlockSocial() { return UNLOCK_SOCIAL.get(preferences()); }

    public static boolean isHideFromRecentsActive() { return isActive("hideFromRecents", HIDE_FROM_RECENTS); }

    public static boolean isHideUiClutterEnabled() { return HIDE_UI_CLUTTER.get(preferences()); }

    public static boolean isStreakSilencerEnabled() { return STREAK_SILENCER.get(preferences()); }

    public static boolean isAccountDataExportActive() { return isActive("accountDataExport", ACCOUNT_DATA_EXPORT); }

    public static boolean isMonthlyRewindActive() { return isActive("monthlyRewind", MONTHLY_REWIND); }

    public static boolean isBypassRecaptchaActive() { return isActive("bypassRecaptcha", BYPASS_RECAPTCHA); }

    public static boolean isCatchUpDeckActive() { return isActive("catchUpDeck", CATCH_UP_DECK); }

    public static boolean isPrivacyChoicesActive() { return isActive("privacyChoices", PRIVACY_CHOICES); }

    public static boolean isRaiseFriendLimitActive() { return isActive("raiseFriendLimit", RAISE_FRIEND_LIMIT); }

    public static boolean isUsernameSuggestionsActive() { return isActive("usernameSuggestions", USERNAME_SUGGESTIONS); }

    public static boolean isUltrawideCameraActive() { return isActive("ultrawideCamera", ULTRAWIDE_CAMERA); }

    public static boolean isYearOfHorseIconActive() { return isActive("yearOfHorseIcon", YEAR_OF_HORSE_ICON); }

    public static boolean isUploadFailureNotificationsActive() { return isActive("uploadFailureNotifications", UPLOAD_FAILURE_NOTIFICATIONS); }

    public static boolean isHqThumbnailsActive() { return isActive("hqThumbnails", HQ_THUMBNAILS); }

    public static boolean isHistoryCacheBoostActive() { return isActive("historyCacheBoost", HISTORY_CACHE_BOOST); }

    public static boolean isHideTipsActive() { return isActive("hideTips", HIDE_TIPS); }

    public static boolean isDailyReminderSilencerActive() { return isActive("dailyReminderSilencer", DAILY_REMINDER_SILENCER); }

    public static boolean isStoreReviewSilencerActive() { return isActive("storeReviewSilencer", STORE_REVIEW_SILENCER); }

    public static boolean isFofSuggestionsActive() { return isActive("fofSuggestions", FOF_SUGGESTIONS); }

    public static boolean isUnlockAllOverlaysActive() { return isActive("unlockAllOverlays", UNLOCK_ALL_OVERLAYS); }

    public static boolean isHideReferralPopupsActive() { return isActive("hideReferralPopups", HIDE_REFERRAL_POPUPS); }

    public static boolean isHideGoldButtonActive() { return isActive("hideGoldButton", HIDE_GOLD_BUTTON); }

    public static boolean isAllShareDestinationsActive() { return isActive("allShareDestinations", ALL_SHARE_DESTINATIONS); }

    public static boolean isFresherCacheActive() { return isActive("fresherCache", FRESHER_CACHE); }

    public static boolean isCameraRotationActive() { return isActive("cameraRotation", CAMERA_ROTATION); }

    public static boolean isGroupsHeartbeatActive() { return isActive("groupsHeartbeat", GROUPS_HEARTBEAT); }

    public static boolean isAutoSaveSentActive() { return isActive("autoSaveSent", AUTO_SAVE_SENT); }

    public static void saveSentMomentPath(Path path) {
        if (path != null && isAutoSaveSentActive()) {
            LocketAutoSave.save(path);
        }
    }

    public static void setBiometricLockEnabled(Context context, boolean enabled) { BIOMETRIC_LOCK.put(preferencesAfterInit(context), enabled); }
    public static boolean isBiometricLockActive() { return isActive("biometricLock", BIOMETRIC_LOCK); }

    public static boolean isVolumeZoomActive() { return isActive("volumeZoom", VOLUME_ZOOM); }

    public static boolean isFlashlightActive() { return isActive("flashlight", FLASHLIGHT); }

    public static boolean isNotificationShieldActive() { return isActive("notificationShield", NOTIFICATION_SHIELD); }

    public static boolean isKeepScreenAwakeEnabled() { return KEEP_SCREEN_AWAKE.get(preferences()); }

    public static boolean isDisableHapticsEnabled() { return DISABLE_HAPTICS.get(preferences()); }

    public static boolean isHighRefreshRateEnabled() { return HIGH_REFRESH_RATE.get(preferences()); }

    public static boolean isCameraBrightnessBoostEnabled() { return CAMERA_BRIGHTNESS_BOOST.get(preferences()); }

    public static boolean isCameraGridOverlayEnabled() { return CAMERA_GRID_OVERLAY.get(preferences()); }


    public static Bitmap applyShareWatermarkSetting(Bitmap bitmap) {
        if (bitmap == null || !isActive("removeShareWatermarks", REMOVE_SHARE_WATERMARKS)) {
            return bitmap;
        }
        return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
    }

    public static boolean isForceFeatureGates() { return FEATURE_GATES.get(preferences()); }

    public static boolean isFastCamera() { return FAST_CAMERA.get(preferences()); }

    public static boolean isBackCameraDefault() { return BACK_CAMERA.get(preferences()); }
    public static boolean isBackCameraActive() { return isActive("backCamera", BACK_CAMERA); }

    public static void noteCameraState(boolean frontFacing) {
        latestFrontFacing = frontFacing;
        latestFrontFacingKnown = true;
    }

    public static boolean applyInitialFacing(boolean frontFacing) {
        if (!isBackCameraActive()) {
            return frontFacing;
        }
        return latestFrontFacingKnown ? latestFrontFacing : false;
    }

    public static boolean isRecordVideoEnabled() { return RECORD_VIDEO.get(preferences()); }
    public static boolean isRecordVideoActive() { return !isPaused() && isRecordVideoEnabled(); }

    public static boolean hasRequestedMicPermission() { return MIC_PERMISSION_REQUESTED.get(preferences()); }
    public static void markMicPermissionRequested(Context context) { MIC_PERMISSION_REQUESTED.put(preferencesAfterInit(context), true); }

    public static boolean isMicrophoneEnabled() { return MICROPHONE.get(preferences()); }
    public static void setMicrophoneEnabled(Context context, boolean enabled) { MICROPHONE.put(preferencesAfterInit(context), enabled); }

    public static boolean isVideoNoCropEnabled() { return VIDEO_NO_CROP.get(preferences()); }
    public static boolean isVideoNoCropActive() { return !isPaused() && isVideoNoCropEnabled(); }

    public static boolean isPhotoNoCropActive() { return isActive("photoNoCrop", PHOTO_NO_CROP); }

    public static boolean isMotionPhotoVideoActive() { return isActive("motionPhotoVideo", MOTION_PHOTO_VIDEO); }

    public static boolean isUnlockAllGatedActive() { return isActive("unlockAllGated", UNLOCK_ALL_GATED); }

    public static boolean isMirrorFrontActive() { return isActive("mirrorFront", MIRROR_FRONT); }

    public static boolean isStreakSpoofActive() { return isActive("streakSpoof", STREAK_SPOOF_ENABLED); }

    public static boolean isLocationSpoofActive() { return isActive("locationSpoof", LOCATION_SPOOF_ENABLED); }

    public static boolean isTimeSpoofActive() { return isActive("timeSpoof", TIME_SPOOF_ENABLED) && getTimeSpoofMillis() > 0; }

    public static boolean isCameraTimerActive() { return isActive("cameraTimer", CAMERA_TIMER_ENABLED); }

    public static boolean isHideAccountDetailsActive() { return isActive("hideAccountDetails", HIDE_ACCOUNT_DETAILS); }

    public static boolean isConfigOverridesActive() { return isActive("configEditor", CONFIG_OVERRIDES_ENABLED); }

    public static boolean isTelemetryDisabled(Context context) { init(context); return isTelemetryDisabled(); }
    public static boolean isTelemetryDisabled() { return DISABLE_TELEMETRY.get(preferences()); }
    public static boolean isTelemetryBlocked() { return !isPaused() && isTelemetryDisabled(); }

    public static boolean isHistoryAdsDisabled(Context context) { init(context); return isHistoryAdsDisabled(); }
    public static boolean isHistoryAdsDisabled() { return DISABLE_HISTORY_ADS.get(preferences()); }
    public static boolean isHistoryAdsBlocked() { return !isPaused() && isHistoryAdsDisabled(); }

    public static boolean isUnsendMessageEnabled() { return UNSEND_MESSAGE.get(preferences()); }
    public static boolean isUnsendMessageActive() { return !isPaused() && isUnsendMessageEnabled(); }

    public static boolean applyUnsendGate(String actionId, boolean enabled) {
        if (isPaused() || !isApplied("unsendMessage") || !"unsend".equals(actionId)) {
            return enabled;
        }
        return isUnsendMessageActive();
    }

    public static boolean isGhostChatActive() { return isActive("ghostChat", GHOST_CHAT); }

    public static boolean isGhostLocketsActive() { return isActive("ghostLockets", GHOST_LOCKETS); }

    public static boolean isExifScrubberActive() { return isActive("exifScrubber", EXIF_SCRUBBER); }

    public static boolean isScreenshotPrivacyActive() { return isActive("screenshotPrivacy", SCREENSHOT_PRIVACY); }

    public static boolean isUploadDebugActive() { return isActive("uploadDebug", UPLOAD_DEBUG); }

    public static boolean isQrScannerActive() { return isActive("qrScanner", QR_SCANNER); }

    public static void setCustomQuickReactionsEnabled(Context context, boolean enabled) { CUSTOM_QUICK_REACTIONS_ENABLED.put(preferencesAfterInit(context), enabled); }
    public static boolean isCustomQuickReactionsActive() {
        return isActive("customQuickReactions", CUSTOM_QUICK_REACTIONS_ENABLED)
                && !getCustomQuickReactionsList().isEmpty();
    }

    public static void markCustomWidgetPatchApplied() { markApplied("customWidget"); }
    public static boolean isCustomWidgetPatchApplied() { return isApplied("customWidget"); }
    public static boolean isCustomWidgetActive() { return isApplied("customWidget") && !isPaused(); }

    public static boolean isWidgetHideCaptions() { return WIDGET_HIDE_CAPTIONS.get(preferences()); }

    public static boolean isWidgetHideSenderAvatar() { return WIDGET_HIDE_SENDER_AVATAR.get(preferences()); }

    public static boolean isWidgetHideBadges() { return WIDGET_HIDE_BADGES.get(preferences()); }

    public static boolean isWidgetHideFrame() { return WIDGET_HIDE_FRAME.get(preferences()); }

    public static boolean isWidgetPrivacyBlur() { return WIDGET_PRIVACY_BLUR.get(preferences()); }

    static int clampWidgetBlurStrength(int value) {
        return WIDGET_BLUR_STRENGTH.clamp(value);
    }

    public static int getWidgetBlurStrength() {
        return WIDGET_BLUR_STRENGTH.get(preferences());
    }

    public static void setWidgetBlurStrength(Context context, int strength) {
        WIDGET_BLUR_STRENGTH.put(preferencesAfterInit(context), strength);
    }

    public static void markFullResAvatarPatchApplied() { markApplied("fullResAvatar"); }
    public static boolean isFullResAvatarPatchApplied() { return isApplied("fullResAvatar"); }
    public static boolean isFullResAvatarEnabled() { return FULL_RES_AVATAR.get(preferences()); }
    public static boolean isFullResAvatarActive() { return isActive("fullResAvatar", FULL_RES_AVATAR); }

    public static void markMomentDraftsPatchApplied() { markApplied("momentDrafts"); }
    public static boolean isMomentDraftsPatchApplied() { return isApplied("momentDrafts"); }
    public static boolean isMomentDraftsEnabled() { return MOMENT_DRAFTS.get(preferences()); }
    public static boolean isMomentDraftsActive() { return isActive("momentDrafts", MOMENT_DRAFTS); }
    public static boolean isMomentDraftsShowPill() { return MOMENT_DRAFTS_SHOW_PILL.get(preferences()); }

    public static void markCustomCaptionsStudioPatchApplied() { markApplied("customCaptionsStudio"); }
    public static boolean isCustomCaptionsStudioPatchApplied() { return isApplied("customCaptionsStudio"); }
    public static boolean isCustomCaptionsStudioEnabled() { return CUSTOM_CAPTIONS_STUDIO.get(preferences()); }
    public static void setCustomCaptionsStudioEnabled(Context context, boolean enabled) { CUSTOM_CAPTIONS_STUDIO.put(preferencesAfterInit(context), enabled); }
    public static boolean isCustomCaptionsStudioActive() { return isActive("customCaptionsStudio", CUSTOM_CAPTIONS_STUDIO); }

    public static String getCustomCaptionsSpec() {
        String spec = CUSTOM_CAPTIONS_SPEC.get(preferences());
        return spec == null ? "" : spec;
    }

    public static void setCustomCaptionsSpec(Context context, String spec) {
        CUSTOM_CAPTIONS_SPEC.put(preferencesAfterInit(context), spec == null ? "" : spec);
    }

    // ------------------------------------------------------------------
    // Non-boolean & custom settings
    // ------------------------------------------------------------------

    public static Boolean unsendAnyOwnOnly(Object message, String uid) {
        if (!isApplied("unsendAnyMessage") || message == null || uid == null) {
            return null;
        }
        try {
            Field senderField = message.getClass().getDeclaredField("b");
            senderField.setAccessible(true);
            Object sender = senderField.get(message);
            return Boolean.valueOf(uid.equals(sender));
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void markHistoryReactionContext() {
        if (isApplied("historyReaction")) {
            historyReactionPending.set(true);
        }
    }

    public static boolean consumeHistoryReaction() {
        return historyReactionPending.getAndSet(false);
    }

    public static Boolean goldBadgeServerValue(Boolean server, Boolean pending) {
        return isApplied("goldBadge") && pending != null ? pending : server;
    }

    public static String getGoldColor() {
        String color = GOLD_COLOR.get(preferences());
        return isAllowedGoldColor(color) ? color : STOCK_GOLD_COLOR;
    }

    public static void setGoldColor(Context context, String color) {
        GOLD_COLOR.put(preferencesAfterInit(context), isAllowedGoldColor(color) ? color : STOCK_GOLD_COLOR);
    }

    private static boolean isAllowedGoldColor(String color) {
        if (color == null) {
            return false;
        }
        switch (color.toUpperCase(Locale.US)) {
            case "#FFB703":
            case "#FFD871":
            case "#FF2D65":
            case "#19F1FF":
            case "#88FF6A":
            case "#EAAAFF":
            case "#FFB800":
            case "#FFFFFF":
            case "#000000":
                return true;
            default:
                return false;
        }
    }

    public static long goldAccentArgb() {
        if (isPaused()) {
            return STOCK_GOLD_ARGB;
        }
        String color = getGoldColor();
        try {
            long rgb = Long.parseLong(color.substring(1), 16);
            return 0xFF000000L | rgb;
        } catch (RuntimeException ignored) {
            return STOCK_GOLD_ARGB;
        }
    }

    public static int getWidgetRefreshMinutes() {
        return WIDGET_REFRESH_MINUTES.get(preferences());
    }

    public static void setWidgetRefreshMinutes(Context context, int minutes) {
        WIDGET_REFRESH_MINUTES.put(preferencesAfterInit(context), minutes);
    }

    public static long getWidgetRefreshIntervalMs() {
        return (isPaused() ? DEFAULT_WIDGET_REFRESH_MINUTES : getWidgetRefreshMinutes()) * 60_000L;
    }

    public static int getVideoSizePx() {
        return VIDEO_SIZE.get(preferences());
    }

    public static void setVideoSizePx(Context context, int size) {
        VIDEO_SIZE.put(preferencesAfterInit(context), size);
    }

    public static int effectiveVideoSize(int stock) {
        if (isPaused()) {
            return stock;
        }
        int size = getVideoSizePx();
        return size > 0 ? size : stock;
    }

    public static int getMaxVideoLengthSeconds() {
        return MAX_VIDEO_LENGTH_SECONDS.get(preferences());
    }

    public static void setMaxVideoLengthSeconds(Context context, int seconds) {
        MAX_VIDEO_LENGTH_SECONDS.put(preferencesAfterInit(context), seconds);
    }

    public static long effectiveRecordingDurationMs(long stockMs) {
        return isPaused() ? stockMs : getMaxVideoLengthSeconds() * 1000L;
    }

    public static String getCameraFilmStyle() {
        String style = CAMERA_FILM_STYLE.get(preferences());
        return LocketFilmStyle.isValidId(style) ? style : LocketFilmStyle.ORIGINAL_ID;
    }

    public static void setCameraFilmStyle(Context context, String styleId) {
        String valid = LocketFilmStyle.isValidId(styleId) ? styleId : LocketFilmStyle.ORIGINAL_ID;
        CAMERA_FILM_STYLE.put(preferencesAfterInit(context), valid);
    }

    public static boolean isFilmTooltipShown() { return FILM_TOOLTIP_SHOWN.get(preferences()); }
    public static void setFilmTooltipShown(Context context) { FILM_TOOLTIP_SHOWN.put(preferencesAfterInit(context), true); }

    public static boolean isFilmButtonEnabled() { return FILM_BUTTON_ENABLED.get(preferences()); }

    public static boolean isCameraFilmStyleActive() {
        return isApplied("cameraFilmStyle") && !isPaused()
                && !LocketFilmStyle.ORIGINAL_ID.equals(getCameraFilmStyle());
    }

    public static Bitmap applyCameraFilmStyle(Bitmap bitmap) {
        if (bitmap == null || !isCameraFilmStyleActive()) {
            return bitmap;
        }
        return LocketFilmStyle.apply(bitmap, getCameraFilmStyle());
    }

    /** 0 = unset: show the user's real streak count. */
    public static int getStreakSpoofDays() {
        return STREAK_SPOOF_DAYS.get(preferences());
    }

    public static void setStreakSpoofDays(Context context, int days) {
        STREAK_SPOOF_DAYS.put(preferencesAfterInit(context), days);
    }

    /** NaN = unset: use the user's real location. */
    public static double getSpoofLatitude() {
        return parseClampedDouble(SPOOF_LATITUDE, -90.0, 90.0);
    }

    /** NaN = unset: use the user's real location. */
    public static double getSpoofLongitude() {
        return parseClampedDouble(SPOOF_LONGITUDE, -180.0, 180.0);
    }

    private static double parseClampedDouble(StringSetting setting, double min, double max) {
        String value = setting.get(preferences());
        if (value == null || value.isEmpty()) {
            return Double.NaN;
        }
        try {
            return Math.max(min, Math.min(max, Double.parseDouble(value)));
        } catch (NumberFormatException ignored) {
            return Double.NaN;
        }
    }

    public static boolean hasSpoofCoordinates() {
        return !Double.isNaN(getSpoofLatitude()) && !Double.isNaN(getSpoofLongitude());
    }

    public static void setSpoofCoordinates(Context context, double latitude, double longitude) {
        init(context);
        SharedPreferences preferences = preferences();
        if (preferences != null) {
            preferences.edit()
                    .putString(SPOOF_LATITUDE.key(), String.valueOf(latitude))
                    .putString(SPOOF_LONGITUDE.key(), String.valueOf(longitude))
                    .apply();
        }
    }

    public static long getTimeSpoofMillis() {
        return TIME_SPOOF_MILLIS.get(preferences());
    }

    public static void setTimeSpoofMillis(Context context, long millis) {
        TIME_SPOOF_MILLIS.put(preferencesAfterInit(context), millis);
    }

    public static int getTimerSeconds() {
        return TIMER_SECONDS.get(preferences());
    }

    public static void setTimerSeconds(Context context, int seconds) {
        TIMER_SECONDS.put(preferencesAfterInit(context), seconds);
    }

    static Map<String, String> parseConfigOverrides(String stored) {
        LinkedHashMap<String, String> overrides = new LinkedHashMap<>();
        if (stored == null || stored.isEmpty()) {
            return overrides;
        }
        for (String line : stored.split("\n")) {
            int separator = line.indexOf('=');
            if (separator <= 0) {
                continue;
            }
            String key = line.substring(0, separator).trim();
            String value = line.substring(separator + 1);
            if (key.matches("[A-Za-z0-9_.\\-]{1,128}")) {
                overrides.put(key, value);
            }
        }
        return overrides;
    }

    static String serializeConfigOverrides(Map<String, String> overrides) {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, String> entry : overrides.entrySet()) {
            if (out.length() > 0) {
                out.append('\n');
            }
            out.append(entry.getKey()).append('=').append(entry.getValue());
        }
        return out.toString();
    }

    public static Map<String, String> getConfigOverrides() {
        return parseConfigOverrides(CONFIG_OVERRIDES.get(preferences()));
    }

    public static void setConfigOverride(Context context, String key, String value) {
        init(context);
        SharedPreferences preferences = preferences();
        if (preferences == null || key == null) {
            return;
        }
        Map<String, String> overrides = getConfigOverrides();
        if (value == null) {
            overrides.remove(key);
        } else {
            String trimmed = value.length() > 8192 ? value.substring(0, 8192) : value;
            overrides.put(key, trimmed.replace("\n", " "));
        }
        preferences.edit().putString(CONFIG_OVERRIDES.key(),
                serializeConfigOverrides(overrides)).apply();
    }

    public static void clearConfigOverrides(Context context) {
        init(context);
        SharedPreferences preferences = preferences();
        if (preferences != null) {
            preferences.edit().remove(CONFIG_OVERRIDES.key()).apply();
        }
    }

    public static String getDefaultReaction() { return DEFAULT_REACTION.get(preferences()); }
    public static void setDefaultReaction(Context context, String emoji) { DEFAULT_REACTION.put(preferencesAfterInit(context), emoji); }

    public static String getCustomFont() { return CUSTOM_FONT.get(preferences()); }
    public static void setCustomFont(Context context, String family) { CUSTOM_FONT.put(preferencesAfterInit(context), family); }
    public static boolean isCustomFontActive() { return isApplied("customFont") && !isPaused() && !getCustomFont().isEmpty(); }

    public static List<String> getCustomQuickReactionsList() {
        List<String> reactions = new ArrayList<>();
        String stored = CUSTOM_QUICK_REACTIONS.get(preferences());
        if (stored == null) {
            return reactions;
        }
        for (String token : stored.split("[\\s,]+")) {
            if (token.isEmpty() || token.length() > 64 || reactions.contains(token)) {
                continue;
            }
            reactions.add(token);
            if (reactions.size() >= 20) {
                break;
            }
        }
        return reactions;
    }

    public static void setCustomQuickReactions(Context context, String text) {
        init(context);
        SharedPreferences preferences = preferences();
        if (preferences != null) {
            List<String> reactions = new ArrayList<>();
            if (text != null) {
                for (String token : text.split("[\\s,]+")) {
                    if (!token.isEmpty() && token.length() <= 64
                            && !reactions.contains(token) && reactions.size() < 20) {
                        reactions.add(token);
                    }
                }
            }
            preferences.edit()
                    .putString(CUSTOM_QUICK_REACTIONS.key(), String.join(" ", reactions))
                    .apply();
        }
    }

    public static int getBiometricTimeoutSec() {
        return BIOMETRIC_TIMEOUT.get(preferences());
    }

    public static void setBiometricTimeoutSec(Context context, int seconds) {
        BIOMETRIC_TIMEOUT.put(preferencesAfterInit(context), seconds);
    }

    public static List<Float> parseZoomTapStops(String text) {
        List<Float> stops = new ArrayList<>();
        if (text == null) {
            return stops;
        }
        for (String token : text.split("[\\s,]+")) {
            if (token.isEmpty()) {
                continue;
            }
            try {
                float value = Float.parseFloat(token.replace("x", ""));
                if (value >= 0.1f && value <= 20f && !stops.contains(value) && stops.size() < 8) {
                    stops.add(value);
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return stops;
    }

    public static List<Float> getZoomTapStopsList() {
        return parseZoomTapStops(ZOOM_TAP_STOPS.get(preferences()));
    }

    public static String getZoomTapStopsText() {
        return formatZoomStops(getZoomTapStopsList());
    }

    public static String formatZoomStop(float value) {
        String formatted = String.format(Locale.US, "%.1f", value);
        return formatted.endsWith(".0")
                ? formatted.substring(0, formatted.length() - 2)
                : formatted;
    }

    private static String formatZoomStops(List<Float> stops) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < stops.size(); i++) {
            if (i > 0) {
                text.append(' ');
            }
            text.append(formatZoomStop(stops.get(i)));
        }
        return text.toString();
    }

    public static void setZoomTapStops(Context context, String text) {
        ZOOM_TAP_STOPS.put(preferencesAfterInit(context), formatZoomStops(parseZoomTapStops(text)));
    }

    public static boolean isZoomTapStopsActive() {
        return isApplied("zoomTapStops") && !isPaused() && !getZoomTapStopsList().isEmpty();
    }

    public static int getPhotoQualityPercent() {
        return PHOTO_QUALITY.get(preferences());
    }

    public static void setPhotoQualityPercent(Context context, int percent) {
        PHOTO_QUALITY.put(preferencesAfterInit(context), percent);
    }

    public static int getVideoBitrateKbps() {
        return VIDEO_BITRATE.get(preferences());
    }

    public static void setVideoBitrateKbps(Context context, int kbps) {
        VIDEO_BITRATE.put(preferencesAfterInit(context), kbps);
    }

    public static boolean isPhotoQualityOverridden() {
        if (isPaused()) {
            return false;
        }
        SharedPreferences preferences = preferences();
        return preferences != null && preferences.contains(PHOTO_QUALITY.key());
    }


    public static int effectiveJpegQuality(int stock) {
        return isPhotoQualityPatchApplied() && isPhotoQualityOverridden()
                ? getPhotoQualityPercent()
                : stock;
    }

    // ------------------------------------------------------------------
    // Preference helpers
    // ------------------------------------------------------------------

    private static SharedPreferences preferencesAfterInit(Context context) {
        init(context);
        return preferences();
    }

    private static boolean isActive(String featureId, BoolSetting setting) {
        return isApplied(featureId) && !isPaused() && setting.get(preferences());
    }

    /** Reads a registry bool setting through the bound preferences. */
    public static boolean getSetting(BoolSetting setting) {
        return setting != null && setting.get(preferences());
    }

    /** Writes a registry bool setting, binding the context first. */
    public static void setSetting(Context context, BoolSetting setting, boolean enabled) {
        if (setting != null) {
            setting.put(preferencesAfterInit(context), enabled);
        }
    }

    public static boolean flush(Context context) {
        init(context);
        SharedPreferences preferences = preferences();
        return preferences == null || preferences.edit().commit();
    }

    public static void resetToDefaults(Context context) {
        init(context);
        SharedPreferences preferences = preferences();
        if (preferences != null) {
            preferences.edit().clear().apply();
        }
    }

    private static SharedPreferences preferences() {
        SharedPreferences preferences = cachedPreferences;
        if (preferences != null) {
            return preferences;
        }
        Context context = appContext;
        if (context == null) {
            return null;
        }

        preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        cachedPreferences = preferences;
        return preferences;
    }
}
