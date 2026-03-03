package com.sharerent.ui.main;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;

import androidx.appcompat.app.AppCompatActivity;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.sharerent.R;
import com.sharerent.ShareRentApp;
import com.sharerent.databinding.ActivityMainBinding;
import com.sharerent.ui.auth.LoginActivity;
import com.sharerent.util.SessionManager;

/**
 * MainActivity — hosts the bottom navigation and Navigation Component.
 * Shows Admin tab only for admin users.
 */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private NavController navController;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupNavigation();
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Session timeout check
        ShareRentApp.getInstance().getSessionManager().refreshActivity();
        if (ShareRentApp.getInstance().getSessionManager().isSessionTimedOut()) {
            logout();
        }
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
}
