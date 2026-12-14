package com.example.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.util.Patterns;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.R;
import com.example.data.BudgetWiseRepository;
import com.example.databinding.ActivityLoginBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class LoginActivity extends AppCompatActivity {

    public static final String EXTRA_UPGRADE_GUEST = "extra_upgrade_guest";

    private ActivityLoginBinding binding;
    private BudgetWiseRepository repository;
    private boolean isRegisterMode = false;
    private boolean upgradeGuestMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.loginScroll, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        repository = BudgetWiseRepository.getInstance(this);
        upgradeGuestMode = getIntent().getBooleanExtra(EXTRA_UPGRADE_GUEST, false);

        binding.btnTabLogin.setOnClickListener(v -> setAuthMode(false, true));
        binding.btnTabRegister.setOnClickListener(v -> setAuthMode(true, true));
        binding.btnSwitchModeLink.setOnClickListener(v -> setAuthMode(!isRegisterMode, true));

        binding.btnAuthSubmit.setOnClickListener(v -> submitAuth());
        binding.btnForgotPassword.setOnClickListener(v -> showForgotPasswordDialog());
        binding.btnContinueGuest.setOnClickListener(v -> showGuestLimitationsDialog());

        setupLiveValidation();

        if (upgradeGuestMode) {
            setAuthMode(true, false);
            binding.tvAuthWelcome.setText("Upgrade your guest profile");
            binding.btnContinueGuest.setVisibility(View.GONE);
        } else {
            setAuthMode(false, false);
        }
    }

    private void setAuthMode(boolean register, boolean animate) {
        isRegisterMode = register;
        if (animate) {
            AutoTransition transition = new AutoTransition();
            transition.setDuration(220);
            TransitionManager.beginDelayedTransition(binding.authCardContent, transition);
        }

        int primaryGreen = ContextCompat.getColor(this, R.color.auth_primary_green);
        int accentGreen = ContextCompat.getColor(this, R.color.auth_accent_green);
        int darkText = ContextCompat.getColor(this, R.color.auth_background);
        int mutedText = ContextCompat.getColor(this, R.color.auth_text_secondary);

        if (register) {
            binding.btnTabRegister.setBackgroundTintList(ColorStateList.valueOf(primaryGreen));
            binding.btnTabRegister.setTextColor(darkText);
            binding.btnTabLogin.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            binding.btnTabLogin.setTextColor(mutedText);

            binding.tvAuthWelcome.setText(upgradeGuestMode ? "Save & secure your guest data" : getString(R.string.welcome_register));
            binding.layoutFullName.setVisibility(View.VISIBLE);
            binding.layoutConfirmPassword.setVisibility(View.VISIBLE);
            binding.tvPasswordFeedback.setVisibility(View.VISIBLE);
            binding.btnForgotPassword.setVisibility(View.GONE);
            binding.btnAuthSubmit.setText(R.string.btn_register);
            setSwitchPrompt(getString(R.string.prompt_have_account), getString(R.string.tab_sign_in), accentGreen);
        } else {
            binding.btnTabLogin.setBackgroundTintList(ColorStateList.valueOf(primaryGreen));
            binding.btnTabLogin.setTextColor(darkText);
            binding.btnTabRegister.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            binding.btnTabRegister.setTextColor(mutedText);

            binding.tvAuthWelcome.setText(R.string.welcome_sign_in);
            binding.layoutFullName.setVisibility(View.GONE);
            binding.layoutConfirmPassword.setVisibility(View.GONE);
            binding.tvPasswordFeedback.setVisibility(View.GONE);
            binding.btnForgotPassword.setVisibility(View.VISIBLE);
            binding.btnAuthSubmit.setText(R.string.btn_login);
            setSwitchPrompt(getString(R.string.prompt_no_account), getString(R.string.btn_register), accentGreen);
        }
        clearErrors();
    }

    private void setSwitchPrompt(String prefix, String action, int accentColor) {
        SpannableString ss = new SpannableString(prefix + action);
        ss.setSpan(new ForegroundColorSpan(accentColor), prefix.length(), ss.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ss.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), prefix.length(), ss.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        binding.btnSwitchModeLink.setText(ss);
    }

    private void setupLiveValidation() {
        binding.etUsername.addTextChangedListener(new SimpleWatcher(() -> binding.tilUsername.setError(null)));
        binding.etEmail.addTextChangedListener(new SimpleWatcher(() -> binding.tilEmail.setError(null)));
        binding.etConfirmPassword.addTextChangedListener(new SimpleWatcher(() -> binding.tilConfirmPassword.setError(null)));
        binding.etPassword.addTextChangedListener(new SimpleWatcher(() -> {
            binding.tilPassword.setError(null);
            if (isRegisterMode) {
                String pwd = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";
                updatePasswordStrengthFeedback(pwd);
            }
        }));
    }

    private void updatePasswordStrengthFeedback(String pwd) {
        if (pwd.isEmpty()) {
            binding.tvPasswordFeedback.setText("Minimum 6 characters");
            binding.tvPasswordFeedback.setTextColor(ContextCompat.getColor(this, R.color.auth_text_secondary));
        } else if (pwd.length() < 6) {
            binding.tvPasswordFeedback.setText((6 - pwd.length()) + " more character(s) needed");
            binding.tvPasswordFeedback.setTextColor(ContextCompat.getColor(this, R.color.auth_error));
        } else {
            boolean hasDigit = pwd.matches(".*\\d.*");
            boolean hasMixedCase = !pwd.equals(pwd.toLowerCase()) && !pwd.equals(pwd.toUpperCase());
            if (pwd.length() >= 10 && hasDigit && hasMixedCase) {
                binding.tvPasswordFeedback.setText("Strong password");
                binding.tvPasswordFeedback.setTextColor(ContextCompat.getColor(this, R.color.auth_accent_green));
            } else {
                binding.tvPasswordFeedback.setText("Good password (add numbers & uppercase for stronger security)");
                binding.tvPasswordFeedback.setTextColor(ContextCompat.getColor(this, R.color.auth_primary_green));
            }
        }
    }

    private void clearErrors() {
        binding.tilUsername.setError(null);
        binding.tilEmail.setError(null);
        binding.tilPassword.setError(null);
        binding.tilConfirmPassword.setError(null);
    }

    private void setLoading(boolean loading) {
        binding.btnAuthSubmit.setEnabled(!loading);
        binding.btnContinueGuest.setEnabled(!loading);
        binding.btnTabLogin.setEnabled(!loading);
        binding.btnTabRegister.setEnabled(!loading);
        binding.pbAuthLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            binding.btnAuthSubmit.setText("");
        } else {
            binding.btnAuthSubmit.setText(isRegisterMode ? R.string.btn_register : R.string.btn_login);
        }
    }

    private void submitAuth() {
        clearErrors();
        String username = binding.etUsername.getText() != null ? binding.etUsername.getText().toString().trim() : "";
        String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString().trim() : "";
        String password = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";
        String confirm = binding.etConfirmPassword.getText() != null ? binding.etConfirmPassword.getText().toString() : "";

        boolean valid = true;
        if (isRegisterMode && TextUtils.isEmpty(username)) {
            binding.tilUsername.setError("Please enter your full name");
            valid = false;
        }
        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.setError("Please enter a valid email address");
            valid = false;
        }
        if (TextUtils.isEmpty(password)) {
            binding.tilPassword.setError("Password is required");
            valid = false;
        } else if (password.length() < 6) {
            binding.tilPassword.setError("Password must be at least 6 characters");
            valid = false;
        }
        if (isRegisterMode) {
            if (TextUtils.isEmpty(confirm)) {
                binding.tilConfirmPassword.setError("Please confirm your password");
                valid = false;
            } else if (!password.equals(confirm)) {
                binding.tilConfirmPassword.setError("Passwords do not match");
                valid = false;
            }
        }
        if (!valid) return;

        setLoading(true);
        if (isRegisterMode) {
            repository.registerUser(username, email, password, upgradeGuestMode, result -> {
                setLoading(false);
                if (result.success) {
                    Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show();
                    openDashboard();
                } else {
                    binding.tilEmail.setError(result.message);
                }
            });
        } else {
            repository.loginUser(email, password, result -> {
                setLoading(false);
                if (result.success) {
                    Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show();
                    openDashboard();
                } else {
                    binding.tilPassword.setError(result.message);
                }
            });
        }
    }

    private void showGuestLimitationsDialog() {
        new MaterialAlertDialogBuilder(this)
            .setTitle("Continue in Guest Mode?")
            .setMessage(
                "You can explore BudgetWise and track your transactions, budgets, and goals immediately without an account.\n\n"
                    + "Guest limitations:\n"
                    + "• Data is stored locally on this device only\n"
                    + "• No password protection on your profile\n"
                    + "• You can create an account later from the Dashboard or Settings to keep and protect your guest data"
            )
            .setNegativeButton("Create Account", (d, w) -> setAuthMode(true, true))
            .setPositiveButton("Continue as Guest", (d, w) -> {
                repository.getPreferenceManager().setUserSession(0L, true);
                openDashboard();
            })
            .show();
    }

    private void showForgotPasswordDialog() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        TextInputLayout emailTil = new TextInputLayout(this);
        emailTil.setHint("Registered Email");
        TextInputEditText emailEt = new TextInputEditText(this);
        emailEt.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        emailTil.addView(emailEt);

        TextInputLayout userTil = new TextInputLayout(this);
        userTil.setHint("Account Full Name");
        TextInputEditText userEt = new TextInputEditText(this);
        userTil.addView(userEt);

        TextInputLayout passTil = new TextInputLayout(this);
        passTil.setHint("New Password (min 6 chars)");
        passTil.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        TextInputEditText passEt = new TextInputEditText(this);
        passEt.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passTil.addView(passEt);

        container.addView(emailTil);
        container.addView(userTil);
        container.addView(passTil);

        new MaterialAlertDialogBuilder(this)
            .setTitle("Reset Local Password")
            .setMessage("Verify your registered email and name to set a new password for your offline account.")
            .setView(container)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Reset Password", (dialog, which) -> {
                String e = emailEt.getText() != null ? emailEt.getText().toString().trim() : "";
                String u = userEt.getText() != null ? userEt.getText().toString().trim() : "";
                String p = passEt.getText() != null ? passEt.getText().toString() : "";
                if (TextUtils.isEmpty(e) || TextUtils.isEmpty(u) || p.length() < 6) {
                    Toast.makeText(this, "Enter valid email, name, and 6+ char password.", Toast.LENGTH_SHORT).show();
                    return;
                }
                repository.resetPassword(e, u, p, res ->
                    Toast.makeText(this, res.message, Toast.LENGTH_LONG).show()
                );
            })
            .show();
    }

    private void openDashboard() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private static class SimpleWatcher implements TextWatcher {
        private final Runnable onChanged;

        SimpleWatcher(Runnable onChanged) {
            this.onChanged = onChanged;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
            onChanged.run();
        }

        @Override
        public void afterTextChanged(Editable s) {
        }
    }
}
