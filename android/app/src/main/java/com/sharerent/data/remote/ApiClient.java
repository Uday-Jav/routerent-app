package com.sharerent.data.remote;

import com.sharerent.BuildConfig;
import com.sharerent.ShareRentApp;

import okhttp3.CertificatePinner;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Singleton Retrofit client with:
 * - SSL Certificate Pinning (blocks MITM attacks)
 * - JWT Auth interceptor (auto-attaches Bearer token)
 * - Logging (debug only)
 * - 30s connect / read / write timeouts
 */
public class ApiClient {

    private static Retrofit retrofit;
    private static final String BASE_URL = BuildConfig.BASE_URL + "/";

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
                    retrofit = new Retrofit.Builder()
                            .baseUrl(BASE_URL)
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
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .addInterceptor(authInterceptor())
                .addInterceptor(sessionTimeoutInterceptor());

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
                ShareRentApp.getInstance().getSessionManager().clearSession();
                // The activity layer listens to SessionManager and redirects to login
            }
            return response;
        };
    }

    public static <T> T createService(Class<T> serviceClass) {
        return getInstance().create(serviceClass);
    }
}
