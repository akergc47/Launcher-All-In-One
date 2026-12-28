package com.aio.sistema

/** Hay un juego abierto: AIO mira menos seguido lo suyo (controles nuevos, procesos) para no quitarle procesador. Lo pone AppAio. */
internal object Jugando { @Volatile var si = false }
