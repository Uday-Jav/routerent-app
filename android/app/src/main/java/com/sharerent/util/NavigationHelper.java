package com.sharerent.util;

import android.os.Bundle;
import android.util.Log;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.NavGraph;
import androidx.navigation.NavOptions;
import androidx.navigation.Navigation;

public final class NavigationHelper {

    private static final String TAG = "NavigationHelper";

    private NavigationHelper() {
    }

    public static boolean safeNavigate(View view, int destinationId) {
        return safeNavigate(view, destinationId, null, "view");
    }

    public static boolean safeNavigate(View view, int destinationId, @Nullable Bundle args) {
        return safeNavigate(view, destinationId, args, "view");
    }

    public static boolean safeNavigate(View view, int destinationId, @Nullable Bundle args, @Nullable String source) {
        try {
            return safeNavigate(Navigation.findNavController(view), destinationId, args, source);
        } catch (IllegalStateException exception) {
            logNavigationFailure(source, destinationId, "view detached", exception);
            return false;
        }
    }

    public static boolean safeNavigate(@Nullable NavController navController, int destinationId, @Nullable Bundle args) {
        return safeNavigate(navController, destinationId, args, "navController");
    }

    public static boolean safeNavigate(@Nullable Fragment fragment, int destinationId) {
        return safeNavigate(fragment, destinationId, null, fragment != null ? fragment.getClass().getSimpleName() : "fragment");
    }

    public static boolean safeNavigate(@Nullable Fragment fragment, int destinationId, @Nullable Bundle args) {
        return safeNavigate(fragment, destinationId, args, fragment != null ? fragment.getClass().getSimpleName() : "fragment");
    }

    public static boolean safeNavigate(@Nullable Fragment fragment,
                                       int destinationId,
                                       @Nullable Bundle args,
                                       @Nullable String source) {
        if (fragment == null || !fragment.isAdded()) {
            logNavigationFailure(source, destinationId, "fragment not attached", null);
            return false;
        }

        View view = fragment.getView();
        if (view == null) {
            logNavigationFailure(source, destinationId, "fragment view is null", null);
            return false;
        }

        return safeNavigate(view, destinationId, args, source);
    }

    public static boolean safeNavigate(@Nullable NavController navController,
                                       int destinationId,
                                       @Nullable Bundle args,
                                       @Nullable String source) {
        if (navController == null || navController.getCurrentDestination() == null) {
            logNavigationFailure(source, destinationId, "navController unavailable", null);
            return false;
        }

        NavDestination currentDestination = navController.getCurrentDestination();
        boolean isAction = currentDestination.getAction(destinationId) != null;
        boolean isDestination = isDestinationInGraph(navController.getGraph(), destinationId);

        if (!isAction && !isDestination) {
            logNavigationFailure(source, destinationId, "destination/action not found from current graph", null);
            return false;
        }
        if (!isAction && currentDestination.getId() == destinationId) {
            Log.d(TAG, "Navigation skipped from " + safeSource(source) + " because destination is already active: "
                    + describeDestination(navController, destinationId));
            return false;
        }

        try {
            Log.d(TAG, "Navigating from " + safeSource(source) + " to " + describeDestination(navController, destinationId));
            navController.navigate(destinationId, args, new NavOptions.Builder()
                    .setLaunchSingleTop(true)
                    .build());
            return true;
        } catch (IllegalArgumentException | IllegalStateException exception) {
            logNavigationFailure(source, destinationId, "navigate() rejected request", exception);
            return false;
        }
    }

    private static boolean isDestinationInGraph(@Nullable NavGraph navGraph, int destinationId) {
        return navGraph != null && navGraph.findNode(destinationId) != null;
    }

    private static String describeDestination(@Nullable NavController navController, int destinationId) {
        if (navController == null) {
            return String.valueOf(destinationId);
        }

        NavDestination destination = navController.getGraph().findNode(destinationId);
        if (destination == null) {
            return String.valueOf(destinationId);
        }

        CharSequence label = destination.getLabel();
        return label != null ? label.toString() + " (" + destinationId + ")" : String.valueOf(destinationId);
    }

    private static void logNavigationFailure(@Nullable String source,
                                             int destinationId,
                                             @NonNull String reason,
                                             @Nullable Throwable throwable) {
        if (throwable == null) {
            Log.w(TAG, "Navigation skipped from " + safeSource(source) + " to " + destinationId + ": " + reason);
            return;
        }
        Log.w(TAG, "Navigation skipped from " + safeSource(source) + " to " + destinationId + ": " + reason, throwable);
    }

    private static String safeSource(@Nullable String source) {
        return source == null || source.trim().isEmpty() ? "unknown" : source.trim();
    }
}
