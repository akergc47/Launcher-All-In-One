package com.aio.cine.nuvio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.cine.reproductor.DatosFuente
import com.aio.cine.reproductor.DatosReproductor
import com.aio.cine.reproductor.EleccionCine
import com.aio.cine.reproductor.FuenteAutomatica
import com.aio.cine.reproductor.IdiomaOriginal
import com.aio.cine.reproductor.IdiomasDeFabrica
import com.aio.cine.reproductor.ObjetivoFuente
import com.aio.cine.reproductor.PreferenciaFuente
import com.aio.cine.reproductor.PreferenciasReproductor
import com.aio.cine.reproductor.idiomasParaElegir
import com.aio.sistema.PantallaHdr
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.features.mdblist.MdbListSettingsRepository
import com.nuvio.app.features.mdblist.MdbListSettingsStorage
import com.nuvio.app.features.p2p.P2pSettingsRepository
import com.nuvio.app.features.p2p.P2pSettingsStorage
import com.nuvio.app.features.player.AudioLanguageOption
import com.nuvio.app.features.player.AvailableLanguageOptions
import com.nuvio.app.features.player.DeviceLanguagePreferences
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.PlayerSettingsStorage
import com.nuvio.app.features.player.SubtitleLanguageOption
import com.nuvio.app.features.streams.StreamAutoPlayMode
import com.nuvio.app.features.streams.StreamBestMatch
import com.nuvio.app.features.streams.StreamDebridCacheState
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tmdb.TmdbSettingsStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * La fuente automática y los idiomas, entre AIO y Nuvio: el audio y los subtítulos preferidos son los de Nuvio (así el
 * reproductor pone solo esas pistas); la calidad y «tus idiomas» los guarda AIO.
 */
internal object EleccionNuvio {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val Codigos: List<String> = AvailableLanguageOptions.map { it.code }

    /** Lo elegido antes de que Nuvio termine de arrancar (el primer inicio va rápido): se guarda en cuanto esté. */
    private var enEspera by mutableStateOf<EleccionCine?>(null)

    /** El idioma de verdad detrás de «el de Windows»; null si da igual cuál. */
    fun idiomaDe(codigo: String?): String? = when (codigo) {
        null, "", AudioLanguageOption.DEFAULT, AudioLanguageOption.ORIGINAL, SubtitleLanguageOption.NONE, SubtitleLanguageOption.FORCED -> null
        AudioLanguageOption.DEVICE -> DeviceLanguagePreferences.preferredLanguageCodes().firstOrNull()?.let { d ->
            // el español de América en Windows es es-MX, es-AR…
            if (Regex("(?i)^es[-_](?!es\\b)").containsMatchIn(d)) "es-419" else Codigos.firstOrNull { it.equals(d, true) } ?: Codigos.firstOrNull { it.equals(d.substringBefore('-').substringBefore('_'), true) }
        }
        else -> codigo
    }

    private fun ofrecidos(mios: List<String>, todos: Boolean) = idiomasParaElegir(Codigos, mios, todos)

    fun leer(p: PreferenciasReproductor): EleccionCine {
        enEspera?.let { return it.copy(idiomas = ofrecidos(it.mios, it.todosLosIdiomas)) }
        val d = p.datos
        val base = EleccionCine(calidades = d.calidades, todosLosIdiomas = d.todosLosIdiomas, idiomas = ofrecidos(d.idiomas, d.todosLosIdiomas), mios = d.idiomas)
        if (!ArranqueCine.listo.value) return base
        val a = PlayerSettingsRepository.uiState.value
        val audio = favorito(a.preferredAudioLanguage)
        return base.copy(
            automatica = a.streamAutoPlayMode != StreamAutoPlayMode.MANUAL, audio = audio,
            conSubtitulos = a.preferredSubtitleLanguage != SubtitleLanguageOption.NONE,
            subtitulos = idiomaDe(a.preferredSubtitleLanguage) ?: d.idiomaSubtitulos ?: IdiomasDeFabrica.first(),
        )
    }

    /** El idioma favorito guardado en Nuvio como lo enseña AIO: un idioma o [IdiomaOriginal]. */
    private fun favorito(codigo: String?): String = when (codigo) {
        AudioLanguageOption.ORIGINAL, AudioLanguageOption.DEFAULT -> IdiomaOriginal
        else -> idiomaDe(codigo) ?: IdiomasDeFabrica.first()
    }

    fun guardar(e: EleccionCine, p: PreferenciasReproductor) {
        // elegir un idioma que no era de los tuyos lo agrega
        val mios = (e.mios + listOf(e.audio, e.subtitulos).filter { it in Codigos }).distinct()
        p.cambiar { it.copy(calidades = e.calidades, idiomas = mios, todosLosIdiomas = e.todosLosIdiomas, idiomaSubtitulos = e.subtitulos) }
        if (ArranqueCine.listo.value) { enEspera = null; aplicar(e); return }
        val habia = enEspera != null
        enEspera = e.copy(mios = mios)
        if (!habia) alcance.launch {
            ArranqueCine.listo.first { it }
            enEspera?.let(::aplicar)
            enEspera = null
        }
    }

    private fun aplicar(e: EleccionCine) {
        val r = PlayerSettingsRepository
        r.ensureLoaded()
        val modo = r.uiState.value.streamAutoPlayMode
        if (!e.automatica) r.setStreamAutoPlayMode(StreamAutoPlayMode.MANUAL)
        else if (modo == StreamAutoPlayMode.MANUAL) r.setStreamAutoPlayMode(StreamAutoPlayMode.BEST_MATCH)
        r.setPreferredAudioLanguage(e.audio)
        val antes = r.uiState.value.preferredSubtitleLanguage
        r.setPreferredSubtitleLanguage(if (e.conSubtitulos) e.subtitulos else SubtitleLanguageOption.NONE)
        // «siempre» es siempre: con los forzados encendidos, si el audio ya está en tu idioma no saldrían
        if (e.conSubtitulos && antes == SubtitleLanguageOption.NONE) forzados(false)
    }

    private fun forzados(si: Boolean) {
        val r = PlayerSettingsRepository
        val estilo = r.uiState.value.subtitleStyle
        if (estilo.useForcedSubtitles != si) r.setSubtitleStyle(estilo.copy(useForcedSubtitles = si))
    }

    /**
     * Pone los valores de fábrica de AIO en lo que nunca se eligió (fuente automática, audio latino y subtítulos en español) y
     * traduce lo que AIO ya no ofrece. Se llama en cada arranque, con el perfil ya puesto; lo que elegiste no se toca.
     */
    fun deFabrica() {
        val r = PlayerSettingsRepository
        r.ensureLoaded()
        val g = PlayerSettingsStorage
        if (g.loadStreamAutoPlayMode() == null) r.setStreamAutoPlayMode(StreamAutoPlayMode.BEST_MATCH)
        if (g.loadPreferredAudioLanguage() == null) r.setPreferredAudioLanguage(IdiomasDeFabrica.first())
        else if (r.uiState.value.preferredAudioLanguage == AudioLanguageOption.DEFAULT) r.setPreferredAudioLanguage(AudioLanguageOption.ORIGINAL)
        serviciosDeFabrica()
        eraForzados = r.uiState.value.preferredSubtitleLanguage == SubtitleLanguageOption.FORCED
        if (g.loadPreferredSubtitleLanguage() == null) r.setPreferredSubtitleLanguage(IdiomasDeFabrica.first())
        else if (eraForzados) { r.setPreferredSubtitleLanguage(SubtitleLanguageOption.NONE); forzados(true) }
    }

    /**
     * Las fichas con TMDB, las calificaciones de MDBList y los torrents (P2P) vienen encendidos. Solo se pone lo que nunca se
     * tocó (no hay nada guardado); lo que apagaste sigue apagado. Sin su clave, TMDB y MDBList no hacen nada.
     */
    internal fun serviciosDeFabrica() {
        if (TmdbSettingsStorage.loadEnabled() == null) TmdbSettingsRepository.setEnabled(true)
        if (MdbListSettingsStorage.loadEnabled() == null) MdbListSettingsRepository.setEnabled(true)
        if (P2pSettingsRepository.isVisible && P2pSettingsStorage.loadP2pEnabled() == null) P2pSettingsRepository.setP2pEnabled(true)
        // sin subida: se descarga pero no se comparte (solo si nunca se eligió)
        if (P2pSettingsRepository.isVisible && P2pSettingsStorage.loadEnableUpload() == null) P2pSettingsRepository.setEnableUpload(false)
    }

    private var eraForzados = false

    /**
     * Una sola vez por instalación, con Nuvio listo: de fábrica Nuvio pone solo los subtítulos forzados cuando el audio ya está en
     * tu idioma, que no es ni «siempre» ni «nunca». Después de esto, los forzados son los que tú enciendas.
     */
    fun ponerAlDia(p: PreferenciasReproductor) {
        if (p.datos.alDia >= AlDia) return
        if (!eraForzados) forzados(false)
        p.cambiar { it.copy(alDia = AlDia) }
    }

    private const val AlDia = 20

    /** Los idiomas que el reproductor enseña en sus subtítulos. */
    fun idiomasDeSubtitulos(d: DatosReproductor): List<String> = buildList {
        addAll(d.idiomas)
        // casi todos los subtítulos dicen «spa» a secas: con el latino van también
        if ("es-419" in d.idiomas) add("es")
        if ("pt-BR" in d.idiomas) add("pt")
    }.distinct()

    // ───────────── Elegir la fuente ─────────────

    fun preferencia(d: DatosReproductor): PreferenciaFuente {
        val a = PlayerSettingsRepository.uiState.value
        return PreferenciaFuente(d.calidades[0], favorito(a.preferredAudioLanguage), idiomaDe(a.preferredSubtitleLanguage), segunda = d.calidades[1], hdr = PantallaHdr.activo)
    }

    /** Lo que se busca con un botón «4K Latino» ([objetivo]) o, sin él, con Reproducir. */
    fun preferencia(d: DatosReproductor, objetivo: String?): PreferenciaFuente {
        val normal = preferencia(d)
        val o = ObjetivoFuente.de(objetivo) ?: return normal
        return normal.copy(calidad = o.calidad, segunda = null, idioma = o.idioma)
    }

    /** Las que cumplen, de la mejor a la peor, para la reproducción automática de Nuvio. */
    fun conectar(datos: () -> DatosReproductor, preferencias: PreferenciasReproductor? = null) {
        if (preferencias != null) alcance.launch { ArranqueCine.listo.first { it }; ponerAlDia(preferencias) }
        StreamBestMatch.matching = { l, objetivo ->
            val original = MetaDetailsRepository.uiState.value.meta?.language
            FuenteAutomatica.ordenar(l, preferencia(datos(), objetivo)) { it.datos(original) }.filter { it.second.cumple }.map { it.first }
        }
    }
}

/** Lo que una fuente dice de sí misma. [idiomaOriginal]: el de la película (código o nombre en inglés). */
internal fun StreamItem.datos(idiomaOriginal: String?): DatosFuente {
    val analizado = clientResolve?.stream?.raw?.parsed
    val texto = listOfNotNull(
        name, title, description, behaviorHints.filename, clientResolve?.filename ?: clientResolve?.torrentName, debridCacheStatus?.cachedName, analizado?.resolution,
    ).distinct().joinToString("\n") + analizado?.languages.orEmpty().joinToString("") { l ->
        // «es» suelto no se lee en un texto: «Spanish» sí
        "\n" + if (l.length == 2) java.util.Locale.forLanguageTag(l).getDisplayLanguage(java.util.Locale.ENGLISH) else l
    }
    val enCache = debridCacheStatus?.state == StreamDebridCacheState.CACHED || clientResolve?.isCached == true
    return DatosFuente(
        texto = texto,
        semillas = FuenteAutomatica.semillas(texto),
        bytes = behaviorHints.videoSize ?: debridCacheStatus?.cachedSize ?: clientResolve?.stream?.raw?.size ?: FuenteAutomatica.bytes(texto),
        alInstante = enCache || playableDirectUrl != null,
        subtitulos = externalSubtitles.map { it.language },
        esEpisodio = clientResolve?.episode != null || Regex("""(?i)\bs\d{1,2}[ .]?e\d{1,3}\b|\b\d{1,2}x\d{2}\b""").containsMatchIn(texto),
        idiomaOriginal = idiomaOriginal?.trim()?.takeIf { it.isNotEmpty() }?.let { com.nuvio.app.features.player.normalizeLanguageCode(it) },
    )
}
