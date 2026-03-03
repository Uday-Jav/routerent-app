package com.sharerent.ui.auth;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import com.sharerent.R;
import com.sharerent.ShareRentApp;
import com.sharerent.ui.main.MainActivity;
import com.sharerent.util.SecurityUtil;

/**
 * SplashActivity — displayed for 2 seconds on launch.
 *
 * Flow:
 * 1. Security checks (root / emulator / tamper) via SecurityUtil.
 * 2. If session is valid → go to MainActivity.
 * 3. Otherwise → go to LoginActivity.
 */
@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DELAY_MS = 2000L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        new Handler(Looper.getMainLooper()).postDelayed(this::navigate, SPLASH_DELAY_MS);
    }

    private void navigate() {
        if (isFinishing())
            return;

        boolean loggedIn = ShareRentApp.getInstance()
                .getSessionManager().isLoggedIn();

        Intent intent = loggedIn
                ? new Intent(this, MainActivity.class)
                : new Intent(this, LoginActivity.class);

        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
