package com.dailybite.rajkot;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.dailybite.rajkot.fragment.AuthFragment;
import com.dailybite.rajkot.util.SettingsPrefs;

/**
 * Mandatory full-screen Login / Sign Up gate shown on first launch or after explicit Log Out.
 */
public class AuthActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (SettingsPrefs.hasValidSignedInSession(this)) {
            onAuthSuccess();
            return;
        }
        setContentView(R.layout.activity_auth);

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.authActivityContainer, new AuthFragment())
                    .commit();
        }
    }

    public void onAuthSuccess() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
