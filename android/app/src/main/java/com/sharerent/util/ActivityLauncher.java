package com.sharerent.util;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

public final class ActivityLauncher {

    private static final String TAG = "ActivityLauncher";

    private ActivityLauncher() {
    }

    public static boolean canLaunch(@Nullable Fragment fragment,
                                    @Nullable Intent intent,
                                    @Nullable String launchName,
                                    @Nullable String fallbackMessage) {
        if (fragment == null || !fragment.isAdded() || fragment.getContext() == null) {
            Log.w(TAG, "Launch skipped because fragment is not attached: " + safeLaunchName(launchName));
            return false;
        }
        if (intent == null) {
            UiFeedback.showMessage(fragment, fragment.getView(), fallbackMessage);
            Log.w(TAG, "Launch skipped because intent is null: " + safeLaunchName(launchName));
            return false;
        }

        PackageManager packageManager = fragment.requireContext().getPackageManager();
        if (intent.resolveActivity(packageManager) == null) {
            UiFeedback.showMessage(fragment, fragment.getView(), fallbackMessage);
            Log.w(TAG, "Launch skipped because no activity can handle " + safeLaunchName(launchName));
            return false;
        }
        return true;
    }

    public static boolean safeStartActivity(@Nullable Fragment fragment,
                                            @Nullable Intent intent,
                                            @Nullable String launchName,
                                            @Nullable String fallbackMessage) {
        if (!canLaunch(fragment, intent, launchName, fallbackMessage)) {
            return false;
        }

        try {
            Log.d(TAG, "Starting " + safeLaunchName(launchName));
            fragment.startActivity(intent);
            return true;
        } catch (RuntimeException exception) {
            Log.e(TAG, "Failed to start " + safeLaunchName(launchName), exception);
            UiFeedback.showMessage(fragment, fragment.getView(), fallbackMessage);
            try {
                AnalyticsHelper.getInstance().recordException(exception);
            } catch (IllegalStateException ignored) {
                Log.w(TAG, "AnalyticsHelper not initialized while recording activity launch failure.");
            }
            return false;
        }
    }

    @NonNull
    private static String safeLaunchName(@Nullable String launchName) {
        return launchName == null || launchName.trim().isEmpty() ? "activity" : launchName.trim();
    }
}
