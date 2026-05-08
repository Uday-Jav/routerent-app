package com.sharerent.ui.auth;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

import com.sharerent.R;
import com.sharerent.ShareRentApp;
import com.sharerent.ui.main.MainActivity;

@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_ANIMATION_MS = 1200L;
    private boolean hasNavigated;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        playSplashAnimation();
    }

    private void playSplashAnimation() {
        ImageView logoView = findViewById(R.id.ivLogo);
        View appNameView = findViewById(R.id.tvAppName);
        View taglineView = findViewById(R.id.tvTagline);

        if (logoView == null) {
            navigate();
            return;
        }

        float startOffset = -dpToPx(84);
        logoView.setAlpha(0f);
        logoView.setScaleX(0.8f);
        logoView.setScaleY(0.8f);
        logoView.setTranslationY(startOffset);

        if (appNameView != null) {
            appNameView.setAlpha(0f);
            appNameView.setTranslationY(startOffset);
            appNameView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(150L)
                    .setDuration(700L)
                    .setInterpolator(new AccelerateDecelerateInterpolator())
                    .start();
        }
        if (taglineView != null) {
            taglineView.setAlpha(0f);
            taglineView.setTranslationY(startOffset);
            taglineView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(260L)
                    .setDuration(700L)
                    .setInterpolator(new AccelerateDecelerateInterpolator())
                    .start();
        }

        logoView.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .setDuration(SPLASH_ANIMATION_MS)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(this::navigate)
                .start();
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private void navigate() {
        if (hasNavigated || isFinishing()) {
            return;
        }
        hasNavigated = true;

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
