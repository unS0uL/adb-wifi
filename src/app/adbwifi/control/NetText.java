package app.adbwifi.control;

import java.util.Locale;

public final class NetText {
    private NetText() { }

    public static String ssid(String raw) {
        if (raw == null) return "Wi-Fi";
        String s = raw.trim();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) s = s.substring(1, s.length() - 1);
        if (s.isEmpty() || s.equals("<unknown ssid>") || s.equals("0x")) return "Wi-Fi";
        return s;
    }

    public static String mac(String raw) {
        if (raw == null) return "—";
        String m = raw.trim().toUpperCase(Locale.US);
        if (!m.matches("([0-9A-F]{2}:){5}[0-9A-F]{2}")) return "—";
        if (m.equals("02:00:00:00:00:00") || m.equals("00:00:00:00:00:00")) return "—";
        return m;
    }
}
