package com.dailybite.rajkot;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

import com.dailybite.rajkot.util.AssetImageLoader;
import com.dailybite.rajkot.util.SettingsPrefs;

public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        ImageView ivThali = findViewById(R.id.ivSplashThali);
        AssetImageLoader.load(this, ivThali, "loader-thali.png");

        ObjectAnimator pulse = ObjectAnimator.ofPropertyValuesHolder(
                ivThali,
                PropertyValuesHolder.ofFloat("scaleX", 0.94f, 1.05f),
                PropertyValuesHolder.ofFloat("scaleY", 0.94f, 1.05f)
        );
        pulse.setDuration(900);
        pulse.setRepeatCount(ObjectAnimator.INFINITE);
        pulse.setRepeatMode(ObjectAnimator.REVERSE);
        pulse.start();

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            Class<?> next = SettingsPrefs.hasValidSignedInSession(SplashActivity.this)
                    ? MainActivity.class
                    : AuthActivity.class;
            startActivity(new Intent(SplashActivity.this, next));
            finish();
        }, 1600);
    }
}
