package app.adbwifi.control;

import java.util.Locale;

public final class TcpTable {
    private TcpTable() { }

    /** Rows of /proc/net/tcp[6]: "0: LOCAL:PORT REMOTE:PORT ST ..."; ESTABLISHED is "01". */
    public static int countEstablished(String table, int localPort) {
        if (table == null) return 0;
        String hex = String.format(Locale.US, "%04X", localPort);
        int n = 0;
        for (String line : table.split("\n")) {
            String[] f = line.trim().split("\\s+");
            if (f.length < 4 || !f[0].endsWith(":")) continue;
            int c = f[1].lastIndexOf(':');
            if (c < 0) continue;
            if (f[1].substring(c + 1).equalsIgnoreCase(hex) && f[3].equals("01")) n++;
        }
        return n;
    }
}
