package app.adbwifi.control;

import android.content.Context;
import android.service.notification.NotificationListenerService;
import android.os.SystemClock;
import android.util.Log;

/**
 * Bound by the system at boot once it is listed in enabled_notification_listeners. The firmware drops
 * BOOT_COMPLETED for third-party apps, but binds listener services itself. Ignores all notifications.
 */
public final class BootService extends NotificationListenerService {
    /** True while the system has this service bound (the app uses it to show a hint when boot start cannot work). */
    static volatile boolean connected;

    @Override public void onListenerDisconnected() { connected = false; }

    @Override public void onListenerConnected() {
        connected = true;
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            public void run() {
                try { Services.lifecycle(app).bootStart(SystemClock.elapsedRealtime()); }
                catch (Throwable t) { Log.w("adbwifi", "boot service start failed", t); }
            }
        }).start();
    }
}
