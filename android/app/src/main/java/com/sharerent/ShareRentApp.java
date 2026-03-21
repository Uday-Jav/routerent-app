package com.sharerent;

import android.app.Application;
import android.util.Log;
import com.google.android.libraries.places.api.Places;
import com.sharerent.util.NetworkMonitor;
import com.sharerent.util.SecurityUtil;
import com.sharerent.util.SessionManager;
import com.sharerent.util.ThemeManager;

/**
 * Application class – initialised once at app startup.
 * Performs security checks before anything else runs.
 */
public class ShareRentApp extends Application {

    private static final String TAG = "ShareRentApp";
    private static ShareRentApp instance;
    private SessionManager sessionManager;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;

        // ── Security checks run FIRST ──────────────────────────────
        runSecurityChecks();

        // ── Apply saved theme BEFORE any Activity ──────────────────
        ThemeManager.init(this);

        // ── Initialise singletons ──────────────────────────────────
        com.sharerent.util.AnalyticsHelper.init(this);
        sessionManager = new SessionManager(this);
        NetworkMonitor.getInstance(this);

        // ── Initialise Google Places SDK ───────────────────────────
        if (!Places.isInitialized()) {
            Places.initialize(getApplicationContext(), BuildConfig.GOOGLE_MAPS_KEY);
        }
    }

    /**
     * Runs device and app integrity checks at startup.
     * On failure the app logs and (in production) exits.
     */
    private void runSecurityChecks() {
        SecurityUtil security = new SecurityUtil(this);

        if (security.isRooted()) {
            Log.w(TAG, "SECURITY: Rooted device detected");
            // In release builds we terminate; allow in debug for dev convenience
            if (!BuildConfig.DEBUG) {
                security.terminateApp();
                return;
            }
        }

        if (security.isEmulator()) {
            Log.w(TAG, "SECURITY: Emulator detected");
            if (!BuildConfig.DEBUG) {
                security.terminateApp();
                return;
            }
        }

        if (security.isAppTampered()) {
            Log.w(TAG, "SECURITY: App tamper detected – signature mismatch");
            security.terminateApp();
        }
    }

    public static ShareRentApp getInstance() {
        return instance;
    }

    public SessionManager getSessionManager() {
        return sessionManager;
    }
}
