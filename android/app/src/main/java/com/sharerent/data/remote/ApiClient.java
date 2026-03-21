package com.sharerent.data.remote;

import android.os.Build;
import android.util.Log;

import com.sharerent.BuildConfig;
import com.sharerent.ShareRentApp;
import com.sharerent.util.NetworkErrorUtil;
import com.sharerent.util.NetworkMonitor;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

import okhttp3.CertificatePinner;
import okhttp3.ConnectionSpec;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Singleton Retrofit client with:
 * - TLS-only backend transport
 * - Certificate pinning for the production backend
 * - JWT auth interceptor
 * - Debug logging with sensitive headers redacted
 */
public class ApiClient {

    private static final String TAG = "ApiClient";
    private static final String PROD_API_HOST = "rental-backend-fxa1.onrender.com";
    private static final String PROD_PIN_LEAF = "sha256/IX2/a47sFHkF9jewioc5OzEDzS0dNQjNMCX8PCQ26Pg=";
    private static final String PROD_PIN_INTERMEDIATE = "sha256/kIdp6NNEd8wsugYyyIYFsi1ylMCED3hZbSR8ZFsa/A4=";

    private static Retrofit retrofit;

    private ApiClient() {
    }

    public static Retrofit getInstance() {
        if (retrofit == null) {
            synchronized (ApiClient.class) {
                if (retrofit == null) {
                    String resolvedBaseUrl = resolveBaseUrl();
                    Log.i(TAG, "Using secure backend base URL: " + resolvedBaseUrl);
                    retrofit = new Retrofit.Builder()
                            .baseUrl(resolvedBaseUrl)
                            .client(buildOkHttpClient(resolvedBaseUrl))
                            .addConverterFactory(GsonConverterFactory.create())
                            .build();
                }
            }
        }
        return retrofit;
    }

    private static OkHttpClient buildOkHttpClient(String baseUrl) {
        String host = requirePinnedHost(baseUrl);

        OkHttpClient.Builder builder = new OkHttpClient.Builder()
                .connectTimeout(BuildConfig.DEBUG ? 8 : 20, TimeUnit.SECONDS)
                .readTimeout(BuildConfig.DEBUG ? 12 : 25, TimeUnit.SECONDS)
                .writeTimeout(BuildConfig.DEBUG ? 12 : 25, TimeUnit.SECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .connectionSpecs(Arrays.asList(ConnectionSpec.RESTRICTED_TLS, ConnectionSpec.MODERN_TLS))
                .certificatePinner(buildCertificatePinner(host))
                .addInterceptor(authInterceptor())
                .addInterceptor(sessionTimeoutInterceptor())
                .addInterceptor(analyticsInterceptor())
                .addInterceptor(reliabilityInterceptor());

        if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.redactHeader("Authorization");
            logging.redactHeader("X-Refresh-Token");
            logging.setLevel(HttpLoggingInterceptor.Level.BASIC);
            builder.addInterceptor(logging);
        }

        return builder.build();
    }

    private static Interceptor authInterceptor() {
        return chain -> {
            String token = ShareRentApp.getInstance()
                    .getSessionManager().getAccessToken();
            Request.Builder requestBuilder = chain.request().newBuilder();
            if (token != null) {
                requestBuilder.header("Authorization", "Bearer " + token);
            }
            return chain.proceed(requestBuilder.build());
        };
    }

    private static Interceptor sessionTimeoutInterceptor() {
        return chain -> {
            Response response = chain.proceed(chain.request());
            if (response.code() == 401) {
                ShareRentApp.getInstance().getSessionManager().clearSession();
            }
            return response;
        };
    }

    private static Interceptor analyticsInterceptor() {
        return chain -> {
            Request request = chain.request();
            try {
                Response response = chain.proceed(request);
                if (!response.isSuccessful() && response.code() >= 400) {
                    com.sharerent.util.AnalyticsHelper.getInstance()
                            .logApiFailure(request.url().encodedPath(), response.code(), null);
                }
                return response;
            } catch (IOException e) {
                com.sharerent.util.AnalyticsHelper.getInstance().recordException(e);
                throw e;
            }
        };
    }

    private static Interceptor reliabilityInterceptor() {
        return chain -> {
            Request request = chain.request();
            Response response = null;
            int retryCount = 0;
            int maxRetries = BuildConfig.DEBUG ? 0 : 2;

            while (retryCount <= maxRetries) {
                try {
                    if (!NetworkMonitor.getInstance(ShareRentApp.getInstance()).isCurrentlyConnected()) {
                        throw new UnknownHostException("No internet connection available");
                    }
                    response = chain.proceed(request);
                    if (response.isSuccessful() || response.code() < 500 || retryCount == maxRetries) {
                        return response;
                    }
                    closeQuietly(response);
                    sleepBeforeRetry(retryCount);
                } catch (IOException e) {
                    if (retryCount == maxRetries) {
                        throw remapNetworkException(e);
                    }
                    sleepBeforeRetry(retryCount);
                }
                retryCount++;
            }
            return response;
        };
    }

    private static void sleepBeforeRetry(int retryCount) {
        try {
            Thread.sleep((retryCount + 1L) * 500L);
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
        }
    }

    private static IOException remapNetworkException(IOException exception) {
        String resolvedBaseUrl = resolveBaseUrl();
        if (exception instanceof UnknownHostException
                || exception instanceof SocketTimeoutException
                || exception instanceof ConnectException) {
            String message = NetworkErrorUtil.toUserMessage(exception);
            if (BuildConfig.DEBUG) {
                message += " Backend: " + resolvedBaseUrl;
            }
            return new IOException(message, exception);
        }
        return exception;
    }

    private static void closeQuietly(Response response) {
        if (response != null) {
            response.close();
        }
    }

    public static String getErrorMessage(retrofit2.Response<?> response) {
        try {
            if (response.errorBody() != null) {
                String errorStr = response.errorBody().string();
                com.google.gson.JsonObject json = com.google.gson.JsonParser.parseString(errorStr).getAsJsonObject();
                if (json.has("fieldErrors") && json.get("fieldErrors").isJsonObject()) {
                    com.google.gson.JsonObject fieldErrors = json.getAsJsonObject("fieldErrors");
                    for (java.util.Map.Entry<String, com.google.gson.JsonElement> entry : fieldErrors.entrySet()) {
                        return entry.getValue().getAsString();
                    }
                }
                if (json.has("message")) {
                    return json.get("message").getAsString();
                }
            }
        } catch (Exception e) {
            // fallback
        }
        return "Unknown error occurred";
    }

    public static Integer getRetryAfterSeconds(retrofit2.Response<?> response) {
        if (response == null) {
            return null;
        }

        String retryAfter = response.headers().get("X-RateLimit-Retry-After-Seconds");
        if (retryAfter == null) {
            retryAfter = response.headers().get("Retry-After");
        }
        if (retryAfter == null || retryAfter.trim().isEmpty()) {
            return null;
        }

        try {
            return Integer.parseInt(retryAfter.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public static <T> T createService(Class<T> serviceClass) {
        return getInstance().create(serviceClass);
    }

    private static String resolveBaseUrl() {
        String override = normalizeBaseUrl(BuildConfig.BACKEND_URL_OVERRIDE);
        if (!override.isEmpty()) {
            return requireHttpsBaseUrl(override, "BuildConfig.BACKEND_URL_OVERRIDE");
        }

        String configured = adaptBaseUrlForCurrentDevice(normalizeBaseUrl(BuildConfig.BASE_URL));
        if (!configured.isEmpty()) {
            return configured;
        }

        if (isProbablyEmulator()) {
            String emulatorUrl = adaptBaseUrlForCurrentDevice(normalizeBaseUrl(BuildConfig.EMULATOR_BASE_URL));
            if (!emulatorUrl.isEmpty()) {
                return emulatorUrl;
            }
        }

        String deviceUrl = requireHttpsBaseUrl(normalizeBaseUrl(BuildConfig.DEVICE_BASE_URL), "BuildConfig.DEVICE_BASE_URL");
        if (!deviceUrl.isEmpty()) {
            return deviceUrl;
        }

        throw new IllegalStateException("Backend base URL is not configured.");
    }

    private static String adaptBaseUrlForCurrentDevice(String candidateUrl) {
        if (candidateUrl.isEmpty()) {
            return "";
        }

        if (isAllowedUrl(candidateUrl)) {
            return candidateUrl;
        }

        String secureDeviceUrl = normalizeBaseUrl(BuildConfig.DEVICE_BASE_URL);
        if (isAllowedUrl(secureDeviceUrl)) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Rejected insecure backend URL and fell back to secure hosted backend.");
            }
            return secureDeviceUrl;
        }

        return requireHttpsBaseUrl(candidateUrl, "backend base URL");
    }

    private static String normalizeBaseUrl(String rawUrl) {
        if (rawUrl == null) {
            return "";
        }
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        return trimmed.endsWith("/") ? trimmed : trimmed + "/";
    }

    private static boolean isAllowedUrl(String url) {
        if (url == null) return false;
        String lowerUrl = url.toLowerCase();
        return lowerUrl.startsWith("https://") || (BuildConfig.DEBUG && lowerUrl.startsWith("http://"));
    }

    private static String requireHttpsBaseUrl(String url, String source) {
        if (url == null || url.isEmpty()) {
            return "";
        }
        if (!isAllowedUrl(url)) {
            throw new IllegalStateException(source + " must use HTTPS. Cleartext HTTP is disabled.");
        }
        return url;
    }

    private static String requirePinnedHost(String baseUrl) {
        URI uri = URI.create(requireHttpsBaseUrl(baseUrl, "ApiClient base URL"));
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalStateException("ApiClient base URL host is invalid.");
        }

        if (PROD_API_HOST.equalsIgnoreCase(host)) {
            return PROD_API_HOST;
        }

        if (BuildConfig.DEBUG) {
            Log.w(TAG, "No certificate pins configured for host " + host + ". Falling back to platform TLS validation.");
            return host;
        }

        throw new IllegalStateException("No certificate pins configured for release host: " + host);
    }

    private static CertificatePinner buildCertificatePinner(String host) {
        CertificatePinner.Builder builder = new CertificatePinner.Builder();
        if (PROD_API_HOST.equalsIgnoreCase(host)) {
            builder.add(PROD_API_HOST, PROD_PIN_LEAF)
                    .add(PROD_API_HOST, PROD_PIN_INTERMEDIATE);
        }
        return builder.build();
    }

    private static boolean isProbablyEmulator() {
        String fingerprint = Build.FINGERPRINT != null ? Build.FINGERPRINT.toLowerCase() : "";
        String model = Build.MODEL != null ? Build.MODEL.toLowerCase() : "";
        String manufacturer = Build.MANUFACTURER != null ? Build.MANUFACTURER.toLowerCase() : "";
        String product = Build.PRODUCT != null ? Build.PRODUCT.toLowerCase() : "";
        String hardware = Build.HARDWARE != null ? Build.HARDWARE.toLowerCase() : "";

        return fingerprint.contains("generic")
                || fingerprint.contains("unknown")
                || model.contains("google_sdk")
                || model.contains("emulator")
                || model.contains("android sdk built for x86")
                || manufacturer.contains("genymotion")
                || product.contains("sdk_gphone")
                || product.contains("emulator")
                || product.contains("simulator")
                || hardware.contains("goldfish")
                || hardware.contains("ranchu");
    }
}
