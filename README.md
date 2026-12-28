# Descansos

Pausas y descansos del tacógrafo en el móvil y en el reloj (Wear OS), con avisos por vibración.
Marcas la actividad en cualquiera de los dos y se copia al otro. Es una ayuda orientativa.

**Leer la tarjeta:** conecta un lector USB (CCID) al móvil, mete la tarjeta de conductor y pulsa *Leer tarjeta de conductor*.
Solo lee actividades (ni nombre ni número) y no escribe nada: no sustituye a la descarga legal.

**Descargar:** pestaña *Releases*. `descansos-movil.apk` para el teléfono y `descansos-reloj.apk` para el reloj.

**Firma:** la clave está en el secret `FIRMA` del repositorio. Nunca se sube al código.

**Qué calcula** (Reglamento CE 561/2006, conductor solo o en equipo): pausa de 45 o 15 + 30, conducción diaria 9/10 h,
descanso diario 11 h, 9 h o 3 + 9 h, 56 h semanales, 90 h bisemanales y descanso semanal de 24/45 h.

También apunta posibles infracciones y compensaciones de descansos semanales reducidos de los últimos 56 días.

**Qué no calcula:** ferry o tren,
ni la excepción de 12 días de autocares.

Al empezar, añade en el móvil tu último descanso semanal y las actividades desde entonces para que los límites cuadren.

**Actualizaciones:** la app mira cada 6 h (y al abrirla) `version.txt` en la última release y avisa si hay una nueva.
Solo la descarga e instala cuando tú lo confirmas. Con Conducción marcada no lo ofrece sola, pero puedes pedirlo tú.

**Antes de publicar** se comprueban los cálculos y `pruebas/repaso.py` recorre la app en un Android virtual. Si algo falla, no sale versión.
