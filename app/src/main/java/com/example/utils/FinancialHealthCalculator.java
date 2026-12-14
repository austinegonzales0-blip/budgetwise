package com.example.utils;

import com.example.data.local.entity.BudgetEntity;
import com.example.data.local.entity.NoSpendChallengeEntity;
import com.example.data.local.entity.SavingsGoalEntity;
import com.example.data.local.entity.TransactionEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class FinancialHealthCalculator {

    public static class FinancialHealthReport {
        public final int totalScore;
        public final int savingsScore;
        public final int budgetScore;
        public final int needsWantsScore;
        public final int goalsHabitScore;
        public final String gradeLabel;
        public final String explanation;
        public final List<String> recommendations;

        public FinancialHealthReport(
            int totalScore,
            int savingsScore,
            int budgetScore,
            int needsWantsScore,
            int goalsHabitScore,
            String gradeLabel,
            String explanation,
            List<String> recommendations
        ) {
            this.totalScore = totalScore;
            this.savingsScore = savingsScore;
            this.budgetScore = budgetScore;
            this.needsWantsScore = needsWantsScore;
            this.goalsHabitScore = goalsHabitScore;
            this.gradeLabel = gradeLabel;
            this.explanation = explanation;
            this.recommendations = recommendations;
        }
    }

    private FinancialHealthCalculator() {
    }

    public static FinancialHealthReport calculate(
        double monthlyIncome,
        double monthlyExpenses,
        List<TransactionEntity> monthlyTransactions,
        List<BudgetEntity> monthlyBudgets,
        List<SavingsGoalEntity> goals,
        NoSpendChallengeEntity activeChallenge
    ) {
        List<String> recommendations = new ArrayList<>();

        if (monthlyTransactions.isEmpty() && monthlyBudgets.isEmpty() && goals.isEmpty()) {
            recommendations.add("Log your monthly income and daily expenses to unlock live insights.");
            recommendations.add("Set an overall monthly budget limit to track your daily allowance.");
            recommendations.add("Create a savings goal or start a 7-day No-Spend Challenge.");
            return new FinancialHealthReport(
                50, 12, 15, 13, 10, "Getting Started",
                "Calculated from 4 weighted pillars:\n• Savings Rate (30 pts)\n• Budget Adherence (30 pts)\n• Needs vs. Wants Balance (20 pts)\n• Savings Goals & Habits (20 pts)",
                recommendations
            );
        }

        // 1. Savings Rate (0..30 pts)
        int savingsScore;
        if (monthlyIncome > 0) {
            double rate = (monthlyIncome - monthlyExpenses) / monthlyIncome;
            if (rate >= 0.25) {
                savingsScore = 30;
            } else if (rate > 0) {
                savingsScore = (int) Math.round((rate / 0.25) * 30.0);
                recommendations.add(String.format(
                    Locale.US,
                    "Your savings rate is %.0f%%. Aim for 20–25%%+ by trimming non-essential spending.",
                    rate * 100.0
                ));
            } else {
                savingsScore = 0;
                recommendations.add("Expenses match or exceed income this month. Pause discretionary purchases to restore cash flow.");
            }
        } else {
            savingsScore = monthlyExpenses == 0 ? 15 : 5;
            recommendations.add("Record your monthly income so BudgetWise can measure your net savings rate.");
        }

        // 2. Budget Adherence (0..30 pts)
        int budgetScore;
        if (monthlyBudgets.isEmpty()) {
            budgetScore = 15; // neutral baseline until budgets are set
            recommendations.add("Set a monthly budget limit to earn full budget adherence points and daily spending guidance.");
        } else {
            Map<String, Double> spentByCat = new HashMap<>();
            double totalSpent = 0;
            for (TransactionEntity tx : monthlyTransactions) {
                if (TransactionEntity.TYPE_EXPENSE.equals(tx.transactionType)) {
                    totalSpent += tx.amount;
                    Double prev = spentByCat.get(tx.category);
                    spentByCat.put(tx.category, (prev == null ? 0.0 : prev) + tx.amount);
                }
            }
            int withinCount = 0;
            int validBudgets = 0;
            String overCategory = null;
            for (BudgetEntity b : monthlyBudgets) {
                if (b.budgetAmount <= 0) continue;
                validBudgets++;
                double spent = BudgetEntity.CATEGORY_OVERALL.equals(b.category)
                    ? totalSpent
                    : (spentByCat.containsKey(b.category) ? spentByCat.get(b.category) : 0.0);
                if (spent <= b.budgetAmount) {
                    withinCount++;
                } else if (overCategory == null) {
                    overCategory = BudgetEntity.CATEGORY_OVERALL.equals(b.category) ? "Overall Monthly" : b.category;
                }
            }
            budgetScore = validBudgets == 0
                ? 15
                : (int) Math.round(((double) withinCount / validBudgets) * 30.0);
            if (overCategory != null) {
                recommendations.add("Reduce spending in " + overCategory + " to bring all active budgets back within target.");
            }
        }

        // 3. Needs vs Wants Balance (0..20 pts)
        double needsSum = 0;
        double wantsSum = 0;
        for (TransactionEntity tx : monthlyTransactions) {
            if (TransactionEntity.TYPE_EXPENSE.equals(tx.transactionType)) {
                if (TransactionEntity.NW_NEEDS.equals(tx.needsOrWants)) {
                    needsSum += tx.amount;
                } else if (TransactionEntity.NW_WANTS.equals(tx.needsOrWants)) {
                    wantsSum += tx.amount;
                }
            }
        }
        int needsWantsScore;
        double classifiedTotal = needsSum + wantsSum;
        if (classifiedTotal <= 0) {
            needsWantsScore = 12;
        } else {
            double needsRatio = needsSum / classifiedTotal;
            needsWantsScore = (int) Math.min(20, Math.round((needsRatio / 0.70) * 20.0));
            if (needsRatio < 0.65) {
                double wantsPct = (wantsSum / classifiedTotal) * 100.0;
                recommendations.add(String.format(
                    Locale.US,
                    "Wants make up %.0f%% of your expenses. Target 30%% or less for non-essential buys.",
                    wantsPct
                ));
            }
        }

        // 4. Goals & No-Spend Habits (0..20 pts)
        int goalsHabitScore = 0;
        if (!goals.isEmpty()) {
            double totalProgress = 0;
            for (SavingsGoalEntity g : goals) {
                if (g.targetAmount > 0) {
                    totalProgress += Math.min(1.0, g.currentAmount / g.targetAmount);
                }
            }
            double avgProgress = totalProgress / goals.size();
            goalsHabitScore += 6 + (int) Math.round(avgProgress * 8.0); // up to 14 pts
        } else {
            recommendations.add("Create a dedicated savings goal and transfer a small amount after payday.");
        }
        if (activeChallenge != null && activeChallenge.isActive) {
            goalsHabitScore += 6;
        } else {
            recommendations.add("Start a No-Spend Challenge to build a consistent zero-impulse-spending streak.");
        }
        goalsHabitScore = Math.min(20, goalsHabitScore);

        if (recommendations.isEmpty()) {
            recommendations.add("Strong discipline! Keep funding your savings goals and staying under monthly limits.");
        }

        int total = Math.max(0, Math.min(100, savingsScore + budgetScore + needsWantsScore + goalsHabitScore));
        String grade;
        if (total >= 80) {
            grade = "Excellent";
        } else if (total >= 60) {
            grade = "Good";
        } else if (total >= 40) {
            grade = "Fair";
        } else {
            grade = "Needs Attention";
        }

        String explanation = String.format(
            Locale.US,
            "Calculated from 4 weighted pillars:\n"
                + "• Savings Rate: %d/30 (aim to save 25%%+ of monthly income)\n"
                + "• Budget Adherence: %d/30 (staying within category & monthly limits)\n"
                + "• Needs vs. Wants: %d/20 (keeping essentials at 70%%+ of expenses)\n"
                + "• Goals & Habits: %d/20 (active goal funding & no-spend challenge)",
            savingsScore, budgetScore, needsWantsScore, goalsHabitScore
        );

        return new FinancialHealthReport(
            total, savingsScore, budgetScore, needsWantsScore, goalsHabitScore, grade, explanation, recommendations
        );
    }
}
