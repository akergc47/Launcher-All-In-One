# AIO · Launcher All In One — plan de construcción

Este archivo es la referencia para construir AIO sin perder nada entre conversaciones. Si algo aquí choca con las ilustraciones, mandan las ilustraciones.

- **Ilustraciones aprobadas:** lienzo «AIO — Ilustraciones» (https://claude.ai/artifact/KRrCFHbNjJCchHkY9uvWYs). Copia exacta en `diseno/ilustraciones/` (64 pantallas + `canvas.json`).
- **Base de código:** Nuvio Desktop (https://github.com/NuvioMedia/NuvioDesktop), commit `61ffbf9` del 3 de diciembre de 2026, licencia GPL-3.0. AIO también es GPL-3.0 y el repo es público.
- **Repo anterior:** `akergc47/AIO-Launcher`. No se usa como base. Solo se copian de ahí los motores indicados en «Qué se reutiliza».

## Decisiones (7 de diciembre de 2026)

1. **Inicio:** los 7 estilos (A Consola de fábrica, B Escritorio, C Mosaico, D Panel, E Carrusel 3D, F Minimal, G Columnas) muestran los últimos juegos en fila, «Seguir viendo» (Cine) y «Última canción» (Música). Los dos espacios se mueven, cambian de tamaño o se quitan desde el editor de temas (pestaña Elementos).
2. **Temas:** los 12 temas (Verde/Xbox Series, Toque/Switch, Gran Pantalla/Steam Big Picture, Solo logo, Vitrina vertical, Biblioteca de escritorio/Steam, Lateral oscuro/Hydra, Ola azul/PS4, Sesenta y cuatro/N64, Cubo/GameCube, Canales/Wii, Cuchillas/Xbox 360) cambian el Inicio. Juegos abre directo en su Biblioteca. Aurora (PS5, `InicioTema.dc.html`) se quitó a pedido del usuario (diciembre de 2026). Por eso, en el asistente (bloque 3) el paso «Hazlo tuyo» muestra Verde, Toque, Gran Pantalla, Solo logo y Vitrina con «Ver los 12 temas», y «¡Todo listo!» dice el tema elegido (Verde por defecto) en lugar de Aurora.
3. **Descubrir:** filtro de precio (Gratis, hasta $200, $200–$500, $500–$1,000, más de $1,000, En oferta), «Recién estrenados» y «Próximos estrenos», además de los filtros que ya estaban.
4. **Precios:** en pesos mexicanos, de Steam, GOG, Fanatical y Humble (no Eneba, Instant Gaming ni Kinguin).
5. **Cine sin Simkl.** Se quedan Trakt (opcional), Debrid y TorBox. Sin cuenta de Nuvio, sin Watch Party y sin perfiles con inicio de sesión.
6. **Engrane** en la barra de arriba de todas las secciones; abre Configuración y se marca con el color principal mientras estás ahí.
7. **Cine con pestañas arriba (LT/RT),** como en las pantallas, no barra lateral.
8. **Base:** Nuvio Desktop más reciente; de la app anterior solo los motores (ver abajo). Todo lo visual se hace nuevo desde las ilustraciones.
9. **Repo nuevo:** «Launcher All In One».
10. **Claves:** Configuración › General › Claves de servicios, con pasos y página de cada clave (`AjustesClaves.dc.html`).

Extra: en Música, «Liberar espacio» también borra solo las letras.

**Páginas de Configuración sin ilustración (diciembre de 2026).** Se hacen con las mismas filas que las páginas dibujadas y solo con ajustes que ya funcionan:
- General › Carpetas y almacenamiento: abrir cada carpeta, límite de la caché de portadas (100 MB a 2 GB) y Liberar espacio (las portadas elegidas nunca se borran).
- Juegos › Tiendas y cuentas: las tiendas como en el paso 5 del primer inicio; una apagada no se busca y sus juegos se esconden. Buscar al iniciar, «Agregar mis apps como juegos» (programas instalados que parecen juegos) y Buscar ahora. Claves de Steam y SteamGridDB.
- Juegos › Mientras juegas: AIO se detiene y va a la bandeja al abrir un juego, vuelve al cerrar el último, y el atajo de Lossless Scaling (se presiona la combinación; Esc cancela, Retroceso vuelve a Ctrl+Alt+S).
- Juegos › Estadísticas y calificaciones: contar horas, calificaciones de la comunidad (Steam y GOG en segundo plano; OpenCritic con clave al abrir cada juego) y cuánto dura cada juego (HowLongToBeat).

**Amigos de Steam (diciembre de 2026).** Con la clave de Steam Web API y la cuenta que abrió Steam en la PC: la lista de amigos y quién está en línea (cada 10 minutos), y la biblioteca de cada amigo con sus horas (cada 12 horas, hasta 100 amigos; solo los que la tienen pública). Se ven en las portadas de la Biblioteca y de Descubrir, en «Amigos que lo tienen» de la página del juego y en el Inicio Panel (amigos en línea y quién juega lo que vas a continuar). «Tu semana» del Panel sale de tus sesiones. Epic, EA y Xbox no tienen una forma pública de ver amigos.

**Inicio y salvapantallas (29 de diciembre de 2026, etapa 33).** Los lienzos que editó el usuario están en `diseno/lienzos-usuario/` y mandan sobre las ilustraciones. El Inicio tiene dos temas con los mismos datos y filtros: Órbita (`InicioCarrusel`) y Brasa (`InicioConsola`). Inicio, Biblioteca, Descubrir, Descargas y Estadísticas son una sola fila de pestañas que se recorre con LB y RB (`app/PestanasDeAio.kt`). El salvapantallas mezcla películas, series, juegos y música (`salvapantallas/Eleccion.kt`).

**Buscar en Cine (29 de diciembre de 2026, etapa 34).** Manda `diseno/lienzos-usuario/CineBuscarPropuesta.dc.html` sobre la ilustración `CineBuscar`: teclado, recientes y filtros a la izquierda y los resultados siempre a la vista a la derecha (`cine/BuscarCine.kt`, `cine/FiltrosBuscar.kt`). X pasa de un lado al otro, Y lleva a los filtros y Vista abre «Más opciones». Las dos columnas usan `zona`, `par` y `centros` de `FilaFoco`. El género y la calificación se leen de cada título solo al filtrar (`MotorCine.conDatos`), porque la búsqueda de los complementos no los trae.

**Tamaño de la interfaz (29 de diciembre de 2026, etapa 35).** AIO se sigue dibujando a 1440 × 810 dp y escalando a la ventana, pero la escala se multiplica por un factor (`factorDeInterfaz` en `app/AppAio.kt`): Normal 1, Compacto 0.85, Muy compacto 0.72 y Automático según el escalado de Windows (150 % o más, 1; entre 110 y 150 %, 0.92; hasta 110 %, 0.82). Con menos de 1 el lienzo mide más de 1440 × 810 dp: ninguna pantalla debe suponer ese tamaño, sino medir el espacio que tiene. El salvapantallas usa siempre la escala normal. En las pruebas Automático equivale a Normal, salvo con `EstadoAio.escaladoDePrueba`.

**Resaltado que se desliza (29 de diciembre de 2026, etapa 36).** Las barras de pestañas usan `FilaDePestanas` e `IndicadorPestanas` (`shell/IndicadorPestanas.kt`): el acomodo cambia de una vez y solo se anima el dibujo (240 ms), sin componer ni medir en cada cuadro. No se anima al entrar a una pantalla, solo al cambiar, y con `LocalAnimacionesVivas` en false queda en su lugar de una vez. El Inicio y Juegos son pantallas distintas y comparten su indicador con `LocalIndicadorJuegos`, que pone `SeccionActual`. Si las pestañas no caben, la fila se corre para dejar a la vista la elegida. Una barra nueva debe usar estas piezas.

**Juego en curso (29 de diciembre de 2026, etapa 37).** `app/ModoJuego.kt` decide cuándo AIO se aparta y cuándo vuelve; lo que le hace a la PC está en `AccionesModoJuego` (las pruebas ponen una falsa). Al abrirse un juego: se cierra Cine, se pausa la música (ajuste), la pantalla deja de componerse, la ventana se minimiza y se quita de la barra de tareas, sale el ícono de la bandeja y se suelta la memoria. Reglas para lo que se agregue:
- Todo lo que se repita solo (un `while` con `delay`, una lista que se baja de una en una) llama a `Jugando.esperar()` en cada vuelta.
- Lo que una pantalla deba recordar al volver de un juego va en su estado (`EstadoAio`, `EstadoJuegos`…), no en un `remember`: la pantalla se arma otra vez.
- Un adorno que no para usa `cicloInfinito`, que se detiene solo tapado, sin animaciones o tras un minuto sin tocar AIO (`Reposo`).
- No cuentan como juego los programas propios abiertos fuera de AIO ni lo que ya corría al abrirla: AIO no volvería nunca.
- La música ya no «sigue» al abrir un juego: se pausa y sigue al volver, salvo que se apague en Mientras juegas.

## Cómo se garantiza que la app sea igual a las ilustraciones

1. **Referencias medidas.** `diseno/referencias/` tiene la captura de cada pantalla a 1440 px de ancho (y de cada estado interactivo). `diseno/medidas/` tiene, por pantalla, cada elemento con su posición, tamaño, color, fondo, degradado, redondeo, sombra, letra (familia, tamaño, peso, interlineado, espaciado), opacidad, transformación, desenfoque y animación. Se construye con esos números, no a ojo.
2. **Sistema de diseño único.** `diseno/tokens.json` (colores, tamaños, pesos, redondeos, sombras más usados), `diseno/estilos-base.css` (las clases compartidas: `.btn`, `.ib`, `.chip`, `.card`, `.cov`, `.foc`, `.glass`, `.kbd`, etc.) y `diseno/animaciones.json` (todos los `@keyframes`, duraciones y curvas). Se traducen una sola vez a Kotlin (`AioColors`, `AioType`, `AioShapes`, `Modifier.glass()`, `Modifier.focusRing()`, componentes `AioButton`, `AioChip`, `AioCover`, `AioKbd`…) y todas las pantallas los usan.
3. **Íconos y sonidos de las propias pantallas.** `diseno/iconos/` (115 íconos SVG; `index.html` muestra dónde se usa cada uno) se convierten a `ImageVector`. `diseno/sonidos/` tiene los 9 sonidos de «Animación al iniciar un juego» generados con el mismo código de la ilustración.
4. **Letras:** Inter (300–800) y Space Grotesk (500, 700), incluidas en la app (licencia OFL).
5. **Comparación automática.** Cada pantalla de Compose se renderiza sin ventana (`ImageComposeScene` a 1440×810 o al alto de su ilustración) y se compara con su referencia: imagen lado a lado + mapa de diferencias + porcentaje. Las animaciones se comparan con videos lado a lado. Una pantalla no pasa hasta que coincide; se publica una página con todas las comparaciones para revisarla sin compilar.
6. **Lista de revisión.** `diseno/revision/` tiene una lista por pantalla con cada texto y botón en orden (3 071 casillas) más el comportamiento con control y teclado.
7. **Compilación en Windows solo al cerrar cada bloque.** Antes se compila todo aquí, incluida la parte de Windows, para que GitHub Actions no falle.

`herramientas/diseno/` tiene los scripts que generaron todo esto (`render.py` + `dcmini.js` previsualizan una ilustración sin el visor; `dump.js` saca las medidas; `sounds.py` genera los sonidos; `gen_design.py` genera tokens, íconos y animaciones). Si cambia una ilustración, se vuelven a correr.

## Bloques de construcción

Cada bloque termina con: comparaciones aprobadas, lista de revisión marcada, compilación verde en GitHub Actions y prueba en la PC con una lista corta.

1. **Base, barra, Inicio y temas.** Ventana sin bordes a pantalla completa, modo Big Picture / escritorio (cambia solo al conectar o soltar el control), barra de arriba (AIO, LB/RB, secciones, buscar, notificaciones, engrane, estado, perfil), navegación con control y teclado, 7 estilos de Inicio, 13 temas, editor de temas, Configuración › General › Apariencia y efectos (Liquid Glass, Desenfoque, Transparente, Sólido; intensidad; tinte) y Claves de servicios.
2. **Juegos.** Biblioteca con filtros y amigos, ficha del juego (con sus animaciones: portada, corazón, banda sonora que baja), Descubrir y sus filtros, ficha de descarga, otras fuentes estilo Hydra, descargas, estadísticas, agregar app y editar datos, Lossless Scaling por juego, animaciones al iniciar (9) y Configuración › Juegos.
3. **Menús y primer inicio.** Menú principal (Guía), avisos y centro de notificaciones, controles (DualSense, Xbox, Joy-Con, Legion Go), teclado en pantalla, asistente de 8 pasos, video de inicio y sus ajustes.
4. **Cine.** Nuvio dentro de AIO con las pantallas de Cine (Inicio, Buscar, Biblioteca, Colecciones, Descargas, Complementos, Ficha, Fuentes, Reproductor y 60 FPS con Lossless Scaling) y Configuración › Cine con todos los ajustes de Nuvio.
5. **Música.** Inicio, álbum y menú de clic derecho, buscar (también por letra), letras sincronizadas (4 estilos), mini reproductor, Big Picture, ajustes (calidad, liberar espacio por canción, álbum, artista, playlist, letras o todo).
6. **TV en vivo y Navegador (pospuesto: fuera de la app por ahora; sus diseños se conservan).** Canales y guía, deportes, mis listas M3U/Xtream, Navegador (solo modo escritorio), bajar videos de inicio desde el navegador, y sus ajustes.

## Arquitectura

- **Kotlin Multiplatform + Compose Multiplatform (escritorio, JVM).** Se compila con JDK 25 como Nuvio. Paquete propio `com.aio` dentro de `composeApp/src/desktopMain`; Nuvio queda en `com.nuvio.app` y se usa como librería de Cine.
- **Cine:** se reutilizan los repositorios, modelos y el reproductor de Nuvio (complementos Stremio, plugins, colecciones JSON, servidores Plex/Jellyfin/Emby, Debrid/TorBox, Usenet, Trakt, MDBList, TMDB, descargas, mpv). Las pantallas se dibujan con el sistema de diseño de AIO siguiendo `Cine*.dc.html`. En Windows, la interfaz del reproductor de Nuvio es HTML sobre WebView2 (`resources/player-ui`): ahí está el reproductor de AIO, hecho como el de la app de Apple TV (NuvioTVOS): la página decide el enfoque, los paneles y los botones, y AIO solo le pasa los del control (`ReproductorAio`, `MejorasReproductor`). Se prueba y se fotografía en Chrome con `herramientas/reproductor/probar.py`. Se desactivan en la interfaz: cuenta, perfiles con inicio de sesión, membresía, Watch Party y Simkl.
- **Control:** XInput (Xbox, Legion Go) y HID/SDL para DualSense y Joy-Con; batería cada minuto y al conectar o desconectar.
- **Funciones de Windows:** energía (suspender, bloquear, reiniciar, apagar, cerrar sesión), envío del atajo de Lossless Scaling (SendInput).

## Qué se reutiliza del repo anterior (`akergc47/AIO-Launcher`)

Solo motores, revisados y adaptados; nada de su interfaz:

- (Pospuesto) TV en vivo: `features/iptv` (listas M3U/Xtream, guía XMLTV, favoritos) y `features/sports` (deportes del día con sus fuentes).
- Música: `features/youtube` (motor de YouTube Music, biblioteca).
- Juegos: `features/games` (detección de Steam, Epic, GOG, Xbox, EA, Ubisoft, Amazon, Battle.net y ejecutables propios).

## Datos y servicios

- **Juegos instalados y horas:** archivos locales de cada tienda (Steam sin iniciar sesión; Epic con inicio de sesión para horas).
- **Portadas:** SteamGridDB (clave gratuita), en todos los formatos; animadas en WebP ligero.
- **Amigos de Steam y sus horas:** Steam Web API (clave gratuita + perfil). Epic y EA no ofrecen una forma pública.
- **Catálogo de Descubrir:** fuentes JSON del usuario (formato Hydra) + IGDB (clave gratuita de Twitch) para géneros, modo de juego, sagas, fechas y próximos estrenos.
- **Precios en pesos:** Steam (precio de México) y las demás tiendas con servicios públicos de precios (GOG, Fanatical, Humble).
- **Calificaciones:** Steam, GOG, OpenCritic (clave opcional).
- **Descargas de juegos:** fuentes JSON que agrega el usuario (AIO no trae ninguna), magnet/HTTP y TorBox, Real-Debrid o AllDebrid.
- **Música:** YouTube Music; descarga en Opus ~130 kbps sin recomprimir (~3.4 MB por canción de 3:30); letras sincronizadas guardadas junto a cada canción.
- **Cine:** complementos y plugins que agrega el usuario (la primera vez se ofrece Cinemeta).

## Reglas de reproducción

- Al abrir una película o serie, la música se pausa y guarda su lugar.
- Al abrir un juego se cierra la película o serie y se pausa la música (que sigue al volver; se puede apagar en Mientras juegas).
- Si Cine está en imagen en imagen y pones música, Cine se pausa; al pausar la música, Cine sigue solo.
- La música de fondo de cada juego se pausa cuando escuchas música, ves Cine, o abres un juego; tu música siempre tiene prioridad.

## Entrega

- Instalador MSI y versión portable (.zip con `AIO.exe`; datos en `AIOData` junto al programa) por GitHub Actions en cada cambio a `main` (`.github/workflows/aio-windows.yml`).
- Mientras no empiece el bloque 1, el flujo compila Nuvio Desktop sin cambios, para confirmar que la compilación en Windows funciona antes de tocar nada.

## Detalles de la compilación

- `libmpv-2.dll` (Windows) está en Git LFS en Nuvio. El repo de AIO guarda solo el puntero; el flujo la baja fija del commit base de Nuvio y revisa su sha256 antes de compilar.
- El puente del reproductor de Windows (`player_bridge.dll`, WebView2 + libmpv) se compila en el propio flujo con el SDK de WebView2 (NuGet), como hace Nuvio.
- Se quitaron los flujos de Nuvio (Android, iOS, publicación de releases, bots de issues); AIO solo compila Windows.
- Trakt necesita una app propia registrada en trakt.tv (gratis). Su Client ID y Client Secret se guardan como secretos del repo `TRAKT_CLIENT_ID` y `TRAKT_CLIENT_SECRET` (Settings › Secrets and variables › Actions). Sin ellos la app compila igual y solo falta Trakt. Supabase, Sentry y la cuenta de Nuvio no se usan.

## Para continuar en una conversación nueva

1. Pega la liga del lienzo y la de este repo.
2. Pide: «Lee `PLAN-AIO.md` del repo Launcher-All-In-One y empieza el bloque 1».
3. Para compilar y comparar pantallas, el entorno de código necesita acceso a internet para todos los dominios (Maven Central, Google Maven y el portal de plugins de Gradle). En claude.ai se cambia en Configuración › Capacidades (en planes de equipo, el administrador lo cambia en la configuración de la organización). El cambio se aplica en conversaciones nuevas.
