s = open('pruebas/repaso.py').read(); exec(compile(s[:s.index("ajustes(60, 0, 1)")], 'r', 'exec'))
exec(compile(s[s.index("def fecha(d):"):s.index("def jornada")], 'f', 'exec'))
exec(compile(s[s.index("def mete(x):"):s.index("def abre_descarga")], 'm', 'exec'))
exec(compile(s[s.index("def otros():"):s.index("partes = [")].split('\n', 1)[0] + '\n    pass\n', 'o', 'exec'))
sh(f'run-as {P} mkdir -p shared_prefs; cmd uimode night yes'); adb('root'); time.sleep(4); sh('settings put global auto_time 0; settings put global time_12_24 24; settings put system time_12_24 24'); fecha('011220002027')
t = int(sh('date +%s')) * 1000; h = 3600000
BASE = CUADRANTE + f'<string name="s">1:{t-60*h};3:{t-50*h};1:{t-13*h};0:{t-12*h};1:{t-10*h};0:{t-9*h};1:{t-8*h};3:{t-6*h-1800000};</string><long name="v" value="{t}" /><string name="vehiculos">5678 MNP|1&#10;1234 BCD|0&#10;</string>'
SAM = '<int name="estiloFilas" value="1" /><int name="estiloColor" value="1" /><int name="estiloFondo" value="1" /><int name="estiloEsquinas" value="2" />'
MOR = '<int name="estiloWidget" value="1" /><int name="estiloColor" value="7" /><int name="estiloFondo" value="2" /><int name="estiloEsquinas" value="1" /><int name="estiloHora" value="1" /><string name="estiloTurnos">1ª Molino y Faro|9&#10;</string>'
def arriba(): sh('input swipe 500 700 500 2200 120'); time.sleep(1)
def abajo(n=1):
    for _ in range(n): sh('input swipe 500 1900 500 500 250'); time.sleep(1)
def serie(n, extra):
    mete(BASE + extra)
    if busca('¿Qué llevas hoy?'): foto(n + '0-vehiculo'); toca('MNP', False); time.sleep(1)
    foto(n + '1-hoy'); pestana('Turnos'); foto(n + '2-turnos'); toca('Mes'); foto(n + '2b-mes'); toca('Marcar días') if busca('Marcar días') else toca('Marcar vacaciones, baja o festivos'); foto(n + '3-marcar'); toca('Hasta', False); time.sleep(1); foto(n + '3b-calendario'); toca('Cancelar', False); time.sleep(1); toca('Cancelar', False); time.sleep(1)
    pestana('Semana'); foto(n + '4-semana'); pestana('Más'); foto(n + '5-mas'); toca('Alarma', False); time.sleep(1); foto(n + '5b-ventana'); toca('Se repite', False); time.sleep(1); foto(n + '5c-lista'); sh('input keyevent BACK'); time.sleep(1); sh('input keyevent BACK'); time.sleep(1)
    pestana('Más'); toca('Servicios y horas de salida'); time.sleep(1); foto(n + '6-servicios')
    sh('input keyevent BACK'); time.sleep(1); pestana('Hoy'); sh('input swipe 700 2000 700 1500 300'); time.sleep(1); toca([x for x, _, _ in nodos() if x.startswith('Próxima salida')][0], False); time.sleep(1); foto(n + '7-salida')
    if busca('Otra hora…'): toca('Otra hora…', False); time.sleep(1); foto(n + '8-hora')
    if n == 's':
        sh('input swipe 380 1300 380 1100 300'); time.sleep(2); foto(n + '8b-rueda'); print([x for x in nodos() if 'Hora' in str(x) or 'Minutos' in str(x)])
    [(sh('input keyevent BACK'), time.sleep(1.5)) for _ in range(2)]
    pestana('Más'); toca('Personalizar'); time.sleep(1); foto(n + '9-personalizar'); abajo(); foto(n + '9b-personalizar'); abajo(2); foto(n + '9c-personalizar')
    if n != 's':
        toca('1ª Molino y Faro', False); time.sleep(1); foto(n + '9d-color')
        if busca('Cerrar'): toca('Cerrar', False)
def widget(n):
    pestana('Turnos'); toca('Semanas'); toca('Hoja para casa'); toca('Enviar foto', False); time.sleep(4)
    with open(f'capturas/{n}10-hoja.png', 'wb') as f: subprocess.run(['adb', 'exec-out', f'run-as {P} cat cache/hoja/Turnos.png'], stdout=f, timeout=40)
    sh('input keyevent BACK'); time.sleep(2)
    if n == 'a': toca('Poner el widget en la pantalla de inicio'); time.sleep(2); toca('Add to home screen', False); time.sleep(2)
    sh('input keyevent KEYCODE_HOME'); time.sleep(4); foto(n + '11-widget')
import traceback
for n, x in (('a', ''), ('s', SAM), ('m', MOR)):
    try: serie(n, x); sh('input keyevent BACK'); time.sleep(1); widget(n)
    except BaseException: traceback.print_exc(); foto(n + 'x-fallo')
    c = adb('logcat', '-d', '-b', 'crash'); print(n, 'CIERRE ' + c[-1800:] if P in c else 'sin cierres'); adb('logcat', '-c')
