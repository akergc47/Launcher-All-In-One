package com.nuvio.app.features.trailer

/** El navegador con el que se piden los videos de YouTube (el mismo con el que se buscó su dirección). */
internal fun agenteDeTrailers(): String? = TrailerExtractionPlatform.defaultHeaders["user-agent"]
