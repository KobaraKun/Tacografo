import re, sys
s = open('pruebas/repaso.py').read(); exec(compile(s[:s.index("ajustes(60, 0, 1)")], 'r', 'exec'))
import threading, http.server, functools
os.makedirs('sirve', exist_ok=True); threading.Thread(target=http.server.ThreadingHTTPServer(('0.0.0.0', 8000), functools.partial(http.server.SimpleHTTPRequestHandler, directory='sirve')).serve_forever, daemon=True).start()
exec(compile(s[s.index("def mete(x):"):s.index("def abre_descarga")], 'm', 'exec'))
def sirve(v, f): open('sirve/version.txt', 'w').write(str(v)); open('sirve/familia.txt', 'w').write(str(f))
adb('root'); time.sleep(4); fecha('011110002027') if 'fecha' in globals() else sh('date 011110002027.00')
F = '<boolean name="familia" value="true" />' + CUADRANTE
sh(f'run-as {P} mkdir -p shared_prefs'); sirve(1101, 1100); mete(F); foto('a1'); comprueba('version que no le toca: nada', busca('Turnos') and not busca('Hay una versión nueva')); toca('Buscar actualización'); time.sleep(3); comprueba('ni preguntando', not busca('Hay una versión nueva'))
sirve(1101, 1101); mete(F); foto('a2'); comprueba('version que le toca: la ofrece', busca('Hay una versión nueva')); toca('Ahora no', False)
sirve(1101, 1100); mete(CUADRANTE); foto('a3'); comprueba('al conductor, siempre', busca('Hay una versión nueva'))
print('TODO BIEN', hechas)
