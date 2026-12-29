package me.toidicakhia.extension.locket.reactions;

import android.app.Activity;
import me.toidicakhia.extension.locket.ui.LocketModal;
import me.toidicakhia.extension.locket.ui.LocketUiKit;

/** Fixed reaction choices. Empty means "leave the explicit stock tap unchanged". */
final class ScopedReactionPalette {
    static final String[] REACTIONS = {"❤️", "😂", "😮", "😢", "😡", "👍"};

    interface Callback {
        void chosen(String reaction);
    }

    private ScopedReactionPalette() {}

    /** Names are display-only; empty, overlong and control-containing persisted values are invalid. */
    static boolean isValidOption(String reaction) {
        if (reaction == null || reaction.isEmpty() || reaction.length() > 64) {
            return false;
        }
        for (int i = 0; i < reaction.length(); i++) {
            if (Character.isISOControl(reaction.charAt(i))) {
                return false;
            }
        }
        return !reaction.trim().isEmpty();
    }

    static void show(Activity activity, String current, Callback callback) {
        LocketModal modal = new LocketModal(activity, "locket.local_reactions_choose", null);
        modal.addChoice("locket.local_reactions_keep_tap", "".equals(current), () -> callback.chosen(""));
        for (String reaction : REACTIONS) {
            modal.addChoice(reaction, reaction.equals(current), () -> callback.chosen(reaction));
        }
        modal.addAction("locket.cancel", LocketUiKit.BUTTON_TEXT_SECONDARY, null);
        modal.show();
    }
}
