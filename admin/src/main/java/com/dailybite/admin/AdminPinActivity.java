package com.dailybite.admin;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.dailybite.admin.util.AdminPrefs;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Private Owner Lock screen restricting DailyBite Admin strictly to the authorized Admin PIN.
 */
public class AdminPinActivity extends AppCompatActivity {

    public static volatile boolean sessionUnlocked = false;

    private TextInputLayout tilPin;
    private TextInputEditText etPin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (sessionUnlocked) {
            startActivity(new Intent(this, AdminMainActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_admin_pin);

        tilPin = findViewById(R.id.tilAdminPin);
        etPin = findViewById(R.id.etAdminPin);
        TextView tvHint = findViewById(R.id.tvDefaultPinHint);
        tvHint.setVisibility(AdminPrefs.hasCustomPin(this) ? View.GONE : View.VISIBLE);

        findViewById(R.id.btnUnlockAdmin).setOnClickListener(v -> attemptUnlock());
        etPin.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptUnlock();
                return true;
            }
            return false;
        });
    }

    private void attemptUnlock() {
        tilPin.setError(null);
        String raw = etPin.getText() != null ? etPin.getText().toString().trim() : "";
        if (!AdminPrefs.verifyPin(this, raw)) {
            tilPin.setError("Incorrect Admin Security PIN");
            return;
        }
        sessionUnlocked = true;
        startActivity(new Intent(this, AdminMainActivity.class));
        finish();
    }
}
