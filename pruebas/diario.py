import os, re, subprocess, time
os.makedirs('capturas', exist_ok=True)
def adb(*a, t=120):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=t); return (r.stdout + r.stderr).decode(errors='replace')
def sh(c): return adb('shell', c)
def foto(n): open(f'capturas/{n}.png', 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout)
time.sleep(25); sh('input keyevent KEYCODE_WAKEUP; setprop persist.sys.timezone Europe/Madrid; settings put system time_12_24 24; settings put system screen_off_timeout 1800000; dumpsys battery unplug; dumpsys battery set level 74'); sh('input keyevent KEYCODE_HOME')
def pon(n): return sh(f'am broadcast -a com.google.android.wearable.app.DEBUG_SURFACE --es operation set-watchface --es watchFaceId es.tacografo.esfera.{n}').strip()[-80:]
print(adb('install', '-r', '/tmp/v/disco.apk')[-30:])
for v in ('rel', 'reloff', 'relbat', 'pas', 'pasoff', 'rel2', 'real'):
    pon('disco'); time.sleep(4); sh('pm uninstall es.tacografo.esfera.diario; pm uninstall es.tacografo.esfera.cuadro'); print(v, adb('install', '-r', f'/tmp/v/{v}.apk').strip()[-40:]); sh('logcat -c'); print(pon('cuadro' if v in ('c0', 'c1') else 'diario')); time.sleep(10); foto(f'd-{v}')
    x = sh('logcat -d'); print('\n'.join([l[:300] for l in x.splitlines() if re.search(r'(?i)(watchface.*(error|exception|fail|invalid)|DWF.*(fail|wrong|unable|null))', l) and ' D ' not in l][-8:]), flush=True)
    if v != 'real':
        sh('input keyevent KEYCODE_SLEEP'); time.sleep(6); foto(f'd-{v}-reposo'); sh('input keyevent KEYCODE_WAKEUP'); time.sleep(3)
for n in range(2):
    sh('input swipe 227 227 227 227 1500'); time.sleep(3); foto(f'd-ed{n}')
    sh('uiautomator dump /sdcard/u.xml'); x = sh('cat /sdcard/u.xml'); print(re.findall(r'(?:text|content-desc)="([^"]+)"[^>]*?bounds="(\[[^"]+)"', x))
    m = re.search(r'(?:text|content-desc)="[^"]*(?:[Ee]dit|[Cc]ustom)[^"]*"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x)
    if m: a, b, c_, d = map(int, m.groups()); sh(f'input tap {(a+c_)//2} {(b+d)//2}'); time.sleep(5); break
for k in range(6):
    foto(f'd-p{k}'); sh('uiautomator dump /sdcard/u.xml'); print(k, re.findall(r'(?:text|content-desc)="([^"]+)"', sh('cat /sdcard/u.xml')))
    if k == 3: sh('input swipe 227 330 227 120 300'); time.sleep(3); foto('d-p3b')
    sh('input swipe 380 227 80 227 250'); time.sleep(3)
c = adb('logcat', '-d', '-b', 'crash'); print('cierres', c[-800:])
