package com.sharerent.data.remote;

import android.os.Build;
import android.util.Log;

import com.sharerent.BuildConfig;
import com.sharerent.ShareRentApp;
import com.sharerent.data.model.AuthResponse;
import com.sharerent.util.NetworkErrorUtil;
import com.sharerent.util.NetworkMonitor;
import com.sharerent.util.SessionManager;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

import okhttp3.Authenticator;
import okhttp3.CertificatePinner;
import okhttp3.ConnectionSpec;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Singleton Retrofit client with:
 * - TLS-only backend transport
 * - Certificate pinning for the production backend
 * - JWT auth interceptor
 * - Refresh-token retry on 401 responses
 * - Debug logging with sensitive headers redacted
 */
public class ApiClient {

    private static final String TAG = "ApiClient";
    private static final String PROD_API_HOST = "rental-backend-fxa1.onrender.com";
    private static final String PROD_PIN_LEAF = "sha256/IX2/a47sFHkF9jewioc5OzEDzS0dNQjNMCX8PCQ26Pg=";
    private static final String PROD_PIN_INTERMEDIATE = "sha256/kIdp6NNEd8wsugYyyIYFsi1ylMCED3hZbSR8ZFsa/A4=";
    private static final String HEADER_AUTHORIZATION = "Authorization";
    private static final String HEADER_DEVICE_ID = "X-Device-Id";
    private static final String HEADER_REFRESH_TOKEN = "X-Refresh-Token";
    private static final String REFRESH_PATH = "/api/v1/auth/refresh";
    private static final Object REFRESH_LOCK = new Object();

    private static Retrofit retrofit;
    private static Retrofit refreshRetrofit;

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
        OkHttpClient.Builder builder = newBaseOkHttpClientBuilder(baseUrl)
                .addInterceptor(sessionHeaderInterceptor())
                .addInterceptor(analyticsInterceptor())
                .addInterceptor(reliabilityInterceptor())
                .authenticator(refreshAuthenticator(baseUrl));

        maybeAddLogging(builder);
        return builder.build();
    }

    private static OkHttpClient buildRefreshOkHttpClient(String baseUrl) {
        OkHttpClient.Builder builder = newBaseOkHttpClientBuilder(baseUrl);
        maybeAddLogging(builder);
        return builder.build();
    }

    private static OkHttpClient.Builder newBaseOkHttpClientBuilder(String baseUrl) {
        String host = requirePinnedHost(baseUrl);

        return new OkHttpClient.Builder()
                .connectTimeout(BuildConfig.DEBUG ? 8 : 20, TimeUnit.SECONDS)
                .readTimeout(BuildConfig.DEBUG ? 12 : 25, TimeUnit.SECONDS)
                .writeTimeout(BuildConfig.DEBUG ? 12 : 25, TimeUnit.SECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .connectionSpecs(BuildConfig.DEBUG
                        ? Arrays.asList(ConnectionSpec.RESTRICTED_TLS, ConnectionSpec.MODERN_TLS, ConnectionSpec.CLEARTEXT)
                        : Arrays.asList(ConnectionSpec.RESTRICTED_TLS, ConnectionSpec.MODERN_TLS))
                .certificatePinner(buildCertificatePinner(host));
    }

    private static void maybeAddLogging(OkHttpClient.Builder builder) {
        if (!BuildConfig.DEBUG) {
            return;
        }

        HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
        logging.redactHeader(HEADER_AUTHORIZATION);
        logging.redactHeader(HEADER_REFRESH_TOKEN);
        logging.redactHeader(HEADER_DEVICE_ID);
        logging.setLevel(HttpLoggingInterceptor.Level.BODY);
        builder.addInterceptor(logging);
    }

    private static Interceptor sessionHeaderInterceptor() {
        return chain -> {
            SessionManager sessionManager = ShareRentApp.getInstance().getSessionManager();
            Request original = chain.request();
            Request.Builder requestBuilder = original.newBuilder()
                    .header(HEADER_DEVICE_ID, sessionManager.getOrCreateDeviceId());

            String accessToken = sessionManager.getAccessToken();
            if (accessToken != null && !accessToken.isBlank()) {
                requestBuilder.header(HEADER_AUTHORIZATION, "Bearer " + accessToken);
            }

            String refreshToken = sessionManager.getRefreshToken();
            if (refreshToken != null && !refreshToken.isBlank()) {
                requestBuilder.header(HEADER_REFRESH_TOKEN, refreshToken);
            }

            return chain.proceed(requestBuilder.build());
        };
    }

    private static Authenticator refreshAuthenticator(String baseUrl) {
        return new Authenticator() {
            @Override
            public Request authenticate(Route route, Response response) {
                Request originalRequest = response.request();
                if (!isEligibleForRefresh(originalRequest, response)) {
                    return null;
                }

                SessionManager sessionManager = ShareRentApp.getInstance().getSessionManager();
                String refreshToken = sessionManager.getRefreshToken();
                if (refreshToken == null || refreshToken.isBlank()) {
                    return null;
                }

                String requestAccessToken = extractBearerToken(originalRequest.header(HEADER_AUTHORIZATION));
                synchronized (REFRESH_LOCK) {
                    String currentAccessToken = sessionManager.getAccessToken();
                    if (currentAccessToken != null
                            && !currentAccessToken.isBlank()
                            && requestAccessToken != null
                            && !requestAccessToken.equals(currentAccessToken)) {
                        return rebuildAuthenticatedRequest(originalRequest, sessionManager, currentAccessToken);
                    }

                    AuthResponse refreshedSession = executeRefresh(baseUrl, sessionManager);
                    if (refreshedSession == null || refreshedSession.accessToken == null || refreshedSession.accessToken.isBlank()) {
                        return null;
                    }

                    return rebuildAuthenticatedRequest(originalRequest, sessionManager, refreshedSession.accessToken);
                }
            }
        };
    }

    private static boolean isEligibleForRefresh(Request request, Response response) {
        if (request == null || response == null) {
            return false;
        }
        if (response.code() != 401) {
            return false;
        }
        if (request.header(HEADER_AUTHORIZATION) == null) {
            return false;
        }
        if (REFRESH_PATH.equals(request.url().encodedPath())) {
            return false;
        }
        return responseCount(response) < 2;
    }

    private static int responseCount(Response response) {
        int count = 1;
        while ((response = response.priorResponse()) != null) {
            count++;
        }
        return count;
    }

    private static Request rebuildAuthenticatedRequest(
            Request originalRequest,
            SessionManager sessionManager,
            String accessToken) {
        Request.Builder requestBuilder = originalRequest.newBuilder()
                .header(HEADER_AUTHORIZATION, "Bearer " + accessToken)
                .header(HEADER_DEVICE_ID, sessionManager.getOrCreateDeviceId());

        String refreshToken = sessionManager.getRefreshToken();
        if (refreshToken != null && !refreshToken.isBlank()) {
            requestBuilder.header(HEADER_REFRESH_TOKEN, refreshToken);
        }

        return requestBuilder.build();
    }

    private static AuthResponse executeRefresh(String baseUrl, SessionManager sessionManager) {
        String refreshToken = sessionManager.getRefreshToken();
        if (refreshToken == null || refreshToken.isBlank()) {
            return null;
        }

        String deviceId = sessionManager.getOrCreateDeviceId();
        try {
            retrofit2.Response<AuthResponse> response = getRefreshRetrofit(baseUrl)
                    .create(ShareRentApi.class)
                    .refreshToken(refreshToken, deviceId)
                    .execute();

            if (!response.isSuccessful() || response.body() == null) {
                if (response.code() == 400 || response.code() == 401 || response.code() == 403) {
                    sessionManager.clearSession();
                }
                Log.w(TAG, "Refresh token request failed with status " + response.code());
                return null;
            }

            AuthResponse authResponse = response.body();
            if (authResponse.accessToken == null || authResponse.accessToken.isBlank()
                    || authResponse.refreshToken == null || authResponse.refreshToken.isBlank()) {
                Log.w(TAG, "Refresh token request returned an incomplete auth payload.");
                return null;
            }

            sessionManager.saveAuthSession(authResponse, sessionManager.getPhone());
            return authResponse;
        } catch (IOException e) {
            Log.w(TAG, "Refresh token request failed", e);
            return null;
        }
    }

    private static Retrofit getRefreshRetrofit(String baseUrl) {
        if (refreshRetrofit == null) {
            synchronized (ApiClient.class) {
                if (refreshRetrofit == null) {
                    refreshRetrofit = new Retrofit.Builder()
                            .baseUrl(baseUrl)
                            .client(buildRefreshOkHttpClient(baseUrl))
                            .addConverterFactory(GsonConverterFactory.create())
                            .build();
                }
            }
        }
        return refreshRetrofit;
    }

    private static String extractBearerToken(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            return null;
        }
        String token = authorizationHeader.substring(7).trim();
        return token.isEmpty() ? null : token;
    }

    private static Interceptor analyticsInterceptor() {
        return chain -> {
            Request request = chain.request();
            try {
                Response response = chain.proceed(request);
                if (!response.isSuccessful() && response.code() >= 400) {
                    Log.w(TAG, "API failure " + request.method() + " " + request.url().encodedPath() + " -> " + response.code());
                    com.sharerent.util.AnalyticsHelper.getInstance()
                            .logApiFailure(request.url().encodedPath(), response.code(), null);
                }
                return response;
            } catch (IOException e) {
                Log.e(TAG, "API transport failure for " + request.method() + " " + request.url().encodedPath(), e);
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
        int code = response != null ? response.code() : 0;
        try {
            if (response.errorBody() != null) {
                String errorStr = response.errorBody().string();
                String trimmed = errorStr != null ? errorStr.trim() : "";
                if (!trimmed.isEmpty()) {
                    if (trimmed.startsWith("{")) {
                        com.google.gson.JsonObject json = com.google.gson.JsonParser.parseString(trimmed).getAsJsonObject();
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

                    String lowered = trimmed.toLowerCase(java.util.Locale.US);
                    if (!lowered.startsWith("<!doctype html") && !lowered.startsWith("<html")) {
                        return trimmed.length() > 180 ? trimmed.substring(0, 180).trim() : trimmed;
                    }
                }
            }
        } catch (Exception e) {
            // fallback
        }

        if (code == 502 || code == 503 || code == 504) {
            return "Backend is unavailable right now (HTTP " + code + "). Check the Render deployment and startup logs.";
        }
        if (code >= 400) {
            return "Request failed (HTTP " + code + ").";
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
