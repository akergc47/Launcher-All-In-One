# Herramientas de diseño

Scripts para sacar referencias y medidas de las ilustraciones (`diseno/ilustraciones/*.dc.html`). Se corren desde la raíz del repo.

Requisitos: Python 3 con Playwright y Google Chrome; las letras Inter y Space Grotesk de `@fontsource` (`npm install @fontsource/inter@5 @fontsource/space-grotesk@5` dentro de `herramientas/diseno/`).

| Script | Qué hace |
| --- | --- |
| `dcmini.js` | Pequeño intérprete del formato de las ilustraciones (huecos `{{…}}`, `sc-for`, `sc-if`, eventos, `setState`). Solo para previsualizar; no es el visor real. |
| `render.py` | Captura una o varias ilustraciones: `python3 herramientas/diseno/render.py SALIDA archivo.dc.html … [--state '{"k":1}'] [--suffix __estado] [--dump CARPETA_MEDIDAS]`. |
| `dump.js` | Lo usa `render.py --dump`: guarda posición, tamaño y estilo calculado de cada elemento. |
| `extract.py` | Saca los textos de una ilustración, en orden. |
| `sounds.py` | Genera los 9 sonidos de inicio de juego con el código de `AjustesAnimInicio.dc.html`. |
| `gen_design.py` | Genera `tokens.json`, `estilos-base.css`, `animaciones.json` e `iconos/` a partir de `medidas/` y las ilustraciones. |
| `gear_path.txt` | Trazo del ícono de engrane usado en la barra de arriba. |
