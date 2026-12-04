#!/usr/bin/env python3
"""Check the built APK against the manifest and sources (no device): python3 -B -I tools/check_apk.py
Verifies package, versions, SDK levels, permissions, components, classes in dex and the timer preset values
(release values 2 hours / 5 minutes; for a quick test build set ALLOW_TEST_PRESET=1).
Needs ANDROID_HOME (build-tools/$BUILD_TOOLS, default 34.0.0). Exit code: 0 all correct, 1 mismatches."""
import os, re, subprocess, sys, zipfile

APP = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
APK = os.path.join(APP, 'adbwifi-control.apk')
AAPT2 = os.path.join(os.environ.get('ANDROID_HOME', ''), 'build-tools', os.environ.get('BUILD_TOOLS', '34.0.0'), 'aapt2')
errors = []


def run(*args):
    return subprocess.run(args, capture_output=True, text=True, check=True).stdout


def need(cond, msg):
    if not cond:
        errors.append(msg)


manifest = open(os.path.join(APP, 'AndroidManifest.xml'), encoding='utf-8').read()
src_perms = set(re.findall(r'<uses-permission android:name="([^"]+)"', manifest))
src_version = re.search(r'android:versionName="([^"]+)"', manifest).group(1)
src_code = re.search(r'android:versionCode="([^"]+)"', manifest).group(1)

need(os.path.exists(APK), 'missing %s (run ./build.sh first)' % APK)
need(os.path.exists(AAPT2), 'missing aapt2 at %s (set ANDROID_HOME)' % AAPT2)
if not errors:
    badging = run(AAPT2, 'dump', 'badging', APK)
    need("package: name='app.adbwifi.control'" in badging, 'package is not app.adbwifi.control')
    need("versionCode='%s'" % src_code in badging and "versionName='%s'" % src_version in badging, 'APK version differs from the manifest')
    need("sdkVersion:'21'" in badging, 'minSdk is not 21')
    need("targetSdkVersion:'28'" in badging, 'targetSdk is not 28')
    apk_perms = set(re.findall(r"uses-permission: name='([^']+)'", badging))
    need(apk_perms == src_perms, 'APK permissions %s != manifest %s' % (sorted(apk_perms), sorted(src_perms)))
    need("launchable-activity: name='app.adbwifi.control.MainActivity'" in badging, 'no launchable-activity MainActivity')
    need("leanback-launchable-activity: name='app.adbwifi.control.MainActivity'" in badging, 'no leanback-launchable-activity (LEANBACK_LAUNCHER)')

    tree = run(AAPT2, 'dump', 'xmltree', '--file', 'AndroidManifest.xml', APK)
    for comp in ('MainActivity', 'BootReceiver', 'ExpiryReceiver', 'BootService'):
        need(comp in tree, 'component %s missing in the APK manifest' % comp)
    need('android.permission.BIND_NOTIFICATION_LISTENER_SERVICE' in tree, 'BootService without BIND_NOTIFICATION_LISTENER_SERVICE')
    need('android.service.notification.NotificationListenerService' in tree, 'BootService has no NotificationListenerService filter')
    need('android.intent.action.BOOT_COMPLETED' in tree, 'no BOOT_COMPLETED filter')

    with zipfile.ZipFile(APK) as z:
        dex = z.read('classes.dex')
    src_dir = os.path.join(APP, 'src', 'app', 'adbwifi', 'control')
    for f in sorted(os.listdir(src_dir)):
        if f.endswith('.java'):
            need(('Lapp/adbwifi/control/%s;' % f[:-5]).encode() in dex, 'class %s is not in dex' % f[:-5])
    test_preset = os.environ.get('ALLOW_TEST_PRESET') == '1'
    for lit, want in (('2 hours', True), ('5 minutes', True), ('2 minutes', False), ('1 minute', False)):
        has = (lit.encode() + b'\x00') in dex
        if want and not has:
            need(test_preset, 'dex lacks the release value "%s"' % lit)
        if not want and has:
            need(test_preset, 'dex contains the test value "%s" (set ALLOW_TEST_PRESET=1 for a test build)' % lit)

for e in errors:
    print('check_apk: ' + e)
print('check_apk: ' + ('mismatches (%d)' % len(errors) if errors else 'OK'))
sys.exit(1 if errors else 0)
