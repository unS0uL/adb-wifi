package app.adbwifi.control;

import android.content.ContentResolver;
import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import java.io.BufferedReader;
import java.io.InputStreamReader;

final class SystemBindings {
    private SystemBindings() { }

    static AdbController controller(Context c) {
        final ContentResolver cr = c.getContentResolver();
        AdbController.Props props = new AdbController.Props() {
            public boolean set(String k, String v) {
                try {
                    Process p = new ProcessBuilder("setprop", k, v).redirectErrorStream(true).start();
                    p.getInputStream().close();
                    return p.waitFor() == 0;
                } catch (Exception e) { return false; }
            }
            public String get(String k) { return getprop(k); }
        };
        AdbController.AdbSetting setting = new AdbController.AdbSetting() {
            @SuppressWarnings("deprecation")
            public boolean set(boolean on) {
                try {
                    if (Build.VERSION.SDK_INT >= 17) Settings.Global.putInt(cr, Settings.Global.ADB_ENABLED, on ? 1 : 0);
                    else Settings.Secure.putInt(cr, Settings.Secure.ADB_ENABLED, on ? 1 : 0);
                    return true;
                } catch (SecurityException e) { return false; }
            }
            @SuppressWarnings("deprecation")
            public boolean isOn() {
                if (Build.VERSION.SDK_INT >= 17) return Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) == 1;
                return Settings.Secure.getInt(cr, Settings.Secure.ADB_ENABLED, 0) == 1;
            }
        };
        AdbController.Sleeper sleeper = new AdbController.Sleeper() {
            public void sleep(long ms) {
                try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        };
        return new AdbController(props, setting, sleeper);
    }

    static String getprop(String key) {
        try {
            Process p = new ProcessBuilder("getprop", key).redirectErrorStream(true).start();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line = r.readLine();
            r.close();
            p.waitFor();
            return line == null ? "" : line.trim();
        } catch (Exception e) { return ""; }
    }
}
