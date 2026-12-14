package com.example.data;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import com.example.R;
import com.example.ui.MainActivity;

public class NotificationHelper {

    public static final String CHANNEL_BUDGET_ALERTS = "budget_alerts_channel";
    public static final String CHANNEL_SAVINGS_GOALS = "savings_goals_channel";

    private final Context context;
    private final PreferenceManager preferenceManager;

    public NotificationHelper(Context context) {
        this.context = context.getApplicationContext();
        this.preferenceManager = new PreferenceManager(this.context);
        createChannels();
    }

    private void createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager == null) return;

            NotificationChannel budgetChannel = new NotificationChannel(
                CHANNEL_BUDGET_ALERTS,
                context.getString(R.string.notif_channel_budget_name),
                NotificationManager.IMPORTANCE_DEFAULT
            );
            budgetChannel.setDescription(context.getString(R.string.notif_channel_budget_desc));

            NotificationChannel goalChannel = new NotificationChannel(
                CHANNEL_SAVINGS_GOALS,
                context.getString(R.string.notif_channel_goals_name),
                NotificationManager.IMPORTANCE_DEFAULT
            );
            goalChannel.setDescription(context.getString(R.string.notif_channel_goals_desc));

            manager.createNotificationChannel(budgetChannel);
            manager.createNotificationChannel(goalChannel);
        }
    }

    public boolean canPostNotifications() {
        if (!preferenceManager.areNotificationsEnabled()) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    public void sendBudgetAlert(int notificationId, String title, String message) {
        if (!canPostNotifications()) return;
        postNotification(CHANNEL_BUDGET_ALERTS, notificationId, title, message);
    }

    public void sendGoalReachedNotification(int notificationId, String title, String message) {
        if (!canPostNotifications()) return;
        postNotification(CHANNEL_SAVINGS_GOALS, notificationId, title, message);
    }

    private void postNotification(String channelId, int id, String title, String message) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notif_budget)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true);

        try {
            NotificationManagerCompat.from(context).notify(id, builder.build());
        } catch (SecurityException ignored) {
            // Permission may have been revoked between check and notify
        }
    }
}
