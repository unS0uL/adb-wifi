package app.adbwifi.control;

import java.util.Locale;

public final class CountdownFormat {
    private CountdownFormat() { }

    public static String of(long ms) {
        long s = (Math.max(0, ms) + 999) / 1000;
        return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60);
    }
}
