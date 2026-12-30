"""Genera las esferas (Watch Face Format 2). Medidas sobre un ancho de 454, como los diseños. Uso: python3 esferas/genera.py"""
import math, os, shutil
from xml.sax.saxutils import escape
AQUI = os.path.dirname(os.path.abspath(__file__)); K = 450 / 454
O, W, B, R, ROJO, DIM = '#FF7A59', '#F2C14E', '#6FB1FF', '#4CD08A', '#FF4D4D', '#B4BCC6'
APP = 'es.tacografo.descansos/es.tacografo.descansos.'
C0, C1 = '[CONFIGURATION.color.0]', '[CONFIGURATION.color.1]'
V, MAX, MIN = '[COMPLICATION.RANGED_VALUE_VALUE]', '[COMPLICATION.RANGED_VALUE_MAX]', '[COMPLICATION.RANGED_VALUE_MIN]'
PARTE = f'clamp(({V} - {MIN}) / ({MAX} - {MIN}), 0.002, 0.9999)'
n = lambda v: f'{v * K:.1f}'
e = lambda v: str(round(v * K))
q = lambda s: escape(s, {'"': '&quot;'})
textos = {}
def res(clave, texto): textos[clave] = texto; return clave

# ---- Piezas
def amb(v): return f'<Variant mode="AMBIENT" target="alpha" value="{v}"/>'
def dibuja(cuerpo, extra='', x=0, y=0, w=454, h=454, attr=''):
    return f'<PartDraw x="{e(x)}" y="{e(y)}" width="{e(w)}" height="{e(h)}" {attr}>{extra}{cuerpo}</PartDraw>'
def arco(r, a, b, color, g, cx=227, cy=227, fin=None, cap='ROUND', ini=None):
    t = (f'<Transform target="endAngle" value="{q(fin)}"/>' if fin else '') + (f'<Transform target="startAngle" value="{q(ini)}"/>' if ini else '')
    return f'<Arc centerX="{n(cx)}" centerY="{n(cy)}" width="{n(2 * r)}" height="{n(2 * r)}" startAngle="{a}" endAngle="{b}"><Stroke color="{color}" thickness="{n(g)}" cap="{cap}"/>{t}</Arc>'
def linea(x1, y1, x2, y2, color, g): return f'<Line startX="{n(x1)}" startY="{n(y1)}" endX="{n(x2)}" endY="{n(y2)}"><Stroke color="{color}" thickness="{n(g)}" cap="ROUND"/></Line>'
def bola(x, y, r, color): return f'<Ellipse x="{n(x - r)}" y="{n(y - r)}" width="{n(2 * r)}" height="{n(2 * r)}"><Fill color="{color}"/></Ellipse>'
def caja(x, y, w, h, r, color, ancho=None):
    t = f'<Transform target="width" value="{q(ancho)}"/>' if ancho else ''
    return f'<RoundRectangle x="{n(x)}" y="{n(y)}" width="{n(w)}" height="{n(h)}" cornerRadiusX="{n(r)}" cornerRadiusY="{n(r)}"><Fill color="{color}"/>{t}</RoundRectangle>'
def punto(a, r): return 227 + r * math.sin(math.radians(a)), 227 - r * math.cos(math.radians(a))
def raya(a, r1, r2, color, g): return linea(*punto(a, r1), *punto(a, r2), color, g)
def texto(x, base, talla, que, color='#FFFFFF', letra='media', w=300, ali='CENTER', extra='', mayus=False, borde=None):
    """base: linea de base; las letras van ajustadas para que el centro de la linea sea el de las cifras."""
    izq = x - w / 2 if ali == 'CENTER' else x if ali == 'START' else x - w
    alto = talla * 1.3; arriba = base - talla * .3555 - alto / 2
    exprs = que if isinstance(que, tuple) else None
    dentro = f'<Template>{q(exprs[0])}' + ''.join(f'<Parameter expression="{q(p)}"/>' for p in exprs[1:]) + '</Template>' if exprs else q(que)
    if mayus: dentro = f'<Upper>{dentro}</Upper>'
    if borde: dentro = f'<Outline color="{borde}" width="3.0">{dentro}</Outline>'
    return (f'<PartText x="{e(izq)}" y="{e(arriba)}" width="{e(w)}" height="{e(alto)}">{extra}<Text align="{ali}" ellipsis="FALSE" maxLines="1">'
            f'<Font family="{letra}" size="{e(talla)}" color="{color}">{dentro}</Font></Text></PartText>')
TEXTO, TITULO = ('%s', '[COMPLICATION.TEXT]'), ('%s', '[COMPLICATION.TITLE]')
FECHA = ('%s %s %s', '[DAY_OF_WEEK_S]', '[DAY]', '[MONTH_S]'); FECHA2 = ('%s %s', '[DAY_OF_WEEK_S]', '[DAY]')
def icono(x, y, t, color): return f'<PartImage x="{e(x - t / 2)}" y="{e(y - t / 2)}" width="{e(t)}" height="{e(t)}" tintColor="{color}"><Image resource="[COMPLICATION.MONOCHROMATIC_IMAGE]"/></PartImage>'
LLENO = f'<Transform target="alpha" value="{q(V + " > " + MIN + " ? 255 : 0")}"/>'
def avance(r, color, g, cx=227, cy=227, w=454, h=454): return dibuja(arco(r, 0, 1, color, g, cx, cy, fin=f'{PARTE} * 360'), LLENO, 0, 0, w, h)
cuenta = [0]
def grupo(cuerpo, extra=''):
    cuenta[0] += 1
    return f'<Group name="g{cuenta[0]}" x="0" y="0" width="450" height="450">{extra}{cuerpo}</Group>'
def si(casos, otro):
    ex = ''.join(f'<Expression name="c{i}">{q(c)}</Expression>' for i, (c, _) in enumerate(casos))
    return f'<Condition><Expressions>{ex}</Expressions>' + ''.join(f'<Compare expression="c{i}">{p}</Compare>' for i, (_, p) in enumerate(casos)) + f'<Default>{otro}</Default></Condition>'
def segun(hace):
    """Lo mismo en el color de la actividad (viaja en el maximo del dato: 1000 + actividad) o en el elegido."""
    auto = si([(f'{MAX} == {1000 + i}', grupo(hace(c))) for i, c in ((0, O), (1, W), (2, B), (3, R), (5, ROJO))], grupo(hace(DIM)))
    return grupo(f'<BooleanConfiguration id="auto"><BooleanOption id="TRUE">{auto}</BooleanOption><BooleanOption id="FALSE">{grupo(hace(C0))}</BooleanOption></BooleanConfiguration>')
def lista(id_, casos): return grupo(f'<ListConfiguration id="{id_}">' + ''.join(f'<ListOption id="{i}">{c}</ListOption>' for i, c in enumerate(casos)) + '</ListConfiguration>')
def logico(id_, cuerpo): return grupo(f'<BooleanConfiguration id="{id_}"><BooleanOption id="TRUE">{grupo(cuerpo)}</BooleanOption></BooleanConfiguration>')

LETRAS = [('normal', 1, 'Normal'), ('fina', 1, 'Fina'), ('redonda', .98, 'Redonda'), ('estrecha', .95, 'Estrecha'), ('futurista', .74, 'Futurista'), ('SYNC_TO_DEVICE', .92, 'La del reloj')]
def hora(x, base, talla, color='#FFFFFF', formato='hh:mm', w=420, extra=''):
    def una(f, k):
        t = talla * k; alto = t * 1.3; arriba = base - talla * .3555 - alto / 2; peso = ' weight="BOLD"' if f == 'SYNC_TO_DEVICE' else ''
        return (f'<DigitalClock x="{e(x - w / 2)}" y="{e(arriba)}" width="{e(w)}" height="{e(alto)}">{extra}<TimeText format="{formato}" hourFormat="SYNC_TO_DEVICE" align="CENTER" x="0" y="0" width="{e(w)}" height="{e(alto)}">'
                f'<Font family="{f}" size="{e(t)}" color="{color}"{peso}/></TimeText></DigitalClock>')
    return lista('letra', [una(f, k) for f, k, _ in LETRAS])

# ---- Huecos de datos
def hueco(id_, nombre, forma, tipos, fuente, sistema, x=0, y=0, w=454, h=454, extra=''):
    """tipos: {tipo: dibujo}. fuente: (clase de la app, tipo) o None."""
    prim = f'primaryProvider="{APP}{fuente[0]}" primaryProviderType="{fuente[1]}" ' if fuente else ''
    c = ''.join(f'<Complication type="{t}">{d}</Complication>' for t, d in tipos.items())
    return (f'<ComplicationSlot x="{e(x)}" y="{e(y)}" width="{e(w)}" height="{e(h)}" slotId="{id_}" displayName="{res(f"hueco_{id_}", nombre)}" supportedTypes="{" ".join(tipos)} EMPTY">'
            f'<DefaultProviderPolicy {prim}defaultSystemProvider="{sistema[0]}" defaultSystemProviderType="{sistema[1]}"/>{forma}{extra}{c}</ComplicationSlot>')
def ovalo(x, y, r): return f'<BoundingOval x="{e(x - r)}" y="{e(y - r)}" width="{e(2 * r)}" height="{e(2 * r)}"/>'
# Nada de BoundingArc: el Galaxy Watch recorta el dibujo a ese arco y lo deja en un trozo. Mejor el circulo entero (TODO).
def cuadro(x, y, w, h): return f'<BoundingBox x="{e(x)}" y="{e(y)}" width="{e(w)}" height="{e(h)}"/>'
NADA = ('EMPTY', 'EMPTY')
def chico(id_, nombre, x, y, sistema, r=36, fondo=True):
    d = 2 * r; f = dibuja(bola(r, r, r, '#1A2026'), amb(0), 0, 0, d, d) if fondo else ''
    conicono = icono(r, r - 13, 26, C1) + texto(r, r + 21, 22, TEXTO, letra='media', w=d - 4)
    corto = f + si([('[COMPLICATION.MONOCHROMATIC_IMAGE] != null', grupo(conicono)), ('[COMPLICATION.TITLE] != null', grupo(texto(r, r - 6, 17, TITULO, C1, w=d - 10) + texto(r, r + 21, 22, TEXTO, w=d - 4)))], grupo(texto(r, r + 8, 24, TEXTO, w=d - 4)))
    return hueco(id_, nombre, ovalo(r, r, r), {
        'SHORT_TEXT': corto,
        'RANGED_VALUE': f + dibuja(arco(r - 4, 0, 360, '#2B333B', 5, r, r), '', 0, 0, d, d) + avance(r - 4, C0, 5, r, r, d, d) + si([('[COMPLICATION.MONOCHROMATIC_IMAGE] != null', grupo(icono(r, r - 11, 22, C1) + texto(r, r + 19, 20, TEXTO, w=d - 14)))], grupo(texto(r, r + 8, 22, TEXTO, w=d - 14))),
        'MONOCHROMATIC_IMAGE': f + icono(r, r, r, C1),
        'SMALL_IMAGE': f + f'<PartImage x="{e(r * .35)}" y="{e(r * .35)}" width="{e(r * 1.3)}" height="{e(r * 1.3)}"><Image resource="[COMPLICATION.SMALL_IMAGE]"/></PartImage>',
    }, None, sistema, x - r, y - r, d, d)
PULSO, PILA, PASOS = ('HEART_RATE', 'SHORT_TEXT'), ('WATCH_BATTERY', 'SHORT_TEXT'), ('STEP_COUNT', 'SHORT_TEXT')
def apoyo(id_, x, base, w=260, ali='CENTER', talla=20):
    """La linea «para la pausa / antes de 16:37»."""
    return lambda dos: hueco(id_, 'Texto de la cuenta atrás', cuadro(0, 0, w, 48 if dos else 26), {'LONG_TEXT':
        (texto(0 if ali == 'START' else w / 2, 17, talla, TITULO, letra='texto', w=w, ali=ali) + texto(0 if ali == 'START' else w / 2, 41, talla, TEXTO, DIM, 'texto', w, ali)) if dos
        else texto(w / 2, 19, talla, ('%s %s', '[COMPLICATION.TITLE]', '[COMPLICATION.TEXT]'), DIM, 'texto', w)}, ('Esfera', 'LONG_TEXT'), NADA, x if ali == 'START' else x - w / 2, base - (17 if dos else 19), w, 48 if dos else 26)

# ---- Opciones de «Personalizar»
COLORES = [('Coral', O), ('Verde', R), ('Azul', B), ('Amarillo', W), ('Naranja', '#FF9F2E'), ('Rojo', '#FF5252'), ('Rosa', '#FF7EB6'), ('Morado', '#B69CFF'), ('Turquesa', '#3FE0D0'), ('Lima', '#C6F04A'), ('Blanco', '#FFFFFF')]
FONDOS = [('Negro', '#000000'), ('Grafito', '#1C2127'), ('Azul noche', '#0B1A33'), ('Bosque', '#0C2418'), ('Vino', '#2A0D16'), ('Morado', '#1D1233'), ('Café', '#241910')]
def color(): return f'<ColorConfiguration id="color" displayName="{res("op_color", "Color")}" defaultValue="0">' + ''.join(f'<ColorOption id="{i}" displayName="{res(f"color_{i}", t)}" colors="{c} {"#FFFFFF" if c == "#FFFFFF" else c}"/>' for i, (t, c) in enumerate(COLORES)) + '</ColorConfiguration>'
def fondo(): return f'<ColorConfiguration id="fondo" displayName="{res("op_fondo", "Fondo")}" defaultValue="0">' + ''.join(f'<ColorOption id="{i}" displayName="{res(f"fondo_{i}", t)}" colors="{c}"/>' for i, (t, c) in enumerate(FONDOS)) + '</ColorConfiguration>'
ICONOS = {'letra': ['ico_letra_%d' % i for i in range(6)], 'agujas': ['ico_agujas_%d' % i for i in range(4)], 'numeros': ['ico_numeros_%d' % i for i in range(3)], 'aguja': ['ico_pasos', 'ico_pila', 'ico_pulso', 'ico_crono', 'ico_reloj'], 'tam': ['ico_tam_0', 'ico_tam_1'], 'barra': ['ico_barra_%d' % i for i in range(5)]}
def opciones(id_, nombre, casos, defecto=0): # sin dibujo, el editor del movil enseña circulos vacios
    return f'<ListConfiguration id="{id_}" displayName="{res("op_" + id_, nombre)}" defaultValue="{defecto}">' + ''.join(f'<ListOption id="{i}" displayName="{res(f"{id_}_{i}", t)}" screenReaderText="{id_}_{i}" icon="{ICONOS[id_][i]}"/>' for i, t in enumerate(casos)) + '</ListConfiguration>'
def interruptor(id_, nombre, si_=True): return f'<BooleanConfiguration id="{id_}" displayName="{res("op_" + id_, nombre)}" defaultValue="{"TRUE" if si_ else "FALSE"}"/>'
AUTO = lambda: interruptor('auto', 'Color según la actividad')
LETRA = lambda: opciones('letra', 'Letra', [t for _, _, t in LETRAS])
FONDO = dibuja('<Rectangle x="0" y="0" width="450" height="450"><Fill color="[CONFIGURATION.fondo.0]"/></Rectangle>', amb(0))
TODO = ovalo(227, 227, 227)

def disco():
    marcas = ''.join(raya(h * 15, 184, 170 if h % 6 == 0 else 178, '#7B858F', 3 if h % 6 == 0 else 2) for h in range(24))
    nums = ''.join(texto(punto(h * 15, 152)[0], punto(h * 15, 152)[1] + 8, 22, str(h), DIM, w=50) for h in (0, 6, 12, 18))
    ahora = dibuja(caja(223, 5, 8, 40, 4, '#FFFFFF'), '<Transform target="angle" value="[HOUR_0_23] * 15 + [MINUTE] * 0.25"/>', attr='pivotX="0.5" pivotY="0.5"')
    foto = '<PartImage x="0" y="0" width="450" height="450"><Image resource="[COMPLICATION.PHOTO_IMAGE]"/></PartImage>'
    return color() + fondo() + LETRA() + AUTO(), FONDO + dibuja(arco(205, 0, 360, '#232A31', 28, cap='BUTT')) + \
        hueco(0, 'Disco de 24 horas', TODO, {'PHOTO_IMAGE': foto}, ('Disco', 'PHOTO_IMAGE'), NADA, extra=amb(150)) + dibuja(marcas, amb(90)) + nums + ahora + \
        texto(227, 128, 20, FECHA, DIM, w=200, mayus=True) + hora(227, 212, 88, w=290) + \
        hueco(1, 'Cuenta atrás', cuadro(140, 224, 174, 46), {'RANGED_VALUE': segun(lambda c: icono(172, 247, 34, c) + texto(196, 262, 42, TEXTO, c, 'normal', 130, 'START'))}, ('Esfera', 'RANGED_VALUE'), NADA) + \
        apoyo(2, 227, 295, 300, talla=19)(False) + chico(3, 'Dato izquierda', 190, 338, PULSO, 31) + chico(4, 'Dato derecha', 264, 338, PILA, 31)

def gigante():
    aro = lambda c: dibuja(arco(215, 0, 360, '#2B333B', 10)) + avance(215, c, 10)
    pinta = lambda c: aro(c) + hora(186, 364, 190, c, 'mm', 290) + icono(352, 150, 38, c) + texto(352, 196, 36, TEXTO, letra='normal', w=110) + texto(352, 222, 18, TITULO, DIM, w=96)
    return color() + fondo() + LETRA() + AUTO(), FONDO + hueco(0, 'Cuenta atrás', TODO, {'RANGED_VALUE': segun(pinta), 'EMPTY': hora(186, 364, 190, C0, 'mm', 290)}, ('Esfera', 'RANGED_VALUE'), NADA).replace(' EMPTY EMPTY"', ' EMPTY"') + \
        hora(186, 216, 190, formato='hh', w=290) + texto(352, 262, 22, FECHA2, DIM, w=110, mayus=True) + chico(1, 'Dato', 350, 308, PULSO, 32)

MANILLAS = [('hueca', 'Huecas'), ('llena', 'Llenas'), ('fina', 'Finas'), ('punta', 'Afiladas')]
def agujas():
    marcas = ''.join(raya(i * 6, 218, 200 if i % 5 == 0 else 210, C0 if i % 15 == 0 else '#FFFFFF' if i % 5 == 0 else '#6A747E', 6 if i % 5 == 0 else 2) for i in range(60))
    num = lambda horas, t, r: ''.join(texto(punto(h * 30, r)[0], punto(h * 30, r)[1] + t * .3555, t, str(h), letra='normal', w=80) for h in horas)
    reloj = lambda x, y, col, dentro: dibuja(bola(x, y, 56, '#12161A'), amb(0)) + dibuja(arco(47, 0, 360, '#2B333B', 8, x, y)) + avance(47, col, 8, x, y) + dentro
    def manecillas(k):
        h, m = f'hora_{k}', f'minuto_{k}'
        return (f'<AnalogClock x="0" y="0" width="450" height="450"><HourHand resource="{h}" x="209" y="95" width="32" height="146" pivotX="0.5" pivotY="0.8904" tintColor="#FFFFFF"/>'
                f'<MinuteHand resource="{m}" x="209" y="33" width="32" height="208" pivotX="0.5" pivotY="0.9231" tintColor="#FFFFFF"/></AnalogClock>')
    seg = f'<AnalogClock x="0" y="0" width="450" height="450">{amb(0)}<SecondHand resource="segundo" x="215" y="35" width="20" height="230" pivotX="0.5" pivotY="0.8261" tintColor="{C0}"><Sweep frequency="SYNC_TO_DEVICE"/></SecondHand></AnalogClock>'
    return color() + fondo() + opciones('agujas', 'Agujas', [t for _, t in MANILLAS]) + opciones('numeros', 'Números', ['Cuatro', 'Los doce', 'Sin números']) + interruptor('segundos', 'Segundero') + AUTO(), \
        FONDO + dibuja(marcas) + lista('numeros', [grupo(num((12, 3, 6, 9), 48, 172)), grupo(num(range(1, 13), 32, 178)), grupo(dibuja(bola(227, 227, 1, '#000000')))]) + \
        texto(227, 150, 22, FECHA2, DIM, w=160, mayus=True) + \
        hueco(0, 'Cuenta atrás', ovalo(56, 56, 56), {'RANGED_VALUE': segun(lambda c: grupo_en(reloj(56, 56, c, icono(56, 39, 28, c) + texto(56, 78, 27, TEXTO, letra='normal', w=84))))}, ('Esfera', 'RANGED_VALUE'), NADA, 97, 236, 112, 112) + \
        hueco(1, 'Conducción de hoy', ovalo(56, 56, 56), {'RANGED_VALUE': reloj(56, 56, W, si([(f'{MAX} == 540', grupo(texto(56, 47, 16, 'HOY', DIM, w=80)))], icono(56, 39, 26, C1)) + texto(56, 78, 27, TEXTO, letra='normal', w=84)),
            'SHORT_TEXT': dibuja(bola(56, 56, 56, '#12161A'), amb(0)) + icono(56, 39, 28, C1) + texto(56, 78, 27, TEXTO, letra='normal', w=90)}, ('Hoy', 'RANGED_VALUE'), PILA, 245, 236, 112, 112) + \
        lista('agujas', [manecillas(k) for k, _ in MANILLAS]) + logico('segundos', seg) + dibuja(bola(227, 227, 10, C0) + bola(227, 227, 3.5, '#000000'))
def grupo_en(c): return c

TAM = lambda: opciones('tam', 'Tamaño de la aguja', ['Pequeña', 'Grande'])
def aguja(gira, extra=''):
    """Pequeña: acaba antes de los numeros. Grande: llega a las marcas, y los numeros se pintan encima."""
    return lista('tam', [f'<PartImage x="{e(215)}" y="{e(46)}" width="{e(24)}" height="{e(181)}" pivotX="0.5" pivotY="1.0" tintColor="{C0}">{extra}<Transform target="angle" value="{q(gira)}"/><Image resource="{t}"/></PartImage>' for t in ('aguja_corta', 'aguja_larga')])
def cuadro_camion():
    a = lambda v: -125 + 250 * v
    dial = dibuja(arco(196, -125, 125, '#3A4650', 20, cap='BUTT') + arco(196, a(.78), a(.93), W, 20, cap='BUTT') + arco(196, a(.93), 125, ROJO, 20, cap='BUTT'), amb(110))
    dial += dibuja(''.join(raya(a(i / 9), 182, 164 if i % 2 == 0 else 172, '#FFFFFF' if i % 2 == 0 else '#7B858F', 4 if i % 2 == 0 else 2) for i in range(10)))
    nums = ''.join(texto(punto(a(i / 4.5), 145)[0], punto(a(i / 4.5), 145)[1] + 9.5, 27, str(i), letra='normal', w=50) for i in range(5))
    barra = dibuja(caja(143, 394, 167, 9, 3, '#2B333B') + caja(143, 394, 1, 9, 3, C0, ancho=f'{PARTE} * {167 * K:.1f}') + ''.join(f'<Rectangle x="{n(143 + i * 19 - 4)}" y="{n(392)}" width="{n(4)}" height="{n(13)}"><Fill color="[CONFIGURATION.fondo.0]"/></Rectangle>' for i in range(1, 9)), '', 0, 0)
    return color() + fondo() + LETRA() + TAM() + AUTO(), FONDO + dial + hueco(0, 'Aguja de conducción', TODO, {'RANGED_VALUE': aguja('-125 + 250 * ' + PARTE)}, ('Seguida', 'RANGED_VALUE'), NADA) + nums + \
        dibuja(bola(227, 227, 62, '#2B333B') + bola(227, 227, 59, '#12161A')) + \
        hueco(1, 'Cuenta atrás', ovalo(62, 62, 60), {'RANGED_VALUE': segun(lambda c: icono(62, 30, 24, c)) + texto(62, 73, 40, TEXTO, letra='normal', w=112) + texto(62, 97, 17, TITULO, DIM, w=96)}, ('Esfera', 'RANGED_VALUE'), NADA, 165, 165, 124, 124) + \
        hora(227, 347, 68, w=240) + texto(227, 378, 20, FECHA, DIM, w=200, mayus=True) + \
        hueco(2, 'Conducción de hoy', cuadro(143, 386, 168, 48), {'RANGED_VALUE': barra + texto(227, 428, 17, ('hoy %s de 9 h', '[COMPLICATION.TEXT]'), DIM, 'texto', 190)}, ('Hoy', 'RANGED_VALUE'), NADA)

def aros():
    def aro(r, c, y, nombre): return dibuja(arco(r, 0, 360, '#2B333B', 24)) + avance(r, c, 24) + dibuja(bola(150, y - 7, 6, c)) + texto(163, y, 20, nombre, DIM, 'texto', 86, 'START') + texto(306, y, 21, TEXTO, letra='normal', w=70, ali='END')
    temas = [('Clásico', (O, W, B)), ('Fuego', ('#FF5252', '#FF9F2E', '#FFD54A')), ('Mar', ('#3FE0D0', '#4AA8FF', '#7C8CFF')), ('Campo', ('#C6F04A', '#4CD08A', '#2FA58A')), ('Neón', ('#FF4FD8', '#8A6BFF', '#35E0FF')), ('Un color', ('#FFFFFF', '#C3CAD2', '#8A949E'))]
    cfg = f'<ColorConfiguration id="aros" displayName="{res("op_aros", "Color de los aros")}" defaultValue="0">' + ''.join(f'<ColorOption id="{i}" displayName="{res(f"aros_{i}", t)}" colors="{" ".join(c)}"/>' for i, (t, c) in enumerate(temas)) + '</ColorConfiguration>'
    c = lambda i: f'[CONFIGURATION.aros.{i}]'
    fuera = lambda col: grupo(aro(204, col, 256, TITULO))
    verde = grupo(f'<BooleanConfiguration id="verde"><BooleanOption id="TRUE">{si([(f"{MAX} == 1003", fuera(R))], fuera(c(0)))}</BooleanOption><BooleanOption id="FALSE">{fuera(c(0))}</BooleanOption></BooleanConfiguration>')
    return cfg + fondo() + LETRA() + interruptor('verde', 'Descanso en verde'), FONDO + \
        hueco(0, 'Aro de fuera', TODO, {'RANGED_VALUE': verde}, ('Esfera', 'RANGED_VALUE'), NADA) + \
        hueco(1, 'Aro del medio', TODO, {'RANGED_VALUE': aro(174, c(1), 281, TITULO)}, ('Hoy', 'RANGED_VALUE'), NADA) + \
        hueco(2, 'Aro de dentro', TODO, {'RANGED_VALUE': aro(144, c(2), 306, TITULO)}, ('Semana', 'RANGED_VALUE'), NADA) + \
        texto(227, 160, 18, FECHA, DIM, w=170, mayus=True) + hora(227, 222, 66, w=230)

def digital():
    pinta = lambda c: dibuja(arco(212, 0, 360, '#2B333B', 15)) + avance(212, c, 15) + icono(122, 253, 38, c) + texto(146, 270, 46, TEXTO, c, 'normal', 118, 'START')
    return color() + fondo() + LETRA() + AUTO(), FONDO + hueco(0, 'Cuenta atrás', TODO, {'RANGED_VALUE': segun(pinta)}, ('Esfera', 'RANGED_VALUE'), NADA) + \
        texto(227, 92, 24, FECHA, DIM, w=260, mayus=True) + hora(227, 212, 128, w=390) + apoyo(1, 268, 253, 140, 'START')(True) + \
        chico(2, 'Dato izquierda', 143, 340, PULSO) + chico(3, 'Dato centro', 227, 362, PILA) + chico(4, 'Dato derecha', 311, 340, PASOS)

def fijo(x, y, t, nombre, color='#FFFFFF'): return f'<PartImage x="{e(x - t / 2)}" y="{e(y - t / 2)}" width="{e(t)}" height="{e(t)}" tintColor="{color}"><Image resource="{nombre}"/></PartImage>'
def bajo(id_, nombre, x, y, sistema, vacio=None):
    """Dato de la fila de abajo: icono y cifra, sin circulo. vacio: lo que sale mientras no se elige nada."""
    w, h = 78, 48; m = w / 2; cifra = texto(m, 43, 20, TEXTO, w=w)
    d = si([('[COMPLICATION.MONOCHROMATIC_IMAGE] != null', grupo(icono(m, 13, 24, C1) + cifra)), ('[COMPLICATION.TITLE] != null', grupo(texto(m, 20, 16, TITULO, C1, w=w) + cifra))], grupo(texto(m, 32, 22, TEXTO, w=w)))
    tipos = {'SHORT_TEXT': d, 'RANGED_VALUE': d, 'MONOCHROMATIC_IMAGE': icono(m, h / 2, 36, C1), 'SMALL_IMAGE': f'<PartImage x="{e(m - 21)}" y="{e(h / 2 - 21)}" width="{e(42)}" height="{e(42)}"><Image resource="[COMPLICATION.SMALL_IMAGE]"/></PartImage>'}
    if vacio: tipos['EMPTY'] = vacio(m, cifra)
    return hueco(id_, nombre, cuadro(0, 0, w, h), tipos, None, sistema, x - m, y, w, h, extra=amb(150)).replace(' EMPTY EMPTY"', ' EMPTY"')
def tiempo(m, _):
    """El tiempo que da el reloj; en ese hueco se puede poner cualquier otra cosa."""
    es = lambda *l: ' || '.join(f'[WEATHER.CONDITION] == {i}' for i in l)
    cielo = si([(f'({es(1, 8)}) && ![WEATHER.IS_DAY]', grupo(fijo(m, 13, 28, 'luna', '#C9D6F2'))), (es(1, 8), grupo(fijo(m, 13, 28, 'sol', W))), (es(4, 6, 10, 12), grupo(fijo(m, 13, 28, 'lluvia', B))),
                (es(5, 7, 11), grupo(fijo(m, 13, 28, 'nieve'))), (es(9), grupo(fijo(m, 13, 28, 'tormenta', W)))], grupo(fijo(m, 13, 28, 'nube', '#C3CAD2')))
    return grupo(si([('[WEATHER.IS_AVAILABLE]', grupo(cielo + texto(m, 43, 20, ('%s°', '[WEATHER.TEMPERATURE]'), w=78)))], grupo(fijo(m, 13, 28, 'nube', '#7B858F') + texto(m, 43, 20, '--', DIM, w=78))))

def diario():
    """El velocimetro para cualquier dia, sin tacografo: la aguja marca lo que se elija."""
    a = lambda v: -125 + 250 * v
    rayas = dibuja(''.join(raya(a(i / 10), 182, 164 if i % 2 == 0 else 172, '#FFFFFF' if i % 2 == 0 else '#7B858F', 4 if i % 2 == 0 else 2) for i in range(11)))
    # En reposo el centro va en negro: menos puntos encendidos, menos gasto.
    cubo = dibuja(bola(227, 227, 57, '#000000')) + dibuja(bola(227, 227, 57, '#2B333B') + bola(227, 227, 54, '#12161A'), amb(0))
    def tono(v):
        a_, b_, f = (R, W, v * 2) if v < .5 else (W, ROJO, v * 2 - 1)
        return '#' + ''.join('%02X' % round(int(a_[k:k + 2], 16) * (1 - f) + int(b_[k:k + 2], 16) * f) for k in (1, 3, 5))
    def barra(lleno, minutos=None):
        """El arco de fuera, a elegir. Cada trozo del de colores llega hasta el final: asi no se ven las juntas."""
        entera = dibuja(arco(196, -125, 125, C0, 20, cap='BUTT'), amb(0))
        colores = dibuja(''.join(arco(196, round(a(i / 25), 1), 125, tono((i + .5) / 25), 20, cap='BUTT') for i in range(25)), amb(0))
        nada = dibuja(bola(227, 227, 1, '#000000')) # queda debajo del centro
        return lista('barra', [grupo(x) for x in (lleno, minutos or lleno, entera, colores, nada)])
    def funcion(parte, numeros, centro, rojo=None, quieto=True, largo=False, chicas=False):
        # Los extremos van un poco hacia dentro para dejar sitio a la hora; la aguja se queda corta y no tapa los numeros.
        donde = lambda i: punto({0: -112, 5: 112}.get(i, a(i / 5)), 140 if largo else 146)
        cifras = lambda l: ''.join(texto(donde(i)[0], donde(i)[1] + 8, 19 if largo else 21 if chicas else 24, t, letra='normal', w=60) for i, t in enumerate(l))
        gira = f'-125 + 250 * clamp({parte}, 0, 1)'
        lleno = dibuja(arco(196, -125, -124, C0, 20, cap='BUTT', fin=gira), amb(0) + f'<Transform target="alpha" value="{q(parte + " > 0.004 ? 255 : 0")}"/>')
        flecha = aguja(gira, '' if quieto else amb(0))
        arriba = dibuja(arco(196, -125, 125, '#3A4650', 20, cap='BUTT') + (arco(196, *rojo, ROJO, 20, cap='BUTT') if rojo else ''), amb(0)) + barra(lleno)
        return grupo(arriba + rayas + flecha + (numeros(cifras) if callable(numeros) else cifras(numeros)) + cubo + centro)
    def medio(nombre, valor, pie): return fijo(227, 199, 30, nombre, C0) + texto(227, 243, 33, valor, letra='normal', w=104) + texto(227, 264, 16, pie, DIM, 'texto', 90)
    def dato(v, ini, fin):
        """La aguja con la funcion que se elija: la escala sale de su minimo y su maximo."""
        paso = lambda i: f'({ini} + ({fin} - {ini}) * {i} / 5)'
        miles = [('%s', f'round({paso(i)} / 1000)') for i in range(6)]
        medios = [('%s,%s', f'floor({paso(i)} / 1000)', f'floor(({paso(i)} % 1000) / 100)') for i in range(6)]
        # 1000 a 1005 es la cuenta atras de Descansos, que lleva ahi la actividad: sin numeros.
        numeros = lambda c: si([(f'{fin} >= 1000 && {fin} <= 1005', grupo(dibuja(bola(227, 227, 1, '#000000')))), (f'{fin} >= 1000 && {fin} % 5000 == 0', grupo(c(miles))), (f'{fin} >= 1000', grupo(c(medios)))], grupo(c([('%s', f'round({paso(i)})') for i in range(6)])))
        centro = si([('[COMPLICATION.MONOCHROMATIC_IMAGE] != null', grupo(icono(227, 201, 30, C0)))], grupo(dibuja(bola(227, 227, 1, '#12161A')))) + texto(227, 246, 33, TEXTO, letra='normal', w=104) + \
            si([('[COMPLICATION.TITLE] != null', grupo(texto(227, 267, 16, TITULO, DIM, 'texto', 84)))], grupo(dibuja(bola(227, 227, 1, '#12161A'))))
        # Tapa la de serie, que siempre esta debajo: si la funcion no da datos, no se queda la esfera vacia.
        tapa = dibuja(bola(227, 227, 208, '#000000')) + dibuja(bola(227, 227, 208, '[CONFIGURATION.fondo.0]'), amb(0))
        return tapa + fecha + funcion(f'(({v} - {ini}) / ({fin} - {ini}))', numeros, centro, chicas=True)
    fecha = hora(227, 347, 68, w=240) + texto(227, 374, 19, FECHA, DIM, w=200, mayus=True)
    def reloj():
        """Dos agujas: la corta, las horas de 0 a 12; la larga, los minutos, que van en pequeño en las rayas grises."""
        marcas = dibuja(''.join(raya(a(i / 12), 182, 164 if i % 2 == 0 else 173, '#FFFFFF' if i % 2 == 0 else '#7B858F', 4 if i % 2 == 0 else 2) for i in range(13)))
        cifras = ''.join(texto(punto(a(i / 12), 144)[0], punto(a(i / 12), 144)[1] + 8, 24, str(i), letra='normal', w=60, borde='#000000') if i % 2 == 0 else
                         texto(punto(a(i / 12), 159)[0], punto(a(i / 12), 159)[1] + 5.5, 16, str(i * 5), '#9AA4AE', w=50, borde='#000000') for i in range(13))
        palo = lambda gira, img, col: f'<PartImage x="{e(215)}" y="{e(46)}" width="{e(24)}" height="{e(181)}" pivotX="0.5" pivotY="1.0" tintColor="{col}"><Transform target="angle" value="{q(gira)}"/><Image resource="{img}"/></PartImage>'
        agujas_ = palo('-125 + 250 * [MINUTE] / 60', 'aguja_larga', '#FFFFFF') + palo('-125 + 250 * ([HOUR_0_11] + [MINUTE] / 60) / 12', 'aguja_corta', C0)
        dia = cubo + texto(227, 203, 15, ('%s', '[DAY_OF_WEEK_S]'), C0, 'normal', 80, mayus=True) + texto(227, 241, 42, ('%s', '[DAY]'), letra='normal', w=90) + texto(227, 263, 15, ('%s', '[MONTH_S]'), DIM, w=80, mayus=True)
        pasos = fijo(227, 314, 30, 'pasos', C0) + texto(227, 359, 38, ('%s', '[STEP_COUNT]'), letra='normal', w=170)
        abajo = grupo(f'<BooleanConfiguration id="reposo"><BooleanOption id="TRUE">{grupo(pasos, amb(150))}</BooleanOption><BooleanOption id="FALSE">{grupo(pasos, amb(0))}</BooleanOption></BooleanConfiguration>')
        va = lambda gira: dibuja(arco(196, -125, -124, C0, 20, cap='BUTT', fin=gira), amb(0))
        arcos = barra(va('-124.9 + 249.9 * ([HOUR_0_11] + [MINUTE] / 60) / 12'), va('-124.9 + 249.9 * [MINUTE] / 60'))
        return grupo(dibuja(arco(196, -125, 125, '#3A4650', 20, cap='BUTT'), amb(0)) + arcos + marcas + agujas_ + cifras + dia + abajo)
    propia = lista('aguja', [
        fecha + funcion('[STEP_COUNT] / 10000', ['0', '2', '4', '6', '8', '10'], medio('pasos', ('%s', '[STEP_COUNT]'), 'pasos')),
        fecha + funcion('[BATTERY_PERCENT] / 100', ['0', '20', '40', '60', '80', '100'], medio('pila', ('%s %%', '[BATTERY_PERCENT]'), 'batería'), (-125, a(.15)), chicas=True),
        fecha + funcion('(round([HEART_RATE]) - 40) / 150', ['40', '70', '100', '130', '160', '190'], medio('pulso', ('%s', 'round([HEART_RATE])'), 'pulso'), (a(.8), 125), largo=True),
        fecha + funcion('[SECOND] / 60', ['0', '12', '24', '36', '48', '60'], medio('crono', ('%s', '[SECOND]'), 'segundos'), quieto=False),
        reloj()])
    # Un hueco no puede ir dentro de una opcion: para esconderlos en reposo se tapan de negro.
    negro = dibuja(f'<Rectangle x="{n(100)}" y="{n(379)}" width="{n(254)}" height="{n(75)}"><Fill color="#000000"/></Rectangle>', '<Variant mode="AMBIENT" target="alpha" value="255"/>', attr='alpha="0"')
    tapados = grupo(f'<BooleanConfiguration id="reposo"><BooleanOption id="FALSE">{grupo(negro)}</BooleanOption></BooleanConfiguration>')
    principal = hueco(3, 'Aguja', TODO, {'RANGED_VALUE': dato(V, MIN, MAX), 'GOAL_PROGRESS': dato('[COMPLICATION.GOAL_PROGRESS_VALUE]', '0', '[COMPLICATION.GOAL_PROGRESS_TARGET_VALUE]')}, None, NADA)
    return color() + fondo() + LETRA() + opciones('aguja', 'Qué marca la aguja', ['Pasos', 'Batería', 'Pulso', 'Segundos', 'Horas y minutos']) + TAM() + opciones('barra', 'Barra', ['Se llena con la hora', 'Se llena con los minutos', 'Entera, de tu color', 'De verde a rojo', 'Gris']) + interruptor('reposo', 'Funciones en reposo'), FONDO + propia + principal + \
        bajo(0, 'Dato izquierda', 153, 381, PULSO) + bajo(1, 'Dato centro', 227, 390, NADA, tiempo) + bajo(2, 'Dato derecha', 301, 381, PILA) + tapados

ESFERAS = [('disco', 'Disco', disco, 'DIGITAL'), ('gigante', 'Gigante', gigante, 'DIGITAL'), ('agujas', 'Agujas', agujas, 'ANALOG'), ('cuadro', 'Cuadro', cuadro_camion, 'DIGITAL'), ('aros', 'Aros', aros, 'DIGITAL'), ('digital', 'Digital', digital, 'DIGITAL'), ('diario', 'Diario', diario, 'DIGITAL')]

def manecillas_png(carpeta):
    from PIL import Image, ImageDraw
    F = 8; os.makedirs(carpeta, exist_ok=True)
    def nueva(w, h): i = Image.new('L', (w * F, h * F)); return i, ImageDraw.Draw(i)
    def guarda(i, nombre):
        a = i.resize((i.width * 2 // F, i.height * 2 // F), Image.LANCZOS); b = Image.new('RGBA', a.size, (255, 255, 255, 0)); b.putalpha(a); b.save(f'{carpeta}/{nombre}.png')
    def barra(d, w, y0, y1, g, v=255): d.rounded_rectangle([(w / 2 - g / 2) * F, y0 * F, (w / 2 + g / 2) * F, y1 * F], g / 2 * F, fill=v)
    for nombre, h, g in (('hora', 146, 17), ('minuto', 208, 13)):
        pie = h - 16
        i, d = nueva(32, h); barra(d, 32, 2, pie, g); barra(d, 32, 6, 2 + (h - 20) * .62, g - 8, 0); guarda(i, f'{nombre}_hueca')
        i, d = nueva(32, h); barra(d, 32, 2, pie + 8, g); guarda(i, f'{nombre}_llena')
        i, d = nueva(32, h); barra(d, 32, 2, pie + 12, g * .42); guarda(i, f'{nombre}_fina')
        i, d = nueva(32, h); d.polygon([(16 * F, 2 * F), ((16 + g * .7) * F, pie * F), (16 * F, (pie + 14) * F), ((16 - g * .7) * F, pie * F)], fill=255); guarda(i, f'{nombre}_punta')
    i, d = nueva(20, 230); barra(d, 20, 2, 228, 3); guarda(i, 'segundo')

def aguja_png(carpeta):
    from PIL import Image, ImageDraw
    os.makedirs(carpeta, exist_ok=True); F = 8
    for nombre, y, g in (('corta', 60, 2.4), ('larga', 4, 1.8)):
        i = Image.new('L', (24 * F, 180 * F)); d = ImageDraw.Draw(i)
        d.polygon([(5 * F, 180 * F), ((12 - g) * F, y * F), ((12 + g) * F, y * F), (19 * F, 180 * F)], fill=255); d.ellipse([(12 - g) * F, (y - g) * F, (12 + g) * F, (y + g) * F], fill=255)
        a = i.resize((48, 360), Image.LANCZOS); b = Image.new('RGBA', a.size, (255, 255, 255, 0)); b.putalpha(a); b.save(f'{carpeta}/aguja_{nombre}.png')

def diario_png(carpeta):
    from PIL import Image, ImageDraw
    os.makedirs(carpeta, exist_ok=True); F = 8
    def guarda(i, w, h, nombre): a = i.resize((w, h), Image.LANCZOS); b = Image.new('RGBA', a.size, (255, 255, 255, 0)); b.putalpha(a); b.save(f'{carpeta}/{nombre}.png')
    def ico(nombre, pinta):
        i = Image.new('L', (768, 768)); d = ImageDraw.Draw(i)  # se dibuja en 24 x 24
        pinta(lambda l, v=255: d.polygon([(x * 32, y * 32) for x, y in l], fill=v), lambda x, y, r, v=255: d.ellipse([(x - r) * 32, (y - r) * 32, (x + r) * 32, (y + r) * 32], fill=v),
              lambda x, y, X, Y, r, v=255: d.rounded_rectangle([x * 32, y * 32, X * 32, Y * 32], r * 32, fill=v), lambda x, y, X, Y, g, v=255: (d.line([x * 32, y * 32, X * 32, Y * 32], fill=v, width=int(g * 32)), [d.ellipse([(p - g / 2) * 32, (t - g / 2) * 32, (p + g / 2) * 32, (t + g / 2) * 32], fill=v) for p, t in ((x, y), (X, Y))]))
        guarda(i, 96, 96, nombre)
    def nube(p, b, c, y=0): b(8, 13 + y, 4.5); b(13.5, 10.5 + y, 5.5); b(18, 13.5 + y, 4); c(6, 13 + y, 19, 17.5 + y, 2)
    ico('pasos', lambda p, b, c, l: (p([(2, 8), (5, 10), (8, 7), (15, 12), (19, 13.5), (22, 16), (22, 17), (2, 17)]), c(2, 18, 22, 20, 1)))
    ico('pila', lambda p, b, c, l: (c(7, 4, 17, 22, 2), c(10, 2, 14, 6, 1)))
    ico('pulso', lambda p, b, c, l: (b(7.3, 8.6, 5), b(16.7, 8.6, 5), p([(2.9, 11), (21.1, 11), (12, 21.5)]), p([(7, 8), (17, 8), (12, 14)])))
    ico('crono', lambda p, b, c, l: (b(12, 13.5, 8.5), b(12, 13.5, 6.3, 0), c(10, 1.5, 14, 4, .8), l(12, 13.5, 12, 9.5, 2)))
    ico('sol', lambda p, b, c, l: (b(12, 12, 4.6), [l(12 + 7.6 * math.sin(k * math.pi / 4), 12 + 7.6 * math.cos(k * math.pi / 4), 12 + 10 * math.sin(k * math.pi / 4), 12 + 10 * math.cos(k * math.pi / 4), 2) for k in range(8)]))
    ico('luna', lambda p, b, c, l: (b(11.5, 12, 9), b(16, 9, 8, 0)))
    ico('nube', lambda p, b, c, l: nube(p, b, c, 1))
    ico('lluvia', lambda p, b, c, l: (nube(p, b, c, -4), [l(x, 17, x - 1.5, 21.5, 1.8) for x in (8, 13, 18)]))
    ico('nieve', lambda p, b, c, l: (nube(p, b, c, -4), [b(x, y, 1.4) for x, y in ((7, 17), (12, 18.5), (17, 17), (9, 21.5), (15, 21.5))]))
    ico('tormenta', lambda p, b, c, l: (nube(p, b, c, -4), p([(13, 11), (8, 18), (11.5, 18), (10, 23), (16, 15.5), (12.5, 15.5), (14.5, 11)])))

def iconos_png():
    """Los dibujos de los circulos del editor, comunes a todas."""
    from PIL import Image, ImageDraw, ImageFont
    R = f'{AQUI}/src/main/res'; D = f'{R}/drawable-nodpi'; os.makedirs(D, exist_ok=True)
    def lienzo(): i = Image.new('RGBA', (192, 192), (32, 38, 45, 255)); return i, ImageDraw.Draw(i)
    def pon(i, nombre): i.resize((96, 96), Image.LANCZOS).save(f'{D}/{nombre}.png')
    for k, (f, _, _) in enumerate(LETRAS):
        i, d = lienzo(); d.text((96, 96), '12' if f != 'SYNC_TO_DEVICE' else 'Aa', font=ImageFont.truetype(f'{R}/font/{"normal" if f == "SYNC_TO_DEVICE" else f}.ttf', 96 if f != 'futurista' else 72), fill='white', anchor='mm'); pon(i, f'ico_letra_{k}')
    for k, n_ in enumerate(('pasos', 'pila', 'pulso', 'crono')):
        i, d = lienzo(); m = Image.open(f'{AQUI}/src/diario/res/drawable-nodpi/{n_}.png').resize((116, 116), Image.LANCZOS); i.alpha_composite(m, (38, 38)); pon(i, f'ico_{n_}')
    for k, (n_, _) in enumerate(MANILLAS):
        i, d = lienzo()
        for t, giro in (('hora', 50), ('minuto', -20)):
            m = Image.open(f'{AQUI}/src/agujas/res/drawable-nodpi/{t}_{n_}.png'); c = Image.new('RGBA', (900, 900), (255, 255, 255, 0)); c.alpha_composite(m, (450 - m.width // 2, 450 - (260 if t == 'hora' else 384)))
            c = c.rotate(giro, Image.BICUBIC).crop((180, 20, 700, 540)).resize((176, 176), Image.LANCZOS); i.alpha_composite(c, (6, 8))
        pon(i, f'ico_agujas_{k}')
    for k, largo in enumerate((48, 82)):
        i, d = lienzo(); d.arc([14, 14, 178, 178], 145, 395, fill='#7B858F', width=8)
        t = math.radians(35); x, y = 96 + largo * math.sin(t), 96 - largo * math.cos(t); u, v = 9 * math.cos(t), 9 * math.sin(t)
        d.polygon([(96 - u, 96 - v), (x - u / 4, y - v / 4), (x + u / 4, y + v / 4), (96 + u, 96 + v)], fill='white'); d.ellipse([80, 80, 112, 112], fill='white'); pon(i, f'ico_tam_{k}')
    i, d = lienzo(); d.arc([14, 14, 178, 178], 145, 395, fill='#7B858F', width=8)
    for gr, largo, g_, col in ((-28, 78, 6, 'white'), (48, 50, 9, '#FF7A59')):
        t = math.radians(gr); x, y = 96 + largo * math.sin(t), 96 - largo * math.cos(t); u, v = g_ * math.cos(t), g_ * math.sin(t); d.polygon([(96 - u, 96 - v), (x - u / 4, y - v / 4), (x + u / 4, y + v / 4), (96 + u, 96 + v)], fill=col)
    d.ellipse([82, 82, 110, 110], fill='white'); pon(i, 'ico_reloj')
    for k in range(5):
        i, d = lienzo(); d.arc([18, 18, 174, 174], 145, 395, fill='#5A6570', width=24)
        if k < 3: d.arc([18, 18, 174, 174], 145, (300, 215, 395)[k], fill='#FF7A59', width=24)
        if k == 3:
            for j, c in enumerate(('#4CD08A', '#A0C96C', '#F2C14E', '#F8874E', '#FF4D4D')): d.arc([18, 18, 174, 174], 145 + 50 * j, 395, fill=c, width=24)
        for gr, largo, g_ in ((-50, 48, 6), (25, 34, 8)):
            t = math.radians(gr); d.line([96, 96, 96 + largo * math.sin(t), 96 - largo * math.cos(t)], fill='white', width=g_)
        d.ellipse([86, 86, 106, 106], fill='white'); pon(i, f'ico_barra_{k}')
    for k, hs in enumerate(((12, 3, 6, 9), range(1, 13), ())):
        i, d = lienzo(); fu = ImageFont.truetype(f'{R}/font/normal.ttf', 44 if k == 0 else 25)
        for h in hs: x, y = 96 + 62 * math.sin(math.radians(h * 30)), 96 - 62 * math.cos(math.radians(h * 30)); d.text((x, y), str(h), font=fu, fill='white', anchor='mm')
        if not hs: [d.line([(96 + p * math.sin(math.radians(h * 30)), 96 - p * math.cos(math.radians(h * 30))) for p in (56, 74)], fill='white', width=7) for h in range(12)]
        pon(i, f'ico_numeros_{k}')

if __name__ == '__main__':
    import xml.dom.minidom as dom
    for clave, nombre, hace, tipo in ESFERAS:
        textos.clear(); cuenta[0] = 0
        cfg, escena = hace()
        x = (f'<WatchFace width="450" height="450"><Metadata key="CLOCK_TYPE" value="{tipo}"/><Metadata key="PREVIEW_TIME" value="14:47:33"/>'
             f'<UserConfigurations>{cfg}</UserConfigurations><Scene backgroundColor="#000000">{escena}</Scene></WatchFace>')
        base = f'{AQUI}/src/{clave}/res'
        for c in ('raw', 'values', 'drawable-nodpi'): os.makedirs(f'{base}/{c}', exist_ok=True)
        # Sin saltos dentro de los textos: el formato los pintaria
        dom.parseString(x); open(f'{base}/raw/watchface.xml', 'w').write('<?xml version="1.0" encoding="UTF-8"?>\n' + x.replace('><', '>\n<').replace('\n</Template>', '</Template>').replace('\n<Parameter', '<Parameter').replace('\n<Template>', '<Template>').replace('</Template>\n', '</Template>').replace('<Upper>\n', '<Upper>').replace('\n<Upper>', '<Upper>').replace('</Upper>\n', '</Upper>') + '\n')
        textos['nombre'] = f'Descansos · {nombre}'
        open(f'{base}/values/textos.xml', 'w').write('<resources>\n' + ''.join(f'    <string name="{k}">{escape(v)}</string>\n' for k, v in textos.items()) + '</resources>\n')
        print(clave, len(x))
    manecillas_png(f'{AQUI}/src/agujas/res/drawable-nodpi'); aguja_png(f'{AQUI}/src/main/res/drawable-nodpi'); diario_png(f'{AQUI}/src/diario/res/drawable-nodpi'); iconos_png()
