python3 -u pruebas/esferas.py a
# Segunda pasada con otras opciones puestas, para ver que «Personalizar» cambia de verdad la esfera
sed -i -E '/id="color"/s/defaultValue="0"/defaultValue="8"/; /id="fondo"/s/defaultValue="0"/defaultValue="2"/; /id="aros"/s/defaultValue="0"/defaultValue="2"/; /id="agujas"/s/defaultValue="0"/defaultValue="3"/; /id="numeros"/s/defaultValue="0"/defaultValue="1"/; /id="auto"/s/defaultValue="TRUE"/defaultValue="FALSE"/; /id="letra"/s/defaultValue="0"/defaultValue="2"/' esferas/src/*/res/raw/watchface.xml
for e in agujas:1 cuadro:4 aros:3 digital:3 gigante:1; do sed -i -E "/id=\"letra\"/s/defaultValue=\"2\"/defaultValue=\"${e#*:}\"/" esferas/src/${e%:*}/res/raw/watchface.xml; done
gradle -q :esferas:assembleDebug
for n in disco gigante agujas cuadro aros digital; do adb uninstall es.tacografo.esfera.$n; done
python3 -u pruebas/esferas.py b
