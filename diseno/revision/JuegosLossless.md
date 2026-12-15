# Lossless Scaling por juego (perfiles)

- Archivo de la ilustración: `JuegosLossless.dc.html` · página «Juegos» · 1440×1000
- Referencia: `diseno/referencias/JuegosLossless.png`
- Medidas de cada elemento: `diseno/medidas/JuegosLossless.json`

## Textos y elementos (en orden)

- [x] Lossless Scaling para este juego Crea el perfil una vez dentro de Lossless Scaling con el nombre del juego. AIO solo lo activa al abrir el juego.
- [x] Activar al abrir el juego
- [x] Lossless Scaling es de pago en Steam. AIO solo lo usa si ya está instalado. Los ajustes de abajo son recomendaciones de guías y foros de usuarios; pueden variar según tu versión y tu GPU.
- [x] Requisitos antes de activar 1 El juego debe estar en modo ventana o sin bordes. No funciona con pantalla completa exclusiva. 2 Cierra overlays como Steam, Discord, grabación de pantalla, GPU o RTSS. Pueden causar parpadeos o pantalla negra. 3 El atajo predeterminado de Lossless Scaling es Ctrl+Alt+S. Si lo cambiaste, AIO debe usar el mismo.
- [x] Perfil 1 · Más suavidad con generación de fotogramas Recomendado
- [x] Para juegos que ya corren estables y quieres ver más fotogramas por segundo. La resolución del juego se queda en la nativa de tu monitor.
- [x] Generación de fotogramas LSFG 3.1 (la versión más reciente), modo Fixed, X2
- [x] Escalado Off (solo generación de fotogramas)
- [x] Límite de FPS del juego La mitad de tu refresco. Ej.: 72 FPS en 144 Hz, 60 FPS en 120 Hz.
- [x] Sync Mode Off (permite tearing; reduce latencia)
- [x] Queue Target 0 o 1. Empieza en 1; prueba 0 si quieres menos latencia y no aparecen tirones.
- [x] Captura WGC en Windows 11 24H2 o superior. En versiones anteriores, DXGI.
- [x] 1 Pon el juego en ventana o sin bordes y limita sus FPS a la mitad del refresco. 2 En Lossless Scaling elige LSFG 3.1 y X2, ajusta lo de la tabla y guarda el perfil con el nombre exacto del juego. 3 Vuelve al juego y pulsa Ctrl+Alt+S. Revisa que el contador o el indicador aparezca antes de jugar.
- [x] Perfil 2 · Escalado para GPU limitada Para equipos justos
- [x] El juego se renderiza a menor resolución y Lossless Scaling lo amplía. Sube FPS sin cambiar la resolución de tu monitor.
- [x] Escalado LS1 o AMD FSR. LS1 suele verse más nítido; FSR puede rendir mejor en GPU modestas.
- [x] Modo de escalado Auto
- [x] Generación de fotogramas Off. Opcional: LSFG 3.1 Fixed X2 si aún faltan FPS.
- [x] Resolución del juego Menor que la de tu monitor. Ej.: 1080p en un monitor 1440p. Usa ventana.
- [x] 1 Pon el juego en ventana y baja su resolución a la de la tabla. 2 En Lossless Scaling elige LS1 (o FSR), modo Auto, y guarda el perfil con el nombre exacto del juego. 3 Pulsa Ctrl+Alt+S y revisa que el escalado esté activo antes de jugar.
- [x] Si el atajo no responde, revisa en Lossless Scaling que el perfil tenga el mismo nombre que el juego.
- [x] Volver
- [x] Listo
- [x] A Elegir B Atrás

## Comportamiento

- [ ] Navegación con control (cruceta, A, B, LB/RB, LT/RT) igual a las pistas de abajo — por probar en la PC (el control real XInput no se puede probar aquí)
- [ ] Navegación con teclado y mouse — sin prueba completa: AppAioTest.juegosConElTeclado cubre solo el teclado, no el mouse
- [ ] Animaciones y tiempos según `diseno/animaciones.json` — no verificado: la app no lee diseno/animaciones.json (solo lo usa gen_design.py)

