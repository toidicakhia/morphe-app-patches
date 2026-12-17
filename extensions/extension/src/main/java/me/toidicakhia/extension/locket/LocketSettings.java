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
import me.toidicakhia.extension.shared.settings.BoolSetting;
import me.toidicakhia.extension.shared.settings.ChoiceSetting;
import me.toidicakhia.extension.shared.settings.IntSetting;
import me.toidicakhia.extension.shared.settings.LongSetting;
import me.toidicakhia.extension.shared.settings.StringSetting;

public final class LocketSettings {




    public static final int VIDEO_BITRATE_STEP_KBPS = 50;

    public static final long STOCK_GOLD_ARGB = 0xFFFFB703L;
    public static final String STOCK_GOLD_COLOR = "#FFB703";





    // ------------------------------------------------------------------
    // Settings registry: key + default (+ range/choices) defined once per value.
    // ------------------------------------------------------------------

    public static final FeatureBoolSetting EXIF_SCRUBBER = new FeatureBoolSetting("exif_scrubber", false, LocketPreferences.PROVIDER, "exifScrubber");
    public static final FeatureBoolSetting ACCOUNT_DATA_EXPORT = new FeatureBoolSetting("locket_extra_account_data_export", true, LocketPreferences.PROVIDER, "accountDataExport");
    public static final FeatureBoolSetting ALL_SHARE_DESTINATIONS = new FeatureBoolSetting("locket_extra_all_share_destinations", true, LocketPreferences.PROVIDER, "allShareDestinations");
    public static final FeatureBoolSetting AUTO_SAVE_SENT = new FeatureBoolSetting("locket_extra_auto_save_sent", false, LocketPreferences.PROVIDER, "autoSaveSent");
    public static final FeatureBoolSetting BACK_CAMERA = new FeatureBoolSetting("locket_extra_back_camera", true, LocketPreferences.PROVIDER, "backCamera");
    public static final FeatureBoolSetting BIOMETRIC_LOCK = new FeatureBoolSetting("locket_extra_biometric_lock", false, LocketPreferences.PROVIDER, "biometricLock");
    public static final FeatureBoolSetting BYPASS_RECAPTCHA = new FeatureBoolSetting("locket_extra_bypass_recaptcha", true, LocketPreferences.PROVIDER, "bypassRecaptcha");
    public static final FeatureBoolSetting CAMERA_BRIGHTNESS_BOOST = new FeatureBoolSetting("locket_extra_camera_brightness_boost", false, LocketPreferences.PROVIDER, "cameraBrightnessBoost");
    public static final FeatureBoolSetting CAMERA_GRID_OVERLAY = new FeatureBoolSetting("locket_extra_camera_grid_overlay", false, LocketPreferences.PROVIDER, "cameraGridOverlay");
    public static final FeatureBoolSetting CAMERA_ROTATION = new FeatureBoolSetting("locket_extra_camera_rotation", true, LocketPreferences.PROVIDER, "cameraRotation");
    public static final FeatureBoolSetting CAMERA_TIMER_ENABLED = new FeatureBoolSetting("locket_extra_camera_timer_enabled", false, LocketPreferences.PROVIDER, "cameraTimer");
    public static final FeatureBoolSetting CATCH_UP_DECK = new FeatureBoolSetting("locket_extra_catch_up_deck", true, LocketPreferences.PROVIDER, "catchUpDeck");
    public static final FeatureBoolSetting CONFIG_OVERRIDES_ENABLED = new FeatureBoolSetting("locket_extra_config_overrides_enabled", true, LocketPreferences.PROVIDER, "configEditor");
    public static final FeatureBoolSetting CUSTOM_CAPTIONS_STUDIO = new FeatureBoolSetting("locket_extra_custom_captions_studio", true, LocketPreferences.PROVIDER, "customCaptionsStudio");
    public static final FeatureBoolSetting CUSTOM_QUICK_REACTIONS_ENABLED = new FeatureBoolSetting("locket_extra_custom_quick_reactions_enabled", false, LocketPreferences.PROVIDER, "customQuickReactions");
    public static final FeatureBoolSetting DAILY_REMINDER_SILENCER = new FeatureBoolSetting("locket_extra_daily_reminder_silencer", true, LocketPreferences.PROVIDER, "dailyReminderSilencer");
    public static final FeatureBoolSetting DISABLE_HAPTICS = new FeatureBoolSetting("locket_extra_disable_haptics", false, LocketPreferences.PROVIDER, "disableHaptics");
    public static final FeatureBoolSetting DISABLE_HISTORY_ADS = new FeatureBoolSetting("locket_extra_disable_history_ads", true, LocketPreferences.PROVIDER, "historyAds");
    public static final FeatureBoolSetting DISABLE_TELEMETRY = new FeatureBoolSetting("locket_extra_disable_telemetry", true, LocketPreferences.PROVIDER, "telemetry");
    public static final FeatureBoolSetting FAST_CAMERA = new FeatureBoolSetting("locket_extra_fast_camera", true, LocketPreferences.PROVIDER, "fastCamera");
    public static final FeatureBoolSetting FEATURE_GATES = new FeatureBoolSetting("locket_extra_feature_gates", true, LocketPreferences.PROVIDER, "gold");
    public static final FeatureBoolSetting FILM_BUTTON_ENABLED = new FeatureBoolSetting("locket_extra_film_button_enabled", false, LocketPreferences.PROVIDER, "cameraFilmStyle");
    public static final FeatureBoolSetting FILM_TOOLTIP_SHOWN = new FeatureBoolSetting("locket_extra_film_tooltip_shown", false, LocketPreferences.PROVIDER, "cameraFilmStyle");
    public static final FeatureBoolSetting FLASHLIGHT = new FeatureBoolSetting("locket_extra_flashlight", false, LocketPreferences.PROVIDER, "flashlight");
    public static final FeatureBoolSetting FOF_SUGGESTIONS = new FeatureBoolSetting("locket_extra_fof_suggestions", true, LocketPreferences.PROVIDER, "fofSuggestions");
    public static final FeatureBoolSetting FRESHER_CACHE = new FeatureBoolSetting("locket_extra_fresher_cache", true, LocketPreferences.PROVIDER, "fresherCache");
    public static final FeatureBoolSetting FULL_RES_AVATAR = new FeatureBoolSetting("locket_extra_full_res_avatar", true, LocketPreferences.PROVIDER, "fullResAvatar");
    public static final FeatureBoolSetting GHOST_CHAT = new FeatureBoolSetting("locket_extra_ghost_chat", false, LocketPreferences.PROVIDER, "ghostChat");
    public static final FeatureBoolSetting GHOST_LOCKETS = new FeatureBoolSetting("locket_extra_ghost_lockets", false, LocketPreferences.PROVIDER, "ghostLockets");
    public static final FeatureBoolSetting GROUPS_HEARTBEAT = new FeatureBoolSetting("locket_extra_groups_heartbeat", true, LocketPreferences.PROVIDER, "groupsHeartbeat");
    public static final FeatureBoolSetting HIDE_ACCOUNT_DETAILS = new FeatureBoolSetting("locket_extra_hide_account_details", false, LocketPreferences.PROVIDER, "hideAccountDetails");
    public static final FeatureBoolSetting HIDE_FROM_RECENTS = new FeatureBoolSetting("locket_extra_hide_from_recents", false, LocketPreferences.PROVIDER, "hideFromRecents");
    public static final FeatureBoolSetting HIDE_GOLD_BUTTON = new FeatureBoolSetting("locket_extra_hide_gold_button", true, LocketPreferences.PROVIDER, "hideGoldButton");
    public static final FeatureBoolSetting HIDE_REFERRAL_POPUPS = new FeatureBoolSetting("locket_extra_hide_referral_popups", true, LocketPreferences.PROVIDER, "hideReferralPopups");
    public static final FeatureBoolSetting HIDE_TIPS = new FeatureBoolSetting("locket_extra_hide_tips", true, LocketPreferences.PROVIDER, "hideTips");
    public static final FeatureBoolSetting HIDE_UI_CLUTTER = new FeatureBoolSetting("locket_extra_hide_ui_clutter", true, LocketPreferences.PROVIDER, "hideClutter");
    public static final FeatureBoolSetting HIGH_REFRESH_RATE = new FeatureBoolSetting("locket_extra_high_refresh_rate", false, LocketPreferences.PROVIDER, "highRefreshRate");
    public static final FeatureBoolSetting HISTORY_CACHE_BOOST = new FeatureBoolSetting("locket_extra_history_cache_boost", true, LocketPreferences.PROVIDER, "historyCacheBoost");
    public static final FeatureBoolSetting HQ_THUMBNAILS = new FeatureBoolSetting("locket_extra_hq_thumbnails", true, LocketPreferences.PROVIDER, "hqThumbnails");
    public static final FeatureBoolSetting KEEP_SCREEN_AWAKE = new FeatureBoolSetting("locket_extra_keep_screen_awake", true, LocketPreferences.PROVIDER, "keepScreenAwake");
    public static final FeatureBoolSetting LOCATION_SPOOF_ENABLED = new FeatureBoolSetting("locket_extra_location_spoof_enabled", false, LocketPreferences.PROVIDER, "locationSpoof");
    public static final BoolSetting MICROPHONE = new BoolSetting("locket_extra_microphone", true, LocketPreferences.PROVIDER);
    public static final BoolSetting MIC_PERMISSION_REQUESTED = new BoolSetting("locket_extra_mic_permission_requested", false, LocketPreferences.PROVIDER);
    public static final FeatureBoolSetting MIRROR_FRONT = new FeatureBoolSetting("locket_extra_mirror_front", true, LocketPreferences.PROVIDER, "mirrorFront");
    public static final FeatureBoolSetting MOMENT_DRAFTS = new FeatureBoolSetting("locket_extra_moment_drafts", true, LocketPreferences.PROVIDER, "momentDrafts");
    public static final FeatureBoolSetting MOMENT_DRAFTS_SHOW_PILL = new FeatureBoolSetting("locket_extra_moment_drafts_show_pill", true, LocketPreferences.PROVIDER, "momentDrafts");
    public static final FeatureBoolSetting MONTHLY_REWIND = new FeatureBoolSetting("locket_extra_monthly_rewind", true, LocketPreferences.PROVIDER, "monthlyRewind");
    public static final FeatureBoolSetting MOTION_PHOTO_VIDEO = new FeatureBoolSetting("locket_extra_motion_photo_video", false, LocketPreferences.PROVIDER, "motionPhotoVideo");
    public static final FeatureBoolSetting NOTIFICATION_SHIELD = new FeatureBoolSetting("locket_extra_notification_shield", false, LocketPreferences.PROVIDER, "notificationShield");
    public static final BoolSetting PAUSED = new BoolSetting("locket_extra_paused", false, LocketPreferences.PROVIDER);
    public static final FeatureBoolSetting PHOTO_NO_CROP = new FeatureBoolSetting("locket_extra_photo_no_crop", false, LocketPreferences.PROVIDER, "photoNoCrop");
    public static final FeatureBoolSetting PRIVACY_CHOICES = new FeatureBoolSetting("locket_extra_privacy_choices", true, LocketPreferences.PROVIDER, "privacyChoices");
    public static final FeatureBoolSetting QR_SCANNER = new FeatureBoolSetting("locket_extra_qr_scanner", true, LocketPreferences.PROVIDER, "qrScanner");
    public static final FeatureBoolSetting RAISE_FRIEND_LIMIT = new FeatureBoolSetting("locket_extra_raise_friend_limit", true, LocketPreferences.PROVIDER, "raiseFriendLimit");
    public static final FeatureBoolSetting RECORD_VIDEO = new FeatureBoolSetting("locket_extra_record_video", true, LocketPreferences.PROVIDER, "recordVideo");
    public static final FeatureBoolSetting REMOVE_SHARE_WATERMARKS = new FeatureBoolSetting("locket_extra_remove_share_watermarks", true, LocketPreferences.PROVIDER, "removeShareWatermarks");
    public static final FeatureBoolSetting SCREENSHOT_PRIVACY = new FeatureBoolSetting("locket_extra_screenshot_privacy", true, LocketPreferences.PROVIDER, "screenshotPrivacy");
    public static final FeatureBoolSetting STORE_REVIEW_SILENCER = new FeatureBoolSetting("locket_extra_store_review_silencer", true, LocketPreferences.PROVIDER, "storeReviewSilencer");
    public static final FeatureBoolSetting STREAK_SILENCER = new FeatureBoolSetting("locket_extra_streak_silencer", false, LocketPreferences.PROVIDER, "streakSilencer");
    public static final FeatureBoolSetting STREAK_SPOOF_ENABLED = new FeatureBoolSetting("locket_extra_streak_spoof_enabled", false, LocketPreferences.PROVIDER, "streakSpoof");
    public static final FeatureBoolSetting TIME_SPOOF_ENABLED = new FeatureBoolSetting("locket_extra_time_spoof_enabled", false, LocketPreferences.PROVIDER, "timeSpoof");
    public static final FeatureBoolSetting ULTRAWIDE_CAMERA = new FeatureBoolSetting("locket_extra_ultrawide_camera", true, LocketPreferences.PROVIDER, "ultrawideCamera");
    public static final FeatureBoolSetting UNLOCK_ALL_GATED = new FeatureBoolSetting("locket_extra_unlock_all_gated", false, LocketPreferences.PROVIDER, "unlockAllGated");
    public static final FeatureBoolSetting UNLOCK_ALL_OVERLAYS = new FeatureBoolSetting("locket_extra_unlock_all_overlays", true, LocketPreferences.PROVIDER, "unlockAllOverlays");
    public static final FeatureBoolSetting UNLOCK_GOLD = new FeatureBoolSetting("locket_extra_unlock_gold", true, LocketPreferences.PROVIDER, "gold");
    public static final FeatureBoolSetting UNLOCK_SOCIAL = new FeatureBoolSetting("locket_extra_unlock_social", true, LocketPreferences.PROVIDER, "unlockSocial");
    public static final FeatureBoolSetting UNSEND_MESSAGE = new FeatureBoolSetting("locket_extra_unsend_message", true, LocketPreferences.PROVIDER, "unsendMessage");
    public static final FeatureBoolSetting UPLOAD_DEBUG = new FeatureBoolSetting("locket_extra_upload_debug", false, LocketPreferences.PROVIDER, "uploadDebug");
    public static final FeatureBoolSetting UPLOAD_FAILURE_NOTIFICATIONS = new FeatureBoolSetting("locket_extra_upload_failure_notifications", true, LocketPreferences.PROVIDER, "uploadFailureNotifications");
    public static final FeatureBoolSetting USERNAME_SUGGESTIONS = new FeatureBoolSetting("locket_extra_username_suggestions", true, LocketPreferences.PROVIDER, "usernameSuggestions");
    public static final FeatureBoolSetting VIDEO_NO_CROP = new FeatureBoolSetting("locket_extra_video_no_crop", false, LocketPreferences.PROVIDER, "videoCrop");
    public static final FeatureBoolSetting VOLUME_ZOOM = new FeatureBoolSetting("locket_extra_volume_zoom", false, LocketPreferences.PROVIDER, "volumeZoom");
    public static final FeatureBoolSetting WIDGET_HIDE_BADGES = new FeatureBoolSetting("locket_extra_widget_hide_badges", true, LocketPreferences.PROVIDER, "customWidget");
    public static final FeatureBoolSetting WIDGET_HIDE_CAPTIONS = new FeatureBoolSetting("locket_extra_widget_hide_captions", true, LocketPreferences.PROVIDER, "customWidget");
    public static final FeatureBoolSetting WIDGET_HIDE_FRAME = new FeatureBoolSetting("locket_extra_widget_hide_frame", false, LocketPreferences.PROVIDER, "customWidget");
    public static final FeatureBoolSetting WIDGET_HIDE_SENDER_AVATAR = new FeatureBoolSetting("locket_extra_widget_hide_sender_avatar", false, LocketPreferences.PROVIDER, "customWidget");
    public static final FeatureBoolSetting WIDGET_PRIVACY_BLUR = new FeatureBoolSetting("locket_extra_widget_privacy_blur", false, LocketPreferences.PROVIDER, "customWidget");
    public static final FeatureBoolSetting YEAR_OF_HORSE_ICON = new FeatureBoolSetting("locket_extra_year_of_horse_icon", true, LocketPreferences.PROVIDER, "yearOfHorseIcon");

    public static final FeatureIntSetting PHOTO_QUALITY = new FeatureIntSetting("locket_extra_photo_quality", 80, 50, 100, LocketPreferences.PROVIDER, "photoQuality");
    public static final FeatureIntSetting VIDEO_BITRATE = new FeatureIntSetting("locket_extra_video_bitrate", 1000, 600, 1200, LocketPreferences.PROVIDER, "recordVideo");
    public static final FeatureIntSetting WIDGET_REFRESH_MINUTES = new FeatureIntSetting("locket_extra_widget_refresh_minutes", 8, 1, 60, LocketPreferences.PROVIDER, "widgetRefresh");
    public static final FeatureIntSetting WIDGET_BLUR_STRENGTH = new FeatureIntSetting("locket_extra_widget_blur_strength", 70, 20, 100, LocketPreferences.PROVIDER, "customWidget");
    public static final FeatureIntSetting MAX_VIDEO_LENGTH_SECONDS = new FeatureIntSetting("locket_extra_max_video_length_seconds", 60, 1, 60, LocketPreferences.PROVIDER, "recordVideo");
    public static final FeatureIntSetting STREAK_SPOOF_DAYS = new FeatureIntSetting("locket_extra_streak_spoof_days", 0, 0, 36500, LocketPreferences.PROVIDER, "streakSpoof");
    public static final FeatureIntSetting BIOMETRIC_TIMEOUT = new FeatureIntSetting("locket_extra_biometric_timeout_sec", 60, LocketPreferences.PROVIDER, "biometricLock");
    public static final FeatureChoiceSetting<Integer> VIDEO_SIZE = new FeatureChoiceSetting<>("locket_extra_video_size", 0, LocketPreferences.PROVIDER, "videoCrop", 0, 720, 576, 480, 368, 256, 176);
    public static final FeatureChoiceSetting<Integer> TIMER_SECONDS = new FeatureChoiceSetting<>("locket_extra_timer_seconds", 3, LocketPreferences.PROVIDER, "cameraTimer", 3, 5, 10);
    public static final FeatureLongSetting TIME_SPOOF_MILLIS = new FeatureLongSetting("locket_extra_time_spoof_millis", 0L, LocketPreferences.PROVIDER, "timeSpoof");
    public static final FeatureStringSetting GOLD_COLOR = new FeatureStringSetting("locket_extra_gold_color", STOCK_GOLD_COLOR, LocketPreferences.PROVIDER, "goldColor");
    public static final FeatureStringSetting CAMERA_FILM_STYLE = new FeatureStringSetting("locket_extra_camera_film_style", LocketFilmStyle.ORIGINAL_ID, LocketPreferences.PROVIDER, "cameraFilmStyle");
    public static final FeatureStringSetting CUSTOM_CAPTIONS_SPEC = new FeatureStringSetting("locket_extra_custom_captions_spec", "", LocketPreferences.PROVIDER, "customCaptionsStudio");
    public static final FeatureStringSetting DEFAULT_REACTION = new FeatureStringSetting("locket_extra_default_reaction", "", LocketPreferences.PROVIDER, "defaultReaction");
    public static final FeatureStringSetting CUSTOM_FONT = new FeatureStringSetting("locket_extra_custom_font", "", LocketPreferences.PROVIDER, "customFont");
    public static final FeatureStringSetting CUSTOM_QUICK_REACTIONS = new FeatureStringSetting("locket_extra_custom_quick_reactions", "", LocketPreferences.PROVIDER, "customQuickReactions");
    public static final FeatureStringSetting ZOOM_TAP_STOPS = new FeatureStringSetting("locket_extra_zoom_tap_stops", "", LocketPreferences.PROVIDER, "zoomTapStops");
    public static final FeatureStringSetting CONFIG_OVERRIDES = new FeatureStringSetting("locket_extra_config_overrides", null, LocketPreferences.PROVIDER, "configEditor");
    public static final FeatureStringSetting SPOOF_LATITUDE = new FeatureStringSetting("locket_extra_spoof_latitude", "", LocketPreferences.PROVIDER, "locationSpoof");
    public static final FeatureStringSetting SPOOF_LONGITUDE = new FeatureStringSetting("locket_extra_spoof_longitude", "", LocketPreferences.PROVIDER, "locationSpoof");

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

    /** Kept for patched bytecode, which calls this by name; delegates to {@link LocketPreferences}. */
    public static void init(Context context) {
        LocketPreferences.init(context);
    }

    // ------------------------------------------------------------------
    // Patch-applied flags
    // ------------------------------------------------------------------

    public static void markGoldPatchApplied() { markApplied("gold"); }

    public static void markUnlockSocialPatchApplied() { markApplied("unlockSocial"); }

    public static void markHideFromRecentsPatchApplied() { markApplied("hideFromRecents"); }

    public static void markHideClutterPatchApplied() { markApplied("hideClutter"); }

    public static void markStreakSilencerPatchApplied() { markApplied("streakSilencer"); }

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

    public static void markFlashlightPatchApplied() { markApplied("flashlight"); }

    public static void markNotificationShieldPatchApplied() { markApplied("notificationShield"); }

    public static void markFastCameraPatchApplied() { markApplied("fastCamera"); }

    public static void markKeepScreenAwakePatchApplied() { markApplied("keepScreenAwake"); }

    public static void markDisableHapticsPatchApplied() { markApplied("disableHaptics"); }

    public static void markHighRefreshRatePatchApplied() { markApplied("highRefreshRate"); }

    public static void markCameraBrightnessBoostPatchApplied() { markApplied("cameraBrightnessBoost"); }

    public static void markCameraGridOverlayPatchApplied() { markApplied("cameraGridOverlay"); }

    public static void markCompactPreviewPatchApplied() { markApplied("compactPreview"); }

    public static void markRemoveShareWatermarksPatchApplied() { markApplied("removeShareWatermarks"); }

    public static void markBackCameraPatchApplied() { markApplied("backCamera"); }

    public static void markRecordVideoPatchApplied() { markApplied("recordVideo"); }

    public static void markPhotoQualityPatchApplied() { markApplied("photoQuality"); }

    public static void markSilentShutterPatchApplied() { markApplied("silentShutter"); }

    public static void markPhotoResolutionPatchApplied() { markApplied("photoResolution"); }

    public static void markMusicCaptionPatchApplied() { markApplied("musicCaption"); }

    public static void markUnsendAnyMessagePatchApplied() { markApplied("unsendAnyMessage"); }

    public static void markEmailLoginPatchApplied() { markApplied("emailLogin"); }

    public static void markPresetCaptionsPatchApplied() { markApplied("presetCaptions"); }

    public static void markKeepHolidayCaptionsPatchApplied() { markApplied("keepHolidayCaptions"); }

    public static void markHistoryReactionPatchApplied() { markApplied("historyReaction"); }

    public static void markGoldBadgePatchApplied() { markApplied("goldBadge"); }

    public static void markGoldColorPatchApplied() { markApplied("goldColor"); }

    public static void markWidgetRefreshPatchApplied() { markApplied("widgetRefresh"); }

    public static void markVideoCropPatchApplied() { markApplied("videoCrop"); }

    public static void markPhotoNoCropPatchApplied() { markApplied("photoNoCrop"); }

    public static void markMotionPhotoVideoPatchApplied() { markApplied("motionPhotoVideo"); }

    public static void markCameraFilmStylePatchApplied() { markApplied("cameraFilmStyle"); }

    public static void markStreakSpoofPatchApplied() { markApplied("streakSpoof"); }

    public static void markLocationSpoofPatchApplied() { markApplied("locationSpoof"); }

    public static void markTimeSpoofPatchApplied() { markApplied("timeSpoof"); }

    public static void markCameraTimerPatchApplied() { markApplied("cameraTimer"); }

    public static void markHideAccountDetailsPatchApplied() { markApplied("hideAccountDetails"); }

    public static void markConfigEditorPatchApplied() { markApplied("configEditor"); }

    public static void markUnlockAllGatedPatchApplied() { markApplied("unlockAllGated"); }

    public static void markTelemetryPatchApplied() { markApplied("telemetry"); }

    public static void markHistoryAdsPatchApplied() { markApplied("historyAds"); }

    public static void markUnsendMessagePatchApplied() { markApplied("unsendMessage"); }

    public static void markGhostChatPatchApplied() { markApplied("ghostChat"); }

    public static void markGhostLocketsPatchApplied() { markApplied("ghostLockets"); }

    public static void markScreenshotPrivacyPatchApplied() { markApplied("screenshotPrivacy"); }

    public static void markQrScannerPatchApplied() { markApplied("qrScanner"); }

    public static void markUploadDebugPatchApplied() { markApplied("uploadDebug"); }

    public static void markMirrorFrontPatchApplied() { markApplied("mirrorFront"); }

    public static void markDefaultReactionPatchApplied() { markApplied("defaultReaction"); }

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
        return override != null ? override : PAUSED.get();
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






























    public static void saveSentMomentPath(Path path) {
        if (path != null && LocketSettings.AUTO_SAVE_SENT.isActive()) {
            LocketAutoSave.save(path);
        }
    }




    public static boolean isNotificationShieldActive() { return NOTIFICATION_SHIELD.isActive(); }







    public static Bitmap applyShareWatermarkSetting(Bitmap bitmap) {
        if (bitmap == null || !REMOVE_SHARE_WATERMARKS.isActive()) {
            return bitmap;
        }
        return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
    }




    public static void noteCameraState(boolean frontFacing) {
        latestFrontFacing = frontFacing;
        latestFrontFacingKnown = true;
    }

    public static boolean applyInitialFacing(boolean frontFacing) {
        if (!LocketSettings.BACK_CAMERA.isActive()) {
            return frontFacing;
        }
        return latestFrontFacingKnown ? latestFrontFacing : false;
    }

    public static boolean isRecordVideoActive() { return !isPaused() && LocketSettings.RECORD_VIDEO.get(); }



    public static boolean isVideoNoCropActive() { return !isPaused() && LocketSettings.VIDEO_NO_CROP.get(); }







    public static boolean isTimeSpoofActive() { return TIME_SPOOF_ENABLED.isActive() && LocketSettings.TIME_SPOOF_MILLIS.get() > 0; }




    public static boolean isTelemetryBlocked() { return !isPaused() && LocketSettings.DISABLE_TELEMETRY.get(); }

    public static boolean isHistoryAdsBlocked() { return !isPaused() && LocketSettings.DISABLE_HISTORY_ADS.get(); }

    public static boolean isUnsendMessageActive() { return !isPaused() && LocketSettings.UNSEND_MESSAGE.get(); }

    public static boolean applyUnsendGate(String actionId, boolean enabled) {
        if (isPaused() || !UNSEND_MESSAGE.isApplied() || !"unsend".equals(actionId)) {
            return enabled;
        }
        return isUnsendMessageActive();
    }

    public static boolean isGhostChatActive() { return GHOST_CHAT.isActive(); }

    public static boolean isGhostLocketsActive() { return GHOST_LOCKETS.isActive(); }





    public static boolean isCustomQuickReactionsActive() {
        return CUSTOM_QUICK_REACTIONS_ENABLED.isActive()
                && !getCustomQuickReactionsList().isEmpty();
    }

    public static void markCustomWidgetPatchApplied() { markApplied("customWidget"); }
    public static boolean isCustomWidgetActive() { return isApplied("customWidget") && !isPaused(); }






    static int clampWidgetBlurStrength(int value) {
        return WIDGET_BLUR_STRENGTH.clamp(value);
    }



    public static void markFullResAvatarPatchApplied() { markApplied("fullResAvatar"); }

    public static void markMomentDraftsPatchApplied() { markApplied("momentDrafts"); }

    public static void markCustomCaptionsStudioPatchApplied() { markApplied("customCaptionsStudio"); }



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
        String color = GOLD_COLOR.get();
        return isAllowedGoldColor(color) ? color : STOCK_GOLD_COLOR;
    }

    public static void setGoldColor(Context context, String color) {
        GOLD_COLOR.set(context, isAllowedGoldColor(color) ? color : STOCK_GOLD_COLOR);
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



    public static long getWidgetRefreshIntervalMs() {
        return (isPaused() ? WIDGET_REFRESH_MINUTES.defaultValue() : LocketSettings.WIDGET_REFRESH_MINUTES.get()) * 60_000L;
    }



    public static int effectiveVideoSize(int stock) {
        if (isPaused()) {
            return stock;
        }
        int size = LocketSettings.VIDEO_SIZE.get();
        return size > 0 ? size : stock;
    }



    public static long effectiveRecordingDurationMs(long stockMs) {
        return isPaused() ? stockMs : LocketSettings.MAX_VIDEO_LENGTH_SECONDS.get() * 1000L;
    }

    public static String getCameraFilmStyle() {
        String style = CAMERA_FILM_STYLE.get();
        return LocketFilmStyle.isValidId(style) ? style : LocketFilmStyle.ORIGINAL_ID;
    }

    public static void setCameraFilmStyle(Context context, String styleId) {
        String valid = LocketFilmStyle.isValidId(styleId) ? styleId : LocketFilmStyle.ORIGINAL_ID;
        CAMERA_FILM_STYLE.set(context, valid);
    }



    public static boolean isCameraFilmStyleActive() {
        return CAMERA_FILM_STYLE.isApplied() && !isPaused()
                && !LocketFilmStyle.ORIGINAL_ID.equals(getCameraFilmStyle());
    }

    public static Bitmap applyCameraFilmStyle(Bitmap bitmap) {
        if (bitmap == null || !isCameraFilmStyleActive()) {
            return bitmap;
        }
        return LocketFilmStyle.apply(bitmap, getCameraFilmStyle());
    }

    /** 0 = unset: show the user's real streak count. */


    /** NaN = unset: use the user's real location. */
    public static double getSpoofLatitude() {
        return parseClampedDouble(SPOOF_LATITUDE, -90.0, 90.0);
    }

    /** NaN = unset: use the user's real location. */
    public static double getSpoofLongitude() {
        return parseClampedDouble(SPOOF_LONGITUDE, -180.0, 180.0);
    }

    private static double parseClampedDouble(StringSetting setting, double min, double max) {
        String value = setting.get();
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
        SharedPreferences preferences = LocketPreferences.get();
        if (preferences != null) {
            preferences.edit()
                    .putString(SPOOF_LATITUDE.key(), String.valueOf(latitude))
                    .putString(SPOOF_LONGITUDE.key(), String.valueOf(longitude))
                    .apply();
        }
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
        return parseConfigOverrides(CONFIG_OVERRIDES.get());
    }

    public static void setConfigOverride(Context context, String key, String value) {
        init(context);
        SharedPreferences preferences = LocketPreferences.get();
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
        SharedPreferences preferences = LocketPreferences.get();
        if (preferences != null) {
            preferences.edit().remove(CONFIG_OVERRIDES.key()).apply();
        }
    }


    public static boolean isCustomFontActive() { return CUSTOM_FONT.isApplied() && !isPaused() && !LocketSettings.CUSTOM_FONT.get().isEmpty(); }

    public static List<String> getCustomQuickReactionsList() {
        List<String> reactions = new ArrayList<>();
        String stored = CUSTOM_QUICK_REACTIONS.get();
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
        SharedPreferences preferences = LocketPreferences.get();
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



    private static List<Float> parseZoomTapStops(String text) {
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
        return parseZoomTapStops(ZOOM_TAP_STOPS.get());
    }

    public static String getZoomTapStopsText() {
        return formatZoomStops(getZoomTapStopsList());
    }

    private static String formatZoomStop(float value) {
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
        ZOOM_TAP_STOPS.set(context, formatZoomStops(parseZoomTapStops(text)));
    }

    public static boolean isZoomTapStopsActive() {
        return ZOOM_TAP_STOPS.isApplied() && !isPaused() && !getZoomTapStopsList().isEmpty();
    }





    public static boolean isPhotoQualityOverridden() {
        if (isPaused()) {
            return false;
        }
        SharedPreferences preferences = LocketPreferences.get();
        return preferences != null && preferences.contains(PHOTO_QUALITY.key());
    }


    public static int effectiveJpegQuality(int stock) {
        return PHOTO_QUALITY.isApplied() && isPhotoQualityOverridden()
                ? LocketSettings.PHOTO_QUALITY.get()
                : stock;
    }

    // ------------------------------------------------------------------
    // Preference helpers
    // ------------------------------------------------------------------

}
