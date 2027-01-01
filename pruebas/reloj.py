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
def estado(*p, salidas='', llevas='', estilo=0):
    s = ev(time.time(), *p)
    open('/tmp/e.xml', 'w').write(f'<?xml version="1.0" encoding="utf-8"?><map><string name="s">{s}</string><long name="v" value="{int(time.time()*1000)}"/><string name="salidas">{salidas}</string><string name="llevas">{llevas}</string><int name="estiloReloj" value="{estilo}"/></map>')
    adb('push', '/tmp/e.xml', '/data/local/tmp/e.xml')
    print(sh(f'am force-stop {P}; chmod 644 /data/local/tmp/e.xml; run-as {P} mkdir -p shared_prefs; run-as {P} cp /data/local/tmp/e.xml shared_prefs/estado.xml; am start -W -n {P}/.MainActivity')[-200:]); time.sleep(5)
def toca(x, y): sh(f'input tap {x} {y}'); time.sleep(1)
def pasa(a, b): sh(f'input swipe {a} 227 {b} 227 250'); time.sleep(1.2)
def suena(): return bool(re.search(P + r'/(es\.tacografo\.descansos)?\.Ring\b', sh('dumpsys activity services')))
def delante(): return sh('dumpsys activity activities | grep topResumedActivity | head -1').strip()
def avisa(que, ok, vi=''):
    global mal
    print('BIEN' if ok else 'FALLO', que, vi, flush=True); mal = mal or not ok
mal = False
def sale(t):
    for _ in range(4): # el reloj virtual a veces va lento y aun no ha acabado de pintar
        if any(t in x for x, _ in textos()): return True
        time.sleep(1.5)
    return False
H = 3600; M = 60
print(sh('wm size; wm density; getprop ro.build.version.release; date'))
print(adb('install', '-r', 'wear/build/outputs/apk/debug/wear-debug.apk', t=300))
sh(f'appops set {P} SYSTEM_ALERT_WINDOW allow; pm grant {P} android.permission.POST_NOTIFICATIONS; svc power stayon true; input keyevent KEYCODE_WAKEUP')
time.sleep(20); sh(f'am start -W -n {P}/.MainActivity'); time.sleep(20); foto('r-00vacio')
semana = (3, 50 * H), (1, 30 * M), (0, 4 * H), (3, 45 * M), (0, 3 * H), (3, 30 * H)
estado(*semana, (1, 10 * M), (0, 2 * H + 40 * M)); avisa('cuenta', any('1:4' in t for t, _ in textos())); foto('r-01conduciendo')
avisa('sin notificacion fija', not re.search(r'NotificationRecord.*pkg=' + re.escape(P) + r' .*id=1 ', sh('dumpsys notification --noredact')))
pasa(360, 90); foto('r-02hoy'); avisa('hoy', sale('Hoy') and sale('Acaba antes'))
pasa(360, 90); foto('r-03semanal'); avisa('semanal', sale('semanal'))
pasa(90, 360); pasa(90, 360); toca(227, 227); foto('r-04menu')
toca(314, 140); foto('r-05cambio'); avisa('cambia a descanso', any('Descanso' in t for t, _ in textos()))
estado(*semana, (1, 10 * M), (0, 3 * H), (3, 8 * H)); foto('r-06descanso'); pasa(360, 90); foto('r-07hoy'); pasa(360, 90); foto('r-08semanal')
estado((3, 50 * H), (1, 30 * M), (0, 4 * H), (3, 30 * H)); pasa(360, 90); pasa(360, 90); foto('r-09en-curso')
hoy = f'{int(time.time() - 2 * H) * 1000}|1|4|0|Mar-Norte|1'
manana = f'{int(time.time() + 20 * H) * 1000}|1|4|0|Mar-Norte|0'
estado(*semana, (1, 2 * H), salidas=hoy + '\n' + manana, llevas=hoy.split('|')[0] + '|XYZ'); avisa('dia de furgon', sale('Trabajo y furgón')); foto('r-09b-furgon')
pasa(360, 90); foto('r-09b2-hoy'); avisa('letras del furgon', sale('XYZ')); pasa(90, 360)
toca(227, 227); foto('r-09c-menu'); t = [x for x, _ in textos()]; avisa('sin conducir', 'Furgón' in t and 'Voy con camión' in t and 'Conducir' not in t, t)
toca(227, 356); foto('r-09d-camion'); t = [x for x, _ in textos()]; avisa('con camion salen los cuatro', 'Conducir' in t and 'Dispon.' in t and 'Trabajo' in t, t)
for n, estilo in (('cuadro', 1), ('clasico', 2)):
    estado(*semana, (1, 10 * M), (0, 2 * H + 40 * M), salidas=manana, estilo=estilo); foto(f'r-20{n}'); avisa(f'{n}, cuenta', sale('1:4')); pasa(360, 90); foto(f'r-20{n}-hoy'); avisa(f'{n}, hoy', sale('Hoy') and sale('Acaba antes')); pasa(360, 90); foto(f'r-20{n}-semanal'); avisa(f'{n}, semanal', sale('semanal'))
estado(*semana, (1, 10 * M), (0, 3 * H), (3, 8 * H), salidas=manana, estilo=1); foto('r-21cuadro-descanso'); pasa(360, 90); foto('r-21cuadro-hoy')
estado(*semana, (1, 10 * M), (0, 2 * H), (1, 20 * M), salidas=manana); foto('r-22color-trabajo'); estado(*semana, (1, 10 * M), (0, 4 * H + 40 * M), salidas=manana); foto('r-22color-pasado')
ayer = f'{int(time.time() - 17 * H) * 1000}|1|4|0|Mar-Norte|1'
estado(*semana, (1, 7 * H), (3, 9 * H + 10 * M), salidas=ayer + '\n' + manana, llevas=ayer.split('|')[0] + '|XYZ'); pasa(360, 90); foto('r-23cerrada'); t = [x for x, _ in textos()]; avisa('con la jornada cerrada, el furgon de ayer no cuenta', not any('XYZ' in x or 'sin tac' in x for x in t), t)
def espera_alarma(que, n):
    for _ in range(25):
        if suena(): break
        time.sleep(1.5)
    avisa(que, suena()); 
    for i in range(4): time.sleep(1); foto(f'{n}{"abcd"[i]}')
    print(delante(), textos()); print(sh('dumpsys power | grep -E "mWakefulness=|mHoldingDisplay"'))
    print(sh(f'dumpsys notification --noredact | grep -E "id=[0-9]+ .*" | grep {P} | cut -c1-200'))
    print('\n'.join([x[:330] for x in sh('logcat -d').splitlines() if re.search('Background activity|BAL_|lerting|RingActivity', x)][-12:]))
sh('logcat -c'); estado(*semana, (1, 10 * M), (0, 3 * H), (3, 44 * M + 30)); espera_alarma('vibra con la app abierta', 'r-10')
avisa('pantalla de alarma con la app abierta', 'RingActivity' in delante())
sh('logcat -c'); estado(*semana, (1, 10 * M), (0, 3 * H), (3, 44 * M + 30)); sh('input keyevent KEYCODE_HOME'); espera_alarma('vibra en la esfera', 'r-11')
avisa('pantalla de alarma en la esfera', 'RingActivity' in delante())
sh('svc power stayon false; logcat -c')
estado(*semana, (1, 10 * M), (0, 3 * H), (3, 44 * M + 20)); sh('input keyevent KEYCODE_HOME'); time.sleep(1); sh('input keyevent KEYCODE_SLEEP'); espera_alarma('vibra con la pantalla apagada', 'r-12')
avisa('pantalla de alarma con la pantalla apagada', 'RingActivity' in delante())
sh('input swipe 227 252 240 262 200'); time.sleep(1); avisa('deslizar poco no la para', suena())
sh('input swipe 227 252 227 130 300'); time.sleep(1); avisa('deslizar la para', not suena()); foto('r-13parada')
sh('input keyevent KEYCODE_HOME; svc power stayon true; input keyevent KEYCODE_WAKEUP'); time.sleep(2)
W = 'com.google.android.wearable.watchface.rwf/com.google.android.wearable.watchface.utilita.UtilitaWatchFaceService'
print(sh(f'am broadcast -a com.google.android.wearable.app.DEBUG_SURFACE --es operation set-watchface --ecn component {W}')); time.sleep(6); foto('r-14esfera')
estado(*semana, (1, 10 * M), (0, 2 * H + 40 * M)); sh('input keyevent KEYCODE_HOME'); time.sleep(3)
for hueco in range(6):
    for tipo in (5, 3):
        o = sh(f"am broadcast -a com.google.android.wearable.app.DEBUG_SURFACE --es operation set-complication --ecn component '{P}/.Esfera' --ecn watchface '{W}' --ei slot {hueco} --ei type {tipo}"); time.sleep(1.5)
        print(hueco, tipo, o.strip()[-110:])
        if 'fail' not in o: break
time.sleep(5); foto('r-15esfera')
# Si sale antes de las 45 h, la esfera cuenta hasta la salida.
for n, horas, falta in (('a-salida', 26, 5), ('b-sin-salir', 26, 30), ('c-hecho', 46, 3)):
    estado(*semana, (1, 10 * M), (0, 3 * H), (3, horas * H), salidas=f'{int(time.time() + falta * H) * 1000}|1|4|0|Mar-Norte|0'); sh('input keyevent KEYCODE_HOME'); time.sleep(8); foto('r-24' + n); print([x for x, _ in textos()])
c = adb('logcat', '-d', '-b', 'crash'); avisa('sin cierres', P not in c, c[-1500:] if P in c else '')
raise SystemExit(1 if mal else 0)
