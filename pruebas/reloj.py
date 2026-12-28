import os, re, subprocess, time
P = 'es.tacografo.descansos'; os.makedirs('capturas', exist_ok=True)
def adb(*a, t=60):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=t); return (r.stdout + r.stderr).decode(errors='replace')
def sh(c): return adb('shell', c)
def foto(n):
    open(f'capturas/{n}.png', 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout); print('foto', n, flush=True)
def textos():
    sh('uiautomator dump /sdcard/u.xml'); x = sh('cat /sdcard/u.xml')
    return re.findall(r'(?:text|content-desc)="([^"]+)"[^>]*?bounds="(\[[^"]+)"', x)
def ev(fin, *p):
    t = fin - sum(s for _, s in p); o = []
    for ty, s in p: o.append(f'{ty}:{int(t * 1000)};'); t += s
    return ''.join(o)
def estado(*p):
    s = ev(time.time(), *p)
    open('/tmp/e.xml', 'w').write(f'<?xml version="1.0" encoding="utf-8"?><map><string name="s">{s}</string><long name="v" value="{int(time.time()*1000)}"/></map>')
    adb('push', '/tmp/e.xml', '/data/local/tmp/e.xml')
    print(sh(f'am force-stop {P}; chmod 644 /data/local/tmp/e.xml; run-as {P} mkdir -p shared_prefs; run-as {P} cp /data/local/tmp/e.xml shared_prefs/estado.xml; am start -W -n {P}/.MainActivity')[-200:]); time.sleep(5)
H = 3600; M = 60
print(sh('wm size; wm density; getprop ro.build.version.release; date'))
print(adb('install', '-r', 'wear/build/outputs/apk/debug/wear-debug.apk', t=300))
sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS; svc power stayon true; input keyevent KEYCODE_WAKEUP')
sh(f'am start -W -n {P}/.MainActivity'); time.sleep(8); foto('r-0vacio'); print(textos())
estado((3, 46 * H), (1, 10 * M), (0, 2 * H + 40 * M)); foto('r-1conduciendo'); print(textos())
sh('input tap 227 227'); time.sleep(1); foto('r-2menu'); print(textos())
estado((3, 46 * H), (1, 10 * M), (0, 3 * H), (3, 8 * H)); foto('r-3descanso')
estado((3, 46 * H), (1, 10 * M), (0, 3 * H), (3, 44 * M + 25)); foto('r-4pausa'); time.sleep(36); foto('r-5alarma'); print(textos())
print('suena', 'Ring}' in sh(f'dumpsys activity services {P} | grep ServiceRecord'))
sh('input keyevent KEYCODE_BACK'); time.sleep(1); sh('input keyevent KEYCODE_HOME'); time.sleep(3); foto('r-6esfera')
print(sh(f'dumpsys notification --noredact | grep -E "pkg={P}|android.title=|android.text=" | head -20'))
c = adb('logcat', '-d', '-b', 'crash'); print('cierres', P in c, c[-1500:] if P in c else '')
