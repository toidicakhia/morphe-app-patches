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
package me.toidicakhia.extension.warp;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Static metadata and startup records for the 1.1.1.1 Morphe patches.
 *
 * <p>Each patch marks its id from the injected App.onCreate hook when it is
 * included in the patched APK. The in-app Patches info screen reads the mask
 * and displays which patches are applied, with their descriptions and options.
 */
public final class WarpPatchesInfo {

    public static final int PATCH_ID_BYPASS_SNI_CENSORSHIP = 0;
    public static final int PATCH_ID_MANAGE_DEVICES_GATE = 1;
    public static final int PATCH_ID_CUSTOM_DNS_RESOLVER = 2;
    public static final int PATCH_ID_DISABLE_SSL_PINNING = 3;
    public static final int PATCH_ID_DISABLE_ANALYTICS = 4;
    public static final int PATCH_ID_DISABLE_CRASH_REPORTING = 5;
    public static final int PATCH_ID_DISABLE_UPDATE_NAG = 6;
    public static final int PATCH_ID_ENDPOINT_OVERRIDES = 7;
    public static final int PATCH_ID_FAMILIES_BLOCK_TYPE = 8;
    public static final int PATCH_ID_HIDE_UPSELL = 9;
    public static final int PATCH_ID_MANAGED_DEVICE_BYPASS = 10;
    public static final int PATCH_ID_POST_QUANTUM = 11;
    public static final int PATCH_ID_QUIET_VPN_NOTIFICATION = 12;
    public static final int PATCH_ID_WARP_PLUS_UI = 13;
    public static final int PATCH_ID_TUNNEL_PROTOCOL = 14;
    public static final int PATCH_ID_UNLOCK_CONNECTION_MODES = 15;
    public static final int PATCH_COUNT = 16;

    public static final class PatchInfo {
        public final int id;
        public final String name;
        public final String description;
        public final String options;

        PatchInfo(int id, String name, String description, String options) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.options = options;
        }
    }

    private static final PatchInfo[] PATCHES = {
            new PatchInfo(
                    PATCH_ID_BYPASS_SNI_CENSORSHIP,
                    "Bypass SNI censorship",
                    "Rewrites the MASQUE TLS SNI hostnames in libwarp_mobile.so to a frontable Cloudflare hostname so WARP can pass SNI filtering, and adds a Custom SNI row in WARP Settings > Advanced to override the hostname at runtime. Pinned gateway certificate checks stay intact.",
                    "MASQUE SNI hostname"),
            new PatchInfo(
                    PATCH_ID_MANAGE_DEVICES_GATE,
                    "Bypass manage-devices gate",
                    "Forces all RolePermissions flags true so parent-device management actions stay enabled.",
                    ""),
            new PatchInfo(
                    PATCH_ID_CUSTOM_DNS_RESOLVER,
                    "Custom DNS resolver host",
                    "Routes DoH and DoT queries to custom resolver hostnames instead of the Cloudflare resolver address provider.",
                    "DoH resolver hostname, DoT resolver hostname"),
            new PatchInfo(
                    PATCH_ID_DISABLE_SSL_PINNING,
                    "Disable SSL pinning",
                    "Bypasses OkHttp certificate pinning for TLS inspection.",
                    ""),
            new PatchInfo(
                    PATCH_ID_DISABLE_ANALYTICS,
                    "Disable analytics / telemetry",
                    "Disables Cloudflare analytics and Firebase event logging.",
                    ""),
            new PatchInfo(
                    PATCH_ID_DISABLE_CRASH_REPORTING,
                    "Disable crash reporting",
                    "Skips the Crashlytics block in the uncaught exception wrapper and no-ops the Zendesk support entry points.",
                    ""),
            new PatchInfo(
                    PATCH_ID_DISABLE_UPDATE_NAG,
                    "Disable update nag",
                    "Neutralizes AppUpdateManager entry points that register Play update listeners and show update prompts.",
                    ""),
            new PatchInfo(
                    PATCH_ID_ENDPOINT_OVERRIDES,
                    "Endpoint overrides",
                    "Overrides the WARP, DoH and API endpoints via AppConfiguration and rewrites the hardcoded API base URLs.",
                    "WARP endpoint override, DoH endpoint override, API base URL"),
            new PatchInfo(
                    PATCH_ID_FAMILIES_BLOCK_TYPE,
                    "Force Families block type",
                    "Sets the initial 1.1.1.1 Families block type (none/malware/malware+adult) when no preference is stored, while leaving the DNS settings option switchable.",
                    "Families block type"),
            new PatchInfo(
                    PATCH_ID_HIDE_UPSELL,
                    "Hide upsell and referral UI",
                    "Hides WARP+ subscribe, invite and refer-friend buttons in the WARP drawer fragments while keeping the DNS mode switch intact.",
                    ""),
            new PatchInfo(
                    PATCH_ID_MANAGED_DEVICE_BYPASS,
                    "Managed device posture bypass",
                    "Bypasses the terms/managed-device tunnel enable policy gate and reports always_on/switch_locked false for device state requests.",
                    ""),
            new PatchInfo(
                    PATCH_ID_POST_QUANTUM,
                    "Post-quantum toggle",
                    "Forces the AppConfiguration postQuantum field to the selected PostQuantumSupport value.",
                    "Post-quantum support"),
            new PatchInfo(
                    PATCH_ID_QUIET_VPN_NOTIFICATION,
                    "Quiet VPN notification",
                    "Lowers the VpnService notification channel importance from high (2) to low (1) so the persistent notification stays quiet.",
                    ""),
            new PatchInfo(
                    PATCH_ID_WARP_PLUS_UI,
                    "Spoof WARP+ unlimited UI",
                    "Shows every account as WARP+ unlimited.",
                    ""),
            new PatchInfo(
                    PATCH_ID_TUNNEL_PROTOCOL,
                    "Tunnel protocol picker",
                    "Exposes the tunnel protocol picker to every account and forces the selected protocol (WireGuard/MASQUE) in AppConfiguration.",
                    "Tunnel protocol"),
            new PatchInfo(
                    PATCH_ID_UNLOCK_CONNECTION_MODES,
                    "Unlock managed connection modes",
                    "Clears the managed/administrator lock fields on AppConfiguration so modes and settings stay editable.",
                    ""),
    };

    private static final Object LOCK = new Object();
    private static int appliedMask;

    private WarpPatchesInfo() {
    }

    public static void markApplied(int patchId) {
        if (patchId < 0 || patchId >= PATCH_COUNT) {
            return;
        }
        synchronized (LOCK) {
            appliedMask |= 1 << patchId;
        }
    }

    public static boolean isApplied(int patchId) {
        if (patchId < 0 || patchId >= PATCH_COUNT) {
            return false;
        }
        synchronized (LOCK) {
            return (appliedMask & (1 << patchId)) != 0;
        }
    }

    public static int getAppliedMask() {
        synchronized (LOCK) {
            return appliedMask;
        }
    }

    public static int getAppliedCount() {
        return Integer.bitCount(getAppliedMask());
    }

    public static List<PatchInfo> getPatches() {
        return Collections.unmodifiableList(Arrays.asList(PATCHES));
    }

    public static String formatSummary() {
        return getAppliedCount() + " of " + PATCH_COUNT + " patches applied";
    }

    static void resetForTests() {
        synchronized (LOCK) {
            appliedMask = 0;
        }
    }
}
