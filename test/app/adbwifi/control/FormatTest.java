package app.adbwifi.control;

import static org.junit.Assert.*;
import org.junit.Test;

public class FormatTest {
    static final String TABLE =
        "  sl  local_address rem_address   st tx_queue rx_queue tr tm->when retrnsmt   uid  timeout inode\n" +
        "   0: 00000000:15AE 00000000:0000 0A 00000000:00000000 00:00000000 00000000     0        0 1 1 0\n" +
        "   1: 0B0C0A0A:15AE 0A0C0A64:C350 01 00000000:00000000 00:00000000 00000000     0        0 2 1 0\n" +
        "   2: 0B0C0A0A:15AE 0A0C0A65:C351 01 00000000:00000000 00:00000000 00000000     0        0 3 1 0\n" +
        "   3: 0B0C0A0A:0050 0A0C0A64:C352 01 00000000:00000000 00:00000000 00000000     0        0 4 1 0\n" +
        "   4: 0B0C0A0A:15AE 0A0C0A66:C353 06 00000000:00000000 00:00000000 00000000     0        0 5 1 0\n";

    @Test public void countsOnlyEstablishedOnPort() {
        assertEquals(2, TcpTable.countEstablished(TABLE, 5550));
        assertEquals(1, TcpTable.countEstablished(TABLE, 80));
        assertEquals(0, TcpTable.countEstablished(TABLE, 9999));
    }
    @Test public void emptyAndGarbageGiveZero() {
        assertEquals(0, TcpTable.countEstablished("", 5550));
        assertEquals(0, TcpTable.countEstablished(null, 5550));
        assertEquals(0, TcpTable.countEstablished("junk\nmore junk", 5550));
    }
    @Test public void tcp6AddressesWork() {
        String t6 = "  sl  local_address remote_address st\n" +
            "   0: 0000000000000000FFFF00000B0C0A0A:15AE 0000000000000000FFFF00000A0C0A64:C350 01 x\n";
        assertEquals(1, TcpTable.countEstablished(t6, 5550));
    }
    @Test public void countdownFormat() {
        assertEquals("01:42:10", CountdownFormat.of(6130000));
        assertEquals("00:00:00", CountdownFormat.of(0));
        assertEquals("00:00:00", CountdownFormat.of(-5));
        assertEquals("00:00:01", CountdownFormat.of(1));
        assertEquals("02:00:00", CountdownFormat.of(7200000));
    }
    @Test public void ssidFallbacks() {
        assertEquals("MyHomeWiFi", NetText.ssid("\"MyHomeWiFi\""));
        assertEquals("Wi-Fi", NetText.ssid("<unknown ssid>"));
        assertEquals("Wi-Fi", NetText.ssid(null));
        assertEquals("Wi-Fi", NetText.ssid("\"\""));
    }
    @Test public void macValidation() {
        assertEquals("AA:BB:CC:DD:EE:FF", NetText.mac(" aa:bb:cc:dd:ee:ff\n"));
        assertEquals("—", NetText.mac("02:00:00:00:00:00"));
        assertEquals("—", NetText.mac("00:00:00:00:00:00"));
        assertEquals("—", NetText.mac("not a mac"));
        assertEquals("—", NetText.mac(null));
    }
    @Test public void bannerByApi() {
        String t = BannerText.text("192.168.0.10:5550", "app.adbwifi.control", 28);
        assertTrue(t.contains("adb -s 192.168.0.10:5550 shell pm grant app.adbwifi.control android.permission.WRITE_SECURE_SETTINGS"));
        String old = BannerText.text("IP?:5550", "app.adbwifi.control", 22);
        assertFalse(old.contains("pm grant"));
        assertTrue(old.contains("root"));
    }
    @Test public void listenerHintHasExactCommand() {
        String t = BannerText.listenerHint("192.168.0.10:5550", "app.adbwifi.control");
        assertTrue(t.contains("adb -s 192.168.0.10:5550 shell cmd notification allow_listener "
            + "app.adbwifi.control/app.adbwifi.control.BootService"));
    }
}
