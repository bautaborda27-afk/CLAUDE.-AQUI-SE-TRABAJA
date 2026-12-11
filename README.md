# freno (Android)

App nativa para dejar de entrar a Instagram en automático.

- Cuando abrís una app frenada (Instagram, TikTok…) te tapa con una pantalla negra que pregunta **"¿estás seguro que querés entrar?"** y cuenta 10 segundos antes de dejarte contestar. Te muestra tu tarea más urgente: "tenés pendiente «X». ¿por qué no la estás haciendo?"
- Si entrás, a los 10 minutos te salta **"ya hace 10 minutos que estás en instagram. ¿vas a seguir perdiendo el tiempo?"**, con vibración y en voz alta. Se repite cada 10 minutos.
- Si salís de la app más de 1 minuto, la próxima vez te vuelve a frenar.
- Tus tareas ("mis cosas") quedan en el celu. La **agenda de trabajo** es una planilla de Google Sheets que comparte tu jefe: él agrega filas desde la app de Sheets y te aparecen en freno.
- En ajustes elegís qué apps frena, cuántos segundos espera y cada cuántos minutos te avisa.

## Compilar el APK

**Opción A, GitHub (sin instalar nada):** subí esta carpeta a un repo de GitHub. El workflow `.github/workflows/build.yml` compila solo. Después entrás a *Actions → Compilar APK → freno-apk* y descargás `app-debug.apk`.

**Opción B, Android Studio:** *File → Open* → esta carpeta → esperá que sincronice → *Build → Build App Bundle(s)/APK(s) → Build APK(s)*. El APK queda en `app/build/outputs/apk/debug/`.

## Instalar y activar

1. Pasá el `app-debug.apk` al celu y abrilo. Android te va a pedir permiso para instalar apps desconocidas: aceptá.
2. Abrí freno y tocá **activar el freno**. Te lleva a *Accesibilidad*: buscá freno (a veces está en "apps instaladas" o "servicios descargados") y activalo.
3. En Android 13 o más nuevo, si el interruptor aparece gris: andá a *Ajustes → Apps → freno → ⋮ (arriba a la derecha) → Permitir ajustes restringidos* y volvé a intentar.
4. Sacale la optimización de batería a freno (*Ajustes → Apps → freno → Batería → Sin restricciones*) para que el sistema no lo cierre.

## Agenda compartida con tu jefe

1. Creá una planilla en Google Sheets con estas columnas: `tarea | fecha | urgente | hecha`.
2. Compartila con tu jefe como **editor**. En "acceso general" poné **cualquier persona con el enlace: lector**, porque freno la lee sin iniciar sesión.
3. Copiá el link y pegalo en freno, en *ajustes → link de la planilla compartida*.
4. Él agrega una fila por tarea. La fecha puede ir como `24/12`. En "urgente" o "hecha" alcanza con poner `sí` o `x`. freno la actualiza cada vez que abrís la app y cada 15 minutos mientras usás las apps frenadas.

Las tareas de la agenda las marcás como hechas en tu celu. Si querés que tu jefe también lo vea, poné una `x` en la columna "hecha" de la planilla.
