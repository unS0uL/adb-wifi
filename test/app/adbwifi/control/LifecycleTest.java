package app.adbwifi.control;

import static org.junit.Assert.*;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

public class LifecycleTest {
    static final class Sys implements AdbController.Props, AdbController.AdbSetting, AdbController.Sleeper {
        volatile String port = ""; volatile boolean on = true;
        volatile CountDownLatch pause, entered;
        public boolean set(String k, String v) { port = v; return true; }
        public String get(String k) { return port; }
        public boolean set(boolean b) { on = b; return true; }
        public boolean isOn() { return on; }
        public void sleep(long ms) {
            if (pause == null) return;
            entered.countDown();
            try { pause.await(5, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }
    static final class Timers implements Lifecycle.Timers {
        volatile Session last; volatile int armed;
        public synchronized void arm(Session s, long now) { last = s; armed = s.kind == Session.Kind.TIMED ? 1 : 0; }
        public synchronized void cancel() { armed = 0; }
    }
    static final class Alerts implements Lifecycle.Alerts {
        volatile int warns, clears;
        public void warn() { warns++; }
        public void clear() { clears++; }
    }
    static final class Mem implements KeyValueStore {
        final Map<String, String> m = new HashMap<String, String>();
        public synchronized String get(String k) { return m.get(k); }
        public synchronized void put(String k, String v) { m.put(k, v); }
    }

    final Sys sys = new Sys(); final Timers timers = new Timers(); final Alerts alerts = new Alerts();
    final SessionStore store = new SessionStore(new Mem(), "boot-1");
    volatile int clients = 0;
    final Lifecycle life = new Lifecycle(store, new AdbController(sys, sys, sys), timers, alerts,
        new Lifecycle.ClientCounter() { public int count(int port) { return clients; } });

    /** Runs r on a thread that stops inside the adbd restart pause; returns once it is there. */
    Thread frozen(Runnable r) throws Exception {
        sys.pause = new CountDownLatch(1); sys.entered = new CountDownLatch(1);
        Thread t = new Thread(r); t.start();
        assertTrue("worker never reached the adbd restart", sys.entered.await(5, TimeUnit.SECONDS));
        return t;
    }

    @Test public void screenPollDuringBootStartDoesNotDropTheSession() throws Exception {
        store.setStartOnBoot(StartOnBoot.TIMED);
        Thread boot = frozen(new Runnable() { public void run() { life.bootStart(1000); } });
        final Lifecycle.Snapshot[] snap = new Lifecycle.Snapshot[1];
        Thread poll = new Thread(new Runnable() { public void run() { snap[0] = life.snapshot(); } });
        poll.start();
        Thread.sleep(300);                       // poll must be waiting, not reading the half-restarted adbd
        sys.pause.countDown();
        boot.join(5000); poll.join(5000);
        assertEquals(Session.Kind.TIMED, store.load().kind);
        assertEquals(Session.Kind.TIMED, timers.last.kind);
        assertEquals(1, timers.armed);
        assertTrue(snap[0].listening);
    }

    @Test public void extendDuringExpiryDoesNotLeaveOrphanTimers() throws Exception {
        sys.port = "5550"; sys.on = true;
        store.save(Session.timed(0, 1000));
        Thread expire = frozen(new Runnable() { public void run() { life.onExpire(5000); } });
        final boolean[] extended = new boolean[1];
        Thread extend = new Thread(new Runnable() { public void run() { extended[0] = life.extend(5100); } });
        extend.start();
        Thread.sleep(300);
        sys.pause.countDown();
        expire.join(5000); extend.join(5000);
        assertFalse("ADB is off, extending must be refused", extended[0]);
        assertEquals(Session.Kind.OFF, store.load().kind);
        assertEquals("no alarms may outlive a disabled session", 0, timers.armed);
        assertFalse(life.snapshot().listening);
    }

    @Test public void expiryDefersOnceWithClientThenDisables() {
        sys.port = "5550"; sys.on = true; clients = 1;
        store.save(Session.timed(0, 1000));
        life.onExpire(1000);
        assertTrue(life.snapshot().listening);
        assertEquals(1000 + Session.DEFER_MS, store.load().deadline);
        assertEquals(1, timers.armed);
        life.onExpire(1000 + Session.DEFER_MS);
        assertFalse(life.snapshot().listening);
        assertEquals(Session.Kind.OFF, store.load().kind);
        assertEquals(0, timers.armed);
        assertEquals(1, alerts.clears);
    }

    @Test public void warnOnlyForTimedSession() {
        life.onWarn();
        assertEquals(0, alerts.warns);
        store.save(Session.timed(0, 1000));
        life.onWarn();
        assertEquals(1, alerts.warns);
    }

    @Test public void bootStartRunsOncePerBootAndHonoursOff() {
        life.bootStart(10);                                   // StartOnBoot.OFF by default
        assertFalse(life.snapshot().listening);
        store.setStartOnBoot(StartOnBoot.ALWAYS);
        life.bootStart(20);                                   // already claimed in this boot
        assertFalse(life.snapshot().listening);
    }

    @Test public void bootStartAlwaysEnablesAndSnapshotKeepsIt() {
        store.setStartOnBoot(StartOnBoot.ALWAYS);
        life.bootStart(10);
        Lifecycle.Snapshot s = life.snapshot();
        assertTrue(s.listening);
        assertEquals(Session.Kind.ALWAYS, s.session.kind);
        assertEquals(0, timers.armed);
    }

    @Test public void enableDisableAndExtendFlow() {
        assertTrue(life.enable(Session.Kind.TIMED, 100).ok);
        assertEquals(Session.Kind.TIMED, store.load().kind);
        assertEquals(1, timers.armed);
        assertTrue(life.extend(200));
        assertEquals(200 + Session.PRESET_MS, store.load().deadline);
        assertTrue(life.disable().ok);
        assertEquals(Session.Kind.OFF, store.load().kind);
        assertEquals(0, timers.armed);
        assertFalse(life.extend(300));
    }

    @Test public void snapshotResetsStaleSessionWhenAdbIsOff() {
        store.save(Session.timed(0, 1000));                   // session says ON, system says OFF
        Lifecycle.Snapshot s = life.snapshot();
        assertFalse(s.listening);
        assertEquals(Session.Kind.OFF, s.session.kind);
        assertEquals(0, timers.armed);
    }

    @Test public void pickingStartOnBootNeverStartsAdbInTheSameBoot() {
        life.pickStartOnBoot(StartOnBoot.ALWAYS);
        life.bootStart(10);
        assertFalse(life.snapshot().listening);
        assertEquals(StartOnBoot.ALWAYS, store.startOnBoot());
    }
}
