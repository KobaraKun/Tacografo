# Descansos

Pausas y descansos del tacógrafo en el móvil y en el reloj (Wear OS), con avisos por vibración.
Marcas la actividad en cualquiera de los dos y se copia al otro. Es una ayuda orientativa.

**Leer la tarjeta:** conecta un lector USB (CCID) al móvil, mete la tarjeta de conductor y pulsa *Leer tarjeta de conductor*.
Solo lee actividades (ni nombre ni número) y no escribe nada: no sustituye a la descarga legal.

**Descargar:** pestaña *Releases*. `descansos-movil.apk` para el teléfono y `descansos-reloj.apk` para el reloj.

**Mantén este repositorio privado:** `firma.jks` es la clave con la que se firman las actualizaciones.

**Qué calcula** (Reglamento CE 561/2006, conductor en solitario): pausa de 45 o 15 + 30, conducción diaria 9/10 h,
descanso diario 11 h, 9 h o 3 + 9 h, 56 h semanales, 90 h bisemanales y descanso semanal de 24/45 h.

**Qué no calcula:** compensaciones de descansos semanales reducidos, conducción en equipo, ferry o tren,
ni la excepción de 12 días de autocares.

Al empezar, añade en el móvil tu último descanso semanal y las actividades desde entonces para que los límites cuadren.

**Actualizaciones:** la app mira cada 6 h (y al abrirla) `version.txt` en el repositorio público `KobaraKun/Tacografo-descargas`
y se instala el APK que haya allí. Nunca lo hace mientras la actividad es Conducción. Allí solo van los dos APK y `version.txt`, nunca la firma.
