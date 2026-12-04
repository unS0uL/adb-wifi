package app.adbwifi.control;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiManager;
import java.io.BufferedReader;
import java.io.FileReader;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;

final class NetworkInfoProvider {
    static final class Info {
        final String type, name, ip, mac;
        Info(String type, String name, String ip, String mac) { this.type = type; this.name = name; this.ip = ip; this.mac = mac; }
    }

    private NetworkInfoProvider() { }

    static Info read(Context c) {
        String type = "Wi-Fi", name = "Wi-Fi", iface = "wlan0";
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm.getActiveNetworkInfo();
            if (ni != null && ni.getType() == ConnectivityManager.TYPE_ETHERNET) {
                type = "Ethernet"; name = "Ethernet"; iface = "eth0";
            } else {
                WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                name = NetText.ssid(wm.getConnectionInfo().getSSID());
            }
        } catch (Exception ignored) { }
        return new Info(type, name, ip(iface), NetText.mac(file("/sys/class/net/" + iface + "/address")));
    }

    private static String ip(String iface) {
        try {
            NetworkInterface ni = NetworkInterface.getByName(iface);
            if (ni != null) for (InetAddress a : Collections.list(ni.getInetAddresses()))
                if (a instanceof Inet4Address && !a.isLoopbackAddress()) return a.getHostAddress();
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces()))
                for (InetAddress a : Collections.list(n.getInetAddresses()))
                    if (a instanceof Inet4Address && !a.isLoopbackAddress()) return a.getHostAddress();
        } catch (Exception ignored) { }
        return "IP?";
    }

    private static String file(String path) {
        try {
            BufferedReader r = new BufferedReader(new FileReader(path));
            try { return r.readLine(); } finally { r.close(); }
        } catch (Exception e) { return null; }
    }
}
