package app.adbwifi.control;

import java.io.BufferedReader;
import java.io.FileReader;

final class Clients {
    private Clients() { }

    static int count(int port) {
        return TcpTable.countEstablished(read("/proc/net/tcp"), port)
             + TcpTable.countEstablished(read("/proc/net/tcp6"), port);
    }

    private static String read(String path) {
        StringBuilder sb = new StringBuilder();
        try {
            BufferedReader r = new BufferedReader(new FileReader(path));
            try { String l; while ((l = r.readLine()) != null) sb.append(l).append('\n'); } finally { r.close(); }
        } catch (Exception e) { return ""; }
        return sb.toString();
    }
}
