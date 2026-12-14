package com.aio.cine

import androidx.compose.runtime.Composable

/**
 * Lo que Cine pide a su motor. composeApp lo implementa con Nuvio (MotorCineNuvio); las pruebas y las capturas
 * con [com.aio.datos.MotorCineMuestra].
 *
 * Las vistas se leen dentro de una composición (son estado de Compose: cambian solas cuando cambia Nuvio). Las
 * acciones se llaman desde cualquier lugar del hilo de la interfaz.
 */
interface MotorCine {
    // ───────────── Vistas ─────────────

    @Composable fun vistaInicio(): VistaInicioCine

    /** Busca [texto] en los catálogos de búsqueda de tus complementos (vacío: nada). */
    @Composable fun vistaBuscar(texto: String): VistaBuscarCine

    @Composable fun vistaBiblioteca(): VistaBibliotecaCine

    @Composable fun vistaColecciones(): VistaColeccionesCine

    @Composable fun vistaDescargas(): VistaDescargasCine

    @Composable fun vistaComplementos(): VistaComplementosCine

    @Composable fun vistaFicha(tipo: String, id: String): VistaFichaCine

    /** El nombre del perfil local («Sala»): Cine no usa cuentas. */
    @Composable fun perfil(): String

    // ───────────── Acciones ─────────────

    fun instalarCinemeta()

    fun alternarBiblioteca(titulo: TituloCine)

    fun cambiarOrigenBiblioteca(origen: OrigenBiblioteca)

    /** Marca (o desmarca) como visto la película o el episodio. */
    fun alternarVisto(titulo: TituloCine, episodio: EpisodioCine? = null)

    /** Lo que diría Importar del JSON (sin importar nada). */
    fun revisarColecciones(json: String): RevisionColecciones

    /** Importa el JSON (las colecciones con el mismo id se reemplazan); null si salió bien, si no el error. */
    fun importarColecciones(json: String): String?

    fun exportarColecciones(): String

    fun quitarColeccion(id: String)

    fun pausarDescarga(id: String)
    fun reanudarDescarga(id: String)
    fun eliminarDescarga(id: String)

    /** Instala un complemento por la dirección de su manifiesto; null si salió bien, si no el error. */
    suspend fun instalarComplemento(url: String): String?
    fun quitarComplemento(url: String)
    fun activarComplemento(url: String, activo: Boolean)
    /** Cambia la prioridad (el orden) de un complemento. */
    fun moverComplemento(desde: Int, hasta: Int)
    fun actualizarComplemento(url: String)
    /** La página de configuración de un complemento configurable (null si no tiene). */
    fun paginaConfiguracion(url: String): String?

    suspend fun instalarRepositorioPlugins(url: String): String?
    fun quitarRepositorioPlugins(url: String)
    fun activarPlugins(activos: Boolean)

    // ───────────── Fuentes y reproductor ─────────────

    /**
     * Prepara las fuentes de [pedido] y devuelve la clave con que se dibujan ([Fuentes]). Con «Reutilizar el último
     * enlace» o la reproducción automática puede pasar directo al reproductor (por [NavegacionCine]).
     */
    fun pedirFuentes(pedido: PedidoReproduccion): Long

    /** Reproduce una descarga ya completa; devuelve la clave del reproductor (null si no se pudo). */
    fun reproducirDescarga(id: String): Long?

    /**
     * La pantalla de fuentes de [clave]: el motor carga los streams y resuelve lo elegido (Debrid, Usenet,
     * servidores, P2P…); [contenido] la dibuja con el diseño de AIO.
     */
    @Composable
    fun Fuentes(clave: Long, navegacion: NavegacionCine, contenido: @Composable (VistaFuentesCine, AccionesFuentesCine) -> Unit)

    /** El reproductor de [clave] (en Windows, mpv con la interfaz HTML de AIO encima). */
    @Composable
    fun Reproductor(clave: Long, navegacion: NavegacionCine)

    /** Un botón del control o del teclado mientras se ve el reproductor; true si lo usó. */
    fun ordenReproductor(orden: OrdenReproductor): Boolean

    /** ¿Está abierto el menú rápido del reproductor? (entonces la cruceta y A/B lo recorren). */
    val menuRapidoAbierto: Boolean

    /** Lo que AIO le da a Cine (atajo de Lossless Scaling, abrir Configuración, avisos…). Lo llama AppAio. */
    fun conectar(servicios: ServiciosCine)

    /** Se llama al quitar una pantalla de Fuentes o del reproductor de la pila (libera lo de Nuvio). */
    fun soltar(pantalla: PantallaCine)
}

/** Lo que el motor puede pedir a la navegación de Cine (desde Fuentes o desde el reproductor). */
interface NavegacionCine {
    /** Abre el reproductor encima de lo de ahora. */
    fun abrirReproductor(clave: Long)

    /** Cambia la pantalla de ahora por el reproductor (reproducción automática). */
    fun reemplazarPorReproductor(clave: Long)

    /** Atrás (cierra Fuentes o el reproductor). */
    fun volver()
}

/** Lo que se puede hacer en la pantalla de fuentes. */
class AccionesFuentesCine(
    val alElegir: (FuenteCine) -> Unit = {},
    /** Abrir en el reproductor externo (Y). */
    val alAbrirExterno: (FuenteCine) -> Unit = {},
    /** Copiar el enlace del stream (X). */
    val alCopiarEnlace: (FuenteCine) -> Unit = {},
    /** Filtrar por complemento (LT/RT); null: todas. */
    val alFiltrar: (String?) -> Unit = {},
    /** Actualizar streams (View). */
    val alRecargar: () -> Unit = {},
    val alVolver: () -> Unit = {},
)

/** Botones del reproductor (los de las pistas de la ilustración) y del menú rápido. */
enum class OrdenReproductor {
    Pausa, Retroceder, Adelantar, SubirVolumen, BajarVolumen, Audio, Subtitulos, Episodios, Fuentes, Salir,
    /** Vista + Menú o Alt + Q: abre o cierra el menú rápido. */
    MenuRapido,
    MenuArriba, MenuAbajo, MenuIzquierda, MenuDerecha, MenuElegir,
    /** A mantenido en el menú rápido: editar (aún no hace nada). */
    MenuEditar,
    MenuCerrar,
}

/** Lo que AIO pone a disposición de Cine. */
class ServiciosCine(
    /** El atajo que AIO envía a Lossless Scaling («ctrl+alt+s»), el de Configuración › Juegos. */
    val atajoLossless: () -> String = { "ctrl+alt+s" },
    /** El color principal (ARGB) para la interfaz del reproductor. */
    val acento: () -> Int = { 0xFF7C5CFF.toInt() },
    /** «Ajustes de Cine» del menú rápido: Configuración › Cine. */
    val abrirAjustesCine: () -> Unit = {},
    /** Un aviso abajo al centro (lo que falló, p. ej. «Lossless Scaling no está instalado»). */
    val aviso: (String) -> Unit = {},
    /** Abre una página (configurar un complemento) en el navegador del sistema. */
    val abrirEnlace: (String) -> Unit = {},
    /** Empezó a verse una película o serie (reglas de reproducción: la música se pausa). */
    val alEmpezarReproduccion: () -> Unit = {},
    /** Se cerró el reproductor. */
    val alTerminarReproduccion: () -> Unit = {},
)

/** Lo que está encima de las pestañas de Cine (la pila: B regresa a la anterior). */
sealed interface PantallaCine {
    data class Ficha(val tipo: String, val id: String, val nombre: String? = null) : PantallaCine
    data class Fuentes(val clave: Long) : PantallaCine
    data class Reproductor(val clave: Long) : PantallaCine
}
