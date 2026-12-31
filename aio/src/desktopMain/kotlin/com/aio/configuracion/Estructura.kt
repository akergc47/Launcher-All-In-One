package com.aio.configuracion

import androidx.compose.ui.graphics.vector.ImageVector
import com.aio.cine.PaginaCine
import com.aio.ui.AioIconos

/*
 * Cómo está ordenada Configuración: una sola lista larga, con sus secciones ([GrupoAjustes], las del índice de la
 * izquierda) y, dentro, apartados ([PaginaAjustes] o, en Cine, PaginaCine). Todo se abre por nombre, nunca por número. El
 * buscador encuentra cualquier fila que exista ([buscarAjustes]); abajo están las otras palabras con que se busca cada una.
 */

/** Las secciones de Configuración, en orden de uso. [descripcion]: lo que contiene, en una línea. */
enum class GrupoAjustes(val nombre: String, val icono: () -> ImageVector, val descripcion: String) {
    PantallaSonido("Pantalla y sonido", { AioIconos.Monitor }, "Tema de inicio, color, tamaño, letra, sonidos, video de inicio y salvapantallas"),
    Controles("Control", { AioIconos.Juegos }, "Tu control, el teclado en pantalla y el puntero"),
    Juegos("Juegos", { AioIconos.Biblioteca }, "Biblioteca, tiendas, descargas y qué pasa al jugar"),
    Musica("Música", { AioIconos.Musica }, "Aspecto, sonido, descargas, letras y tu música"),
    Cine("Cine", { AioIconos.Cine }, "Fuentes, idiomas, complementos, catálogos y servicios"),
    Cuentas("Cuentas", { AioIconos.Llave }, "Las claves gratis que usan Juegos, Cine y las descargas"),
    SistemaDatos("Sistema", { AioIconos.Carpeta }, "Actualizaciones, inicio con Windows, espacio y respaldo"),
    Ayuda("Ayuda", { com.aio.ui.IconosAyuda.Ayuda }, "Las guías de primera vez y qué cambió en cada versión"),
}

/** Los apartados de Configuración (menos los de Cine, que son [PaginaCine]). */
enum class PaginaAjustes(val grupo: GrupoAjustes, val nombre: String) {
    Aspecto(GrupoAjustes.PantallaSonido, "Inicio, color y hora"),
    Sonidos(GrupoAjustes.PantallaSonido, "Sonidos y animaciones"),
    VideoInicio(GrupoAjustes.PantallaSonido, "Video de inicio"),
    Salvapantallas(GrupoAjustes.PantallaSonido, "Salvapantallas"),

    Control(GrupoAjustes.Controles, "Control y botones"),
    Teclado(GrupoAjustes.Controles, "Teclado en pantalla y puntero"),

    Biblioteca(GrupoAjustes.Juegos, "Biblioteca"),
    Tiendas(GrupoAjustes.Juegos, "Tiendas"),
    Fuentes(GrupoAjustes.Juegos, "Descargas de otras fuentes"),
    AlJugar(GrupoAjustes.Juegos, "Mientras juegas"),

    MusicaReproduccion(GrupoAjustes.Musica, "Aspecto y sonido"),
    MusicaDescargas(GrupoAjustes.Musica, "Descargas y espacio"),
    MusicaLetras(GrupoAjustes.Musica, "Letras"),
    MusicaPc(GrupoAjustes.Musica, "Música de mi PC"),

    Claves(GrupoAjustes.Cuentas, "Claves de servicios"),

    Actualizaciones(GrupoAjustes.SistemaDatos, "Actualizaciones"),
    InicioWindows(GrupoAjustes.SistemaDatos, "Inicio con Windows"),
    Carpetas(GrupoAjustes.SistemaDatos, "Almacenamiento"),
    Respaldo(GrupoAjustes.SistemaDatos, "Respaldo y configuración"),

    Ayuda(GrupoAjustes.Ayuda, "Guías y novedades"),

    ;

    companion object {
        /** Los apartados de [g] en su orden (Cine no tiene: son los de [PaginaCine]). */
        fun de(g: GrupoAjustes): List<PaginaAjustes> = entries.filter { it.grupo == g }
    }
}

/** Antes, en qué nivel quedaba el enfoque al abrir. Se conserva para quien abre por nombre: con una sola lista da igual. */
enum class NivelAjustes { Grupos, Paginas, Pagina }

private fun p(pagina: PaginaAjustes, clave: String) = ClaveAjuste(pagina, clave)

/** Otras palabras con las que se busca cada ajuste, además de su nombre, su apartado y su explicación. */
val PalabrasAjustes: Map<ClaveAjuste, String> = buildMap {
    put(p(PaginaAjustes.Aspecto, "color"), "acento tema colores morado azul verde rojo rosa")
    put(p(PaginaAjustes.Aspecto, "fondo"), "negro oled")
    put(p(PaginaAjustes.Aspecto, "temaInicio"), "órbita brasa galería carrusel 3d consola estilo diseño apariencia pantalla de inicio portadas fila logo")
    put(p(PaginaAjustes.Aspecto, "textoGrande"), "letra tamaño leer")
    put(p(PaginaAjustes.Aspecto, "tamanoInterfaz"), "escala zoom botones grandes chicos compacto monitor tv resolución dpi")
    put(p(PaginaAjustes.Aspecto, "formatoHora"), "reloj 12 24 horas")
    put(p(PaginaAjustes.Sonidos, "sonidosVolumen"), "sonido navegar clic silencio")
    put(p(PaginaAjustes.Sonidos, "misSonidos"), "carpeta wav ogg")
    put(p(PaginaAjustes.Sonidos, "transiciones"), "transiciones chispas entrada movimiento")
    put(p(PaginaAjustes.Sonidos, "reducir"), "batería ahorro")
    put(p(PaginaAjustes.VideoInicio, "videoActivo"), "intro arranque")
    put(p(PaginaAjustes.VideoInicio, "videoAleatorio"), "azar")
    put(p(PaginaAjustes.VideoInicio, "videoMensaje"), "saludo")
    put(p(PaginaAjustes.VideoInicio, "videoSubir"), "agregar video")
    put(p(PaginaAjustes.Salvapantallas, "salvaActivo"), "protector de pantalla screensaver inactividad reposo oled quemado")
    put(p(PaginaAjustes.Salvapantallas, "salvaMinutos"), "tiempo minutos inactividad")
    put(p(PaginaAjustes.Salvapantallas, "salvaSegundos"), "tiempo segundos duración cambiar cada intervalo")
    put(p(PaginaAjustes.Salvapantallas, "salvaQue"), "solo películas series juegos música mezcla")
    put(p(PaginaAjustes.Salvapantallas, "salvaInteresJuegos"), "recomendados sugerencias descubrir")
    put(p(PaginaAjustes.Salvapantallas, "salvaInteresCine"), "recomendadas sugerencias catálogos")
    put(p(PaginaAjustes.Salvapantallas, "salvaInteresMusica"), "recomendadas similares mix sugerencias")
    put(p(PaginaAjustes.Salvapantallas, "salvaProbar"), "ver muestra")
    put(p(PaginaAjustes.Control, "btn:A"), "remapear botones intercambiar")
    put(p(PaginaAjustes.Control, "estiloBotones"), "xbox playstation nintendo glifos")
    put(p(PaginaAjustes.Control, "vibracion"), "vibrar")
    put(p(PaginaAjustes.Control, "zonaMuerta"), "stick joystick")
    put(p(PaginaAjustes.Control, "probarBotones"), "prueba")
    put(p(PaginaAjustes.Teclado, "tecladoSolo"), "teclado en pantalla touch táctil dedo")
    put(p(PaginaAjustes.Teclado, "tecladoPosicion"), "arriba abajo")
    put(p(PaginaAjustes.Teclado, "punteroActivo"), "ratón mouse stick velocidad zona muerta desplazamiento scroll")
    put(p(PaginaAjustes.Biblioteca, "ocultos"), "escondidos")
    put(p(PaginaAjustes.Biblioteca, "animadas"), "gif webp")
    put(p(PaginaAjustes.Biblioteca, "iconoTienda"), "steam epic")
    put(p(PaginaAjustes.Biblioteca, "amigos"), "steam amigos")
    put(p(PaginaAjustes.Biblioteca, "animacionInicio"), "jugar sonido")
    put(p(PaginaAjustes.Biblioteca, "horas"), "steam gog epic tiempo jugado")
    put(p(PaginaAjustes.Biblioteca, "contarHoras"), "estadísticas")
    put(p(PaginaAjustes.Biblioteca, "calificaciones"), "reseñas estrellas howlongtobeat cuánto dura")
    put(p(PaginaAjustes.Tiendas, "tiendas"), "steam epic gog xbox ea ubisoft amazon battle.net")
    put(p(PaginaAjustes.Tiendas, "appsComoJuegos"), "programas")
    put(p(PaginaAjustes.Tiendas, "buscarAhora"), "actualizar")
    put(p(PaginaAjustes.Fuentes, "agregarFuente"), "json hydra")
    put(p(PaginaAjustes.Fuentes, "carpetaJuegos"), "descargas")
    put(p(PaginaAjustes.Fuentes, "aLaVez"), "simultáneas")
    put(p(PaginaAjustes.Fuentes, "extraer"), "zip rar")
    put(p(PaginaAjustes.Fuentes, "avisoDescarga"), "notificación barra verde progreso avance juego flotante posición atajo ocultar sonido completa")
    put(p(PaginaAjustes.AlJugar, "minimizar"), "rendimiento bandeja segundo plano ram memoria consumo recursos")
    put(p(PaginaAjustes.AlJugar, "pausarMusica"), "canción sonido")
    put(p(PaginaAjustes.AlJugar, "volver"), "restaurar bandeja")
    put(p(PaginaAjustes.AlJugar, "atajoLossless"), "fps escalado")
    put(p(PaginaAjustes.AlJugar, "rutaLossless"), "carpeta exe")
    put(p(PaginaAjustes.AlJugar, "prioridadBaja"), "rendimiento procesador")
    put(p(PaginaAjustes.MusicaReproduccion, "estilo"), "tarjetas barra tema diseño apariencia")
    put(p(PaginaAjustes.MusicaReproduccion, "salida"), "bocinas audífonos")
    put(p(PaginaAjustes.MusicaDescargas, "carpeta"), "mover")
    put(p(PaginaAjustes.MusicaLetras, "traduccion"), "idioma traducir")
    put(p(PaginaAjustes.MusicaPc, "pc:agregar"), "mi pc archivos")
    put(p(PaginaAjustes.InicioWindows, "inicioWindows"), "arranque encender")
    put(p(PaginaAjustes.Actualizaciones, "actualizar"), "versión nueva github descargar reiniciar buscar")
    put(p(PaginaAjustes.Actualizaciones, "actualizarSola"), "automática automáticamente versión")
    put(p(PaginaAjustes.Carpetas, "carpetaPrincipal"), "documentos carpeta")
    put(p(PaginaAjustes.Carpetas, "limiteCache"), "espacio disco caché portadas")
    put(p(PaginaAjustes.Carpetas, "borrarSeguro"), "borrar imágenes guardadas caché liberar espacio portadas pósteres limpiar")
    put(p(PaginaAjustes.Carpetas, "espacio"), "borrar portadas pósteres capturas tráileres música registros logs actualizaciones caché limpiar")
    put(p(PaginaAjustes.Carpetas, "instaladores"), "borrar zip rar iso instaladores setup descargados")
    put(p(PaginaAjustes.Respaldo, "configExportar"), "guardar pasar otra pc json claves complementos fuentes copia de seguridad contraseña")
    put(p(PaginaAjustes.Respaldo, "configImportar"), "traer restaurar json claves complementos fuentes")
    put(p(PaginaAjustes.Respaldo, "respaldoExportar"), "copia de seguridad zip exportar")
    put(p(PaginaAjustes.Respaldo, "respaldoImportar"), "importar restaurar")
    put(p(PaginaAjustes.Ayuda, "verGuia"), "ayuda tutorial instrucciones cómo se usa primera vez botones")
    put(p(PaginaAjustes.Ayuda, "verNovedades"), "ayuda cambios versión actualización nuevo mejoras correcciones")
    put(p(PaginaAjustes.Control, "btn:otros"), "volumen mini reproductor imagen en imagen menú lateral pestaña gatillos")
    put(p(PaginaAjustes.Claves, "s:nuvio"), "iniciar sesión correo contraseña código perfil sincronizar cine")
    for (s in ServicioClave.entries) put(p(PaginaAjustes.Claves, claveDe(s)), "clave api cuenta ${s.uso}")
}

/** La fila de la clave de [s] en Cuentas. */
fun claveDe(s: ServicioClave) = "clave:${s.name}"

/** Lo que el buscador reconoce además del nombre de cada página de Cine, para los ajustes que viven en ella. */
private fun palabrasDe(p: PaginaCine): String = when (p) {
    PaginaCine.Fuentes -> "calidad 4k 1080p automática mejor fuente intro créditos siguiente episodio"
    PaginaCine.Idiomas -> "latino español doblado pista sincronizar tipografía letra"
    PaginaCine.Complementos -> "addon addons plugins instalar ordenar prioridad mover arrastrar manifest"
    PaginaCine.Catalogos -> "netflix disney streaming plataformas carpetas filas inicio activar desactivar todos ordenar mover arrastrar colecciones seguir viendo"
    PaginaCine.VistaPrevia -> "poster póster abrir grande fondo detenerse enfocar tráiler trailer video sonido volumen aviso estreno"
    PaginaCine.Servicios -> "nuvio cuenta iniciar sesión perfil sincronizar debrid torbox trakt tmdb mdblist p2p torrent calificaciones"
    PaginaCine.SesentaFps -> "lossless scaling fotogramas"
    PaginaCine.Avanzado -> "frecuencia monitor hz hercios decodificador rtx opengl botones reproductor ficha"
}

/** Un resultado del buscador: un ajuste ([fila]) o un apartado (sin clave: lleva a su primer ajuste). */
class ResultadoBusqueda(val titulo: String, val donde: String, val clave: ClaveAjuste, val fila: ElementoLista.Fila? = null)

/** «Camión» → «camion»: para comparar sin acentos ni mayúsculas. */
internal fun normalizar(s: String): String =
    java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

/**
 * Lo que encuentra el buscador para [consulta] entre las [filas] que hay ahora (y los apartados donde están): cada palabra
 * escrita tiene que estar en el nombre, el apartado, la sección, la explicación o las otras palabras. Primero lo que empieza
 * igual, luego lo que lo trae en el nombre y al final lo que solo lo menciona; a igual, el nombre más corto.
 */
fun buscarAjustes(consulta: String, filas: List<ElementoLista.Fila>): List<ResultadoBusqueda> {
    val palabras = normalizar(consulta).split(Regex("\\s+")).filter { it.isNotBlank() }
    if (palabras.isEmpty()) return emptyList()
    fun puntos(titulo: String, cerca: String, explicacion: String): Int? {
        val t = normalizar(titulo)
        val c = "$t ${normalizar(cerca)}"
        return when {
            t.startsWith(palabras.first()) && palabras.all { it in c } -> 0
            palabras.all { it in t } -> 1
            palabras.all { it in c } -> 2
            palabras.all { it in "$c ${normalizar(explicacion)}" } -> 3
            else -> null
        }
    }
    val apartados = filas.map { it.pagina }.distinct().mapNotNull { pag ->
        val seccion = pag.seccionDeAjustes.nombre
        puntos(pag.nombreDeApartado, "$seccion ${(pag as? PaginaCine)?.let(::palabrasDe).orEmpty()}", "")
            ?.let { it to ResultadoBusqueda(pag.nombreDeApartado, seccion, ClaveAjuste(pag)) }
    }
    val ajustes = filas.mapNotNull { x ->
        val seccion = x.pagina.seccionDeAjustes.nombre
        // lo que hay dentro de un panel («Más opciones») lleva a él
        val dentro = (x.fila as? com.aio.cine.FilaPanel)?.let { f -> f.contenido().flatMap { g -> g.filas.map { it.titulo } }.joinToString(" ") }.orEmpty()
        puntos(x.fila.titulo, "${x.pagina.nombreDeApartado} $seccion ${PalabrasAjustes[x.clave].orEmpty()}", "${x.fila.explicacion} $dentro")
            ?.let { it to ResultadoBusqueda(x.fila.titulo, "$seccion › ${x.pagina.nombreDeApartado}", x.clave, x) }
    }
    return (apartados + ajustes).sortedWith(compareBy({ it.first }, { it.second.titulo.length })).map { it.second }
}
