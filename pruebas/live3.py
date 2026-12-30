s = open('pruebas/repaso.py').read(); exec(compile(s[:s.index("ajustes(60, 0, 1)")], 'r', 'exec'))
exec(compile(s[s.index("def mete(x):"):s.index("def abre_descarga")], 'm', 'exec'))
print(sh('getprop ro.build.version.sdk_full')); sh(f'run-as {P} mkdir -p shared_prefs')
t = int(sh('date +%s')) * 1000; h = 3600_000
def ver(q):
    sh(f'am start -W -n {P}/.MainActivity'); time.sleep(5); sh('input keyevent KEYCODE_HOME'); time.sleep(2)
    d = sh('dumpsys notification --noredact'); i = d.find('pkg=' + P); r = d[i:][:6000] if i >= 0 else ''
    print('##', q, '| en directo:', 'PROMOTED_ONGOING' in r, '| marca:', 'ongoingActivityNoti.automation' in r, '|', re.findall(r'android\.(?:title|text)=\S+ ?\(?([^\n]*)', r)[:2])
def pon(k, v): sh(f'settings put {k} {v}' if v is not None else f'settings delete {k}')
sh('cmd uimode night yes'); H = lambda n, m=0: t + n * h + m * 60000
sal = lambda at: f'<long name="salida" value="{at}" /><long name="salidaPuesta" value="{t}" /><string name="salidaRuta">Ruta de prueba</string>'
for q, x, at in (('manana', f'3:{t-60*h};1:{t-20*h};3:{t-12*h};', H(2)), ('reducido', f'3:{t-60*h};1:{t-20*h};3:{t-9*h-1200000};', H(1)), ('antes', f'3:{t-60*h};1:{t-20*h};3:{t-5*h};', H(6)), ('libro', f'3:{t-60*h};1:{t-20*h};3:{t-12*h};', H(40)), ('finde', f'3:{t-90*h};1:{t-60*h};3:{t-50*h};', H(14)), ('conducir', f'3:{t-30*h};0:{t-h};', H(20))):
    mete(f'<string name="s">{x}</string><long name="v" value="{t}" />' + sal(at)); ver(q); sh('cmd statusbar expand-notifications'); time.sleep(5); foto('n-' + q); sh('cmd statusbar collapse'); time.sleep(1)
print(adb('logcat', '-d', '-b', 'crash')[-1500:])
