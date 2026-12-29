# compila variantes de la esfera de diario con datos puestos a mano, solo para mirarla
set -e; X=esferas/src/diario/res/raw/watchface.xml; cp $X /tmp/orig.xml; mkdir -p /tmp/v
hace() { gradle -q :esferas:assembleDiarioDebug; cp esferas/build/outputs/apk/diario/debug/*.apk /tmp/v/$1.apk; }
hace real
python3 - <<'P'
import re
o=open('/tmp/orig.xml').read()
i=o.index('slotId="3"'); j=o.index('</ComplicationSlot>',i); hueco=o[i:j]
def g(n,h,resto=lambda x:x): open(f'/tmp/{n}.xml','w').write(resto(o[:i]+h+o[j:]))
def prov(h,p,t='RANGED_VALUE'): return h.replace('defaultSystemProvider="EMPTY" defaultSystemProviderType="EMPTY"',f'defaultSystemProvider="{p}" defaultSystemProviderType="{t}"')
V,M='[COMPLICATION.RANGED_VALUE_VALUE]','[COMPLICATION.RANGED_VALUE_MAX]'
F=lambda x:x.replace('displayName="op_aguja" defaultValue="0"','displayName="op_aguja" defaultValue="4"').replace('[HOUR_0_11]','6').replace('[MINUTE]','23').replace('[STEP_COUNT]','6832')
O=lambda x:x.replace('displayName="op_reposo" defaultValue="TRUE"','displayName="op_reposo" defaultValue="FALSE"')
g('rel',hueco,F); g('reloff',hueco,lambda x:O(F(x))); g('relbat',prov(hueco,'WATCH_BATTERY'),F); g('pas',hueco,lambda x:x.replace('[STEP_COUNT]','6832')); g('pasoff',hueco,lambda x:O(x.replace('[STEP_COUNT]','6832')))
g('rel2',hueco,lambda x:x.replace('displayName="op_aguja" defaultValue="0"','displayName="op_aguja" defaultValue="4"').replace('[HOUR_0_11]','3').replace('[MINUTE]','45').replace('displayName="op_color" defaultValue="0"','displayName="op_color" defaultValue="2"').replace('displayName="op_fondo" defaultValue="0"','displayName="op_fondo" defaultValue="4"'))
P
for n in rel reloff relbat pas pasoff rel2; do cp /tmp/$n.xml $X; hace $n; done
cp /tmp/orig.xml $X

