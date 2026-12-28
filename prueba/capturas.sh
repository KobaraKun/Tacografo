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
poner "3:$((N-9*D-30*H));0:$((N-9*D));3:$((N-9*D+310*M));0:$((N-8*D));3:$((N-8*D+4*H));1:$((N-7*D));3:$((N-7*D+16*H));0:$((N-6*D));3:$((N-6*D+4*H));0:$((N-3*H));3:$((N-50*M));"
cap 1-pausa-hecha; abajo; cap 2-semana; tap "Posibles infracciones"; cap 3-infracciones; tap Vale
tap "Compensación pendiente"; cap 4-compensacion; T=$(python3 -c "
import re;t=open('/tmp/u.xml').read()");adb shell uiautomator dump /sdcard/u.xml; adb pull /sdcard/u.xml /tmp/u.xml; adb shell input tap $(python3 -c "
import re;t=open('/tmp/u.xml').read();m=re.search(r'text=\"[^\"]*del descanso del[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',t);print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2)"); sleep 2; cap 5-marcar; tap "Ya está hecha"; cap 6-marcada
poner "0:$((N-2*H));"; adb shell pm revoke $P android.permission.POST_NOTIFICATIONS; sleep 2; adb shell am start -W -n $P/.MainActivity; sleep 4; adb shell input keyevent BACK; adb shell am start -W -n $P/.MainActivity; sleep 3; cap 7-avisos-apagados
adb logcat -d -b crash > prueba/fallos.txt
