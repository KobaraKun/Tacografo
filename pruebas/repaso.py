"""Repaso completo de la app en un Android virtual, antes de publicar. Usa el modo prueba y la interfaz real."""
import os, re, subprocess, sys, time, xml.etree.ElementTree as ET

P = 'es.tacografo.descansos'
os.makedirs('capturas', exist_ok=True)
hechas = 0


def adb(*a, t=40):
    return subprocess.run(['adb', *a], capture_output=True, text=True, timeout=t, errors='replace').stdout


def sh(c): return adb('shell', c)


def nodos():
    for _ in range(6):
        sh('rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml')
        x = sh('cat /sdcard/u.xml')
        if '<hierarchy' in x:
            try:
                l = [(n.get('text') or '', n.get('content-desc') or '', [int(v) for v in re.findall(r'\d+', n.get('bounds'))])
                     for n in ET.fromstring(x[x.index('<?xml'):]).iter('node')]
                w = [b for t, _, b in l if t == 'Wait'] if any(t.endswith("isn't responding") and 'Descansos' not in t for t, _, _ in l) else []
                if not w: return l
                b = w[0]; sh(f'input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}'); print('  (el Android virtual se ha atascado)'); time.sleep(3)  # su pantalla de inicio, no la app
            except ET.ParseError: pass
        time.sleep(1)
    raise SystemExit('No se puede leer la pantalla')


def foto(n):
    with open(f'capturas/{n}.png', 'wb') as f: subprocess.run(['adb', 'exec-out', 'screencap', '-p'], stdout=f, timeout=40)


def subir(larga=False):
    """Arriba del todo; si la página es larga, sigue hasta que ya no se mueva nada."""
    antes = None
    for _ in range(6 if larga else 1):
        for _ in range(4): sh('input swipe 700 900 700 2800 120')
        time.sleep(1); ahora = [b for _, _, b in nodos()] if larga else None
        if larga and ahora == antes: return
        antes = ahora


def bajar(): sh('input swipe 700 2300 700 1200 400'); time.sleep(1)


def tope(l):
    """Donde empieza la barra de abajo: lo que pasa por detras no se puede pulsar. En las ventanas no hay barra."""
    return min([b[1] for _, d, b in l if d.startswith('Ir a ')] or [2950]) - 12


def busca(t):
    l = nodos(); fin = tope(l)
    for x, _, b in l:
        if x == t or (t.endswith('…') and x.startswith(t[:-1])):
            y = (b[1] + b[3]) // 2
            if 200 < y < fin and b[3] - b[1] > 20: return (b[0] + b[2]) // 2, y


def toca(t, desplaza=True):
    for i in range(16 if desplaza else 4):
        p = busca(t)
        if p:
            sh(f'input tap {p[0]} {p[1]}'); time.sleep(1.2); return
        bajar() if desplaza else time.sleep(1)
        if i == 8 and desplaza: subir(True)  # la pagina es larga y, si va lento, cada gesto baja menos
    foto('fallo'); raise SystemExit(f'No encuentro "{t}"')


def sale(que, t, titulos):
    """Un aviso que dura pocos segundos: se mira seguido hasta verlo."""
    fin, vi = time.time() + 20, []
    while time.time() < fin:
        vi = titulos()
        if t in vi: break
        time.sleep(.3)
    comprueba(que, t in vi, vi)


def falla(que, vi): foto('fallo'); raise SystemExit(f'FALLO en {que}: {vi}')


def comprueba(que, ok, vi=''):
    global hechas
    if not ok: falla(que, vi)
    hechas += 1; print('  bien:', que, flush=True)


def anillo():
    for _ in range(3):
        for _, d, _ in nodos():
            if ': ' in d or 'completo' in d: return d
        subir()
    falla('anillo', 'no se ve')


def texto_en_pantalla(t, vueltas=9):
    subir()
    for _ in range(vueltas):
        for x, _, _ in nodos():
            if re.search(t, x): return True
        bajar()
    return False


def pestana(t):
    """Una de las cuatro pantallas de la barra de abajo."""
    for _ in range(4):
        for _, d, b in nodos():
            if d == 'Ir a ' + t: sh(f'input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}'); time.sleep(1); return
        time.sleep(1)
    foto('fallo'); raise SystemExit(f'No encuentro la pestaña {t}')


def semana(t, captura=None):
    pestana('Semana'); ok = texto_en_pantalla(t)
    if captura: foto(captura)
    pestana('Hoy'); return ok


def suena(): return 'ServiceRecord' in sh(f'dumpsys activity services {P} | grep "Ring}}"')


def boton():
    for _, d, b in nodos():
        if d == 'Parar la alarma': return (b[0] + b[2]) // 2, (b[1] + b[3]) // 2


def desliza(px, ms=350):
    x, y = boton(); sh(f'input swipe {x} {y} {x + px} {y - px // 4} {ms}'); time.sleep(1.5)


def parar():
    """Para la alarma desde la notificacion flotante o desde su pantalla, si esta sonando."""
    if not suena(): return False
    for _ in range(4):
        if boton(): desliza(430)
        elif suena(): sh('input tap 377 564'); time.sleep(1.5)  # PARAR en la notificacion flotante
        if not suena(): return True
    sh('cmd statusbar collapse'); time.sleep(5)
    return not suena()


def salta(*b):
    pestana('Hoy'); subir()
    for x in b:
        toca(x, False); parar()


CORTO = {'Conducción': 'Conducir', 'Otros trabajos': 'Trabajo'}
def actividad(a):
    pestana('Hoy'); subir(); toca(CORTO.get(a, a)); parar()
    if a == 'Conducción':  # fuera del modo prueba, el modo cabina tapa lo demás
        for _, d, b in nodos():
            if d == 'Cerrar el modo cabina': sh(f'input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}'); time.sleep(1); break


def ajustes(seg, cada, veces):
    sh(f'am force-stop {P}')
    x = f'<?xml version="1.0" encoding="utf-8"?><map><int name="segundos" value="{seg}"/><int name="cada" value="{cada}"/><int name="veces" value="{veces}"/></map>'
    open('/tmp/a.xml', 'w').write(x); adb('push', '/tmp/a.xml', '/data/local/tmp/a.xml')
    sh(f'chmod 644 /data/local/tmp/a.xml; run-as {P} mkdir -p shared_prefs; run-as {P} cp /data/local/tmp/a.xml shared_prefs/alarma.xml')
    sh(f'am start -W -n {P}/.MainActivity'); time.sleep(4)


def vaciar(): pestana('Más'); toca('Borrar todo y empezar de cero'); toca('Borrar', False); time.sleep(1); subir()


adb('uninstall', P)
print(adb('install', '-r', '-g', 'mobile/build/outputs/apk/debug/mobile-debug.apk', t=180))
sh('settings put global hide_error_dialogs 1; wm size 1440x3120; wm density 560; svc power stayon true; media volume --stream 4 --set 5')
adb('logcat', '-b', 'crash', '-c')
ajustes(60, 0, 1)  # larga, para que siempre la pare el guion y no se acabe sola


def cuentas():
    global d
    print('Modo prueba')
    pestana('Más'); foto('0-mas'); toca('Modo prueba'); toca('Entrar', False)
    comprueba('tira del modo prueba', texto_en_pantalla('MODO PRUEBA', 1))

    print('Pasarse de las 4:30')
    actividad('Conducción'); salta('+4 h')
    d = anillo(); comprueba('faltan 30 min', re.search(r'Pausa de 45 min: 0:(29|30)$', d), d)
    salta('+15 min', '+15 min'); d = anillo(); comprueba('limite pasado', re.search(r'45 min: -0:0', d), d)
    salta('+15 min'); foto('1-limite'); comprueba('sale la infraccion', semana('^1  ›$', '1b-semana'))
    actividad('Descanso'); salta('+15 min', '+15 min', '+15 min'); d = anillo(); comprueba('pausa de 45', d.startswith('Pausa hecha'), d)
    actividad('Conducción'); d = anillo(); comprueba('tras 4:45 manda el limite de 9 h', re.search(r'Límite de 9 h de conducción: 4:1[345]$', d), d)

    print('Pausa partida')
    vaciar(); actividad('Conducción'); salta('+1 h'); actividad('Descanso'); salta('+15 min')
    actividad('Conducción'); salta('+1 h'); d = anillo(); comprueba('pide 30 min', re.search(r'Pausa de 30 min: 2:(28|29|30)$', d), d)
    actividad('Descanso'); salta('+15 min', '+15 min'); d = anillo(); comprueba('pausa 15 + 30', d.startswith('Pausa hecha'), d)

    print('En equipo')
    actividad('Conducción'); toca('En equipo'); toca('Toda la jornada', False)
    comprueba('30 h en equipo', texto_en_pantalla('Descanso dentro de 30 h')); foto('2-equipo')

    print('Proxima salida')
    vaciar(); actividad('Descanso'); salta(*['+4 h'] * 12); actividad('Otros trabajos'); salta('+4 h')
    toca('Elegir…'); toca('+ Añadir una ruta', False); [(sh(f'input text {x}'), time.sleep(.6)) for x in 'Vigo']; sh('input keyevent KEYCODE_BACK'); time.sleep(1); toca('Guardar', False)
    time.sleep(1); foto('3b-ruta'); comprueba('ruta guardada', bool(busca('08:00   Vigo')), [x for x, _, _ in nodos() if x]); toca('Listo', False); foto('3c-elegir'); toca('Vigo', False)
    comprueba('si acabara ahora', texto_en_pantalla('^Si acabaras ahora: ')); foto('3d-salida')
    actividad('Descanso'); salta('+4 h'); foto('3e-descansando'); comprueba('descansando', texto_en_pantalla('^Descanso actual$'))
    print('Semanal reducido y compensacion')
    vaciar(); actividad('Conducción'); salta('+1 h'); actividad('Descanso'); salta(*['+4 h'] * 7, '+1 h', '+1 h')
    comprueba('avisa de lo que deberas', semana('Si sales ahora es reducido: deberás (15:00|14:59)'))
    actividad('Otros trabajos'); comprueba('pide 60 h', semana('^(60:00|59:5[5-9]) h$')); comprueba('debe 15 h', semana('(15:00|14:5[5-9]) h que debes'))
    comprueba('jornada en la lista', semana('^Jornada de hoy$')); comprueba('semanal en la lista', semana('^Descanso semanal reducido$')); foto('3b-jornadas')
    comprueba('toca normal', semana('Tiene que ser normal', '3-semanal'))
    actividad('Descanso'); salta(*['+4 h'] * 15); d = anillo(); comprueba('semanal completo', 'semanal completo' in d, d)
    comprueba('nada pendiente', semana('no debes nada'))
    actividad('Otros trabajos'); comprueba('vuelve a 45 h', semana('^45:00 h$')); comprueba('puede ser reducido', semana('O reducido desde 24 h'))
    subir(); toca('Salir'); comprueba('datos reales intactos', texto_en_pantalla('^Empecemos$', 1))


def avisos():
    print('Revision con el movil bloqueado')
    ajustes(0, 1, 3)
    pestana('Más'); toca('Comprobar que los avisos funcionan'); toca('Probar con el móvil bloqueado')
    sh('input keyevent SLEEP'); time.sleep(26)
    comprueba('suena bloqueado', suena()); foto('4-bloqueado')
    comprueba('pantalla completa', boton())
    desliza(150); comprueba('deslizar poco no la para', suena()); foto('4b-tras-poco'); desliza(430, 40); comprueba('deslizar la para, aunque sea muy rapido', not suena())
    sh('input keyevent WAKEUP; wm dismiss-keyguard'); time.sleep(1)
    sh('cmd statusbar collapse'); time.sleep(2)
    if not busca('Llegó a su hora'): sh(f'am start -W -n {P}/.MainActivity'); time.sleep(2); pestana('Más'); toca('Comprobar que los avisos funcionan')
    comprueba('resultado puntual', texto_en_pantalla('Puntual|Con [2-5] s')); comprueba('resultado sonido', texto_en_pantalla('La app lo ha puesto a sonar'))
    comprueba('resultado pantalla', texto_en_pantalla('Ha salido')); foto('5-revision')
    sh('input keyevent BACK'); time.sleep(1)

    print('Posponer y parar')
    actividad('Otros trabajos'); pestana('Más'); toca('Conectar por Bluetooth'); comprueba('prueba del tacógrafo', texto_en_pantalla('^Solo lee')); foto('5b-tacografo')
    toca('Buscar tacógrafo'); time.sleep(3)
    for t in ('Allow', 'Allow'):
        if busca(t): toca(t, False)
    time.sleep(3); foto('5c-buscando'); print([x for x, _, _ in nodos()])
    for _ in range(12): # aqui no hay ninguno: tiene que decirlo y seguir viva
        if busca('No ha funcionado') or busca('Buscar tacógrafo'): break
        time.sleep(3)
    foto('5d-sin-tacografo'); comprueba('lo dice', texto_en_pantalla('^No ha funcionado$|^Buscar tacógrafo$')); sh('input keyevent BACK'); time.sleep(1)
    actividad('Conducción'); time.sleep(1)
    pestana('Más'); toca('Alarma'); foto('5e-alarma'); comprueba('ajuste de la alarma', busca('Hasta que la pare')); toca('Probar', False); time.sleep(8); foto('6-sonando')
    comprueba('hasta que la pare', suena()); toca('Posponer 1 min', False); time.sleep(1)
    if suena(): sh('cmd statusbar expand-notifications'); time.sleep(2); foto('posponer'); falla('posponer', 'sigue sonando')
    comprueba('pospuesta', 'REPETIR' in sh('dumpsys alarm')); time.sleep(62)
    comprueba('vuelve a sonar', suena()); comprueba('parada', parar()); time.sleep(1)
    comprueba('no se repite', 'tag=*walarm*:es.tacografo.descansos.REPETIR' not in sh('dumpsys alarm | grep -B1 -A3 "Alarm{.*es.tacografo"'))

    print('Botones de la notificacion y cambio de actividad')
    actividad('Descanso'); comprueba('icono de cuenta atras', 'id=1 ' in sh(f'dumpsys notification --noredact | grep "pkg={P}"'))
    puesta = lambda: 'id=1 ' in sh(f'dumpsys notification --noredact | grep "pkg={P}"')
    adb('root'); time.sleep(4); sh(f'input keyevent KEYCODE_HOME; am broadcast -n {P}/.Alerts -a {P}.QUITADA'); time.sleep(3); comprueba('quitada a mano, no insiste', not puesta())
    sh(f'am start -W -n {P}/.MainActivity'); time.sleep(4); comprueba('al abrir la app vuelve', puesta())
    sh(f'input keyevent KEYCODE_HOME; am broadcast -n {P}/.Alerts -a {P}.QUITADA'); time.sleep(3); sh(f'am broadcast -n {P}/.Alerts -a android.intent.action.MY_PACKAGE_REPLACED'); time.sleep(3); comprueba('al actualizar vuelve', puesta())
    sh(f'am start -W -n {P}/.MainActivity'); time.sleep(3)
    vaciar(); comprueba('borrado', texto_en_pantalla('^Empecemos$', 1))


def fecha(d):
    """Pone la hora del móvil (mmddHHMMaaaa), para que con el cuadrante inventado siempre toque lo mismo."""
    sh(f'am force-stop {P}; date {d}.00'); time.sleep(3)


def jornada(horas, noche=False, camion=None, abierta=True):
    """Una jornada de otros trabajos que empezó hace esas horas, tras un descanso semanal, sin tocar el cuadrante guardado."""
    sh(f'am force-stop {P}'); time.sleep(1)
    x = sh(f'run-as {P} cat shared_prefs/estado.xml'); t = int(sh('date +%s')) * 1000; h = 3600_000
    x = re.sub(r' *<(string|long) name="(s|v)"[^\n]*\n', '', x)
    if noche: x = re.sub(r'360\|-1\|Faro Completo\|', '1410|-1|Faro Completo|n', x)
    if camion: x = x.replace('<map>', f'<map>\n<string name="camiones">{t - 6 * h}|{t - h}|{camion}</string>')
    x = x.replace('<map>', f'<map>\n<string name="s">1:{t - 70 * h};3:{t - (60 + horas) * h};{f'1:{t - horas * h};' if abierta else ''}</string>\n<long name="v" value="{t}" />')
    open('/tmp/e.xml', 'w').write(x); adb('push', '/tmp/e.xml', '/data/local/tmp/e.xml')
    sh(f'chmod 644 /data/local/tmp/e.xml; run-as {P} cp /data/local/tmp/e.xml shared_prefs/estado.xml; am start -W -n {P}/.MainActivity'); time.sleep(5)


def vehiculo(letras, tipo):
    toca('+ Añadir vehículo'); [(sh(f'input text {x}'), time.sleep(.6)) for x in letras]; toca(tipo, False); time.sleep(1)


def turnos():
    print('Foto del cuadrante')
    adb('root'); time.sleep(4); sh('settings put global auto_time 0; settings put global time_12_24 24; settings put system time_12_24 24'); fecha('011110002027')
    adb('push', 'pruebas/cuadrante-a.jpg', '/sdcard/Pictures/cuadrante.jpg')
    sh('content call --method scan_volume --uri content://media --arg external_primary'); time.sleep(3)
    comprueba('foto en el móvil', '_id=' in sh('content query --uri content://media/external/images/media --projection _id'))
    sh(f'am start -W -n {P}/.MainActivity'); time.sleep(4); pestana('Turnos'); time.sleep(2); foto('7-turnos'); toca('Leer una foto', False)
    for x in 'Adrian': sh(f'input text {x}'); time.sleep(.6)
    comprueba('nombre escrito', any(x == 'Adrian' for x, _, _ in nodos())); sh('input keyevent KEYCODE_BACK'); time.sleep(1); toca('Guardar', False); time.sleep(5); foto('7a-elegir')
    f = [b for t, d, b in nodos() if d.startswith('Photo taken') or t == 'cuadrante.jpg']; comprueba('selector de fotos', f, [n[:2] for n in nodos()])
    sh(f'input tap {(f[0][0] + f[0][2]) // 2} {(f[0][1] + f[0][3]) // 2}'); time.sleep(3)
    for _ in range(25):
        if any(x == '¿Está bien?' for x, _, _ in nodos()): break
        toca('Done', False) if busca('Done') else None
        time.sleep(4)
    foto('7-repaso'); print(sh('logcat -d -s Descansos:W')[:900]); comprueba('dos semanas', texto_en_pantalla('^4 – 10 ene$') and texto_en_pantalla('^11 – 17 ene$'))
    comprueba('ruta 4 seguida', texto_en_pantalla('^L a V$')); comprueba('libres juntos', texto_en_pantalla('^J y V$')); comprueba('servicio leído', texto_en_pantalla('^1ª Faro y Molino$'))
    foto('7b-repaso'); toca('Guardar')

    print('Horas')
    comprueba('pide las horas', texto_en_pantalla('^Hora de salida$'))
    for _ in range(8):
        if not busca('Poner'): break
        toca('Poner', False); toca('Guardar', False)
    comprueba('todas puestas', not busca('Poner')); toca('1ª Faro y Molino'); toca('Los sábados'); toca('Guardar', False); comprueba('sábado aparte', texto_en_pantalla('^Sábados a las 06:00$'))
    subir(); toca('2ª Faro y Hotel Ribera'); toca('Con furgón'); time.sleep(1); comprueba('furgón puesto', any(d == 'Con furgón, activado' for _, d, _ in nodos()))
    foto('8b-abierto'); subir(); toca('1ª Faro y Molino'); toca('Vehículo de siempre'); foto('8a-lista'); vehiculo('jkl', 'Es camión'); comprueba('vehículo de siempre', texto_en_pantalla('^JKL  ›$'))
    subir(); foto('8-horas'); toca('Listo'); comprueba('semana prevista', texto_en_pantalla('^previsto$')); subir(); foto('9-cuadrante')
    dia = [b for _, d, b in nodos() if d.startswith('martes 12 de enero')]; comprueba('día en la semana', dia and '1ª Faro y Molino' in [d for _, d, b in nodos() if d.startswith('martes 12 de enero')][0])
    b = dia[0]; sh(f'input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}'); time.sleep(2); foto('9b-dia')
    comprueba('sale el de siempre', any(x == 'JKL' for x, _, _ in nodos())); toca('+', False); toca('+', False); toca('+', False); comprueba('horas extra', busca('1 h 30 min'))
    toca('Escribe lo que quieras', False); sh('input text rueda'); time.sleep(1); foto('9c-nota'); sh('input keyevent KEYCODE_BACK'); time.sleep(1); toca('Guardar', False)
    toca('Mes'); comprueba('mes', texto_en_pantalla('^Enero 2027$')); foto('9d-mes'); comprueba('suma del mes', texto_en_pantalla('^1 h 30 min$'))
    dia = [d for _, d, _ in nodos() if d.startswith('martes 12 de enero')]; subir(); toca('›', False); comprueba('mes siguiente', busca('Febrero 2027')); toca('Semanas')

    print('Hoja para casa')
    toca('Hoja para casa'); foto('20-hoja'); comprueba('semanas de la hoja', busca('Del 11 al 17 ene') and not any(x.startswith('Saldrá sin hora') for x, _, _ in nodos())); toca('Enviar foto', False); time.sleep(4); foto('20b-enviar')
    with open('capturas/20c-hoja.png', 'wb') as f: subprocess.run(['adb', 'exec-out', f'run-as {P} cat cache/hoja/Turnos.png'], stdout=f, timeout=40)
    comprueba('imagen de la hoja', open('capturas/20c-hoja.png', 'rb').read(4) == b'\x89PNG' and os.path.getsize('capturas/20c-hoja.png') > 50000)
    sh('input keyevent KEYCODE_BACK'); time.sleep(2); toca('Hoja para casa'); toca('Imprimir', False); time.sleep(8); foto('20d-imprimir')
    comprueba('pantalla de imprimir', 'printspooler' in sh('dumpsys activity activities | grep -i resumed')); sh('input keyevent KEYCODE_BACK'); time.sleep(2); comprueba('y vuelve a la app', busca('Hoja para casa'))
    toca('Hoja para casa'); toca('Abrir PDF', False); time.sleep(6); foto('20e-pdf'); comprueba('hoja en PDF', sh(f'run-as {P} sh -c "head -c 5 cache/hoja/*.pdf"').startswith('%PDF'))
    sh(f'am force-stop com.google.android.apps.docs; am start -W -n {P}/.MainActivity'); time.sleep(4); pestana('Turnos'); toca('Hoja para casa'); sh('input keyevent KEYCODE_BACK'); time.sleep(1)

    print('Leer otra vez con un día marcado')
    subir(); toca('Marcar días'); toca('Guardar', False); time.sleep(1); subir(); toca('Semanas'); toca('Leer foto'); time.sleep(5)
    f = [b for t, d, b in nodos() if d.startswith('Photo taken') or t == 'cuadrante.jpg'][0]; sh(f'input tap {(f[0] + f[2]) // 2} {(f[1] + f[3]) // 2}'); time.sleep(3)
    for _ in range(25):
        if any(x == '¿Está bien?' for x, _, _ in nodos()): break
        toca('Done', False) if busca('Done') else None
        time.sleep(4)
    comprueba('lo marcado se queda', texto_en_pantalla('^Lo marcaste tú. En el cuadrante: 2ª Faro y Hotel Ribera$')); foto('21-marcado'); toca('Guardar'); time.sleep(2)
    subir(); comprueba('y sigue después de guardar', busca('Vacac.')); toca('Marcar días'); toca('Quitar lo marcado', False); toca('Guardar', False); time.sleep(1); subir(); comprueba('al quitarlo, vuelve el turno', not busca('Vacac.')); toca('Semanas')

    print('Widget')
    toca('Poner el widget en la pantalla de inicio'); time.sleep(2); foto('10-pedir'); toca('Add to home screen', False); time.sleep(2)
    sh('input keyevent KEYCODE_HOME'); time.sleep(4); foto('10-widget'); comprueba('widget puesto', any(x == 'Hoy, lunes' for x, _, _ in nodos()))
    comprueba('widget con lo que toca', busca('2ª Faro'))
    try: # estirarlo como con el dedo; solo para mirarlo
        q = nodos(); a = [b for x, _, b in q if x == 'Hoy, lunes'][0]; z = max(b[3] for x, _, b in q if x in ('Libre', '2ª Faro'))
        sh(f'input swipe 540 {a[3] + 40} 540 {a[3] + 40} 1300'); time.sleep(2); foto('10c-asas'); sh(f'input swipe 540 {z + 75} 540 1750 1500'); time.sleep(3); sh('input tap 540 2150'); time.sleep(2); foto('10d-estirado')
        print('  estirado, horas:', sum(x == '06:00' for x, _, _ in nodos()), sum(x == 'Libre' for x, _, _ in nodos()), 'libres')
    except Exception as e: print('  sin estirar', e)
    comprueba('widget, mañana', any(x.startswith('Mañana: 1ª Faro') for x, _, _ in nodos()))

    print('Proxima salida')
    jornada(4); comprueba('pregunta al empezar', busca('¿Qué llevas hoy?')); foto('10b-pregunta'); vehiculo('xyz', 'Es furgón')
    comprueba('la de mañana, sola', texto_en_pantalla('^Próxima salida · Ruta 1$') and texto_en_pantalla('^mar 06:00$')); subir(); foto('11-lunes')
    comprueba('día de furgón', texto_en_pantalla('^XYZ · Furgón$')); t = [x for x, _, _ in nodos()]; comprueba('sin conducción', 'Conducir' not in t and 'Trabajo y furgón' in t, t)
    toca('Cambiar'); foto('11a-lista'); toca('Un camión, sin apuntar cuál'); comprueba('cambia a camión', texto_en_pantalla('^Camión$')); comprueba('vuelve conducción', texto_en_pantalla('^Conducir$')); subir(); foto('11b-camion')
    toca('Cambiar'); toca('XYZ', False); comprueba('y vuelve a furgón', texto_en_pantalla('^XYZ · Furgón$')); comprueba('jornada con sus letras', semana('^XYZ$', '11c-lista'))
    sh(f'am force-stop {P}; am start -W -n {P}/.MainActivity'); time.sleep(5); comprueba('no pregunta dos veces', not busca('¿Qué llevas hoy?'))
    fecha('011315002027'); jornada(9, camion='1234 BCD'); comprueba('la tarjeta ya lo sabe', not busca('¿Qué llevas hoy?') and texto_en_pantalla('^BCD 1234 · Camión$')); comprueba('salta los libres', texto_en_pantalla('^jueves y viernes$')); comprueba('semanal completo', texto_en_pantalla('63:00 de descanso|62:59 de descanso')); subir(); foto('12-miercoles')
    comprueba('matrícula', semana('^BCD$', '12b-matricula'))
    fecha('011615002027'); jornada(9, noche=True); comprueba('sale el de siempre al preguntar', busca('¿Qué llevas hoy?')); foto('12c-siempre'); toca('JKL', False); comprueba('sale la noche anterior', texto_en_pantalla('^sáb 23:30$')); subir(); foto('13a-noche'); sh('input keyevent KEYCODE_HOME'); time.sleep(3); foto('13b-widget-noche')
    comprueba('widget, esta noche', any(x.startswith('Esta noche: Faro Completo') for x, _, _ in nodos()))
    fecha('011715002027'); jornada(9); comprueba('pregunta otro día', busca('¿Qué llevas hoy?')); sh('input keyevent KEYCODE_BACK'); time.sleep(1); comprueba('sin cuadrante', texto_en_pantalla('^Falta el cuadrante de esa semana')); subir(); foto('13-previsto')
    fecha('011412002027'); sh(f'am start -W -n {P}/.MainActivity'); time.sleep(3); sh('input keyevent KEYCODE_HOME'); time.sleep(3); foto('14-widget-libre'); comprueba('widget en día libre', any(x.startswith('Vuelves el sábado') for x, _, _ in nodos()))
    titulos = lambda: re.findall(r'android.title=String \((.*?)\)', sh('dumpsys notification --noredact')); textos = lambda: re.findall(r'android.text=String \((.*?)\)', sh('dumpsys notification --noredact'))
    print('Mis vehiculos')
    sh(f'am start -W -n {P}/.MainActivity'); time.sleep(3); pestana('Más'); toca('Mis vehículos'); comprueba('la lista', texto_en_pantalla('^BCD 1234$|^XYZ$')); foto('15-vehiculos')
    toca('XYZ'); foto('15b-ficha'); toca('XYZ', False); sh('input keyevent KEYCODE_MOVE_END'); [sh('input keyevent KEYCODE_DEL') for _ in range(3)]; [(sh(f'input text {x}'), time.sleep(.6)) for x in 'xyw']
    sh('input keyevent KEYCODE_BACK'); time.sleep(1); toca('Camión'); toca('2ª Faro y Hotel Ribera'); foto('15c-cambiado'); toca('Guardar'); comprueba('matrícula cambiada', texto_en_pantalla('^XYW$') and texto_en_pantalla('^El de siempre en 2ª Faro y Hotel Ribera$')); foto('15d-lista')
    toca('Añadir vehículo'); toca('Las letras o entera', False); [(sh(f'input text {x}'), time.sleep(.6)) for x in 'fgh']; sh('input keyevent KEYCODE_BACK'); time.sleep(1); toca('Furgón'); toca('Guardar'); comprueba('añadido', texto_en_pantalla('^FGH$'))
    subir(); toca('XYW'); toca('Quitar de la lista'); toca('Quitar', False); comprueba('quitado', not texto_en_pantalla('^XYW$')); sh('input keyevent KEYCODE_BACK')
    comprueba('sin número en el icono', 'mShowBadge=false' in ''.join(l for l in sh('dumpsys notification').splitlines() if "mId='actual2'" in l and P not in l or "mId='actual2'" in l))
    print('Vehiculo por Bluetooth')
    coche = lambda n, x='--ei hace 90': (sh(f"am broadcast -n {P}/'.Coche$Prueba' --es nombre '{n}' {x}"), time.sleep(3))
    sh(f'pm grant {P} android.permission.BLUETOOTH_CONNECT'); fecha('010707002027'); jornada(0, abierta=False); pestana('Más'); toca('Mis vehículos'); toca('Reconocer por Bluetooth'); time.sleep(1); foto('19-palabra')
    [(sh(f'input text {x}'), time.sleep(.6)) for x in 'lago']; toca('Guardar', False); time.sleep(1); foto('19b-bluetooth')
    print(coche('Radio Manos Libres')); comprueba('uno de fábrica no', not any('Bluetooth' in x for x in textos()), textos())
    print(coche('LAGO 7654 WXZ', '')); comprueba('recién enganchado, espera', not any('WXZ' in x for x in titulos()), titulos()); print(coche('LAGO 7654 WXZ', '--ez fuera true'))
    print(coche('LAGO 8765 WXY')); comprueba('lo apunta', any(x.startswith('Hoy llevas') for x in titulos()), titulos()); sh('cmd statusbar expand-notifications'); time.sleep(2); foto('19c-aviso'); sh('cmd statusbar collapse'); time.sleep(1)
    print('Dos vehiculos el mismo dia')
    jornada(4); print(coche('LAGO 7654 WXZ')); comprueba('pregunta si ha cambiado', any(x.startswith('¿Has cambiado a WXZ') for x in titulos()), titulos()); sh('input keyevent KEYCODE_HOME; cmd statusbar expand-notifications'); time.sleep(2); foto('19d-pregunta'); sh('cmd statusbar collapse'); time.sleep(1)
    sh(f'am start -W -n {P}/.MainActivity'); time.sleep(3); foto('19e-en-hoy'); toca('Sí, he cambiado', False); time.sleep(1); comprueba('el de ahora', texto_en_pantalla('^WXZ 7654 · Camión$') and texto_en_pantalla('^Hoy llevas, desde las 06:5')); comprueba('y el de antes, con sus horas', texto_en_pantalla('^Antes, 03:00 a 06:5') and texto_en_pantalla('^WXY 8765 · Camión$')); foto('19f-los-dos')
    comprueba('los dos en la jornada', semana('^WXY  03:00 a 06:5', '19g-jornada')); pestana('Turnos'); toca('Semanas', False); foto('19h-turnos'); comprueba('los dos en Turnos', any('WXY y WXZ' in d for _, d, _ in nodos()), [d for _, d, _ in nodos()])
    toca('7', False); time.sleep(1); foto('19i-dia'); comprueba('los dos en el día', busca('Vehículo 2')); toca('+ Añadir otro vehículo', False); toca('JKL', False); foto('19j-hora'); toca('Guardar', False); time.sleep(1); foto('19k-tres'); comprueba('y uno más', busca('Vehículo 3')); toca('Vehículo 3', False); toca('Quitarlo', False); comprueba('se quita', not busca('Vehículo 3')); toca('Guardar', False)
    pestana('Más'); toca('Mis vehículos'); toca('Si cambias de vehículo: preguntarme  ›'); foto('19l-opcion'); toca('Cambiar y avisar, con botón para deshacer', False); time.sleep(1); print(coche('LAGO 1111 BCF')); comprueba('cambia y avisa', any(x.startswith('Ahora llevas BCF') for x in titulos()), titulos())
    sh(f"am broadcast -n {P}/'.Coche$Respuesta' -a deshacer"); time.sleep(3); sh(f'am force-stop {P}; am start -W -n {P}/.MainActivity'); time.sleep(4); comprueba('se deshace', texto_en_pantalla('^WXZ 7654 · Camión$') and not texto_en_pantalla('BCF'))
    fecha('011412002027'); jornada(0, abierta=False)
    print('Cambio de esfera')
    sh(f'am start -W -n {P}/.MainActivity'); time.sleep(3); pestana('Más'); toca('Cambiar de esfera sola'); toca('Avisar según el cuadrante', False); sale('avisa del día libre', 'Día libre', titulos); foto('18-esfera'); comprueba('interruptor', any(d == 'Avisar según el cuadrante, activado' for _, d, _ in nodos())); toca('Listo', False); time.sleep(8); comprueba('y se borra solo', 'Día libre' not in titulos(), titulos())
    fecha('011600302027'); sh(f'am start -n {P}/.MainActivity'); sale('avisa de que toca trabajar', 'Toca trabajar', titulos); time.sleep(11)
    fecha('011412002027'); sh(f'am start -n {P}/.MainActivity'); sale('y vuelve', 'Día libre', titulos)
    print('Volcar turnos de otra app')
    open('/tmp/t.txt', 'w').write('Descansos turnos 1\nvehiculo|5678 MNP|furgon\ndia|2026-12-14|3|0|Lago|5678 MNP|60|\ndia|2026-12-15|3|1|||0|\ndia|2027-01-16|3|1|||0|\n')
    adb('push', '/tmp/t.txt', '/sdcard/Download/turnos-lago.txt'); sh('content call --method scan_volume --uri content://media --arg external_primary'); time.sleep(3)
    pestana('Turnos'); toca('Volcar un archivo de turnos'); time.sleep(3); foto('17-archivos')
    if not busca('turnos-lago.txt'):
        for x, y1, x2, y2 in [b for _, d, b in nodos() if d == 'Show roots']: sh(f'input tap {(x + x2) // 2} {(y1 + y2) // 2}'); time.sleep(2)
        toca('Downloads', False); time.sleep(2)
    toca('turnos-lago.txt', False); time.sleep(2); foto('17b-volcar'); comprueba('dice lo que hay', any('3 días, 1 con matrícula y 1 h extra' in x for x, _, _ in nodos())); toca('Volcar', False); time.sleep(2)
    subir(); toca('‹', False); comprueba('mes de antes', texto_en_pantalla('^Diciembre 2026$') and texto_en_pantalla('^MNP$') and texto_en_pantalla('^1 h$')); foto('17c-volcado')
    subir(); toca('›', False); comprueba('lo que viene no cambia', any(d.startswith('sábado 16 de enero') and 'Libre' not in d for _, d, _ in nodos()), [d for _, d, _ in nodos()])
    print('Empezar sin abrir la app')
    fecha('011207002027'); jornada(0, abierta=False); foto('16-descansando'); comprueba('descansando, sin el vehículo', busca('Descanso') and not texto_en_pantalla('^Hoy llevas$|^Hoy, como siempre$|^¿Qué llevas hoy\\?$')); sh('input keyevent KEYCODE_HOME'); time.sleep(2)
    aviso = lambda: '¿Qué llevas hoy?' in sh(f'dumpsys notification --noredact | grep "android.title"')
    comprueba('descansando no pregunta', not aviso()); sh(f'am broadcast -n {P}/.Alerts -a {P}.CAMBIAR --ei a 1'); time.sleep(3); comprueba('aviso para elegir', aviso())
    sh(f'am start -W -n {P}/.MainActivity'); time.sleep(4); toca('JKL', False); comprueba('elegido', texto_en_pantalla('^JKL · Camión$')); comprueba('se quita el aviso', not aviso())


def mete(x):
    sh(f'am force-stop {P}'); time.sleep(1); open('/tmp/e.xml', 'w').write('<?xml version="1.0" encoding="utf-8"?><map>' + x + '</map>'); adb('push', '/tmp/e.xml', '/data/local/tmp/e.xml')
    sh(f'chmod 644 /data/local/tmp/e.xml; run-as {P} cp /data/local/tmp/e.xml shared_prefs/estado.xml; am start -W -n {P}/.MainActivity'); time.sleep(5)


N = ['Lago', '2ª Molino y Hosp. Montaña', '1ª Molino y Faro', 'Rio-Montealto Mar']; Q = [1, 2, 1, -1, -1, 1, 0, 3, 3, 3, 3, 2, -1, -1, 2, -1, -1, 1, 2, 1, -1]
D = [__import__('datetime').date(2027, 1, 11) + __import__('datetime').timedelta(k) for k in range(21)]
dias = ''.join(f"{d}|1|{int(q < 0)}|-1|{N[q] if q >= 0 else ''}|-1&#10;" for d, q in zip(D, Q)); horas = ''.join(f"{h}|-1|{n}|{'nf' if n == 'Lago' else ''}|5678 MNP&#10;" for n, h in zip(N, (1410, 570, 480, 540)))
CUADRANTE = (f'<string name="turnos">{dias}</string><string name="servicios">{horas}</string><string name="nombre">ANA</string>')


def abre_descarga(n, captura='35-abrir'):
    """Desde los archivos del móvil, que es como lo abre WhatsApp: con permiso solo para ese."""
    sh('input keyevent KEYCODE_HOME; am force-stop com.google.android.documentsui; am force-stop com.android.documentsui; am start -W -a android.intent.action.VIEW_DOWNLOADS'); time.sleep(5); foto(captura); toca(n, False); time.sleep(3); foto(captura + 'b')
    if busca('Descansos'): toca('Descansos', False)
    if busca('Just once'): toca('Just once', False)
    time.sleep(4)


def familia():
    """Los turnos que se mandan a la familia: se preparan en un móvil y se abren como si llegaran por WhatsApp en otro que solo es para verlos."""
    print('Mandar los turnos a la familia')
    barra = lambda: any(d == 'Ir a Más' for _, d, _ in nodos())
    adb('root'); time.sleep(4); sh('settings put global auto_time 0; settings put global time_12_24 24; settings put system time_12_24 24'); fecha('011110002027')
    mete(CUADRANTE)
    pestana('Turnos'); toca('Hoja para casa'); foto('30-hoja'); toca('Aún no tiene la app: mandarle el enlace', False); time.sleep(3); foto('30b-enlace'); sh('input keyevent KEYCODE_BACK'); time.sleep(2)
    subir(); toca('Hoja para casa'); toca('Enviar a su Descansos', False); time.sleep(4); foto('31-enviar'); sh('input keyevent KEYCODE_BACK'); time.sleep(2)
    x = sh(f'run-as {P} sh -c "cat cache/hoja/*.txt"'); comprueba('el archivo', x.startswith('Descansos familia 1') and x.count('dia|') == 21 and 'MNP' not in x, x[:300])
    subir(); comprueba('recién enviado no avisa', not texto_en_pantalla('^Tus turnos han cambiado', 2))
    subir(); b = [b for _, d, b in nodos() if d.startswith('jueves 14 de enero')][0]; sh(f'input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}'); time.sleep(2); toca('Cambiar el servicio o la hora', False); toca('Poner el servicio' if busca('Poner el servicio') else 'Cambiar el servicio', False); foto('32-servicios'); toca('Lago', False); time.sleep(1)
    subir(); comprueba('al cambiar un turno, lo recuerda', texto_en_pantalla('^Tus turnos han cambiado', 2)); subir(); foto('32b-recuerda')
    open('/tmp/f.txt', 'w').write(x.replace('\r', '')); adb('push', '/tmp/f.txt', '/sdcard/Download/turnos-ana.txt'); open('/tmp/g.txt', 'w').write('una lista cualquiera'); adb('push', '/tmp/g.txt', '/sdcard/Download/otra-cosa.txt')
    sh('content call --method scan_volume --uri content://media --arg external_primary'); time.sleep(3)
    abre = abre_descarga
    abre('turnos-ana.txt'); comprueba('en el móvil de quien lo manda solo se enseña', texto_en_pantalla('^Así lo verá quien lo reciba', 1)); subir(); foto('33-muestra'); toca('Volver'); time.sleep(1)
    sh(f'am force-stop {P}; am start -W -n {P}/.MainActivity'); time.sleep(4); comprueba('y no cambia nada', barra())

    print('En el móvil de la familia')
    mete(''); foto('34-empezar'); toca('Solo quiero ver los turnos de otra persona'); time.sleep(2); foto('34b-vacio'); comprueba('dice cómo se hace', texto_en_pantalla('^Aún no tienes ninguno', 1))
    abre('turnos-ana.txt', '35c-abrir')
    time.sleep(3); sh(f'am start -W -n {P}/.MainActivity'); time.sleep(3); subir(); foto('36-turnos'); comprueba('se abre solo para ver', texto_en_pantalla('^Turnos de Ana$', 1) and not barra())
    comprueba('hoy', busca('2ª Molino y Hosp. Montaña') and busca('09:30')); comprueba('mes entero', texto_en_pantalla('^Enero 2027$')); comprueba('la noche de antes', any('sáb 23:30' in x for x, _, _ in nodos()) or texto_en_pantalla('^sáb 23:30$')); foto('36b-turnos')
    b = [b for _, d, b in nodos() if d.startswith('domingo 17 de enero')][0]; sh(f'input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}'); time.sleep(2); foto('36c-dia'); comprueba('un día', any('por la noche, a las 23:30' in x for x, _, _ in nodos())); toca('Vale', False)
    toca('Poner el widget en la pantalla de inicio'); time.sleep(2); toca('Add to home screen', False); time.sleep(2); sh('input keyevent KEYCODE_HOME'); time.sleep(4); foto('37-widget'); comprueba('widget de la familia', busca('2ª Molino y Hosp. Montaña'))
    toca('Hoy, lunes', False); time.sleep(4); comprueba('el widget abre los turnos', busca('Turnos de Ana'))
    open('/tmp/f.txt', 'w').write(x.replace('\r', '').replace('dia|2027-01-11|0|-1|2ª Molino y Hosp. Montaña', 'dia|2027-01-11|1|-1|')); adb('push', '/tmp/f.txt', '/sdcard/Download/turnos-ana.txt'); abre('turnos-ana.txt'); subir(); foto('38-cambiado'); comprueba('se pone al día', busca('Libre'))
    abre('otra-cosa.txt'); foto('38b-otro'); comprueba('otro archivo, con otra app', busca('Chrome') or busca('HTML Viewer'), [x for x, _, _ in nodos()]); sh('input keyevent KEYCODE_BACK'); time.sleep(2); sh(f'am start -W -n {P}/.MainActivity'); time.sleep(3); subir(); comprueba('y no estropea nada', busca('Turnos de Ana'))
    sh(f'am broadcast -n {P}/.Alerts -a android.intent.action.MY_PACKAGE_REPLACED'); time.sleep(3); comprueba('sin avisos', 'pkg=' + P not in sh('dumpsys notification --noredact | grep NotificationRecord'))
    toca('Usar Descansos para mis jornadas'); foto('39-cambiar'); toca('Cambiar', False); time.sleep(4); comprueba('vuelve la app entera', busca('Empecemos'))


def pulsa_dentro(que):
    """Por su descripcion, bajando hasta que salga."""
    for i in range(36):
        l = nodos(); fin = tope(l)
        for _, d, b in l:
            if d == que and b[3] - b[1] > 40 and b[3] < min(fin, 2780): sh(f'input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}'); return
        sh('input swipe 700 2300 700 1200 600' if i < 22 else 'input swipe 700 1200 700 2300 600'); time.sleep(1.2)
    raise SystemExit('No encuentro ' + que)


def otros():
    """Vacaciones, baja y festivos, y la copia de seguridad."""
    print('Marcar dias')
    adb('root'); time.sleep(4); sh('settings put global auto_time 0; settings put global time_12_24 24; settings put system time_12_24 24'); fecha('011110002027'); mete(CUADRANTE)
    ahora = int(sh('date +%s')) * 1000; nueve = int(sh('date -d "2027-01-12 09:00" +%s')) * 1000
    mete(CUADRANTE + f'<string name="s">3:{ahora - 60 * 3600000};1:{ahora - 20 * 3600000};3:{ahora - 12 * 3600000};</string><long name="v" value="{ahora}" /><long name="salida" value="{nueve}" /><long name="salidaPuesta" value="{ahora}" />')
    comprueba('la hora puesta a mano pasa al turno', '2027-01-12|1|0|540|' in sh(f'run-as {P} cat shared_prefs/estado.xml')); toca('1ª Molino y Faro'); time.sleep(1); foto('39b-salida'); comprueba('dice que es solo ese día', busca('09:00, solo ese día'))
    toca('La hora de siempre', False); time.sleep(2); comprueba('y vuelve a la de siempre', '2027-01-12|1|0|-1|' in sh(f'run-as {P} cat shared_prefs/estado.xml')); mete(CUADRANTE)
    def hasta(n): toca('Hasta', False); time.sleep(1); foto('40b-fecha'); toca(n, False); toca('Guardar', False); time.sleep(1)
    cuantos = lambda t: sum(x == t for x, _, _ in nodos())
    pestana('Turnos'); toca('Marcar días'); foto('40-marcar'); hasta('15'); comprueba('cinco días', busca('5 días')); foto('40c-marcar'); toca('Guardar', False); time.sleep(2); subir()
    foto('41-mes'); comprueba('vacaciones en el mes', cuantos('Vacac.') == 5, cuantos('Vacac.')); toca('Vacaciones de 2027'); toca('Días que tienes', False); time.sleep(1); sh('input text 30'); time.sleep(1); foto('41b-dias'); toca('Guardar', False)
    comprueba('la cuenta', texto_en_pantalla('^5 de 30')); comprueba('lo que queda', texto_en_pantalla('^25 días$')); foto('41c-cuenta')
    toca('Marcar vacaciones, baja o festivos'); toca('Baja', False); hasta('12'); toca('Guardar', False); toca('Marcar vacaciones, baja o festivos'); toca('Festivo', False); toca('Guardar', False); time.sleep(1); subir(); foto('42-tres'); comprueba('los tres', (cuantos('Vacac.'), cuantos('Baja'), cuantos('Festivo')) == (3, 1, 1))
    toca('Semanas'); toca('Hoja para casa'); toca('Enviar foto', False); time.sleep(4)
    with open('capturas/42b-hoja.png', 'wb') as f: subprocess.run(['adb', 'exec-out', f'run-as {P} cat cache/hoja/Turnos.png'], stdout=f, timeout=40)
    sh('input keyevent KEYCODE_BACK'); time.sleep(2); toca('Poner el widget en la pantalla de inicio'); time.sleep(2); toca('Add to home screen', False); time.sleep(2); sh('input keyevent KEYCODE_HOME'); time.sleep(4); foto('43-widget'); comprueba('en el widget', busca('Vacac.') and busca('Festivo') and any(x.startswith('Vuelves el sábado') for x, _, _ in nodos()))

    print('Personalizar')
    guardado = lambda: sh(f'run-as {P} cat shared_prefs/estado.xml')
    sh(f'am force-stop {P}; am start -W -n {P}/.MainActivity'); time.sleep(4); pestana('Más'); toca('Personalizar'); toca('Como Samsung'); foto('43b-samsung'); comprueba('como Samsung', busca('Azul Samsung') and 'name="estiloFondo" value="1"' in guardado())
    toca('Morado', False) if busca('Morado') else [sh(f'input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}') for _, d, b in nodos() if d == 'Morado'][:1]; time.sleep(1); comprueba('color de la app', busca('Morado'))
    pulsa_dentro('Color de 1ª Molino y Faro'); time.sleep(1); [sh(f'input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}') for _, d, b in nodos() if d == 'Rosa'][:1]; time.sleep(1); comprueba('color de un turno', '1ª Molino y Faro|9' in guardado()); foto('43c-turno')
    subir(True); toca('Como siempre'); comprueba('todo como al principio', 'estilo' not in guardado()); sh('input keyevent BACK'); time.sleep(1)

    print('Copia de seguridad')
    sh(f'am force-stop {P}; am start -W -n {P}/.MainActivity'); time.sleep(4); pestana('Más'); toca('Copia de seguridad'); foto('44-copia'); toca('Guardar copia', False); time.sleep(2); foto('44b-guardada'); comprueba('guardada', busca('Copia guardada'))
    comprueba('en Documentos', re.search(r'Descansos copia 2027-01-11 v1\.\d+\.txt', sh('ls /sdcard/Documents/Descansos'))); toca('Listo', False); toca('Copia de seguridad'); comprueba('última copia', busca('lun 11 ene')); toca('Guardar copia', False); time.sleep(1); toca('Listo', False); comprueba('la del mismo día se cambia', sh('ls /sdcard/Documents/Descansos').count('.txt') == 1, sh('ls /sdcard/Documents/Descansos'))
    sh("cp /sdcard/Documents/Descansos/*2027-01-11*.txt /sdcard/Download/copia-ana.txt; content call --method scan_volume --uri content://media --arg external_primary"); time.sleep(3)
    mete(''); foto('45-empezar'); toca('Recuperar una copia de seguridad'); time.sleep(3)
    if not busca('copia-ana.txt'):
        for x, y1, x2, y2 in [b for _, d, b in nodos() if d == 'Show roots']: sh(f'input tap {(x + x2) // 2} {(y1 + y2) // 2}'); time.sleep(2)
        toca('Downloads', False); time.sleep(2)
    toca('copia-ana.txt', False); time.sleep(3); foto('45b-recuperar'); comprueba('dice la versión', any(re.search(r'hecha con la versión 1\.\d+', x) for x, _, _ in nodos())); comprueba('dice lo que lleva', any('21 de turnos' in x for x, _, _ in nodos()), [x for x, _, _ in nodos()]); toca('Recuperar', False); time.sleep(4)
    pestana('Turnos'); toca('Mes'); subir(); foto('45c-recuperada'); comprueba('vuelven los turnos', (cuantos('Vacac.'), cuantos('Baja'), cuantos('Festivo')) == (3, 1, 1)); comprueba('y las vacaciones', texto_en_pantalla('^3 de 30'))
    subir(); toca('Marcar vacaciones, baja o festivos'); toca('Quitar lo marcado', False); hasta('15'); toca('Guardar', False); time.sleep(1); subir(); foto('46-quitado'); comprueba('vuelve lo de antes', (cuantos('Vacac.'), cuantos('Baja'), cuantos('Festivo'), cuantos('2ª Moli.')) == (0, 0, 0, 5), cuantos('2ª Moli.'))
    abre_descarga('copia-ana.txt'); foto('47-abierta'); comprueba('también al tocar el archivo', busca('¿Recuperar esta copia?')); toca('Cancelar', False)
    sh(f'am force-stop {P}'); x = sh(f'run-as {P} cat shared_prefs/estado.xml'); hoy = int(sh('date +%s')) * 1000
    open('/tmp/e.xml', 'w').write(x.replace('<map>', f'<map><long name="copiaUltima" value="{hoy - 40 * 86400000}" />')); adb('push', '/tmp/e.xml', '/data/local/tmp/e.xml'); sh(f'chmod 644 /data/local/tmp/e.xml; run-as {P} cp /data/local/tmp/e.xml shared_prefs/estado.xml')
    sh(f'am broadcast -n {P}/.Alerts -a {P}.CAMBIAR --ei a 1'); time.sleep(3); comprueba('se hace sola si la última es vieja', 'Copia de seguridad hecha' in sh('dumpsys notification --noredact')); sh(f'am start -W -n {P}/.MainActivity --ez copiaFuera true'); time.sleep(4); foto('48b-abre'); comprueba('y ofrece mandarla fuera', busca('Mandarla fuera'))
    print('Ideas: compensacion, horas extra, resumen, widgets e icono')
    H = 3600000; ahora = int(sh('date +%s')) * 1000
    mete(CUADRANTE + f'<string name="s">1:{ahora - 90 * H};3:{ahora - 80 * H};1:{ahora - 50 * H};0:{ahora - 48 * H};1:{ahora - 45 * H};3:{ahora - 40 * H};1:{ahora - 20 * H};3:{ahora - 11 * H};</string><long name="v" value="{ahora}" />'
         '<string name="dias">2027-01-11||300|&#10;2027-01-12||60|&#10;2027-01-13||90|&#10;</string><string name="estiloOculto"></string>')
    pestana('Semana'); foto('44-compensa'); comprueba('lo que debe', texto_en_pantalla('^Debes 15:00 h')); comprueba('y si puede hacer otro', busca('¿Puedes hacer un reducido?'))
    pestana('Turnos'); toca('Mes'); baja_hasta = [sh('input swipe 700 2300 700 900 300') or time.sleep(1) for _ in range(2)]; foto('44b-mes'); comprueba('horas extra por turno', texto_en_pantalla('^6 h 30 min$') and texto_en_pantalla('^Total de enero')); comprueba('resumen del mes', texto_en_pantalla('^Resumen de enero'))
    for n in ('Próxima salida', 'Cuenta atrás'):
        pestana('Más'); toca('Personalizar'); toca('Poner el widget ' + n) if busca('Poner el widget ' + n) else pulsa_dentro('Poner el widget ' + n); time.sleep(2); toca('Add to home screen', False); time.sleep(2); sh('input keyevent BACK'); time.sleep(1)
    sh('input keyevent KEYCODE_HOME'); time.sleep(4); foto('44c-widgets'); comprueba('widgets pequeños', busca('Próxima salida') and 'Widget$Cuenta' in sh('dumpsys appwidget'))
    sh(f'am start -W -n {P}/.MainActivity'); time.sleep(3); pestana('Más'); toca('Personalizar'); pulsa_dentro('Icono Morado'); time.sleep(1); toca('Cambiar', False); time.sleep(3); foto('44d-icono')
    quien = lambda: sh(f'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER {P}')
    comprueba('icono cambiado', 'IconoMorado' in quien(), quien()); sh(f'am force-stop {P}; am start -W -n {P}/.IconoMorado'); time.sleep(4); comprueba('y abre', texto_en_pantalla('^Próxima salida'))
    pestana('Más'); toca('Personalizar'); pulsa_dentro('Icono Verde'); time.sleep(1); toca('Cambiar', False); time.sleep(3); comprueba('y vuelve el de siempre', 'MainActivity' in quien(), quien())
    print('Turno posible, nombre corto, cuadrante nuevo y pantalla al abrir')
    dia = __import__('datetime').date; un = __import__('datetime').timedelta(1); viejo = ''.join(f"{dia(2026, 12, 21) + un * k}|2|{int(k > 4)}|-1|{N[2] if k < 5 else ''}|-1&#10;" for k in range(7))
    mete(CUADRANTE.replace('<string name="turnos">', '<string name="turnos">' + viejo)); pestana('Turnos'); toca('Mes'); toca('›', False); time.sleep(1); foto('45-posible')
    # La semana despues del cuadrante, el 1 de febrero, es de la ruta 2: lo que hizo la ultima vez.
    toca('1', False); time.sleep(1); foto('45b-posible'); comprueba('turno posible', texto_en_pantalla('Posiblemente 1ª Molino y Faro')); sh('input keyevent BACK'); time.sleep(1)
    pestana('Más'); toca('Personalizar'); pulsa_dentro('Color de 1ª Molino y Faro'); toca('Nombre corto', False); time.sleep(1); sh('input keyevent KEYCODE_MOVE_END ' + 'KEYCODE_DEL ' * 10); sh('input text Faro1'); time.sleep(1); foto('45c-corto'); toca('Guardar', False); time.sleep(1)
    pestana('Turnos'); comprueba('nombre corto', busca('Faro1')); fecha('012812002027'); sh(f'am broadcast -n {P}/.Alerts -a {P}.REFRESCO'); time.sleep(4); comprueba('pide el cuadrante nuevo', '¿Tienes el cuadrante nuevo?' in sh('dumpsys notification --noredact'))
    # Un domingo que libra se abre por Turnos; un lunes que trabaja, por Hoy.
    abre = lambda: (sh(f'am force-stop {P}; am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n {P}/.MainActivity'), time.sleep(5), sh('dumpsys activity activities | grep -m1 topResumedActivity'))[2]
    fecha('011410002027'); a = abre(); comprueba('si libra, Turnos', 'CuadranteActivity' in a, a); fecha('011210002027'); a = abre(); comprueba('si trabaja, Hoy', 'CuadranteActivity' not in a and P in a, a); fecha('011110002027'); mete(CUADRANTE)
    print('Festivos')
    pestana('Turnos'); toca('Mes'); toca('›', False); toca('‹', False); subir(); foto('46-festivos'); comprueba('Reyes en rojo y sin cambiar el turno', any(', Reyes: ' in d and 'Festivo' not in d for _, d, _ in nodos()), [d for _, d, _ in nodos()])
    toca('6', False); time.sleep(1); foto('46b-dia'); comprueba('lo dice al tocarlo', busca('Festivo: Reyes')); sh('input keyevent BACK'); time.sleep(1); toca('Poner los dos de tu ayuntamiento'); sh('input text ferr'); time.sleep(2); foto('46c-ayto')
    pulsa_dentro('Ferrol'); time.sleep(2); subir(); foto('46d-local'); comprueba('el local', texto_en_pantalla('^Festivos: 1 Año Nuevo · 6 Reyes · 7 local$')); mete(CUADRANTE)
    print('Cabina, noche, resumen, vacaciones y colores')
    ev = lambda *p: (lambda t: ''.join(f'{a}:{t - m * 60000};' for a, m in p))(int(sh('date +%s')) * 1000)
    fecha('011123002027'); mete(CUADRANTE + f'<string name="s">{ev((1, 5000), (3, 4700), (1, 130), (0, 114))}</string><long name="v" value="9" />')
    comprueba('modo cabina', any(d == 'Cerrar el modo cabina' for _, d, _ in nodos())); foto('50-cabina-noche'); sh('settings put system accelerometer_rotation 0; settings put system user_rotation 1'); time.sleep(4); foto('50b-tumbado'); sh('settings put system user_rotation 0'); time.sleep(4)
    pulsa_dentro('Cerrar el modo cabina'); comprueba('se cierra', texto_en_pantalla('^Próxima salida')); subir(); foto('50c-hoy-noche'); pestana('Turnos'); foto('50d-turnos-noche'); toca('12', False); foto('50e-dia-noche'); sh('input keyevent BACK')
    fecha('011212002027'); mete(CUADRANTE.replace('</string><string name="servicios">', '2027-02-10|1|1|-1|Vacaciones|-1&#10;</string><string name="servicios">') + f'<string name="s">{ev((1, 5000), (3, 4700), (1, 250), (0, 230), (3, 170), (1, 150), (0, 120), (1, 90), (3, 65))}</string><long name="v" value="9" />')
    comprueba('de día, sin cabina', not any(d == 'Cerrar el modo cabina' for _, d, _ in nodos())); sh(f'am broadcast -n {P}/.Alerts -a {P}.REFRESCO'); time.sleep(3); comprueba('avisa del resumen', 'Jornada de hoy: 3 h 5' in sh('dumpsys notification --noredact')); sh('cmd statusbar expand-notifications'); time.sleep(2); foto('51-aviso'); sh('cmd statusbar collapse')
    comprueba('vacaciones', texto_en_pantalla('^Vacaciones en 29 días$')); foto('51b-vacaciones')
    fin = int(re.search(r';3:(\d+);</string>', sh(f'run-as {P} cat shared_prefs/estado.xml')).group(1)); sh(f'am start -W -n {P}/.HoyActivity --el jornada {fin}'); time.sleep(3); foto('51c-resumen'); comprueba('resumen de la jornada', any(x.startswith('Jornada de hoy: 3 h 5') for x, _, _ in nodos()) and busca('Pausas')); toca('Apuntar  ›', False); time.sleep(2); foto('51d-extra'); comprueba('lleva a las horas extra', busca('Martes 12 de enero')); sh('input keyevent BACK')
    pestana('Más'); toca('Personalizar'); pulsa_dentro('Camión turquesa'); time.sleep(1); foto('52-personalizar'); pulsa_dentro('Furgón morado'); time.sleep(1); foto('52b-reloj'); x = sh(f'run-as {P} cat shared_prefs/estado.xml'); comprueba('colores guardados', 'estiloCamion' in x and 'estiloFurgon' in x)
    toca('Siempre', False); time.sleep(2); foto('52c-noche'); toca('Nunca', False); time.sleep(1); comprueba('noche nunca', re.search(r'estiloNoche" value="0"', sh(f'run-as {P} cat shared_prefs/estado.xml')))
    pestana('Turnos'); foto('52d-turnos'); mete(CUADRANTE)
    novedades()


def novedades():
    adb('root'); time.sleep(4); sh('settings put global auto_time 0'); fecha('011212002027'); mete(CUADRANTE)
    abre = lambda: (sh(f'am force-stop {P}; am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n {P}/.MainActivity'), time.sleep(5))
    print('Novedades'); V = [int(x) for x in open('mobile/src/main/res/raw/novedades.txt').read().split('\n') if x.isdigit()]
    vista = lambda: re.search(r'novedadesVista" value="(\d+)"', sh(f'run-as {P} cat shared_prefs/estado.xml')); abierta = lambda: busca('Novedades') and busca('Listo')
    abre(); time.sleep(3); comprueba('recién instalada no sale', vista() and not abierta()); comprueba('apunta la última', int(vista().group(1)) == V[0], V); pestana('Más'); toca('Novedades'); foto('53-todas'); comprueba('todas en Más', busca(f'Versión 1.{V[0]}') and busca(f'Versión 1.{V[1]}')); toca('Listo', False)
    print(adb('install', '-r', '-g', 'mobile/build/outputs/apk/debug/mobile-debug.apk', t=180)); mete(CUADRANTE)
    for d, donde in (('011410002027', 'Turnos'), ('011210002027', 'Hoy')):
        fecha(d); mete(CUADRANTE); abre(); time.sleep(3); foto('53b-' + donde); comprueba('al actualizar sale en ' + donde, abierta() and busca(f'Versión 1.{V[0]}') and not busca(f'Versión 1.{V[1]}')); toca('Listo', False); time.sleep(1)
        abre(); time.sleep(3); comprueba('y solo una vez', not abierta())
    mete(CUADRANTE + f'<int name="novedadesVista" value="{V[2]}" />'); time.sleep(4); foto('53c-dos'); comprueba('si se salta una, las dos', busca(f'Versión 1.{V[0]}') and busca(f'Versión 1.{V[1]}') and not busca(f'Versión 1.{V[2]}')); toca('Listo', False)
    fecha('011212002027'); t = int(sh('date +%s')) * 1000; mete(CUADRANTE + f'<int name="novedadesVista" value="{V[1]}" /><string name="s">1:{t - 7200000};0:{t - 3600000};</string><long name="v" value="9" />'); time.sleep(4); foto('53d-conduciendo'); comprueba('conduciendo no sale', not abierta() and f'novedadesVista" value="{V[1]}"' in sh(f'run-as {P} cat shared_prefs/estado.xml'))
    mete(CUADRANTE)

def pestanas():
    """La animacion entre pestanas, diez veces mas lenta para poder verla a medias. Al acabar no queda nada de la otra."""
    adb('root'); time.sleep(4); sh('settings put global auto_time 0'); fecha('011212002027'); print('Animación entre pestañas')
    def toque(t):
        b = next(b for _, d, b in nodos() if d == 'Ir a ' + t); return f'input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}'
    def delante(pantalla):
        for _ in range(40):
            if pantalla in sh('dumpsys window | grep mCurrentFocus'): break
            time.sleep(.2)
        time.sleep(.4)
    def quedan(): time.sleep(4); l = nodos(); return ['Hoy'] * any(x == 'Dispon.' for x, _, _ in l) + [x for x, _, b in l if x in ('Turnos', 'Semana', 'Más') and b[3] < 520]
    ahora = int(sh('date +%s')) * 1000; datos = CUADRANTE + f'<string name="s">3:{ahora - 60 * 3600000};1:{ahora - 20 * 3600000};3:{ahora - 12 * 3600000};</string><long name="v" value="{ahora}" />'
    sh('settings put global animator_duration_scale 10')
    for m, nombre in enumerate(('suave', 'deslizar', 'fundido', 'nada')):
        mete(datos + f'<int name="estiloPaso" value="{m}" />'); time.sleep(4); ir = {t: toque(t) for t in ('Hoy', 'Turnos', 'Semana', 'Más')}
        for de, a in (('Hoy', 'Semana'), ('Semana', 'Turnos'), ('Turnos', 'Más'), ('Más', 'Hoy')):
            sh(ir[a]); time.sleep(.5); [foto(f'54{m}-{de}-{a}{k}') for k in range(4 if 'Turnos' in (de, a) else 1)]; n = quedan(); comprueba(f'{nombre}: de {de} a {a} queda solo {a}', n == [a], n)
        for a in ('Semana', 'Más', 'Hoy', 'Más', 'Semana', 'Hoy', 'Semana', 'Más'): sh(ir[a]); time.sleep(.2)
        n = quedan(); comprueba(f'{nombre}: con prisa, también', n == ['Más'], n)
        for a in ('Turnos', 'Semana', 'Turnos', 'Hoy', 'Semana'): sh(ir[a]); delante('CuadranteActivity' if a == 'Turnos' else 'HoyActivity')  # a medias
        n = quedan(); comprueba(f'{nombre}: y pasando por Turnos', n == ['Semana'], n)
        sh(ir['Turnos']); time.sleep(4); sh('input keyevent KEYCODE_BACK'); time.sleep(.5); foto(f'54{m}-atras'); n = quedan(); comprueba(f'{nombre}: atrás desde Turnos', n == ['Semana'], n)
    sh('settings put global animator_duration_scale 0'); mete(CUADRANTE)
    pestana('Más'); toca('Personalizar'); toca('Deslizar'); foto('55-personalizar'); comprueba('se guarda', 'name="estiloPaso" value="1"' in sh(f'run-as {P} cat shared_prefs/estado.xml')); mete(CUADRANTE)
    # Con los efectos del movil encendidos, que los hay que arrastran la pantalla entera: la barra no se tiene que mover.
    for x in ('window_animation_scale', 'transition_animation_scale', 'animator_duration_scale'): sh(f'settings put global {x} 10')
    mete(datos); time.sleep(3); ir = {t: toque(t) for t in ('Hoy', 'Turnos', 'Semana', 'Más')}
    for a in ('Turnos', 'Semana', 'Turnos', 'Hoy'):
        sh(ir[a]); [foto(f'60-{a}{k}') for k in range(5)]; n = quedan(); comprueba(f'con los efectos del móvil, a {a}', n == [a], n)
    sh(ir['Turnos']); time.sleep(5); sh('input keyevent KEYCODE_BACK'); [foto(f'60-atras{k}') for k in range(5)]; n = quedan(); comprueba('con los efectos del móvil, atrás', n == ['Hoy'], n)
    for x in ('window_animation_scale', 'transition_animation_scale', 'animator_duration_scale'): sh(f'settings put global {x} 0')
    print('Barra de abajo')
    t = lambda acto, h=1: datos.split('<string name="s">')[0] + f'<string name="s">3:{ahora - 60 * 3600000};{acto}:{ahora - h * 3600000};</string><long name="v" value="{ahora}" />'
    for acto, h, nombre in ((3, 12, 'descanso'), (1, 1, 'trabajo'), (2, 1, 'dispon'), (0, 6, 'pasado')): mete(t(acto, h)); time.sleep(4); foto('56-' + nombre)
    for m, nombre in enumerate(('flotante', 'marca', 'iconos', 'antes')):
        mete(datos + f'<int name="estiloBarra" value="{m}" />'); time.sleep(4); pestana('Semana'); foto('57-' + nombre); y = [b[1] for x, _, b in nodos() if x == 'Semana']; h = max([int(v) for v in re.findall(r'type=statusBars[^\n]*?frame=\[\d+,\d+\]\[\d+,(\d+)\]', sh('dumpsys window'))] or [0]); comprueba(f'{nombre}: el título queda debajo de la hora', h and y and min(y) > h, (y, h)); pestana('Turnos'); time.sleep(2); pestana('Más'); time.sleep(1)
        for _ in range(4): sh('input swipe 700 2300 700 700 200')
        time.sleep(1); l = nodos(); u = [b for x, _, b in l if x == 'Borrar todo y empezar de cero']; foto('57b-' + nombre); comprueba(f'{nombre}: lo último no queda tapado', u and u[0][3] < tope(l), (u, tope(l)))
    mete(datos); pestana('Más'); toca('Personalizar'); pulsa_dentro('Barra morado'); time.sleep(1); foto('58-morado'); comprueba('color fijo', 'name="estiloBarraColor" value="7"' in sh(f'run-as {P} cat shared_prefs/estado.xml'))
    toca('Automático'); comprueba('y vuelve a Automático', 'name="estiloBarraColor" value="-1"' in sh(f'run-as {P} cat shared_prefs/estado.xml')); toca('De antes'); foto('58b-antes'); toca('Flotante'); time.sleep(1); foto('58c-flotante'); mete(CUADRANTE)


partes = [x for x in sys.argv if x in ('cuentas', 'avisos', 'turnos', 'familia', 'otros', 'novedades', 'pestanas')]
for nombre, f in (('cuentas', cuentas), ('avisos', avisos), ('turnos', turnos), ('familia', familia), ('otros', otros), ('novedades', novedades), ('pestanas', pestanas)):
    if not partes or nombre in partes: f()
c = adb('logcat', '-d', '-b', 'crash')
comprueba('sin cierres', P not in c, c[-1500:])
print(f'REPASO CORRECTO: {hechas} comprobaciones')
