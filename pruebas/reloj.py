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
def toca(x, y): sh(f'input tap {x} {y}'); time.sleep(1)
def pasa(a, b): sh(f'input swipe {a} 227 {b} 227 250'); time.sleep(1.2)
def suena(): return 'Ring}' in sh(f'dumpsys activity services {P} | grep ServiceRecord')
def delante(): return sh('dumpsys activity activities | grep -m1 topResumedActivity').strip()
def avisa(que, ok, vi=''):
    global mal
    print('BIEN' if ok else 'FALLO', que, vi, flush=True); mal = mal or not ok
mal = False
H = 3600; M = 60
print(sh('wm size; wm density; getprop ro.build.version.release; date'))
print(adb('install', '-r', 'wear/build/outputs/apk/debug/wear-debug.apk', t=300))
sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS; svc power stayon true; input keyevent KEYCODE_WAKEUP')
sh(f'am start -W -n {P}/.MainActivity'); time.sleep(8); foto('r-00vacio')
semana = (3, 50 * H), (1, 30 * M), (0, 4 * H), (3, 45 * M), (0, 3 * H), (3, 30 * H)
estado(*semana, (1, 10 * M), (0, 2 * H + 40 * M)); avisa('cuenta', any('1:4' in t for t, _ in textos())); foto('r-01conduciendo')
pasa(360, 90); foto('r-02hoy'); avisa('hoy', any('Hoy' in t for t, _ in textos()))
pasa(360, 90); foto('r-03semanal'); avisa('semanal', any('semanal' in t for t, _ in textos()))
pasa(90, 360); pasa(90, 360); toca(227, 227); foto('r-04menu')
toca(314, 140); foto('r-05cambio'); avisa('cambia a descanso', any('Descanso' in t for t, _ in textos()))
estado(*semana, (1, 10 * M), (0, 3 * H), (3, 8 * H)); foto('r-06descanso'); pasa(360, 90); foto('r-07hoy'); pasa(360, 90); foto('r-08semanal')
estado((3, 50 * H), (1, 30 * M), (0, 4 * H), (3, 30 * H)); pasa(360, 90); pasa(360, 90); foto('r-09en-curso')
estado(*semana, (1, 10 * M), (0, 3 * H), (3, 44 * M + 30))
for n in range(14):
    if suena(): break
    time.sleep(2)
avisa('vibra con la pantalla encendida', suena()); time.sleep(3); foto('r-10alarma'); print(delante(), textos())
sh('input keyevent KEYCODE_HOME'); sh(f'am force-stop {P}')
sh('svc power stayon false')
estado(*semana, (1, 10 * M), (0, 3 * H), (3, 44 * M + 20)); sh('input keyevent KEYCODE_HOME; input keyevent KEYCODE_SLEEP')
for n in range(20):
    if suena(): break
    time.sleep(2)
avisa('vibra con la pantalla apagada', suena()); time.sleep(3); foto('r-11alarma'); print(delante(), textos())
avisa('pantalla de alarma', 'RingActivity' in delante())
sh('input swipe 227 252 240 262 200'); time.sleep(1); avisa('deslizar poco no la para', suena())
sh('input swipe 227 252 227 130 300'); time.sleep(1); avisa('deslizar la para', not suena()); foto('r-12parada')
sh('input keyevent KEYCODE_HOME; svc power stayon true; input keyevent KEYCODE_WAKEUP'); time.sleep(2)
w = sh('dumpsys wallpaper | grep -m1 -o "mWallpaperComponent=.*}"'); print(w); m = re.search(r'\{([^}]+)\}', w)
if m:
    for slot in (0, 1, 2, 3, 4, 5, 100, 101, 102):
        for tipo in (5, 3):
            o = sh(f"am broadcast -a com.google.android.wearable.app.DEBUG_SURFACE --es operation set-complication --ecn component '{P}/.Esfera' --ecn watchface '{m[1]}' --ei slot {slot} --ei type {tipo}")
            if tipo == 5: print(slot, o.strip()[-160:])
    time.sleep(5); foto('r-13esfera')
print(sh('logcat -d | grep -i -E "Esfera|complication" | tail -15'))
c = adb('logcat', '-d', '-b', 'crash'); avisa('sin cierres', P not in c, c[-1500:] if P in c else '')
raise SystemExit(mal)
