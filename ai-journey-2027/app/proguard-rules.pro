# Glance crea estas clases por nombre y guarda esos nombres entre versiones: si R8 los
# cambiara, los widgets ya colocados dejarían de actualizarse después de instalar una
# versión nueva.
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { <init>(...); }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { <init>(...); }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(...); }
