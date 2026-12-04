package app.adbwifi.control;

import static org.junit.Assert.*;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class SessionStoreTest {
    static final class MapStore implements KeyValueStore {
        final Map<String, String> m = new HashMap<String, String>();
        public String get(String k) { return m.get(k); }
        public void put(String k, String v) { m.put(k, v); }
    }

    @Test public void roundTripInSameBoot() {
        MapStore kv = new MapStore();
        new SessionStore(kv, "boot-A").save(Session.timed(100, 5000));
        Session s = new SessionStore(kv, "boot-A").load();
        assertEquals(Session.Kind.TIMED, s.kind);
        assertEquals(5100, s.deadline);
    }
    @Test public void sessionFromOtherBootIsOff() {
        MapStore kv = new MapStore();
        new SessionStore(kv, "boot-A").save(Session.always());
        assertEquals(Session.Kind.OFF, new SessionStore(kv, "boot-B").load().kind);
    }
    @Test public void missingOrGarbageIsOff() {
        MapStore kv = new MapStore();
        assertEquals(Session.Kind.OFF, new SessionStore(kv, "b").load().kind);
        kv.put("session", "not|valid");
        assertEquals(Session.Kind.OFF, new SessionStore(kv, "b").load().kind);
        kv.put("session", "TIMED|x|false|b");
        assertEquals(Session.Kind.OFF, new SessionStore(kv, "b").load().kind);
    }
    @Test public void startOnBootDefaultsToOff() {
        SessionStore st = new SessionStore(new MapStore(), "b");
        assertEquals(StartOnBoot.OFF, st.startOnBoot());
        st.setStartOnBoot(StartOnBoot.TIMED);
        assertEquals(StartOnBoot.TIMED, st.startOnBoot());
    }
    @Test public void portDefaultsAndValidates() {
        SessionStore st = new SessionStore(new MapStore(), "b");
        assertEquals(5550, st.port());
        assertTrue(st.setPort(5555));
        assertEquals(5555, st.port());
        assertFalse(st.setPort(80));
        assertFalse(st.setPort(70000));
        assertEquals(5555, st.port());
    }

    @Test public void bootIsClaimedOncePerBoot() {
        MapStore kv = new MapStore();
        assertTrue(new SessionStore(kv, "b1").claimBoot());
        assertFalse(new SessionStore(kv, "b1").claimBoot());
        assertTrue(new SessionStore(kv, "b2").claimBoot());
    }
    @Test public void unknownBootIdNeverBlocks() {
        MapStore kv = new MapStore();
        assertTrue(new SessionStore(kv, "unknown").claimBoot());
        assertTrue(new SessionStore(kv, "unknown").claimBoot());
    }
}
