package app.adbwifi.control;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public final class TimerScheduler {
    static final String ACTION_WARN = "app.adbwifi.control.WARN";
    static final String ACTION_EXPIRE = "app.adbwifi.control.EXPIRE";
    private final Context ctx;
    private final AlarmManager am;

    TimerScheduler(Context ctx) {
        this.ctx = ctx;
        this.am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
    }

    void arm(Session s, long nowElapsed) {
        cancel();
        if (s.kind != Session.Kind.TIMED) return;
        if (s.warnAt() > nowElapsed) set(s.warnAt(), pi(ACTION_WARN));
        set(s.deadline, pi(ACTION_EXPIRE));
    }

    void cancel() {
        am.cancel(pi(ACTION_WARN));
        am.cancel(pi(ACTION_EXPIRE));
    }

    private void set(long triggerElapsed, PendingIntent pi) {
        try {
            if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerElapsed, pi);
            else if (Build.VERSION.SDK_INT >= 19) am.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerElapsed, pi);
            else am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerElapsed, pi);
        } catch (SecurityException e) {
            am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerElapsed, pi);
        }
    }

    private PendingIntent pi(String action) {
        Intent i = new Intent(ctx, ExpiryReceiver.class).setAction(action);
        return PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
