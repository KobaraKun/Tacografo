"""Actualiza en el reloj virtual de la 1.31 publicada a la ultima, como lo haria una persona."""
import os, re, subprocess, time, urllib.request
P = 'es.tacografo.descansos'; os.makedirs('capturas', exist_ok=True)
def adb(*a, t=300):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=t); return (r.stdout + r.stderr).decode(errors='replace')
def sh(c): return adb('shell', c)
def foto(n): open(f'capturas/s-{n}.png', 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout)
def nodos():
    sh('uiautomator dump /sdcard/u.xml'); x = sh('cat /sdcard/u.xml')
    return [(t, *map(int, b)) for t, *b in re.findall(r'text="([^"]+)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x)]
def toca(p):
    for t, a, b, c, d in nodos():
        if re.search(p, t): sh(f'input tap {(a + c) // 2} {(b + d) // 2}'); return t
def version(): return re.search(r'versionCode=(\d+)', sh(f'dumpsys package {P}') + 'versionCode=0').group(1)
urllib.request.urlretrieve('https://github.com/KobaraKun/Tacografo/releases/download/v1.31/descansos-reloj.apk', 'r.apk')
for _ in range(25):
    if ' 0% packet loss' in sh('ping -c 1 -W 3 10.0.2.2'): break
    time.sleep(6)
print(adb('uninstall', P), adb('install', 'r.apk'), version())
for e in ('digital', 'disco'):
    urllib.request.urlretrieve(f'https://github.com/KobaraKun/Tacografo/releases/download/v1.31/esfera-{e}.apk', 'e.apk'); print(e, adb('install', 'e.apk'))
print(sh('am broadcast -a com.google.android.wearable.app.DEBUG_SURFACE --es operation set-watchface --es watchFaceId es.tacografo.esfera.disco')); time.sleep(12); foto('0')
print('esfera', sh('dumpsys activity services | grep -i "watchface" | head -3'), sh('dumpsys wallpaper | grep -i -m3 "mWallpaperComponent\|tacografo"'))
sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS; appops set {P} REQUEST_INSTALL_PACKAGES allow; svc power stayon true; input keyevent KEYCODE_WAKEUP; logcat -c')
for _ in range(10):
    sh(f'input keyevent KEYCODE_HOME; sleep 1; am start -W -n {P}/.MainActivity'); time.sleep(5); b = toca('(?i)^sí$')
    if b: break
print('pulsado', b)
for i in range(24):
    time.sleep(5); n = [x[0] for x in nodos()]
    if any(re.search('(?i)^(update|install)$', x) for x in n) or 'No se ha podido' in sh('dumpsys notification --noredact'): break
foto('1'); print('tras', (i + 1) * 5, 's', n); print('confirma', toca('(?i)^(update|install)$')); time.sleep(20); foto('2')
sh('input keyevent KEYCODE_HOME'); time.sleep(8); foto('3')
print('version', version(), [x[0] for x in nodos()])
print(sh('dumpsys notification --noredact | grep -E "android.title|android.text" | tail -8'))
