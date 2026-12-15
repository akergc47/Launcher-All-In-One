# Reproductor con menú rápido y 60 FPS (Lossless Scaling)

- Archivo de la ilustración: `CineReproductor.dc.html` · página «Cine (Nuvio)» · 1600×900
- Referencia: `diseno/referencias/CineReproductor.png`
- Medidas de cada elemento: `diseno/medidas/CineReproductor.json`

## Textos y elementos (en orden)

- [x] The Last of Us T1 E3 · El camino · Torrentio · 4K DV
- [x] 60 FPS · Lossless Scaling 24 → 48 fps · en pausa mientras el menú está abierto
- [x] 36:10
- [x] 1:00:12
- [x] Botón: Retroceder 10 s
- [x] Botón: Pausa
- [x] Botón: Adelantar 10 s
- [x] Botón: Subtítulos
- [ ] Botón: Audio — *la bocina de la barra no está etiquetada como Audio en el código; revisar en la PC*
- [x] Botón: Episodios
- [x] Botón: Fuentes
- [x] Botón: Velocidad
- [x] A Pausa ←→ 10 s ↑↓ Volumen X Audio Y Subtítulos Menú Episodios View Fuentes B Salir
- [ ] 7:24 lunes 7 de diciembre — *reloj y fecha en vivo (la captura de /tmp dice 14 de diciembre); la ilustración trae una hora fija de muestra*
- [x] Batería 82 %
- [x] Viendo ahora · Cine The Last of Us · T1 E3 36 min de 1 h
- [x] Volver a la película
- [x] Salir del reproductor
- [x] Cine
- [x] Botón: 60 FPS (LS)
- [x] 60 FPS (LS) Activo · 48 fps
- [x] Subtítulos
- [x] Audio
- [x] Fuentes
- [x] Episodios
- [x] Velocidad
- [x] Botón: Saltar intro auto
- [x] Saltar intro auto
- [x] Botón: Ajustes de Cine
- [x] Ajustes de Cine
- [x] General
- [x] Botón: Volumen 72 %
- [x] Volumen 72 %
- [x] Botón: Brillo
- [ ] Brillo — *la app escribe «Brillo 60 %» cuando conoce el valor; la ilustración dice solo «Brillo»*
- [x] Botón: Captura
- [x] Captura
- [x] Botón: Energía
- [x] Energía
- [ ] 60 FPS con Lossless Scaling Perfil «Cine AIO» · LSFG 1.1 · ×2. Mientras ves este menú el efecto se pausa y vuelve al cerrarlo. — *a propósito: AIO solo envía el atajo y no controla el perfil de Lossless Scaling, así que el texto lo dice así*
- [ ] A Activar / desactivar A Mantener: editar B Cerrar — *a propósito: se quitó «Mantener: editar» porque la edición del menú rápido llega con el bloque 3*

## Comportamiento

- [ ] Navegación con control (cruceta, A, B, LB/RB, LT/RT) igual a las pistas de abajo — *sin prueba automática del reproductor (HTML sobre WebView2 en Windows), por probar en la PC*
- [ ] Navegación con teclado y mouse — *el teclado tiene prueba (navegación hasta el reproductor); el ratón, por probar en la PC*
- [ ] Animaciones y tiempos según `diseno/animaciones.json` — *no hay prueba de tiempos; por probar en la PC*



Pendiente: el tramo naranja de la intro en la barra de progreso de la ilustración no está implementado.
