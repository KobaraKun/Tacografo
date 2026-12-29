"""La actualizacion solo se instala si lleva la firma de la app. Sirve desde el ordenador una version ajena y luego una propia."""
import functools, http.server, os, re, shutil, subprocess, sys, threading, time
P = 'es.tacografo.descansos'; M = sys.argv[1]; F = f'descansos-{"reloj" if M == "wear" else "movil"}.apk'
os.makedirs('capturas', exist_ok=True); os.makedirs('sitio', exist_ok=True)
def adb(*a, t=300):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=t); return (r.stdout + r.stderr).decode(errors='replace')
def sh(c): return adb('shell', c)
def foto(n): open(f'capturas/f-{M}-{n}.png', 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout)
def nodos():
    sh('uiautomator dump /sdcard/u.xml'); x = sh('cat /sdcard/u.xml')
    return [(t, *map(int, b)) for t, *b in re.findall(r'text="([^"]+)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x)]
def toca(p):
    for t, a, b, c, d in nodos():
        if re.search(p, t): sh(f'input tap {(a + c) // 2} {(b + d) // 2}'); return t
def version(): return re.search(r'versionCode=(\d+)', sh(f'dumpsys package {P}')).group(1)
class Sitio(http.server.SimpleHTTPRequestHandler):
    def log_message(self, f, *a): print('servido', f % a, flush=True)
threading.Thread(target=http.server.ThreadingHTTPServer(('', 8000), functools.partial(Sitio, directory='sitio')).serve_forever, daemon=True).start()
open('sitio/version.txt', 'w').write('1000\n')
time.sleep(20); print(adb('install', '-r', f'{M}-999.apk'))
sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS; appops set {P} REQUEST_INSTALL_PACKAGES allow; svc power stayon true; input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard')
for _ in range(20):
    if ' 0% packet loss' in sh('ping -c 1 -W 3 10.0.2.2'): break
    time.sleep(6)
print('red', sh('ping -c 1 -W 3 10.0.2.2')[-160:], sh('dumpsys connectivity | grep -i "active default"'), flush=True)
for caso, apk in (('ajena', f'{M}-ajena.apk'), ('propia', f'{M}-1000.apk')):
    shutil.copy(apk, f'sitio/{F}'); sh(f'am force-stop {P}; am start -W -n {P}/.MainActivity')
    for _ in range(8):
        time.sleep(4); b = toca('(?i)^(sí|actualizar)$')
        if b: break
        if M == 'wear': sh(f'input keyevent KEYCODE_HOME; sleep 1; am start -W -n {P}/.MainActivity')
    print(caso, 'pulsado', b); time.sleep(3); foto(caso + '1'); time.sleep(10); foto(caso + '2')
    print(caso, 'pantalla', [n[0] for n in nodos()], '| delante', re.findall(r'topResumedActivity.*', sh('dumpsys activity activities'))[:1])
    print(caso, 'confirmar', toca('(?i)^(update|install|actualizar|instalar|ok|yes|sí)$')); time.sleep(15); foto(caso + '3')
    print(caso, 'version instalada', version(), flush=True)
c = adb('logcat', '-d', '-b', 'crash'); print('cierres', P in c, c[-800:])
