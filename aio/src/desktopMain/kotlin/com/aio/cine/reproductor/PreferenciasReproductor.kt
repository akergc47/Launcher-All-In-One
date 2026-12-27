package com.aio.cine.reproductor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Los botones redondos del reproductor, en el orden de la app de Apple TV. «Más» (···) va siempre al final y no se quita. */
enum class BotonReproductor(val id: String, val nombre: String) {
    ImagenEnImagen("pip", "Imagen en imagen"),
    Episodios("episodios", "Episodios"),
    Fuentes("fuentes", "Fuentes"),
    Subtitulos("subtitulos", "Subtítulos"),
    Audio("audio", "Audio"),
    Velocidad("velocidad", "Velocidad"),
    Lossless("ls", "Lossless Scaling"),
    Pantalla("cast", "Enviar a pantalla"),
    ;

    companion object { fun de(id: String): BotonReproductor? = entries.firstOrNull { it.id == id } }
}

/** Dónde va la película pequeña (imagen en imagen). */
enum class LugarImagenEnImagen(val id: String, val nombre: String) {
    Automatico("auto", "Automático"), Dentro("dentro", "Dentro de AIO"), Ventana("ventana", "Ventana aparte"),
    ;

    /** ¿Va dentro de AIO? En automático, solo en el modo Xbox de Windows. */
    fun dentro(modoXbox: () -> Boolean): Boolean = when (this) { Dentro -> true; Ventana -> false; Automatico -> modoXbox() }

    companion object { fun de(id: String?): LugarImagenEnImagen = entries.firstOrNull { it.id == id } ?: Automatico }
}

/** Dónde se lee el subtítulo secundario. */
enum class LugarSecundario(val id: String, val nombre: String) {
    Arriba("arriba", "Arriba de la pantalla"), Encima("encima", "Encima del principal"),
    ;

    companion object { fun de(id: String?): LugarSecundario = entries.firstOrNull { it.id == id } ?: Arriba }
}

/**
 * Un estilo de subtítulos guardado con nombre (los colores en #AARRGGBB). Lo que no está aquí (idiomas, quitar los
 * textos para sordos…) no es del estilo.
 */
data class EstiloSubtitulos(
    val id: String,
    val nombre: String,
    val texto: String = "#FFFFFFFF",
    val fondo: String = "#00000000",
    val contorno: String = "#FF000000",
    val conContorno: Boolean = true,
    val grosor: Int = 2,
    val negrita: Boolean = false,
    val tamano: Int = 18,
    val altura: Int = 20,
    val letra: String = "default",
    val sombra: Boolean = false,
    val sombraOpacidad: Int = 75,
    val sombraTamano: Int = 2,
) {
    /** ¿Se ve igual? (sin contar el nombre). */
    fun igualQue(o: EstiloSubtitulos): Boolean = copy(id = "", nombre = "") == o.copy(id = "", nombre = "")

    companion object {
        val DeFabrica = listOf(
            EstiloSubtitulos("transparente", "Fondo transparente", conContorno = false, sombra = true, sombraOpacidad = 90),
            EstiloSubtitulos("contorno", "Contorno negro"),
            EstiloSubtitulos("caja", "Caja negra", fondo = "#BF000000", conContorno = false),
            EstiloSubtitulos("amarillo", "Amarillo clásico", texto = "#FFFFD700", negrita = true),
        )
    }
}

/** Lo que el reproductor de Cine recuerda y que Nuvio no tiene. */
data class DatosReproductor(
    /** Cuánto salta ← y → (y cada paso de mantenerlos). */
    val paso: Int = 10,
    val horaFin: Boolean = true,
    val horaActual: Boolean = true,
    /** La miniatura sobre la barra al recorrer la película, y las de los capítulos. */
    val vistaPrevia: Boolean = true,
    /** La opening, el resumen y los créditos, de color en la barra. */
    val segmentosEnBarra: Boolean = true,
    /** Los datos técnicos encima del video. */
    val datosEncima: Boolean = false,
    /** Mantener ← o → adelanta cada vez más rápido (apagado: a la misma velocidad). */
    val mantenerAcelera: Boolean = true,
    /** Con el mouse: un clic pausa o sigue, la rueda cambia el volumen y mantener presionado acelera. */
    val gestosMouse: Boolean = true,
    /** El monitor cambia a una frecuencia múltiplo de la del video mientras se ve (Windows). */
    val igualarFrecuencia: Boolean = false,
    val botones: List<BotonReproductor> = BotonReproductor.entries,
    val botonesOcultos: Set<BotonReproductor> = emptySet(),
    /** Cómo llena el video la pantalla (se recuerda de una película a otra). */
    val aspecto: AspectoVideo = AspectoVideo.Automatica,
    val lugarPip: LugarImagenEnImagen = LugarImagenEnImagen.Automatico,
    val retardoAudio: Int = 0,
    val recordarAudio: Boolean = false,
    val porDispositivo: Boolean = false,
    val retardos: Map<String, Int> = emptyMap(),
    /** dB que se le suman al sonido (0 a 10). */
    val ganancia: Int = 0,
    val suave: Boolean = false,
    /** 0 apagado, 1 realzar, 2 realzar más. */
    val dialogo: Int = 0,
    val estilos: List<EstiloSubtitulos> = EstiloSubtitulos.DeFabrica,
    val estiloElegido: String? = null,
    val lugarSecundario: LugarSecundario = LugarSecundario.Arriba,
    /** Las dos calidades preferidas (los botones «4K Latino» y «1080p Latino», y lo que busca Reproducir). */
    val calidades: List<CalidadFuente> = CalidadFuente.DeFabrica,
    /** Hasta qué cambio de los ajustes de Nuvio se puso al día (EleccionNuvio.deFabrica). */
    val alDia: Int = 0,
    /** Tus idiomas: los únicos que salen en las listas de idiomas y de subtítulos, menos con [todosLosIdiomas]. */
    val idiomas: List<String> = IdiomasDeFabrica,
    val todosLosIdiomas: Boolean = false,
    /** El idioma de los subtítulos que vuelve al encenderlos (apagados, Nuvio no lo recuerda). */
    val idiomaSubtitulos: String? = null,
    /** Los tráileres del Inicio de Cine: si se oyen y a qué volumen. */
    val sonidoTrailers: Boolean = true,
    val volumenTrailers: Int = 50,
) {
    /** Los botones que se ven, en su orden. */
    val visibles: List<BotonReproductor> get() = botones.filter { it !in botonesOcultos }

    /** El retardo que toca con la salida de audio [dispositivo]. */
    fun retardoDe(dispositivo: String): Int = if (!recordarAudio) 0 else if (porDispositivo) retardos[dispositivo] ?: 0 else retardoAudio

    /** Guarda [ms] (si se recuerda entre sesiones) para [dispositivo] o para todos. */
    fun conRetardo(ms: Int, dispositivo: String): DatosReproductor = when {
        !recordarAudio -> this
        porDispositivo -> copy(retardos = if (ms == 0) retardos - dispositivo else retardos + (dispositivo to ms))
        else -> copy(retardoAudio = ms)
    }

    /** Pone [b] un lugar antes o después. */
    fun moverBoton(b: BotonReproductor, d: Int): DatosReproductor {
        val i = botones.indexOf(b)
        val j = (i + d).coerceIn(0, botones.lastIndex)
        if (i < 0 || i == j) return this
        return copy(botones = botones.toMutableList().apply { removeAt(i); add(j, b) })
    }

    companion object {
        /** Los pasos de la app de Apple TV. */
        val Pasos = listOf(5, 10, 15, 30, 60)
        const val RetardoMaximo = 3000
        const val GananciaMaxima = 10
    }
}

/** Los guarda y los lee AIO ([archivo]: cine-reproductor.json; null: solo en memoria, como en las pruebas). */
class PreferenciasReproductor(private val archivo: File? = null) {
    var datos by mutableStateOf(leer())
        private set

    /** Se llama en cada cambio (el reproductor abierto se entera al momento). */
    var alCambiar: (DatosReproductor) -> Unit = {}

    fun cambiar(f: (DatosReproductor) -> DatosReproductor) {
        val n = f(datos)
        if (n == datos) return
        datos = n
        guardar()
        alCambiar(n)
    }

    // ───── Estilos de subtítulos con nombre ─────

    /** El estilo guardado que se ve igual que [e]: primero el último elegido. */
    fun estiloDe(e: EstiloSubtitulos): EstiloSubtitulos? =
        datos.estilos.firstOrNull { it.id == datos.estiloElegido && it.igualQue(e) } ?: datos.estilos.firstOrNull { it.igualQue(e) }

    /** El que sigue de [e] en la lista (lo recorre «Estilo preestablecido»). */
    fun siguienteEstilo(e: EstiloSubtitulos): EstiloSubtitulos? {
        val l = datos.estilos.ifEmpty { return null }
        return l[(l.indexOfFirst { it.id == estiloDe(e)?.id } + 1) % l.size]
    }

    fun elegirEstilo(id: String) = cambiar { it.copy(estiloElegido = id) }

    /** Guarda [e] con [nombre]; devuelve el nuevo. */
    fun guardarEstilo(e: EstiloSubtitulos, nombre: String): EstiloSubtitulos {
        val limpio = nombre.trim().take(40).ifEmpty { nombreSugerido() }
        val nuevo = e.copy(id = "mio-${System.currentTimeMillis().toString(36)}-${datos.estilos.size}", nombre = limpio)
        cambiar { it.copy(estilos = it.estilos + nuevo, estiloElegido = nuevo.id) }
        return nuevo
    }

    fun nombreSugerido(): String = generateSequence(1) { it + 1 }.map { "Mi estilo $it" }.first { n -> datos.estilos.none { it.nombre == n } }

    fun renombrarEstilo(id: String, nombre: String) {
        val limpio = nombre.trim().take(40).ifEmpty { return }
        cambiar { d -> d.copy(estilos = d.estilos.map { if (it.id == id) it.copy(nombre = limpio) else it }) }
    }

    /** El último que quede no se puede borrar. */
    fun borrarEstilo(id: String) = cambiar { d ->
        if (d.estilos.size <= 1) d else d.copy(estilos = d.estilos.filterNot { it.id == id }, estiloElegido = d.estiloElegido.takeIf { it != id })
    }

    /** Se cambió algo del estilo que se estaba usando: el estilo guardado cambia con él, como en la app de Apple TV. */
    fun actualizarElegido(e: EstiloSubtitulos) = cambiar { d ->
        val id = d.estiloElegido ?: return@cambiar d
        d.copy(estilos = d.estilos.map { if (it.id == id) e.copy(id = it.id, nombre = it.nombre) else it })
    }

    // ───── El archivo ─────

    private fun guardar() {
        val f = archivo ?: return
        runCatching { f.parentFile?.mkdirs(); f.writeText(escribir(datos).toString(1)) }
    }

    private fun leer(): DatosReproductor = runCatching { leer(JSONObject(archivo!!.readText())) }.getOrDefault(DatosReproductor())

    companion object {
        internal fun escribir(d: DatosReproductor): JSONObject = JSONObject()
            .put("paso", d.paso).put("horaFin", d.horaFin).put("horaActual", d.horaActual).put("vistaPrevia", d.vistaPrevia)
            .put("segmentos", d.segmentosEnBarra).put("datosEncima", d.datosEncima).put("mantenerAcelera", d.mantenerAcelera)
            .put("gestosMouse", d.gestosMouse).put("igualarFrecuencia", d.igualarFrecuencia)
            .put("botones", JSONArray(d.botones.map { it.id })).put("ocultos", JSONArray(d.botonesOcultos.map { it.id }))
            .put("aspecto", d.aspecto.id).put("lugarPip", d.lugarPip.id).put("retardoAudio", d.retardoAudio).put("recordarAudio", d.recordarAudio)
            .put("porDispositivo", d.porDispositivo).put("retardos", JSONObject(d.retardos)).put("ganancia", d.ganancia)
            .put("calidades", JSONArray(d.calidades.map { it.id })).put("alDia", d.alDia).put("idiomas", JSONArray(d.idiomas)).put("todosLosIdiomas", d.todosLosIdiomas)
            .put("idiomaSubtitulos", d.idiomaSubtitulos ?: JSONObject.NULL)
            .put("sonidoTrailers", d.sonidoTrailers).put("volumenTrailers", d.volumenTrailers)
            .put("suave", d.suave).put("dialogo", d.dialogo).put("lugarSecundario", d.lugarSecundario.id)
            .put("estiloElegido", d.estiloElegido ?: JSONObject.NULL)
            .put("estilos", JSONArray(d.estilos.map { e ->
                JSONObject().put("id", e.id).put("nombre", e.nombre).put("texto", e.texto).put("fondo", e.fondo).put("contorno", e.contorno)
                    .put("conContorno", e.conContorno).put("grosor", e.grosor).put("negrita", e.negrita).put("tamano", e.tamano).put("altura", e.altura)
                    .put("letra", e.letra).put("sombra", e.sombra).put("sombraOpacidad", e.sombraOpacidad).put("sombraTamano", e.sombraTamano)
            }))

        /** Lo que falte o no se entienda queda como de fábrica. */
        internal fun leer(j: JSONObject): DatosReproductor {
            val b = DatosReproductor()
            fun textos(k: String): List<String>? = j.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } }
            val botones = textos("botones")?.mapNotNull(BotonReproductor::de)?.distinct().orEmpty()
            val estilos = j.optJSONArray("estilos")?.let { a ->
                (0 until a.length()).mapNotNull { i ->
                    val o = a.optJSONObject(i) ?: return@mapNotNull null
                    val e = EstiloSubtitulos(o.optString("id").ifEmpty { return@mapNotNull null }, o.optString("nombre").ifEmpty { "Estilo" })
                    e.copy(
                        texto = o.optString("texto", e.texto), fondo = o.optString("fondo", e.fondo), contorno = o.optString("contorno", e.contorno),
                        conContorno = o.optBoolean("conContorno", e.conContorno), grosor = o.optInt("grosor", e.grosor), negrita = o.optBoolean("negrita", e.negrita),
                        tamano = o.optInt("tamano", e.tamano), altura = o.optInt("altura", e.altura), letra = o.optString("letra", e.letra),
                        sombra = o.optBoolean("sombra", e.sombra), sombraOpacidad = o.optInt("sombraOpacidad", e.sombraOpacidad), sombraTamano = o.optInt("sombraTamano", e.sombraTamano),
                    )
                }
            }.orEmpty()
            return DatosReproductor(
                paso = j.optInt("paso", b.paso).takeIf { it in DatosReproductor.Pasos } ?: b.paso,
                horaFin = j.optBoolean("horaFin", b.horaFin), horaActual = j.optBoolean("horaActual", b.horaActual),
                vistaPrevia = j.optBoolean("vistaPrevia", b.vistaPrevia), segmentosEnBarra = j.optBoolean("segmentos", b.segmentosEnBarra),
                datosEncima = j.optBoolean("datosEncima", b.datosEncima), mantenerAcelera = j.optBoolean("mantenerAcelera", b.mantenerAcelera),
                gestosMouse = j.optBoolean("gestosMouse", b.gestosMouse),
                igualarFrecuencia = j.optBoolean("igualarFrecuencia", b.igualarFrecuencia),
                // los que falten (una versión nueva trae uno más) van al final
                botones = botones + BotonReproductor.entries.filter { it !in botones },
                botonesOcultos = textos("ocultos")?.mapNotNull(BotonReproductor::de)?.toSet().orEmpty(),
                // antes el recorte automático se guardaba aparte
                aspecto = AspectoVideo.de(j.optString("aspecto")) ?: if (j.optBoolean("recorteAutomatico", false)) AspectoVideo.QuitarFranjas else b.aspecto,
                lugarPip = LugarImagenEnImagen.de(j.optString("lugarPip")),
                retardoAudio = j.optInt("retardoAudio", 0).coerceIn(-DatosReproductor.RetardoMaximo, DatosReproductor.RetardoMaximo),
                recordarAudio = j.optBoolean("recordarAudio", b.recordarAudio), porDispositivo = j.optBoolean("porDispositivo", b.porDispositivo),
                retardos = j.optJSONObject("retardos")?.let { r -> r.keys().asSequence().associateWith { r.optInt(it, 0) } }.orEmpty(),
                ganancia = j.optInt("ganancia", 0).coerceIn(0, DatosReproductor.GananciaMaxima),
                suave = j.optBoolean("suave", b.suave), dialogo = j.optInt("dialogo", 0).coerceIn(0, 2),
                estilos = estilos.ifEmpty { b.estilos },
                estiloElegido = j.optString("estiloElegido", "").takeIf { x -> x.isNotEmpty() && x != "null" },
                lugarSecundario = LugarSecundario.de(j.optString("lugarSecundario")),
                // antes era una sola («calidadFuente»): quien la tenía empieza con las dos de fábrica, que la incluyen
                calidades = textos("calidades")?.mapNotNull(CalidadFuente::de)?.distinct().orEmpty().let { c -> (c + CalidadFuente.DeFabrica).distinct().take(2) },
                alDia = j.optInt("alDia", 0),
                idiomas = textos("idiomas")?.filter { it.isNotBlank() }?.distinct()?.ifEmpty { null } ?: b.idiomas,
                todosLosIdiomas = j.optBoolean("todosLosIdiomas", b.todosLosIdiomas),
                idiomaSubtitulos = j.optString("idiomaSubtitulos", "").takeIf { x -> x.isNotEmpty() && x != "null" },
                sonidoTrailers = j.optBoolean("sonidoTrailers", b.sonidoTrailers), volumenTrailers = j.optInt("volumenTrailers", b.volumenTrailers).coerceIn(5, 100),
            )
        }
    }
}
