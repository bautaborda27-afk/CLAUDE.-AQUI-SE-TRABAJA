# Chayil · Diseños de precios y promos

Placas de precio para Instagram (4:5, 1080×1350, exportadas al doble: 2160×2700) y una lista de precios en formato historia (9:16).
Copia en Drive: carpeta **"Diseños precios - Chayil"** dentro de "fotos chayil".

## Marca usada
| Elemento | Valor |
|---|---|
| Verde salvia (fondo) | `#8FA286` · claro `#A8B59D` · profundo `#566A4E` |
| Crema (texto, precio) | `#F5F1DE` |
| Dorado (acento) | `#C9A96A` |
| Logo | `brand/logo_*.png`, recortado del logo original (crema, dorado y verde, fondo transparente) |
| Títulos y precio | Playfair Display Italic (números rectos, como en los posters de promo) |
| Etiquetas | Montserrat, mayúsculas espaciadas |
| Dirección | Cormorant Garamond, con números antiguos como en la tarjeta del logo |

## Placas
| # | Producto | Precio | Visual |
|---|---|---|---|
| 01 | Coca-Cola | $8.000 | foto DSC_0085 |
| 02 | Cerveza (litro o Corona) | $7.000 | foto DSC_0064 |
| 03 | Coca-Cola chica | $5.000 | ilustración (no hay foto) |
| 04 | Pizza muzzarella | $13.000 | foto DSC_0081 (provisoria: la pizza tiene jamón) |
| 05 | Pizza especial | $15.000 | foto DSC_0086 |
| 06 | Granadina | $1.000 | ilustración (no hay foto) |
| 07 | Bicilíndrico | $3.000 c/u | foto DSC_0072 (supuse que son los arrollados de pan con salchicha) |
| 08 | Licuado | $10.000 | ilustración (no hay foto) |
| 09 | Tostado | $11.000 | foto DSC_0077 |
| 10 | Jarra de limonada (menta y jengibre) | $12.000 | ilustración (no hay foto) |
| 00 | Lista de precios (historia) | todos | tipográfica |

## Promos (`promos/`)
Posters 4:5 (1080×1350, exportados a 2160×2700) con el estilo de los posters de referencia: pared verde salvia, mesa, logo grande, título en Playfair cursiva, precio en píldora crema y píldora con borde.
**Todos los productos son recortes de las fotos originales del Drive.** Lo único dibujado es la pared, la mesa y las sombras.

| Archivo | Promo | Precio | Fotos usadas |
|---|---|---|---|
| promo-family | 4 tostados + Coca-Cola + cerveza 1,25 L | $48.000 | Coca DSC_0085 · tostados DSC_0075 y DSC_0077 |
| promo-1 | 4 bicilíndricos + Coca-Cola de vidrio | $16.000 | DSC_0085 · DSC_0064 |
| promo-2 | 2 bicilíndricos + Coca-Cola | $12.000 | DSC_0085 · DSC_0072 |
| promo-3 | 6 bicilíndricos + cerveza o Coca-Cola | $24.000 | Corona DSC_0063 · plato y frasco DSC_0063 · DSC_0072 |
| promo-4 | 2 tostados + gaseosa de vidrio | $25.000 | DSC_0085 · DSC_0075 |
| promo-5 | Pizza especial + 2 latas Santa Fe | $20.000 | latas DSC_0097 y DSC_0099 · pizza DSC_0086 |
| promo-6 | Pizza mozzarella + gaseosa de vidrio | $18.000 | DSC_0085 · pizza DSC_0081 |
| promo-7 | Pizza especial + cerveza | $20.000 | Corona DSC_0063 · pizza DSC_0086 |

Decisiones y pendientes:
- No hay ninguna foto con la botella de Coca-Cola entera (todas cortan el cuello). Para no inventar el pico, la botella sale del borde superior del poster, y la base queda tapada por la comida.
- La única cerveza fotografiada es la Corona chica (330 cc). Por eso la Family no muestra cerveza: el texto dice "1,25 L" y una Corona sería engañosa. Con una foto de esa cerveza se puede sumar.
- La pizza de la promo 6 es la misma foto provisoria de la placa de muzzarella (tiene jamón): no hay foto de una muzzarella sola.
- No pasaron días ni horarios, así que la píldora con borde lleva la dirección. Se cambia con `"tag"` en `promos.json`.

Regenerar:
```
python3 src/promos/extract.py <carpeta con los recortes hi_XXXX.png>   # solo si cambian las fotos
python3 src/promos/promos.py              # todas (o: python3 src/promos/promos.py promo-3)
```
Textos, precios y posición de cada producto están en `src/promos/promos.json`.
Los recortes listos para usar están en `src/promos/items/`.

## Regenerar las placas de precios
```
python3 src/build.py            # todas las placas (o: python3 src/build.py 09-tostado)
python3 src/menu.py             # historia con la lista de precios
```
Precios, textos, foto y encuadre de cada placa están en `src/products.json`
(`cx`/`cy` = centro del recorte 0..1, `zoom`). Para pasar una placa ilustrada a foto:
borrar `"illus"` y poner `"photo": "DSC_XXXX.jpg"`, con la foto en `fotos/`.

## Revisión del Drive "fotos chayil"
La carpeta tiene 103 JPG + 42 RAW (.NEF, que son duplicados de DSC_0066 a DSC_0107, todos del café). No hay videos.

**No son de Chayil (vistas):** DSC_0001 (escritorio con PC), DSC_0006, 0009, 0010, 0016 (retratos de un chico en una habitación), DSC_0019 (cartel "AXIS").
**Descartable:** DSC_0044, una foto movida, sin contenido.

**No se pudieron abrir** (pesan más de 10 MB, el límite de descarga del conector). Las agrupé por la hora de la toma:
- Seguramente NO son de Chayil, porque son de la misma sesión que las de arriba:
  DSC_0002, 0003, 0004 (25/11, como la 0001) y DSC_0005, 0007, 0008, 0011–0015, 0017, 0018 (3/12, 23:25–23:31, entre la 0006 y la 0019).
- Dudosas: DSC_0020–0024 (4/12, 00:15), sacadas entre la sesión del cartel y la del café.
- Casi seguro de Chayil, porque están en medio de la sesión del café: DSC_0051, 0057, 0076, 0089, 0090, 0092–0096, 0105, 0107.

Todo lo demás (DSC_0025 en adelante) es de Chayil: frascos de grisines, carteles, individuales, picada, Corona con arrollados, tostados, pizzas, salón y personal.
