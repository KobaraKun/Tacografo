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
poner(){ adb shell am force-stop $P; echo "<?xml version='1.0' encoding='utf-8'?><map><string name=\"s\">$1</string><long name=\"v\" value=\"$(($(date +%s)*1000))\" /></map>" > /tmp/e.xml
 adb push /tmp/e.xml /data/local/tmp/e.xml; adb shell chmod 644 /data/local/tmp/e.xml; adb shell "run-as $P mkdir -p shared_prefs"; adb shell "run-as $P cp /data/local/tmp/e.xml shared_prefs/estado.xml"; adb shell am start -W -n $P/.MainActivity; sleep 5; }
D=$((24*H)); N=$NOW
baja(){ adb shell input swipe 700 1900 700 1000 700; sleep 1; }
toca(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null; XY=$(python3 prueba/xy.py "$1"); echo "toca $1: $XY" >> prueba/pasos.txt; adb shell input tap $XY; sleep 2; }
poner "3:$((N-60*H));0:$((N-30*H));3:$((N-26*H));0:$((N-14*H));3:$((N-10*H-50*M));0:$((N-10*H));"
baja; cap 1-debe15; toca "Compensa antes"; cap 2-lista; toca "h del descanso"; cap 3-marcar; tap "Todavía no"
adb shell input keyevent BACK; sleep 1; adb shell am start -W -n $P/.MainActivity; sleep 2; abajo; adb shell input swipe 700 900 700 1700 600; sleep 1; toca "Posibles infracciones"; cap 4-infracciones
poner "0:$((N-34*H));3:$((N-30*H));"; baja; cap 5-reducido-en-curso
poner "3:$((N-9*D));0:$((N-9*D+30*H));3:$((N-9*D+34*H));0:$((N-9*D+46*H));3:$((N-5*H));"; baja; cap 6-descansando-con-deuda
poner "0:$((N-2*H));"; baja; cap 7-sin-datos
adb logcat -d -b crash > prueba/fallos.txt
