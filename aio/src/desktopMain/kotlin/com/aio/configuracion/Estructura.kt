package com.aio.configuracion

import androidx.compose.ui.graphics.vector.ImageVector
import com.aio.avisos.CategoriaAviso
import com.aio.cine.PaginaCine
import com.aio.ui.AioIconos

/*
 * Cómo está ordenada Configuración: una sola lista larga, con sus secciones ([GrupoAjustes], las del índice de la
 * izquierda) y, dentro, apartados ([PaginaAjustes] o, en Cine, PaginaCine). Todo se abre por nombre, nunca por número. El
 * buscador encuentra cualquier fila que exista ([buscarAjustes]); abajo están las otras palabras con que se busca cada una.
 */

/** Las secciones de Configuración, en orden de uso. [descripcion]: lo que contiene, en una línea. */
enum class GrupoAjustes(val nombre: String, val icono: () -> ImageVector, val descripcion: String) {
    PantallaSonido("Pantalla y sonido", { AioIconos.Monitor }, "Color, letra, sonidos, avisos y video de inicio"),
    Controles("Control", { AioIconos.Juegos }, "Tu control, el teclado en pantalla y el puntero"),
    Juegos("Juegos", { AioIconos.Biblioteca }, "Biblioteca, tiendas, descargas y qué pasa al jugar"),
    Musica("Música", { AioIconos.Musica }, "Aspecto, reproducción, descargas, letras y tu música"),
    Cine("Cine", { AioIconos.Cine }, "Reproductor, fuentes, complementos y servicios de Cine"),
    Cuentas("Cuentas", { AioIconos.Llave }, "Las claves gratis que usan Juegos, Cine y las descargas"),
    SistemaDatos("Sistema", { AioIconos.Carpeta }, "Inicio con Windows, carpetas y respaldo"),
}

/** Los apartados de Configuración (menos los de Cine, que son [PaginaCine]). */
enum class PaginaAjustes(val grupo: GrupoAjustes, val nombre: String) {
    Aspecto(GrupoAjustes.PantallaSonido, "Color, fondo y hora"),
    Sonidos(GrupoAjustes.PantallaSonido, "Sonidos y movimiento"),
    Notificaciones(GrupoAjustes.PantallaSonido, "Notificaciones"),
    Efecto(GrupoAjustes.PantallaSonido, "Efecto de vidrio"),
    VideoInicio(GrupoAjustes.PantallaSonido, "Video de inicio"),

    Control(GrupoAjustes.Controles, "Control y botones"),
    Teclado(GrupoAjustes.Controles, "Teclado en pantalla"),
    Puntero(GrupoAjustes.Controles, "Puntero con la palanca"),

    Biblioteca(GrupoAjustes.Juegos, "Biblioteca y portadas"),
    Tiendas(GrupoAjustes.Juegos, "Tiendas"),
    Fuentes(GrupoAjustes.Juegos, "Descargas de otras fuentes"),
    AlJugar(GrupoAjustes.Juegos, "Mientras juegas"),
    Horas(GrupoAjustes.Juegos, "Horas y calificaciones"),

    MusicaAspecto(GrupoAjustes.Musica, "Aspecto"),
    MusicaReproduccion(GrupoAjustes.Musica, "Reproducción"),
    MusicaDescargas(GrupoAjustes.Musica, "Descargas y espacio"),
    MusicaLetras(GrupoAjustes.Musica, "Letras"),
    MusicaPc(GrupoAjustes.Musica, "Música de mi PC"),
    MusicaCuenta(GrupoAjustes.Musica, "Cuenta de YouTube Music"),
    MusicaMini(GrupoAjustes.Musica, "Mini reproductor y audio"),

    Claves(GrupoAjustes.Cuentas, "Claves de servicios"),

    InicioWindows(GrupoAjustes.SistemaDatos, "Inicio con Windows"),
    Carpetas(GrupoAjustes.SistemaDatos, "Carpetas y espacio"),
    Respaldo(GrupoAjustes.SistemaDatos, "Respaldo"),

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
    put(p(PaginaAjustes.Aspecto, "textoGrande"), "letra tamaño leer")
    put(p(PaginaAjustes.Aspecto, "formatoHora"), "reloj 12 24 horas")
    put(p(PaginaAjustes.Sonidos, "sonidosVolumen"), "sonido navegar clic silencio")
    put(p(PaginaAjustes.Sonidos, "misSonidos"), "carpeta wav ogg")
    put(p(PaginaAjustes.Sonidos, "transiciones"), "animaciones")
    put(p(PaginaAjustes.Sonidos, "reducir"), "batería ahorro")
    put(p(PaginaAjustes.Notificaciones, "emergentes"), "notificaciones avisos emergentes")
    put(p(PaginaAjustes.Notificaciones, "duracion"), "segundos notificaciones")
    put(p(PaginaAjustes.Efecto, "efecto"), "vidrio liquid glass transparencia apariencia")
    put(p(PaginaAjustes.Efecto, "intensidad"), "vidrio")
    put(p(PaginaAjustes.Efecto, "tinte"), "vidrio color")
    put(p(PaginaAjustes.Efecto, "aplica:Notificaciones"), "notificaciones avisos")
    put(p(PaginaAjustes.VideoInicio, "videoActivo"), "intro arranque")
    put(p(PaginaAjustes.VideoInicio, "videoAleatorio"), "azar")
    put(p(PaginaAjustes.VideoInicio, "videoMensaje"), "saludo")
    put(p(PaginaAjustes.VideoInicio, "videoSubir"), "agregar video")
    put(p(PaginaAjustes.Control, "btn:A"), "remapear botones intercambiar")
    put(p(PaginaAjustes.Control, "estiloBotones"), "xbox playstation nintendo glifos")
    put(p(PaginaAjustes.Control, "vibracion"), "vibrar")
    put(p(PaginaAjustes.Control, "zonaMuerta"), "stick joystick")
    put(p(PaginaAjustes.Control, "probarBotones"), "prueba")
    put(p(PaginaAjustes.Teclado, "tecladoSolo"), "teclado en pantalla")
    put(p(PaginaAjustes.Teclado, "tecladoPosicion"), "arriba abajo")
    put(p(PaginaAjustes.Puntero, "punteroActivo"), "ratón mouse stick")
    put(p(PaginaAjustes.Puntero, "punteroVelocidad"), "ratón")
    put(p(PaginaAjustes.Puntero, "punteroDesplazamiento"), "scroll")
    put(p(PaginaAjustes.Puntero, "punteroZona"), "stick")
    put(p(PaginaAjustes.Biblioteca, "tamano"), "chica grande enorme")
    put(p(PaginaAjustes.Biblioteca, "filtroAbrir"), "instalados")
    put(p(PaginaAjustes.Biblioteca, "ordenAbrir"), "ordenar")
    put(p(PaginaAjustes.Biblioteca, "ocultos"), "escondidos")
    put(p(PaginaAjustes.Biblioteca, "animadas"), "gif webp")
    put(p(PaginaAjustes.Biblioteca, "iconoTienda"), "steam epic")
    put(p(PaginaAjustes.Biblioteca, "amigos"), "steam amigos")
    put(p(PaginaAjustes.Biblioteca, "portadaAbrir"), "animación")
    put(p(PaginaAjustes.Biblioteca, "favorito"), "corazón animación")
    put(p(PaginaAjustes.Biblioteca, "animacionInicio"), "jugar sonido")
    put(p(PaginaAjustes.Biblioteca, "formatos"), "horizontal logo fondo")
    put(p(PaginaAjustes.Biblioteca, "buscarPortadas"), "steamgriddb")
    put(p(PaginaAjustes.Tiendas, "tienda:STEAM"), "steam epic gog xbox ea ubisoft amazon battle.net")
    put(p(PaginaAjustes.Tiendas, "appsComoJuegos"), "programas")
    put(p(PaginaAjustes.Tiendas, "buscarAhora"), "actualizar")
    put(p(PaginaAjustes.Fuentes, "agregarFuente"), "json hydra")
    put(p(PaginaAjustes.Fuentes, "carpetaJuegos"), "descargas")
    put(p(PaginaAjustes.Fuentes, "aLaVez"), "simultáneas")
    put(p(PaginaAjustes.Fuentes, "extraer"), "zip rar")
    put(p(PaginaAjustes.AlJugar, "minimizar"), "rendimiento")
    put(p(PaginaAjustes.AlJugar, "atajoLossless"), "fps escalado")
    put(p(PaginaAjustes.AlJugar, "rutaLossless"), "carpeta exe")
    put(p(PaginaAjustes.AlJugar, "prioridadBaja"), "rendimiento procesador")
    put(p(PaginaAjustes.Horas, "horas"), "steam gog epic tiempo")
    put(p(PaginaAjustes.Horas, "contarHoras"), "estadísticas")
    put(p(PaginaAjustes.Horas, "calificaciones"), "reseñas estrellas")
    put(p(PaginaAjustes.Horas, "cuantoDura"), "howlongtobeat duración")
    put(p(PaginaAjustes.MusicaAspecto, "estilo"), "tarjetas barra tema diseño apariencia letras")
    put(p(PaginaAjustes.MusicaDescargas, "carpeta"), "mover")
    put(p(PaginaAjustes.MusicaLetras, "traduccion"), "idioma traducir")
    put(p(PaginaAjustes.MusicaPc, "pc:agregar"), "mi pc archivos")
    put(p(PaginaAjustes.MusicaMini, "salida"), "bocinas audífonos")
    put(p(PaginaAjustes.InicioWindows, "inicioWindows"), "arranque encender")
    put(p(PaginaAjustes.Carpetas, "carpetaPrincipal"), "documentos")
    put(p(PaginaAjustes.Carpetas, "limiteCache"), "espacio disco")
    put(p(PaginaAjustes.Carpetas, "liberarCache"), "borrar caché")
    put(p(PaginaAjustes.Respaldo, "respaldoExportar"), "copia de seguridad zip exportar")
    put(p(PaginaAjustes.Respaldo, "respaldoImportar"), "importar restaurar")
    put(p(PaginaAjustes.Control, "btn:otros"), "volumen mini reproductor imagen en imagen menú lateral pestaña gatillos")
    for (c in CategoriaAviso.entries) put(p(PaginaAjustes.Notificaciones, "cat:${c.name}"), "notificaciones avisos")
    for (s in ServicioClave.entries) put(p(PaginaAjustes.Claves, claveDe(s)), "clave api cuenta ${s.uso}")
}

/** La fila de la clave de [s] en Cuentas. */
fun claveDe(s: ServicioClave) = "clave:${s.name}"

/** Lo que el buscador reconoce además del nombre de cada página de Cine, para los ajustes que viven en ella. */
private fun palabrasDe(p: PaginaCine): String = when (p) {
    PaginaCine.Fuentes -> "calidad 4k 1080p reproducir automática idioma latino mejor fuente"
    PaginaCine.Complementos -> "addon addons instalar ordenar prioridad mover arrastrar manifest"
    PaginaCine.Catalogos -> "netflix disney streaming plataformas carpetas filas inicio activar desactivar todos ordenar mover arrastrar colecciones"
    PaginaCine.VistaPrevia -> "poster póster abrir grande fondo detenerse enfocar tráiler trailer video sonido volumen audio idioma"
    PaginaCine.Notificaciones -> "aviso estreno estrenos serie inicio carrusel"
    PaginaCine.Reproductor -> "saltar adelantar atrasar segundos paso seek mantener acelerar miniatura vista previa mouse clic rueda"
    PaginaCine.Interfaz -> "botones del reproductor orden esconder hora termina a las capítulo intro créditos barra guía para padres datos técnicos bitrate"
    PaginaCine.Audio -> "retardo retraso sincronizar amplificación amplificar volumen decibeles sonidos fuertes modo noche diálogo voces salida audífonos bluetooth"
    PaginaCine.Video -> "aspecto recortar zoom estirar franjas negras recorte automático frecuencia monitor hz hercios igualar fotogramas fps"
    PaginaCine.Subtitulos -> "estilo tamaño color fondo contorno tipografía letra idioma"
    else -> ""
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
        puntos(x.fila.titulo, "${x.pagina.nombreDeApartado} $seccion ${PalabrasAjustes[x.clave].orEmpty()}", x.fila.explicacion)
            ?.let { it to ResultadoBusqueda(x.fila.titulo, "$seccion › ${x.pagina.nombreDeApartado}", x.clave, x) }
    }
    return (apartados + ajustes).sortedWith(compareBy({ it.first }, { it.second.titulo.length })).map { it.second }
}
