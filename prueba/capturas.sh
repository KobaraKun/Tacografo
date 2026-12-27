set -x
P=es.tacografo.descansos; NOW=$(($(date +%s)*1000)); M=60000; H=3600000
adb install -r mobile/build/outputs/apk/debug/mobile-debug.apk
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell wm size 1440x3120; adb shell wm density 560
shot(){ adb shell am start -W -n $P/.MainActivity; sleep 5; adb exec-out screencap -p > prueba/$1.png; }
estado(){ adb shell am force-stop $P; echo "<?xml version='1.0' encoding='utf-8'?><map><string name=\"s\">$1</string><long name=\"v\" value=\"$NOW\" /></map>" > /tmp/e.xml
 adb push /tmp/e.xml /data/local/tmp/e.xml; adb shell chmod 644 /data/local/tmp/e.xml; adb shell "run-as $P mkdir -p shared_prefs"; adb shell "run-as $P cp /data/local/tmp/e.xml shared_prefs/estado.xml"; }
shot 1-inicio
A=$((NOW-130*M)); B=$((A-15*M))
estado "3:$((B-45*H-15*M));1:$B;0:$A;"; shot 2-conduccion
adb shell input swipe 700 2600 700 300 300; sleep 2; adb exec-out screencap -p > prueba/3-abajo.png
estado "3:$((NOW-60*H));0:$((NOW-10*H));3:$((NOW-6*H));0:$((NOW-5*H));3:$((NOW-50*M));"; shot 4-descanso
adb shell settings put system font_scale 1.3; estado "3:$((B-45*H));1:$B;0:$((NOW-280*M));"; shot 5-letra-grande
adb logcat -d -b crash > prueba/fallos.txt
