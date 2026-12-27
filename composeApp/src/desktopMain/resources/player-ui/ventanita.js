/*
 * La imagen en imagen: la película en una ventana pequeña en una esquina mientras se navega por AIO. Un toque de R3 (o pasar
 * el mouse por encima) muestra sus opciones: pantalla completa, cerrar la película y cambiarla de esquina con la cruceta.
 */
const Ventanita = (() => {
  const { $, raiz, enviar, estado, al, icono, sonido, alternar } = AIO;
  const caja = $("ventanita");
  const Lista = [["completa", "Pantalla completa", "completa"], ["pausa", "Pausar", "pausa"], ["cerrar", "Cerrar", "equis"], ["mover", "Mover", "mover"]];
  let abierta = false, i = 0, moviendo = false, esquina = 3, reloj = 0, relojPista = 0;
  caja.innerHTML = `<p class="pista">Presiona <kbd>R3</kbd> para ver opciones</p><div class="opciones">${Lista.map(([k, n, ic]) => `<button type="button" tabindex="-1" data-v="${k}" aria-label="${n}">${icono(ic)}</button>`).join("")}<b></b></div>`;

  const repintar = () => {
    caja.classList.toggle("abierta", abierta); caja.classList.toggle("moviendo", moviendo);
    caja.querySelectorAll("[data-v]").forEach((b, j) => { b.classList.toggle("foco", abierta && j === i); if (b.dataset.v === "pausa") { const ic = estado.isPlaying ? "pausa" : "reproducir"; if (b.dataset.ic !== ic) { b.dataset.ic = ic; b.innerHTML = icono(ic); } } });
    caja.querySelector(".opciones b").textContent = moviendo ? "Cruceta: lugar · LB RB: tamaño" : Lista[i][0] === "pausa" && !estado.isPlaying ? "Seguir" : Lista[i][1];
  };
  const agendar = () => { window.clearTimeout(reloj); if (abierta) reloj = window.setTimeout(cerrar, moviendo ? 12000 : 6000); };
  const abrir = () => { if (abierta || !estado.isInPip) return; abierta = true; i = 0; moviendo = false; enviar("aioOpcionesVentanita", 1); sonido.elegir(); repintar(); agendar(); };
  const cerrar = () => { if (!abierta) return; abierta = false; moviendo = false; enviar("aioOpcionesVentanita", 0); repintar(); };
  const elegir = k => {
    sonido.elegir();
    if (k === "completa") { cerrar(); enviar("aioVentanitaVolver"); } else if (k === "pausa") alternar(); else if (k === "cerrar") { cerrar(); enviar("aioExit"); } else moviendo = !moviendo;
    repintar(); agendar();
  };
  al("ventanita", dentro => {
    window.clearTimeout(relojPista);
    if (dentro) { esquina = 3; Hud.esconder(); PanelAjustes.cerrar(false); PanelInferior.cerrar(false); Paneles.cerrarMenu(false); Paneles.cerrarLateral(false); PanelPantallas.cerrar(false); Hud.esconder(); caja.classList.add("con-pista"); relojPista = window.setTimeout(() => caja.classList.remove("con-pista"), 6000); } else { cerrar(); caja.classList.remove("con-pista"); Hud.mostrar("barra"); }
  });
  al("avance", repintar);

  // ───── Con el mouse: arrastrarla, cambiarle el tamaño desde las orillas y sus botones ─────
  const orilla = e => { const m = 9, a = e.clientY < m, b = e.clientY > innerHeight - m, l = e.clientX < m, r = e.clientX > innerWidth - m; return a && l ? 13 : a && r ? 14 : b && l ? 16 : b && r ? 17 : l ? 10 : r ? 11 : a ? 12 : b ? 15 : 0; };
  const Cursores = { 10: "ew-resize", 11: "ew-resize", 12: "ns-resize", 15: "ns-resize", 13: "nwse-resize", 17: "nwse-resize", 14: "nesw-resize", 16: "nesw-resize" };
  let baja = null;
  raiz.addEventListener("pointermove", e => {
    if (!estado.isInPip) return;
    raiz.style.cursor = AIO.aio.pipDentro ? "" : Cursores[orilla(e)] || "";
    caja.classList.add("con-mouse");
    const b = e.target.closest("[data-v]");
    if (b) { i = Lista.findIndex(x => x[0] === b.dataset.v); caja.querySelector(".opciones b").textContent = Lista[i][0] === "pausa" && !estado.isPlaying ? "Seguir" : Lista[i][1]; }
    // dentro de AIO la mueve AIO; la ventana aparte, Windows
    if (baja && AIO.aio.pipDentro) {
      const dx = Math.round(e.screenX - baja.sx), dy = Math.round(e.screenY - baja.sy);
      if (baja.va || Math.hypot(e.screenX - baja.sx, e.screenY - baja.sy) > 4) { if (dx || dy) { baja.va = true; baja.sx += dx; baja.sy += dy; AIO.enviarTexto("aioVentanitaArrastrar", `${dx},${dy}`); } }
    } else if (baja && Math.hypot(e.clientX - baja.x, e.clientY - baja.y) > 4) { baja = null; enviar("dragWindow"); }
  });
  raiz.addEventListener("pointerleave", () => caja.classList.remove("con-mouse"));
  raiz.addEventListener("pointerdown", e => { if (!estado.isInPip || e.button !== 0) return; const o = AIO.aio.pipDentro ? 0 : orilla(e); if (o) { e.preventDefault(); enviar("resizeWindow", o); return; } if (!e.target.closest("button")) { baja = { x: e.clientX, y: e.clientY, sx: e.screenX, sy: e.screenY }; if (AIO.aio.pipDentro) raiz.setPointerCapture(e.pointerId); } });
  // el teclado regresa a AIO después de tocarla
  const soltar = () => { baja = null; if (estado.isInPip && AIO.aio.pipDentro) enviar("aioVentanitaSoltar"); };
  raiz.addEventListener("pointerup", soltar); raiz.addEventListener("pointercancel", soltar);
  raiz.addEventListener("wheel", e => { if (estado.isInPip && AIO.aio.pipDentro) enviar("aioVentanitaTamano", e.deltaY < 0 ? 1 : -1); }, { passive: true });
  raiz.addEventListener("dblclick", e => { if (estado.isInPip && !e.target.closest("button")) enviar("aioVentanitaVolver"); });
  caja.addEventListener("click", e => { const b = e.target.closest("[data-v]"); if (b) { if (b.dataset.v === "mover") { esquina = [1, 3, 0, 2][esquina]; enviar("aioVentanitaEsquina", esquina); } else elegir(b.dataset.v); } });

  return {
    abrir, cerrar, get abierta() { return abierta; }, alternar() { abierta ? cerrar() : abrir(); },
    boton(b) {
      if (!abierta) return;
      agendar();
      if (moviendo) {
        const e = b === "Izquierda" ? esquina & 2 : b === "Derecha" ? esquina | 1 : b === "Arriba" ? esquina & 1 : b === "Abajo" ? esquina | 2 : esquina;
        if (e !== esquina) { esquina = e; sonido.mover(); enviar("aioVentanitaEsquina", e); }
        if (b === "LB" || b === "RB") { sonido.mover(); enviar("aioVentanitaTamano", b === "RB" ? 1 : -1); }
        if (b === "A") { moviendo = false; sonido.elegir(); repintar(); }
        return;
      }
      if (b === "Izquierda" || b === "Derecha") { const n = AIO.entre(i + (b === "Derecha" ? 1 : -1), 0, Lista.length - 1); if (n !== i) { i = n; sonido.mover(); repintar(); } } else if (b === "A") elegir(Lista[i][0]);
    },
    atras() { sonido.atras(); if (moviendo) { moviendo = false; repintar(); } else cerrar(); },
  };
})();
