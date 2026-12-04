package app.adbwifi.control;

import static org.junit.Assert.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class AdbControllerTest {
    static final class Fake implements AdbController.Props, AdbController.AdbSetting, AdbController.Sleeper {
        final List<String> log = new ArrayList<String>();
        boolean propOk = true, settingOk = true, on = true; String port = "";
        public boolean set(String k, String v) { log.add("prop " + v); if (propOk) port = v; return propOk; }
        public String get(String k) { return port; }
        public boolean set(boolean b) { log.add("adb " + b); if (settingOk) on = b; return settingOk; }
        public boolean isOn() { return on; }
        public void sleep(long ms) { log.add("sleep " + ms); }
    }
    static AdbController ctl(Fake f) { return new AdbController(f, f, f); }

    @Test public void enableSetsPortThenRestartsAdbd() {
        Fake f = new Fake();
        assertTrue(ctl(f).enable(5550).ok);
        assertEquals("[prop 5550, adb false, sleep 800, adb true]", f.log.toString());
        assertTrue(ctl(f).isListening(5550));
    }
    @Test public void disableClearsPortAndRestarts() {
        Fake f = new Fake(); f.port = "5550";
        assertTrue(ctl(f).disable().ok);
        assertEquals("[prop -1, adb false, sleep 800, adb true]", f.log.toString());
        assertFalse(ctl(f).isListening(5550));
    }
    @Test public void setpropFailureTouchesNothingElse() {
        Fake f = new Fake(); f.propOk = false;
        AdbController.Result r = ctl(f).enable(5550);
        assertFalse(r.ok);
        assertEquals("setprop", r.error);
        assertEquals("[prop 5550]", f.log.toString());
    }
    @Test public void missingPermissionIsReported() {
        Fake f = new Fake(); f.settingOk = false;
        AdbController.Result r = ctl(f).enable(5550);
        assertFalse(r.ok);
        assertEquals("permission", r.error);
    }
    @Test public void notListeningWhenAdbDisabledOrOtherPort() {
        Fake f = new Fake(); f.port = "5550"; f.on = false;
        assertFalse(ctl(f).isListening(5550));
        f.on = true; f.port = "5555";
        assertFalse(ctl(f).isListening(5550));
    }
    @Test public void usbToggle() {
        Fake f = new Fake();
        assertTrue(ctl(f).setUsb(false).ok);
        assertFalse(ctl(f).isUsbOn());
    }
}
