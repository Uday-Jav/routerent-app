package com.sharerent.data.remote;

import android.os.Build;
import android.util.Log;

import com.sharerent.BuildConfig;
import com.sharerent.ShareRentApp;
import com.sharerent.util.NetworkErrorUtil;
import com.sharerent.util.NetworkMonitor;

import okhttp3.CertificatePinner;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeUnit;

/**
 * Singleton Retrofit client with:
 * - SSL Certificate Pinning (blocks MITM attacks)
 * - JWT Auth interceptor (auto-attaches Bearer token)
 * - Logging (debug only)
 * - 30s connect / read / write timeouts
 */
public class ApiClient {

    private static final String TAG = "ApiClient";
    private static Retrofit retrofit;

    // ── SSL Certificate Pins ────────────────────────────────────────────────────
    // Generate from: openssl s_client -connect api.sharerent.in:443 | openssl x509
    // -pubkey -noout | openssl pkey -pubin -outform der | openssl dgst -sha256
    // -binary | base64
    // Add a BACKUP pin in case of cert rotation
    private static final String SSL_PIN_PRIMARY = "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";
    private static final String SSL_PIN_BACKUP = "sha256/BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB=";
    private static final String API_HOST = "api.sharerent.in";

    private ApiClient() {
    }

    public static Retrofit getInstance() {
        if (retrofit == null) {
            synchronized (ApiClient.class) {
                if (retrofit == null) {
                    String resolvedBaseUrl = resolveBaseUrl();
                    Log.i(TAG, "Using backend base URL: " + resolvedBaseUrl);
                    retrofit = new Retrofit.Builder()
                            .baseUrl(resolvedBaseUrl)
                            .client(buildOkHttpClient())
                            .addConverterFactory(GsonConverterFactory.create())
                            .build();
                }
            }
        }
        return retrofit;
    }

    private static OkHttpClient buildOkHttpClient() {
        OkHttpClient.Builder builder = new OkHttpClient.Builder()
                .connectTimeout(BuildConfig.DEBUG ? 8 : 20, TimeUnit.SECONDS)
                .readTimeout(BuildConfig.DEBUG ? 12 : 25, TimeUnit.SECONDS)
                .writeTimeout(BuildConfig.DEBUG ? 12 : 25, TimeUnit.SECONDS)
                .addInterceptor(authInterceptor())
                .addInterceptor(sessionTimeoutInterceptor())
                .addInterceptor(reliabilityInterceptor());

        // SSL pinning only in release builds
        if (!BuildConfig.DEBUG) {
            builder.certificatePinner(new CertificatePinner.Builder()
                    .add(API_HOST, SSL_PIN_PRIMARY)
                    .add(API_HOST, SSL_PIN_BACKUP)
                    .build());
        }

        // HTTP logging in debug builds only
        if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BODY);
            builder.addInterceptor(logging);
        }

        return builder.build();
    }

    /** Attaches the JWT Bearer token to every authenticated request. */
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

    /** Intercepts 401 responses and clears session (forces re-login). */
    private static Interceptor sessionTimeoutInterceptor() {
        return chain -> {
            Response response = chain.proceed(chain.request());
            if (response.code() == 401) {
                // Clear state on separate thread or via main loop to avoid blocking interceptor
                ShareRentApp.getInstance().getSessionManager().clearSession();
            }
            return response;
        };
    }

    /** Handles retries for transient network errors (503, 504, IOException). */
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
                if (isLocalOnlyUrl(resolvedBaseUrl) && !isProbablyEmulator()) {
                    message += ". Real devices cannot use localhost, 127.0.0.1, or 10.0.2.2. "
                            + "Use a LAN IP or the hosted backend.";
                }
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

    /** Utility to parse error message from backend JSON response. */
    public static String getErrorMessage(retrofit2.Response<?> response) {
        try {
            if (response.errorBody() != null) {
                String errorStr = response.errorBody().string();
                com.google.gson.JsonObject json = com.google.gson.JsonParser.parseString(errorStr).getAsJsonObject();
                if (json.has("message")) {
                    return json.get("message").getAsString();
                }
            }
        } catch (Exception e) {
            // fallback
        }
        return "Unknown error occurred";
    }

    public static <T> T createService(Class<T> serviceClass) {
        return getInstance().create(serviceClass);
    }

    private static String resolveBaseUrl() {
        String override = adaptBaseUrlForCurrentDevice(normalizeBaseUrl(BuildConfig.BACKEND_URL_OVERRIDE));
        if (!override.isEmpty()) {
            return override;
        }

        String configured = adaptBaseUrlForCurrentDevice(normalizeBaseUrl(BuildConfig.BASE_URL));
        if (!configured.isEmpty()) {
            return configured;
        }

        if (isProbablyEmulator()) {
            String emulatorUrl = normalizeBaseUrl(BuildConfig.EMULATOR_BASE_URL);
            if (!emulatorUrl.isEmpty()) {
                return emulatorUrl;
            }
        }

        String deviceUrl = normalizeBaseUrl(BuildConfig.DEVICE_BASE_URL);
        if (!deviceUrl.isEmpty()) {
            return deviceUrl;
        }

        throw new IllegalStateException("Backend base URL is not configured.");
    }

    private static String adaptBaseUrlForCurrentDevice(String candidateUrl) {
        if (candidateUrl.isEmpty()) {
            return "";
        }

        if (!isLocalOnlyUrl(candidateUrl)) {
            return candidateUrl;
        }

        if (isProbablyEmulator()) {
            if (candidateUrl.contains("127.0.0.1") || candidateUrl.contains("localhost")) {
                String emulatorUrl = normalizeBaseUrl(BuildConfig.EMULATOR_BASE_URL);
                if (!emulatorUrl.isEmpty()) {
                    return emulatorUrl;
                }
            }
            return candidateUrl;
        }

        String deviceUrl = normalizeBaseUrl(BuildConfig.DEVICE_BASE_URL);
        if (!deviceUrl.isEmpty() && !isLocalOnlyUrl(deviceUrl)) {
            return deviceUrl;
        }

        return candidateUrl;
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

    private static boolean isLocalOnlyUrl(String url) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        String normalized = url.toLowerCase();
        return normalized.contains("10.0.2.2")
                || normalized.contains("127.0.0.1")
                || normalized.contains("localhost");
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
