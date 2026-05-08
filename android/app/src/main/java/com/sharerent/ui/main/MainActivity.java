package com.sharerent.ui.main;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.messaging.FirebaseMessaging;
import com.razorpay.PaymentData;
import com.razorpay.PaymentResultWithDataListener;
import com.sharerent.R;
import com.sharerent.ShareRentApp;
import com.sharerent.data.remote.ApiClient;
import com.sharerent.data.remote.ShareRentApi;
import com.sharerent.databinding.ActivityMainBinding;
import com.sharerent.notification.NotificationIntents;
import com.sharerent.ui.auth.LoginActivity;
import com.sharerent.ui.wallet.WalletFragment;
import com.sharerent.util.NavigationHelper;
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
        binding.getRoot().post(() -> handleLaunchIntent(getIntent()));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleLaunchIntent(intent);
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
            bottomNav.setOnItemSelectedListener(item -> handleBottomNavSelection(item.getItemId(), false));
            bottomNav.setOnItemReselectedListener(item -> handleBottomNavSelection(item.getItemId(), true));
            navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
                syncBottomNavSelection(destination);
                Log.d(TAG, "Destination changed to " + destination.getId() + " (" + destination.getDisplayName() + ")");
            });
        }
    }

    private boolean handleBottomNavSelection(int destinationId, boolean isReselection) {
        if (destinationId == R.id.navigation_home) {
            return handleHomeNavigation(isReselection);
        }
        return navigateToBottomDestination(destinationId);
    }

    private boolean handleHomeNavigation(boolean isReselection) {
        if (navController == null) {
            return false;
        }

        NavDestination currentDestination = navController.getCurrentDestination();
        int currentDestinationId = currentDestination != null ? currentDestination.getId() : View.NO_ID;
        int currentBottomDestination = resolveBottomNavDestination(currentDestinationId);

        if (currentBottomDestination != R.id.navigation_home) {
            return navigateToBottomDestination(R.id.navigation_home);
        }

        if (currentDestinationId == R.id.navigation_home) {
            if (isReselection) {
                Log.d(TAG, "Home reselected at root; keeping the current HomeFragment state.");
            }
            return true;
        }

        boolean poppedToHome = navController.popBackStack(R.id.navigation_home, false);
        if (!poppedToHome) {
            return navigateToBottomDestination(R.id.navigation_home);
        }
        return true;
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

    private void handleLaunchIntent(@Nullable Intent intent) {
        if (intent == null || navController == null) {
            return;
        }

        String itemId = firstNonBlank(
                intent.getStringExtra(NotificationIntents.EXTRA_ITEM_ID),
                intent.getStringExtra("itemId"));
        String bookingId = firstNonBlank(
                intent.getStringExtra(NotificationIntents.EXTRA_BOOKING_ID),
                intent.getStringExtra("bookingId"),
                intent.getStringExtra("booking_id"));
        String notificationType = firstNonBlank(
                intent.getStringExtra(NotificationIntents.EXTRA_NOTIFICATION_TYPE),
                intent.getStringExtra("notification_type"));

        int destinationId = intent.getIntExtra(NotificationIntents.EXTRA_NAV_DESTINATION_ID, -1);
        if (destinationId == -1 && !isBlank(bookingId)) {
            destinationId = NotificationIntents.resolveMainDestination(notificationType);
        }
        if (!isBlank(itemId)) {
            destinationId = R.id.navigation_item_detail;
        }
        if (destinationId <= 0) {
            return;
        }

        Bundle args = null;
        if (!isBlank(itemId)) {
            args = new Bundle();
            args.putString("itemId", itemId);
        }

        navigateFromIntent(destinationId, args);
        clearNotificationExtras(intent);
    }

    private void navigateFromIntent(int destinationId, @Nullable Bundle args) {
        if (isBottomNavDestination(destinationId)) {
            navigateToBottomDestination(destinationId);
            return;
        }

        Log.d(TAG, "Opening destination from launch intent: " + destinationId);
        NavigationHelper.safeNavigate(navController, destinationId, args);
    }

    private boolean navigateToBottomDestination(int destinationId) {
        if (navController == null) {
            return false;
        }

        NavDestination currentDestination = navController.getCurrentDestination();
        if (currentDestination != null && currentDestination.getId() == destinationId) {
            return true;
        }

        try {
            navController.navigate(destinationId, null, new androidx.navigation.NavOptions.Builder()
                    .setLaunchSingleTop(true)
                    .setRestoreState(true)
                    .setPopUpTo(navController.getGraph().getStartDestinationId(), false, true)
                    .build());
            return true;
        } catch (IllegalArgumentException | IllegalStateException exception) {
            Log.w(TAG, "Bottom-nav navigation failed for " + destinationId, exception);
            return false;
        }
    }

    private void syncBottomNavSelection(@Nullable NavDestination destination) {
        if (destination == null) {
            return;
        }

        int bottomNavDestination = resolveBottomNavDestination(destination.getId());
        if (bottomNavDestination == View.NO_ID) {
            return;
        }

        if (binding.bottomNavigation.getSelectedItemId() != bottomNavDestination) {
            binding.bottomNavigation.getMenu().findItem(bottomNavDestination).setChecked(true);
        }
    }

    private int resolveBottomNavDestination(int destinationId) {
        if (destinationId == R.id.navigation_home
                || destinationId == R.id.navigation_marketplace
                || destinationId == R.id.navigation_item_detail
                || destinationId == R.id.navigation_add_item
                || destinationId == R.id.navigation_org_requests
                || destinationId == R.id.navigation_notifications) {
            return R.id.navigation_home;
        }

        if (destinationId == R.id.navigation_booking) {
            return R.id.navigation_booking;
        }

        if (destinationId == R.id.navigation_routeshare
                || destinationId == R.id.navigation_create_trip
                || destinationId == R.id.navigation_location_search
                || destinationId == R.id.navigation_offer_ride
                || destinationId == R.id.navigation_trip_detail) {
            return R.id.navigation_routeshare;
        }

        if (destinationId == R.id.navigation_wallet) {
            return R.id.navigation_wallet;
        }

        if (destinationId == R.id.navigation_profile
                || destinationId == R.id.navigation_verification
                || destinationId == R.id.navigation_my_items
                || destinationId == R.id.navigation_admin
                || destinationId == R.id.navigation_camera) {
            return R.id.navigation_profile;
        }

        return View.NO_ID;
    }

    private boolean isBottomNavDestination(int destinationId) {
        return destinationId == R.id.navigation_home
                || destinationId == R.id.navigation_booking
                || destinationId == R.id.navigation_routeshare
                || destinationId == R.id.navigation_wallet
                || destinationId == R.id.navigation_profile;
    }

    private void clearNotificationExtras(Intent intent) {
        intent.removeExtra(NotificationIntents.EXTRA_NAV_DESTINATION_ID);
        intent.removeExtra(NotificationIntents.EXTRA_ITEM_ID);
        intent.removeExtra(NotificationIntents.EXTRA_BOOKING_ID);
        intent.removeExtra(NotificationIntents.EXTRA_NOTIFICATION_TYPE);
        intent.removeExtra("itemId");
        intent.removeExtra("bookingId");
        intent.removeExtra("booking_id");
        intent.removeExtra("notification_type");
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (!isBlank(value)) {
                return value;
            }
        }
        return null;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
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
