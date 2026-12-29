"""Capturas de «Mis rutas» en móvil o reloj con datos inventados."""
import datetime, os, re, subprocess, sys, time
P = 'es.tacografo.descansos'; os.makedirs('capturas', exist_ok=True); m = sys.argv[1]
def adb(*a, t=200):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=t); return (r.stdout + r.stderr).decode(errors='replace')
def sh(c): return adb('shell', c)
def foto(n): open(f'capturas/u-{m}-{n}.png', 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout)
H = 3600; M = 60
def pon(salida, *p):
    now = time.time(); t = now - sum(s for _, s in p); o = ''; ini = t
    for ty, s in p: o += f'{ty}:{int(t * 1000)};'; t += s
    x = f'<?xml version="1.0" encoding="utf-8"?><map><string name="s">{o}</string><long name="v" value="{int(now * 1000)}"/>'
    if salida: x += f'<long name="salida" value="{int((now + salida) // 900 * 900000)}"/><long name="salidaPuesta" value="{int(now * 1000)}"/><string name="salidaRuta">Ruta Vigo</string>'
    x += '<string name="rutas">0 Ruta Vigo\n465 Ruta Santiago\n600 Hoteles costa\n</string></map>'
    open('/tmp/e.xml', 'w').write(x); adb('push', '/tmp/e.xml', '/data/local/tmp/e.xml')
    sh(f'am force-stop {P}; chmod 644 /data/local/tmp/e.xml; run-as {P} mkdir -p shared_prefs; run-as {P} cp /data/local/tmp/e.xml shared_prefs/estado.xml; am start -W -n {P}/.MainActivity'); time.sleep(6)
def toca(t):
    sh('uiautomator dump /sdcard/u.xml'); x = sh('cat /sdcard/u.xml')
    for a, *b in re.findall(r'text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x):
        if a.startswith(t): sh(f'input tap {(int(b[0]) + int(b[2])) // 2} {(int(b[1]) + int(b[3])) // 2}'); time.sleep(2); return True
    print('no encuentro', t)
time.sleep(15)
print(adb('install', '-r', '-g', f'{m}/build/outputs/apk/debug/{m}-debug.apk')); sh('svc power stayon true; input keyevent KEYCODE_WAKEUP')
if m == 'mobile': sh('wm size 1440x3120; wm density 560')
W = (3, 50 * H), (1, 30 * M), (0, 2 * H), (1, 3 * H)
F = {'1trabaja': (15 * H, W), '2justo': (10 * H, W), '3tarde': (8 * H, W), '4reducido': (8 * H, (*W, (3, 2 * H))), '5nollega': (6 * H, (*W, (3, 2 * H))), '6completo': (12 * H, (*W, (3, 2 * H))), '0nada': (0, W)}
for n, (s, p) in F.items():
    pon(s, *p)
    if m == 'wear': sh('input swipe 400 227 60 227 250'); time.sleep(2)
    foto(n)
if m == 'mobile': toca('Elegir'); foto('7elegir'); toca('Editar mis rutas'); foto('8rutas'); toca('07:45'); foto('9editar')
c = adb('logcat', '-d', '-b', 'crash'); print('cierres', P in c, c[-900:] if P in c else '')
