P=es.tacografo.descansos; NOW=$(($(date +%s)*1000)); M=60000; H=3600000
adb shell settings put global hide_error_dialogs 1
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
est(){ echo "== $1" >> prueba/pasos.txt; adb shell dumpsys notification --noredact | grep -E "NotificationRecord\(|channel=NotificationChannel" | grep -A0 "es.tacografo" | sed "s/ *//" | cut -c1-210 >> prueba/pasos.txt; adb shell dumpsys vibrator_manager 2>/dev/null | grep -iE "es.tacografo" | tail -2 | cut -c1-300 >> prueba/pasos.txt; }
ring(){ echo "== $1 $(adb shell date +%T): servicio=$(adb shell dumpsys activity services es.tacografo.descansos | grep -c 'ServiceRecord.*Ring') sonando=$(adb shell dumpsys audio | grep 'USAGE_ALARM' | grep -c 'state:started') repite=$(adb shell dumpsys alarm | grep -c 'tag=.*REPETIR') notis=$(adb shell dumpsys notification --noredact | grep -oE 'pkg=es.tacografo.descansos user=[^ ]* id=[0-9]+' | grep -oE '[0-9]+$' | sort -u | tr '\n' ' ')" >> prueba/pasos.txt; }
ajustes(){ echo "<?xml version='1.0' encoding='utf-8'?><map><int name=\"segundos\" value=\"$1\" /><int name=\"cada\" value=\"$2\" /><int name=\"veces\" value=\"$3\" /></map>" > /tmp/a.xml; adb push /tmp/a.xml /data/local/tmp/a.xml; adb shell chmod 644 /data/local/tmp/a.xml; adb shell "run-as $P mkdir -p shared_prefs"; adb shell "run-as $P cp /data/local/tmp/a.xml shared_prefs/alarma.xml"; }
adb shell am force-stop $P; ajustes 15 1 3
poner "0:$(($(date +%s)*1000-3*H));"; adb shell input keyevent WAKEUP
abajo; toca "Ajustes de la alarma"; toca "Duración: 15"; cap 1-duracion; toca "Hasta que la pare"; cap 2-elegida; tap Probar; sleep 1; ring "probar, hasta que la pare"; sleep 17; ring "sigue a los 18 s"
adb shell input tap 780 564; sleep 2; ring "tras Posponer"; adb shell cmd statusbar expand-notifications; sleep 1; cap 3-pospuesta; adb shell cmd statusbar collapse
sleep 60; ring "vuelve al minuto"; adb shell input tap 377 564; sleep 2; ring "tras PARAR"; sleep 63; ring "no vuelve"
abajo; toca "Ajustes de la alarma"; tap Probar; sleep 7; adb shell cmd statusbar collapse; adb shell input swipe 700 1000 700 2700 200; adb shell input swipe 700 1000 700 2700 200; adb shell input swipe 700 1000 700 2700 200; sleep 2; cap 4-en-app
adb shell am force-stop $P; AHORA=$(($(date +%s)*1000)); poner "0:$((AHORA-3*H));3:$((AHORA-14*M-40000));"; adb shell input keyevent SLEEP; sleep 20; ring "bloqueado suena"; adb shell input tap 720 1600; sleep 2; ring "PARAR en pantalla de bloqueo"; cap 5-tras-parar
adb logcat -d -b crash | grep -A15 "es.tacografo" > prueba/fallos.txt
true
