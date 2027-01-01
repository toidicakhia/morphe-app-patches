/*
 * Copyright (C) 2026 toidicakhia
 *
 * This file is part of morphe-app-patches.
 *
 * morphe-app-patches is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at your
 * option) any later version.
 *
 * morphe-app-patches is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General
 * Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along
 * with morphe-app-patches.  If not, see <https://www.gnu.org/licenses/>.
 */
package me.toidicakhia.extension.claude;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Translates a claude.ai web session (the {@code sessionKey} cookie obtained
 * by signing in on the website) into the account session that the Claude
 * Android app keeps in its own preferences.
 *
 * <p>Claude's native sign-in endpoints require a Play Integrity attestation
 * tied to the original signing certificate, which a re-signed build cannot
 * produce. The website login has no such requirement, and the app reads the
 * very same {@code sessionKey} cookie for its API calls, so copying the web
 * cookie into the app's cookie store signs the app in.</p>
 *
 * <p>The layout written here mirrors the stock app (1.261230.19):
 * <ul>
 *   <li>{@code app_prefs}: {@code app_last_account_id} plus the account id in
 *       {@code app_known_account_ids};</li>
 *   <li>{@code account_prefs<accountId>}: {@code selected_org_id} for the
 *       organization to open;</li>
 *   <li>{@code user_cookies_<accountId>}: serialized cookies keyed by
 *       {@code https://<domain><path>|<name>}.</li>
 * </ul>
 * </p>
 */
public final class ClaudeWebSession {
    static final String PRODUCTION_HOST = "claude.ai";
    static final String SESSION_COOKIE = "sessionKey";
    static final String LAST_ORG_COOKIE = "lastActiveOrg";
    private static final String APP_PREFS = "app_prefs";
    private static final String ACCOUNT_PREFS_PREFIX = "account_prefs";
    private static final String COOKIE_PREFS_PREFIX = "user_cookies_";
    private static final String KEY_LAST_ACCOUNT = "app_last_account_id";
    private static final String KEY_KNOWN_ACCOUNTS = "app_known_account_ids";
    private static final String KEY_SELECTED_ORG = "selected_org_id";

    private ClaudeWebSession() {}

    /** Account and organization resolved from {@code GET /api/bootstrap}. */
    static final class Account {
        final String uuid;
        final String email;
        final String organizationId;
        final String organizationName;

        Account(String uuid, String email, String organizationId, String organizationName) {
            this.uuid = uuid;
            this.email = email;
            this.organizationId = organizationId;
            this.organizationName = organizationName;
        }
    }

    /** Splits a {@code CookieManager.getCookie} string into name -> value. */
    static Map<String, String> parseCookieHeader(String header) {
        Map<String, String> cookies = new LinkedHashMap<>();
        if (header == null) {
            return cookies;
        }
        for (String part : header.split(";")) {
            String pair = part.trim();
            int separator = pair.indexOf('=');
            if (separator <= 0) {
                continue;
            }
            String name = pair.substring(0, separator).trim();
            String value = pair.substring(separator + 1).trim();
            if (!name.isEmpty() && !value.isEmpty()) {
                cookies.put(name, value);
            }
        }
        return cookies;
    }

    /** Preference key the app's cookie store uses: protocol://domain+path|name. */
    static String cookiePrefKey(String domain, String path, String name) {
        return "https://" + domain + path + "|" + name;
    }

    /**
     * Serializes a cookie in the format the app's SerializableCookie expects
     * (name, value, expiresAt, domain, path, secure, httpOnly, hostOnly).
     */
    static String serializedCookie(
            String name,
            String value,
            String domain,
            String path,
            boolean secure,
            boolean httpOnly,
            boolean hostOnly) {
        try {
            JSONObject cookie = new JSONObject();
            cookie.put("name", name);
            cookie.put("value", value);
            cookie.put("expiresAt", JSONObject.NULL);
            cookie.put("domain", domain);
            cookie.put("path", path);
            cookie.put("secure", secure);
            cookie.put("httpOnly", httpOnly);
            cookie.put("hostOnly", hostOnly);
            return cookie.toString();
        } catch (Exception e) {
            throw new IllegalArgumentException("Could not serialize cookie " + name, e);
        }
    }

    /**
     * Reads the signed-in account from a {@code GET /api/bootstrap} body.
     * Returns null when the response has no account (the session is not
     * signed in yet or was rejected). Otherwise picks the membership matching
     * {@code preferredOrganizationId} and falls back to the first membership.
     */
    static Account parseBootstrap(String json, String preferredOrganizationId) {
        if (json == null) {
            return null;
        }
        try {
            JSONObject root = new JSONObject(json);
            JSONObject account = root.optJSONObject("account");
            if (account == null) {
                return null;
            }
            String uuid = account.optString("uuid", "");
            if (uuid.isEmpty()) {
                return null;
            }
            String email = account.optString("email_address", "");
            String organizationId = null;
            String organizationName = "";
            String firstOrganizationId = null;
            String firstName = "";
            JSONArray memberships = account.optJSONArray("memberships");
            if (memberships != null) {
                for (int index = 0; index < memberships.length(); index++) {
                    JSONObject membership = memberships.optJSONObject(index);
                    if (membership == null) {
                        continue;
                    }
                    JSONObject organization = membership.optJSONObject("organization");
                    if (organization == null) {
                        continue;
                    }
                    String id = organization.optString("uuid", "");
                    if (id.isEmpty()) {
                        continue;
                    }
                    String name = organization.optString("name", "");
                    if (firstOrganizationId == null) {
                        firstOrganizationId = id;
                        firstName = name;
                    }
                    if (preferredOrganizationId != null && preferredOrganizationId.equals(id)) {
                        organizationId = id;
                        organizationName = name;
                        break;
                    }
                }
            }
            if (organizationId == null) {
                organizationId = firstOrganizationId;
                organizationName = firstName;
            }
            return new Account(uuid, email, organizationId, organizationName);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Writes the account session that the app's account store, cookie store
     * and account preferences read on start-up.
     */
    static void saveSession(
            Context context,
            Account account,
            String sessionKey,
            String lastActiveOrganizationId) throws IOException {
        if (context == null || account == null || sessionKey == null || sessionKey.isEmpty()) {
            throw new IOException("Incomplete Claude session");
        }
        SharedPreferences appPrefs = context.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE);
        Set<String> known = new LinkedHashSet<>();
        Set<String> savedKnown = appPrefs.getStringSet(KEY_KNOWN_ACCOUNTS, null);
        if (savedKnown != null) {
            known.addAll(savedKnown);
        }
        known.add(account.uuid);
        boolean appSaved = appPrefs.edit()
                .putStringSet(KEY_KNOWN_ACCOUNTS, known)
                .putString(KEY_LAST_ACCOUNT, account.uuid)
                .commit();
        if (!appSaved) {
            throw new IOException("Could not save the Claude account preferences");
        }

        if (account.organizationId != null && !account.organizationId.isEmpty()) {
            SharedPreferences orgPrefs = context.getSharedPreferences(
                    ACCOUNT_PREFS_PREFIX + account.uuid, Context.MODE_PRIVATE);
            boolean orgSaved = orgPrefs.edit()
                    .putString(KEY_SELECTED_ORG, account.organizationId)
                    .commit();
            if (!orgSaved) {
                throw new IOException("Could not save the Claude organization preference");
            }
        }

        SharedPreferences cookiePrefs = context.getSharedPreferences(
                COOKIE_PREFS_PREFIX + account.uuid, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = cookiePrefs.edit();
        editor.putString(
                cookiePrefKey(PRODUCTION_HOST, "/", SESSION_COOKIE),
                serializedCookie(SESSION_COOKIE, sessionKey, PRODUCTION_HOST, "/", true, true, false));
        if (lastActiveOrganizationId != null && !lastActiveOrganizationId.isEmpty()) {
            editor.putString(
                    cookiePrefKey(PRODUCTION_HOST, "/", LAST_ORG_COOKIE),
                    serializedCookie(LAST_ORG_COOKIE, lastActiveOrganizationId, PRODUCTION_HOST, "/",
                            true, false, false));
        }
        if (!editor.commit()) {
            throw new IOException("Could not save the Claude session cookie");
        }
    }

    static Set<String> emptyStringSet() {
        return Collections.emptySet();
    }
}
