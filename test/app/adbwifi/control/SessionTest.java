package app.adbwifi.control;

import static org.junit.Assert.*;
import org.junit.Test;

public class SessionTest {
    @Test public void timedRemainingCountsDown() {
        Session s = Session.timed(1000, Session.PRESET_MS);
        assertEquals(Session.PRESET_MS - 500, s.remainingMs(1500));
        assertEquals(0, s.remainingMs(1000 + Session.PRESET_MS + 5));
    }
    @Test public void nonTimedHaveNoRemaining() {
        assertEquals(0, Session.always().remainingMs(5));
        assertEquals(0, Session.untilReboot().remainingMs(5));
    }
    @Test public void timedRejectsNonPositive() {
        try { Session.timed(0, 0); fail(); } catch (IllegalArgumentException expected) { }
    }
    @Test public void isEnabledOnlyWhenNotOff() {
        assertFalse(Session.off().isEnabled());
        assertTrue(Session.always().isEnabled());
        assertTrue(Session.untilReboot().isEnabled());
        assertTrue(Session.timed(0, 1000).isEnabled());
    }
    @Test public void extendRestartsFromNow() {
        Session s = Session.timed(0, 1000).extend(500, 2000);
        assertEquals(Session.Kind.TIMED, s.kind);
        assertEquals(2500, s.deadline);
        assertFalse(s.deferred);
    }
    @Test public void extendTurnsUntilRebootIntoTimed() {
        assertEquals(Session.Kind.TIMED, Session.untilReboot().extend(0, 1000).kind);
        assertEquals(Session.Kind.TIMED, Session.always().extend(0, 1000).kind);
    }
    @Test public void extendOffStaysOff() {
        assertEquals(Session.Kind.OFF, Session.off().extend(0, 1000).kind);
    }
    @Test public void expiryDefersOnceWhenClientsConnected() {
        Session s = Session.timed(0, 1000);
        assertEquals(Session.Expiry.DEFER, s.onExpiry(1));
        Session d = s.deferredFrom(1000);
        assertEquals(1000 + Session.DEFER_MS, d.deadline);
        assertTrue(d.deferred);
        assertEquals(Session.Expiry.DISABLE, d.onExpiry(3));
    }
    @Test public void expiryDisablesWithoutClients() {
        assertEquals(Session.Expiry.DISABLE, Session.timed(0, 1000).onExpiry(0));
    }
    @Test public void warnsBeforeDeadline() {
        assertEquals(Session.PRESET_MS - Session.WARN_BEFORE_MS, Session.timed(0, Session.PRESET_MS).warnAt());
        assertTrue("warning must fall inside the preset", Session.WARN_BEFORE_MS < Session.PRESET_MS);
    }
    @Test public void bootMapping() {
        assertEquals(Session.Kind.OFF, StartOnBoot.OFF.toSession(5).kind);
        Session t = StartOnBoot.TIMED.toSession(5);
        assertEquals(Session.Kind.TIMED, t.kind);
        assertEquals(5 + Session.PRESET_MS, t.deadline);
        assertEquals(Session.Kind.ALWAYS, StartOnBoot.ALWAYS.toSession(5).kind);
    }
    @Test public void parseUnknownIsOff() {
        assertEquals(StartOnBoot.OFF, StartOnBoot.parse(null));
        assertEquals(StartOnBoot.OFF, StartOnBoot.parse("garbage"));
        assertEquals(StartOnBoot.ALWAYS, StartOnBoot.parse("ALWAYS"));
    }
}
