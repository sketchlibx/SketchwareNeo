package pro.sketchware.activities.editor.gradle;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import pro.sketchware.R;

public class GradleSyncNotifier {

    private static final String CHANNEL_ID = "gradle_sync";
    private static final int NOTIFICATION_ID = 7041;

    private GradleSyncNotifier() {
    }

    public static void progress(Context context, String scId, String message, int done, int total) {
        PendingIntent cancel = PendingIntent.getBroadcast(context, 0,
                new Intent(context, GradleSyncCancelReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        show(context, base(context, scId)
                .setContentTitle("Gradle sync")
                .setContentText(message)
                .setProgress(total, done, total == 0)
                .setOngoing(true)
                .addAction(R.drawable.ic_mtrl_close, "Cancel", cancel));
    }

    public static void finished(Context context, String scId, String title, String message) {
        show(context, base(context, scId)
                .setContentTitle(title)
                .setContentText(message)
                .setAutoCancel(true));
    }

    private static NotificationCompat.Builder base(Context context, String scId) {
        context.getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL_ID, "Gradle sync", NotificationManager.IMPORTANCE_LOW));
        Intent open = new Intent(context, ManageGradleActivity.class);
        open.putExtra("sc_id", scId);
        return new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setOnlyAlertOnce(true)
                .setContentIntent(PendingIntent.getActivity(context, 0, open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    private static void show(Context context, NotificationCompat.Builder builder) {
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        if (!manager.areNotificationsEnabled()) return;
        try {
            manager.notify(NOTIFICATION_ID, builder.build());
        } catch (SecurityException ignored) {
        }
    }
}
