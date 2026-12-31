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
package me.toidicakhia.extension.proxyman;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Runtime hooks for the Proxyman patches. Every feature is controlled by the
 * corresponding Proxyman Extra switch (default on), so a patch applied alone
 * behaves like its standalone implementation.
 */
public final class ProxymanRuntime {

    private static final String EXTRA_ROW_TITLE = "Proxyman Extra";
    private static final WeakReference<Activity> NO_ACTIVITY = new WeakReference<>(null);

    private static volatile WeakReference<Activity> activityRef = NO_ACTIVITY;
    private static volatile Object navController;

    private static final String ROUTE_PACKAGE =
            "com.proxyman.proxymanandroid.ui.navigation.";

    private ProxymanRuntime() {}

    public static void install(Activity activity) {
        if (activity == null) {
            return;
        }
        ProxymanExtraPreferences.init(activity);
        activityRef = new WeakReference<>(activity);
    }

    private static boolean flag(me.toidicakhia.extension.shared.settings.BoolSetting setting) {
        return setting.get();
    }

    public static boolean shouldDisableTelemetry() {
        return flag(ProxymanExtraSettings.DISABLE_TELEMETRY);
    }

    public static Object maybeInitializeFirebase(Context context) {
        ProxymanExtraPreferences.init(context);
        if (shouldDisableTelemetry()) {
            return null;
        }
        try {
            Class<?> firebaseApp = Class.forName("com.google.firebase.FirebaseApp");
            Method initialize = firebaseApp.getMethod("initializeApp", Context.class);
            return initialize.invoke(null, context);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void maybeInitSentry(Object initializer, Application application, Object config) {
        if (initializer == null || application == null || config == null) {
            return;
        }
        ProxymanExtraPreferences.init(application);
        if (shouldDisableTelemetry()) {
            return;
        }
        try {
            Method init = initializer.getClass().getMethod("J", Application.class, config.getClass());
            init.invoke(initializer, application, config);
        } catch (Throwable ignored) {
        }
    }

    public static void registerNavController(Object controller) {
        if (controller != null) {
            navController = controller;
        }
    }

    /**
     * Selects a bottom navigation tab from the Proxyman Extra screen. Called on
     * the main thread before the Extra activity finishes, so the main NavHost
     * controller (registered from its root composable) switches to the route.
     */
    public static void navigateToTab(String tabName) {
        if (tabName == null) {
            return;
        }
        String routeSimpleName;
        switch (tabName) {
            case "Home":
                routeSimpleName = "HomeRoute";
                break;
            case "Pin":
                routeSimpleName = "PinRoute";
                break;
            case "Compose":
                routeSimpleName = "ComposeRoute";
                break;
            case "Diff":
                routeSimpleName = "DiffRoute";
                break;
            case "More":
                routeSimpleName = "SettingsRoute";
                break;
            default:
                return;
        }
        final Object controller = navController;
        if (controller == null) {
            return;
        }
        try {
            ClassLoader loader = controller.getClass().getClassLoader();
            Class<?> routeClass = Class.forName(ROUTE_PACKAGE + routeSimpleName, true, loader);
            Object route = routeClass.getField("INSTANCE").get(null);
            Class<?> function1 = Class.forName("ed.l", true, loader);
            Class<?> yClass = Class.forName("qc.y", true, loader);
            Object y = yClass.getField("a").get(null);
            Object callback = java.lang.reflect.Proxy.newProxyInstance(
                    loader,
                    new Class<?>[] { function1 },
                    (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "equals":
                                return proxy == args[0];
                            case "hashCode":
                                return System.identityHashCode(proxy);
                            case "toString":
                                return "ProxymanExtraNavigationCallback";
                            default:
                                return y;
                        }
                    });
            Method navigate = controller.getClass().getMethod("j", Object.class, function1);
            navigate.invoke(controller, route, callback);
        } catch (Throwable ignored) {
        }
    }

    public static boolean onboardingCompleted(boolean original) {
        return original || flag(ProxymanExtraSettings.SKIP_ONBOARDING);
    }

    public static List filterMoreRows(List rows) {
        if (rows == null || !flag(ProxymanExtraSettings.HIDE_PRO_UPSELL)) {
            return rows;
        }
        List<Object> result = new ArrayList<>(rows.size());
        for (Object row : rows) {
            String title = rowTitle(row);
            if ("Proxyman PRO".equals(title) || "Go Pro".equals(title)
                    || "Manage Subscription".equals(title)) {
                continue;
            }
            result.add(row);
        }
        return result;
    }

    public static boolean hideBillingDialogs() {
        return flag(ProxymanExtraSettings.HIDE_PRO_UPSELL);
    }

    public static boolean autoPaywallDisabled() {
        return flag(ProxymanExtraSettings.DISABLE_AUTO_PAYWALL);
    }

    public static List filterRateRows(List rows) {
        if (rows == null || !flag(ProxymanExtraSettings.HIDE_RATE_PROMPT)) {
            return rows;
        }
        List<Object> result = new ArrayList<>(rows.size());
        for (Object row : rows) {
            String title = rowTitle(row);
            if (title != null && title.startsWith("Enjoy using Proxyman")) {
                continue;
            }
            result.add(row);
        }
        return result;
    }

    public static List appendExtraRow(List rows) {
        if (rows == null) {
            return null;
        }
        try {
            for (Object row : rows) {
                if (EXTRA_ROW_TITLE.equals(rowTitle(row))) {
                    return rows;
                }
            }
            Class<?> rowClass = null;
            Object template = null;
            for (Object row : rows) {
                if (row != null) {
                    rowClass = row.getClass();
                    template = row;
                    String title = rowTitle(row);
                    if ("Certificates".equals(title) || "About Proxyman".equals(title)) {
                        break;
                    }
                }
            }
            if (rowClass == null || template == null) {
                return rows;
            }
            Field iconField = rowClass.getDeclaredField("b");
            Field colorField = rowClass.getDeclaredField("c");
            Field actionField = rowClass.getDeclaredField("f");
            iconField.setAccessible(true);
            colorField.setAccessible(true);
            actionField.setAccessible(true);
            Object icon = iconField.get(template);
            long color = colorField.getLong(template);
            Object action = actionField.get(template);
            Constructor<?> constructor = rowClass.getConstructor(
                    String.class,
                    iconField.getType(),
                    long.class,
                    String.class,
                    actionField.getType(),
                    int.class);
            Object extraRow = constructor.newInstance(
                    EXTRA_ROW_TITLE, icon, color, null, action, 24);
            List<Object> result = new ArrayList<>(rows.size() + 1);
            result.addAll(rows);
            result.add(extraRow);
            return result;
        } catch (Throwable ignored) {
            return rows;
        }
    }

    public static boolean maybeOpenExtra(Object rowClickLambda) {
        if (rowClickLambda == null) {
            return false;
        }
        try {
            Object row = readField(rowClickLambda, "a");
            if (!EXTRA_ROW_TITLE.equals(rowTitle(row))) {
                return false;
            }
        } catch (Throwable ignored) {
            return false;
        }
        showExtra();
        return true;
    }

    private static void showExtra() {
        final Activity activity = activityRef.get();
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        Looper mainLooper = Looper.getMainLooper();
        if (mainLooper != null && Looper.myLooper() != mainLooper) {
            new Handler(mainLooper).post(new Runnable() {
                @Override
                public void run() {
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        launchExtra(activity);
                    }
                }
            });
            return;
        }
        launchExtra(activity);
    }

    private static void launchExtra(Activity activity) {
        try {
            Intent intent = new Intent(activity, ProxymanExtraActivity.class);
            activity.startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    private static String rowTitle(Object row) {
        if (row == null) {
            return null;
        }
        try {
            Object title = readField(row, "a");
            return title instanceof String ? (String) title : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object readField(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }
}
