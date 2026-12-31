import subprocess as sp
s = open('pruebas/repaso.py').read(); exec(compile(s[:s.index("ajustes(60, 0, 1)")], 'r', 'exec'))
for a, b in (("def fecha(d):", "def jornada"), ("def mete(x):", "def abre_descarga")): exec(compile(s[s.index(a):s.index(b)], 'f', 'exec'))
exec(compile(s[s.index('def pulsa_dentro'):s.index('def otros():')], 'p', 'exec'))
o = s[s.index("    print('Ideas:"):s.index("    print('Copia de seguridad')")]
sh(f'run-as {P} mkdir -p shared_prefs; cmd uimode night yes'); adb('root'); time.sleep(4); sh('settings put global auto_time 0; settings put system time_12_24 24'); fecha('011320002027')
exec(compile('def ideas():\n' + o, 'i', 'exec'))
import traceback
try: ideas()
except BaseException: traceback.print_exc(); foto('zz-fallo')
SAM = '<int name="estiloFilas" value="1" /><int name="estiloColor" value="1" /><int name="estiloFondo" value="1" /><int name="estiloEsquinas" value="2" /><string name="estiloOculto"></string>'
H = 3600000; ahora = int(sh('date +%s')) * 1000
mete(CUADRANTE + SAM + f'<string name="s">1:{ahora - 90 * H};3:{ahora - 80 * H};1:{ahora - 50 * H};0:{ahora - 48 * H};1:{ahora - 45 * H};3:{ahora - 40 * H};1:{ahora - 20 * H};3:{ahora - 7 * H};</string><long name="v" value="{ahora}" /><string name="dias">2027-01-11||300|&#10;2027-01-12||60|&#10;2027-01-13||90|&#10;</string>')
pestana('Semana'); foto('s1-semana'); pestana('Turnos'); toca('Mes'); [sh('input swipe 700 2300 700 900 300') or time.sleep(1) for _ in range(2)]; foto('s2-mes'); pestana('Más'); toca('Personalizar'); [sh('input swipe 700 2300 700 700 300') or time.sleep(1) for _ in range(2)]; foto('s3-pers'); sh('input swipe 700 2300 700 1000 300'); time.sleep(1); foto('s4-pers')
sh('input keyevent KEYCODE_HOME'); time.sleep(3); foto('s5-casa')
c = adb('logcat', '-d', '-b', 'crash'); print('CIERRE ' + c[-2500:] if P in c else 'sin cierres')
