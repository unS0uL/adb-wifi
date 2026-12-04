package app.adbwifi.control;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.FileReader;

final class Services {
    private Services() { }

    static SessionStore store(Context c) { return new SessionStore(new PrefsStore(c.getApplicationContext()), bootId()); }
    static AdbController controller(Context c) { return SystemBindings.controller(c.getApplicationContext()); }
    static TimerScheduler scheduler(Context c) { return new TimerScheduler(c.getApplicationContext()); }

    private static Lifecycle lifecycle;

    /** One instance per process: its lock is what serialises BootService, the alarm receiver and the screen. */
    static synchronized Lifecycle lifecycle(Context c) {
        if (lifecycle == null) {
            final Context app = c.getApplicationContext();
            final TimerScheduler sched = scheduler(app);
            lifecycle = new Lifecycle(store(app), controller(app),
                new Lifecycle.Timers() {
                    public void arm(Session s, long now) { sched.arm(s, now); }
                    public void cancel() { sched.cancel(); }
                },
                new Lifecycle.Alerts() {
                    public void warn() { Notifier.warn(app); }
                    public void clear() { Notifier.clear(app); }
                },
                new Lifecycle.ClientCounter() { public int count(int port) { return Clients.count(port); } });
        }
        return lifecycle;
    }

    static String bootId() {
        try {
            BufferedReader r = new BufferedReader(new FileReader("/proc/sys/kernel/random/boot_id"));
            try { String s = r.readLine(); return s == null ? "unknown" : s.trim(); } finally { r.close(); }
        } catch (Exception e) { return "unknown"; }
    }
}

final class PrefsStore implements KeyValueStore {
    private final SharedPreferences sp;
    PrefsStore(Context c) { sp = c.getSharedPreferences("adbwifi", Context.MODE_PRIVATE); }
    public String get(String k) { return sp.getString(k, null); }
    public void put(String k, String v) { sp.edit().putString(k, v).commit(); }
}
