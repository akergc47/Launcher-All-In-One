package com.aio.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.aio.configuracion.AjustesApariencia
import com.aio.configuracion.CapaConEfecto
import com.aio.configuracion.SeccionAjustes
import com.aio.datos.Rutas
import com.aio.inicio.EstiloInicio
import com.aio.shell.Seccion
import com.aio.temas.AjustesDeTema
import com.aio.temas.AplicaEn
import com.aio.temas.ElementoVista
import com.aio.temas.Esquinas
import com.aio.temas.FondoTema
import com.aio.temas.FormaPortadas
import com.aio.temas.IdTema
import com.aio.temas.PersonalizacionTema
import com.aio.temas.SonidosTema
import com.aio.temas.TipoElemento
import com.aio.ui.AioColores
import com.aio.ui.EfectoCapas
import com.aio.ui.NivelVidrio
import com.aio.ui.TinteCapas
import java.util.Properties

/** Lo que se ve encima de las secciones (pantallas completas). */
enum class Encima { Nada, Configuracion, Temas, Editor }

/**
 * Estado de AIO y lo que se guarda entre sesiones (aio.properties en la carpeta de datos).
 *
 * El Inicio muestra un estilo (A–G) o un tema; el inicio de Juegos, un tema. De fábrica: estilo A en el Inicio y
 * Aurora en Juegos. Al elegir un tema, su «Se aplica en» decide si cambia el Inicio, Juegos o los dos; al elegir un
 * estilo, el Inicio vuelve a ese estilo.
 */
/** [persistir]: false en las pruebas (no toca la carpeta de datos). */
class EstadoAio(private val persistir: Boolean = true) {
    var seccion by mutableStateOf(Seccion.Inicio)
    var encima by mutableStateOf(Encima.Nada)
    var seccionAjustes by mutableStateOf(SeccionAjustes.General)
    var entradaAjustes by mutableIntStateOf(0)

    var acento by mutableStateOf(AioColores.AcentoDeFabrica)
    var estiloInicio by mutableStateOf(EstiloInicio.Consola)
    /** Tema que se ve en el Inicio (null = el estilo). */
    var temaInicio by mutableStateOf<IdTema?>(null)
    var temaJuegos by mutableStateOf(IdTema.Aurora)
    /** El tema que se está viendo o editando en las páginas de temas. */
    var temaElegido by mutableStateOf(IdTema.Aurora)
    val ajustesTemas = mutableStateMapOf<IdTema, AjustesDeTema>()
    val personalizaciones = mutableStateMapOf<IdTema, PersonalizacionTema>()
    var apariencia by mutableStateOf(AjustesApariencia())

    /** Portada enfocada en el Inicio (con el control o el teclado). */
    var enfocadoInicio by mutableIntStateOf(0)
    var columnaInicio by mutableIntStateOf(0)

    fun ajustesDe(t: IdTema) = ajustesTemas[t] ?: AjustesDeTema()
    fun personalizacionDe(t: IdTema) = personalizaciones[t] ?: PersonalizacionTema()

    fun elegirEstilo(e: EstiloInicio) { estiloInicio = e; temaInicio = null; guardar() }

    fun elegirTema(t: IdTema) {
        temaElegido = t
        when (ajustesDe(t).aplicaEn) {
            AplicaEn.InicioYJuegos -> { temaInicio = t; temaJuegos = t }
            AplicaEn.SoloInicio -> temaInicio = t
            AplicaEn.SoloJuegos -> { temaJuegos = t; if (temaInicio == t) temaInicio = null }
        }
        guardar()
    }

    fun cambiarAjustesTema(t: IdTema, a: AjustesDeTema) {
        ajustesTemas[t] = a
        // si el tema está puesto, se vuelve a aplicar con su nuevo «Se aplica en»
        if (temaInicio == t || temaJuegos == t) elegirTema(t) else guardar()
    }

    // ───────────── Guardado ─────────────

    private val archivo get() = Rutas.archivo("aio.properties")

    fun cargar() {
        if (!persistir) return
        val p = Properties()
        runCatching { archivo.inputStream().use { p.load(it) } }.onFailure { return }
        p.getProperty("acento")?.toLongOrNull(16)?.let { acento = Color(it.toInt()) }
        p.getProperty("estiloInicio")?.let { v -> EstiloInicio.entries.find { it.name == v } }?.let { estiloInicio = it }
        temaInicio = p.getProperty("temaInicio")?.let { v -> IdTema.entries.find { it.name == v } }
        p.getProperty("temaJuegos")?.let { v -> IdTema.entries.find { it.name == v } }?.let { temaJuegos = it }
        for (t in IdTema.entries) {
            p.getProperty("ajustes.${t.name}")?.let { ajustesTemas[t] = leerAjustes(it) }
            p.getProperty("personalizacion.${t.name}")?.let { runCatching { personalizaciones[t] = leerPersonalizacion(it) } }
        }
        p.getProperty("apariencia")?.let { runCatching { apariencia = leerApariencia(it) } }
    }

    fun guardar() {
        if (!persistir) return
        val p = Properties()
        p.setProperty("acento", Integer.toHexString(acento.toArgb()))
        p.setProperty("estiloInicio", estiloInicio.name)
        temaInicio?.let { p.setProperty("temaInicio", it.name) }
        p.setProperty("temaJuegos", temaJuegos.name)
        for ((t, a) in ajustesTemas) p.setProperty("ajustes.${t.name}", escribirAjustes(a))
        for ((t, x) in personalizaciones) p.setProperty("personalizacion.${t.name}", escribirPersonalizacion(x))
        p.setProperty("apariencia", escribirApariencia(apariencia))
        runCatching { archivo.outputStream().use { p.store(it, "AIO") } }
    }
}

// Formatos de texto simples (campos separados por «;», elementos por «|», texto escapado).

private fun esc(s: String) = s.replace("%", "%25").replace(";", "%3B").replace("|", "%7C").replace(",", "%2C")
private fun desc(s: String) = s.replace("%2C", ",").replace("%7C", "|").replace("%3B", ";").replace("%25", "%")
private inline fun <reified E : Enum<E>> enumO(v: String): E? = enumValues<E>().find { it.name == v }

private fun escribirAjustes(a: AjustesDeTema) =
    listOf(a.aplicaEn.name, a.portadas?.name ?: "", a.esquinas?.name ?: "", a.fondo?.name ?: "", a.sonidos?.name ?: "").joinToString(";")

private fun leerAjustes(s: String): AjustesDeTema {
    val c = s.split(";") + List(5) { "" }
    return AjustesDeTema(
        enumO<AplicaEn>(c[0]) ?: AplicaEn.InicioYJuegos, enumO<FormaPortadas>(c[1]), enumO<Esquinas>(c[2]), enumO<FondoTema>(c[3]), enumO<SonidosTema>(c[4]),
    )
}

private fun escribirElemento(e: ElementoVista) =
    listOf(e.id, e.tipo.name, e.x, e.y, e.n, esc(e.texto), e.grande, e.tamanoLetra, e.ancho, e.alto, e.escala, e.sonido).joinToString(",")

private fun leerElemento(s: String): ElementoVista {
    val c = s.split(",")
    return ElementoVista(
        c[0], TipoElemento.valueOf(c[1]), c[2].toInt(), c[3].toInt(), c[4].toInt(), desc(c[5]), c[6].toBoolean(),
        c[7].toInt(), c[8].toInt(), c[9].toInt(), c[10].toFloat(), c[11].toBoolean(),
    )
}

private fun escribirPersonalizacion(p: PersonalizacionTema): String {
    val n = listOf(
        p.tamano, p.redondeo, p.forma, p.tipoPortada, p.espacio, p.sombra, p.grosor, p.movimiento, p.fondo, p.tipoFondo,
        p.oscuridad, p.animacion, p.velocidad, p.tamanoTexto, p.nombres, p.sonido, p.colorEnfoque, p.colorBoton, p.colorBarra,
    ).joinToString(",")
    return n + ";" + p.elementos.joinToString("|") { escribirElemento(it) } + ";" + p.eliminados.joinToString("|") { escribirElemento(it) }
}

private fun leerPersonalizacion(s: String): PersonalizacionTema {
    val (n, e, q) = (s.split(";") + listOf("", "")).take(3)
    val v = n.split(",").map { it.toInt() }
    fun lista(t: String) = if (t.isEmpty()) emptyList() else t.split("|").map { leerElemento(it) }
    return PersonalizacionTema(
        v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11], v[12], v[13], v[14], v[15], v[16], v[17], v[18],
        lista(e), lista(q),
    )
}

private fun escribirApariencia(a: AjustesApariencia) =
    listOf(a.efecto.name, a.nivel.name, a.tinte.name, a.aplicaA.joinToString(",") { it.name }, a.solidoSinCargador, a.pausarEnJuego).joinToString(";")

private fun leerApariencia(s: String): AjustesApariencia {
    val c = s.split(";")
    return AjustesApariencia(
        enumO<EfectoCapas>(c[0]) ?: EfectoCapas.LiquidGlass, enumO<NivelVidrio>(c[1]) ?: NivelVidrio.Normal, enumO<TinteCapas>(c[2]) ?: TinteCapas.Neutro,
        c[3].split(",").mapNotNull { enumO<CapaConEfecto>(it) }.toSet(), c[4].toBoolean(), c[5].toBoolean(),
    )
}
