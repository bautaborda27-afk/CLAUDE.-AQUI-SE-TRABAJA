# Trazo

Prototipo de un lector de libros que se ilustran solos. Es una sola página (`index.html`) publicada como artefacto de Claude.

## Qué hace

1. **Subir**: abre PDF, EPUB, Word (.docx) y texto (.txt). Rechaza los archivos con candado anticopia.
2. **Elenco**: Claude lee el comienzo del libro y propone el aspecto de cada personaje. El lector lo corrige o usa la foto de su propio dibujo.
3. **Estilo**: acuarela, manga, cómic o lápiz, cantidad de imágenes y perfil chico.
4. **Leer**: los dibujos se generan por delante de donde va el lector, usando solo el texto hasta esa página.
5. **Pedir una escena**: se marca un párrafo y se paga con un crédito.
6. **Pagar**: 20 imágenes gratis por libro; el pago está simulado.
7. **Exportar**: EPUB o PDF armados en el dispositivo.

## Límites del prototipo

- Los dibujos son SVG hechos por Claude, no por un modelo de imágenes.
- El libro se guarda solo en el navegador (IndexedDB).
- Los PDF escaneados no se leen.
- Necesita las capacidades `sample` (con imágenes) y `downloads` del artefacto.
