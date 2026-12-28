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
sonido(){ echo "== $1" >> prueba/pasos.txt; adb shell dumpsys package es.tacografo.descansos | grep -m1 "userId=" >> prueba/pasos.txt; adb shell dumpsys audio | grep -E "^- mode|Ringer mode|mode \(external\)|USAGE_ALARM.*(event|player)|player piid.*ALARM|requestAudioFocus.*ALARM|event:(started|released)" | tail -8 | cut -c1-230 >> prueba/pasos.txt; }
adb shell cmd notification set_dnd off; adb shell media volume --stream 4 --set 5 >/dev/null
adb shell cmd audio set-ringer-mode SILENT >> prueba/pasos.txt 2>&1
AHORA=$(($(date +%s)*1000)); poner "0:$((AHORA-3*H));3:$((AHORA-14*M-20000));"; cap 1-descanso
adb shell input keyevent SLEEP; sleep 45; est "15 min bloqueado"; sonido "15 min"
adb shell input keyevent WAKEUP; adb shell wm dismiss-keyguard; sleep 2; adb shell cmd statusbar expand-notifications; sleep 2; cap 2-separadas; adb shell cmd statusbar collapse
adb shell media volume --stream 4 --set 0 >/dev/null; sleep 2; adb shell am start -W -n $P/.MainActivity; sleep 3; cap 3-volumen-cero
adb logcat -d -b crash | grep -A15 "es.tacografo" > prueba/fallos.txt
true
