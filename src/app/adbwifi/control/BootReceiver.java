package app.adbwifi.control;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.util.Log;

public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, final Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        final PendingResult pr = goAsync();
        final Context app = ctx.getApplicationContext();
        new Thread(new Runnable() {
            public void run() {
                try { Services.lifecycle(app).bootStart(SystemClock.elapsedRealtime()); }
                catch (Throwable t) { Log.w("adbwifi", "boot start failed", t); }
                finally { pr.finish(); }
            }
        }).start();
    }
}
