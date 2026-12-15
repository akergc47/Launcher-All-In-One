# Cine · Ajustes de Nuvio y 60 FPS con Lossless Scaling

- Archivo de la ilustración: `AjustesCine.dc.html` · página «Configuración» · 1440×1480
- Referencia: `diseno/referencias/AjustesCine.png`
- Medidas de cada elemento: `diseno/medidas/AjustesCine.json`

## Textos y elementos (en orden)

- [x] AIO
- [x] LB
- [x] Botón: Inicio
- [x] Botón: Juegos
- [x] Botón: Música
- [x] Botón: Cine
- [ ] Botón: TV en vivo — *pospuesto (TV en vivo)*
- [ ] Botón: Navegador — *pospuesto (Navegador)*
- [x] RB
- [x] Botón: Buscar
- [x] Botón: Notificaciones
- [x] Botón: Configuración
- [x] 82% 7:24 p. m.
- [x] Configuración
- [x] General
- [x] Juegos
- [x] Música
- [x] Cine
- [ ] TV en vivo — *pospuesto (TV en vivo)*
- [ ] Navegador — *pospuesto (Navegador)*
- [x] Multimedia
- [x] 60 FPS con Lossless Scaling
- [x] Reproducción
- [x] Reproductor
- [x] Selección de fuentes
- [x] A continuación
- [x] Saltar segmentos
- [x] Interfaz del reproductor
- [x] Audio
- [x] Subtítulos
- [x] Vídeo
- [x] Búfer y caché
- [x] P2P
- [x] Contenido y descubrimiento
- [x] Complementos
- [x] Plugins
- [x] Servidores multimedia (Plex, Jellyfin, Emby, Silo)
- [x] Servicios
- [x] Integraciones
- [x] Enriquecimiento TMDB
- [x] Calificaciones de MDBList
- [x] Servicios conectados (Debrid y TorBox)
- [x] Usenet
- [x] Seguimiento (Trakt)
- [x] Personalización
- [x] Diseño
- [x] Pantalla de inicio
- [x] Pantalla meta
- [x] Seguir viendo
- [x] Personalización de póster
- [x] Streams
- [x] Vista previa al enfocar
- [x] Sistema
- [x] Notificaciones
- [x] Avanzado
- [x] Acerca de Nuvio y licencias
- [x] Quitado de Nuvio Cuenta, Watch Party y Simkl. Apariencia, idioma y temas los maneja AIO en General. Las claves (MDBList, TMDB, Debrid) están en General › Claves de servicios.
- [x] 60 FPS con Lossless Scaling Configuración › Cine
- [x] Menú rápido
- [x] Mostrar «60 FPS (LS)» en el menú rápido Aparece en la fila Cine del menú rápido mientras ves una película o serie
- [x] Activar al empezar una película o serie AIO envía el atajo cuando el reproductor ya está en pantalla
- [x] Atajo de Lossless Scaling Debe ser el mismo que tienes en Lossless Scaling Ctrl + Alt + S
- [x] Destino de fotogramas
- [x] ✓ Duplicar (×2) Recomendado. 30 → 60 fps y 24 → 48 fps. Es lo que menos artefactos deja.
- [x] ×3 en monitores de 144 Hz 24 → 72 fps. Solo si tu monitor llega a 144 Hz.
- [x] Lossless Scaling multiplica los fotogramas: 60 fps exactos salen de contenido a 30 fps. Una película a 24 fps queda en 48 (×2) o 72 (×3).
- [x] Crea el perfil «Cine AIO» en Lossless Scaling (una sola vez)
- [x] 1 Lossless Scaling debe estar instalado (es de pago en Steam). AIO no lo instala ni crea el perfil. 2 Cine debe estar en ventana o sin bordes, nunca en pantalla completa exclusiva. AIO ya abre Cine sin bordes. 3 En Lossless Scaling crea un perfil llamado «Cine AIO» y elige el programa de AIO. 4 Generación de fotogramas: LSFG 1.1, modo Fixed, ×2. Usuarios de foros la recomiendan para películas y series porque el ritmo de cuadros es constante; LSFG 3 queda para juegos. 5 Escalado: Off. En video, el escalado da resultados irregulares según los reportes; aquí solo se generan fotogramas. 6 Captura: prueba WGC y DXGI y deja la que no parpadee. 7 Cierra overlays (Steam, Discord, grabación, RTSS). Un overlay encima puede cortar la generación de fotogramas. 8 Si al adelantar o cambiar de episodio se pierde el efecto, toca otra vez «60 FPS (LS)» en el menú rápido.
- [x] Probar con un video de muestra
- [x] Abrir Lossless Scaling
- [x] Menú rápido y Lossless Scaling juntos (sin probar)
- [x] Al abrir el menú rápido (Vista + Menú), AIO envía el atajo para pausar Lossless Scaling, así el menú no se deforma ni se genera encima. Al cerrarlo, lo reactiva. Puede verse un parpadeo breve al cambiar de estado. Vista + Menú lo atrapa AIO antes que Cine: el reproductor no recibe Menú (Episodios) ni Vista (Fuentes) cuando los pulsas juntos.
- [x] Configuración › Cine › 60 FPS › Probar
- [ ] A Elegir LT / RT General · Juegos · Música · Cine · TV · Navegador B Atrás — *pospuesto: la pista dice «· Cine» y no «· TV · Navegador»*

## Comportamiento

- [ ] Navegación con control (cruceta, A, B, LB/RB, LT/RT) igual a las pistas de abajo — *parcial: las pruebas cubren la página de 60 FPS (cruceta, guardar, menú); LB/RB y TV/Navegador, por probar en la PC*
- [ ] Navegación con teclado y mouse — *el teclado tiene prueba (navegación hasta el reproductor); el ratón, por probar en la PC*
- [ ] Animaciones y tiempos según `diseno/animaciones.json` — *no hay prueba de tiempos; por probar en la PC*

