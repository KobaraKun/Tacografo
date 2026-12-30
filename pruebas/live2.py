s = open('pruebas/repaso.py').read(); exec(compile(s[:s.index("ajustes(60, 0, 1)")], 'r', 'exec'))
exec(compile(s[s.index("def mete(x):"):s.index("def abre_descarga")], 'm', 'exec'))
print(sh('getprop ro.build.version.sdk_full')); sh(f'run-as {P} mkdir -p shared_prefs')
t = int(sh('date +%s')) * 1000; h = 3600_000
def esta(q):
    d = sh('dumpsys notification --noredact'); l = [x for x in re.findall(r'NotificationRecord\(.*?pkg=' + P + r'.*', d)]; r = d[d.find('pkg=' + P):][:4000] if l else ''
    print('##', q, '| puesta:', bool(re.search(r'id=1 ', ' '.join(l))), '| en directo:', 'PROMOTED_ONGOING' in r, '| quitada:', 'quitada' in sh(f'run-as {P} cat shared_prefs/estado.xml'))
L = f'<string name="s">3:{t-30*h};0:{t-12*h};3:{t-5*h};</string><long name="v" value="{t}" />' + CUADRANTE
mete(L); esta('primera vez'); foto('u1'); time.sleep(20); esta('20 s despues')
sh('am broadcast -n ' + P + '/.Alerts -a ' + P + '.REFRESCO'); time.sleep(3); esta('tras refrescar')
sh(f'am start -W -n {P}/.MainActivity'); time.sleep(3); esta('tras abrir'); sh('input keyevent KEYCODE_HOME')
print(adb('install', '-r', '-g', 'mobile/build/outputs/apk/debug/mobile-debug.apk', t=180)); time.sleep(8); esta('tras actualizar')
sh('cmd statusbar expand-notifications'); time.sleep(3); foto('u2'); sh('input swipe 300 1000 1300 1000 150'); time.sleep(3); foto('u3'); sh('cmd statusbar collapse'); esta('tras deslizarla'); sh(f'am start -W -n {P}/.MainActivity'); time.sleep(3); esta('y al abrir la app')
sh('input keyevent KEYCODE_HOME; cmd statusbar expand-notifications'); time.sleep(3); foto('u4'); sh('cmd statusbar collapse; input keyevent SLEEP'); time.sleep(3); sh('input keyevent WAKEUP'); time.sleep(3); foto('u5')
print(sh('logcat -d -b all | grep -iE "NotificationService|NotifAttention|tacografo.*notif|notif.*tacografo|promot|Descansos" | tail -90'))
