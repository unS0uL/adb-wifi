package app.adbwifi.control;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String WSS = "android.permission.WRITE_SECURE_SETTINGS";

    private static final class UiState {
        boolean permitted, listening, usbOn;
        Session session; int port, clients; StartOnBoot boot;
        NetworkInfoProvider.Info net; String serial, version;
    }

    private SessionStore store; private Lifecycle life;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private TextView banner, status, connect, timer, err, clientsView, net, footer, bootHint;
    private Button btnA, btnB, usb; private EditText port;
    private final RadioButton[] boot = new RadioButton[3];
    private volatile String error = "";
    private volatile boolean listeningNow, usbNow;

    private final Runnable tick = new Runnable() {
        public void run() { io.execute(new Runnable() { public void run() { poll(); } }); ui.postDelayed(this, 1000); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Services.store(this); life = Services.lifecycle(this);
        buildUi();
        btnA.requestFocus();
    }

    @Override protected void onResume() { super.onResume(); tick.run(); }
    @Override protected void onPause() { super.onPause(); ui.removeCallbacks(tick); }
    @Override protected void onDestroy() { super.onDestroy(); io.shutdown(); }

    // ---- UI ----
    private TextView text(int sp, int color) {
        TextView t = new TextView(this); t.setTextSize(sp); t.setTextColor(color); t.setPadding(0, 8, 0, 8); return t;
    }

    private Button button(String label) {
        Button x = new Button(this); x.setText(label); x.setTextSize(22); x.setAllCaps(false); x.setFocusable(true);
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{-android.R.attr.state_enabled}, new ColorDrawable(0xFF2A2A2A));
        d.addState(new int[]{android.R.attr.state_focused}, new ColorDrawable(0xFF1E88E5));
        d.addState(new int[]{}, new ColorDrawable(0xFF37474F));
        x.setBackground(d); x.setPadding(32, 24, 32, 24);
        return x;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(64, 40, 64, 40);
        ScrollView sv = new ScrollView(this); sv.setFillViewport(true); sv.addView(root); setContentView(sv);

        banner = text(18, 0xFFFFFFFF); banner.setBackgroundColor(0xFFB71C1C); banner.setPadding(24, 16, 24, 16); banner.setVisibility(View.GONE);
        root.addView(banner);
        status = text(30, 0xFFFFFFFF); root.addView(status);
        connect = text(22, 0xFF90CAF9); root.addView(connect);
        timer = text(18, 0xFFBDBDBD); root.addView(timer);
        err = text(18, 0xFFEF5350); root.addView(err);

        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setPadding(0, 16, 0, 16);
        btnA = button("Enable for " + Session.PRESET_LABEL); btnB = button("Enable until reboot");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f); lp.setMargins(0, 0, 24, 0);
        row.addView(btnA, lp); row.addView(btnB, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row);

        TextView bootTitle = text(16, 0xFF9E9E9E); bootTitle.setText("START ON BOOT"); root.addView(bootTitle);
        RadioGroup g = new RadioGroup(this); g.setOrientation(RadioGroup.HORIZONTAL);
        String[] labels = {"Off", "For " + Session.PRESET_LABEL, "Always"};
        for (int i = 0; i < 3; i++) {
            final StartOnBoot v = StartOnBoot.values()[i];
            boot[i] = new RadioButton(this); boot[i].setText(labels[i]); boot[i].setTextSize(22); boot[i].setFocusable(true); boot[i].setId(1000 + i);
            boot[i].setOnClickListener(new View.OnClickListener() { public void onClick(View x) {
                io.execute(new Runnable() { public void run() {
                    life.pickStartOnBoot(v);
                } });
            } });
            g.addView(boot[i]);
        }
        root.addView(g);
        bootHint = text(16, 0xFFFFCC80); bootHint.setVisibility(View.GONE); root.addView(bootHint);

        usb = button("USB debugging  [OFF]");
        root.addView(usb, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout pr = new LinearLayout(this); pr.setOrientation(LinearLayout.HORIZONTAL); pr.setPadding(0, 16, 0, 16);
        TextView portLabel = text(22, 0xFFFFFFFF); portLabel.setText("Port   "); pr.addView(portLabel);
        port = new EditText(this); port.setInputType(InputType.TYPE_CLASS_NUMBER); port.setTextSize(22); port.setSingleLine(true); port.setMinEms(5);
        port.setOnFocusChangeListener(new View.OnFocusChangeListener() { public void onFocusChange(View v, boolean has) { if (!has) commitPort(); } });
        pr.addView(port); root.addView(pr);

        net = text(20, 0xFFFFFFFF); root.addView(net);
        clientsView = text(20, 0xFFFFFFFF); root.addView(clientsView);
        footer = text(14, 0xFF757575); root.addView(footer);

        btnA.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            act(new Runnable() { public void run() { if (listeningNow) doDisable(); else doEnable(Session.Kind.TIMED); } }); } });
        btnB.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            act(new Runnable() { public void run() { if (listeningNow) doExtend(); else doEnable(Session.Kind.UNTIL_REBOOT); } }); } });
        usb.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            act(new Runnable() { public void run() {
                AdbController.Result r = life.setUsb(!usbNow); error = r.ok ? "" : "Failed: " + r.error; } }); } });
    }

    private void commitPort() {
        try {
            if (!store.setPort(Integer.parseInt(port.getText().toString().trim()))) error = "Port must be 1024–65535";
            else error = "";
        } catch (NumberFormatException e) { error = "Port must be 1024–65535"; }
        port.setText(String.valueOf(store.port()));
    }

    // ---- actions (background thread) ----
    private void act(final Runnable r) {
        io.execute(new Runnable() { public void run() {
            try { r.run(); } catch (Throwable t) { error = "Failed: " + t; }
            poll();
        } });
    }

    private void doEnable(Session.Kind kind) {
        AdbController.Result r = life.enable(kind, SystemClock.elapsedRealtime());
        error = r.ok ? "" : "Failed: " + r.error;
    }

    private void doDisable() {
        AdbController.Result r = life.disable();
        error = r.ok ? "" : "Failed: " + r.error;
    }

    private void doExtend() {
        error = life.extend(SystemClock.elapsedRealtime()) ? "" : "ADB Wi-Fi is already off";
    }

    // ---- state ----
    private void poll() {
        final UiState s = new UiState();
        s.permitted = checkCallingOrSelfPermission(WSS) == PackageManager.PERMISSION_GRANTED;
        Lifecycle.Snapshot snap = life.snapshot();
        s.port = snap.port; s.listening = snap.listening; s.usbOn = snap.usbOn; s.session = snap.session;
        s.clients = s.listening ? Clients.count(s.port) : 0;
        s.net = NetworkInfoProvider.read(this); s.serial = SystemBindings.getprop("ro.serialno"); s.boot = store.startOnBoot();
        s.version = versionName();
        ui.post(new Runnable() { public void run() { render(s); } });
    }

    private String versionName() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return "?"; }
    }

    private void render(UiState s) {
        listeningNow = s.listening; usbNow = s.usbOn;
        banner.setVisibility(s.permitted ? View.GONE : View.VISIBLE);
        if (!s.permitted) banner.setText(BannerText.text(s.net.ip + ":" + s.port, getPackageName(), Build.VERSION.SDK_INT));
        status.setText(s.listening ? "● ENABLED" : "○ DISABLED");
        connect.setText(s.listening ? "adb connect " + s.net.ip + ":" + s.port : "");
        String t = "";
        if (s.listening) {
            if (s.session.kind == Session.Kind.TIMED) t = "Turns off in " + CountdownFormat.of(s.session.remainingMs(SystemClock.elapsedRealtime()));
            else if (s.session.kind == Session.Kind.ALWAYS) t = "Always on: any computer on this network can request access (RSA key approval required)";
            else t = "No time limit (until reboot)";
        }
        timer.setText(t); err.setText(error);
        btnA.setText(s.listening ? "Disable" : "Enable for " + Session.PRESET_LABEL);
        btnB.setText(!s.listening ? "Enable until reboot"
            : (s.session.kind == Session.Kind.TIMED ? "Extend to " + Session.PRESET_LABEL : "Limit to " + Session.PRESET_LABEL));
        btnA.setEnabled(s.permitted); btnB.setEnabled(s.permitted); usb.setEnabled(s.permitted);
        usb.setText("USB debugging  [" + (s.usbOn ? "ON" : "OFF") + "]");
        for (int i = 0; i < 3; i++) boot[i].setChecked(StartOnBoot.values()[i] == s.boot);
        boolean hint = s.boot != StartOnBoot.OFF && !BootService.connected;
        bootHint.setVisibility(hint ? View.VISIBLE : View.GONE);
        if (hint) bootHint.setText(BannerText.listenerHint(s.net.ip + ":" + s.port, getPackageName()));
        port.setEnabled(!s.listening);
        if (!port.hasFocus()) port.setText(String.valueOf(s.port));
        net.setText("Network   " + s.net.name + "\nIP        " + s.net.ip + "      MAC  " + s.net.mac);
        clientsView.setText("Clients   " + s.clients + " connected");
        footer.setText("v" + s.version + " · serial " + s.serial);
    }
}
