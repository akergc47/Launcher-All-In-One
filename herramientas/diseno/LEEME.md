# Herramientas de diseño

Scripts para sacar referencias y medidas de las ilustraciones (`diseno/ilustraciones/*.dc.html`). Se corren desde la raíz del repo.

Requisitos: Python 3 con Playwright, NumPy y Pillow, y Google Chrome. `medir.py` usa las mismas letras que la app (`aio/src/desktopMain/resources/aio/fuentes`); `render.py` usa las de `@fontsource` (`npm install @fontsource/inter@5 @fontsource/space-grotesk@5` dentro de `herramientas/diseno/`), que miden exactamente igual.

| Script | Qué hace |
| --- | --- |
| `dcmini.js` | Pequeño intérprete del formato de las ilustraciones (huecos `{{…}}`, `sc-for`, `sc-if`, eventos, `setState`). Solo para previsualizar; no es el visor real. |
| `render.py` | Captura una o varias ilustraciones: `python3 herramientas/diseno/render.py SALIDA archivo.dc.html … [--state '{"k":1}'] [--suffix __estado] [--dump CARPETA_MEDIDAS]`. |
| `dump.js` | Lo usa `render.py --dump`: guarda posición, tamaño y estilo calculado de cada elemento. |
| `extract.py` | Saca los textos de una ilustración, en orden. |
| `sounds.py` | Genera los 9 sonidos de inicio de juego con el código de `AjustesAnimInicio.dc.html`. |
| `gen_design.py` | Genera `tokens.json`, `estilos-base.css`, `animaciones.json` e `iconos/` a partir de `medidas/` y las ilustraciones. |
| `gear_path.txt` | Trazo del ícono de engrane usado en la barra de arriba. |
| `gen_iconos_kotlin.py` | Convierte `diseno/iconos/*.svg` en `aio/.../ui/AioIconos.kt` (mismos trazos, grosor 2, puntas redondas). |
| `comparar.py` | Después de `./gradlew :aio:desktopTest`: pone lado a lado ilustración, app y mapa de diferencias en `build/aio-comparaciones/` y da la diferencia media y el % de píxeles distintos. |
| `medir.py` + `cajas.js` | Revisión con números: mide en Chrome dónde queda cada texto (línea base), ícono y componente de la ilustración y lo compara con lo que anotó la app (`build/aio-capturas/*.medidas.json`). `python3 herramientas/diseno/medir.py Main [Otra …]`. Sale con error si algo se mueve un píxel o más (tolerancias en el propio script). |

## Cómo se revisa una pantalla

1. `./gradlew :aio:desktopTest` captura cada pantalla de la app a densidad 1 (`build/aio-capturas/<Pantalla>.png`) y anota dónde quedó cada elemento.
2. `python3 herramientas/diseno/medir.py <Pantalla>` debe terminar en «0 fuera de 0.5 px · 0 de más». Mientras TV en vivo y Navegador estén pospuestos, las ilustraciones tienen dos íconos de más en la barra de arriba: `--sin-barra` deja la barra fuera de la comparación.
3. `python3 herramientas/diseno/comparar.py <Pantalla>` y revisar el mapa de diferencias: lo que queda debe ser solo el suavizado de las letras.

`./gradlew :aio:desktopTest -Paio.depurar=1` muestra en la consola lo que la app imprima para depurar.
