# ADB Wi-Fi

Android TV app that opens ADB over the network on port 5550: on demand, on a timer, or on boot.
Turn it on for two hours and it turns itself off, so you do not have to remember to close the port.

- **Enable for 2 hours** / **Enable until reboot** / **Disable** (while enabled: **Extend** / **Limit** the timer)
- **Start on boot:** Off (default) / For 2 hours / Always
- Warning (notification + toast) 5 minutes before auto-off; if an ADB client is connected at expiry,
  the shutdown is postponed once by 5 minutes
- Shows the `adb connect` address, network type/name, IP, MAC, connected clients, USB debugging switch, port, serial
- A running timer does not survive a reboot by design: the session is bound to the boot id, only
  "Start on boot" applies after a reboot
- Controlled with a TV remote (D-pad), plain Android views, no libraries
- ID: `app.adbwifi.control`, minSdk 21, targetSdk 28

## Screenshot

![ADB Wi-Fi main window](https://raw.githubusercontent.com/unS0uL/adb-wifi/screenshots/main-window.png)

Main window on the tested Android 9 projector, enabled with "Start on boot: Always". The connect address, IP,
MAC and serial number are blacked out. The image lives on the `screenshots` branch.

## Install

Download `adbwifi-control.apk` from the Releases page, then run on your computer. You need one working adb
connection to the device first (USB, or network debugging that is already on). Replace `192.168.0.10:5555`
with your device address (`-s` keeps the commands off any other adb device you have connected):

```
adb connect 192.168.0.10:5555
adb -s 192.168.0.10:5555 install adbwifi-control.apk
adb -s 192.168.0.10:5555 shell pm grant app.adbwifi.control android.permission.WRITE_SECURE_SETTINGS
```

The `pm grant` step is required: without it the app shows a red banner with this command and disables its buttons.

For **Start on boot** run one more command (the system keeps it across reboots):

```
adb -s 192.168.0.10:5555 shell cmd notification allow_listener app.adbwifi.control/app.adbwifi.control.BootService
```

Why: some Android TV firmware (the tested projector) never delivers `BOOT_COMPLETED` to third-party apps, but it
does bind a notification-listener service by itself at boot. `BootService` is such a service; it ignores all
notifications and only runs the start-on-boot action once per boot. Writing `enabled_notification_listeners` from
the app does not work on Android 9, so the command above is needed. If "Start on boot" is on but the service is not
bound, the app shows this command.

Then open **ADB Wi-Fi** from the TV launcher. To remove it:

```
adb -s 192.168.0.10:5555 shell cmd notification disallow_listener app.adbwifi.control/app.adbwifi.control.BootService
adb -s 192.168.0.10:5555 uninstall app.adbwifi.control
```

The release APK is signed with a debug key; verify the SHA-256 printed in the release notes against your download.

## Compatibility

Claimed: Android 5.0+ (API 21+) builds and starts. Verified: **Android 9 on one device only**.

| Android | Status |
|---|---|
| 9 (API 28) | Tested on a real device (see below) |
| 6-8, 10 (API 23-27, 29) | Not tested. `pm grant` exists, so it should behave like Android 9 |
| 5.x (API 21-22) | Not tested. There is no `pm grant`: the permission can only come from root or a system install; the app shows a banner instead of crashing |
| 11+ (API 30+) | Not tested. The app does not use the built-in "Wireless debugging" (random port); it sets `service.adb.tcp.port` |

Important: the app changes `service.adb.tcp.port` with `setprop` from its own process. That works on the tested
device because its SELinux is permissive. On firmware with enforcing SELinux the system may refuse it; the app then
shows `Failed: setprop` and changes nothing else. Functions that a version does not support are skipped without
crashing, but that behaviour is also unverified on versions other than 9.

## Tested

Where: one Lenovo Yoga 7000 projector (model `Lenovo Projector701`), Android 9 (SDK 28), Amlogic t3, 32-bit ARM,
`user` build, SELinux permissive, no root. No other device, no emulator, no CI.

How:
- Automated, no device (`./check.sh`): 42 JVM tests of the pure logic (session and timer rules, boot-start claim,
  `/proc/net/tcp` client count, formatting, the lifecycle lock), script syntax, docs consistency, a full build, and a
  check that the built APK matches the manifest and sources.
- On the device (`./device-test.sh`, read-only checks): installed version, permission granted, `BootService` allowed
  and bound, port and `adb_enabled` set, a client connected.
- By hand on the device, with the logcat evidence kept in the author's notes:
  - the timer armed both alarms, the warning notification was posted, the first expiry with a connected client was
    postponed by 5 minutes, and the second expiry closed the port (checked with a 2-minute test build);
  - the **Disable** and **Enable until reboot** buttons;
  - **Start on boot = Always** across a reboot: the system started the app through `BootService` and the app opened the
    port with no button press, while `BOOT_COMPLETED` was dropped by the firmware.

Not verified: Start on boot = For 2 hours and Off across a reboot, a full 2-hour timer run (only the 2-minute test
build ran to expiry), the **Extend** / **Limit** buttons, the USB debugging switch and the port field, and the
Wi-Fi network name (see Known limitations).

## Known limitations
- The Wi-Fi network name needs the location permission on Android 9; without it the app shows "Wi-Fi".
- Start on boot needs the one-time `cmd notification allow_listener` command on firmware that blocks
  `BOOT_COMPLETED` (see Install); `BootReceiver` is kept for firmware that delivers it.
- Not tested on Android versions other than 9 (see Compatibility).

## Timer values
Presets live in one block of `src/app/adbwifi/control/Session.java` (`PRESET_MS`, `PRESET_LABEL`,
`WARN_BEFORE_MS`, `WARN_LABEL`, `DEFER_MS`). The comment there lists the values for a quick test build
(2 minutes, warning 1 minute before; run `ALLOW_TEST_PRESET=1 python3 tools/check_apk.py` for such a build).

## Build and test
Requirements: a JDK (8 or newer) and an Android SDK with `platforms/android-28` and build-tools 34.0.0
(`ANDROID_HOME`, optionally `BUILD_TOOLS`). No Gradle.

- `./build.sh` (aapt2, javac, d8, apksigner) writes `adbwifi-control.apk`, signed with a debug key generated
  into `.build/` on the first run (not for distribution)
- `./test.sh` runs the JVM tests of the pure logic (JUnit is downloaded once into `.build/testlibs`, sha1-checked)
- `./check.sh` runs everything that needs no device: tests, script syntax, docs consistency, build, APK check
- `./device-test.sh` checks a real device. It needs `ADB_TARGET=<host>:<port>` and `EXPECT_SERIAL=<ro.serialno>`
  and refuses to run unless the port answers 3 times in a row and the serial matches. Default: read-only.
  `--install` installs the APK first. `--expire --confirm-lose-access` needs an armed timer, sends the expiry twice
  (first postponed because our adb client is connected, second closes the port); access returns only with the on-screen button

## Logs
Permanent log lines (logcat tag `adbwifi`, level W, only on failure): `expiry failed`,
`boot start failed`, `boot service start failed`.

## License
MIT, see `LICENSE`.
