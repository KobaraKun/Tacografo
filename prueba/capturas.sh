P=es.tacografo.descansos; NOW=$(($(date +%s)*1000)); M=60000; H=3600000
adb install -r mobile/build/outputs/apk/debug/mobile-debug.apk
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell wm size 1440x3120; adb shell wm density 560
cap(){ sleep 2; adb exec-out screencap -p > prueba/$1.png; }
tap(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
 python3 - "$1" > /tmp/xy <<'Y'
import re,sys
t=open('/tmp/u.xml').read();m=re.search(r'text="'+re.escape(sys.argv[1])+r'"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',t,re.I)
print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2) if m else print('NO',sys.argv[1])
Y
 echo "tap $1: $(cat /tmp/xy)" >> prueba/pasos.txt; grep -q NO /tmp/xy || adb shell input tap $(cat /tmp/xy); sleep 2; }
guardado(){ echo "$1: $(adb shell run-as $P cat shared_prefs/estado.xml | tr -d '\n')" >> prueba/pasos.txt; }
abajo(){ adb shell input swipe 700 2700 700 300 200; adb shell input swipe 700 2700 700 300 200; sleep 1; }
rm -f prueba/pasos.txt
adb shell appops set $P REQUEST_INSTALL_PACKAGES allow
A=$((NOW-70*M))
echo "<?xml version='1.0' encoding='utf-8'?><map><string name=\"s\">3:$((A-60*H));0:$A;</string><long name=\"v\" value=\"$NOW\" /></map>" > /tmp/e.xml
sed -i "s/;0:$A;/;1:$A;/" /tmp/e.xml
adb push /tmp/e.xml /data/local/tmp/e.xml; adb shell chmod 644 /data/local/tmp/e.xml; adb shell "run-as $P mkdir -p shared_prefs"; adb shell "run-as $P cp /data/local/tmp/e.xml shared_prefs/estado.xml"
adb shell am start -W -n $P/.MainActivity; sleep 6; cap 1-oferta; tap Actualizar; sleep 6; cap 2-instalador
adb shell dumpsys activity activities | grep -m3 -iE "topResumed|mResumed" >> prueba/pasos.txt
adb shell input keyevent BACK; sleep 3; tap "Ahora no"; cap 3-solo
tap "En equipo"; cap 4-pregunta; tap "Toda la jornada"; cap 5-equipo; guardado equipo
tap "Conducción"; tap "Disponibilidad"; cap 6-acompanante; guardado fin
adb shell input swipe 700 2700 700 300 200; cap 7-abajo
tap "Modo prueba"; tap Entrar; tap "Conducción"; tap "+4 h"; tap "En equipo"; tap "Toda la jornada"; tap "Disponibilidad"; tap "+15 min"; sleep 7; cap 8-prueba-equipo
adb logcat -d -b crash > prueba/fallos.txt
