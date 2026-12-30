set -e
sed -i 's#https://github.com/KobaraKun/Tacografo/releases/latest/download/#http://10.0.2.2:8000/#' shared/java/es/tacografo/descansos/Update.java
sed -i 's#<application #<application android:usesCleartextTraffic="true" #' mobile/src/main/AndroidManifest.xml
I=mobile/src/main/java/es/tacografo/descansos/Installer.java; cp $I /tmp/nuevo.java
hace() { sed -i "s/^        versionCode.*/        versionCode $1/" mobile/build.gradle; gradle -q :mobile:assembleDebug; cp mobile/build/outputs/apk/debug/*.apk v$1.apk; }
cp pruebas/InstallerViejo.txt $I; sed -i 's#<receiver android:name=".Installer$Result" android:exported="false"/>#<!--RES-->#' mobile/src/main/AndroidManifest.xml; hace 1100
cp /tmp/nuevo.java $I; sed -i 's#<!--RES-->#<receiver android:name=".Installer$Result" android:exported="false"/>#' mobile/src/main/AndroidManifest.xml; hace 1101; hace 1102; hace 1103
