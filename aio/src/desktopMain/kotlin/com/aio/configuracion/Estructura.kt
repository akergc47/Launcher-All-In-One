package com.aio.configuracion

import androidx.compose.ui.graphics.vector.ImageVector
import com.aio.avisos.CategoriaAviso
import com.aio.cine.PaginaCine
import com.aio.ui.AioIconos

/*
 * Cómo está ordenada Configuración: una barra con los grupos por tema, la lista de páginas del grupo y la página.
 * Todo se abre por nombre (GrupoAjustes, PaginaAjustes, PaginaCine), nunca por número. El catálogo de abajo es lo que
 * encuentra el buscador: cada ajuste una sola vez, con la clave de enfoque de su fila para llevar el enfoque ahí.
 */

/** Los grupos de la barra de Configuración, en orden de uso. [descripcion]: lo que contiene, en una línea. */
enum class GrupoAjustes(val nombre: String, val icono: () -> ImageVector, val descripcion: String) {
    PantallaSonido("Pantalla y sonido", { AioIconos.Monitor }, "Color, letra, sonidos, avisos y video de inicio"),
    Controles("Controles y atajos", { AioIconos.Juegos }, "Tu control, el menú rápido, el teclado en pantalla y el puntero"),
    Juegos("Juegos", { AioIconos.Biblioteca }, "Biblioteca, tiendas, descargas y qué pasa al jugar"),
    Musica("Música", { AioIconos.Musica }, "Aspecto, reproducción, descargas, letras y tu música"),
    Cine("Cine", { AioIconos.Cine }, "Reproductor, fuentes, complementos y servicios de Cine"),
    Cuentas("Cuentas y claves", { AioIconos.Llave }, "Las claves gratis que usan Juegos, Cine y las descargas"),
    SistemaDatos("Sistema y datos", { AioIconos.Carpeta }, "Inicio con Windows, carpetas y respaldo"),
    AcercaDe("Acerca de", { AioIconos.Info }, "Versión de AIO y página del proyecto"),
}

/**
 * Las páginas de Configuración (menos las de Cine, que son [PaginaCine]). [musica]: el número de la página dentro de
 * Configuración › Música (lo usa `PaginaAjustesMusica`), -1 en las demás.
 */
enum class PaginaAjustes(val grupo: GrupoAjustes, val nombre: String, val icono: () -> ImageVector, val musica: Int = -1) {
    Aspecto(GrupoAjustes.PantallaSonido, "Color, fondo y hora", { AioIconos.Paleta }),
    Sonidos(GrupoAjustes.PantallaSonido, "Sonidos y movimiento", { AioIconos.Volumen }),
    Notificaciones(GrupoAjustes.PantallaSonido, "Notificaciones", { AioIconos.Campana }),
    Efecto(GrupoAjustes.PantallaSonido, "Efecto de vidrio", { AioIconos.Capas }),
    VideoInicio(GrupoAjustes.PantallaSonido, "Video de inicio", { AioIconos.Video }),

    Control(GrupoAjustes.Controles, "Control y botones", { AioIconos.Juegos }),
    MenuRapido(GrupoAjustes.Controles, "Menú rápido", { AioIconos.Cuadricula }),
    Teclado(GrupoAjustes.Controles, "Teclado en pantalla", { AioIconos.Teclado }),
    Puntero(GrupoAjustes.Controles, "Puntero con la palanca", { AioIconos.Raton }),

    Biblioteca(GrupoAjustes.Juegos, "Biblioteca y portadas", { AioIconos.Biblioteca }),
    Tiendas(GrupoAjustes.Juegos, "Tiendas", { AioIconos.Tienda }),
    Fuentes(GrupoAjustes.Juegos, "Descargas de otras fuentes", { AioIconos.Descargar }),
    AlJugar(GrupoAjustes.Juegos, "Mientras juegas", { AioIconos.Velocimetro }),
    Horas(GrupoAjustes.Juegos, "Horas y calificaciones", { AioIconos.Grafica }),

    MusicaAspecto(GrupoAjustes.Musica, "Aspecto", { AioIconos.Paleta }, musica = 6),
    MusicaReproduccion(GrupoAjustes.Musica, "Reproducción", { AioIconos.Jugar }, musica = 0),
    MusicaDescargas(GrupoAjustes.Musica, "Descargas y espacio", { AioIconos.Descargar }, musica = 1),
    MusicaLetras(GrupoAjustes.Musica, "Letras", { AioIconos.Microfono }, musica = 2),
    MusicaPc(GrupoAjustes.Musica, "Música de mi PC", { AioIconos.Carpeta }, musica = 3),
    MusicaCuenta(GrupoAjustes.Musica, "Cuenta de YouTube Music", { AioIconos.Usuario }, musica = 4),
    MusicaMini(GrupoAjustes.Musica, "Mini reproductor y audio", { AioIconos.ImagenEnImagen }, musica = 5),

    Claves(GrupoAjustes.Cuentas, "Claves de servicios", { AioIconos.Llave }),

    InicioWindows(GrupoAjustes.SistemaDatos, "Inicio con Windows", { AioIconos.Apagar }),
    Carpetas(GrupoAjustes.SistemaDatos, "Carpetas y espacio", { AioIconos.Carpeta }),
    Respaldo(GrupoAjustes.SistemaDatos, "Respaldo", { AioIconos.Sincronizar }),

    AcercaDe(GrupoAjustes.AcercaDe, "Acerca de AIO", { AioIconos.Info }),
    ;

    companion object {
        /** Las páginas de [g] en su orden (Cine no tiene: son las de [PaginaCine]). */
        fun de(g: GrupoAjustes): List<PaginaAjustes> = entries.filter { it.grupo == g }
    }
}

/** Dónde está el enfoque de Configuración: en la barra de grupos, en la lista de páginas o dentro de la página. */
enum class NivelAjustes { Grupos, Paginas, Pagina }

/**
 * Un ajuste que encuentra el buscador: su [titulo], la [pagina] donde vive (o [cine]) y la [clave] de enfoque de su fila
 * (null: el resultado es la página entera). [palabras]: otras formas de buscarlo. [servicio]: la clave de servicio que
 * hay que abrir en «Claves de servicios». [siempre]: la fila siempre se ve (false: depende de algo, como un control
 * conectado; la prueba de que cada ajuste existe se la salta).
 */
data class AjusteBuscable(
    val titulo: String,
    val pagina: PaginaAjustes? = null,
    val clave: String? = null,
    val palabras: String = "",
    val cine: PaginaCine? = null,
    val servicio: ServicioClave? = null,
    val siempre: Boolean = true,
) {
    val grupo: GrupoAjustes get() = pagina?.grupo ?: GrupoAjustes.Cine
    val nombrePagina: String get() = pagina?.nombre ?: cine?.nombre.orEmpty()
}

private fun a(p: PaginaAjustes, titulo: String, clave: String, palabras: String = "", siempre: Boolean = true) =
    AjusteBuscable(titulo, p, clave, palabras, siempre = siempre)

/** Todos los ajustes que se pueden buscar (cada uno vive en un solo lugar). Las páginas también salen solas. */
val CatalogoAjustes: List<AjusteBuscable> = buildList {
    // Pantalla y sonido
    add(a(PaginaAjustes.Aspecto, "Color principal", "color:Morado", "acento tema colores morado azul verde rojo rosa"))
    add(a(PaginaAjustes.Aspecto, "Fondo oscuro o negro puro", "fondo:Oscuro", "negro oled"))
    add(a(PaginaAjustes.Aspecto, "Texto grande", "textoGrande", "letra tamaño leer"))
    add(a(PaginaAjustes.Aspecto, "Formato de hora", "formatoHora", "reloj 12 24 horas"))
    add(a(PaginaAjustes.Sonidos, "Volumen de los sonidos", "sonidosVolumen", "sonido navegar clic silencio"))
    add(a(PaginaAjustes.Sonidos, "Mis sonidos", "misSonidos", "carpeta wav ogg"))
    add(a(PaginaAjustes.Sonidos, "Transiciones entre páginas", "transiciones", "animaciones"))
    add(a(PaginaAjustes.Sonidos, "Reducir animaciones sin cargador", "reducir", "batería ahorro"))
    add(a(PaginaAjustes.Notificaciones, "Mostrar los avisos al momento", "emergentes", "notificaciones avisos emergentes"))
    add(a(PaginaAjustes.Notificaciones, "Cuánto duran los avisos", "duracion", "segundos notificaciones"))
    for (c in CategoriaAviso.entries) add(a(PaginaAjustes.Notificaciones, "Avisos de ${c.titulo.lowercase()}", "cat:${c.name}", "notificaciones"))
    add(a(PaginaAjustes.Efecto, "Efecto de las capas", "efecto:${com.aio.ui.EfectoCapas.entries.first().name}", "vidrio liquid glass transparencia apariencia"))
    add(a(PaginaAjustes.Efecto, "Intensidad del efecto", "chip:Intensidad:0", "vidrio"))
    add(a(PaginaAjustes.Efecto, "Tinte del efecto", "chip:Tinte:0", "vidrio color"))
    add(a(PaginaAjustes.Efecto, "Dónde se aplica el efecto", "aplica:${CapaConEfecto.entries.first().name}", "menú rápido notificaciones"))
    add(a(PaginaAjustes.VideoInicio, "Mostrar un video de inicio", "videoActivo", "intro arranque"))
    add(a(PaginaAjustes.VideoInicio, "Un video distinto cada vez", "videoAleatorio", "azar"))
    add(a(PaginaAjustes.VideoInicio, "Volumen del video de inicio", "videoVolumen"))
    add(a(PaginaAjustes.VideoInicio, "Mensaje de bienvenida", "videoMensaje", "saludo"))
    add(a(PaginaAjustes.VideoInicio, "Subir mi video", "videoSubir", "agregar video"))
    // Controles y atajos
    add(a(PaginaAjustes.Control, "Cambiar los botones A, B, X e Y", "btn:A", "remapear botones intercambiar", siempre = false))
    add(a(PaginaAjustes.Control, "Íconos de botones", "estiloBotones", "xbox playstation nintendo glifos"))
    add(a(PaginaAjustes.Control, "Vibración al navegar", "vibracion", "vibrar"))
    add(a(PaginaAjustes.Control, "Zona muerta de la palanca izquierda", "zonaMuerta", "stick joystick"))
    add(a(PaginaAjustes.Control, "Probar los botones del control", "probarBotones", "prueba", siempre = false))
    add(a(PaginaAjustes.MenuRapido, "Combinación para abrir el menú rápido", "combinacionMenuRapido", "botones atajo vista menú"))
    add(a(PaginaAjustes.MenuRapido, "Abrir el menú rápido encima de los juegos", "menuSobreJuegos"))
    add(a(PaginaAjustes.MenuRapido, "Accesos del menú rápido", "editarAccesos", "editar"))
    add(a(PaginaAjustes.MenuRapido, "Restablecer los accesos del menú rápido", "restablecerAccesos"))
    add(a(PaginaAjustes.Teclado, "Abrir el teclado al escribir con el control", "tecladoSolo", "teclado en pantalla"))
    add(a(PaginaAjustes.Teclado, "Dónde se pone el teclado", "tecladoPosicion", "arriba abajo"))
    add(a(PaginaAjustes.Puntero, "Mover el puntero con la palanca derecha", "punteroActivo", "ratón mouse stick"))
    add(a(PaginaAjustes.Puntero, "Velocidad del puntero", "punteroVelocidad", "ratón"))
    add(a(PaginaAjustes.Puntero, "Desplazamiento con LT y RT", "punteroDesplazamiento", "scroll"))
    add(a(PaginaAjustes.Puntero, "Zona muerta del puntero", "punteroZona", "stick"))
    // Juegos
    add(a(PaginaAjustes.Biblioteca, "Tamaño de portadas", "tamano:Mediana", "chica grande enorme"))
    add(a(PaginaAjustes.Biblioteca, "Filtro al abrir la Biblioteca", "filtroAbrir", "instalados"))
    add(a(PaginaAjustes.Biblioteca, "Orden al abrir la Biblioteca", "ordenAbrir", "ordenar"))
    add(a(PaginaAjustes.Biblioteca, "Mostrar juegos ocultos", "ocultos", "escondidos"))
    add(a(PaginaAjustes.Biblioteca, "Descargar portadas animadas", "animadas", "gif webp"))
    add(a(PaginaAjustes.Biblioteca, "Portadas animadas en la página del juego", "animadasFicha"))
    add(a(PaginaAjustes.Biblioteca, "Ícono de la tienda en la portada", "iconoTienda", "steam epic"))
    add(a(PaginaAjustes.Biblioteca, "Amigos que tienen el juego", "amigos", "steam amigos"))
    add(a(PaginaAjustes.Biblioteca, "Portada al abrir un juego", "portadaAbrir", "animación"))
    add(a(PaginaAjustes.Biblioteca, "Chispas al marcar favorito", "favorito", "corazón animación"))
    add(a(PaginaAjustes.Biblioteca, "Animación al iniciar un juego", "animacionInicio", "jugar sonido"))
    add(a(PaginaAjustes.Biblioteca, "Bajar todos los formatos de portada", "formatos", "horizontal logo fondo"))
    add(a(PaginaAjustes.Biblioteca, "Buscar portadas que falten", "buscarPortadas", "steamgriddb"))
    add(a(PaginaAjustes.Tiendas, "Tiendas que se buscan", "tienda:STEAM", "steam epic gog xbox ea ubisoft amazon battle.net"))
    add(a(PaginaAjustes.Tiendas, "Buscar juegos nuevos al abrir AIO", "buscarAlIniciar"))
    add(a(PaginaAjustes.Tiendas, "Agregar mis apps como juegos", "appsComoJuegos", "programas"))
    add(a(PaginaAjustes.Tiendas, "Buscar juegos ahora", "buscarAhora", "actualizar"))
    add(a(PaginaAjustes.Fuentes, "Agregar una fuente de descargas", "agregarFuente", "json hydra"))
    add(a(PaginaAjustes.Fuentes, "Carpeta de juegos descargados", "carpetaJuegos", "descargas"))
    add(a(PaginaAjustes.Fuentes, "Descargas a la vez", "aLaVez", "simultáneas"))
    add(a(PaginaAjustes.Fuentes, "Instalar o extraer al terminar", "extraer", "zip rar"))
    add(a(PaginaAjustes.AlJugar, "Minimizar AIO al jugar", "minimizar", "rendimiento"))
    add(a(PaginaAjustes.AlJugar, "Volver a AIO al cerrar el juego", "volver"))
    add(a(PaginaAjustes.AlJugar, "Atajo de Lossless Scaling", "atajoLossless", "fps escalado"))
    add(a(PaginaAjustes.AlJugar, "Ruta de Lossless Scaling", "rutaLossless", "carpeta exe"))
    add(a(PaginaAjustes.AlJugar, "Prioridad baja de AIO", "prioridadBaja", "rendimiento procesador"))
    add(a(PaginaAjustes.Horas, "De dónde salen las horas jugadas", "horas", "steam gog epic tiempo"))
    add(a(PaginaAjustes.Horas, "Contar horas al jugar desde AIO", "contarHoras", "estadísticas"))
    add(a(PaginaAjustes.Horas, "Calificaciones de la comunidad", "calificaciones", "reseñas estrellas"))
    add(a(PaginaAjustes.Horas, "Cuánto dura cada juego", "cuantoDura", "howlongtobeat duración"))
    // Música
    add(a(PaginaAjustes.MusicaAspecto, "Estilo de Música", "estilo:Tarjetas", "tarjetas barra tema diseño apariencia letras", siempre = false))
    add(a(PaginaAjustes.MusicaReproduccion, "Igualar el volumen de las canciones", "normalizar", siempre = false))
    add(a(PaginaAjustes.MusicaReproduccion, "Reproducción automática", "automatica", siempre = false))
    add(a(PaginaAjustes.MusicaDescargas, "Carpeta de música", "carpeta", "mover", siempre = false))
    add(a(PaginaAjustes.MusicaDescargas, "Mantener descargadas las que te gustan", "mantenerMeGusta", siempre = false))
    add(a(PaginaAjustes.MusicaLetras, "Tamaño del texto de las letras", "tamanoLetras", siempre = false))
    add(a(PaginaAjustes.MusicaLetras, "Traducción de letras", "traduccion", "idioma traducir", siempre = false))
    add(a(PaginaAjustes.MusicaPc, "Agregar carpeta de música", "pc:agregar", "mi pc archivos", siempre = false))
    add(a(PaginaAjustes.MusicaMini, "Salida de audio de la música", "salida", "bocinas audífonos", siempre = false))
    add(a(PaginaAjustes.MusicaMini, "Volumen de la música", "volumen", siempre = false))
    // Cuentas y claves: una por servicio
    for (s in ServicioClave.entries) add(AjusteBuscable("Clave de ${s.nombre}", PaginaAjustes.Claves, "cerrar:$s", s.uso, servicio = s))
    // Sistema y datos
    add(a(PaginaAjustes.InicioWindows, "Abrir AIO al iniciar Windows", "inicioWindows", "arranque encender", siempre = false))
    add(a(PaginaAjustes.Carpetas, "Carpeta principal", "carpetaPrincipal", "documentos"))
    add(a(PaginaAjustes.Carpetas, "Límite de la caché de portadas", "limiteCache", "espacio disco"))
    add(a(PaginaAjustes.Carpetas, "Liberar espacio de portadas", "liberarCache", "borrar caché"))
    add(a(PaginaAjustes.Respaldo, "Guardar un respaldo", "respaldoExportar", "copia de seguridad zip exportar"))
    add(a(PaginaAjustes.Respaldo, "Traer un respaldo", "respaldoImportar", "importar restaurar"))
    // Acerca de
    add(a(PaginaAjustes.AcercaDe, "Página del proyecto", "abrirProyecto", "github versión"))
    add(a(PaginaAjustes.AcercaDe, "Licencia de AIO", "licencia", "gpl gpl-3.0 software libre derechos"))
}

/** Lo que el buscador reconoce además del nombre de cada página de Cine, para los ajustes que viven en ella. */
private fun palabrasDe(p: PaginaCine): String = when (p) {
    PaginaCine.VistaPrevia -> "poster póster abrir grande fondo detenerse enfocar"
    PaginaCine.Notificaciones -> "aviso estreno estrenos serie inicio carrusel"
    PaginaCine.Reproductor -> "saltar adelantar atrasar segundos paso seek mantener acelerar miniatura vista previa mouse clic rueda"
    PaginaCine.Interfaz -> "botones del reproductor orden esconder hora termina a las capítulo intro créditos barra guía para padres datos técnicos bitrate"
    PaginaCine.Audio -> "retardo retraso sincronizar amplificación amplificar volumen decibeles sonidos fuertes modo noche diálogo voces salida audífonos bluetooth"
    PaginaCine.Video -> "aspecto recortar zoom estirar franjas negras recorte automático frecuencia monitor hz hercios igualar fotogramas fps"
    PaginaCine.Subtitulos -> "estilo tamaño color fondo contorno tipografía letra idioma"
    PaginaCine.AcercaDe -> "licencia gpl gpl-3.0 software libre"
    else -> ""
}

/** Un resultado del buscador: un ajuste o una página. */
data class ResultadoBusqueda(val titulo: String, val donde: String, val ajuste: AjusteBuscable)

/** «Camión» → «camion»: para comparar sin acentos ni mayúsculas. */
internal fun normalizar(s: String): String =
    java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

/**
 * Lo que encuentra el buscador para [consulta] entre los [grupos] que se ven: cada palabra escrita tiene que estar en el
 * nombre, la página, el grupo o las otras palabras. Primero lo que empieza igual, luego lo que lo trae en el nombre; a
 * igual, el nombre más corto (el más parecido a lo escrito).
 */
fun buscarAjustes(consulta: String, grupos: List<GrupoAjustes>): List<ResultadoBusqueda> {
    val palabras = normalizar(consulta).split(Regex("\\s+")).filter { it.isNotBlank() }
    if (palabras.isEmpty()) return emptyList()
    val paginas = PaginaAjustes.entries.filter { it.grupo in grupos }.map { AjusteBuscable(it.nombre, it) } +
        (if (GrupoAjustes.Cine in grupos) PaginaCine.entries.map { AjusteBuscable(it.nombre, cine = it, palabras = palabrasDe(it)) } else emptyList())
    val todos = paginas + CatalogoAjustes.filter { it.grupo in grupos }
    return todos.mapNotNull { aj ->
        val titulo = normalizar(aj.titulo)
        val todo = "$titulo ${normalizar(aj.nombrePagina)} ${normalizar(aj.grupo.nombre)} ${normalizar(aj.palabras)}"
        if (!palabras.all { it in todo }) return@mapNotNull null
        val puntos = when {
            titulo.startsWith(palabras.first()) -> 0
            palabras.all { it in titulo } -> 1
            else -> 2
        }
        puntos to aj
    }.sortedWith(compareBy({ it.first }, { it.second.titulo.length })).map { (_, aj) ->
        val donde = if (aj.clave == null) aj.grupo.nombre else "${aj.grupo.nombre} › ${aj.nombrePagina}"
        ResultadoBusqueda(aj.titulo, donde, aj)
    }
}
