package com.sharerent.util;

import android.content.Context;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.snackbar.Snackbar;

public final class UiFeedback {

    private static final String TAG = "UiFeedback";
    private static final String DEFAULT_ERROR_MESSAGE = "Something went wrong. Please try again.";

    private UiFeedback() {
    }

    public static void showMessage(@Nullable Fragment fragment, @Nullable View anchor, @Nullable String message) {
        String resolvedMessage = normalizeMessage(message);
        if (anchor != null) {
            Snackbar.make(anchor, resolvedMessage, Snackbar.LENGTH_LONG).show();
            return;
        }

        Context context = fragment != null ? fragment.getContext() : null;
        if (context != null) {
            Toast.makeText(context, resolvedMessage, Toast.LENGTH_LONG).show();
            return;
        }

        Log.w(TAG, "Unable to show UI message because no active context exists: " + resolvedMessage);
    }

    public static void showRetry(@Nullable Fragment fragment,
                                 @Nullable View anchor,
                                 @Nullable String message,
                                 @NonNull Runnable retryAction) {
        String resolvedMessage = normalizeMessage(message);
        if (anchor != null) {
            Snackbar.make(anchor, resolvedMessage, Snackbar.LENGTH_INDEFINITE)
                    .setAction("Retry", ignored -> retryAction.run())
                    .show();
            return;
        }

        showMessage(fragment, null, resolvedMessage);
    }

    private static String normalizeMessage(@Nullable String message) {
        if (message == null || message.trim().isEmpty()) {
            return DEFAULT_ERROR_MESSAGE;
        }
        return message.trim();
    }
}
