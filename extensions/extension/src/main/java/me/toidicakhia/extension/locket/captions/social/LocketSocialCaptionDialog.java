package me.toidicakhia.extension.locket.captions.social;

import android.app.Activity;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.settings.FeatureBoolSetting;
import me.toidicakhia.extension.locket.settings.FeatureStringSetting;
import me.toidicakhia.extension.locket.ui.LocketModal;
import me.toidicakhia.extension.locket.ui.LocketToggleView;
import me.toidicakhia.extension.locket.ui.LocketUiKit;

/** Local input fields only: no Instagram account linking or Map geocoding is claimed. */
final class LocketSocialCaptionDialog {
    private final Activity activity;
    private final LocketModal modal;

    private LocketSocialCaptionDialog(Activity activity) {
        this.activity = activity;
        modal = new LocketModal(activity, "locket.local_social_captions_title",
                "locket.social_caption_editor_description");
    }

    static void show(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        LocketSocialCaptionDialog dialog = new LocketSocialCaptionDialog(activity);
        LocketToggleView mapEnabled = dialog.toggle("locket.social_caption_enable_map",
                LocketSocialCaptionSettings.MAP_LOCATION_CAPTION);
        EditText mapUrl = dialog.input(LocketStrings.t("locket.social_caption_map_url"),
                LocketSocialCaptionSettings.MAP_URL);
        EditText latitude = dialog.input(LocketStrings.t("locket.latitude_90_90"),
                LocketSocialCaptionSettings.MAP_LATITUDE);
        EditText longitude = dialog.input(LocketStrings.t("locket.longitude_180_180"),
                LocketSocialCaptionSettings.MAP_LONGITUDE);
        EditText mapLabel = dialog.input(LocketStrings.t("locket.social_caption_map_label"),
                LocketSocialCaptionSettings.MAP_LABEL);
        LocketToggleView instagramEnabled = dialog.toggle("locket.social_caption_enable_instagram",
                LocketSocialCaptionSettings.INSTAGRAM_CAPTION);
        EditText instagram = dialog.input(LocketStrings.t("locket.social_caption_instagram_username"),
                LocketSocialCaptionSettings.INSTAGRAM_USERNAME);
        EditText instagramId = dialog.input(LocketStrings.t("locket.social_caption_instagram_optional_id"),
                LocketSocialCaptionSettings.INSTAGRAM_ID);
        dialog.modal.addButton("locket.save", LocketUiKit.BUTTON_PRIMARY, () -> {
            boolean mapInvalid = mapEnabled.isChecked() && MapLocationCaption.create(new MapLocationCaption.Spec(
                    mapUrl.getText().toString(), latitude.getText().toString(),
                    longitude.getText().toString(), mapLabel.getText().toString())) == null;
            boolean instagramInvalid = instagramEnabled.isChecked() && InstagramCaption.create(
                    new InstagramCaption.Spec(instagram.getText().toString(),
                            instagramId.getText().toString())) == null;
            if (mapInvalid) {
                showError(mapUrl, "locket.social_caption_map_invalid");
                return;
            }
            if (instagramInvalid) {
                showError(instagram, "locket.social_caption_instagram_invalid");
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
            dialog.modal.dialog().dismiss();
        });
        dialog.modal.addAction("locket.cancel", LocketUiKit.BUTTON_TEXT_SECONDARY, null);
        dialog.modal.show();
    }

    private static void showError(EditText field, String message) {
        field.requestFocus();
        field.setError(LocketStrings.t(message));
    }

    private LocketToggleView toggle(String title, FeatureBoolSetting setting) {
        LocketToggleView toggle = new LocketToggleView(activity, setting.get());
        if (setting.isApplied()) modal.addToggle(title, toggle);
        return toggle;
    }

    private EditText input(String hint, FeatureStringSetting setting) {
        EditText field = LocketUiKit.createTextField(activity, null, setting.get(),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setSingleLine(true);
        if (!setting.isApplied()) return field;

        TextView label = LocketUiKit.createModalSubtitle(activity, hint);
        label.setPaddingRelative(0, LocketUiKit.dp(activity, 8), 0, LocketUiKit.dp(activity, 4));
        field.setId(View.generateViewId());
        label.setLabelFor(field.getId());
        LinearLayout rows = modal.body();
        rows.addView(label);
        rows.addView(field);
        return field;
    }
}
