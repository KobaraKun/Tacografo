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
echo "<?xml version='1.0' encoding='utf-8'?><map><string name=\"s\">3:$((NOW-60*H));0:$((NOW-10*H));3:$((NOW-6*H));0:$((NOW-5*H));3:$((NOW-50*M));</string><long name=\"v\" value=\"$NOW\" /></map>" > /tmp/e.xml
adb push /tmp/e.xml /data/local/tmp/e.xml; adb shell chmod 644 /data/local/tmp/e.xml; adb shell "run-as $P mkdir -p shared_prefs"; adb shell "run-as $P cp /data/local/tmp/e.xml shared_prefs/estado.xml"
adb shell am start -W -n $P/.MainActivity; sleep 5; cap 1-descanso; guardado antes
abajo; cap 2-abajo; tap "Modo prueba"; tap Entrar; cap 3-prueba-vacia
tap "Conducción"; tap "+4 h"; cap 4-prueba-4h; tap "Descanso"; tap "+1 h"; cap 5-prueba-pausa; guardado durante
adb shell dumpsys notification --noredact | grep -E "android.title=|android.text=" >> prueba/pasos.txt
adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity; sleep 3; tap Salir; cap 6-salir; guardado despues
abajo; tap "Borrar todo y empezar de cero"; tap Borrar; cap 7-borrado; guardado borrado
adb shell settings put system font_scale 1.3; sleep 3; tap "Conducción"; cap 8-letra-grande
adb logcat -d -b crash > prueba/fallos.txt
