package me.toidicakhia.extension.locket.reactions;

import android.app.Activity;
import android.app.Dialog;
import android.widget.LinearLayout;
import android.widget.TextView;
import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.ui.LocketModal;
import me.toidicakhia.extension.locket.ui.LocketToggleView;
import me.toidicakhia.extension.locket.ui.LocketUiKit;

/** Rules can only target the active moment supplied by ScopedReactionBridge.observeMoment. */
public final class ScopedReactionEditorDialog {
    private static Dialog visible;

    public static void show(Activity activity) {
        if (!LocketUiKit.isActivityAlive(activity)) return;
        if (visible != null) visible.dismiss();
        ScopedReactionEditorDialog editor = new ScopedReactionEditorDialog(activity);
        Dialog dialog = editor.modal.dialog();
        dialog.setOnDismissListener(ignored -> {
            if (visible == dialog) visible = null;
        });
        if (editor.modal.show()) visible = dialog;
    }

    private final Activity activity;
    private final LocketModal modal;
    private final ScopedReactionStore store;
    private final LocketToggleView enabled;
    private final LinearLayout rulesBody;

    private ScopedReactionEditorDialog(Activity activity) {
        this.activity = activity;
        modal = new LocketModal(activity, "locket.local_reactions_title", "locket.local_reactions_priority");
        store = ScopedReactionBridge.rules(activity);
        enabled = new LocketToggleView(activity, store.get().isEnabled());
        enabled.setOnToggleListener(checked -> {
            store.update(old -> old.edit().setEnabled(checked).build());
            rebuild();
        });
        modal.addToggle("locket.local_reactions_enabled", enabled);

        rulesBody = new LinearLayout(activity);
        rulesBody.setOrientation(LinearLayout.VERTICAL);
        modal.body().addView(rulesBody);
        modal.addAction("locket.done", LocketUiKit.BUTTON_PRIMARY, null);
        rebuild();
    }

    private void rebuild() {
        rulesBody.removeAllViews();
        ScopedReactionSelection rules = store.get();
        enabled.setChecked(rules.isEnabled(), false);
        ScopedReactionTarget target = ScopedReactionBridge.getCurrentMoment();
        if (target == null) {
            addNote("locket.local_reactions_target_unavailable");
        } else {
            String author = safeName(target);
            if (target.isOwn) author = LocketStrings.t("locket.local_reactions_own_author", author);
            addNote(LocketStrings.t("locket.local_reactions_target_ids", author, target.uid, target.authorUid));
        }

        ScopedReactionDecision decision = ScopedReactionDecision.of(rules, target, "");
        addNote(LocketStrings.t("locket.local_reactions_preview", display(decision.reaction), sourceLabel(decision.source)))
                .setTextColor(LocketUiKit.COLOR_ACCENT);

        String global = rules.getGlobalReaction();
        addRule("locket.default_reaction", display(global), rules.isEnabled(), () -> pick(global, value ->
                store.update(old -> old.edit().setGlobalReaction(value).build())));
        addNote("locket.local_reactions_default_note");

        boolean canEditTarget = rules.isEnabled() && target != null && !target.isOwn;
        String friendRule = target == null ? null : rules.getFriendReaction(target.authorUid);
        addRule(target == null ? "locket.local_reactions_friend_unavailable"
                        : LocketStrings.t("locket.local_reactions_friend_name", safeName(target)),
                friendRule == null ? "locket.add" : display(friendRule), canEditTarget, () -> pick(friendRule, value ->
                        store.update(old -> old.edit().setFriendReaction(target.authorUid, value).build())));

        String momentRule = target == null ? null : rules.getMomentReaction(target);
        addRule("locket.local_reactions_moment", momentRule == null ? "locket.add" : display(momentRule),
                canEditTarget, () -> pick(momentRule, value ->
                        store.update(old -> old.edit().setMomentReaction(target, value).build())));
        addNote("locket.local_reactions_ids_note");

        addNote("locket.local_reactions_reset_note");
        addButton("locket.local_reactions_reset", LocketUiKit.BUTTON_DANGER, () -> {
            ScopedReactionBridge.reset(activity);
            rebuild();
        });
        addNote("locket.local_reactions_save_note");
    }

    private TextView addNote(String label) {
        TextView note = LocketUiKit.createModalSubtitle(activity, label);
        note.setPaddingRelative(0, LocketUiKit.dp(activity, 8), 0, LocketUiKit.dp(activity, 4));
        rulesBody.addView(note);
        return note;
    }

    private void addRule(String title, String value, boolean enabled, Runnable action) {
        String label = LocketStrings.t(title);
        addNote(label).setTextColor(LocketUiKit.COLOR_TEXT_PRIMARY);
        TextView button = addButton(value, LocketUiKit.BUTTON_OUTLINED, action);
        button.setContentDescription(label + ": " + button.getText());
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.5f);
    }

    private TextView addButton(String label, int variant, Runnable action) {
        TextView button = LocketUiKit.buildModalButton(activity, label, variant, action);
        button.setSingleLine(false);
        rulesBody.addView(button);
        return button;
    }

    private static String sourceLabel(ScopedReactionDecision.Source source) {
        switch (source) {
            case MOMENT: return LocketStrings.t("locket.local_reactions_moment");
            case FRIEND: return LocketStrings.t("locket.local_reactions_friend");
            case GLOBAL: return LocketStrings.t("locket.default_reaction");
            case DISABLED: return LocketStrings.t("locket.local_reactions_disabled");
            case OWN_MOMENT: return LocketStrings.t("locket.local_reactions_own_moment");
            default: return LocketStrings.t("locket.local_reactions_stock_choice");
        }
    }

    private static String safeName(ScopedReactionTarget target) {
        return target.senderName.isEmpty()
                ? LocketStrings.t("locket.local_reactions_captured_author") : target.senderName;
    }

    private static String display(String reaction) {
        return reaction.isEmpty() ? LocketStrings.t("locket.local_reactions_stock_choice") : reaction;
    }

    /** All picker actions are persisted as rules, never treated as a react/send action. */
    private void pick(String current, ScopedReactionPalette.Callback update) {
        ScopedReactionPalette.show(activity, current, value -> {
            update.chosen(value);
            rebuild();
        });
    }
}
