package com.aio.cine.nuvio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.cine.reproductor.DatosFuente
import com.aio.cine.reproductor.DatosReproductor
import com.aio.cine.reproductor.EleccionCine
import com.aio.cine.reproductor.FuenteAutomatica
import com.aio.cine.reproductor.IdiomasDeFabrica
import com.aio.cine.reproductor.PreferenciaFuente
import com.aio.cine.reproductor.PreferenciasReproductor
import com.aio.cine.reproductor.idiomasOfrecidos
import com.nuvio.app.features.details.MetaDetailsRepository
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

    fun leer(p: PreferenciasReproductor): EleccionCine {
        enEspera?.let { return it.copy(idiomas = idiomasOfrecidos(Codigos, it.mios, it.todosLosIdiomas, null)) }
        val d = p.datos
        if (!ArranqueCine.listo.value) return EleccionCine(calidad = d.calidadFuente, todosLosIdiomas = d.todosLosIdiomas, idiomas = idiomasOfrecidos(Codigos, d.idiomas, d.todosLosIdiomas, null), mios = d.idiomas)
        val a = PlayerSettingsRepository.uiState.value
        val audio = idiomaDe(a.preferredAudioLanguage) ?: IdiomasDeFabrica.first()
        return EleccionCine(
            automatica = a.streamAutoPlayMode != StreamAutoPlayMode.MANUAL, calidad = d.calidadFuente, audio = audio,
            conSubtitulos = a.preferredSubtitleLanguage != SubtitleLanguageOption.NONE,
            subtitulos = idiomaDe(a.preferredSubtitleLanguage) ?: d.idiomaSubtitulos ?: audio,
            todosLosIdiomas = d.todosLosIdiomas, idiomas = idiomasOfrecidos(Codigos, d.idiomas, d.todosLosIdiomas, null), mios = d.idiomas,
        )
    }

    fun guardar(e: EleccionCine, p: PreferenciasReproductor) {
        // elegir un idioma que no era de los tuyos lo agrega
        val mios = (e.mios + e.audio + e.subtitulos).distinct()
        p.cambiar { it.copy(calidadFuente = e.calidad, idiomas = mios, todosLosIdiomas = e.todosLosIdiomas, idiomaSubtitulos = e.subtitulos) }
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
        r.setPreferredSubtitleLanguage(if (e.conSubtitulos) e.subtitulos else SubtitleLanguageOption.NONE)
    }

    /** Enciende o apaga los subtítulos; al encenderlos vuelve el idioma de antes. */
    fun ponerSubtitulos(si: Boolean, p: PreferenciasReproductor) {
        val antes = PlayerSettingsRepository.uiState.value.preferredSubtitleLanguage
        if (si) PlayerSettingsRepository.setPreferredSubtitleLanguage(p.datos.idiomaSubtitulos ?: idiomaDe(PlayerSettingsRepository.uiState.value.preferredAudioLanguage) ?: IdiomasDeFabrica.first())
        else {
            idiomaDe(antes)?.let { x -> p.cambiar { it.copy(idiomaSubtitulos = x) } }
            PlayerSettingsRepository.setPreferredSubtitleLanguage(SubtitleLanguageOption.NONE)
        }
    }

    /** Quien nunca eligió cómo se escoge la fuente empieza con la automática. Se llama con el perfil ya puesto. */
    fun deFabrica() {
        PlayerSettingsRepository.ensureLoaded()
        if (PlayerSettingsStorage.loadStreamAutoPlayMode() == null) PlayerSettingsRepository.setStreamAutoPlayMode(StreamAutoPlayMode.BEST_MATCH)
    }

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
        return PreferenciaFuente(d.calidadFuente, idiomaDe(a.preferredAudioLanguage), idiomaDe(a.preferredSubtitleLanguage))
    }

    /** Las que cumplen, de la mejor a la peor, para la reproducción automática de Nuvio. */
    fun conectar(datos: () -> DatosReproductor) {
        StreamBestMatch.matching = { l ->
            val original = MetaDetailsRepository.uiState.value.meta?.language
            FuenteAutomatica.ordenar(l, preferencia(datos())) { it.datos(original) }.filter { it.second.cumple }.map { it.first }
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
