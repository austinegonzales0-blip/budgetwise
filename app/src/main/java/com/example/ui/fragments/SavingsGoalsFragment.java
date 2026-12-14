package com.example.ui.fragments;

import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.data.local.entity.SavingsGoalEntity;
import com.example.databinding.FragmentSavingsGoalsBinding;
import com.example.ui.BudgetWiseViewModel;
import com.example.ui.adapters.SavingsGoalAdapter;
import com.example.utils.CurrencyFormatter;
import com.example.utils.DateUtils;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

public class SavingsGoalsFragment extends Fragment {

    private FragmentSavingsGoalsBinding binding;
    private BudgetWiseViewModel viewModel;
    private SavingsGoalAdapter adapter;
    private List<SavingsGoalEntity> goals = Collections.emptyList();
    private String currencyCode = "PHP";

    @Nullable
    @Override
    public View onCreateView(
        @NonNull LayoutInflater inflater,
        @Nullable ViewGroup container,
        @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentSavingsGoalsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(BudgetWiseViewModel.class);

        adapter = new SavingsGoalAdapter(new SavingsGoalAdapter.OnGoalListener() {
            @Override
            public void onEdit(SavingsGoalEntity goal) {
                showCreateEditGoalDialog(goal);
            }

            @Override
            public void onAddFunds(SavingsGoalEntity goal) {
                showAddFundsDialog(goal);
            }

            @Override
            public void onDelete(SavingsGoalEntity goal) {
                new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Delete Savings Goal")
                    .setMessage("Delete \"" + goal.goalName + "\"?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (d, w) ->
                        viewModel.getRepository().deleteGoal(goal, () ->
                            Toast.makeText(requireContext(), "Goal deleted.", Toast.LENGTH_SHORT).show()
                        )
                    )
                    .show();
            }
        });

        binding.rvSavingsGoals.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvSavingsGoals.setAdapter(adapter);
        binding.btnNewGoal.setOnClickListener(v -> showCreateEditGoalDialog(null));

        viewModel.getCurrencyCode().observe(getViewLifecycleOwner(), code -> {
            currencyCode = code != null ? code : "PHP";
            renderGoals();
        });
        viewModel.getSavingsGoals().observe(getViewLifecycleOwner(), list -> {
            goals = list != null ? list : Collections.emptyList();
            renderGoals();
        });
    }

    private void renderGoals() {
        if (binding == null) return;
        double totalSaved = 0;
        int completedCount = 0;
        for (SavingsGoalEntity g : goals) {
            totalSaved += g.currentAmount;
            if (g.targetAmount > 0 && g.currentAmount >= g.targetAmount) {
                completedCount++;
            }
        }
        binding.tvTotalGoalsSaved.setText(CurrencyFormatter.format(totalSaved, currencyCode));
        binding.tvGoalsCountSub.setText(
            goals.size() + " goal(s) • " + completedCount + " completed"
        );
        adapter.submitList(goals, currencyCode);
        boolean empty = goals.isEmpty();
        binding.emptyGoals.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.rvSavingsGoals.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private void showCreateEditGoalDialog(@Nullable SavingsGoalEntity existing) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        TextInputLayout nameTil = new TextInputLayout(requireContext());
        nameTil.setHint("Goal Name (e.g., Emergency Fund)");
        TextInputEditText nameEt = new TextInputEditText(requireContext());
        if (existing != null) nameEt.setText(existing.goalName);
        nameTil.addView(nameEt);

        TextInputLayout targetTil = new TextInputLayout(requireContext());
        targetTil.setHint("Target Amount (" + CurrencyFormatter.getSymbol(currencyCode) + ")");
        TextInputEditText targetEt = new TextInputEditText(requireContext());
        targetEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (existing != null) targetEt.setText(String.valueOf(existing.targetAmount));
        targetTil.addView(targetEt);

        TextInputLayout currentTil = new TextInputLayout(requireContext());
        currentTil.setHint("Current Saved Amount (" + CurrencyFormatter.getSymbol(currencyCode) + ")");
        TextInputEditText currentEt = new TextInputEditText(requireContext());
        currentEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        currentEt.setText(existing != null ? String.valueOf(existing.currentAmount) : "0");
        currentTil.addView(currentEt);

        Calendar defaultCal = Calendar.getInstance();
        defaultCal.add(Calendar.MONTH, 3);
        final long[] targetDateHolder = new long[]{
            existing != null ? existing.targetDate : defaultCal.getTimeInMillis()
        };

        TextInputLayout dateTil = new TextInputLayout(requireContext());
        dateTil.setHint("Target Date");
        TextInputEditText dateEt = new TextInputEditText(requireContext());
        dateEt.setFocusable(false);
        dateEt.setClickable(true);
        dateEt.setText(DateUtils.formatDate(targetDateHolder[0]));
        dateEt.setOnClickListener(v -> {
            MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText("Select Target Date")
                .setSelection(targetDateHolder[0])
                .build();
            picker.addOnPositiveButtonClickListener(sel -> {
                Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                utc.setTimeInMillis(sel);
                Calendar local = Calendar.getInstance();
                local.set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 12, 0, 0);
                targetDateHolder[0] = local.getTimeInMillis();
                dateEt.setText(DateUtils.formatDate(targetDateHolder[0]));
            });
            picker.show(getParentFragmentManager(), "goal_target_date");
        });
        dateTil.addView(dateEt);

        layout.addView(nameTil);
        layout.addView(targetTil);
        layout.addView(currentTil);
        layout.addView(dateTil);

        new MaterialAlertDialogBuilder(requireContext())
            .setTitle(existing != null ? "Edit Savings Goal" : "New Savings Goal")
            .setView(layout)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (d, w) -> {
                String name = nameEt.getText() != null ? nameEt.getText().toString().trim() : "";
                String tStr = targetEt.getText() != null ? targetEt.getText().toString().trim() : "";
                String cStr = currentEt.getText() != null ? currentEt.getText().toString().trim() : "0";

                if (TextUtils.isEmpty(name)) {
                    Toast.makeText(requireContext(), "Enter a goal name.", Toast.LENGTH_SHORT).show();
                    return;
                }
                double targetAmt;
                double currentAmt;
                try {
                    targetAmt = Double.parseDouble(tStr);
                    currentAmt = TextUtils.isEmpty(cStr) ? 0.0 : Double.parseDouble(cStr);
                } catch (NumberFormatException e) {
                    Toast.makeText(requireContext(), "Enter valid amounts.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (targetAmt <= 0 || currentAmt < 0) {
                    Toast.makeText(requireContext(), "Target must be > 0 and saved >= 0.", Toast.LENGTH_SHORT).show();
                    return;
                }

                SavingsGoalEntity goal = existing != null ? existing : new SavingsGoalEntity();
                goal.userId = viewModel.getUserId();
                goal.goalName = name;
                goal.targetAmount = targetAmt;
                goal.currentAmount = currentAmt;
                goal.targetDate = targetDateHolder[0];

                viewModel.getRepository().saveGoal(goal, reached -> {
                    if (reached) {
                        Toast.makeText(requireContext(), "Goal reached! Congratulations!", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(requireContext(), "Savings goal saved!", Toast.LENGTH_SHORT).show();
                    }
                });
            })
            .show();
    }

    private void showAddFundsDialog(SavingsGoalEntity goal) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        TextInputLayout til = new TextInputLayout(requireContext());
        til.setHint("Amount to Add (" + CurrencyFormatter.getSymbol(currencyCode) + ")");
        TextInputEditText et = new TextInputEditText(requireContext());
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        til.addView(et);
        layout.addView(til);

        new MaterialAlertDialogBuilder(requireContext())
            .setTitle("Add Funds to " + goal.goalName)
            .setView(layout)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add", (d, w) -> {
                String raw = et.getText() != null ? et.getText().toString().trim() : "";
                double amt;
                try {
                    amt = Double.parseDouble(raw);
                } catch (NumberFormatException e) {
                    Toast.makeText(requireContext(), "Enter a valid amount.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (amt <= 0) {
                    Toast.makeText(requireContext(), "Amount must be greater than zero.", Toast.LENGTH_SHORT).show();
                    return;
                }
                viewModel.getRepository().addFundsToGoal(goal.goalId, viewModel.getUserId(), amt, reached -> {
                    if (reached) {
                        new MaterialAlertDialogBuilder(requireContext())
                            .setTitle("Goal Achieved!")
                            .setMessage("Congratulations! You reached 100% of your \"" + goal.goalName + "\" savings goal.")
                            .setPositiveButton("Awesome!", null)
                            .show();
                    } else {
                        Toast.makeText(requireContext(), "Funds added!", Toast.LENGTH_SHORT).show();
                    }
                });
            })
            .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
