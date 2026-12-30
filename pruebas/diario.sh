# compila variantes de la esfera de diario con datos puestos a mano, solo para mirarla
set -e; X=esferas/src/diario/res/raw/watchface.xml; cp $X /tmp/orig.xml; mkdir -p /tmp/v
hace() { gradle -q :esferas:assembleDiarioDebug; cp esferas/build/outputs/apk/diario/debug/*.apk /tmp/v/$1.apk; }
hace real
python3 - <<'P'
o=open('/tmp/orig.xml').read()
F=lambda k,x:x.replace('displayName="op_aguja" defaultValue="0"','displayName="op_aguja" defaultValue="4"').replace('displayName="op_barra" defaultValue="0"',f'displayName="op_barra" defaultValue="{k}"').replace('[HOUR_0_11]','6').replace('[MINUTE]','23').replace('[STEP_COUNT]','6832')
for k in range(5): open(f'/tmp/b{k}.xml','w').write(F(k,o))
open('/tmp/b5.xml','w').write(F(2,o).replace('displayName="op_color" defaultValue="0"','displayName="op_color" defaultValue="2"'))
open('/tmp/b6.xml','w').write(o.replace('[STEP_COUNT]','6832').replace('displayName="op_barra" defaultValue="0"','displayName="op_barra" defaultValue="3"'))
open('/tmp/b7.xml','w').write(o.replace('[STEP_COUNT]','6832'))
P
for n in b0 b1 b2 b3 b4 b5 b6 b7; do cp /tmp/$n.xml $X; hace $n; done
cp /tmp/orig.xml $X
