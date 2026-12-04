#!/usr/bin/env bash
# Regression check on a real device. Required environment:
#   ADB_TARGET=<host>:<port>   adb over the network, e.g. 192.168.0.10:5550
#   EXPECT_SERIAL=<ro.serialno> identity gate: the script refuses to touch any other device
#   ./device-test.sh                                  read-only: the device state is not changed
#   ./device-test.sh --install                        first run adb install -r adbwifi-control.apk (changes the installed version)
#   ./device-test.sh --expire --confirm-lose-access   sends EXPIRE twice: the first is postponed (our adb client is connected),
#                                                     the second closes the port; access returns only with the on-screen button
# Exit code: 0 green, 1 failures, 2 device unstable or wrong device (nothing was checked), 64 bad invocation.
set -uo pipefail
cd "$(dirname "$0")"
: "${ADB_TARGET:?set ADB_TARGET=<host>:<port>}"; : "${EXPECT_SERIAL:?set EXPECT_SERIAL=<ro.serialno of the device>}"
S="$ADB_TARGET"; HOST="${S%:*}"; PORT="${S##*:}"; PKG=app.adbwifi.control
COMP="$PKG/$PKG.BootService"
MODE=read; INSTALL=0; CONFIRM=0
for a in "$@"; do case "$a" in --install) INSTALL=1;; --expire) MODE=expire;; --confirm-lose-access) CONFIRM=1;; *) echo "unknown option $a"; exit 64;; esac; done
if [ "$MODE" = expire ] && [ "$CONFIRM" != 1 ]; then echo "--expire closes the port: add --confirm-lose-access and keep the remote at hand"; exit 64; fi

# Stability: the port must answer 3 times in a row, 5 s apart
for i in 1 2 3; do
  nc -z -w 3 "$HOST" "$PORT" || { echo "device unstable (port did not answer probe $i of 3): nothing was checked"; exit 2; }
  [ "$i" -lt 3 ] && sleep 5
done
adb connect "$S" >/dev/null 2>&1; sleep 1
adb -s "$S" get-state >/dev/null 2>&1 || { echo "device unstable (adb not connected/authorized): nothing was checked"; exit 2; }

sh_() { adb -s "$S" shell "$@" 2>&1 | LC_ALL=C tr -d '\r'; }
[ "$(sh_ getprop ro.serialno)" = "$EXPECT_SERIAL" ] || { echo "serial mismatch: not the expected device"; exit 2; }
PASS=0; FAIL=0
ok()  { PASS=$((PASS+1)); echo "  ok   $*"; }
bad() { FAIL=$((FAIL+1)); echo "  FAIL $*"; }
info(){ echo "  info $*"; }
alarms() { sh_ dumpsys alarm | grep -c "tag=.*$PKG\.\(WARN\|EXPIRE\)"; }

if [ "$INSTALL" = 1 ]; then
  echo "install (changes the installed version):"
  adb -s "$S" install -r adbwifi-control.apk 2>&1 | tail -1
  sleep 6
fi

if [ "$MODE" = expire ]; then
  echo "EXPIRE scenario:"
  # precondition: a timer is armed, otherwise there is nothing to expire (read from the system, not from the screen)
  N=$(alarms); [ "$N" -ge 1 ] || { echo "  FAIL no timer armed (no alarms): press \"Enable for ...\" on the device first"; exit 1; }
  sh_ am broadcast -n "$PKG/.ExpiryReceiver" -a "$PKG.EXPIRE" >/dev/null; sleep 3
  [ "$(sh_ getprop service.adb.tcp.port)" = "$PORT" ] && ok "first EXPIRE postponed the shutdown (client connected)" || { bad "first EXPIRE closed the port but should have postponed"; exit 1; }
  sh_ am broadcast -n "$PKG/.ExpiryReceiver" -a "$PKG.EXPIRE" >/dev/null; sleep 6
  if nc -z -w 3 "$HOST" "$PORT"; then bad "port still open after the second EXPIRE"; exit 1; fi
  ok "second EXPIRE closed port $PORT"
  echo "CHANGED: ADB over the network is now off. Restore it with the Enable button on the device; a script cannot."
  exit 0
fi

echo "checks (read-only):"
WANT=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml | head -1)
HAVE=$(sh_ dumpsys package "$PKG" | sed -n 's/.*versionName=\([^ ]*\).*/\1/p' | head -1)
[ -n "$HAVE" ] && [ "$HAVE" = "$WANT" ] && ok "installed version $HAVE" || bad "device has version '$HAVE', manifest says '$WANT'"
sh_ dumpsys package "$PKG" | grep -q 'WRITE_SECURE_SETTINGS: granted=true' && ok "WRITE_SECURE_SETTINGS granted" || bad "WRITE_SECURE_SETTINGS not granted"
NM=$(sh_ dumpsys notification)
echo "$NM" | grep -A3 'Allowed notification listeners:' | grep -q "$COMP" && ok "BootService allowed (allow_listener)" || bad "BootService not in Allowed notification listeners"
echo "$NM" | grep -A5 'Live notification listeners' | grep -q "ComponentInfo{$COMP}" && ok "BootService bound by the system" || bad "BootService not bound"
if [ "$(sh_ getprop service.adb.tcp.port)" = "$PORT" ] && [ "$(sh_ settings get global adb_enabled)" = "1" ]; then
  ok "port $PORT set, adb_enabled=1"
else bad "port/adb_enabled mismatch (prop=$(sh_ getprop service.adb.tcp.port))"; fi
C=$(sh_ cat /proc/net/tcp /proc/net/tcp6 | awk -v h="$(printf '%04X' "$PORT")" '$2 ~ (":" h "$") && $4 == "01"' | wc -l | tr -d ' ')
[ "$C" -ge 1 ] && ok "clients on the port: $C" || bad "no ESTABLISHED connection on port $PORT"
info "app alarms: $(alarms) (0 = no timer armed)"
info "started by the service at boot: $(sh_ logcat -d -b all | grep -a -c "Start proc .* for service $PKG/.BootService") time(s) in this boot's log"
info "BOOT_COMPLETED dropped by the firmware: $(sh_ logcat -d -b all | grep -a -c "don't auto start app packageName=$PKG") time(s) (informational)"
echo "result: $PASS ok, $FAIL failed. Device state was not changed$([ "$INSTALL" = 1 ] && echo ' (except the installed version)')."
[ "$FAIL" = 0 ]
