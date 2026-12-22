# Lista de revisión por pantalla

Cada pantalla de la app se compara con su ilustración (captura a 1440 px de ancho) y con esta lista. Una pantalla está lista cuando la captura coincide y cada casilla está marcada.


## Listas que quedaron obsoletas (etapa 1 de las correcciones, diciembre de 2026)

AIO ya no tiene temas, estilos de Inicio ni modo Big Picture / escritorio: el único Inicio es el Carrusel, la app siempre se ve como antes en Big Picture y Música solo tiene la variante de Big Picture. Estas listas (y sus ilustraciones en `diseno/ilustraciones`, que no se borran) describen cosas que ya no existen o que cambiaron; no se deben usar para dar una pantalla por lista:

- Sin pantalla en la app: [Main](Main.md) (Inicio Consola), [InicioEscritorio](InicioEscritorio.md), [InicioMosaico](InicioMosaico.md), [InicioPanel](InicioPanel.md), [InicioMinimal](InicioMinimal.md), [InicioColumnas](InicioColumnas.md), los tres de «Temas de juegos» (TemasJuegos, TemasMas, [EditorTema](EditorTema.md)) y [PrimerInicioInicio](PrimerInicioInicio.md).
- Cambiadas: [PrimerInicioBienvenida](PrimerInicioBienvenida.md) (ya no pregunta cómo se usa), [PrimerInicioColor](PrimerInicioColor.md) (solo color y fondo; el asistente es de 7 pasos y todos los pasos de después cambiaron de número), [PrimerInicioControl](PrimerInicioControl.md) (sin «Modo Big Picture»), [MenuRapido](MenuRapido.md) y [MenuPrincipal](MenuPrincipal.md) (sin Big Picture ni modo escritorio), [Notificaciones](Notificaciones.md) (sin avisos de Música ni de Cine), [AjustesSonidos](AjustesSonidos.md) (sin «Sonido del tema», «Al pulsar Jugar» ni la lista de sonidos; queda «Cristal»).
- Música: [MusicaInicio](MusicaInicio.md), [MusicaAlbum](MusicaAlbum.md), [MusicaBuscar](MusicaBuscar.md), [MusicaLetras](MusicaLetras.md), [MusicaBigPicture](MusicaBigPicture.md) y la del mini reproductor son del diseño que se quitó por completo. Música tiene ahora dos estilos (Tarjetas y Barra) sin ilustración: sus capturas son `build/aio-capturas/Musica_<Estilo>_<Pantalla>[_1610].png` y se revisan a ojo.
- Ya estaban quitadas: TV en vivo y Navegador.

## Cambios de la etapa 3 (entrada y mando, diciembre de 2026)

La combinación que abre el menú rápido ya se elige en Configuración › Juegos › Menú rápido (Vista + Menú, Mantener Vista, L3 + R3 o LB + RB + Abajo), así que lo que dicen [MenuRapido](MenuRapido.md), [AjustesJuegos](AjustesJuegos.md), [PrimerInicioControl](PrimerInicioControl.md) y las pistas con «Vista + Menú» es solo la combinación de fábrica. El volumen y el brillo del menú rápido se ajustan con el control (A entra, ←/→ cambian, A o B salen) y L3 y R3 mantenidos (mini reproductor de Música, imagen en imagen de Cine) y B mantenido para salir del reproductor no están en ninguna ilustración: no hay casilla que marcar para ellos, se revisan con las pruebas.

## Cambios de la etapa 4 (Juegos, diciembre de 2026)

Las ilustraciones de Juegos no se tocaron (siguen con la barra de aplicación de antes: la app sube todo 50 px; `medir.py` lo compara así, ver `BARRA_VIEJA`). Lo que cambió a propósito y deja obsoletas estas casillas:

- [JuegosDescubrir](JuegosDescubrir.md) y [JuegosDescubrirFiltros](JuegosDescubrirFiltros.md): 7 columnas (no 6), 10 filas por página y más al bajar; sin los tamaños S/M/L; un botón «Orden» con un menú plano (Recién agregados a las fuentes, Recién estrenados, Más populares, Precio, A–Z) en lugar de LT/RT; el panel de filtros es plano (sin vidrio), sin Saga, sin «Solo tiendas», sin OpenCritic ni los pesos «más fuentes/peso» como orden; las pistas cambian (LB·RB Orden, LT·RT Pestañas).
- [JuegosBiblioteca](JuegosBiblioteca.md): el panel «Filtrar y ordenar» ahora se llama «Filtros», es plano y ya no tiene el grupo «Ordenar por» (el orden va en su menú plano del botón de orden; LB/RB lo cambian); pestañas con los glifos LT/RT.
- [JuegosFicha](JuegosFicha.md) y [JuegosDescargaDescubrir](JuegosDescargaDescubrir.md): la misma barra de pestañas que Biblioteca/Descubrir/Descargas (una sola, 60 px, fondo sólido) con «Juego anterior / siguiente» (LB/RB) a la derecha; el héroe empieza debajo de la barra; en la descarga la ruta «Descubrir / nombre» y el botón de volver ya no están (B vuelve) y el panel «Filtrar por fuente» es plano.
- [AjustesJuegos](AjustesJuegos.md) (Rendimiento en juego): fila nueva «Ruta de Lossless Scaling» con «Buscar».

## Cambios de la etapa 7a (Cine, diciembre de 2026)

- Cine ya no sigue sus ilustraciones: manda la app NuvioTVOS (Apple TV) y el video del usuario. Quedaron obsoletas [CineInicio](CineInicio.md), [CineFicha](CineFicha.md), [CineFuentes](CineFuentes.md), [CineBuscar](CineBuscar.md) y [CineBiblioteca](CineBiblioteca.md). [CineColecciones](CineColecciones.md), [CineDescargas](CineDescargas.md) y [CineComplementos](CineComplementos.md) siguen valiendo para lo de dentro, pero ya no son pestañas (son páginas con su título arriba y sin la fila de pestañas ni el riel). [CineReproductor](CineReproductor.md) cambió en la etapa 7b.
- Pantallas sin ilustración, revisadas a ojo contra los cuadros del video y las medidas de su código, en 16:9 y 16:10 (`-1610`): `CineInicio`, `CineInicioAbierto`, `CineInicioColeccion`, `CineInicioPestanas`, `CineFicha`, `CineFichaEpisodios`, `CineFichaReparto`, `CineFichaMas`, `CineFichaPelicula`, `CinePersona`, `CineCompania`, `CineCarpeta`, `CineBuscar`, `CineDescubrir`, `CineBuscarResultados`, `CineBiblioteca`, `CineCalendario`, `CineCalendarioDia`, `CineCalendarioLista`, `CineFuentes`, `CineMenu`.
- [InicioCarrusel](InicioCarrusel.md): arriba a la derecha sale la serie que está por estrenarse (`InicioAvisoHoy`, `InicioAvisoHoyVuelta`, `InicioAvisoDosDias`, `InicioAvisoEnfocado`), que no está en la ilustración.

## Cambios de la etapa 7b (el reproductor de Cine, diciembre de 2026)

- [CineReproductor](CineReproductor.md) quedó obsoleta: el reproductor es ahora el de la app de Apple TV (NuvioTVOS), con sus controles, paneles, Ajustes a pantalla completa y panel de abajo. Del diseño anterior solo queda el menú rápido (Vista + Menú).
- Se revisa a ojo contra los cuadros del video del usuario. Las capturas las hace `python3 herramientas/reproductor/probar.py --fotos` con la página de verdad en Chrome, en 16:9 y 16:10 (`build/aio-capturas/Reproductor_*.png` y `-1610`), y `--pruebas` recorre cada panel con el control, el teclado y el mouse.
- Fuentes (`CineFuentes`, `CineFuentesNuevas`, `CineFuentesBuscando`, `CineFuentesPreparando`) se volvió a hacer igual que el selector del video.
- [AjustesCine](AjustesCine.md): filas nuevas en Reproductor, Interfaz, Audio, Subtítulos y Vídeo que no están en su ilustración.

## Inicio

- [ ] [Inicio · A: Consola (predeterminado)](Main.md) — 21 de 39 casillas sin marcar
- [ ] [Inicio · B: Escritorio](InicioEscritorio.md) — 21 de 46 casillas sin marcar
- [ ] [Inicio · C: Mosaico](InicioMosaico.md) — 20 de 42 casillas sin marcar
- [ ] [Inicio · D: Panel](InicioPanel.md) — 21 de 59 casillas sin marcar
- [ ] [Inicio · E: Carrusel 3D](InicioCarrusel.md) — 26 de 71 casillas sin marcar
- [ ] [Inicio · F: Minimal](InicioMinimal.md) — 12 de 18 casillas sin marcar
- [ ] [Inicio · G: Columnas](InicioColumnas.md) — 33 de 41 casillas sin marcar

## Juegos

- [ ] [Biblioteca con filtros y amigos](JuegosBiblioteca.md) — 15 de 89 casillas sin marcar
- [ ] [Página del juego (toca los botones)](JuegosFicha.md) — 32 de 96 casillas sin marcar
- [ ] [Descubrir: catálogo de tus fuentes](JuegosDescubrir.md) — 16 de 55 casillas sin marcar
- [ ] [Descubrir: filtros](JuegosDescubrirFiltros.md) — 52 de 117 casillas sin marcar
- [ ] [Descubrir · Ficha y descarga desde tus fuentes](JuegosDescargaDescubrir.md) — 19 de 53 casillas sin marcar
- [ ] [Otras fuentes (estilo Hydra)](JuegosDescargas.md) — 13 de 48 casillas sin marcar
- [ ] [Estadísticas](JuegosEstadisticas.md) — 14 de 82 casillas sin marcar
- [ ] [Agregar app y editar datos](JuegosAgregarEditar.md) — 14 de 63 casillas sin marcar
- [ ] [Lossless Scaling por juego (perfiles)](JuegosLossless.md) — 3 de 27 casillas sin marcar

## Temas de juegos

- [ ] [Temas de AIO (cambian el Inicio y Juegos)](TemasJuegos.md) — 55 de 57 casillas sin marcar
- [ ] [Más temas](TemasMas.md) — 3 de 65 casillas sin marcar
- [ ] [Editor de temas (toca las opciones)](EditorTema.md) — 34 de 73 casillas sin marcar

## Menús, controles y avisos

- [ ] [Menú rápido: edición y normal](MenuRapido.md) — 24 de 60 casillas sin marcar
- [ ] [Menú principal (Big Picture)](MenuPrincipal.md) — 14 de 29 casillas sin marcar
- [ ] [Avisos de controles y centro de notificaciones](Notificaciones.md) — 16 de 37 casillas sin marcar
- [ ] [Controles: el que tienes conectado (toca la lista)](Controles.md) — 29 de 47 casillas sin marcar
- [ ] [Teclado en pantalla](Teclado.md) — 30 de 84 casillas sin marcar

## Música

- [ ] [Música · Inicio (escritorio)](MusicaInicio.md)
- [ ] [Álbum y menú de clic derecho](MusicaAlbum.md)
- [ ] [Letras sincronizadas (estilos)](MusicaLetras.md)
- [ ] [Buscar (también por la letra)](MusicaBuscar.md)
- [ ] [Mini reproductor flotante](MiniReproductor.md)
- [ ] [Música en Big Picture](MusicaBigPicture.md)
- [ ] [Ajustes de Música: espacio y descargas](MusicaAjustes.md)

## Cine (Nuvio)

- [ ] [Cine · Inicio (catálogos de tus complementos)](CineInicio.md)
- [ ] [Ficha de película o serie · episodios](CineFicha.md)
- [ ] [Fuentes: complementos, plugins, servidores y Debrid](CineFuentes.md)
- [ ] [Reproductor con menú rápido y 60 FPS (Lossless Scaling)](CineReproductor.md)
- [ ] [Buscar con el teclado de AIO](CineBuscar.md)
- [ ] [Biblioteca (sin cuenta)](CineBiblioteca.md)
- [ ] [Colecciones · importar JSON](CineColecciones.md)
- [ ] [Descargas](CineDescargas.md)
- [ ] [Complementos, plugins y otros JSON](CineComplementos.md)

## TV en vivo y Navegador

- [ ] [TV en vivo · Canales y guía](TVEnVivo.md)
- [ ] [TV en vivo · Deportes](TVDeportes.md)
- [ ] [Navegador (modo escritorio)](Navegador.md)

## Video de inicio

- [ ] [Video de inicio (Play: toca «Saltar intro»)](VideoInicio.md) — 7 de 7 casillas sin marcar
- [ ] [Bajar videos desde el navegador](NavegadorVideos.md)
- [ ] [Ajustes del video de inicio](AjustesVideoInicio.md) — 25 de 58 casillas sin marcar

## Primer inicio

- [ ] [Paso 1 · Bienvenida](PrimerInicioBienvenida.md) — 6 de 29 casillas sin marcar
- [ ] [Paso 2 · Carpetas](PrimerInicioCarpetas.md) — 11 de 32 casillas sin marcar
- [ ] [Paso 3 · Elige tu inicio](PrimerInicioInicio.md) — 6 de 29 casillas sin marcar
- [ ] [Paso 4 · Color y tema](PrimerInicioColor.md) — 27 de 49 casillas sin marcar
- [ ] [Paso 5 · Tiendas y horas](PrimerInicioTiendas.md) — 10 de 29 casillas sin marcar
- [ ] [Paso 6 · Música y TV](PrimerInicioMusicaTV.md) — 16 de 33 casillas sin marcar
- [ ] [Paso 7 · Control y atajos](PrimerInicioControl.md) — 4 de 25 casillas sin marcar
- [ ] [Paso 8 · Listo](PrimerInicioListo.md) — 10 de 27 casillas sin marcar

## Configuración

- [ ] [General · Apariencia y efectos (Liquid Glass, toca las opciones)](AjustesApariencia.md) — 19 de 51 casillas sin marcar
- [ ] [Juegos · Biblioteca y portadas](AjustesJuegos.md) — 15 de 48 casillas sin marcar
- [ ] [Ajustes · Animación al iniciar un juego](AjustesAnimInicio.md) — 3 de 26 casillas sin marcar
- [ ] [Juegos · Sonidos, música y animaciones](AjustesSonidos.md) — 17 de 50 casillas sin marcar
- [ ] [Juegos · Descargas de otras fuentes](AjustesFuentes.md) — 16 de 49 casillas sin marcar
- [ ] [TV en vivo · Fuentes y listas](AjustesTV.md)
- [ ] [Navegador](AjustesNavegador.md)
- [ ] [Cine · Ajustes de Nuvio y 60 FPS con Lossless Scaling](AjustesCine.md)
- [ ] [General · Claves de servicios (cómo conseguir cada una)](AjustesClaves.md) — 25 de 63 casillas sin marcar

## Resumen por bloque (bloques 1 a 3)

Conteo de casillas por bloque. Las pantallas de Cine y Música y las de TV en vivo y Navegador no están aquí.

- **Bloque 1**: 335 marcadas y 290 sin marcar de 625 casillas; 0 de 12 pantallas listas. Razones más comunes: posición fuera de 0.5 px (medir.py) (97); botón solo con ícono (medir.py no le asigna nombre) (61); texto de la ilustración que medir.py no encuentra o es plantilla (48); TV en vivo / Navegador (quitados) (34); no aparece en la app (14).
- **Bloque 2**: 574 marcadas y 229 sin marcar de 803 casillas; 0 de 13 pantallas listas. Razones más comunes: botón solo con ícono (medir.py no le asigna nombre) (56); posición fuera de 0.5 px (medir.py) (51); fuera de la parte que compara medir.py (39); TV en vivo / Navegador (quitados) (24); texto de la ilustración que medir.py no encuentra o es plantilla (18).
- **Bloque 3**: 340 marcadas y 235 sin marcar de 575 casillas; 0 de 15 pantallas listas. Razones más comunes: no aparece en la app (64); posición fuera de 0.5 px (medir.py) (58); botón solo con ícono (medir.py no le asigna nombre) (29); TV en vivo / Navegador (quitados) (24); control real (por probar en la PC) (15).


## Correcciones · etapa 2 (navegación y Carrusel, diciembre de 2026)

- La barra de arriba (AIO, LB/RB, secciones, buscar, campana, engrane, pastilla de estado y perfil) ya no existe en ninguna pantalla: todas las casillas de la barra de todas las listas quedan obsoletas, y lo que estaba debajo subió 50 px (la barra medía 70; queda un margen de 20). Por eso las posiciones de casi todas las pantallas ya no coinciden con su ilustración en y; `medir.py --sin-barra` sigue sirviendo para ver las piezas, pero con ese corrimiento.
- Se cambia de sección con el menú lateral (`MenuPrincipal`), que suma Buscar, Notificaciones (con su número), la marca de dónde estás y la hora y la batería abajo; ya no tiene TV en vivo, Navegador ni «Salir de Big Picture», y su pista dice «Menú» en vez de «Guía». Abajo a la izquierda de todas las pantallas hay un acceso «≡ Menú» (las filas de pistas pegadas a la izquierda empiezan después de él).
- Inicio Carrusel: el panel de filtros está escondido (sale con el botón de filtro o Y) y las pistas de abajo cambiaron (A Ver juego, ↓ Jugar y más, Y Filtros, Vista + Menú). La captura `InicioCarrusel` se hace con las piezas en el lugar de la ilustración (`comoIlustracion`) para medirlas; `App_InicioCarrusel*` son como en la app. Grupo «Saga» quitado (AIO no lo sabe).

## Correcciones · etapa 5 (Configuración por grupos, diciembre de 2026)

- El marco de todas las ilustraciones `Ajustes*.dc.html` (título con los chips General · Juegos · Música · Cine arriba y el menú de la sección a la izquierda) quedó obsoleto: Configuración ahora tiene un camino arriba («Configuración › Grupo › Página») con el buscador a la derecha, una barra de 8 grupos (210 px), la lista de páginas del grupo (250; Cine 300 con sus bloques) y la página a la derecha (hasta 900, se desplaza sola), y pistas abajo. Las casillas del menú, de los chips y de la posición x/y de las páginas de esas listas ya no se pueden marcar contra la ilustración (la página empieza más a la derecha y más arriba). Lo de dentro de cada página sigue igual salvo lo que se quitó.
- Nombres y lugares nuevos: Apariencia y efectos → Pantalla y sonido › Efecto de vidrio (sin el grupo «Ahorro» ni las capas Mini reproductor y Menús y teclado); Sonidos y animaciones → Pantalla y sonido › Sonidos y movimiento (volumen, mis sonidos, transiciones; reducir sin cargador en Avanzado) y Juegos › Biblioteca y portadas › Animaciones (portada al abrir, favorito, animación al iniciar); Claves de servicios → Cuentas y claves; Descargas de otras fuentes sigue en Juegos; Música y Cine con sus mismas páginas. Sin ilustración y revisadas a ojo: `App_Configuracion_Grupos`, `App_Configuracion_Pagina`, `App_Configuracion_Buscador` (y sus `_1610`), `App_Ajustes_Aspecto`, `App_Ajustes_Respaldo`, `App_Ajustes_AcercaDe`, `App_AjustesMientrasJuegas`, `App_AjustesHoras`.
