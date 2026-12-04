package app.adbwifi.control;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.util.Log;

public final class ExpiryReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, final Intent intent) {
        final PendingResult pr = goAsync();
        final Context app = ctx.getApplicationContext();
        new Thread(new Runnable() {
            public void run() {
                try { handle(app, intent.getAction()); }
                catch (Throwable t) { Log.w("adbwifi", "expiry failed", t); }
                finally { pr.finish(); }
            }
        }).start();
    }

    static void handle(Context c, String action) {
        Lifecycle life = Services.lifecycle(c);
        if (TimerScheduler.ACTION_WARN.equals(action)) life.onWarn();
        else if (TimerScheduler.ACTION_EXPIRE.equals(action)) life.onExpire(SystemClock.elapsedRealtime());
    }
}
