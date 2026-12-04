package app.adbwifi.control;

public final class SessionStore {
    public static final int DEFAULT_PORT = 5550;
    private final KeyValueStore kv;
    private final String bootId;

    public SessionStore(KeyValueStore kv, String bootId) { this.kv = kv; this.bootId = bootId; }

    public void save(Session s) {
        kv.put("session", s.kind.name() + "|" + s.deadline + "|" + s.deferred + "|" + bootId);
    }

    public Session load() {
        String v = kv.get("session");
        if (v == null) return Session.off();
        String[] p = v.split("\\|", -1);
        if (p.length != 4 || !p[3].equals(bootId)) return Session.off();
        try {
            return Session.of(Session.Kind.valueOf(p[0]), Long.parseLong(p[1]), Boolean.parseBoolean(p[2]));
        } catch (RuntimeException e) {
            return Session.off();
        }
    }

    /** True once per boot: the first caller wins. An unknown boot id cannot be de-duplicated, so it never blocks. */
    public boolean claimBoot() {
        if ("unknown".equals(bootId)) return true;
        if (bootId.equals(kv.get("boot_claimed"))) return false;
        kv.put("boot_claimed", bootId);
        return true;
    }

    public StartOnBoot startOnBoot() { return StartOnBoot.parse(kv.get("start_on_boot")); }
    public void setStartOnBoot(StartOnBoot v) { kv.put("start_on_boot", v.name()); }

    public int port() {
        try {
            int p = Integer.parseInt(kv.get("port"));
            return valid(p) ? p : DEFAULT_PORT;
        } catch (RuntimeException e) {
            return DEFAULT_PORT;
        }
    }

    public boolean setPort(int p) {
        if (!valid(p)) return false;
        kv.put("port", String.valueOf(p));
        return true;
    }

    private static boolean valid(int p) { return p >= 1024 && p <= 65535; }
}
