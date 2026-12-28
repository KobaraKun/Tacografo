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
            try: return [(n.get('text') or '', n.get('content-desc') or '', [int(v) for v in re.findall(r'\d+', n.get('bounds'))])
                         for n in ET.fromstring(x[x.index('<?xml'):]).iter('node')]
            except ET.ParseError: pass
        time.sleep(1)
    raise SystemExit('No se puede leer la pantalla')


def foto(n):
    with open(f'capturas/{n}.png', 'wb') as f: subprocess.run(['adb', 'exec-out', 'screencap', '-p'], stdout=f, timeout=40)


def subir():
    for _ in range(4): sh('input swipe 700 900 700 2800 120')
    time.sleep(1)


def bajar(): sh('input swipe 700 2300 700 1200 400'); time.sleep(1)


def busca(t):
    for x, _, b in nodos():
        if x == t or (t.endswith('…') and x.startswith(t[:-1])):
            y = (b[1] + b[3]) // 2
            if 200 < y < 2950 and b[3] - b[1] > 20: return (b[0] + b[2]) // 2, y


def toca(t, desplaza=True):
    for i in range(9 if desplaza else 4):
        p = busca(t)
        if p:
            sh(f'input tap {p[0]} {p[1]}'); time.sleep(1.2); return
        bajar() if desplaza else time.sleep(1)
        if i == 4 and desplaza: subir()
    foto('fallo'); raise SystemExit(f'No encuentro "{t}"')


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


def texto_en_pantalla(t, vueltas=7):
    subir()
    for _ in range(vueltas):
        for x, _, _ in nodos():
            if re.search(t, x): return True
        bajar()
    return False


def suena(): return 'ServiceRecord' in sh(f'dumpsys activity services {P} | grep "Ring}}"')


def boton():
    for _, d, b in nodos():
        if d == 'Parar la alarma': return (b[0] + b[2]) // 2, (b[1] + b[3]) // 2


def desliza(px):
    x, y = boton(); sh(f'input swipe {x} {y} {x + px} {y - px // 4} 350'); time.sleep(1.5)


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
    subir()
    for x in b:
        toca(x, False); parar()


def actividad(a): subir(); toca(a); parar()


def ajustes(seg, cada, veces):
    sh(f'am force-stop {P}')
    x = f'<?xml version="1.0" encoding="utf-8"?><map><int name="segundos" value="{seg}"/><int name="cada" value="{cada}"/><int name="veces" value="{veces}"/></map>'
    open('/tmp/a.xml', 'w').write(x); adb('push', '/tmp/a.xml', '/data/local/tmp/a.xml')
    sh(f'chmod 644 /data/local/tmp/a.xml; run-as {P} mkdir -p shared_prefs; run-as {P} cp /data/local/tmp/a.xml shared_prefs/alarma.xml')
    sh(f'am start -W -n {P}/.MainActivity'); time.sleep(4)


def vaciar(): toca('Borrar todo y empezar de cero'); toca('Borrar', False); subir()


adb('uninstall', P)
print(adb('install', '-r', '-g', 'mobile/build/outputs/apk/debug/mobile-debug.apk', t=180))
sh('settings put global hide_error_dialogs 1; wm size 1440x3120; wm density 560; svc power stayon true; media volume --stream 4 --set 5')
adb('logcat', '-b', 'crash', '-c')
ajustes(60, 0, 1)  # larga, para que siempre la pare el guion y no se acabe sola


def cuentas():
    global d
    print('Modo prueba')
    toca('Modo prueba'); toca('Entrar', False)
    comprueba('tira del modo prueba', texto_en_pantalla('MODO PRUEBA', 1))

    print('Pasarse de las 4:30')
    actividad('Conducción'); salta('+4 h')
    d = anillo(); comprueba('faltan 30 min', re.search(r'Pausa de 45 min: 0:(29|30)$', d), d)
    salta('+15 min', '+15 min'); d = anillo(); comprueba('limite pasado', re.search(r'45 min: -0:0', d), d)
    salta('+15 min'); comprueba('sale la infraccion', texto_en_pantalla('^1  ›$')); foto('1-limite')
    actividad('Descanso'); salta('+15 min', '+15 min', '+15 min'); d = anillo(); comprueba('pausa de 45', d.startswith('Pausa hecha'), d)
    actividad('Conducción'); d = anillo(); comprueba('tras 4:45 manda el limite de 9 h', re.search(r'Límite de 9 h de conducción: 4:1[345]$', d), d)

    print('Pausa partida')
    vaciar(); actividad('Conducción'); salta('+1 h'); actividad('Descanso'); salta('+15 min')
    actividad('Conducción'); salta('+1 h'); d = anillo(); comprueba('pide 30 min', re.search(r'Pausa de 30 min: 2:(28|29|30)$', d), d)
    actividad('Descanso'); salta('+15 min', '+15 min'); d = anillo(); comprueba('pausa 15 + 30', d.startswith('Pausa hecha'), d)

    print('En equipo')
    actividad('Conducción'); toca('En equipo'); toca('Toda la jornada', False)
    comprueba('30 h en equipo', texto_en_pantalla('Descanso dentro de 30 h')); foto('2-equipo')

    print('Semanal reducido y compensacion')
    vaciar(); actividad('Conducción'); salta('+1 h'); actividad('Descanso'); salta(*['+4 h'] * 7, '+1 h', '+1 h')
    comprueba('avisa de lo que deberas', texto_en_pantalla('Si sales ahora es reducido: deberás (15:00|14:59)'))
    actividad('Otros trabajos'); comprueba('pide 60 h', texto_en_pantalla('^60:00 h$')); comprueba('debe 15 h', texto_en_pantalla('15:00 h que debes'))
    comprueba('jornada en la lista', texto_en_pantalla('^Jornada de hoy$')); comprueba('semanal en la lista', texto_en_pantalla('^Descanso semanal reducido$')); foto('3b-jornadas')
    comprueba('toca normal', texto_en_pantalla('Tiene que ser normal')); foto('3-semanal')
    actividad('Descanso'); salta(*['+4 h'] * 15); d = anillo(); comprueba('semanal completo', 'semanal completo' in d, d)
    comprueba('nada pendiente', texto_en_pantalla('no debes nada'))
    actividad('Otros trabajos'); comprueba('vuelve a 45 h', texto_en_pantalla('^45:00 h$')); comprueba('puede ser reducido', texto_en_pantalla('O reducido desde 24 h'))
    subir(); toca('Salir'); comprueba('datos reales intactos', texto_en_pantalla('^Empecemos$', 1))


def avisos():
    print('Revision con el movil bloqueado')
    ajustes(0, 1, 3)
    toca('Revisar que los avisos funcionan'); toca('Probar con el móvil bloqueado')
    sh('input keyevent SLEEP'); time.sleep(26)
    comprueba('suena bloqueado', suena()); foto('4-bloqueado')
    comprueba('pantalla completa', boton())
    desliza(150); comprueba('deslizar poco no la para', suena()); foto('4b-tras-poco'); desliza(430); comprueba('deslizar la para', not suena())
    sh('input keyevent WAKEUP; wm dismiss-keyguard'); time.sleep(1)
    sh('cmd statusbar collapse'); time.sleep(2)
    if not busca('Llegó a su hora'): sh(f'am start -W -n {P}/.MainActivity'); time.sleep(2); toca('Revisar que los avisos funcionan')
    comprueba('resultado puntual', texto_en_pantalla('Puntual|Con [2-5] s')); comprueba('resultado sonido', texto_en_pantalla('La app lo ha puesto a sonar'))
    comprueba('resultado pantalla', texto_en_pantalla('Ha salido')); foto('5-revision')
    sh('input keyevent BACK'); time.sleep(1)

    print('Posponer y parar')
    actividad('Conducción'); time.sleep(1)
    toca('Ajustes de la alarma'); toca('Probar', False); time.sleep(8); foto('6-sonando')
    comprueba('hasta que la pare', suena()); toca('Posponer 1 min', False); time.sleep(1)
    if suena(): sh('cmd statusbar expand-notifications'); time.sleep(2); foto('posponer'); falla('posponer', 'sigue sonando')
    comprueba('pospuesta', 'REPETIR' in sh('dumpsys alarm')); time.sleep(62)
    comprueba('vuelve a sonar', suena()); comprueba('parada', parar()); time.sleep(1)
    comprueba('no se repite', 'tag=*walarm*:es.tacografo.descansos.REPETIR' not in sh('dumpsys alarm | grep -B1 -A3 "Alarm{.*es.tacografo"'))

    print('Botones de la notificacion y cambio de actividad')
    actividad('Descanso'); comprueba('icono de cuenta atras', 'id=1 ' in sh(f'dumpsys notification --noredact | grep "pkg={P}"'))
    vaciar(); comprueba('borrado', texto_en_pantalla('^Empecemos$', 1))


# datos inventados
H = 3600; M = 60; ahora = int(time.time()) // 60 * 60
def ev(fin, *p):
    t = fin - sum(m for _, m in p) * M; o = []
    for ty, m in p: o.append(f'{ty}:{t * 1000};'); t += m * M
    return ''.join(o)
s = ev(ahora, (3, 2800), (1, 10), (0, 200), (3, 50), (0, 150), (1, 25), (3, 660), (1, 12), (0, 240), (3, 45), (0, 130), (1, 8), (3, 1980), (1, 5), (0, 90), (3, 47), (0, 35), (1, 11), (0, 120), (3, 20), (0, 9), (3, 95))
open('/tmp/e.xml', 'w').write(f'<?xml version="1.0" encoding="utf-8"?><map><string name="s">{s}</string><long name="v" value="{int(time.time()*1000)}"/></map>')
adb('push', '/tmp/e.xml', '/data/local/tmp/e.xml'); sh(f'am force-stop {P}; chmod 644 /data/local/tmp/e.xml; run-as {P} mkdir -p shared_prefs; run-as {P} cp /data/local/tmp/e.xml shared_prefs/estado.xml; am start -W -n {P}/.MainActivity'); time.sleep(4)
print(texto_en_pantalla('^Actividades$')); bajar(); foto('j-1'); bajar(); foto('j-2')
toca('Jornada del …'); time.sleep(1); foto('j-3'); bajar(); foto('j-4')
print('cierres', P in adb('logcat', '-d', '-b', 'crash')); raise SystemExit
if 'avisos' not in sys.argv: cuentas()
if 'cuentas' not in sys.argv: avisos()
c = adb('logcat', '-d', '-b', 'crash')
comprueba('sin cierres', P not in c, c[-1500:])
print(f'REPASO CORRECTO: {hechas} comprobaciones')
