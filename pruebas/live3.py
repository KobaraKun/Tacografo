s = open('pruebas/repaso.py').read(); exec(compile(s[:s.index("ajustes(60, 0, 1)")], 'r', 'exec'))
exec(compile(s[s.index("def mete(x):"):s.index("def abre_descarga")], 'm', 'exec'))
print(sh('getprop ro.build.version.sdk_full')); sh(f'run-as {P} mkdir -p shared_prefs')
t = int(sh('date +%s')) * 1000; h = 3600_000
def ver(q):
    sh(f'am start -W -n {P}/.MainActivity'); time.sleep(5); sh('input keyevent KEYCODE_HOME'); time.sleep(2)
    d = sh('dumpsys notification --noredact'); i = d.find('pkg=' + P); r = d[i:][:6000] if i >= 0 else ''
    print('##', q, '| en directo:', 'PROMOTED_ONGOING' in r, '| marca:', 'ongoingActivityNoti.automation' in r, '|', re.findall(r'android\.(?:title|text)=\S+ ?\(?([^\n]*)', r)[:2])
def pon(k, v): sh(f'settings put {k} {v}' if v is not None else f'settings delete {k}')
for q, x in (('descanso', f'3:{t-30*h};0:{t-12*h};3:{t-5*h};'), ('pausa', f'3:{t-30*h};0:{t-2*h};3:{t-h//6};'), ('conducir', f'3:{t-30*h};0:{t-h};'), ('trabajo', f'3:{t-30*h};1:{t-4*h};')):
    mete(f'<string name="s">{x}</string><long name="v" value="{t}" />'); ver(q); sh('cmd statusbar expand-notifications'); time.sleep(3); foto('n-' + q); sh('cmd statusbar collapse'); time.sleep(1)
pon('secure enable_notification_nowbar_test', 1); ver('opcion encendida'); foto('n-propia')
pon('secure enable_notification_nowbar_test', 0); ver('opcion apagada')
print(adb('logcat', '-d', '-b', 'crash')[-1500:])
