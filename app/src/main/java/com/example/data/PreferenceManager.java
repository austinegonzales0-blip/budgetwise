package com.example.data;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.appcompat.app.AppCompatDelegate;

public class PreferenceManager {

    private static final String PREF_NAME = "budgetwise_prefs";
    private static final String KEY_USER_ID = "logged_in_user_id";
    private static final String KEY_IS_GUEST = "is_guest";
    private static final String KEY_CURRENCY = "currency_code";
    private static final String KEY_DARK_MODE = "dark_mode_setting";
    private static final String KEY_NOTIFICATIONS = "notifications_enabled";
    private static final String KEY_BALANCE_HIDDEN = "balance_hidden";
    private static final String KEY_LAST_SEEN_ALERTS = "last_seen_alerts_hash";

    public static final int THEME_SYSTEM = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_DARK = 2;

    private final SharedPreferences prefs;

    public PreferenceManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean hasActiveSession() {
        return prefs.getLong(KEY_USER_ID, -1L) >= 0L;
    }

    public long getCurrentUserId() {
        return prefs.getLong(KEY_USER_ID, -1L);
    }

    public boolean isGuest() {
        return prefs.getBoolean(KEY_IS_GUEST, false);
    }

    public void setUserSession(long userId, boolean isGuest) {
        prefs.edit()
            .putLong(KEY_USER_ID, userId)
            .putBoolean(KEY_IS_GUEST, isGuest)
            .apply();
    }

    public void clearSession() {
        prefs.edit()
            .putLong(KEY_USER_ID, -1L)
            .putBoolean(KEY_IS_GUEST, false)
            .apply();
    }

    public String getCurrencyCode() {
        return prefs.getString(KEY_CURRENCY, "PHP");
    }

    public void setCurrencyCode(String currencyCode) {
        prefs.edit().putString(KEY_CURRENCY, currencyCode).apply();
    }

    public int getThemeMode() {
        return prefs.getInt(KEY_DARK_MODE, THEME_DARK);
    }

    public void setThemeMode(int mode) {
        prefs.edit().putInt(KEY_DARK_MODE, mode).apply();
        applyThemeMode(mode);
    }

    public static void applyThemeMode(int mode) {
        if (mode == THEME_LIGHT) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if (mode == THEME_DARK) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }

    public boolean areNotificationsEnabled() {
        return prefs.getBoolean(KEY_NOTIFICATIONS, true);
    }

    public void setNotificationsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply();
    }

    public boolean isBalanceHidden() {
        return prefs.getBoolean(KEY_BALANCE_HIDDEN, false);
    }

    public void setBalanceHidden(boolean hidden) {
        prefs.edit().putBoolean(KEY_BALANCE_HIDDEN, hidden).apply();
    }

    public String getLastSeenAlertsSignature() {
        return prefs.getString(KEY_LAST_SEEN_ALERTS, "");
    }

    public void setLastSeenAlertsSignature(String signature) {
        prefs.edit().putString(KEY_LAST_SEEN_ALERTS, signature != null ? signature : "").apply();
    }
}
