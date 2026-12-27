package com.aio.juegos

import com.aio.juegos.motor.InfoSteam
import com.aio.juegos.motor.PrecioMasBajo
import com.aio.juegos.motor.tiendas.SteamLibrary

/** Un juego de una lista por etiqueta de SteamSpy, con cuántas reseñas positivas tiene. */
internal data class JuegoEtiqueta(val nombre: String, val positivas: Int = 0)

/** Un juego que comparte [etiquetas] con otro (se sabe por las listas por etiqueta de SteamSpy). */
internal data class CoincidenciaEtiquetas(val appId: String, val etiquetas: Set<String>, val positivas: Int = 0)

/** Con qué se buscan los parecidos a un juego: sus datos de Steam y los juegos que comparten sus etiquetas (por clave). */
internal data class BaseSimilares(
    val info: InfoSteam?,
    val comunes: Map<String, CoincidenciaEtiquetas> = emptyMap(),
    val sinRed: Boolean = false,
    /** Las etiquetas que tienen pocos juegos («Western»): compartir una dice más que compartir «Mundo abierto». */
    val raras: Set<String> = emptySet(),
)

/**
 * «Juegos similares» de la página de un juego: los 10 de Descubrir que más se le parecen. Cuenta lo que comparten (las
 * etiquetas propias del juego, como «Western», valen más que las que tiene casi todo, como «Acción»), sus géneros y si son
 * de la misma saga. Si el catálogo no da 10 parecidos, se completan con lo más reciente de tus fuentes, y se dice.
 */
internal object Similares {
    const val Cuantos = 10

    /** Etiquetas que dicen poco de a qué se parece un juego. */
    private val comunes = setOf(
        "Action", "Adventure", "Indie", "Casual", "Singleplayer", "Multiplayer", "Co-op", "Online Co-Op", "Local Co-Op", "Local Multiplayer",
        "Great Soundtrack", "Atmospheric", "2D", "3D", "First-Person", "Third Person", "Controller", "Story Rich", "Violent", "Gore", "Mature",
        "Masterpiece", "Difficult", "Realistic", "Colorful", "Funny", "Free to Play", "Early Access", "Moddable", "PvP", "PvE", "Classic",
        "Beautiful", "Emotional", "Family Friendly", "Nudity", "Sexual Content", "Replay Value", "Fast-Paced", "Cinematic", "Remake", "VR",
        "Choices Matter", "Multiple Endings", "Female Protagonist", "Exploration", "Relaxing", "Cute", "Short", "Epic", "Addictive",
    )

    /** Las etiquetas que de verdad dicen a qué se parece, en su orden (de la más votada a la menos). */
    fun propias(etiquetas: List<String>, cuantas: Int = 5): List<String> = etiquetas.filter { it !in comunes }.take(cuantas)

    /** Las que no se muestran en Descubrir, para decir qué tienen en común (en español). */
    private val otras = mapOf(
        "Third-Person Shooter" to "Shooter", "Action Roguelike" to "Roguelike", "Rogue-like" to "Roguelike", "Rogue-lite" to "Roguelite", "Western" to "Western", "Zombies" to "Zombis", "Medieval" to "Medieval", "Fantasy" to "Fantasía", "Dark Fantasy" to "Fantasía oscura",
        "Sci-fi" to "Ciencia ficción", "Space" to "Espacio", "Cyberpunk" to "Cyberpunk", "Anime" to "Anime", "Mythology" to "Mitología",
        "Crafting" to "Fabricar objetos", "Base Building" to "Construir bases", "Building" to "Construcción", "Tactical" to "Táctica", "Military" to "Militar",
        "War" to "Guerra", "World War II" to "Segunda Guerra Mundial", "Magic" to "Magia", "Dragons" to "Dragones", "Vampire" to "Vampiros",
        "Post-apocalyptic" to "Postapocalíptico", "Historical" to "Histórico", "Pixel Graphics" to "Pixel art", "Mystery" to "Misterio", "Detective" to "Detectives",
        "Driving" to "Manejar", "Automobile Sim" to "Simulación de autos", "Tower Defense" to "Defensa de torres", "Management" to "Gestión", "Physics" to "Física",
        "Parkour" to "Parkour", "Dungeon Crawler" to "Mazmorras", "Loot" to "Botín", "Looter Shooter" to "Shooter", "Team-Based" to "En equipo", "Hero Shooter" to "Shooter",
        "Superhero" to "Superhéroes", "Robots" to "Robots", "Pirates" to "Piratas", "Ninja" to "Ninjas", "Dinosaurs" to "Dinosaurios", "Aliens" to "Extraterrestres",
        "Crime" to "Crimen", "Horses" to "Caballos", "Bullet Hell" to "Bullet hell", "Immersive Sim" to "Simulador inmersivo", "Precision Platformer" to "Plataformas",
    )

    /** Una etiqueta en español (null: no se tradujo y no se muestra). */
    fun enEspanol(e: String): String? = VistaCatalogo.etiqueta(e) ?: otras[e]

    private val palabrasVacias = setOf("the", "of", "a", "an", "and", "el", "la", "los", "las", "de", "game", "super")

    /** ¿Son de la misma saga? Sus nombres empiezan igual: dos palabras o, si el nombre es corto, una («hades» y «hades ii»). */
    fun mismaSaga(a: String, b: String): Boolean {
        val x = a.split(' ').filter { it !in palabrasVacias }
        val y = b.split(' ').filter { it !in palabrasVacias }
        val iguales = x.zip(y).takeWhile { (p, q) -> p == q }.size
        return iguales >= 2 || (iguales == 1 && x[0].length >= 4 && minOf(x.size, y.size) == 1 && maxOf(x.size, y.size) <= 3)
    }

    /** Cuánto se parecen y qué tienen en común (en español). */
    private class Parecido(val j: JuegoCatalogo, val puntos: Int, val saga: Boolean, val comunes: List<String>, val resenas: Int)

    /** De cuántos puntos en adelante se dice que se parecen. */
    private const val Minimo = 3

    /**
     * Los [Cuantos] de [catalogo] para el juego [nombre] (sin él mismo; los que ya tienes, [mios], solo si no alcanza).
     * [generos]: los que se saben por la biblioteca, si Steam no dijo nada. [fijo]: el que tiene el enfoque; si estaba en
     * [previos] se queda en su lugar aunque lleguen otros mejores.
     */
    fun elegir(
        nombre: String,
        base: BaseSimilares,
        catalogo: List<JuegoCatalogo>,
        datos: Map<String, InfoSteam>,
        generos: Set<GeneroJuego> = emptySet(),
        mios: Set<String> = emptySet(),
        precio: (String) -> PrecioMasBajo? = { null },
        previos: List<String> = emptyList(),
        fijo: String? = null,
    ): List<SimilarFicha> {
        val clave = NombresCatalogo.clave(nombre)
        val app = base.info?.appId
        val propias = propias(base.info?.etiquetas.orEmpty()).toSet()
        val deBase = VistaCatalogo.generos(base.info).ifEmpty { generos }
        val candidatos = catalogo.filter { it.clave != clave && (app.isNullOrBlank() || datos[it.clave]?.appId != app) }
        val medidos = candidatos.map { j ->
            val info = datos[j.clave]?.takeIf { !it.sinSteam }
            val c = base.comunes[j.clave]
            val etiquetas = (info?.etiquetas.orEmpty().toSet() + c?.etiquetas.orEmpty()) intersect propias
            val g = VistaCatalogo.generos(info) intersect deBase
            val saga = mismaSaga(clave, j.clave)
            // «FPS» y «Shooter» son lo mismo: cuentan una vez; las raras primero
            val porNombre = propias.filter { it in etiquetas }.sortedBy { it !in base.raras }.groupBy { enEspanol(it) ?: it }
            val comun = (porNombre.keys.filter { k -> porNombre.getValue(k).any { enEspanol(it) != null } } + g.map { it.titulo }).distinct()
            val puntos = porNombre.values.sumOf { es -> if (es.any { it in base.raras }) 5L else 3L }.toInt() + g.size + (if (saga) 6 else 0)
            Parecido(j, puntos, saga, comun, maxOf((info?.positivas ?: 0) + (info?.negativas ?: 0), c?.positivas ?: 0))
        }
        // los que ya tienes van al final: lo que se busca aquí son juegos por descubrir
        val orden = compareBy<Parecido> { it.j.clave in mios }
        val parecidos = medidos.filter { it.puntos >= Minimo }
            .sortedWith(orden.thenByDescending { it.puntos }.thenByDescending { it.resenas }.thenBy { it.j.nombre })
        val resto = if (parecidos.size >= Cuantos) emptyList()
        else medidos.filter { it.puntos < Minimo }.sortedWith(orden.thenByDescending { it.puntos }.thenByDescending { it.j.agregadoMs }.thenBy { it.j.nombre })
        val lista = (parecidos + resto).take(Cuantos).toMutableList()
        val lugar = previos.indexOf(fijo)
        if (fijo != null && lugar in 0 until Cuantos) medidos.firstOrNull { it.j.clave == fijo }?.let { f ->
            lista.removeAll { it.j.clave == fijo }
            lista.add(lugar.coerceAtMost(lista.size), f)
            while (lista.size > Cuantos) lista.removeAt(if (lugar == lista.lastIndex) lista.lastIndex - 1 else lista.lastIndex)
        }
        return lista.map { p ->
            val t = VistaCatalogo.tarjeta(p.j, datos[p.j.clave], precio(p.j.clave))
            SimilarFicha(
                id = t.id, nombre = t.nombre, detalle = t.detalle, color = t.color,
                // en la lista mide 33 × 48: con la chica basta
                portada = (t.portada ?: base.comunes[p.j.clave]?.let { SteamLibrary.coverUrlSmall(it.appId) })?.replace("library_600x900_2x.jpg", "library_600x900.jpg"),
                precio = t.precio, parecido = p.puntos >= Minimo,
                motivo = when {
                    p.saga -> "De la misma saga"
                    p.puntos >= Minimo && p.comunes.isEmpty() -> "De temática parecida"
                    p.puntos >= Minimo -> "En común: " + p.comunes.take(3).joinToString(" · ")
                    p.puntos > 0 -> "También es de ${p.comunes.take(2).joinToString(" y ").lowercase()}"
                    else -> "Reciente en tus fuentes"
                },
            )
        }
    }

    /** Los géneros de la biblioteca como los de Descubrir. */
    fun generosDe(c: Set<Categoria>): Set<GeneroJuego> = c.mapNotNull {
        when (it) {
            Categoria.Accion -> GeneroJuego.Accion
            Categoria.Shooter -> GeneroJuego.Shooter
            Categoria.Carreras -> GeneroJuego.Carreras
            Categoria.Rpg -> GeneroJuego.RPG
            Categoria.Indie -> GeneroJuego.Indie
            else -> null
        }
    }.toSet()
}
