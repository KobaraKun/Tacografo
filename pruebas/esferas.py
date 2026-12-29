"""Pone cada esfera en el reloj virtual y la fotografia: conduciendo, descansando y con la pantalla en reposo."""
import glob, os, re, subprocess, sys, time
P = 'es.tacografo.descansos'; os.makedirs('capturas', exist_ok=True); pasada = sys.argv[1] if len(sys.argv) > 1 else 'a'
def adb(*a, t=120):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=t); return (r.stdout + r.stderr).decode(errors='replace')
def sh(c): return adb('shell', c)
def foto(n): open(f'capturas/{n}.png', 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout)
def estado(*p):
    t = time.time() - sum(s for _, s in p); o = ''
    for ty, s in p: o += f'{ty}:{int(t * 1000)};'; t += s
    open('/tmp/e.xml', 'w').write(f'<?xml version="1.0" encoding="utf-8"?><map><string name="s">{o}</string><long name="v" value="{int(time.time()*1000)}"/></map>')
    adb('push', '/tmp/e.xml', '/data/local/tmp/e.xml')
    sh(f'am force-stop {P}; chmod 644 /data/local/tmp/e.xml; run-as {P} mkdir -p shared_prefs; run-as {P} cp /data/local/tmp/e.xml shared_prefs/estado.xml; am start -W -n {P}/.MainActivity'); time.sleep(5)
    sh('input keyevent KEYCODE_HOME'); time.sleep(3)
H = 3600; M = 60; mal = False
C = 'am broadcast -a com.google.android.wearable.app.DEBUG_SURFACE --es operation '
if pasada == 'a':
    print(adb('install', '-r', 'wear/build/outputs/apk/debug/wear-debug.apk', t=300)); sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS; svc power stayon true; input keyevent KEYCODE_WAKEUP; setprop persist.sys.timezone Europe/Madrid; settings put system time_12_24 24')
    time.sleep(20)
semana = (3, 50 * H), (1, 30 * M), (0, 4 * H), (3, 45 * M), (0, 3 * H), (3, 30 * H)
conduce = *semana, (1, 20 * M), (0, 130 * M), (3, 50 * M), (1, 47 * M), (0, 160 * M)
estado(*conduce)
E = ['disco', 'gigante', 'agujas', 'cuadro', 'aros', 'digital', 'diario']
for n in E:
    print(n, adb('install', '-r', glob.glob(f'esferas/build/outputs/apk/{n}/debug/*.apk')[0]).strip()[-60:], flush=True)
def pon(n): return sh(C + f'set-watchface --es watchFaceId es.tacografo.esfera.{n}').strip()[-90:]
for n in E:
    sh('logcat -c'); r = pon(n); time.sleep(9); foto(f'e-{pasada}-{n}'); print(n, r)
    x = sh('logcat -d'); err = [l[:300] for l in x.splitlines() if re.search(r'(?i)(watchface.*(error|exception|fail|invalid)|DWF.*(fail|wrong|unable|not |null)|PERMISSION.*COMPLIC)', l) and ' D ' not in l]; print('\n'.join(err[-6:]), flush=True)
    if n == 'disco': print('\n'.join([l[:400] for l in x.splitlines() if 'Disco' in l or 'PHOTO' in l][-12:]))
    if 'result=1' not in r: mal = True
if pasada == 'a':
    sh('svc power stayon false')
    for n in E: pon(n); time.sleep(7); sh('input keyevent KEYCODE_SLEEP'); time.sleep(5); foto(f'e-z-{n}'); sh('input keyevent KEYCODE_WAKEUP'); time.sleep(2)
    sh('svc power stayon true')
estado(*semana, (1, 10 * M), (0, 3 * H), (3, 8 * H))
for n in ['disco', 'gigante', 'cuadro', 'digital']: pon(n); time.sleep(8); foto(f'e-{pasada}r-{n}')
if pasada == 'a': # descanso largo, como el de casa: hoy a cero
    estado(*semana, (1, 10 * M), (0, 3 * H), (3, 15 * H + 36 * M))
    for n in E: pon(n); time.sleep(8); foto(f'e-c-{n}')
if pasada == 'a': # la pagina de instalar
    sh(f'am start -W -n {P}/.MainActivity'); time.sleep(4)
    for _ in range(3): sh('input swipe 400 227 60 227 250'); time.sleep(1.5)
    foto('e-pagina'); sh('input swipe 227 380 227 80 300'); time.sleep(1); foto('e-pagina2')
c = adb('logcat', '-d', '-b', 'crash'); print('cierres', P in c or 'watchface' in c, c[-1200:])
raise SystemExit(1 if mal else 0)
