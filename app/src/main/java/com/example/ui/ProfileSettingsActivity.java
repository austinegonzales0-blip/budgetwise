package com.example.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.data.BudgetWiseRepository;
import com.example.data.PreferenceManager;
import com.example.data.local.entity.UserEntity;
import com.example.databinding.ActivityProfileSettingsBinding;
import com.example.utils.CurrencyFormatter;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class ProfileSettingsActivity extends AppCompatActivity {

    private ActivityProfileSettingsBinding binding;
    private BudgetWiseRepository repository;
    private PreferenceManager pref;
    private long userId;
    private UserEntity currentUser;

    private final ActivityResultLauncher<String> exportCsvLauncher =
        registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"), uri -> {
            if (uri == null) return;
            try {
                OutputStream os = getContentResolver().openOutputStream(uri);
                if (os == null) return;
                repository.exportCsvReport(userId, os, ok -> {
                    try {
                        os.close();
                    } catch (Exception ignored) {
                    }
                    Toast.makeText(
                        this,
                        ok ? "Financial report exported (CSV)!" : "Failed to export report.",
                        Toast.LENGTH_LONG
                    ).show();
                });
            } catch (Exception e) {
                Toast.makeText(this, "Could not open output file.", Toast.LENGTH_SHORT).show();
            }
        });

    private final ActivityResultLauncher<String> backupJsonLauncher =
        registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), uri -> {
            if (uri == null) return;
            try {
                OutputStream os = getContentResolver().openOutputStream(uri);
                if (os == null) return;
                repository.exportJsonBackup(userId, os, ok -> {
                    try {
                        os.close();
                    } catch (Exception ignored) {
                    }
                    Toast.makeText(
                        this,
                        ok ? "Full JSON backup saved!" : "Backup failed.",
                        Toast.LENGTH_LONG
                    ).show();
                });
            } catch (Exception e) {
                Toast.makeText(this, "Could not open backup destination.", Toast.LENGTH_SHORT).show();
            }
        });

    private final ActivityResultLauncher<String[]> restoreJsonLauncher =
        registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri == null) return;
            new MaterialAlertDialogBuilder(this)
                .setTitle("Restore Backup")
                .setMessage("Restoring from JSON will replace your current local transactions, budgets, goals, and recurring bills. Continue?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restore", (d, w) -> {
                    try {
                        InputStream is = getContentResolver().openInputStream(uri);
                        if (is == null) return;
                        repository.restoreJsonBackup(userId, is, ok -> {
                            try {
                                is.close();
                            } catch (Exception ignored) {
                            }
                            Toast.makeText(
                                this,
                                ok ? "Data restored successfully!" : "Invalid backup file.",
                                Toast.LENGTH_LONG
                            ).show();
                        });
                    } catch (Exception e) {
                        Toast.makeText(this, "Could not read backup file.", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
        });

    private final ActivityResultLauncher<String> notifPermLauncher =
        registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            pref.setNotificationsEnabled(granted);
            binding.switchNotifications.setChecked(granted);
            if (!granted) {
                Toast.makeText(this, "Notification permission denied.", Toast.LENGTH_SHORT).show();
            }
        });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        binding = ActivityProfileSettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.profileRoot, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        repository = BudgetWiseRepository.getInstance(this);
        pref = repository.getPreferenceManager();
        userId = Math.max(0L, pref.getCurrentUserId());

        binding.toolbarProfile.setNavigationOnClickListener(v -> finish());

        if (pref.isGuest()) {
            binding.tvProfileName.setText("Guest User");
            binding.tvProfileEmail.setText("Offline Local Session • Unprotected");
            binding.btnEditProfile.setText("Sign In");
            binding.btnLogout.setText("Exit Guest Mode");
            binding.cardGuestUpgrade.setVisibility(android.view.View.VISIBLE);
            binding.btnUpgradeGuestAccount.setOnClickListener(v -> {
                Intent upgradeIntent = new Intent(this, LoginActivity.class);
                upgradeIntent.putExtra(LoginActivity.EXTRA_UPGRADE_GUEST, true);
                startActivity(upgradeIntent);
            });
        } else {
            binding.cardGuestUpgrade.setVisibility(android.view.View.GONE);
            repository.getUser(userId).observe(this, user -> {
                currentUser = user;
                if (user != null) {
                    binding.tvProfileName.setText(user.username);
                    binding.tvProfileEmail.setText(user.email);
                }
            });
        }

        updateCurrencyText();
        updateThemeText();
        binding.switchNotifications.setChecked(pref.areNotificationsEnabled());

        binding.btnEditProfile.setOnClickListener(v -> {
            if (pref.isGuest()) {
                logoutToLogin();
            } else {
                showEditProfileDialog();
            }
        });

        binding.rowCurrency.setOnClickListener(v -> showCurrencyPicker());
        binding.rowAppearance.setOnClickListener(v -> showThemePicker());

        binding.switchNotifications.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
            pref.setNotificationsEnabled(isChecked);
        });

        binding.btnExportCsv.setOnClickListener(v ->
            exportCsvLauncher.launch("BudgetWise_Report_" + System.currentTimeMillis() + ".csv")
        );
        binding.btnShareCsv.setOnClickListener(v -> shareCsvReport());
        binding.btnBackupJson.setOnClickListener(v ->
            backupJsonLauncher.launch("BudgetWise_Backup_" + System.currentTimeMillis() + ".json")
        );
        binding.btnRestoreJson.setOnClickListener(v ->
            restoreJsonLauncher.launch(new String[]{"application/json", "*/*"})
        );
        binding.btnLogout.setOnClickListener(v -> confirmLogout());
    }

    private void updateCurrencyText() {
        String code = pref.getCurrencyCode();
        binding.tvCurrentCurrency.setText(code + " (" + CurrencyFormatter.getSymbol(code) + ")");
    }

    private void updateThemeText() {
        int mode = pref.getThemeMode();
        if (mode == PreferenceManager.THEME_LIGHT) {
            binding.tvCurrentTheme.setText("Light Mode");
        } else if (mode == PreferenceManager.THEME_DARK) {
            binding.tvCurrentTheme.setText("Dark Mode");
        } else {
            binding.tvCurrentTheme.setText("System Default");
        }
    }

    private void showEditProfileDialog() {
        if (currentUser == null) return;
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        TextInputLayout nameTil = new TextInputLayout(this);
        nameTil.setHint("Full Name");
        TextInputEditText nameEt = new TextInputEditText(this);
        nameEt.setText(currentUser.username);
        nameTil.addView(nameEt);

        TextInputLayout emailTil = new TextInputLayout(this);
        emailTil.setHint("Email Address");
        TextInputEditText emailEt = new TextInputEditText(this);
        emailEt.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        emailEt.setText(currentUser.email);
        emailTil.addView(emailEt);

        layout.addView(nameTil);
        layout.addView(emailTil);

        new MaterialAlertDialogBuilder(this)
            .setTitle("Edit Profile")
            .setView(layout)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (d, w) -> {
                String name = nameEt.getText() != null ? nameEt.getText().toString().trim() : "";
                String email = emailEt.getText() != null ? emailEt.getText().toString().trim() : "";
                if (TextUtils.isEmpty(name) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    Toast.makeText(this, "Enter a valid name and email.", Toast.LENGTH_SHORT).show();
                    return;
                }
                repository.updateUserProfile(userId, name, email, res ->
                    Toast.makeText(this, res.message, Toast.LENGTH_SHORT).show()
                );
            })
            .show();
    }

    private void showCurrencyPicker() {
        String[] codes = CurrencyFormatter.getSupportedCurrencyCodes();
        String[] labels = CurrencyFormatter.getSupportedCurrencyLabels();
        String current = pref.getCurrencyCode();
        int checked = 0;
        for (int i = 0; i < codes.length; i++) {
            if (codes[i].equals(current)) {
                checked = i;
                break;
            }
        }
        new MaterialAlertDialogBuilder(this)
            .setTitle("Select Currency")
            .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                pref.setCurrencyCode(codes[which]);
                updateCurrencyText();
                dialog.dismiss();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showThemePicker() {
        String[] options = new String[]{"System Default", "Light Mode", "Dark Mode"};
        int current = pref.getThemeMode();
        new MaterialAlertDialogBuilder(this)
            .setTitle("App Appearance")
            .setSingleChoiceItems(options, current, (dialog, which) -> {
                pref.setThemeMode(which);
                updateThemeText();
                dialog.dismiss();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void shareCsvReport() {
        try {
            File reportsDir = new File(getCacheDir(), "reports");
            if (!reportsDir.exists()) reportsDir.mkdirs();
            File csvFile = new File(reportsDir, "BudgetWise_Report.csv");
            FileOutputStream fos = new FileOutputStream(csvFile);
            repository.exportCsvReport(userId, fos, ok -> {
                try {
                    fos.close();
                } catch (Exception ignored) {
                }
                if (!ok) {
                    Toast.makeText(this, "Unable to prepare report.", Toast.LENGTH_SHORT).show();
                    return;
                }
                Uri uri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    csvFile
                );
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/csv");
                share.putExtra(Intent.EXTRA_STREAM, uri);
                share.putExtra(Intent.EXTRA_SUBJECT, "BudgetWise Financial Report");
                share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(share, "Share Financial Report"));
            });
        } catch (Exception e) {
            Toast.makeText(this, "Could not share report.", Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(this)
            .setTitle("Log Out")
            .setMessage("Return to the sign-in screen? Your local transactions remain safely stored on this device.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Log Out", (d, w) -> logoutToLogin())
            .show();
    }

    private void logoutToLogin() {
        pref.clearSession();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
