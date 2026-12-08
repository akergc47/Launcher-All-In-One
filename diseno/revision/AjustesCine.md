# Cine · Ajustes de Nuvio y 60 FPS con Lossless Scaling

- Archivo de la ilustración: `AjustesCine.dc.html` · página «Configuración» · 1440×1480
- Referencia: `diseno/referencias/AjustesCine.png`
- Medidas de cada elemento: `diseno/medidas/AjustesCine.json`

## Textos y elementos (en orden)

- [ ] AIO
- [ ] LB
- [ ] Botón: Inicio
- [ ] Botón: Juegos
- [ ] Botón: Música
- [ ] Botón: Cine
- [ ] Botón: TV en vivo
- [ ] Botón: Navegador
- [ ] RB
- [ ] Botón: Buscar
- [ ] Botón: Notificaciones
- [ ] Botón: Configuración
- [ ] 82% 7:24 p. m.
- [ ] Configuración
- [ ] General
- [ ] Juegos
- [ ] Música
- [ ] Cine
- [ ] TV en vivo
- [ ] Navegador
- [ ] Multimedia
- [ ] 60 FPS con Lossless Scaling
- [ ] Reproducción
- [ ] Reproductor
- [ ] Selección de fuentes
- [ ] A continuación
- [ ] Saltar segmentos
- [ ] Interfaz del reproductor
- [ ] Audio
- [ ] Subtítulos
- [ ] Vídeo
- [ ] Búfer y caché
- [ ] P2P
- [ ] Contenido y descubrimiento
- [ ] Complementos
- [ ] Plugins
- [ ] Servidores multimedia (Plex, Jellyfin, Emby, Silo)
- [ ] Servicios
- [ ] Integraciones
- [ ] Enriquecimiento TMDB
- [ ] Calificaciones de MDBList
- [ ] Servicios conectados (Debrid y TorBox)
- [ ] Usenet
- [ ] Seguimiento (Trakt)
- [ ] Personalización
- [ ] Diseño
- [ ] Pantalla de inicio
- [ ] Pantalla meta
- [ ] Seguir viendo
- [ ] Personalización de póster
- [ ] Streams
- [ ] Vista previa al enfocar
- [ ] Sistema
- [ ] Notificaciones
- [ ] Avanzado
- [ ] Acerca de Nuvio y licencias
- [ ] Quitado de Nuvio Cuenta, Watch Party y Simkl. Apariencia, idioma y temas los maneja AIO en General. Las claves (MDBList, TMDB, Debrid) están en General › Claves de servicios.
- [ ] 60 FPS con Lossless Scaling Configuración › Cine
- [ ] Menú rápido
- [ ] Mostrar «60 FPS (LS)» en el menú rápido Aparece en la fila Cine del menú rápido mientras ves una película o serie
- [ ] Activar al empezar una película o serie AIO envía el atajo cuando el reproductor ya está en pantalla
- [ ] Atajo de Lossless Scaling Debe ser el mismo que tienes en Lossless Scaling Ctrl + Alt + S
- [ ] Destino de fotogramas
- [ ] ✓ Duplicar (×2) Recomendado. 30 → 60 fps y 24 → 48 fps. Es lo que menos artefactos deja.
- [ ] ×3 en monitores de 144 Hz 24 → 72 fps. Solo si tu monitor llega a 144 Hz.
- [ ] Lossless Scaling multiplica los fotogramas: 60 fps exactos salen de contenido a 30 fps. Una película a 24 fps queda en 48 (×2) o 72 (×3).
- [ ] Crea el perfil «Cine AIO» en Lossless Scaling (una sola vez)
- [ ] 1 Lossless Scaling debe estar instalado (es de pago en Steam). AIO no lo instala ni crea el perfil. 2 Cine debe estar en ventana o sin bordes, nunca en pantalla completa exclusiva. AIO ya abre Cine sin bordes. 3 En Lossless Scaling crea un perfil llamado «Cine AIO» y elige el programa de AIO. 4 Generación de fotogramas: LSFG 1.1, modo Fixed, ×2. Usuarios de foros la recomiendan para películas y series porque el ritmo de cuadros es constante; LSFG 3 queda para juegos. 5 Escalado: Off. En video, el escalado da resultados irregulares según los reportes; aquí solo se generan fotogramas. 6 Captura: prueba WGC y DXGI y deja la que no parpadee. 7 Cierra overlays (Steam, Discord, grabación, RTSS). Un overlay encima puede cortar la generación de fotogramas. 8 Si al adelantar o cambiar de episodio se pierde el efecto, toca otra vez «60 FPS (LS)» en el menú rápido.
- [ ] Probar con un video de muestra
- [ ] Abrir Lossless Scaling
- [ ] Menú rápido y Lossless Scaling juntos (sin probar)
- [ ] Al abrir el menú rápido (Vista + Menú), AIO envía el atajo para pausar Lossless Scaling, así el menú no se deforma ni se genera encima. Al cerrarlo, lo reactiva. Puede verse un parpadeo breve al cambiar de estado. Vista + Menú lo atrapa AIO antes que Cine: el reproductor no recibe Menú (Episodios) ni Vista (Fuentes) cuando los pulsas juntos.
- [ ] Configuración › Cine › 60 FPS › Probar
- [ ] A Elegir LT / RT General · Juegos · Música · Cine · TV · Navegador B Atrás

## Comportamiento

- [ ] Navegación con control (cruceta, A, B, LB/RB, LT/RT) igual a las pistas de abajo
- [ ] Navegación con teclado y mouse
- [ ] Animaciones y tiempos según `diseno/animaciones.json`

