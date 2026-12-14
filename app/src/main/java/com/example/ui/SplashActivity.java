package com.example.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.animation.OvershootInterpolator;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.data.PreferenceManager;
import com.example.databinding.ActivitySplashBinding;

public class SplashActivity extends AppCompatActivity {

    private ActivitySplashBinding binding;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable navigateRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        PreferenceManager pref = new PreferenceManager(this);
        PreferenceManager.applyThemeMode(pref.getThemeMode());
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivitySplashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        binding.splashCenterGroup.setAlpha(0f);
        binding.splashCenterGroup.setScaleX(0.9f);
        binding.splashCenterGroup.setScaleY(0.9f);
        binding.splashCenterGroup.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(600)
            .setInterpolator(new OvershootInterpolator(1.1f))
            .start();

        navigateRunnable = () -> {
            if (isFinishing() || isDestroyed()) return;
            Intent next = pref.hasActiveSession()
                ? new Intent(this, MainActivity.class)
                : new Intent(this, LoginActivity.class);
            startActivity(next);
            finish();
        };
        handler.postDelayed(navigateRunnable, 1300);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (navigateRunnable != null) {
            handler.removeCallbacks(navigateRunnable);
        }
    }
}
