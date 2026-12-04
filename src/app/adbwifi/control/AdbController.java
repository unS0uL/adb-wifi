package app.adbwifi.control;

public final class AdbController {
    public static final String PROP = "service.adb.tcp.port";
    public static final long RESTART_PAUSE_MS = 800;

    public interface Props { boolean set(String key, String value); String get(String key); }
    public interface AdbSetting { boolean set(boolean on); boolean isOn(); }
    public interface Sleeper { void sleep(long ms); }

    public static final class Result {
        public final boolean ok;
        public final String error;
        private Result(boolean ok, String error) { this.ok = ok; this.error = error; }
        public static Result ok() { return new Result(true, ""); }
        public static Result fail(String error) { return new Result(false, error); }
    }

    private final Props props;
    private final AdbSetting setting;
    private final Sleeper sleeper;

    public AdbController(Props props, AdbSetting setting, Sleeper sleeper) {
        this.props = props; this.setting = setting; this.sleeper = sleeper;
    }

    public Result enable(int port) {
        if (!props.set(PROP, String.valueOf(port))) return Result.fail("setprop");
        return restart();
    }

    public Result disable() {
        if (!props.set(PROP, "-1")) return Result.fail("setprop");
        return restart();
    }

    public Result setUsb(boolean on) { return setting.set(on) ? Result.ok() : Result.fail("permission"); }
    public boolean isUsbOn() { return setting.isOn(); }
    public boolean isListening(int port) { return String.valueOf(port).equals(props.get(PROP)) && setting.isOn(); }

    private Result restart() {
        if (!setting.set(false)) return Result.fail("permission");
        sleeper.sleep(RESTART_PAUSE_MS);
        if (!setting.set(true)) return Result.fail("permission");
        return Result.ok();
    }
}
