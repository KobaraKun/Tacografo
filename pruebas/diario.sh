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
G=lambda x:x.replace('displayName="op_tam" defaultValue="0"','displayName="op_tam" defaultValue="1"')
g('bat',prov(hueco,'WATCH_BATTERY')); g('batg',prov(hueco,'WATCH_BATTERY'),G); g('pas',prov(hueco,'STEP_COUNT'))
g('grande',hueco,lambda x:G(x).replace('[STEP_COUNT]','4100'))
P
for n in bat batg pas grande; do cp /tmp/$n.xml $X; hace $n; done
cp /tmp/orig.xml $X

# el velocimetro del tacografo, con la bateria en la aguja solo para verla
Y=esferas/src/cuadro/res/raw/watchface.xml; cp $Y /tmp/oc.xml
for k in 0 1; do sed "s/primaryProvider=\"es.tacografo.descansos\/es.tacografo.descansos.Seguida\" primaryProviderType=\"RANGED_VALUE\" defaultSystemProvider=\"EMPTY\" defaultSystemProviderType=\"EMPTY\"/defaultSystemProvider=\"WATCH_BATTERY\" defaultSystemProviderType=\"RANGED_VALUE\"/; s/\(displayName=\"op_tam\" defaultValue=\"\)0/\1$k/" /tmp/oc.xml > $Y; gradle -q :esferas:assembleCuadroDebug; cp esferas/build/outputs/apk/cuadro/debug/*.apk /tmp/v/c$k.apk; done; cp /tmp/oc.xml $Y
