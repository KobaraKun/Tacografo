# compila variantes de la esfera de diario con datos puestos a mano, solo para mirarla
set -e; X=esferas/src/diario/res/raw/watchface.xml; cp $X /tmp/orig.xml; mkdir -p /tmp/v
hace() { gradle -q :esferas:assembleDiarioDebug; cp esferas/build/outputs/apk/diario/debug/*.apk /tmp/v/$1.apk; }
hace real
for k in 0; do
  A=$k; P=6164; C=8; T=14; [ $k = 4 ] && { A=0; P=0; C=6; T=-3; }; [ $k = 5 ] && { A=0; P=12345; C=2; T=21; }
  sed "s/\[STEP_COUNT\]/$P/g; s/\[HEART_RATE\]/78/g; s/\[WEATHER.IS_AVAILABLE\]/1 == 1/g; s/!\[WEATHER.IS_DAY\]/1 == 2/g; s/\[WEATHER.CONDITION\]/$C/g; s/\[WEATHER.TEMPERATURE\]/$T/g; s/\(id=\"aguja\" displayName=\"op_aguja\" defaultValue=\"\)0/\1$A/" /tmp/orig.xml > $X
  hace v$k
done
cp /tmp/orig.xml $X
python3 - <<'P'
s=open('/tmp/orig.xml').read()
i=s.index('<Complication type="EMPTY">'); j=s.index('</Complication>',i)+15
open('esferas/src/diario/res/raw/watchface.xml','w').write(s[:i]+s[j:])
P
hace sin
