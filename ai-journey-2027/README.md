# AI Journey 2027

App Android para seguir la preparación para estudiar Computer Science / IA en una universidad de Estados Unidos. Tiene un widget nativo donde se marcan las tareas del día desde la pantalla de inicio. Funciona sin conexión: no pide permiso de Internet, no usa servidores ni cuentas.

Kotlin · Jetpack Compose · Material 3 · Room · Jetpack Glance · Android 8.0 o posterior

## Instalarla en el teléfono

1. Pasá `ai-journey-2027.apk` al teléfono (cable, Drive, correo o lo que uses).
2. Abrilo. Android va a pedir permiso para instalar desde esa app: aceptalo solo para ella.
3. Si Play Protect avisa que no conoce al desarrollador, es porque la app no viene de Play Store. Elegí instalar igual.

### Poner el widget

- Desde la app: Inicio → engranaje → **Agregar widget compacto** o **Agregar widget grande**.
- O desde la pantalla de inicio: mantené presionado un espacio vacío → Widgets → AI Journey 2027.

Es un único widget con dos diseños. Para pasar de uno a otro, mantenelo presionado y arrastrá los bordes: con altura suficiente aparece el grande. Se puede tocar la casilla o cualquier parte de la fila. Tocar el encabezado abre la app.

## Preparar el entorno para modificarla

| Herramienta | Para qué | Dónde |
| --- | --- | --- |
| Android Studio (versión estable actual) | Editar, compilar y ejecutar. Ya incluye el JDK | https://developer.android.com/studio |
| Android SDK Platform 36 y Build-Tools 35 | Compilar | Android Studio → Settings → Languages & Frameworks → Android SDK |
| Git | Bajar el proyecto | https://git-scm.com |

Gradle, Kotlin y las bibliotecas se descargan solos la primera vez; hace falta Internet solo para eso.

1. Cloná el repositorio.
2. En Android Studio: **Open** y elegí la carpeta `ai-journey-2027`, no la raíz del repositorio.
3. Esperá a que termine la sincronización de Gradle.

Para ejecutarla en tu teléfono:

1. Ajustes → Acerca del teléfono → tocá siete veces **Número de compilación**.
2. Ajustes → Opciones para desarrolladores → activá **Depuración por USB**.
3. Conectá el cable, aceptá el aviso en el teléfono y presioná **Run** en Android Studio.

La versión de desarrollo se llama `com.aijourney.app.debug` y convive con la definitiva: cada una guarda sus propios datos.

### Desde la terminal

```bash
./gradlew :app:assembleDebug     # APK de desarrollo
./gradlew :app:assembleRelease   # APK optimizado
./gradlew test                   # todas las pruebas
```

Los APK quedan en `app/build/outputs/apk/`.

## Firma del APK

Android solo actualiza una app si la versión nueva está firmada con la misma clave. Si la perdés, hay que desinstalar la app (y con ella los datos) para instalar otra versión.

La clave no está en el repositorio. Para firmar, creá `keystore.properties` en esta carpeta:

```properties
storeFile=/ruta/completa/ai-journey-release.jks
storePassword=…
keyAlias=ai-journey
keyPassword=…
```

Git ignora ese archivo y los `.jks`. Sin él, `assembleRelease` firma con la clave de depuración de tu computadora.

## Cómo se calcula cada número

| Número | Cálculo |
| --- | --- |
| Hoy | Completadas de hoy ÷ tareas de hoy. Es el mismo en Inicio, Estadísticas y el widget |
| Esta semana (Inicio) | Completadas ÷ todas las tareas de lunes a domingo, incluidas las que faltan |
| Progreso anual | Completadas ÷ todas las tareas del plan hasta el 31/12/2027. Lo que hagas antes de 2027 también suma |
| Cumplimiento semanal y mensual | Completadas ÷ (completadas + incumplidas). Una tarea es incumplida recién cuando terminó su día |
| Racha | Días seguidos con al menos una tarea completada. Un día sin tareas programadas no la corta |
| Horas | Minutos reales si los cargaste; si no, la duración estimada. Las tareas sin duración no suman |

Marcar un objetivo como logrado no cambia el progreso anual: ese porcentaje sale solo de las tareas. Si agregás o quitás tareas, cambia el total del plan y por lo tanto el porcentaje.

Cada día guarda su propia copia de las tareas. Editar o eliminar una tarea no modifica los días anteriores.

## Rutina inicial

Todo se puede editar en **Mi rutina → Todas las tareas**.

| Tarea | Frecuencia | Duración |
| --- | --- | --- |
| Inglés | Todos los días | 40 min |
| Programación | Todos los días | Sin definir |
| Matemática | Martes y jueves | Sin definir |
| Proyecto IA | Miércoles y sábados | 90 min |

## Cambio de día

El widget se renueva a las 00:00 con una alarma exacta. También se actualiza al reiniciar el teléfono, al cambiar la hora o la zona horaria, al abrir la app y cada 30 minutos como respaldo.

Algunos fabricantes (Xiaomi, Huawei, Oppo, OnePlus, a veces Samsung) frenan las apps en segundo plano. Si el widget tarda en cambiar de día, poné la app en **Batería → Sin restricciones**.

## Límites conocidos

- Los datos están solo en el teléfono. Usá **Configuración → Guardar copia** antes de cambiarlo o desinstalar la app.
- No hay sincronización entre dispositivos ni recordatorios con notificaciones.
- Con más tareas de las que entran, la lista del widget se desplaza.
- En Android 8 a 11 la barra de progreso del widget usa los colores del sistema: esas versiones no dejan cambiarlos.
- Si se publicara en Play Store, Google pediría justificar el permiso de alarma exacta (`USE_EXACT_ALARM`).

## Estructura

```
core/   Cálculos sin Android: frecuencias, progreso, racha, cumplimiento
app/
  data/     Base de datos Room, repositorio, copia de seguridad
  widget/   Widget Glance, acción de marcar, cambio de día
  ui/       Pantallas en Compose
```

Las pruebas de `app` corren sin teléfono, con Robolectric. `WidgetEndToEndTest` toca las filas del widget y verifica la base de datos. `WidgetRenderTest` lo dibuja en versiones de Android de la 8 a la 16. `ScreensTest` y `WidgetRenderTest` dejan imágenes de cada pantalla en `app/build/screens`.

## Créditos

Íconos de [Lucide](https://lucide.dev), algunos derivados de Feather. Licencias ISC y MIT en [`licenses/lucide.txt`](licenses/lucide.txt).
