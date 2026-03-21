package com.sharerent.util;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

/**
 * Converts raw networking failures into consistent user-facing copy.
 */
public final class NetworkErrorUtil {

    private NetworkErrorUtil() {
    }

    public static boolean isOffline(Throwable throwable) {
        return throwable instanceof UnknownHostException
                || throwable instanceof ConnectException
                || throwable instanceof SocketTimeoutException;
    }

    public static String toUserMessage(Throwable throwable) {
        if (throwable == null) {
            return "We could not reach ShareRent right now. Please try again.";
        }
        if (throwable instanceof UnknownHostException) {
            return "We could not reach ShareRent. Check your internet connection and retry.";
        }
        if (throwable instanceof SocketTimeoutException) {
            return "The connection is taking too long. Please retry in a moment.";
        }
        if (throwable instanceof ConnectException) {
            return "ShareRent is temporarily unavailable. Please retry shortly.";
        }
        if (throwable instanceof IOException && throwable.getMessage() != null) {
            return throwable.getMessage();
        }
        if (throwable.getMessage() != null && !throwable.getMessage().trim().isEmpty()) {
            return throwable.getMessage().trim();
        }
        return "We could not reach ShareRent right now. Please try again.";
    }
}
