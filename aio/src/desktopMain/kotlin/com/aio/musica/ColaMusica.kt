package com.aio.musica

/**
 * La cola de reproducción, sin audio: el orden en que se oye, aleatorio y repetir. La usan el motor real y la
 * muestra (y las pruebas). No es estado de Compose: quien la usa publica [cola] e [indice] después de cada cambio.
 */
class ColaMusica(private val azar: kotlin.random.Random = kotlin.random.Random.Default) {
    /** El orden en que se oye. */
    var cola: List<CancionMusica> = emptyList()
        private set
    /** El orden original (para volver a él al quitar el aleatorio). */
    private var original: List<CancionMusica> = emptyList()
    var indice: Int = -1
        private set
    var aleatorio: Boolean = false
        private set
    var repetir: Repetir = Repetir.No
    var desde: RefColeccion? = null
        private set

    val actual: CancionMusica? get() = cola.getOrNull(indice)

    /** Pone [canciones] y empieza por [inicio]; con [enAleatorio] esa va primero y las demás revueltas. */
    fun poner(canciones: List<CancionMusica>, inicio: Int = 0, enAleatorio: Boolean = aleatorio, origen: RefColeccion? = null) {
        original = canciones
        desde = origen
        aleatorio = enAleatorio
        if (canciones.isEmpty()) { cola = emptyList(); indice = -1; return }
        val i = inicio.coerceIn(canciones.indices)
        if (enAleatorio) {
            val primera = canciones[i]
            cola = listOf(primera) + (canciones.take(i) + canciones.drop(i + 1)).shuffled(azar)
            indice = 0
        } else {
            cola = canciones
            indice = i
        }
    }

    /** Prende o apaga el aleatorio: la que suena sigue; lo que viene se revuelve o vuelve a su orden. */
    fun alternarAleatorio() {
        val a = actual
        aleatorio = !aleatorio
        if (a == null) return
        if (aleatorio) {
            val antes = cola.take(indice + 1)
            cola = antes + cola.drop(indice + 1).shuffled(azar)
        } else {
            cola = original
            indice = original.indexOfFirst { it.id == a.id }.takeIf { it >= 0 } ?: run {
                // la actual no estaba en la lista original (se agregó a la cola): se queda al principio
                cola = listOf(a) + original
                original = cola
                0
            }
        }
    }

    /** Lo que sigue; [automatico]: terminó la canción (con «Repetir una» se repite). null: se acabó la cola. */
    fun siguiente(automatico: Boolean = false): CancionMusica? {
        if (cola.isEmpty()) return null
        if (automatico && repetir == Repetir.Una) return actual
        return when {
            indice + 1 < cola.size -> { indice++; actual }
            repetir != Repetir.No -> {
                // vuelta a empezar (revuelta otra vez si va en aleatorio)
                if (aleatorio && cola.size > 2) cola = cola.shuffled(azar)
                indice = 0
                actual
            }
            else -> null
        }
    }

    /** La anterior (con «Repetir todo», de la primera pasa a la última). */
    fun anterior(): CancionMusica? {
        if (cola.isEmpty()) return null
        indice = when {
            indice > 0 -> indice - 1
            repetir == Repetir.Todo -> cola.lastIndex
            else -> 0
        }
        return actual
    }

    fun irA(i: Int): CancionMusica? {
        if (i !in cola.indices) return null
        indice = i
        return actual
    }

    /** «Reproducir después» ([despues]) o «Agregar a la cola» (al final). Sin cola, empieza una con ellas. */
    fun agregar(canciones: List<CancionMusica>, despues: Boolean) {
        if (canciones.isEmpty()) return
        if (cola.isEmpty()) { poner(canciones, 0, enAleatorio = false); return }
        val donde = if (despues) indice + 1 else cola.size
        cola = cola.take(donde) + canciones + cola.drop(donde)
        original = original + canciones
    }

    /** Quita la de [i] (si es la que suena, la que sigue queda en su lugar: el motor decide qué suena). */
    fun quitar(i: Int) {
        if (i !in cola.indices) return
        val quitada = cola[i]
        cola = cola.toMutableList().apply { removeAt(i) }
        original = original.toMutableList().apply { val j = indexOfFirst { it.id == quitada.id }; if (j >= 0) removeAt(j) }
        if (i < indice) indice--
        if (indice >= cola.size) indice = cola.lastIndex
    }

    fun mover(desdeI: Int, hasta: Int) {
        if (desdeI !in cola.indices || hasta !in cola.indices || desdeI == hasta) return
        cola = cola.toMutableList().apply { add(hasta, removeAt(desdeI)) }
        // la que suena sigue siendo la misma
        indice = when (indice) {
            desdeI -> hasta
            in (minOf(desdeI, hasta)..maxOf(desdeI, hasta)) -> if (desdeI < hasta) indice - 1 else indice + 1
            else -> indice
        }
    }

    /** Quita lo que viene después de la que suena. */
    fun limpiarSiguientes() {
        if (indice < 0) { cola = emptyList(); original = emptyList(); return }
        cola = cola.take(indice + 1)
        original = cola
    }

    fun vaciar() {
        cola = emptyList()
        original = emptyList()
        indice = -1
        desde = null
    }

    /** Cambia una canción de la cola por su versión nueva (p. ej. al terminar de descargarse). */
    fun actualizar(c: CancionMusica) {
        if (cola.none { it.id == c.id }) return
        cola = cola.map { if (it.id == c.id) c else it }
        original = original.map { if (it.id == c.id) c else it }
    }
}
