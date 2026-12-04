package app.adbwifi.control;

public final class BannerText {
    private BannerText() { }

    public static String text(String target, String pkg, int sdk) {
        if (sdk >= 23) {
            return "Permission missing — run on your computer:\nadb -s " + target + " shell pm grant " + pkg
                + " android.permission.WRITE_SECURE_SETTINGS";
        }
        return "Permission missing. This Android version cannot grant it from adb: install the app as a system app "
            + "or use root to grant WRITE_SECURE_SETTINGS.";
    }

    /** Shown when "Start on boot" is on but the system has not bound BootService (needs a one-time adb command). */
    public static String listenerHint(String target, String pkg) {
        return "Boot start is inactive. Run on your computer:\nadb -s " + target
            + " shell cmd notification allow_listener " + pkg + "/" + pkg + ".BootService";
    }
}
