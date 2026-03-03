package com.sharerent.util;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * ThemeManager — Centralized dark/light theme state management.
 *
 * Call {@link #init(Context)} once from Application.onCreate() so the correct
 * theme mode is applied <b>before</b> any Activity is created.
 *
 * UI components read colors from {@code @color/} tokens which automatically
 * resolve to values/ (light) or values-night/ (dark) based on the mode set
 * here.
 */
public final class ThemeManager {

    private static final String PREFS_NAME = "routerent_theme";
    private static final String KEY_DARK_MODE = "is_dark_mode";

    private static SharedPreferences prefs;

    private ThemeManager() {
        /* singleton utility */ }

    /**
     * Must be called in Application.onCreate() to restore saved theme
     * before any Activity inflates its views.
     */
    public static void init(Context appContext) {
        prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        applyTheme(isDarkMode());
    }

    /** Returns true if dark mode is active (default = true for first install). */
    public static boolean isDarkMode() {
        return prefs.getBoolean(KEY_DARK_MODE, true);
    }

    /** Toggles between dark and light themes globally. */
    public static void toggle() {
        setDarkMode(!isDarkMode());
    }

    /** Sets dark mode on/off and persists the choice. */
    public static void setDarkMode(boolean dark) {
        prefs.edit().putBoolean(KEY_DARK_MODE, dark).apply();
        applyTheme(dark);
    }

    private static void applyTheme(boolean dark) {
        AppCompatDelegate.setDefaultNightMode(
                dark ? AppCompatDelegate.MODE_NIGHT_YES
                        : AppCompatDelegate.MODE_NIGHT_NO);
    }
}
