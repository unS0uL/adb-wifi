package app.adbwifi.control;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

final class Notifier {
    private static final String CHANNEL = "adbwifi_expiry";
    private static final int ID = 1;
    private static final String TITLE = "ADB Wi-Fi turns off in " + Session.WARN_LABEL;
    private Notifier() { }

    static void warn(final Context c) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            public void run() {
                try { Toast.makeText(c, TITLE, Toast.LENGTH_LONG).show(); } catch (Exception ignored) { }
            }
        });
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(new NotificationChannel(CHANNEL, "ADB Wi-Fi", NotificationManager.IMPORTANCE_DEFAULT));
                b = new Notification.Builder(c, CHANNEL);
            } else {
                b = new Notification.Builder(c);
            }
            PendingIntent open = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT);
            b.setSmallIcon(R.drawable.icon).setContentTitle(TITLE)
             .setContentText("Open the app to extend").setContentIntent(open).setAutoCancel(true);
            nm.notify(ID, b.build());
        } catch (Exception ignored) { }
    }

    static void clear(Context c) {
        try { ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(ID); } catch (Exception ignored) { }
    }
}
