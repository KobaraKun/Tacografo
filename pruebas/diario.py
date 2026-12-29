import os, re, subprocess, time
os.makedirs('capturas', exist_ok=True)
def adb(*a, t=120):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=t); return (r.stdout + r.stderr).decode(errors='replace')
def sh(c): return adb('shell', c)
def foto(n): open(f'capturas/{n}.png', 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout)
time.sleep(25); sh('input keyevent KEYCODE_WAKEUP; setprop persist.sys.timezone Europe/Madrid; settings put system time_12_24 24; settings put system screen_off_timeout 1800000; dumpsys battery unplug; dumpsys battery set level 74'); sh('input keyevent KEYCODE_HOME')
def pon(n): return sh(f'am broadcast -a com.google.android.wearable.app.DEBUG_SURFACE --es operation set-watchface --es watchFaceId es.tacografo.esfera.{n}').strip()[-80:]
print(adb('install', '-r', '/tmp/v/disco.apk')[-30:])
for v in ('real', 'v0', 'v1', 'v2', 'v3', 'v4', 'v5'):
    pon('disco'); time.sleep(4); sh('pm uninstall es.tacografo.esfera.diario'); print(v, adb('install', '-r', f'/tmp/v/{v}.apk').strip()[-40:]); sh('logcat -c'); print(pon('diario')); time.sleep(10); foto(f'd-{v}')
    x = sh('logcat -d'); print('\n'.join([l[:300] for l in x.splitlines() if re.search(r'(?i)(watchface.*(error|exception|fail|invalid)|DWF.*(fail|wrong|unable|null))', l) and ' D ' not in l][-8:]), flush=True)
    if v in ('v0', 'v3'):
        sh('input keyevent KEYCODE_SLEEP'); time.sleep(6); foto(f'd-{v}-reposo'); sh('input keyevent KEYCODE_WAKEUP'); time.sleep(3)
c = adb('logcat', '-d', '-b', 'crash'); print('cierres', c[-800:])
