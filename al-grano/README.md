# Al Grano

App para Android que graba reuniones y clases con la pantalla apagada, las transcribe y separa lo importante: qué hay que hacer, qué se decidió, qué conviene tener en cuenta. Las jodas quedan afuera.

## Qué hace

- **Graba en segundo plano** con la pantalla apagada o usando otra app. Se pausa, se marca un momento o se termina desde la notificación.
- **Transcribe** con quién habla y a qué hora.
- **Saca lo importante**: título, resumen, tareas (con responsable y fecha), decisiones, puntos a tener en cuenta y dudas. Muestra también qué dejó afuera, para que lo puedas controlar.
- **Junta lo pendiente** de todas las reuniones en la solapa "Para hacer".
- **Modo Clase**: resumen para estudiar, conceptos y preguntas de repaso.
- **Mapa mental** para ver con los dedos o exportar como imagen.
- **Documento para IA**: un Markdown con contexto, pensado para darle como fuente a ChatGPT, Claude, Gemini o NotebookLM. Con un toque largo en la lista se juntan varias fuentes en un solo documento.
- **Suma material**: PDF, Word, fotos, audios de WhatsApp, videos o texto pegado.

## Cómo está armada

Kotlin y Jetpack Compose, desde Android 8.

| Carpeta | Qué hay |
|---|---|
| `audio/` | El servicio que graba, el formato de audio y la conversión de archivos ajenos |
| `ia/` | La conexión con Gemini, las instrucciones que se le dan (`Instrucciones.kt`) y el trabajo en segundo plano |
| `datos/` | Cómo se guarda cada grabación en el teléfono |
| `exportar/` | El documento para IA, el PDF y el mapa mental |
| `ui/` | Las pantallas |

El audio se escribe al disco a medida que entra, en AAC sin contenedor. Si el teléfono se apaga de golpe, al abrir la app se rescata lo grabado.

Para transcribir se usa primero Gemini Flash-Lite, que tiene mucho más cupo gratis, y Flash para el análisis. Si un modelo se queda sin cupo pasa al siguiente, y si no queda ninguno reintenta más tarde.

## Compilar

Hace falta JDK 17 o más nuevo y el SDK de Android.

```
./gradlew :app:testDebugUnitTest   # pruebas
./gradlew :app:assembleRelease     # APK en app/build/outputs/apk/release
```

La firma no está en el repo porque es público. Para firmar, poné `algrano-firma.jks` y `firma.properties` en esta carpeta (`archivo=`, `alias=`, `clave=`). Hay que usar siempre la misma firma: con otra, Android obliga a desinstalar la app antes de actualizar, y eso borra las grabaciones.
