# Al Grano

App para Android que graba reuniones y clases con la pantalla apagada, las transcribe y separa lo importante: qué hay que hacer, qué se decidió, qué conviene tener en cuenta. Las jodas quedan afuera.

**Todo pasa adentro del teléfono.** La IA se baja una sola vez (3,2 GB) y después anda en modo avión: sin cuentas, sin claves y sin mandar el audio a ningún lado.

## Qué hace

- **Graba en segundo plano** con la pantalla apagada o usando otra app. Se pausa, se marca un momento o se termina desde la notificación.
- **Transcribe** y reconoce cuántas personas hablan y cuándo. Con un toque, "Persona 2" pasa a tener nombre.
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
| `ia/` | La IA local: bajarla, escuchar (`Oido`), separar voces (`Voces`), entender (`Mente`), las preguntas que se le hacen (`Instrucciones`) y el trabajo en segundo plano |
| `datos/` | Cómo se guarda cada grabación en el teléfono |
| `exportar/` | El documento para IA, el PDF y el mapa mental |
| `ui/` | Las pantallas |

El audio se escribe al disco a medida que entra, en AAC sin contenedor. Si el teléfono se apaga de golpe, al abrir la app se rescata lo grabado.

### La IA

| Para qué | Modelo | Licencia |
|---|---|---|
| Pasar voz a texto | [Parakeet Ultra 0.6B](https://huggingface.co/moondream/parakeet-ultra), de Moondream sobre el Parakeet de NVIDIA, [convertido](https://huggingface.co/csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-ultra-int8) a int8 | CC BY 4.0 |
| Reconocer voces | [WeSpeaker ResNet34-LM](https://github.com/wenet-e2e/wespeaker) | CC BY 4.0 |
| Entender y resumir | [Gemma 4 E2B](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm), de Google | Apache 2.0 |

Corren con [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) y [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM), los dos Apache 2.0. Nunca se cargan los dos motores a la vez, y si empieza una grabación se sueltan enseguida.

- El audio se corta en los momentos callados, en pedazos de 12 a 24 segundos. Con pedazos más largos el modelo de voz se pasa al inglés.
- Gemma lee la charla de a unos 10 minutos y contesta preguntas de a una, con el formato de la respuesta obligado. Cada respuesta queda anotada: si Android corta la app, sigue desde ahí.
- Lo que un modelo chico hace mal lo resuelve el código (`Repasos.kt`): no repetir tareas, calcular qué día es "el viernes", aprovechar una respuesta cortada.
- Los archivos están fijados a una versión y se verifican con SHA-256 (`Motores.kt`).

Hace falta un teléfono de 64 bits, unos 5 GB libres y, para el resumen, 6 GB de RAM o más.

## Compilar

Hace falta JDK 17 o más nuevo y el SDK de Android.

```
./gradlew :app:testDebugUnitTest   # pruebas
./gradlew :app:assembleRelease     # APK en app/build/outputs/apk/release
```

`PruebaReal` corre el camino completo en la compu con los modelos de verdad. Adentro explica cómo.

La firma no está en el repo porque es público. Para firmar, poné `algrano-firma.jks` y `firma.properties` en esta carpeta (`archivo=`, `alias=`, `clave=`). Hay que usar siempre la misma firma: con otra, Android obliga a desinstalar la app antes de actualizar, y eso borra las grabaciones.
