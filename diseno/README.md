# Diseño de AIO

Todo lo que hay aquí sale de las ilustraciones aprobadas (lienzo «AIO — Ilustraciones»). La app se construye con estos valores, no a ojo.

| Carpeta o archivo | Qué es |
| --- | --- |
| `ilustraciones/` | Las 64 pantallas tal como están en el lienzo (`.dc.html`) y su índice `canvas.json` (páginas, títulos, tamaños y notas). |
| `referencias/` | Captura de cada pantalla a 1440 px de ancho, y de cada estado interactivo (`Pantalla__estado.png`). Es contra lo que se compara la app. |
| `medidas/` | Por pantalla, cada elemento visible con posición, tamaño y estilo calculado (colores, degradados, redondeo, sombras, letra, opacidad, transformación, desenfoque, animación). Los íconos se nombran por su número en `iconos/`. |
| `tokens.json` | Colores, tamaños de letra, pesos, redondeos, sombras y desenfoques más usados, con cuántas veces aparece cada uno. |
| `estilos-base.css` | Las clases compartidas (`.btn`, `.ib`, `.chip`, `.card`, `.cov`, `.foc`, `.glass`, `.kbd`, …) en su versión más común. |
| `animaciones.json` | Todos los `@keyframes`, duraciones, curvas y transiciones, por pantalla. |
| `iconos/` | Los 115 íconos (SVG de trazo, 24×24). `index.html` muestra cada uno y en qué pantallas se usa. |
| `sonidos/` | Los 9 sonidos de «Animación al iniciar un juego», generados con el mismo código de la ilustración (WAV, 44.1 kHz). |
| `revision/` | Lista de revisión por pantalla: cada texto y botón en orden, más el comportamiento con control y teclado. |

Para regenerar todo después de cambiar una ilustración, ver `herramientas/diseno/LEEME.md`.
