package app.adbwifi.control;

/**
 * The only place that changes the session together with the real ADB state. BootService, the alarm
 * receiver and the screen all run in one process on different threads; every transition holds one
 * lock, so a screen poll can never see the half-restarted adbd of a boot start or an expiry and drop
 * the session, and an "extend" can never be saved after the expiry already switched ADB off.
 */
public final class Lifecycle {
    public interface Timers { void arm(Session s, long nowElapsed); void cancel(); }
    public interface Alerts { void warn(); void clear(); }
    public interface ClientCounter { int count(int port); }

    public static final class Snapshot {
        public final int port;
        public final boolean listening, usbOn;
        public final Session session;
        Snapshot(int port, boolean listening, boolean usbOn, Session session) {
            this.port = port; this.listening = listening; this.usbOn = usbOn; this.session = session;
        }
    }

    private final Object lock = new Object();
    private final SessionStore store;
    private final AdbController adb;
    private final Timers timers;
    private final Alerts alerts;
    private final ClientCounter clients;

    public Lifecycle(SessionStore store, AdbController adb, Timers timers, Alerts alerts, ClientCounter clients) {
        this.store = store; this.adb = adb; this.timers = timers; this.alerts = alerts; this.clients = clients;
    }

    /** Start-on-boot action; runs once per boot no matter who calls it (BootService or BootReceiver). */
    public void bootStart(long now) {
        synchronized (lock) {
            if (!store.claimBoot()) return;
            Session s = store.startOnBoot().toSession(now);
            store.save(s);
            if (!s.isEnabled()) return;
            if (!adb.enable(store.port()).ok) { store.save(Session.off()); return; }
            timers.arm(s, now);
        }
    }

    /** The user picked a "Start on boot" option: remember it and mark this boot handled so ADB is not started now. */
    public void pickStartOnBoot(StartOnBoot v) {
        synchronized (lock) {
            store.claimBoot();
            store.setStartOnBoot(v);
        }
    }

    public void onWarn() {
        synchronized (lock) {
            if (store.load().kind == Session.Kind.TIMED) alerts.warn();
        }
    }

    public void onExpire(long now) {
        synchronized (lock) {
            Session s = store.load();
            if (s.kind != Session.Kind.TIMED) return;
            if (s.onExpiry(clients.count(store.port())) == Session.Expiry.DEFER) {
                Session d = s.deferredFrom(now);
                store.save(d);
                timers.arm(d, now);
                return;
            }
            adb.disable();
            store.save(Session.off());
            timers.cancel();
            alerts.clear();
        }
    }

    public AdbController.Result enable(Session.Kind kind, long now) {
        synchronized (lock) {
            AdbController.Result r = adb.enable(store.port());
            if (!r.ok) return r;
            Session s = kind == Session.Kind.TIMED ? Session.timed(now, Session.PRESET_MS) : Session.untilReboot();
            store.save(s);
            timers.arm(s, now);
            return r;
        }
    }

    public AdbController.Result disable() {
        synchronized (lock) {
            AdbController.Result r = adb.disable();
            store.save(Session.off());
            timers.cancel();
            alerts.clear();
            return r;
        }
    }

    /** Restarts the preset timer. False when ADB is not listening any more (for example it just expired). */
    public boolean extend(long now) {
        synchronized (lock) {
            if (!adb.isListening(store.port())) return false;
            Session s = Session.timed(now, Session.PRESET_MS);
            store.save(s);
            timers.arm(s, now);
            alerts.clear();
            return true;
        }
    }

    public AdbController.Result setUsb(boolean on) {
        synchronized (lock) { return adb.setUsb(on); }
    }

    /** Real state plus the session; a session that claims ADB is on while it is off is reset here. */
    public Snapshot snapshot() {
        synchronized (lock) {
            int port = store.port();
            boolean listening = adb.isListening(port);
            Session s = store.load();
            if (!listening && s.isEnabled()) {
                store.save(Session.off());
                timers.cancel();
                s = Session.off();
            }
            return new Snapshot(port, listening, adb.isUsbOn(), s);
        }
    }
}
