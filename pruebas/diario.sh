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
g('bat',prov(hueco,'WATCH_BATTERY')); g('pas',prov(hueco,'STEP_COUNT')); g('pasg',prov(hueco,'STEP_COUNT','GOAL_PROGRESS'))
g('seis',prov(hueco,'WATCH_BATTERY').replace(V,'3457').replace(M,'6000')); g('diez',prov(hueco,'WATCH_BATTERY').replace(V,'6832').replace(M,'10000')); g('cuenta',prov(hueco,'WATCH_BATTERY').replace(V,'400').replace(M,'1003'))
g('pulso',hueco,lambda x:re.sub(r'(id="aguja" displayName="op_aguja" defaultValue=")0',r'\g<1>2',x))
P
for n in bat pas pasg seis diez cuenta pulso; do cp /tmp/$n.xml $X; hace $n; done
cp /tmp/orig.xml $X
