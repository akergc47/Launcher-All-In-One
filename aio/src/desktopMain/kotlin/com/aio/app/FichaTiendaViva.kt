package com.aio.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.aio.cine.LocalTrailerGrande
import com.aio.cine.TrailerGrande
import com.aio.juegos.AccionesFicha
import com.aio.juegos.BotonFicha
import com.aio.juegos.BusquedaTienda
import com.aio.juegos.DatoPagina
import com.aio.juegos.EstadoFicha
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.EtiquetaSteam
import com.aio.juegos.FichaDatos
import com.aio.juegos.FichaJuego
import com.aio.juegos.Transiciones
import com.aio.juegos.espacio
import com.aio.juegos.etiquetaSteam
import com.aio.juegos.fichaDe
import com.aio.juegos.motor.ArtworkRef
import com.aio.juegos.motor.FichaTienda
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameArtwork
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.JuegoTienda
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.RequisitosJuego
import com.aio.juegos.precioTexto
import com.aio.musica.MotorMusica
import java.time.format.DateTimeFormatter

/** La página de un juego de la tienda, con la forma de la de siempre: sus botones y sus datos son los de algo que todavía no tienes. */
internal fun fichaDeTienda(j: JuegoTienda, f: FichaTienda?, busqueda: BusquedaTienda, r: RequisitosJuego?): FichaDatos {
    val fecha = j.lanzamiento?.format(DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.forLanguageTag("es-MX")))
    val base = fichaDe(juegoDe(j), f, busqueda, regresaA = "Juegos")
    val precio = j.precioTexto?.let { if (j.descuento > 0) "$it (−${j.descuento} %)" else it }
    return base.copy(
        botones = listOfNotNull(BotonFicha.Tienda, BotonFicha.Trailer.takeIf { f?.trailer != null }, BotonFicha.Musica),
        categorias = EtiquetaSteam.genero(j, 3).ifEmpty { base.categorias },
        descripcion = f?.descripcion ?: j.descripcion ?: base.descripcion,
        datos = listOf(
            DatoPagina("Precio en Steam", precio ?: "No está a la venta"),
            DatoPagina("Reseñas", j.porcentaje?.let { "$it % · ${etiquetaSteam(it)}" } ?: "Aún son pocas"),
            DatoPagina("Lanzamiento", fecha ?: "—"),
            DatoPagina("Desarrollador", f?.desarrollador ?: j.desarrollador ?: "—"),
            DatoPagina("Memoria mínima", r?.ramMb?.let(::espacio) ?: "—"),
            DatoPagina("Espacio en disco", r?.discoMb?.let(::espacio) ?: "—"),
        ),
    )
}

/** El juego de la tienda como si fuera de la biblioteca, sin agregarlo: lo usan la página y la banda sonora. */
private fun juegoDe(j: JuegoTienda) = Game(
    id = "tienda:${j.appId}", source = GameSource.STEAM, sourceId = j.appId, title = j.nombre, steamAppId = j.appId, developer = j.desarrollador, publisher = j.editores.firstOrNull(),
    artwork = GameArtwork(cover = j.portada?.let { ArtworkRef(it, MediaType.IMAGE) }, hero = j.fondo?.let { ArtworkRef(it, MediaType.IMAGE) }),
)

@Composable
internal fun PantallaFichaTienda(app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos, j: JuegoTienda, musica: MotorMusica?, estadoMusica: com.aio.musica.EstadoMusica?, abrirEnlace: (String) -> Unit) = key(j.appId) {
    val p = m.preferencias
    val md = m.descubrir
    val g = remember { juegoDe(j) }
    val ficha = remember {
        val reducir = m.reducirAnimaciones()
        EstadoFicha().apply {
            animarEntrada = p.transiciones != Transiciones.Ninguna && !reducir
            transicionesBanda = p.transiciones
            transiciones = if (reducir) Transiciones.Ninguna else p.transiciones
        }
    }
    val clave = md.claveMia(j.nombre, j.appId)
    var busqueda by remember { mutableStateOf(BusquedaTienda.Buscando) }
    LaunchedEffect(m.fichaEnLinea) { busqueda = if (md.completarMio(j.nombre, j.appId, m.fichaEnLinea)) BusquedaTienda.Lista else BusquedaTienda.SinRed }
    LaunchedEffect(busqueda) { if (m.fichaEnLinea && busqueda == BusquedaTienda.Lista) m.tienda.completar(j.appId) }
    val f = md.fichas[clave]
    val requisitos = m.tienda.requisitos[j.appId]
    val base = remember(f, busqueda, requisitos) { fichaDeTienda(j, f, busqueda, requisitos) }
    val banda = rememberBanda(m, g, ficha, musica)
    val trailers = LocalTrailersJuegos.current
    val grande = LocalTrailerGrande.current
    remember(clave) { md.nombresSueltos[clave] = j.nombre to j.lanzamiento?.year }
    // a pantalla completa: se busca y se ve mientras esté abierto; al cerrarlo se suelta
    val viendo = grande?.esta(clave) == true
    LaunchedEffect(viendo, grande?.intento) { if (viendo && trailers != null) { trailers.ver(clave, TrailerGrande.AnchoGrande, TrailerGrande.AltoGrande, Long.MAX_VALUE / 4); trailers.soltarSonido() } }
    FichaJuego(
        base.copy(bandaSonora = banda.vista), ficha, Modifier.fillMaxSize(),
        AccionesFicha(
            alCerrar = { estado.tienda = null },
            alVerEnTienda = { abrirEnlace("https://store.steampowered.com/app/${j.appId}/") },
            alVerTrailer = { trailers?.agrandar(clave, j.nombre, j.fondo) },
            alReproducirPista = { i -> banda.tocar(i) },
            alBuscarBanda = { banda.buscarOtraVez() },
            opcionesDePista = { i -> opcionesDePista(m.bandas[g.id], i, musica) },
            alOpcionPista = { i, o ->
                val b = m.bandas[g.id]
                if (b != null && musica != null && estadoMusica != null) hacerConPista(o, b, i, musica, estadoMusica, aviso = { estado.aviso = it }, alRegresar = { app.irASeccion(com.aio.shell.Seccion.Juegos, estado); estado.tienda = j }) {
                    app.irASeccion(com.aio.shell.Seccion.Musica, estado)
                }
            },
        ),
    )
}
