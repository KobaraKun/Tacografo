"""Con lo ya publicado: instala la app del reloj, abre Esferas y pone la primera como haria una persona."""
import os, re, subprocess, time, urllib.request
P = 'es.tacografo.descansos'; os.makedirs('capturas', exist_ok=True)
def adb(*a, t=300):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=t); return (r.stdout + r.stderr).decode(errors='replace')
def sh(c): return adb('shell', c)
def foto(n): open(f'capturas/{n}.png', 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout); print('foto', n, flush=True)
def nodos():
    sh('uiautomator dump /sdcard/u.xml'); x = sh('cat /sdcard/u.xml')
    return [(t, *map(int, b)) for t, *b in re.findall(r'text="([^"]+)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x)]
def toca(p):
    for t, a, b, c, d in nodos():
        if re.search(p, t): sh(f'input tap {(a + c) // 2} {(b + d) // 2}'); time.sleep(2); return t
urllib.request.urlretrieve('https://github.com/KobaraKun/Tacografo/releases/latest/download/descansos-reloj.apk', 'r.apk')
time.sleep(30); print(adb('uninstall', P)); print(adb('install', 'r.apk'))
sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS; appops set {P} REQUEST_INSTALL_PACKAGES allow; svc power stayon true; input keyevent KEYCODE_WAKEUP; am start -W -n {P}/.MainActivity'); time.sleep(8)
for _ in range(9):
    if any(n[0] in ('Instalar', 'Instalada') for n in nodos()): break
    sh('input swipe 400 227 60 227 250'); time.sleep(3)
foto('e-i1'); print('toca', toca('^Instalar$')); time.sleep(12); foto('e-i2'); print(nodos())
print('toca', toca(r'(?i)^(install|instalar|ok|yes|sí)$')); time.sleep(12); foto('e-i3'); print(nodos()); print(sh('pm list packages es.tacografo'))
print(sh('am broadcast -a com.google.android.wearable.app.DEBUG_SURFACE --es operation set-watchface --es watchFaceId es.tacografo.esfera.disco')); time.sleep(8); foto('e-i4')
def cambia(k): sh(f'am start -W -n {P}/.MainActivity'); time.sleep(4); sh('input tap 227 227'); time.sleep(1.5); print(toca(k)); sh('input keyevent KEYCODE_HOME'); time.sleep(8)
cambia('Conducir'); foto('e-i5'); time.sleep(65); cambia('Trabajo'); foto('e-i6')
c = adb('logcat', '-d', '-b', 'crash'); print('cierres', P in c, c[-800:])
