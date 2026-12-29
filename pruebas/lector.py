import subprocess, time
P='es.tacografo.descansos'
def adb(*a,t=200):
    r=subprocess.run(['adb',*a],capture_output=True,timeout=t); return (r.stdout+r.stderr).decode(errors='replace')
def sh(c): return adb('shell',c)
time.sleep(15); print(adb('install','-r','-g','mobile/build/outputs/apk/debug/mobile-debug.apk'))
sh('svc power stayon true; input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard'); sh('logcat -G 8M')
for f in ('cuadrante-a.jpg','cuadrante-b.jpg'):
    adb('push',f'pruebas/{f}','/data/local/tmp/'+f); print(sh(f'chmod 644 /data/local/tmp/{f}; run-as {P} mkdir -p files; run-as {P} cp /data/local/tmp/{f} files/{f}'))
    print(sh(f'am start -S -W -n {P}/.PruebaLector --es f {f} --es n ADRIAN,Bruno,mateo,CARLOS,PABLO,NICO,IVAN'))
    for _ in range(18):
        time.sleep(5)
        if f'== {f}' in sh('logcat -d -s LECTOR') or 'NULO' in sh('logcat -d -s LECTOR'): break
    time.sleep(2)
print(sh('logcat -d -v raw -s LECTOR')); print(sh('logcat -d -s AndroidRuntime:E ActivityManager:I tflite:* native:*')[-1500:]); c=adb('logcat','-d','-b','crash'); print('cierres',P in c,c[-1500:] if P in c else '')
print(subprocess.run('ls -l mobile/build/outputs/apk/debug; unzip -lv mobile/build/outputs/apk/debug/mobile-debug.apk | sort -k3 -n -r | head -12; grep -c CctBackendFactory mobile/build/intermediates/merged_manifests/debug/*/AndroidManifest.xml mobile/build/intermediates/merged_manifest/debug/*/AndroidManifest.xml',shell=True,capture_output=True,text=True).stdout)
