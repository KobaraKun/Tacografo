s = open('pruebas/repaso.py').read(); exec(compile(s[:s.index("ajustes(60, 0, 1)")], 'r', 'exec'))
exec(compile(s[s.index("def mete(x):"):s.index("def abre_descarga")], 'm', 'exec'))
adb('root'); time.sleep(4); print(sh('getprop ro.build.version.sdk')); sh(f'run-as {P} mkdir -p shared_prefs')
t = int(sh('date +%s')) * 1000; h = 3600_000
def ev(l, extra=''): mete(f'<string name="s">{l}</string><long name="v" value="{t}" />' + CUADRANTE + extra)
for n, l in (('conducir', f'3:{t-14*h};0:{t-int(2.67*h)};'), ('pausa', f'3:{t-16*h};0:{t-3*h};3:{t-23*60000};'), ('trabajo', f'3:{t-16*h};1:{t-4*h};'), ('largo', f'3:{t-30*h};0:{t-12*h};3:{t-5*h};')):
    try: ev(l)
    except Exception as e: print(e)
    for _ in range(3):
        if any('Permitir' in x or x == 'Allow' for x, _, _ in nodos()): toca('Allow', False)
    if any(x.startswith('¿Qué llevas') for x, _, _ in nodos()): sh('input keyevent KEYCODE_BACK'); time.sleep(1)
    subir(); foto('n-' + n); sh('input keyevent KEYCODE_HOME'); time.sleep(3); foto('n-' + n + '-chip'); sh('cmd statusbar expand-notifications'); time.sleep(3); foto('n-' + n + '-panel'); sh('cmd statusbar collapse')
    d = sh('dumpsys notification --noredact'); i = d.find('pkg=' + P); print(n, 'PROMOTED' in d[i:i+4000], re.findall(r'flags=[^\s]*', d[i:i+4000])[:2], re.findall(r'android.text=String \((.*?)\)', d)[:3])
sh('input keyevent SLEEP'); time.sleep(3); sh('input keyevent WAKEUP'); time.sleep(3); foto('n-bloqueado')
print(sh('logcat -d -s Descansos:W')[-1500:]); c = adb('logcat', '-d', '-b', 'crash'); print('cierres', P in c, c[-800:])
