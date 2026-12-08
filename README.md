# AIO · Launcher All In One

Launcher para Windows con Juegos, Música, Cine, TV en vivo y Navegador, pensado para usarse con control, teclado o mouse.

- **Plan y decisiones:** [PLAN-AIO.md](PLAN-AIO.md)
- **Ilustraciones aprobadas:** `diseno/ilustraciones/` (copia del lienzo «AIO — Ilustraciones») con sus capturas en `diseno/referencias/`
- **Lista de revisión por pantalla:** [diseno/revision/README.md](diseno/revision/README.md)

## Base

AIO está hecho sobre [Nuvio Desktop](https://github.com/NuvioMedia/NuvioDesktop) (commit `61ffbf9`, 3 de diciembre de 2026). Cine es Nuvio sin pedir cuenta. AIO se publica bajo la misma licencia, GPL-3.0 (ver [LICENSE](LICENSE)). El README original de Nuvio está en [docs/NUVIO-README.md](docs/NUVIO-README.md).

## Instalador y portable

Cada cambio en `main` se compila en GitHub Actions (**AIO · Windows (instalador + portable)**). Al terminar, en la ejecución, sección **Artifacts**:

- `AIO-Windows-x64-instalador` (.msi)
- `AIO-Windows-x64-portable` (.zip)

Mientras no empiece el bloque 1, lo que se compila es Nuvio Desktop sin cambios: sirve para confirmar que la compilación en Windows funciona antes de tocar nada.
