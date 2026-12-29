# Quitar lo que sobra, sin cambiar nombres: asi los fallos se entienden.
-dontobfuscate
-keep class es.tacografo.descansos.** { *; }
# La sincronizacion con el movil no se puede probar en el reloj virtual: se deja entera.
-keep class com.google.android.gms.wearable.** { *; }
