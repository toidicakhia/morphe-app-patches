/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.extension.locket.chat;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import kotlin.jvm.functions.Function1;
import me.toidicakhia.extension.locket.LocketSettings;
import me.toidicakhia.extension.locket.LocketStrings;
import me.toidicakhia.extension.locket.debug.LocketLogger;
import me.toidicakhia.extension.locket.friends.LocketFriendInfo;
import me.toidicakhia.extension.locket.ui.LocketIcons;
import me.toidicakhia.extension.locket.ui.LocketModal;
import me.toidicakhia.extension.locket.ui.LocketUiKit;
import me.toidicakhia.extension.shared.reflect.Reflect;
import me.toidicakhia.extension.shared.reflect.ReflectMethod;
import me.toidicakhia.extension.shared.reflect.ReflectProxy;

/**
 * Adds a search button to direct and group conversation screens. The search dialog looks
 * through the messages already loaded for the open conversation and can page older history
 * from Locket on demand while staying open.
 */
@SuppressWarnings("unused")
public final class LocketChatSearch {
    private static final String TAG = "LocketChatSearch";
    private static final int MAX_ROWS = 60;
    private static final long POLL_MS = 150;
    private static final long PAGE_TIMEOUT_MS = 15_000;

    private LocketChatSearch() {}

    /** Installs the action with the conversation composable's DisposableEffect lifecycle. */
    public static void bind(Object vm, Object composer) {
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
                    LocketLogger.w(TAG, "Could not show chat search action", error);
                }
                return onDispose;
            }, composer);
        } catch (Throwable error) {
            LocketLogger.w(TAG, "Could not bind chat search action", error);
        }
    }

    /** Returns matching messages, newest first, capped at limit. Case-insensitive. */
    static List<LocketChatTranscript.Message> findMatches(
            List<LocketChatTranscript.Message> messages, String query, int limit) {
        if (messages == null || query == null || limit <= 0) return Collections.emptyList();
        String needle = query.trim().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) return Collections.emptyList();
        List<LocketChatTranscript.Message> matches = new ArrayList<>();
        for (int index = messages.size() - 1; index >= 0 && matches.size() < limit; index--) {
            LocketChatTranscript.Message message = messages.get(index);
            if (message == null) continue;
            if (contains(message.text(), needle) || contains(message.caption(), needle)) {
                matches.add(message);
            }
        }
        return matches;
    }

    static String displayText(LocketChatTranscript.Message message) {
        if (message == null) return "";
        String text = message.text() == null ? "" : message.text().trim();
        if (!text.isEmpty()) return text;
        String caption = message.caption() == null ? "" : message.caption().trim();
        if (!caption.isEmpty()) return caption;
        String kind = message.kind();
        if ("moment".equals(kind) || "removed moment".equals(kind)) {
            return LocketStrings.t("locket.chat_search_moment");
        }
        if ("system".equals(kind)) return LocketStrings.t("locket.chat_search_system");
        return "";
    }

    private static boolean contains(String value, String lowerNeedle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerNeedle);
    }

    private static final class Action {
        private final Activity activity;
        private final Object vm;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Runnable poll = this::pollOlder;
        private final DateTimeFormatter timeFormat =
                DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.getDefault())
                        .withZone(ZoneId.systemDefault());
        private ImageButton button;
        private LocketModal modal;
        private EditText input;
        private TextView status;
        private LinearLayout resultsBox;
        private TextView loadOlderButton;
        private LocketChatExportSource source;
        private List<LocketChatTranscript.Message> messages = Collections.emptyList();
        private boolean canLoadMore;
        private boolean loadingOlder;
        private boolean searchOpen;
        private long pollDeadline;

        Action(Activity activity, Object vm) {
            this.activity = activity;
            this.vm = vm;
        }

        void attach() {
            if (!LocketSettings.SEARCH_CHAT.isActive() || !LocketUiKit.isActivityAlive(activity)) return;
            View content = activity.findViewById(android.R.id.content);
            if (!(content instanceof FrameLayout)) return;

            button = new ImageButton(activity);
            String label = LocketStrings.t("locket.chat_search");
            button.setContentDescription(label);
            button.setTooltipText(label);
            button.setImageDrawable(LocketIcons.create("ic_search",
                    activity.getResources().getDisplayMetrics().density, 0xD6FFFFFF));
            int size = LocketUiKit.dp(activity, 36);
            int padding = LocketUiKit.dp(activity, 8);
            button.setPadding(padding, padding, padding, padding);
            button.setBackground(LocketUiKit.roundedRect(0x1FFFFFFF, size / 2,
                    Math.max(1, LocketUiKit.dp(activity, 1)), 0x2EFFFFFF));
            button.setElevation(LocketUiKit.dp(activity, 8));
            button.setOnClickListener(view -> openSearch());

            // Sits under the chat export button slot so both actions stay reachable.
            int baseTop = LocketUiKit.dp(activity, 10 + 36 + 8);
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
            closeSearch();
            if (button != null && button.getParent() instanceof ViewGroup) {
                ((ViewGroup) button.getParent()).removeView(button);
            }
            button = null;
        }

        private void openSearch() {
            if (!LocketSettings.SEARCH_CHAT.isActive()) return;
            if (!LocketUiKit.isActivityAlive(activity)) return;
            closeSearch();
            try {
                source = new LocketChatExportSource(vm, "d87".equals(vm.getClass().getName()));
                LocketChatExportSource.Page page = source.read();
                loadPage(page);
            } catch (Throwable error) {
                LocketLogger.w(TAG, "Could not read conversation for search", error);
                toastKey("locket.chat_search_failed");
                return;
            }

            modal = new LocketModal(activity, LocketStrings.t("locket.chat_search"), null);
            input = createInput(activity);
            modal.body().addView(input);

            status = new TextView(activity);
            status.setTextColor(LocketUiKit.COLOR_TEXT_SECONDARY);
            status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            status.setPaddingRelative(0, LocketUiKit.dp(activity, 8), 0, LocketUiKit.dp(activity, 4));
            modal.body().addView(status);

            resultsBox = new LinearLayout(activity);
            resultsBox.setOrientation(LinearLayout.VERTICAL);
            modal.body().addView(resultsBox);

            loadOlderButton = modal.addButton("locket.chat_search_load_older",
                    LocketUiKit.BUTTON_OUTLINED, this::loadOlder);
            modal.addButton("locket.close", LocketUiKit.BUTTON_TEXT_SECONDARY, () -> {
                if (modal != null) modal.dialog().dismiss();
            });

            input.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {}

                @Override
                public void afterTextChanged(Editable s) {
                    refreshResults();
                }
            });

            searchOpen = true;
            refreshResults();
            modal.show();
            if (modal.dialog().getWindow() != null) {
                modal.dialog().getWindow().setSoftInputMode(
                        WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
            }
            input.requestFocus();
            modal.dialog().setOnDismissListener(dialog -> searchOpen = false);
        }

        private void closeSearch() {
            handler.removeCallbacks(poll);
            loadingOlder = false;
            searchOpen = false;
            if (modal != null) {
                modal.dialog().dismiss();
                modal = null;
            }
            input = null;
            status = null;
            resultsBox = null;
            loadOlderButton = null;
            source = null;
            messages = Collections.emptyList();
            canLoadMore = false;
        }

        private void loadPage(LocketChatExportSource.Page page) throws ReflectiveOperationException {
            LocketChatExportSource.Snapshot snapshot = source.snapshot(page);
            messages = snapshot.transcript().messages;
            canLoadMore = page.canLoadMore();
        }

        private void loadOlder() {
            if (source == null || loadingOlder || !canLoadMore) return;
            loadingOlder = true;
            pollDeadline = SystemClock.elapsedRealtime() + PAGE_TIMEOUT_MS;
            if (status != null) status.setText(LocketStrings.t("locket.chat_search_loading"));
            if (loadOlderButton != null) loadOlderButton.setEnabled(false);
            source.loadOlder();
            handler.postDelayed(poll, POLL_MS);
        }

        private void pollOlder() {
            if (!searchOpen || source == null) return;
            try {
                LocketChatExportSource.Page page = source.read();
                if (!page.loading()) {
                    loadingOlder = false;
                    loadPage(page);
                    refreshResults();
                    return;
                }
                if (SystemClock.elapsedRealtime() >= pollDeadline) {
                    loadingOlder = false;
                    refreshResults();
                    return;
                }
                handler.postDelayed(poll, POLL_MS);
            } catch (Throwable error) {
                LocketLogger.w(TAG, "Could not load older messages for search", error);
                loadingOlder = false;
                refreshResults();
            }
        }

        private void refreshResults() {
            if (resultsBox == null || status == null || input == null) return;
            resultsBox.removeAllViews();
            if (loadOlderButton != null) {
                loadOlderButton.setVisibility(!loadingOlder && canLoadMore ? View.VISIBLE : View.GONE);
                loadOlderButton.setEnabled(!loadingOlder);
            }
            if (loadingOlder) {
                status.setText(LocketStrings.t("locket.chat_search_loading"));
                return;
            }
            String query = input.getText().toString();
            if (query.trim().isEmpty()) {
                status.setText(LocketStrings.t("locket.chat_search_ready"));
                return;
            }
            List<LocketChatTranscript.Message> matches = findMatches(messages, query, MAX_ROWS);
            if (matches.isEmpty()) {
                status.setText(LocketStrings.t("locket.chat_search_no_results"));
                return;
            }
            status.setText(LocketStrings.t("locket.chat_search_results", matches.size()));
            boolean group = "d87".equals(vm.getClass().getName());
            for (LocketChatTranscript.Message message : matches) {
                resultsBox.addView(createRow(message, group));
            }
        }

        private TextView createRow(LocketChatTranscript.Message message, boolean group) {
            TextView row = new TextView(activity);
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            row.setTextColor(LocketUiKit.COLOR_TEXT_PRIMARY);
            row.setPaddingRelative(LocketUiKit.dp(activity, 10), LocketUiKit.dp(activity, 8),
                    LocketUiKit.dp(activity, 10), LocketUiKit.dp(activity, 8));
            row.setBackground(LocketUiKit.rippleBackground(null, LocketUiKit.dp(activity, 8),
                    LocketUiKit.COLOR_RIPPLE));
            StringBuilder text = new StringBuilder();
            text.append(timeFormat.format(message.sentAt())).append("  ");
            if (group && message.senderId() != null) {
                LocketFriendInfo.UserRecord user = LocketFriendInfo.findByUid(message.senderId());
                if (user != null && !user.username.isEmpty()) {
                    text.append("@").append(user.username).append(" · ");
                }
            }
            String body = displayText(message);
            text.append(body.isEmpty() ? LocketStrings.t("locket.chat_search_moment") : body);
            row.setText(text.toString());
            row.setOnClickListener(view -> copyText(body));
            return row;
        }

        private void copyText(String body) {
            if (body == null || body.isEmpty()) return;
            try {
                ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                if (clipboard == null) return;
                clipboard.setPrimaryClip(ClipData.newPlainText("message", body));
                toastKey("locket.chat_search_copied");
            } catch (Throwable ignored) {
            }
        }

        private void toastKey(String key) {
            try {
                Toast.makeText(activity, LocketStrings.t(key), Toast.LENGTH_SHORT).show();
            } catch (Throwable ignored) {
            }
        }
    }

    private static EditText createInput(Context context) {
        EditText input = new EditText(context);
        input.setHint(LocketStrings.t("locket.chat_search_hint"));
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setTextColor(LocketUiKit.COLOR_TEXT_PRIMARY);
        input.setHintTextColor(LocketUiKit.COLOR_TEXT_SECONDARY);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        input.setMinimumHeight(LocketUiKit.dp(context, LocketUiKit.TOUCH_TARGET_DP));
        int radius = LocketUiKit.dp(context, 12);
        input.setBackground(LocketUiKit.roundedRect(LocketUiKit.COLOR_CARD_ELEVATED, radius,
                LocketUiKit.dp(context, 1), LocketUiKit.COLOR_STROKE));
        input.setPaddingRelative(LocketUiKit.dp(context, 14), LocketUiKit.dp(context, 12),
                LocketUiKit.dp(context, 14), LocketUiKit.dp(context, 12));
        return input;
    }
}
