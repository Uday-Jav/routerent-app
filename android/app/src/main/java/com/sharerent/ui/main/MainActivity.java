package com.sharerent.ui.main;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.messaging.FirebaseMessaging;
import com.razorpay.PaymentData;
import com.razorpay.PaymentResultWithDataListener;
import com.sharerent.R;
import com.sharerent.ShareRentApp;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.databinding.ActivityMainBinding;
import com.sharerent.ui.auth.LoginActivity;
import com.sharerent.ui.wallet.WalletFragment;
import com.sharerent.util.SessionManager;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * MainActivity - hosts the bottom navigation and Navigation Component.
 * Shows Admin tab only for admin users.
 */
public class MainActivity extends AppCompatActivity implements PaymentResultWithDataListener {

    private static final String TAG = "MainActivity";
    private ActivityMainBinding binding;
    private NavController navController;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupNavigation();
        syncPushToken();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (ShareRentApp.getInstance().getSessionManager().isSessionTimedOut()) {
            logout();
            return;
        }
        ShareRentApp.getInstance().getSessionManager().refreshActivity();
    }

    private void setupNavigation() {
        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);

        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            BottomNavigationView bottomNav = binding.bottomNavigation;
            NavigationUI.setupWithNavController(bottomNav, navController);
        }
    }

    private void logout() {
        ShareRentApp.getInstance().getSessionManager().clearSession();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void syncPushToken() {
        SessionManager sessionManager = ShareRentApp.getInstance().getSessionManager();
        String accessToken = sessionManager.getAccessToken();
        if (accessToken == null || accessToken.isBlank()) {
            return;
        }

        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token -> {
            if (token == null || token.isBlank()) {
                return;
            }

            Map<String, String> body = new HashMap<>();
            body.put("deviceToken", token);

            ShareRentApi api = ApiClient.createService(ShareRentApi.class);
            api.updateDeviceToken(body).enqueue(new Callback<Map<String, String>>() {
                @Override
                public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {
                    if (!response.isSuccessful()) {
                        Log.w(TAG, "Push token sync failed with status " + response.code());
                    }
                }

                @Override
                public void onFailure(Call<Map<String, String>> call, Throwable t) {
                    Log.w(TAG, "Push token sync failed", t);
                }
            });
        });
    }

    @Override
    public void onPaymentSuccess(String razorpayPaymentId, PaymentData paymentData) {
        WalletFragment walletFragment = findWalletFragment();
        if (walletFragment != null) {
            walletFragment.handlePaymentSuccess(razorpayPaymentId, paymentData);
            return;
        }
        Log.w(TAG, "Razorpay success callback received without an active WalletFragment");
    }

    @Override
    public void onPaymentError(int code, String response, PaymentData paymentData) {
        WalletFragment walletFragment = findWalletFragment();
        if (walletFragment != null) {
            walletFragment.handlePaymentError(code, response, paymentData);
            return;
        }
        Log.w(TAG, "Razorpay error callback received without an active WalletFragment");
    }

    private WalletFragment findWalletFragment() {
        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment == null) {
            return null;
        }

        Fragment currentFragment = navHostFragment.getChildFragmentManager().getPrimaryNavigationFragment();
        if (currentFragment instanceof WalletFragment walletFragment) {
            return walletFragment;
        }
        return null;
    }
}
