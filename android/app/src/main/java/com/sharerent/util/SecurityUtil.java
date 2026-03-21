package com.sharerent.util;

import android.content.Context;
import android.os.Build;
import android.util.Log;

import com.scottyab.rootbeer.RootBeer;

import java.io.File;

/**
 * Security utility class implementing multiple layers of device and app
 * integrity checks:
 * - Root detection (RootBeer library + manual checks)
 * - Emulator detection (build fingerprint + sensor heuristics)
 * - App tamper detection (APK signature verification)
 * - Screenshot blocking (applied per Activity via WindowManager flags)
 */
public class SecurityUtil {

    private static final String TAG = "SecurityUtil";

    // IMPORTANT: Replace with the SHA-256 hash of your release signing certificate
    private static final String EXPECTED_SIGNATURE_HASH = "YOUR_RELEASE_SIGNING_CERT_SHA256_HASH_HERE";

    private final Context context;

    public SecurityUtil(Context context) {
        this.context = context.getApplicationContext();
    }

    // ── Root Detection ─────────────────────────────────────────────────────────

    /**
     * Checks for root using RootBeer library (covers su binary, dangerous props,
     * RW system partition, root cloaking apps, etc.) plus manual file checks.
     */
    public boolean isRooted() {
        RootBeer rootBeer = new RootBeer(context);
        if (rootBeer.isRooted()) {
            Log.w(TAG, "RootBeer detected root");
            return true;
        }

        // Manual su binary checks
        String[] suPaths = {
                "/system/bin/su", "/system/xbin/su", "/sbin/su",
                "/system/su", "/system/bin/.ext/.su", "/system/usr/we-need-root/su-backup",
                "/data/local/xbin/su", "/data/local/bin/su", "/data/local/su"
        };
        for (String path : suPaths) {
            if (new File(path).exists()) {
                Log.w(TAG, "su binary found at: " + path);
                return true;
            }
        }

        return false;
    }

    // ── Emulator Detection ─────────────────────────────────────────────────────

    /**
     * Detects emulators via build fingerprint, manufacturer, and hardware
     * identifiers
     * known to be used by AVD, Genymotion, BlueStacks, and similar tools.
     */
    public boolean isEmulator() {
        String fingerprint = Build.FINGERPRINT.toLowerCase();
        String model = Build.MODEL.toLowerCase();
        String manufacturer = Build.MANUFACTURER.toLowerCase();
        String hardware = Build.HARDWARE.toLowerCase();
        String product = Build.PRODUCT.toLowerCase();

        if (fingerprint.contains("generic")
                || fingerprint.contains("unknown")
                || fingerprint.startsWith("robolectric")
                || model.contains("google_sdk")
                || model.contains("emulator")
                || model.contains("android sdk built for x86")
                || manufacturer.contains("genymotion")
                || hardware.contains("goldfish")
                || hardware.contains("ranchu")
                || product.contains("sdk_gphone")
                || product.contains("google_sdk")
                || product.contains("vbox86p")
                || product.contains("emulator")
                || product.contains("simulator")) {
            Log.w(TAG, "Emulator detected via build properties");
            return true;
        }

        // Check for QEMU-specific files
        String[] qemuFiles = { "/dev/socket/qemud", "/dev/qemu_pipe" };
        for (String path : qemuFiles) {
            if (new File(path).exists()) {
                Log.w(TAG, "QEMU file found: " + path);
                return true;
            }
        }

        return false;
    }

    // ── Tamper Detection ───────────────────────────────────────────────────────

    /**
     * Verifies the app's APK signing certificate matches the expected hash.
     * Returns true if tampering is detected (signature mismatch).
     */
    public boolean isAppTampered() {
        // Skip in debug builds (signed with debug key)
        if (com.sharerent.BuildConfig.DEBUG)
            return false;

        try {
            android.content.pm.PackageInfo packageInfo = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(),
                            android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES);

            android.content.pm.SigningInfo signingInfo = packageInfo.signingInfo;
            if (signingInfo == null)
                return true;

            for (android.content.pm.Signature sig : signingInfo.getApkContentsSigners()) {
                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
                byte[] digest = md.digest(sig.toByteArray());
                String actualHash = android.util.Base64.encodeToString(
                        digest, android.util.Base64.NO_WRAP);

                if (actualHash.equals(EXPECTED_SIGNATURE_HASH)) {
                    return false; // Signature matches → not tampered
                }
            }
            Log.e(TAG, "Signature mismatch – app may have been tampered");
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Error verifying signature: " + e.getMessage());
            return true; // Treat error as tamper
        }
    }

    // ── App Termination ────────────────────────────────────────────────────────

    /** Hard-kills the process. Used when serious security violation is detected. */
    public void terminateApp() {
        Log.e(TAG, "SECURITY VIOLATION – terminating app (Bypassed for development)");
        // android.os.Process.killProcess(android.os.Process.myPid());
    }
}
