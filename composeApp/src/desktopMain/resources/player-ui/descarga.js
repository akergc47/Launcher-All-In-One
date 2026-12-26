/*
 * La notificación de la descarga de un juego, encima de la película: la misma píldora con la barra verde de toda AIO. No toma el enfoque ni
 * ningún botón: AIO la oculta y la regresa con su atajo, y aquí solo cuentan los clics y toques sobre ella. Con las opciones, a la derecha;
 * si no, arriba a la izquierda (lo de abajo son los controles y los subtítulos).
 */
const Descarga = (() => {
  const { $, raiz, enviar, al, texto, icono } = AIO;
  const caja = $("descarga");
  const Flecha = '<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 4v11M7 11l5 5 5-5M5 20h14"/></svg>';
  const Signos = { Avanza: Flecha, Pausa: '<svg class="ic" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><rect x="6" y="5" width="4" height="14" rx="1"/><rect x="14" y="5" width="4" height="14" rx="1"/></svg>', Fallo: "<b>!</b>", Lista: '<svg class="paloma" viewBox="0 0 32 32" aria-hidden="true"><circle cx="16" cy="16" r="14"/><path d="M9.5 16.5l5 5 9-10"/></svg>' };
  let d = null, como = "";
  caja.innerHTML = '<div class="relleno"><i></i></div><div class="luz"></div><span class="signo"></span><em></em><div class="textos"><strong></strong><small></small></div><button type="button" tabindex="-1" aria-label="Ocultar la descarga"></button>';
  const parte = s => caja.querySelector(s);
  const pintar = m => {
    d = m && m.titulo ? m : null;
    if (!d) { caja.className = "descarga"; como = ""; return; }
    // las clases solo cuando cambian: volver a ponerlas empezaría otra vez la animación de «completa»
    const c = `descarga visible ${d.tono.toLowerCase()}${d.oculta ? " oculta" : ""}`;
    if (c !== como) { como = c; caja.className = c; parte(".signo").innerHTML = Signos[d.tono] || Flecha; }
    const cierre = d.terminada ? icono("equis") : "<u></u>";
    AIO.pintar(parte("button"), cierre);
    caja.style.setProperty("--avance", Math.max(0, Math.min(1, d.avance || 0)));
    parte("strong").textContent = d.titulo; parte("small").textContent = d.detalle;
    parte("em").textContent = d.cuantas > 1 ? d.cuantas : "";
  };
  al("descarga", pintar);
  let ultimo = null;
  al("controles", () => { const a = AIO.aio && AIO.aio.descarga; if (a && a !== ultimo) { ultimo = a; pintar(a); } });
  // el dedo o el ratón: nada de lo que pase sobre ella llega a la película (que se pausaría)
  for (const t of ["pointerdown", "pointerup", "click", "dblclick", "contextmenu", "wheel"]) caja.addEventListener(t, e => { e.stopPropagation(); if (t === "pointerdown") e.preventDefault(); }, { passive: false });
  caja.addEventListener("click", e => { if (d && d.tono !== "Lista" && (d.oculta || e.target.closest("button"))) enviar("aioDescarga", 1); });
  return { get actual() { return d; }, alternar: () => enviar("aioDescarga", 1) };
})();
