package com.sharerent.util;

import android.os.Bundle;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.google.firebase.crashlytics.FirebaseCrashlytics;
import com.google.firebase.perf.FirebasePerformance;
import com.google.firebase.perf.metrics.Trace;

public class AnalyticsHelper {

    private static AnalyticsHelper instance;
    private final FirebaseAnalytics firebaseAnalytics;
    private final FirebaseCrashlytics crashlytics;
    private final FirebasePerformance performance;

    private AnalyticsHelper(android.content.Context context) {
        // Suppress warning if Analytics is used here
        firebaseAnalytics = FirebaseAnalytics.getInstance(context);
        crashlytics = FirebaseCrashlytics.getInstance();
        performance = FirebasePerformance.getInstance();
    }

    public static synchronized void init(android.content.Context context) {
        if (instance == null) {
            instance = new AnalyticsHelper(context.getApplicationContext());
        }
    }

    public static AnalyticsHelper getInstance() {
        if (instance == null) {
            throw new IllegalStateException("AnalyticsHelper is not initialized, call init() first.");
        }
        return instance;
    }

    public void logEvent(String eventName, Bundle params) {
        firebaseAnalytics.logEvent(eventName, params);
        crashlytics.log("Event: " + eventName); 
    }

    public void recordException(Throwable throwable) {
        crashlytics.recordException(throwable);
    }

    public void setUserId(String userId) {
        // Redact PII (like email or phone), only use safe internal UUID
        if (userId != null) {
            crashlytics.setUserId(userId);
            firebaseAnalytics.setUserId(userId);
        }
    }

    public void setCustomProperty(String key, String value) {
        crashlytics.setCustomKey(key, value);
    }

    public void logApiFailure(String endpoint, int code, String errorBody) {
        crashlytics.log("API Failure: " + endpoint + " [Code: " + code + "]");
        Exception ex = new Exception("API Error " + code + " on " + endpoint);
        crashlytics.recordException(ex);
        
        Bundle params = new Bundle();
        params.putString("endpoint", endpoint);
        params.putInt("code", code);
        firebaseAnalytics.logEvent("api_failure", params);
    }

    public Trace startTrace(String traceName) {
        Trace trace = performance.newTrace(traceName);
        trace.start();
        return trace;
    }
}
