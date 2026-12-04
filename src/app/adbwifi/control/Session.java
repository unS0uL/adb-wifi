package app.adbwifi.control;

public final class Session {
    public enum Kind { OFF, TIMED, UNTIL_REBOOT, ALWAYS }
    public enum Expiry { DISABLE, DEFER }

    // Presets. For a quick test build use 2 minutes / "2 minutes" and WARN_BEFORE_MS = 1 min / "1 minute".
    public static final long PRESET_MS = 2L * 60 * 60 * 1000;
    public static final String PRESET_LABEL = "2 hours";
    public static final long WARN_BEFORE_MS = 5L * 60 * 1000;
    public static final String WARN_LABEL = "5 minutes";
    public static final long DEFER_MS = 5L * 60 * 1000;

    public final Kind kind;
    public final long deadline;
    public final boolean deferred;

    private Session(Kind kind, long deadline, boolean deferred) {
        this.kind = kind; this.deadline = deadline; this.deferred = deferred;
    }

    public static Session of(Kind kind, long deadline, boolean deferred) { return new Session(kind, deadline, deferred); }
    public static Session off() { return new Session(Kind.OFF, 0, false); }
    public static Session untilReboot() { return new Session(Kind.UNTIL_REBOOT, 0, false); }
    public static Session always() { return new Session(Kind.ALWAYS, 0, false); }
    public static Session timed(long nowElapsed, long durationMs) {
        if (durationMs <= 0) throw new IllegalArgumentException("duration must be positive");
        return new Session(Kind.TIMED, nowElapsed + durationMs, false);
    }

    public boolean isEnabled() { return kind != Kind.OFF; }
    public long remainingMs(long now) { return kind == Kind.TIMED ? Math.max(0, deadline - now) : 0; }
    public Session extend(long now, long durationMs) { return kind == Kind.OFF ? this : timed(now, durationMs); }
    public Expiry onExpiry(int clients) { return (!deferred && clients > 0) ? Expiry.DEFER : Expiry.DISABLE; }
    public Session deferredFrom(long now) { return new Session(Kind.TIMED, now + DEFER_MS, true); }
    public long warnAt() { return deadline - WARN_BEFORE_MS; }
}
