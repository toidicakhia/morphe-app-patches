package me.toidicakhia.extension.locket.captions.social;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.settings.FeatureBoolSetting;
import me.toidicakhia.extension.locket.settings.FeatureStringSetting;

/** Local input fields only: no Instagram account linking or Map geocoding is claimed. */
final class LocketSocialCaptionDialog {
    private final Activity activity;
    private final LinearLayout rows;

    private LocketSocialCaptionDialog(Activity activity) {
        this.activity = activity;
        this.rows = new LinearLayout(activity);
        rows.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(18 * activity.getResources().getDisplayMetrics().density);
        rows.setPadding(pad, 0, pad, 0);
    }

    static void show(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        LocketSocialCaptionDialog dialog = new LocketSocialCaptionDialog(activity);
        Switch mapEnabled = dialog.toggle(LocketStrings.t("locket.social_caption_enable_map"),
                LocketSocialCaptionSettings.MAP_LOCATION_CAPTION);
        EditText mapUrl = dialog.input(LocketStrings.t("locket.social_caption_map_url"),
                LocketSocialCaptionSettings.MAP_URL);
        EditText latitude = dialog.input(LocketStrings.t("locket.latitude_90_90"),
                LocketSocialCaptionSettings.MAP_LATITUDE);
        EditText longitude = dialog.input(LocketStrings.t("locket.longitude_180_180"),
                LocketSocialCaptionSettings.MAP_LONGITUDE);
        EditText mapLabel = dialog.input(LocketStrings.t("locket.social_caption_map_label"),
                LocketSocialCaptionSettings.MAP_LABEL);
        Switch instagramEnabled = dialog.toggle(LocketStrings.t("locket.social_caption_enable_instagram"),
                LocketSocialCaptionSettings.INSTAGRAM_CAPTION);
        EditText instagram = dialog.input(LocketStrings.t("locket.social_caption_instagram_username"),
                LocketSocialCaptionSettings.INSTAGRAM_USERNAME);
        EditText instagramId = dialog.input(LocketStrings.t("locket.social_caption_instagram_optional_id"),
                LocketSocialCaptionSettings.INSTAGRAM_ID);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(dialog.rows);
        AlertDialog alert = new AlertDialog.Builder(activity)
                .setTitle(LocketStrings.t("locket.local_social_captions_title"))
                .setMessage(LocketStrings.t("locket.social_caption_editor_description"))
                .setView(scroll)
                .setPositiveButton(LocketStrings.t("locket.save"), null)
                .setNegativeButton(LocketStrings.t("locket.cancel"), null)
                .create();
        alert.setOnShowListener(ignored -> alert.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            boolean mapInvalid = mapEnabled.isChecked() && MapLocationCaption.create(new MapLocationCaption.Spec(
                    mapUrl.getText().toString(), latitude.getText().toString(),
                    longitude.getText().toString(), mapLabel.getText().toString())) == null;
            boolean instagramInvalid = instagramEnabled.isChecked() && InstagramCaption.create(
                    new InstagramCaption.Spec(instagram.getText().toString(),
                            instagramId.getText().toString())) == null;
            if (mapInvalid) {
                mapUrl.setError(LocketStrings.t("locket.social_caption_map_invalid"));
                return;
            }
            if (instagramInvalid) {
                instagram.setError(LocketStrings.t("locket.social_caption_instagram_invalid"));
                return;
            }
            LocketSocialCaptionSettings.MAP_LOCATION_CAPTION.set(activity, mapEnabled.isChecked());
            LocketSocialCaptionSettings.MAP_URL.set(activity, mapUrl.getText().toString());
            LocketSocialCaptionSettings.MAP_LATITUDE.set(activity, latitude.getText().toString());
            LocketSocialCaptionSettings.MAP_LONGITUDE.set(activity, longitude.getText().toString());
            LocketSocialCaptionSettings.MAP_LABEL.set(activity, mapLabel.getText().toString());
            LocketSocialCaptionSettings.INSTAGRAM_CAPTION.set(activity, instagramEnabled.isChecked());
            LocketSocialCaptionSettings.INSTAGRAM_USERNAME.set(activity, instagram.getText().toString());
            LocketSocialCaptionSettings.INSTAGRAM_ID.set(activity, instagramId.getText().toString());
            LocketSocialCaptions.onSettingsChanged();
            alert.dismiss();
        }));
        alert.show();
    }

    private Switch toggle(String title, FeatureBoolSetting setting) {
        Switch toggle = new Switch(activity);
        toggle.setText(title);
        toggle.setChecked(setting.get());
        if (!setting.isApplied()) {
            toggle.setVisibility(android.view.View.GONE);
        }
        rows.addView(toggle);
        return toggle;
    }

    private EditText input(String hint, FeatureStringSetting setting) {
        EditText field = new EditText(activity);
        field.setHint(hint);
        field.setText(setting.get());
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        if (!setting.isApplied()) field.setVisibility(android.view.View.GONE);
        rows.addView(field);
        return field;
    }
}
