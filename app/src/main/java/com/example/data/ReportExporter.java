package com.example.data;

import com.example.data.local.entity.BudgetEntity;
import com.example.data.local.entity.NoSpendChallengeEntity;
import com.example.data.local.entity.RecurringExpenseEntity;
import com.example.data.local.entity.SavingsGoalEntity;
import com.example.data.local.entity.TransactionEntity;
import com.example.utils.CurrencyFormatter;
import com.example.utils.DateUtils;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class ReportExporter {

    private ReportExporter() {
    }

    public static void writeCsvReport(
        OutputStream os,
        List<TransactionEntity> transactions,
        String currencyCode
    ) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("ID,Date,Title,Category,Type,NeedsOrWants,Amount (")
            .append(currencyCode)
            .append("),Formatted Amount,Description\n");

        for (TransactionEntity tx : transactions) {
            sb.append(tx.transactionId).append(',')
                .append(escapeCsv(DateUtils.formatDateTime(tx.transactionDate))).append(',')
                .append(escapeCsv(tx.title)).append(',')
                .append(escapeCsv(tx.category)).append(',')
                .append(escapeCsv(tx.transactionType)).append(',')
                .append(escapeCsv(tx.needsOrWants)).append(',')
                .append(tx.amount).append(',')
                .append(escapeCsv(CurrencyFormatter.format(tx.amount, currencyCode))).append(',')
                .append(escapeCsv(tx.description != null ? tx.description : ""))
                .append('\n');
        }
        os.write(sb.toString().getBytes(StandardCharsets.UTF_8));
        os.flush();
    }

    public static void writeJsonBackup(
        OutputStream os,
        List<TransactionEntity> transactions,
        List<BudgetEntity> budgets,
        List<SavingsGoalEntity> goals,
        List<RecurringExpenseEntity> recurring,
        List<NoSpendChallengeEntity> challenges
    ) throws IOException, JSONException {
        JSONObject root = new JSONObject();
        root.put("schema_version", 1);
        root.put("exported_at", System.currentTimeMillis());

        JSONArray txArr = new JSONArray();
        for (TransactionEntity tx : transactions) {
            JSONObject obj = new JSONObject();
            obj.put("title", tx.title);
            obj.put("amount", tx.amount);
            obj.put("category", tx.category);
            obj.put("transaction_type", tx.transactionType);
            obj.put("transaction_date", tx.transactionDate);
            obj.put("description", tx.description != null ? tx.description : "");
            obj.put("needs_or_wants", tx.needsOrWants);
            txArr.put(obj);
        }
        root.put("transactions", txArr);

        JSONArray budgetArr = new JSONArray();
        for (BudgetEntity b : budgets) {
            JSONObject obj = new JSONObject();
            obj.put("category", b.category);
            obj.put("budget_amount", b.budgetAmount);
            obj.put("month", b.month);
            obj.put("year", b.year);
            budgetArr.put(obj);
        }
        root.put("budgets", budgetArr);

        JSONArray goalArr = new JSONArray();
        for (SavingsGoalEntity g : goals) {
            JSONObject obj = new JSONObject();
            obj.put("goal_name", g.goalName);
            obj.put("target_amount", g.targetAmount);
            obj.put("current_amount", g.currentAmount);
            obj.put("target_date", g.targetDate);
            obj.put("notified_reached", g.notifiedReached);
            goalArr.put(obj);
        }
        root.put("savings_goals", goalArr);

        JSONArray recArr = new JSONArray();
        for (RecurringExpenseEntity r : recurring) {
            JSONObject obj = new JSONObject();
            obj.put("expense_name", r.expenseName);
            obj.put("amount", r.amount);
            obj.put("category", r.category);
            obj.put("frequency", r.frequency);
            obj.put("next_due_date", r.nextDueDate);
            obj.put("needs_or_wants", r.needsOrWants);
            obj.put("is_active", r.isActive);
            recArr.put(obj);
        }
        root.put("recurring_expenses", recArr);

        JSONArray chArr = new JSONArray();
        for (NoSpendChallengeEntity c : challenges) {
            JSONObject obj = new JSONObject();
            obj.put("title", c.title);
            obj.put("target_days", c.targetDays);
            obj.put("start_date", c.startDate);
            obj.put("end_date", c.endDate);
            obj.put("is_active", c.isActive);
            chArr.put(obj);
        }
        root.put("no_spend_challenges", chArr);

        os.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
        os.flush();
    }

    public static class BackupData {
        public final List<TransactionEntity> transactions = new ArrayList<>();
        public final List<BudgetEntity> budgets = new ArrayList<>();
        public final List<SavingsGoalEntity> goals = new ArrayList<>();
        public final List<RecurringExpenseEntity> recurring = new ArrayList<>();
        public final List<NoSpendChallengeEntity> challenges = new ArrayList<>();
    }

    public static BackupData readJsonBackup(InputStream is, long targetUserId)
        throws IOException, JSONException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        JSONObject root = new JSONObject(sb.toString());
        BackupData data = new BackupData();

        JSONArray txArr = root.optJSONArray("transactions");
        if (txArr != null) {
            for (int i = 0; i < txArr.length(); i++) {
                JSONObject o = txArr.getJSONObject(i);
                data.transactions.add(new TransactionEntity(
                    targetUserId,
                    o.optString("title", "Transaction"),
                    o.optDouble("amount", 0.0),
                    o.optString("category", "Other"),
                    o.optString("transaction_type", TransactionEntity.TYPE_EXPENSE),
                    o.optLong("transaction_date", System.currentTimeMillis()),
                    o.optString("description", ""),
                    o.optString("needs_or_wants", TransactionEntity.NW_NONE)
                ));
            }
        }

        JSONArray budgetArr = root.optJSONArray("budgets");
        if (budgetArr != null) {
            for (int i = 0; i < budgetArr.length(); i++) {
                JSONObject o = budgetArr.getJSONObject(i);
                data.budgets.add(new BudgetEntity(
                    targetUserId,
                    o.optString("category", BudgetEntity.CATEGORY_OVERALL),
                    o.optDouble("budget_amount", 0.0),
                    o.optInt("month", DateUtils.getCurrentMonth()),
                    o.optInt("year", DateUtils.getCurrentYear())
                ));
            }
        }

        JSONArray goalArr = root.optJSONArray("savings_goals");
        if (goalArr != null) {
            for (int i = 0; i < goalArr.length(); i++) {
                JSONObject o = goalArr.getJSONObject(i);
                data.goals.add(new SavingsGoalEntity(
                    targetUserId,
                    o.optString("goal_name", "Savings Goal"),
                    o.optDouble("target_amount", 0.0),
                    o.optDouble("current_amount", 0.0),
                    o.optLong("target_date", System.currentTimeMillis()),
                    o.optBoolean("notified_reached", false)
                ));
            }
        }

        JSONArray recArr = root.optJSONArray("recurring_expenses");
        if (recArr != null) {
            for (int i = 0; i < recArr.length(); i++) {
                JSONObject o = recArr.getJSONObject(i);
                data.recurring.add(new RecurringExpenseEntity(
                    targetUserId,
                    o.optString("expense_name", "Recurring Bill"),
                    o.optDouble("amount", 0.0),
                    o.optString("category", "Bills and Utilities"),
                    o.optString("frequency", RecurringExpenseEntity.FREQ_MONTHLY),
                    o.optLong("next_due_date", System.currentTimeMillis()),
                    o.optString("needs_or_wants", TransactionEntity.NW_NEEDS),
                    o.optBoolean("is_active", true)
                ));
            }
        }

        JSONArray chArr = root.optJSONArray("no_spend_challenges");
        if (chArr != null) {
            for (int i = 0; i < chArr.length(); i++) {
                JSONObject o = chArr.getJSONObject(i);
                data.challenges.add(new NoSpendChallengeEntity(
                    targetUserId,
                    o.optString("title", "No-Spend Challenge"),
                    o.optInt("target_days", 7),
                    o.optLong("start_date", System.currentTimeMillis()),
                    o.optLong("end_date", System.currentTimeMillis()),
                    o.optBoolean("is_active", false)
                ));
            }
        }

        return data;
    }

    private static String escapeCsv(String value) {
        if (value == null) return "\"\"";
        String cleaned = value.replace("\"", "\"\"");
        return "\"" + cleaned + "\"";
    }
}
