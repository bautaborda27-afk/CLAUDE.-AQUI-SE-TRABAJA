---
name: estilo-meli-in-english
description: Estilo de edición "Meli in English" para los reels de tips de inglés de Meli (talking head vertical 9:16). Usar cuando la usuaria pida editar un reel "con el estilo Meli in English", "como el último", "el estilo de lujo", o cualquier video nuevo de la carpeta "Meli - ingles - ig". Lujo y profesional; lo importante llamativo y el resto sutil; el video SIEMPRE a pantalla completa.
---

# Estilo de edición "Meli in English"

Referencia aprobada: **"3 frases para ganar tiempo"** (dic 2026).
- Video final: `videos-editados/3-frases-ganar-tiempo-lujo-v3.mp4`
- En Drive: "Videos editados" › "3 frases para ganar tiempo - editado lujo.mp4"

La plantilla que lo generó está en `plantilla/` (ver "Cómo reutilizarla").

## Reglas que pidió la usuaria (no negociables)

1. **Editor profesional, acabado de lujo.** Ni chillón (nada de mayúsculas condensadas tipo Anton, etiquetas rojas/naranjas inclinadas, grano o zooms bruscos por todos lados), ni todo sutil (lo rechazó por "muy poco profesional").
2. **Jerarquía: lo importante, llamativo; el resto, sutil.**
3. **El video se ve SIEMPRE completo, a pantalla completa.** Nunca achicarlo dentro de un marco o ventana sobre un fondo desenfocado (esa versión fue rechazada: "se tiene que ver todo el video").
4. **El audio tiene que ir perfecto con la imagen** (sin desfase de labios).

## Lenguaje visual

**Paleta:** marfil `#F4EEE4` (texto), dorado champagne `#DDBF86` / `#E9CB8C`, negro cálido para los fondos.

**Tipografías:**
- Cormorant Garamond 600 normal/itálica y 500 itálica: frases en inglés, títulos.
- Manrope 400/600: subtítulos en español, traducciones, etiquetas.
- Las fuentes están en `plantilla/assets/fonts`.

**Dorado con brillo:** la palabra clave va con un gradiente dorado (background-clip:text) y un brillo que la recorre una vez (animar `backgroundPosition` de 100% a 0%).

### Lo LLAMATIVO (tarjeta de vidrio)

Va en los momentos clave: gancho, cada frase, ejemplos, repaso y llamado a la acción.

- **Tarjeta:**
  - Vidrio oscuro: gradiente rgba(28,22,15,.80) → rgba(12,10,8,.90).
  - Filete dorado de 1.5px, radio 30px, sombra suave, blur 16px.
  - Centrada a la altura del pecho, con el **borde inferior en y=1248**, que es el límite de la zona segura de Reels.
  - Nunca tapa la cara ni el mentón.
- **Punch-in:**
  - Mientras hay tarjeta, el video hace un acercamiento de **1.11× anclado abajo**, así la cara sube y deja lugar.
  - Entra 0.25 s antes que la tarjeta.
  - Fuera de las tarjetas, alternar 1.0× / 1.06× en cada corte, para disimular los saltos.
- **Gancho (desde el cuadro 0, sirve de portada):**
  - Kicker "— INGLÉS PARA LA VIDA REAL —": Manrope 600, 28px, tracking .3em, dorado.
  - Título grande en serif, 132px, con el número en dorado (ej. "**3** frases").
  - Subtítulo en itálica, 72px (ej. "para ganar tiempo").
- **Frase clave ("hero"):**
  - La frase en inglés en Cormorant itálica 98px, con la **última palabra en dorado**.
  - Abajo, una línea dorada que se dibuja.
  - Debajo, la traducción en Manrope 34px, que aparece cuando ella la dice.
  - Las palabras entran una por una (stagger 0.09, fade, blur y subida).
- **Ejemplos tipo diálogo:**
  - La pregunta "— What do you want to eat?" (itálica, 54px).
  - La respuesta "— Let me think…" (itálica, 60px, dorado).
  - La traducción chica en Manrope 28px.
  - Cada línea aparece sincronizada con lo que dice.
- **Etiqueta de capítulo** arriba de la cabeza (top 300px): una píldora "FRASE **01** / 03" con el número en dorado, mientras dura ese bloque.
- **Repaso:** lista "01 / 02 / 03", con los números en Manrope dorado y las frases en itálica 46px, más una línea final en dorado (ej. "para ordenar tus ideas").
- **CTA final:** un ícono de guardar que se dibuja, "Guardá este video" en itálica 84px y una bajada en Manrope 30px. El último cuadro queda congelado unos 2.6 s.

### Lo SUTIL (resto del video)

- **Subtítulos:**
  - Van en el mismo lugar que las tarjetas: bottom 680px.
  - Manrope 600, 46px, sobre una píldora oscura semitransparente rgba(12,10,8,.52). Hace falta porque usa musculosa blanca.
  - Máximo unas 4 palabras o 24 caracteres por grupo.
  - Las palabras en inglés van en Cormorant itálica 60px y unas pocas palabras clave en dorado.
  - Se ocultan mientras hay tarjeta.
- **Color:** corrección cálida y suave, más una viñeta leve:
  `eq=contrast=1.07:saturation=1.07:gamma=0.98,colorbalance=rs=0.02:bs=-0.03:rm=0.025:bm=-0.025:rh=0.015:bh=-0.02,vignette=angle=0.42`
- **Degradé arriba:** un degradé oscuro muy leve para que se lea la etiqueta.
- **Sonido:** sin música. SFX suaves solo cuando entra algo importante: whoosh antes de cada frase, shimmer al aparecer el dorado, tick en cada línea de diálogo. Los .wav están en `plantilla/sfx`.

## Animación

- **Entradas:** GSAP con `expo.out`, de 0.45 a 0.6 s, con fade + blur(12px→0) + subida de 40px + escala .96→1.
- **Salidas:** 0.28 s con `power2.in`.
- Nada rebota ni gira.

## Corte y audio

- **Transcripción:** faster-whisper medium en español, con timestamps por palabra.
- **Corte de silencios:** se corta en pausas de más de 0.40 s, dejando 0.10 s antes y 0.18 s después de cada frase.
- **Revisar a mano lo que Whisper escribe mal:** voseo (querés, estudiás), "dame".
- **Sincronía:** todo corte se redondea a **cuadros exactos (1/30 s)**. La voz se corta por muestra exacta desde el original (atrim con la misma duración en cuadros), no del concat de video. Si no, se acumula desfase (antes llegó a 0.3 s).
  - Verificarlo correlacionando el audio final contra cada pieza: el desfase tiene que dar menos de 10 ms y ser constante.
- **Cadena de voz:** `highpass=f=80,afftdn=nr=8,acompressor=threshold=-20dB:ratio=2.5,loudnorm=I=-15`. La mezcla final con los SFX va a -14 LUFS.
- **Clips HDR del iPhone (HLG):** pasarlos a SDR con zscale + tonemap=hable.

## Zona segura de Reels

Todo el texto va entre y=288 y y=1248 (Instagram tapa el 35% de abajo). Verificar con `hyperframes check --safe-zone reels`.

## Cómo reutilizarla

1. Bajar los clips de "Videos sin editar", normalizarlos a 1080x1920 30 fps y transcribirlos.
2. Copiar `plantilla/` y adaptar `build_v3.py`:
   - fuentes/clips y rangos en `load(...)`
   - correcciones de Whisper
   - búsqueda de las frases con `T([...])` y `Tend([...])`
   - textos de `hero(...)`, `example(...)`, repaso y CTA
   - listas `EN` y `GOLD`
3. Ejecutar `python3 -I build_v3.py`. Genera el proyecto HyperFrames (index.html, base.mp4, voice.wav, sfx.json).
4. `hyperframes check --safe-zone reels`, luego snapshots para revisar que ninguna tarjeta tape la cara, y después `hyperframes render -q delivery`.
5. `mix3.py` mezcla la voz con los SFX. Después se muxea con el render y se verifica la sincronía.
6. Para Drive (límite de unos 7 MB del conector): HEVC en 2 pasadas, 1080x1920, 620k de video + 64k AAC (`-tag:v hvc1`). La versión en calidad completa queda en el repo para que la usuaria la suba.
