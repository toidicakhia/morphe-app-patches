package me.toidicakhia.extension.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Unified Global In-App Support & Feedback Center for Locket Patches across all patched applications.
 *
 * <p>Provides:
 * <ul>
 *   <li>Direct GitHub Issues reporting, Feature Requests, and Issue Search (zero embedded tokens).</li>
 *   <li>Direct Developer Email ({@link UiSupportConfig#DEVELOPER_EMAIL}) via {@code mailto:}
 *       with safe clipboard fallback and zero silent background sending.</li>
 *   <li>Truthful Telegram channel status (explicitly unconfigured when no official channel exists).</li>
 *   <li>Interactive, fully editable, privacy-redacted diagnostic report preview with explicit
 *       opt-in toggles and public GitHub visibility warning.</li>
 *   <li>100% localized across all 200+ distinct supported languages with full RTL layout & icon mirroring.</li>
 * </ul>
 */
public final class UiSupportCenterDialog {
    private UiSupportCenterDialog() { }

    /** Optional per-app provider returning non-sensitive active patch flags & last error excerpt. */
    public interface SupportDiagnosticsProvider {
        String getNonSensitiveFlagsSummary();
        String getLastErrorExcerpt();
    }

    private static final Map<String, SupportDiagnosticsProvider> PROVIDERS = new ConcurrentHashMap<>();

    /** Registers an optional app-specific non-sensitive diagnostic provider (keyed by appName or package). */
    public static void registerDiagnosticsProvider(String key, SupportDiagnosticsProvider provider) {
        if (key == null || key.trim().isEmpty()) return;
        if (provider == null) {
            PROVIDERS.remove(key.trim());
        } else {
            PROVIDERS.put(key.trim(), provider);
        }
    }

    private static SupportDiagnosticsProvider findProvider(Activity activity, UiTokens.BrandSpec brand) {
        if (brand != null && brand.appName != null) {
            SupportDiagnosticsProvider p = PROVIDERS.get(brand.appName.trim());
            if (p != null) return p;
        }
        if (activity != null) {
            try {
                SupportDiagnosticsProvider p = PROVIDERS.get(activity.getPackageName());
                if (p != null) return p;
            } catch (Throwable ignored) { }
        }
        return null;
    }

    private static final int[] CATEGORY_KEYS = new int[] {
        UiGlobalStrings.K_CAT_CRASH,
        UiGlobalStrings.K_CAT_STARTUP,
        UiGlobalStrings.K_CAT_LOGIN,
        UiGlobalStrings.K_CAT_BROKEN_FEATURE,
        UiGlobalStrings.K_CAT_PATCH_CONFLICT,
        UiGlobalStrings.K_CAT_PERFORMANCE,
        UiGlobalStrings.K_CAT_SETTINGS,
        UiGlobalStrings.K_CAT_TRANSLATION,
        UiGlobalStrings.K_CAT_COMPAT,
        UiGlobalStrings.K_CAT_UI_MOTION,
        UiGlobalStrings.K_CAT_INSTALL,
        UiGlobalStrings.K_CAT_UPDATE,
        UiGlobalStrings.K_CAT_OTHER
    };

    public static Dialog show(Activity activity, UiTokens.BrandSpec brand,
            int activeCount, int appliedCount, String languageMode) {
        return show(activity, brand, activeCount, appliedCount, languageMode, null, null);
    }

    public static Dialog show(Activity activity, UiTokens.BrandSpec brand,
            int activeCount, int appliedCount, String languageMode,
            String nonSensitiveFlagsSummary, String appCrashExcerpt) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return null;

        final String uiLang = UiI18n.resolveEffective(
            languageMode != null ? languageMode : UiConfig.getLanguageMode(activity));
        UiConfig cfg = UiConfig.load(activity);
        UiTokens.UiPalette p = UiTokens.resolve(activity, cfg, brand);

        String flags = nonSensitiveFlagsSummary;
        String crash = appCrashExcerpt;
        SupportDiagnosticsProvider provider = findProvider(activity, brand);
        if (provider != null) {
            try {
                if (flags == null || flags.isEmpty()) flags = provider.getNonSensitiveFlagsSummary();
            } catch (Throwable ignored) { }
            try {
                if (crash == null || crash.isEmpty()) crash = provider.getLastErrorExcerpt();
            } catch (Throwable ignored) { }
        }

        final UiDiagnosticReport.SupportContext supportCtx =
            UiDiagnosticReport.SupportContext.collect(activity, brand, activeCount, appliedCount, flags, crash);

        Dialog dialog = UiComponents.createFullscreenDialog(activity, p, cfg);
        FrameLayout host = new FrameLayout(activity);
        host.setBackground(UiGraphics.makeCanvasBackground(p));
        UiI18n.applyLayoutDirection(host, uiLang);
        dialog.setContentView(host);

        final int[] screenMode = { 0 }; // 0 = Main Hub, 1 = Bug Composer, 2 = Feature Composer, 3 = Error History
        final UiDiagnosticReport.ReportDraft draft = new UiDiagnosticReport.ReportDraft();
        draft.categoryLabel = UiI18n.s(uiLang, CATEGORY_KEYS[0]);
        final int[] selectedCatIdx = { 0 };
        final String[] manualPreviewOverride = { null };

        final Runnable[] render = new Runnable[1];
        render[0] = () -> {
            UiConfig liveCfg = UiConfig.load(activity);
            UiTokens.UiPalette liveP = UiTokens.resolve(activity, liveCfg, brand);
            host.setBackground(UiGraphics.makeCanvasBackground(liveP));
            Window dw = dialog.getWindow();
            if (dw != null) UiMotion.applyWindowChrome(dw, liveP, liveCfg);
            host.removeAllViews();
            View content;
            if (screenMode[0] == 0) {
                content = buildHubView(activity, liveP, uiLang, supportCtx, dialog,
                    () -> {
                        draft.isFeatureRequest = false;
                        draft.isTranslationIssue = (CATEGORY_KEYS[selectedCatIdx[0]] == UiGlobalStrings.K_CAT_TRANSLATION);
                        screenMode[0] = 1;
                        render[0].run();
                    },
                    () -> {
                        draft.isFeatureRequest = false;
                        draft.includeCrashExcerpt = true;
                        draft.categoryLabel = UiI18n.s(uiLang, UiGlobalStrings.K_CAT_CRASH);
                        screenMode[0] = 1;
                        render[0].run();
                    },
                    () -> {
                        draft.isFeatureRequest = true;
                        draft.isTranslationIssue = false;
                        screenMode[0] = 2;
                        render[0].run();
                    },
                    () -> {
                        screenMode[0] = 3;
                        render[0].run();
                    },
                    () -> render[0].run());
            } else if (screenMode[0] == 3) {
                content = buildErrorHistoryView(activity, liveP, uiLang, supportCtx, draft, dialog,
                    () -> {
                        screenMode[0] = 0;
                        render[0].run();
                    });
            } else {
                content = buildComposerView(activity, liveP, uiLang, supportCtx, draft, selectedCatIdx,
                    manualPreviewOverride, dialog,
                    () -> {
                        screenMode[0] = 0;
                        render[0].run();
                    });
            }
            host.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            String announcement = screenMode[0] == 0
                ? UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_TITLE)
                : (screenMode[0] == 3
                    ? UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_ERROR_HISTORY)
                    : UiI18n.s(uiLang, draft.isFeatureRequest
                        ? UiGlobalStrings.K_SUPPORT_REQUEST_FEATURE
                        : UiGlobalStrings.K_SUPPORT_REPORT_BUG));
            host.post(() -> {
                try {
                    host.announceForAccessibility(announcement);
                } catch (Throwable ignored) { }
            });
        };

        render[0].run();
        UiComponents.attachLiveSystemThemeObserver(activity, dialog, () -> {
            if (UiConfig.load(activity).isFollowSystem()) {
                render[0].run();
            }
        });
        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        return dialog;
    }

    private static View buildHubView(Activity activity, UiTokens.UiPalette p, String uiLang,
            UiDiagnosticReport.SupportContext ctx, Dialog dialog,
            Runnable onReportBug, Runnable onReportCrash, Runnable onRequestFeature,
            Runnable onOpenErrorHistory, Runnable onRefresh) {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        UiI18n.applyLayoutDirection(root, uiLang);
        UiMotion.applySafeSystemBarInsets(root, 16, 12, 12, 680);

        // Header
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPaddingRelative(0, UiMotion.dp(activity, 2), 0, UiMotion.dp(activity, 12));

        UiGraphics.IconMedallionView med = new UiGraphics.IconMedallionView(
            activity, UiGraphics.Icon.SUPPORT, p.accent, p);
        int mSz = UiMotion.dp(activity, 38);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(mSz, mSz);
        mlp.setMarginEnd(UiMotion.dp(activity, 10));
        header.addView(med, mlp);

        LinearLayout tCol = new LinearLayout(activity);
        tCol.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(activity);
        title.setText(UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_TITLE));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(p.textPrimary);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        tCol.addView(title);

        TextView sub = new TextView(activity);
        sub.setText(UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_SUBTITLE));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        sub.setTextColor(p.textSecondary);
        sub.setMaxLines(2);
        tCol.addView(sub);
        header.addView(tCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout closeBtn = UiComponents.makeIconButton(
            activity, p, UiGraphics.Icon.CLOSE, p.textPrimary,
            UiI18n.s(uiLang, UiGlobalStrings.K_CLOSE), v -> dialog.dismiss());
        header.addView(closeBtn);
        root.addView(header);

        ScrollView scroll = new ScrollView(activity);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, UiMotion.dp(activity, 4), 0, UiMotion.dp(activity, 20));

        // Context summary strip
        LinearLayout metaCard = new LinearLayout(activity);
        metaCard.setOrientation(LinearLayout.VERTICAL);
        int mPad = UiMotion.dp(activity, 12);
        metaCard.setPaddingRelative(mPad, mPad, mPad, mPad);
        metaCard.setBackground(UiGraphics.makeGlassCard(activity, p, false, false, p.accent));
        TextView metaTitle = new TextView(activity);
        metaTitle.setText("\u2066" + ctx.appName + " • v" + UiDiagnosticReport.stripLeadingV(ctx.bundleVersion) + "\u2069");
        metaTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        metaTitle.setTypeface(Typeface.DEFAULT_BOLD);
        metaTitle.setTextColor(p.textPrimary);
        metaTitle.setGravity(Gravity.START);
        metaTitle.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        metaCard.addView(metaTitle);

        TextView metaSub = new TextView(activity);
        metaSub.setText("\u2066" + ctx.packageName + " • " + ctx.hostVersion + "\u2069\n"
            + "\u2066" + ctx.androidVersionLabel + " (API " + ctx.apiLevel + ") • " + ctx.deviceModel + "\u2069");
        metaSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        metaSub.setTextColor(p.textSecondary);
        metaSub.setGravity(Gravity.START);
        metaSub.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        metaSub.setPadding(0, UiMotion.dp(activity, 3), 0, 0);
        metaCard.addView(metaSub);
        LinearLayout.LayoutParams mcLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mcLp.bottomMargin = UiMotion.dp(activity, 12);
        body.addView(metaCard, mcLp);

        int gap = UiMotion.dp(activity, 9);
        if (UiDiagnosticReport.hasPreviousSessionCrash(activity)) {
            addActionCard(body, activity, p, UiGraphics.Icon.SHIELD, p.warning,
                UiI18n.s(uiLang, UiGlobalStrings.K_CAT_CRASH),
                UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_PREV_CRASH_BANNER),
                true, gap, v -> onReportCrash.run());
        }

        addActionCard(body, activity, p, UiGraphics.Icon.BUG, p.danger,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_REPORT_BUG),
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_REPORT_BUG_DESC),
            true, gap, v -> onReportBug.run());

        addActionCard(body, activity, p, UiGraphics.Icon.SPARKLE, p.accent,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_REQUEST_FEATURE),
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_REQUEST_FEATURE_DESC),
            true, gap, v -> onRequestFeature.run());

        addActionCard(body, activity, p, UiGraphics.Icon.SEARCH, p.info,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_SEARCH_ISSUES),
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_SEARCH_ISSUES_DESC),
            true, gap, v -> UiDiagnosticReport.openHttpsUrl(activity, UiSupportConfig.GITHUB_ISSUES_URL, uiLang));

        addActionCard(body, activity, p, UiGraphics.Icon.MAIL, p.accentSecondary,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_EMAIL_DEV),
            UiI18n.sf(uiLang, UiGlobalStrings.K_SUPPORT_EMAIL_DEV_DESC, UiSupportConfig.DEVELOPER_EMAIL),
            true, gap, v -> {
                UiDiagnosticReport.ReportDraft quickDraft = new UiDiagnosticReport.ReportDraft();
                quickDraft.isFeatureRequest = false;
                quickDraft.includeDeviceMeta = true;
                quickDraft.includePatchMeta = true;
                quickDraft.includeCrashExcerpt = false;
                String subject = UiDiagnosticReport.buildEmailSubject(ctx, quickDraft);
                String reportBody = UiDiagnosticReport.buildMarkdownBody(ctx, quickDraft);
                UiDiagnosticReport.launchEmailComposer(activity, subject, reportBody, uiLang);
            });

        addActionCard(body, activity, p, UiGraphics.Icon.LINK, p.success,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_GITHUB_PROJECT),
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_GITHUB_PROJECT_DESC),
            true, gap, v -> UiDiagnosticReport.openHttpsUrl(activity, UiSupportConfig.GITHUB_REPO_URL, uiLang));

        if (UiSupportConfig.hasTelegramSupport()) {
            addActionCard(body, activity, p, UiGraphics.Icon.SUPPORT, p.info,
                UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_TELEGRAM),
                UiSupportConfig.TELEGRAM_SUPPORT_URL,
                true, gap, v -> UiDiagnosticReport.openHttpsUrl(activity, UiSupportConfig.TELEGRAM_SUPPORT_URL, uiLang));
        } else {
            addActionCard(body, activity, p, UiGraphics.Icon.INFO, p.textMuted,
                UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_TELEGRAM),
                UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_TELEGRAM_UNCONFIGURED),
                false, gap, null);
        }

        int errCount = UiDiagnosticReport.getErrorHistory(activity).size();
        addActionCard(body, activity, p, UiGraphics.Icon.INFO, p.warning,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_ERROR_HISTORY),
            UiI18n.sf(uiLang, UiGlobalStrings.K_SUPPORT_ERROR_HISTORY_DESC, errCount),
            true, gap, v -> onOpenErrorHistory.run());

        addActionCard(body, activity, p, UiGraphics.Icon.SPARKLE, p.info,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_TROUBLESHOOTING),
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_TROUBLESHOOTING_DESC),
            true, gap, v -> showTroubleshootingModal(activity, p, uiLang));

        // Safe Recovery Mode toggle card
        LinearLayout recoveryCard = new LinearLayout(activity);
        recoveryCard.setOrientation(LinearLayout.VERTICAL);
        int rPad = UiMotion.dp(activity, 13);
        recoveryCard.setPaddingRelative(rPad, UiMotion.dp(activity, 4), rPad, UiMotion.dp(activity, 4));
        recoveryCard.setBackground(UiGraphics.makeGlassCard(activity, p, false, false, p.warning));
        recoveryCard.addView(UiComponents.makeSwitchRow(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_SAFE_RECOVERY),
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_SAFE_RECOVERY_DESC),
            UiConfig.isSafeRecoveryMode(activity),
            (sw, checked) -> UiConfig.setSafeRecoveryMode(activity, checked)));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = gap;
        body.addView(recoveryCard, rlp);

        addActionCard(body, activity, p, UiGraphics.Icon.CLOSE, p.danger,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_DELETE_REPORTS),
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_DELETE_REPORTS_DESC),
            true, gap, v -> {
                UiDiagnosticReport.clearAllSavedDiagnostics(activity);
                Toast.makeText(activity,
                    UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_REPORTS_DELETED),
                    Toast.LENGTH_SHORT).show();
                onRefresh.run();
            });

        // Privacy & Diagnostics Notice
        body.addView(UiComponents.makeSectionHeading(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_PRIVACY_HEADING)));
        LinearLayout privCard = new LinearLayout(activity);
        privCard.setOrientation(LinearLayout.VERTICAL);
        int pPad = UiMotion.dp(activity, 13);
        privCard.setPaddingRelative(pPad, pPad, pPad, pPad);
        privCard.setBackground(UiGraphics.makeGlassCard(activity, p, false, false, p.success));
        TextView privBody = new TextView(activity);
        privBody.setText(UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_PRIVACY_BODY));
        privBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        privBody.setTextColor(p.textSecondary);
        privCard.addView(privBody);
        body.addView(privCard);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView closeFooter = UiComponents.makeButton(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_CLOSE), 0, v -> dialog.dismiss());
        LinearLayout.LayoutParams cflp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cflp.topMargin = UiMotion.dp(activity, 8);
        root.addView(closeFooter, cflp);
        return root;
    }

    private static final ExecutorService EXPORT_EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "UiSupportExport");
        t.setDaemon(true);
        return t;
    });

    private static void runExportAsync(Activity activity, String uiLang, java.util.concurrent.Callable<java.io.File> task) {
        final Handler main = new Handler(Looper.getMainLooper());
        EXPORT_EXEC.execute(() -> {
            java.io.File saved = null;
            try {
                saved = task.call();
            } catch (Throwable ignored) { }
            final java.io.File result = saved;
            if (result != null) {
                main.post(() -> {
                    try {
                        if (!activity.isFinishing() && !activity.isDestroyed()) {
                            Toast.makeText(activity,
                                UiI18n.sf(uiLang, UiGlobalStrings.K_SUPPORT_EXPORTED_TOAST, result.getName()),
                                Toast.LENGTH_LONG).show();
                        }
                    } catch (Throwable ignored) { }
                });
            }
        });
    }

    private static View buildComposerView(Activity activity, UiTokens.UiPalette p, String uiLang,
            UiDiagnosticReport.SupportContext ctx, UiDiagnosticReport.ReportDraft draft,
            int[] selectedCatIdx, String[] manualPreviewOverride, Dialog dialog, Runnable onBack) {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        UiI18n.applyLayoutDirection(root, uiLang);
        UiMotion.applySafeSystemBarInsets(root, 16, 12, 12, 680);

        // Header with RTL-mirroring Back button
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPaddingRelative(0, UiMotion.dp(activity, 2), 0, UiMotion.dp(activity, 10));

        FrameLayout backBtn = UiComponents.makeIconButton(
            activity, p, UiGraphics.Icon.BACK, p.textPrimary,
            UiI18n.s(uiLang, UiGlobalStrings.K_BACK), v -> onBack.run());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
            UiMotion.dp(activity, 48), UiMotion.dp(activity, 48));
        blp.setMarginEnd(UiMotion.dp(activity, 10));
        header.addView(backBtn, blp);

        TextView title = new TextView(activity);
        title.setText(UiI18n.s(uiLang, draft.isFeatureRequest
            ? UiGlobalStrings.K_SUPPORT_REQUEST_FEATURE
            : UiGlobalStrings.K_SUPPORT_REPORT_BUG));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(p.textPrimary);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout closeBtn = UiComponents.makeIconButton(
            activity, p, UiGraphics.Icon.CLOSE, p.textPrimary,
            UiI18n.s(uiLang, UiGlobalStrings.K_CLOSE), v -> dialog.dismiss());
        header.addView(closeBtn);
        root.addView(header);

        ScrollView scroll = new ScrollView(activity);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, UiMotion.dp(activity, 2), 0, UiMotion.dp(activity, 16));

        // Public Visibility Warning Banner (ink verified >=4.6:1 against composited banner background)
        TextView warn = new TextView(activity);
        warn.setText(UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_PUBLIC_WARNING));
        warn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        int warnCompositeBg = UiTokens.blend(p.cardBase, p.warning, p.dark ? 0.14f : 0.09f);
        warn.setTextColor(UiTokens.ensureReadableInk(p.warning, warnCompositeBg, 4.6));
        int wPad = UiMotion.dp(activity, 12);
        warn.setPaddingRelative(wPad, UiMotion.dp(activity, 10), wPad, UiMotion.dp(activity, 10));
        GradientDrawable wBg = new GradientDrawable();
        wBg.setColor(UiTokens.withAlpha(p.warning, p.dark ? 36 : 24));
        wBg.setCornerRadius(UiMotion.dp(activity, 12));
        wBg.setStroke(UiMotion.dp(activity, 1f), UiTokens.withAlpha(p.warning, 120));
        warn.setBackground(wBg);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.bottomMargin = UiMotion.dp(activity, 12);
        body.addView(warn, wlp);

        // Editable Diagnostic Preview widget with 150ms debounce & manual-edit preservation
        final EditText previewEdit = new EditText(activity);
        final boolean[] programmaticUpdate = { false };
        final boolean[] userEditedPreview = { manualPreviewOverride[0] != null };
        final Handler debounceHandler = new Handler(Looper.getMainLooper());
        final Runnable applyPreviewNow = () -> {
            programmaticUpdate[0] = true;
            try {
                if (userEditedPreview[0] && manualPreviewOverride[0] != null) {
                    previewEdit.setText(manualPreviewOverride[0]);
                } else {
                    previewEdit.setText(UiDiagnosticReport.buildMarkdownBody(ctx, draft));
                }
            } finally {
                programmaticUpdate[0] = false;
            }
        };
        final Runnable refreshPreviewDebounced = () -> {
            if (userEditedPreview[0]) return;
            debounceHandler.removeCallbacks(applyPreviewNow);
            debounceHandler.postDelayed(applyPreviewNow, 150L);
        };
        final Runnable refreshPreviewForce = () -> {
            userEditedPreview[0] = false;
            manualPreviewOverride[0] = null;
            debounceHandler.removeCallbacks(applyPreviewNow);
            applyPreviewNow.run();
        };
        final Runnable flushPreviewBeforeRead = () -> {
            if (!userEditedPreview[0]) {
                debounceHandler.removeCallbacks(applyPreviewNow);
                applyPreviewNow.run();
            }
        };
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) {
                debounceHandler.removeCallbacks(applyPreviewNow);
            }
        });
        previewEdit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!programmaticUpdate[0]) {
                    userEditedPreview[0] = true;
                    manualPreviewOverride[0] = s == null ? "" : s.toString();
                }
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        // Category selector (Bug mode)
        if (!draft.isFeatureRequest) {
            body.addView(UiComponents.makeSectionHeading(activity, p,
                UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_CATEGORY_LABEL)));
            HorizontalScrollView catHsv = new HorizontalScrollView(activity);
            catHsv.setHorizontalScrollBarEnabled(false);
            catHsv.setHorizontalFadingEdgeEnabled(true);
            catHsv.setFadingEdgeLength(UiMotion.dp(activity, 20));
            catHsv.setClipToPadding(false);
            LinearLayout catRow = new LinearLayout(activity);
            catRow.setOrientation(LinearLayout.HORIZONTAL);
            TextView[] catChips = new TextView[CATEGORY_KEYS.length];
            for (int i = 0; i < CATEGORY_KEYS.length; i++) {
                final int idx = i;
                String catLabel = UiI18n.s(uiLang, CATEGORY_KEYS[i]);
                catChips[i] = UiComponents.makeChip(activity, p, catLabel, selectedCatIdx[0] == i, p.accent, v -> {
                    selectedCatIdx[0] = idx;
                    draft.categoryLabel = UiI18n.s(uiLang, CATEGORY_KEYS[idx]);
                    draft.isTranslationIssue = (CATEGORY_KEYS[idx] == UiGlobalStrings.K_CAT_TRANSLATION);
                    for (int k = 0; k < catChips.length; k++) {
                        boolean sel = (k == idx);
                        catChips[k].setSelected(sel);
                        catChips[k].setBackground(UiGraphics.makePill(activity, p, sel, true, p.accent));
                        catChips[k].setTextColor(sel ? UiTokens.pickOnAccent(p.accent) : p.textSecondary);
                    }
                    refreshPreviewDebounced.run();
                });
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.setMarginEnd(UiMotion.dp(activity, 7));
                catRow.addView(catChips[i], clp);
            }
            catHsv.addView(catRow);
            LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chlp.bottomMargin = UiMotion.dp(activity, 10);
            body.addView(catHsv, chlp);
        }

        // Inputs with persistent visible labels (SC 3.3.2) & inline error identification (SC 3.3.1)
        TextView summaryError = new TextView(activity);
        summaryError.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        summaryError.setTextColor(UiTokens.ensureReadableInk(p.danger, p.cardBase, 4.6));
        summaryError.setVisibility(View.GONE);
        summaryError.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        summaryError.setPadding(0, 0, 0, UiMotion.dp(activity, 6));

        EditText summaryInput = addLabeledField(body, activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_TITLE_HINT), draft.summary, 160, false, 4);
        body.addView(summaryError);
        summaryInput.addTextChangedListener(simpleWatcher(s -> {
            draft.summary = s;
            if (s != null && !s.trim().isEmpty()) {
                summaryError.setVisibility(View.GONE);
                summaryInput.setError(null);
            }
            refreshPreviewDebounced.run();
        }));

        EditText featureInput = addLabeledField(body, activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_FEATURE_HINT), draft.affectedFeature, 120, false, 9);
        featureInput.addTextChangedListener(simpleWatcher(s -> {
            draft.affectedFeature = s;
            refreshPreviewDebounced.run();
        }));

        EditText stepsInput = addLabeledField(body, activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_STEPS_HINT), draft.stepsOrDetails, 2000, true, 10);
        stepsInput.setMinLines(3);
        stepsInput.addTextChangedListener(simpleWatcher(s -> {
            draft.stepsOrDetails = s;
            refreshPreviewDebounced.run();
        }));

        // Diagnostic Section Toggles Card (shared accessible >=48dp Switch rows)
        LinearLayout togglesCard = new LinearLayout(activity);
        togglesCard.setOrientation(LinearLayout.VERTICAL);
        int tPad = UiMotion.dp(activity, 12);
        togglesCard.setPaddingRelative(tPad, UiMotion.dp(activity, 4), tPad, UiMotion.dp(activity, 4));
        togglesCard.setBackground(UiGraphics.makeGlassCard(activity, p, false, false, 0));

        togglesCard.addView(UiComponents.makeSwitchRow(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_INCLUDE_DEVICE), null,
            draft.includeDeviceMeta, (sw, checked) -> {
                draft.includeDeviceMeta = checked;
                refreshPreviewForce.run();
            }));
        togglesCard.addView(UiComponents.makeSwitchRow(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_INCLUDE_PATCHES), null,
            draft.includePatchMeta, (sw, checked) -> {
                draft.includePatchMeta = checked;
                refreshPreviewForce.run();
            }));
        togglesCard.addView(UiComponents.makeSwitchRow(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_INCLUDE_CRASH), null,
            draft.includeCrashExcerpt, (sw, checked) -> {
                draft.includeCrashExcerpt = checked;
                refreshPreviewForce.run();
            }));
        body.addView(togglesCard, fieldParams(activity, 6));

        // Editable Diagnostic Preview (LTR-isolated for clean Markdown in RTL locales + linked label)
        int previewId = View.generateViewId();
        TextView previewHeading = UiComponents.makeSectionHeading(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_PREVIEW_TITLE));
        previewHeading.setLabelFor(previewId);
        body.addView(previewHeading);
        previewEdit.setId(previewId);
        previewEdit.setTextColor(p.textPrimary);
        previewEdit.setHintTextColor(p.textMuted);
        previewEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        previewEdit.setTypeface(Typeface.MONOSPACE);
        previewEdit.setTextDirection(View.TEXT_DIRECTION_LTR);
        previewEdit.setGravity(Gravity.TOP | Gravity.START);
        previewEdit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        previewEdit.setMinLines(7);
        previewEdit.setFilters(new InputFilter[] { new InputFilter.LengthFilter(UiSupportConfig.MAX_DIAGNOSTIC_CHARS) });
        int prPad = UiMotion.dp(activity, 12);
        previewEdit.setPaddingRelative(prPad, prPad, prPad, prPad);
        previewEdit.setBackground(UiGraphics.makeGlassCard(activity, p, true, false, 0));
        applyPreviewNow.run();
        body.addView(previewEdit, fieldParams(activity, 12));

        // Export TXT / JSON / ZIP strip (app-private redacted diagnostic exports)
        LinearLayout exportRow = new LinearLayout(activity);
        exportRow.setOrientation(LinearLayout.HORIZONTAL);
        int expGap = UiMotion.dp(activity, 6);
        TextView expTxtBtn = UiComponents.makeButton(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_EXPORT_TXT), 1, v -> {
                flushPreviewBeforeRead.run();
                final String bodyText = previewEdit.getText().toString();
                runExportAsync(activity, uiLang, () ->
                    UiDiagnosticReport.exportReportTxt(activity, ctx, draft, bodyText));
            });
        TextView expJsonBtn = UiComponents.makeButton(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_EXPORT_JSON), 1, v -> {
                flushPreviewBeforeRead.run();
                runExportAsync(activity, uiLang, () ->
                    UiDiagnosticReport.exportReportJson(activity, ctx, draft));
            });
        TextView expZipBtn = UiComponents.makeButton(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_EXPORT_ZIP), 1, v -> {
                flushPreviewBeforeRead.run();
                final String bodyText = previewEdit.getText().toString();
                runExportAsync(activity, uiLang, () ->
                    UiDiagnosticReport.exportReportZip(activity, ctx, draft, bodyText));
            });
        LinearLayout.LayoutParams ex1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ex1.setMarginEnd(expGap);
        LinearLayout.LayoutParams ex2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ex2.setMarginEnd(expGap);
        LinearLayout.LayoutParams ex3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        exportRow.addView(expTxtBtn, ex1);
        exportRow.addView(expJsonBtn, ex2);
        exportRow.addView(expZipBtn, ex3);
        body.addView(exportRow, fieldParams(activity, 10));

        // 2x2 Action Footer (moves inside ScrollView at >=1.5x font scale to prevent viewport starvation)
        boolean largeText = activity.getResources().getConfiguration().fontScale >= 1.5f;
        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(0, UiMotion.dp(activity, 8), 0, UiMotion.dp(activity, 4));

        int btnGap = UiMotion.dp(activity, 8);
        LinearLayout row1 = new LinearLayout(activity);
        row1.setOrientation(largeText ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);

        TextView githubBtn = UiComponents.makeButton(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_OPEN_GITHUB), 0, v -> {
                if (draft.summary == null || draft.summary.trim().isEmpty()) {
                    String errMsg = UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_ENTER_SUMMARY);
                    summaryError.setText(errMsg);
                    summaryError.setVisibility(View.VISIBLE);
                    summaryInput.setError(errMsg);
                    summaryInput.requestFocus();
                    summaryError.announceForAccessibility(errMsg);
                    return;
                }
                flushPreviewBeforeRead.run();
                String finalBody = UiRedactor.redactSecrets(previewEdit.getText().toString());
                String issueTitle = UiDiagnosticReport.buildIssueTitle(ctx, draft);
                UiDiagnosticReport.GitHubLaunchSpec spec =
                    UiDiagnosticReport.buildGitHubIssueUrl(issueTitle, finalBody, draft.isFeatureRequest);
                if (spec.bodyCopiedFallback) {
                    UiDiagnosticReport.copyToClipboard(activity, "Locket Patches GitHub Report", finalBody, true);
                    Toast.makeText(activity,
                        UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_URL_TOO_LONG_COPIED),
                        Toast.LENGTH_LONG).show();
                }
                UiDiagnosticReport.openHttpsUrl(activity, spec.url, uiLang);
            });
        TextView emailBtn = UiComponents.makeButton(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_SEND_EMAIL), 1, v -> {
                flushPreviewBeforeRead.run();
                String finalBody = UiRedactor.redactSecrets(previewEdit.getText().toString());
                String subject = UiDiagnosticReport.buildEmailSubject(ctx, draft);
                UiDiagnosticReport.launchEmailComposer(activity, subject, finalBody, uiLang);
            });
        if (largeText) {
            LinearLayout.LayoutParams r1c1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            r1c1.bottomMargin = btnGap;
            row1.addView(githubBtn, r1c1);
            row1.addView(emailBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            LinearLayout.LayoutParams r1c1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            r1c1.setMarginEnd(btnGap);
            row1.addView(githubBtn, r1c1);
            row1.addView(emailBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        LinearLayout.LayoutParams r1lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r1lp.bottomMargin = btnGap;
        footer.addView(row1, r1lp);

        LinearLayout row2 = new LinearLayout(activity);
        row2.setOrientation(largeText ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        TextView copyBtn = UiComponents.makeButton(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_COPY_REPORT), 1, v -> {
                flushPreviewBeforeRead.run();
                String finalBody = UiRedactor.redactSecrets(previewEdit.getText().toString());
                UiDiagnosticReport.copyToClipboard(activity, "Locket Patches Support Report", finalBody, true);
                Toast.makeText(activity,
                    UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_REPORT_COPIED),
                    Toast.LENGTH_SHORT).show();
            });
        TextView shareBtn = UiComponents.makeButton(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_SHARE_REPORT), 1, v -> {
                flushPreviewBeforeRead.run();
                String finalBody = UiRedactor.redactSecrets(previewEdit.getText().toString());
                String subject = UiDiagnosticReport.buildEmailSubject(ctx, draft);
                UiDiagnosticReport.sharePlainText(activity, subject, finalBody, uiLang);
            });
        if (largeText) {
            LinearLayout.LayoutParams r2c1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            r2c1.bottomMargin = btnGap;
            row2.addView(copyBtn, r2c1);
            row2.addView(shareBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            LinearLayout.LayoutParams r2c1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            r2c1.setMarginEnd(btnGap);
            row2.addView(copyBtn, r2c1);
            row2.addView(shareBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        footer.addView(row2);

        if (largeText) {
            body.addView(footer);
            scroll.addView(body);
            root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            scroll.addView(body);
            root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            root.addView(footer);
        }
        return root;
    }

    private static View buildErrorHistoryView(Activity activity, UiTokens.UiPalette p, String uiLang,
            UiDiagnosticReport.SupportContext ctx, UiDiagnosticReport.ReportDraft draft,
            Dialog dialog, Runnable onBack) {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        UiI18n.applyLayoutDirection(root, uiLang);
        UiMotion.applySafeSystemBarInsets(root, 16, 12, 12, 680);

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPaddingRelative(0, UiMotion.dp(activity, 2), 0, UiMotion.dp(activity, 10));

        FrameLayout backBtn = UiComponents.makeIconButton(
            activity, p, UiGraphics.Icon.BACK, p.textPrimary,
            UiI18n.s(uiLang, UiGlobalStrings.K_BACK), v -> onBack.run());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
            UiMotion.dp(activity, 48), UiMotion.dp(activity, 48));
        blp.setMarginEnd(UiMotion.dp(activity, 10));
        header.addView(backBtn, blp);

        TextView title = new TextView(activity);
        title.setText(UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_ERROR_HISTORY));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(p.textPrimary);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(header);

        ScrollView scroll = new ScrollView(activity);
        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        java.util.List<UiDiagnosticReport.ErrorEntry> entries = UiDiagnosticReport.getErrorHistory(activity);
        if (entries.isEmpty()) {
            TextView empty = new TextView(activity);
            empty.setText(UiI18n.sf(uiLang, UiGlobalStrings.K_SUPPORT_ERROR_HISTORY_DESC, 0));
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            empty.setTextColor(p.textSecondary);
            int pad = UiMotion.dp(activity, 16);
            empty.setPaddingRelative(pad, pad, pad, pad);
            empty.setBackground(UiGraphics.makeGlassCard(activity, p, false, false, 0));
            list.addView(empty);
        } else {
            for (UiDiagnosticReport.ErrorEntry e : entries) {
                LinearLayout card = new LinearLayout(activity);
                card.setOrientation(LinearLayout.VERTICAL);
                int pad = UiMotion.dp(activity, 12);
                card.setPaddingRelative(pad, pad, pad, pad);
                card.setBackground(UiGraphics.makeGlassCard(activity, p, false, false, p.warning));
                TextView h = new TextView(activity);
                h.setText(e.timestampUtc + " • " + e.tag);
                h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
                h.setTypeface(Typeface.DEFAULT_BOLD);
                h.setTextColor(p.accentInk);
                card.addView(h);

                TextView ex = new TextView(activity);
                ex.setText(e.excerpt);
                ex.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                ex.setTypeface(Typeface.MONOSPACE);
                ex.setTextDirection(View.TEXT_DIRECTION_LTR);
                ex.setTextColor(p.textSecondary);
                ex.setPadding(0, UiMotion.dp(activity, 4), 0, 0);
                card.addView(ex);

                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.bottomMargin = UiMotion.dp(activity, 8);
                list.addView(card, clp);
            }
        }
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView zipBtn = UiComponents.makeButton(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_EXPORT_ZIP), 0, v ->
                runExportAsync(activity, uiLang, () ->
                    UiDiagnosticReport.exportReportZip(activity, ctx, draft, null)));
        LinearLayout.LayoutParams zlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        zlp.topMargin = UiMotion.dp(activity, 8);
        root.addView(zipBtn, zlp);
        return root;
    }

    private static void showTroubleshootingModal(Activity activity, UiTokens.UiPalette p, String uiLang) {
        LinearLayout outer = new LinearLayout(activity);
        outer.setOrientation(LinearLayout.VERTICAL);

        ScrollView scroller = new ScrollView(activity);
        scroller.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView hdr = new TextView(activity);
        hdr.setText(UiI18n.s(uiLang, UiGlobalStrings.K_SUPPORT_TROUBLESHOOTING));
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextColor(p.textPrimary);
        hdr.setPadding(0, 0, 0, UiMotion.dp(activity, 8));
        box.addView(hdr);

        TextView body = new TextView(activity);
        body.setText(UiDiagnosticReport.buildTroubleshootingChecklist());
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        body.setTextColor(p.textSecondary);
        body.setPadding(0, 0, 0, UiMotion.dp(activity, 12));
        box.addView(body);
        scroller.addView(box);
        outer.addView(scroller, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Dialog[] modalRef = new Dialog[1];
        TextView okBtn = UiComponents.makeButton(activity, p,
            UiI18n.s(uiLang, UiGlobalStrings.K_CLOSE), 0, v -> {
                if (modalRef[0] != null) modalRef[0].dismiss();
            });
        outer.addView(okBtn);
        modalRef[0] = UiComponents.createGlassModal(activity, p, UiConfig.load(activity), outer);
        modalRef[0].show();
    }

    private static void addActionCard(LinearLayout parent, Activity activity, UiTokens.UiPalette p,
            UiGraphics.Icon icon, int jewelColor, String title, String subtitle,
            boolean enabled, int bottomGapPx, View.OnClickListener onClick) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setMinimumHeight(UiMotion.dp(activity, 64));
        int hPad = UiMotion.dp(activity, 13);
        int vPad = UiMotion.dp(activity, 11);
        card.setPaddingRelative(hPad, vPad, hPad, vPad);
        card.setBackground(UiGraphics.makeGlassCard(activity, p, false, enabled, enabled ? jewelColor : 0));
        card.setEnabled(enabled);
        card.setClickable(enabled);
        card.setFocusable(enabled);
        if (enabled) {
            UiComponents.setButtonRole(card);
        }

        UiGraphics.IconMedallionView med = new UiGraphics.IconMedallionView(activity, icon, jewelColor, p);
        int mSz = UiMotion.dp(activity, 38);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(mSz, mSz);
        mlp.setMarginEnd(UiMotion.dp(activity, 12));
        card.addView(med, mlp);

        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(activity);
        t.setText(title);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(p.textPrimary);
        col.addView(t);

        TextView s = new TextView(activity);
        s.setText(subtitle);
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        s.setTextColor(p.textSecondary);
        s.setPadding(0, UiMotion.dp(activity, 2), 0, 0);
        col.addView(s);
        card.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (enabled && onClick != null) {
            UiGraphics.IconMedallionView chev = new UiGraphics.IconMedallionView(
                activity, UiGraphics.Icon.CHEVRON, p.textSecondary, p);
            int cSz = UiMotion.dp(activity, 26);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(cSz, cSz);
            clp.setMarginStart(UiMotion.dp(activity, 8));
            card.addView(chev, clp);

            UiMotion.attachSpringPress(card, p);
            card.setOnClickListener(v -> {
                UiMotion.hapticTick(v, p);
                onClick.onClick(v);
            });
        }

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = bottomGapPx;
        parent.addView(card, lp);
    }

    private static EditText addLabeledField(LinearLayout parent, Activity activity, UiTokens.UiPalette p,
            String labelText, String initial, int maxLen, boolean multiline, int bottomDp) {
        int inputId = View.generateViewId();
        TextView lbl = new TextView(activity);
        lbl.setText(labelText);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        lbl.setTextColor(p.textSecondary);
        lbl.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        lbl.setLabelFor(inputId);
        lbl.setPadding(UiMotion.dp(activity, 2), UiMotion.dp(activity, 4),
            UiMotion.dp(activity, 2), UiMotion.dp(activity, 4));
        parent.addView(lbl);

        EditText et = makeInputField(activity, p, labelText, initial, maxLen, multiline);
        et.setId(inputId);
        parent.addView(et, fieldParams(activity, bottomDp));
        return et;
    }

    private static EditText makeInputField(Activity activity, UiTokens.UiPalette p,
            String hint, String initial, int maxLen, boolean multiline) {
        EditText et = new EditText(activity);
        et.setHint(hint);
        et.setText(initial == null ? "" : initial);
        et.setHintTextColor(p.textMuted);
        et.setTextColor(p.textPrimary);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        et.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        et.setMinHeight(UiMotion.dp(activity, 48));
        if (multiline) {
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            et.setGravity(Gravity.TOP | Gravity.START);
        } else {
            et.setSingleLine(true);
            et.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        }
        et.setFilters(new InputFilter[] { new InputFilter.LengthFilter(maxLen) });
        int hPad = UiMotion.dp(activity, 13);
        int vPad = UiMotion.dp(activity, 10);
        et.setPaddingRelative(hPad, vPad, hPad, vPad);
        et.setBackground(UiGraphics.makeGlassCard(activity, p, false, false, 0));
        return et;
    }

    private static LinearLayout.LayoutParams fieldParams(Activity activity, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiMotion.dp(activity, bottomDp);
        return lp;
    }

    private interface StringConsumer { void accept(String s); }

    private static TextWatcher simpleWatcher(StringConsumer consumer) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                consumer.accept(s != null ? s.toString() : "");
            }
            @Override public void afterTextChanged(Editable s) { }
        };
    }
}
