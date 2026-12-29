package me.toidicakhia.extension.locket.reactions;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import me.toidicakhia.extension.locket.LocketStrings;

/**
 * Small self-contained dark editor. It deliberately has no free-form identity fields.
 * Rules can only target the exact active moment supplied by ScopedReactionBridge.observeMoment.
 */
public final class ScopedReactionEditorDialog extends Dialog {
    private static final int WHITE = Color.rgb(248, 248, 248);
    private static final int SECONDARY = Color.rgb(172, 174, 184);
    private static final int GOLD = Color.rgb(255, 183, 3);
    private static final int RED = Color.rgb(255, 110, 110);
    private static ScopedReactionEditorDialog visible;

    public static void show(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        if (visible != null && visible.isShowing()) {
            visible.dismiss();
        }
        ScopedReactionEditorDialog dialog = new ScopedReactionEditorDialog(activity);
        visible = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (visible == dialog) visible = null;
        });
        dialog.show();
    }

    private final Activity activity;
    private LinearLayout content;

    private ScopedReactionEditorDialog(Activity activity) {
        super(activity);
        this.activity = activity;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
    }

    private int dp(int value) {
        return Math.round(value * getContext().getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onStart() {
        super.onStart();
        Window window = getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new GradientDrawable());
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        rebuild();
    }

    private TextView label(int sizeSp, int color) {
        TextView text = new TextView(activity);
        text.setTextColor(color);
        text.setTextSize(sizeSp);
        text.setLineSpacing(0f, 1.15f);
        return text;
    }

    private TextView padded(TextView view) {
        view.setPadding(dp(16), dp(8), dp(16), dp(8));
        return view;
    }

    private Button outline(String title) {
        Button button = new Button(activity);
        button.setAllCaps(false);
        button.setTextColor(WHITE);
        button.setTextSize(14);
        button.setText(title);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(12), dp(5), dp(12), dp(5));
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.rgb(44, 46, 55));
        background.setCornerRadius(dp(9));
        button.setBackground(background);
        return button;
    }

    private void addOutlineRow(String title, View control) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(3), dp(16), dp(3));
        row.addView(titleView(title), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(control);
        content.addView(row);
    }

    private TextView titleView(String title) {
        TextView view = label(15, WHITE);
        view.setText(title);
        return view;
    }

    private void rebuild() {
        if (content == null) {
            content = new LinearLayout(activity);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setBackgroundColor(Color.rgb(27, 28, 34));
            ScrollView scroll = new ScrollView(activity);
            scroll.addView(content);
            setContentView(scroll);
        } else {
            content.removeAllViews();
        }

        TextView title = padded(label(22, WHITE));
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setText(LocketStrings.t("locket.local_reactions_title"));
        content.addView(title);
        TextView explanation = padded(label(13, SECONDARY));
        explanation.setText(LocketStrings.t("locket.local_reactions_priority"));
        content.addView(explanation);

        ScopedReactionStore store = ScopedReactionBridge.rules(activity);
        ScopedReactionSelection rules = store.get();
        Switch enabled = new Switch(activity);
        enabled.setTextColor(WHITE);
        enabled.setText(LocketStrings.t("locket.local_reactions_enabled"));
        enabled.setTextSize(15);
        enabled.setChecked(rules.isEnabled());
        enabled.setPadding(dp(16), dp(5), dp(16), dp(5));
        enabled.setOnCheckedChangeListener((button, checked) -> {
            store.update(old -> old.edit().setEnabled(checked).build());
            rebuild();
        });
        content.addView(enabled);

        ScopedReactionTarget target = ScopedReactionBridge.getCurrentMoment();
        TextView targetLabel = padded(label(12, GOLD));
        targetLabel.setTypeface(Typeface.MONOSPACE);
        if (target == null) {
            targetLabel.setText(LocketStrings.t("locket.local_reactions_target_unavailable"));
        } else {
            String author = safeName(target);
            if (target.isOwn) author = LocketStrings.t("locket.local_reactions_own_author", author);
            targetLabel.setText(LocketStrings.t("locket.local_reactions_target_ids",
                    author, target.uid, target.authorUid));
        }
        content.addView(targetLabel);

        ScopedReactionDecision decision = ScopedReactionDecision.of(rules, target, "");
        TextView preview = padded(label(14, WHITE));
        preview.setTextSize(16);
        preview.setText(LocketStrings.t("locket.local_reactions_preview",
                display(decision.reaction), sourceLabel(decision.source)));
        content.addView(preview);

        Button global = outline(display(rules.getGlobalReaction()));
        global.setEnabled(rules.isEnabled());
        global.setOnClickListener(v -> pick(rules.getGlobalReaction(), value ->
                store.update(old -> old.edit().setGlobalReaction(value).build())));
        addOutlineRow(LocketStrings.t("locket.default_reaction"), global);
        TextView globalNote = padded(label(11, SECONDARY));
        globalNote.setText(LocketStrings.t("locket.local_reactions_default_note"));
        content.addView(globalNote);

        boolean canEditTarget = rules.isEnabled() && target != null && !target.isOwn;
        String friendRule = target == null ? null : rules.getFriendReaction(target.authorUid);
        Button friend = outline(friendRule == null ? LocketStrings.t("locket.add") : display(friendRule));
        friend.setEnabled(canEditTarget);
        if (canEditTarget) {
            friend.setOnClickListener(v -> pick(friendRule, value ->
                    store.update(old -> old.edit().setFriendReaction(target.authorUid, value).build())));
        }
        addOutlineRow(target == null ? LocketStrings.t("locket.local_reactions_friend_unavailable")
                : LocketStrings.t("locket.local_reactions_friend_name", safeName(target)), friend);

        String momentRule = target == null ? null : rules.getMomentReaction(target);
        Button moment = outline(momentRule == null ? LocketStrings.t("locket.add") : display(momentRule));
        moment.setEnabled(canEditTarget);
        if (canEditTarget) {
            moment.setOnClickListener(v -> pick(momentRule, value ->
                    store.update(old -> old.edit().setMomentReaction(target, value).build())));
        }
        addOutlineRow(LocketStrings.t("locket.local_reactions_moment"), moment);
        TextView idsNote = padded(label(11, SECONDARY));
        idsNote.setText(LocketStrings.t("locket.local_reactions_ids_note"));
        content.addView(idsNote);

        Button reset = outline(LocketStrings.t("locket.local_reactions_reset"));
        reset.setTextColor(RED);
        reset.setOnClickListener(v -> {
            ScopedReactionBridge.reset(activity);
            rebuild();
        });
        addOutlineRow(LocketStrings.t("locket.local_reactions_reset_note"), reset);

        Button close = outline(LocketStrings.t("locket.done"));
        close.setOnClickListener(v -> dismiss());
        addOutlineRow(LocketStrings.t("locket.local_reactions_save_note"), close);
    }

    private String sourceLabel(ScopedReactionDecision.Source source) {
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
        ScopedReactionPalette.show(this, current, value -> {
            update.chosen(value);
            rebuild();
        });
    }
}
