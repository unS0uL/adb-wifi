package app.adbwifi.control;

public enum StartOnBoot {
    OFF, TIMED, ALWAYS;

    public static StartOnBoot parse(String s) {
        if (s != null) for (StartOnBoot v : values()) if (v.name().equals(s)) return v;
        return OFF;
    }

    public Session toSession(long nowElapsed) {
        switch (this) {
            case TIMED: return Session.timed(nowElapsed, Session.PRESET_MS);
            case ALWAYS: return Session.always();
            default: return Session.off();
        }
    }
}
