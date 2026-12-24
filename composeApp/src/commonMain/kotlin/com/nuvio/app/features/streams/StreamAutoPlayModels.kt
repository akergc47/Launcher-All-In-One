package com.nuvio.app.features.streams

enum class StreamAutoPlayMode {
    MANUAL,
    FIRST_STREAM,
    REGEX_MATCH,
    /** AIO: la que mejor cumple lo que pediste (calidad, idioma y subtítulos); la elige [StreamBestMatch]. */
    BEST_MATCH,
}

/**
 * AIO: quién ordena las fuentes en [StreamAutoPlayMode.BEST_MATCH]. Devuelve solo las que cumplen, de la mejor a la peor;
 * sin nadie que las ordene, ninguna (se elige a mano).
 */
object StreamBestMatch {
    @kotlin.concurrent.Volatile
    var matching: (streams: List<StreamItem>, target: String?) -> List<StreamItem> = { _, _ -> emptyList() }

    /**
     * What the "4K Latino" button of the title being watched asked for (null: opened another way). Falling back to another
     * source and the next episode keep looking for the same.
     */
    @kotlin.concurrent.Volatile
    var sessionTarget: String? = null

    /** Lo más que se espera a que alguna cumpla antes de mostrar la lista. */
    const val MAX_WAIT_MILLIS = 15_000L
}

enum class StreamAutoPlaySource {
    ALL_SOURCES,
    INSTALLED_ADDONS_ONLY,
    ENABLED_PLUGINS_ONLY,
}
