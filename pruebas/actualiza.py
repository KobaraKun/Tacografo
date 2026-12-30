"""Actualiza de verdad en el movil virtual, con el instalador de antes y con el nuevo, y mira el permiso de la alarma."""
import os, re, subprocess, time, threading, http.server, functools
P = 'es.tacografo.descansos'; os.makedirs('capturas', exist_ok=True)
def adb(*a, t=300):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=t); return (r.stdout + r.stderr).decode(errors='replace')
def sh(c): return adb('shell', c)
def foto(n): open(f'capturas/u-{n}.png', 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout)
def nodos():
    sh('uiautomator dump /sdcard/u.xml'); x = sh('cat /sdcard/u.xml')
    return [(t or d, *map(int, b)) for t, d, *b in re.findall(r'text="([^"]*)"[^>]*?content-desc="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x) if t or d]
def toca(p, n=10):
    for _ in range(n):
        for t, a, b, c, d in nodos():
            if re.search(p, t): sh(f'input tap {(a + c) // 2} {(b + d) // 2}'); time.sleep(2); return t
        time.sleep(2)
def version(): return re.search(r'versionCode=(\d+)', sh(f'dumpsys package {P}') + 'versionCode=0').group(1)
def permiso(): return sh(f'cmd appops get {P} USE_FULL_SCREEN_INTENT').strip()
h = functools.partial(http.server.SimpleHTTPRequestHandler, directory='sirve'); os.makedirs('sirve', exist_ok=True)
threading.Thread(target=http.server.ThreadingHTTPServer(('0.0.0.0', 8000), h).serve_forever, daemon=True).start()
def ofrece(v): open('sirve/version.txt', 'w').write(str(v)); open('sirve/descansos-movil.apk', 'wb').write(open(f'v{v}.apk', 'rb').read())
ofrece(1101)
print(adb('install', 'v1100.apk'), version()); sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS; appops set {P} REQUEST_INSTALL_PACKAGES allow; svc power stayon true; input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard')
def pasa(v, n):
    ofrece(v); print(n, 'antes:', version(), permiso())
    sh(f'am force-stop {P}; am start -W -n {P}/.MainActivity'); time.sleep(6)
    print(' ', toca('^Actualizar$')); time.sleep(8); foto(n + '1'); print('  confirma', toca('(?i)^(update|install|actualizar)$')); time.sleep(20); foto(n + '2')
    print(n, 'despues:', version(), permiso()); print('  avisos', re.findall(r'android.title=String \((.*?)\)', sh('dumpsys notification --noredact')))
pasa(1101, 'viejo')
sh(f'cmd appops set --uid {P} USE_FULL_SCREEN_INTENT allow')
pasa(1102, 'nuevo')
sh(f'cmd appops set --uid {P} USE_FULL_SCREEN_INTENT deny')
pasa(1103, 'quitado')
c = adb('logcat', '-d', '-b', 'crash'); print('cierres', P in c, c[-900:]); print(sh('logcat -d -s Descansos:W')[-600:])
