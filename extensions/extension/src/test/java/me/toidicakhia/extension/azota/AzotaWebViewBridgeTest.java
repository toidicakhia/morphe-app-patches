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
package me.toidicakhia.extension.azota;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import me.toidicakhia.extension.locket.InMemorySharedPreferences;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AzotaWebViewBridgeTest {

    @BeforeEach
    void setUp() {
        AzotaSettings.resetForTest();
        AzotaRuntime.resetForTest();
    }

    @AfterEach
    void tearDown() {
        AzotaSettings.resetForTest();
        AzotaRuntime.resetForTest();
    }

    @Test
    void bridgeObjectDelegatesSynchronousQueriesToSettings() throws Exception {
        assertEquals("__azotaPatches", AzotaWebViewBridge.JS_BRIDGE_NAME);

        InMemorySharedPreferences prefs = new InMemorySharedPreferences();
        AzotaSettings.setPrefsForTest(prefs, new InMemorySharedPreferences());

        AzotaWebViewBridge.BridgeObject bridge = new AzotaWebViewBridge.BridgeObject();

        // All 5 bridge methods must carry @JavascriptInterface
        for (String name : new String[]{
                "isWebAntiWatcherEnabled",
                "getLanguage",
                "getEntryTitle",
                "getActiveBadge",
                "openSettings"
        }) {
            Method m = AzotaWebViewBridge.BridgeObject.class.getDeclaredMethod(name);
            assertTrue(m.isAnnotationPresent(JavascriptInterface.class),
                    "Missing @JavascriptInterface on " + name);
        }

        // Web anti-watcher tracks master + child synchronously
        assertTrue(bridge.isWebAntiWatcherEnabled());
        AzotaSettings.WEB_ANTI_WATCHER_JS.set(prefs, false);
        assertFalse(bridge.isWebAntiWatcherEnabled());
        AzotaSettings.WEB_ANTI_WATCHER_JS.set(prefs, true);
        AzotaSettings.APP_LEAVE_MASTER.set(prefs, false);
        assertFalse(bridge.isWebAntiWatcherEnabled());
        AzotaSettings.APP_LEAVE_MASTER.set(prefs, true);
        assertTrue(bridge.isWebAntiWatcherEnabled());

        // Language & entry title follow AzotaSettings.resolveEffectiveLanguage()
        AzotaSettings.DISPLAY_LANGUAGE.set(prefs, "vi");
        assertEquals("vi", bridge.getLanguage());
        assertEquals("Cài đặt bản vá", bridge.getEntryTitle());

        AzotaSettings.DISPLAY_LANGUAGE.set(prefs, "en");
        assertEquals("en", bridge.getLanguage());
        assertEquals("Patches Settings", bridge.getEntryTitle());

        // Active badge follows AzotaSettings.getActiveBadgeText()
        assertEquals("", bridge.getActiveBadge());
        AzotaSettings.markAppLeaveWatcherPatchApplied();
        assertEquals("1/1", bridge.getActiveBadge());
        AzotaSettings.markAllowScreenshotsPatchApplied();
        AzotaSettings.ALLOW_SCREENSHOTS_MASTER.set(prefs, false);
        assertEquals("1/2", bridge.getActiveBadge());

        // openSettings() triggers AzotaRuntime's test opener
        Activity fakeActivity = allocateInstance(Activity.class);
        Field activityRefField = AzotaRuntime.class.getDeclaredField("currentActivityRef");
        activityRefField.setAccessible(true);
        activityRefField.set(null, new WeakReference<>(fakeActivity));

        List<Activity> opened = new ArrayList<>();
        AzotaRuntime.setSettingsOpener(opened::add);

        bridge.openSettings();
        assertEquals(1, opened.size());
        assertSame(fakeActivity, opened.get(0));
    }

    @Test
    void settingsInjectorJsContainsRequiredHooksAndFallback() {
        String js = AzotaWebViewBridge.getSettingsInjectorJs();
        assertNotNull(js);
        assertFalse(js.isBlank());

        // Idempotency guard & row/badge markers
        assertTrue(js.contains("__aztPatchesUiInit"));
        assertTrue(js.contains("data-azota-patches-row"));
        assertTrue(js.contains("data-azota-patches-badge"));
        assertTrue(js.contains("display"));
        assertTrue(js.contains("none"));

        // SPA navigation & DOM observation hooks
        assertTrue(js.contains("pushState"));
        assertTrue(js.contains("replaceState"));
        assertTrue(js.contains("popstate"));
        assertTrue(js.contains("hashchange"));
        assertTrue(js.contains("MutationObserver"));

        // Settings routes
        for (String routeToken : new String[]{
                "setting", "account", "profile", "tai-khoan", "cai-dat", "ca-nhan", "user"
        }) {
            assertTrue(js.contains(routeToken), "Missing route token: " + routeToken);
        }

        // Anchor labels
        for (String label : new String[]{
                "Đăng xuất", "Log out",
                "Ngôn ngữ", "Language",
                "Đổi mật khẩu", "Change password",
                "Sinh trắc học", "Biometric"
        }) {
            assertTrue(js.contains(label), "Missing anchor label: " + label);
        }

        // Bridge calls & live refresh hook
        assertTrue(js.contains("window.__azotaPatches.openSettings()"));
        assertTrue(js.contains("getEntryTitle()"));
        assertTrue(js.contains("getActiveBadge()"));
        assertTrue(js.contains("window.__aztRefreshPatchesRow"));

        // Fallback timer & styling
        assertTrue(js.contains("1500"));
        assertTrue(js.contains("#2262AE"));
        assertTrue(js.contains("#EAF0F7"));
        assertTrue(js.contains("main"));
        assertTrue(js.contains("getElementById('app')") || js.contains("getElementById(\"app\")"));
        assertTrue(js.contains("document.body"));

        // ES5 compatibility (older Android 8.1 WebViews)
        assertFalse(js.contains("?."), "ES5 script must not contain optional chaining");
        assertFalse(js.contains("??"), "ES5 script must not contain nullish coalescing");
        assertFalse(js.contains("=>"), "ES5 script must not contain arrow functions");
        assertFalse(js.contains("const "), "ES5 script must not contain const");
        assertFalse(js.contains("let "), "ES5 script must not contain let");

        // Regression guards: avoid MutationObserver loops, match innermost anchor, strip on* handlers
        assertTrue(js.contains("if(el.textContent!==text){el.textContent=text;}"));
        assertTrue(js.contains("if(el.style.display!==nextDisplay){el.style.display=nextDisplay;}"));
        assertTrue(js.contains("if(lbl&&lbl.textContent!==title){lbl.textContent=title;}"));
        assertTrue(js.contains("for(var i=nodes.length-1;i>=0;i--)"));
        assertTrue(js.contains("stripInlineHandlers(root)"));
        assertTrue(js.contains("indexOf('on')===0"));
        assertTrue(js.contains("node.removeAttribute(attr.name)"));
    }

    @Test
    void noStrongStaticWebViewField() {
        Class<?>[] forbidden = new Class<?>[]{
                WebView.class,
                Activity.class,
                Dialog.class,
                View.class
        };
        for (Class<?> owner : new Class<?>[]{AzotaWebViewBridge.class, AzotaWebViewBridge.BridgeObject.class}) {
            for (Field field : owner.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                Class<?> type = field.getType();
                for (Class<?> bad : forbidden) {
                    assertFalse(bad.isAssignableFrom(type),
                            "Static field " + owner.getSimpleName() + "." + field.getName()
                                    + " must not hold strong reference to " + bad.getName());
                }
            }
        }
    }

    @Test
    void unboundWebViewHelpersAreSafeNoOps() {
        assertDoesNotThrow(() -> AzotaWebViewBridge.attach(null));
        assertDoesNotThrow(AzotaWebViewBridge::reloadActiveWebView);
        assertDoesNotThrow(AzotaWebViewBridge::refreshInjectedRow);
    }

    @SuppressWarnings("unchecked")
    private static <T> T allocateInstance(Class<T> type) throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Object unsafe = theUnsafe.get(null);
        Method allocate = unsafeClass.getMethod("allocateInstance", Class.class);
        return (T) allocate.invoke(unsafe, type);
    }
}
