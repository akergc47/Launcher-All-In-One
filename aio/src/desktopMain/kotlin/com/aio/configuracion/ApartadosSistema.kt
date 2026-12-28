package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.aio.actualizar.EstadoActualizacion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.cine.FilaCampo
import com.aio.cine.FilaDato
import com.aio.cine.FilaMarca
import com.aio.cine.FilaPanel
import com.aio.cine.TonoFila
import com.aio.datos.ModoImportar
import com.aio.datos.ParteConfig
import com.aio.cine.GrupoCineAjustes
import com.aio.sistema.InicioConWindows

/* Sistema: actualizaciones, inicio con Windows, almacenamiento y respaldo. */

/**
 * Abrir AIO al iniciar sesión (clave Run del usuario, sin permisos de administrador). [estado] null: se está leyendo;
 * NoDisponible: no es Windows o AIO no se abrió desde su programa instalado, y entonces no hay interruptor.
 */
fun apartadoInicioConWindows(estado: InicioConWindows.Estado?, programa: String?, alCambiar: (Boolean) -> Unit = {}): ContenidoPagina {
    val titulo = "Abrir AIO al iniciar Windows"
    val nota = if (estado != null && estado != InicioConWindows.Estado.NoDisponible && programa != null)
        "Se guarda en el inicio de tu usuario de Windows (sin pedir permisos de administrador): $programa. Apagarlo lo quita." else null
    val fila = when (estado) {
        null -> FilaDato("inicioWindows", titulo, "AIO se abre sola cuando entras a tu cuenta.", "Leyendo…")
        InicioConWindows.Estado.NoDisponible -> FilaDato(
            "inicioWindows", titulo,
            "No se puede activar aquí: solo funciona en Windows y con AIO abierta desde su programa instalado (no desde el código ni desde otra carpeta).", "No disponible",
        )
        InicioConWindows.Estado.Desactualizado -> si("inicioWindows", titulo, "Estaba activado, pero con otra ubicación de AIO. Enciéndelo para corregirlo.", false, cambiar = alCambiar)
        else -> si("inicioWindows", titulo, "AIO se abre sola cuando entras a tu cuenta. Viene apagado de fábrica.", estado == InicioConWindows.Estado.Encendido, cambiar = alCambiar)
    }
    return ContenidoPagina(listOf(grupo("Inicio con Windows", fila, nota = nota)))
}

/** Una carpeta de AIO: para qué es, dónde está y cuánto ocupa. */
class CarpetaAio(val titulo: String, val explicacion: String, val ruta: String, val tamano: String)

/** Los límites que se eligen para la caché de imágenes (MB). */
val LimitesCache = listOf(100, 200, 500, 1000, 2000)

/** Una cosa que ocupa espacio: cuánto ([bytes] null: midiendo) y, si ahora no se puede borrar, por qué. */
class ParteDeEspacio(val que: com.aio.datos.QueOcupa, val bytes: Long?, val noAhora: String? = null)

/** Lo que muestra Almacenamiento. */
class DatosEspacio(
    val partes: List<ParteDeEspacio> = emptyList(),
    val instaladores: List<com.aio.datos.InstaladorBajado>? = emptyList(),
    /** Lo que se borró desde que se abrió AIO («Se liberaron 1.2 GB»). */
    val liberado: String? = null,
    val borrando: Boolean = false,
) {
    val seguras: List<ParteDeEspacio> get() = partes.filter { it.que.seguro && it.noAhora == null }
    val seguro: Long? get() = if (partes.isEmpty() || partes.any { it.bytes == null }) null else seguras.sumOf { it.bytes ?: 0 }
}

class AccionesEspacio(
    val alBorrar: (List<com.aio.datos.QueOcupa>) -> Unit = {},
    val alBorrarInstaladores: (List<com.aio.datos.InstaladorBajado>) -> Unit = {},
)

/** «850 MB», «1.4 GB», «Nada». */
fun textoDeEspacio(bytes: Long): String = when {
    bytes <= 0 -> "Nada"
    bytes < 1_048_576 -> "${(bytes / 1024).coerceAtLeast(1)} KB"
    bytes < 1_073_741_824 -> "${Math.round(bytes / 1_048_576.0)} MB"
    else -> "%.1f GB".format(java.util.Locale.US, bytes / 1_073_741_824.0)
}

/**
 * Liberar espacio (todo lo seguro de una vez, por partes o los instaladores de juegos), el límite de las imágenes bajadas y las
 * carpetas de AIO. [principal]: la carpeta principal (null: AIO usa sus carpetas de siempre); [avisoPrincipal]: lo que pasó al cambiarla.
 */
fun apartadoCarpetas(
    carpetas: List<CarpetaAio>, espacio: DatosEspacio, limiteMb: Int,
    alAbrir: (Int) -> Unit = {}, alCambiarLimite: (Int) -> Unit = {}, acciones: AccionesEspacio = AccionesEspacio(),
    principal: String? = null, avisoPrincipal: String? = null, alCambiarPrincipal: () -> Unit = {},
): ContenidoPagina {
    val seguro = espacio.seguro
    val cuanto = if (espacio.borrando) "Borrando…" else seguro?.let(::textoDeEspacio) ?: "Midiendo…"
    val instaladores = espacio.instaladores
    val propios = instaladores.orEmpty().filter { it.deAio }
    fun n(x: Int, uno: String, varios: String) = "$x ${if (x == 1) uno else varios}"
    return ContenidoPagina(
        listOf(
            grupo(
                "Liberar espacio",
                boton(
                    "borrarSeguro", "Borrar todo lo seguro",
                    "Imágenes bajadas, cachés, fichas y registros: AIO los vuelve a hacer cuando los necesita. Tus juegos, partidas, ajustes, claves, progreso, música descargada y las portadas que elegiste se quedan." +
                        espacio.liberado?.let { " $it." }.orEmpty(),
                    cuanto + if (!espacio.borrando && (seguro ?: 0) > 0) " · Borrar" else "", !espacio.borrando && (seguro ?: 0) > 0,
                    confirmar = "Se borran ${seguro?.let(::textoDeEspacio).orEmpty()}: ${espacio.seguras.filter { (it.bytes ?: 0) > 0 }.joinToString(", ") { it.que.nombre.lowercase() }}. Lo que se necesite se vuelve a bajar al verlo; al principio AIO puede tardar un poco más.",
                    hacer = { acciones.alBorrar(espacio.seguras.map { it.que }) },
                ),
                com.aio.cine.FilaPanel("espacio", "Elegir qué borrar", "Cuánto ocupa cada cosa, para borrar solo lo que quieras.", "Ver") {
                    listOf(
                        GrupoCineAjustes("", espacio.partes.map { x ->
                            val b = x.bytes
                            boton(
                                "borrar:${x.que.name}", x.que.nombre, x.noAhora ?: x.que.explicacion, if (b == null) "Midiendo…" else if (b <= 0) "Nada" else "${textoDeEspacio(b)} · Borrar",
                                !espacio.borrando && x.noAhora == null && (b ?: 0) > 0, confirmar = "${textoDeEspacio(b ?: 0)}. ${x.que.pregunta}",
                            ) { acciones.alBorrar(listOf(x.que)) }
                        }),
                    )
                },
                com.aio.cine.FilaPanel(
                    "instaladores", "Juegos descargados en .zip", "Los .zip, .rar, .iso e instaladores que quedaron de juegos que ya bajaste. Los juegos instalados no salen aquí.",
                    when { instaladores == null -> "Buscando…"; instaladores.isEmpty() -> "Ninguno"; else -> "${n(instaladores.size, "archivo", "archivos")} · ${textoDeEspacio(instaladores.sumOf { it.bytes })}" },
                ) {
                    listOfNotNull(
                        if (propios.size > 1) GrupoCineAjustes("", listOf(
                            boton(
                                "instaladores:todos", "Borrar todos los que bajó AIO", "", "${n(propios.size, "archivo", "archivos")} · ${textoDeEspacio(propios.sumOf { it.bytes })}", !espacio.borrando,
                                confirmar = "Se borran ${n(propios.size, "archivo", "archivos")} (${textoDeEspacio(propios.sumOf { it.bytes })}). Si un juego no se ha instalado, tendrás que bajarlo otra vez.",
                            ) { acciones.alBorrarInstaladores(propios) },
                        )) else null,
                        GrupoCineAjustes(
                            "",
                            if (instaladores.isNullOrEmpty()) listOf(FilaDato("instaladores:nada", if (instaladores == null) "Buscando…" else "No hay archivos que borrar", "Aquí salen al terminar de bajar un juego."))
                            else instaladores.mapIndexed { i, x ->
                                boton(
                                    "instalador:$i", x.juego, x.archivo.path + if (x.deAio) "" else " · no lo bajó AIO", "${textoDeEspacio(x.bytes)} · Borrar", !espacio.borrando,
                                    confirmar = "Se borra ${x.archivo.name} (${textoDeEspacio(x.bytes)}). Si el juego no está instalado, tendrás que bajarlo otra vez.",
                                ) { acciones.alBorrarInstaladores(listOf(x)) }
                            },
                        ),
                    )
                },
                uno("limiteCache", "Cuánto pueden ocupar las imágenes", "Al pasarlo, AIO borra las que llevas más tiempo sin ver.", LimitesCache, limiteMb, { if (it >= 1000) "${it / 1000} GB" else "$it MB" }, elegir = alCambiarLimite),
            ),
            grupo(
                "Carpetas",
                boton(
                    "carpetaPrincipal", "Carpeta principal",
                    avisoPrincipal ?: ((principal ?: "Sin elegir: AIO usa sus carpetas de siempre") + ". Ahí van los juegos que bajas, los videos de inicio, la música y los respaldos."),
                    "Cambiar…", hacer = alCambiarPrincipal,
                ),
                com.aio.cine.FilaPanel("carpetas", "Abrir las carpetas de AIO", "Dónde guarda AIO cada cosa y cuánto ocupa.", "Ver") {
                    listOf(GrupoCineAjustes("", carpetas.mapIndexed { i, c -> boton("carpeta:$i", c.titulo, "${c.explicacion}. ${c.ruta}", "${c.tamano} · Abrir") { alAbrir(i) } }))
                },
            ),
        ),
    )
}

/** Actualizaciones: en qué va, buscar o poner la nueva, y si AIO lo hace sola. [version]: la de este AIO. */
fun apartadoActualizaciones(
    e: EstadoActualizacion, version: String, notas: List<String>, sola: Boolean,
    alBuscar: () -> Unit = {}, alActualizar: () -> Unit = {}, alCancelar: () -> Unit = {}, alCambiarSola: (Boolean) -> Unit = {},
): ContenidoPagina {
    // los paquetes chicos se dicen con un decimal
    fun megas(b: Long) = (b / 1_048_576.0).let { if (it < 10) "${String.format(java.util.Locale.ROOT, "%.1f", it)} MB" else "${Math.round(it)} MB" }
    val quePasa = "Se descarga, se instala encima y AIO se abre sola; tus datos no se tocan. Si Windows pide permiso, elige Sí."
    val trae = notas.firstOrNull()?.let { "Trae: ${notas.joinToString(" · ")}." }.orEmpty()
    val fila: com.aio.cine.FilaCineAjuste = when (e) {
        is EstadoActualizacion.NoDisponible -> FilaDato("actualizar", "Actualizar AIO", e.motivo, "No disponible aquí")
        EstadoActualizacion.SinRevisar -> boton("actualizar", "Actualizar AIO", "Todavía no se busca una versión nueva.", "Buscar ahora", hacer = alBuscar)
        EstadoActualizacion.Buscando -> boton("actualizar", "Buscando actualizaciones…", "Se pregunta en GitHub, en el repositorio de AIO.", "Buscando…", false) {}
        EstadoActualizacion.AlDia -> boton("actualizar", "Estás al día", "Tienes la última versión publicada.", "Buscar ahora", hacer = alBuscar)
        is EstadoActualizacion.Hay -> boton("actualizar", "Hay una actualización", "Compilación ${e.nueva.numero}, ${megas(e.bytes)}. $quePasa $trae".trim(), "Actualizar", hacer = alActualizar)
        is EstadoActualizacion.Descargando -> boton("actualizar", "Descargando · ${(e.parte * 100).toInt()} %", "${megas(e.van)} de ${megas(e.total)}. Puedes seguir usando AIO.", "Cancelar", hacer = alCancelar)
        is EstadoActualizacion.Preparando -> boton("actualizar", "Preparando la actualización…", "Se comprueba que llegó completa y que es la publicada.", "Un momento…", false) {}
        is EstadoActualizacion.Lista -> boton("actualizar", "Hay una actualización", "La compilación ${e.numero} ya se descargó. AIO se cierra, se instala encima y se abre sola; tus datos no se tocan. Si Windows pide permiso, elige Sí. $trae".trim(), "Actualizar", hacer = alActualizar)
        EstadoActualizacion.Reiniciando -> boton("actualizar", "Actualizando AIO…", "Se cierra y se vuelve a abrir en un momento. Si Windows pide permiso, elige Sí.", "Un momento…", false) {}
        is EstadoActualizacion.Fallo -> boton("actualizar", "No se pudo actualizar", e.mensaje, "Intentar otra vez", hacer = alBuscar)
    }
    return ContenidoPagina(
        listOf(
            grupo(
                "Actualizaciones", fila,
                if (e !is EstadoActualizacion.NoDisponible) si("actualizarSola", "Buscar actualizaciones automáticamente", "Al abrir AIO y cada seis horas; la descarga sola y te avisa para ponerla.", sola, cambiar = alCambiarSola) else null,
                FilaDato("version", "Versión de este AIO", "La que está abierta ahora.", version),
                nota = "Las versiones salen solo de github.com/akergc47/Launcher-All-In-One. Lo descargado se comprueba antes de usarse.",
            ),
        ),
        vistas = mapOf("actualizar" to { _ -> VistaActualizacion(e) }),
    )
}

/** Un ícono con el estado y, mientras descarga, su barra. */
@Composable
private fun VistaActualizacion(e: EstadoActualizacion) {
    val color = when (e) {
        EstadoActualizacion.AlDia -> AioColores.Verde
        is EstadoActualizacion.Fallo -> AioColores.Naranja
        else -> ColoresAjustes.acento
    }
    val icono = when (e) {
        EstadoActualizacion.AlDia -> AioIconos.Palomita
        is EstadoActualizacion.Fallo, is EstadoActualizacion.NoDisponible -> AioIconos.Info
        is EstadoActualizacion.Hay, is EstadoActualizacion.Descargando -> AioIconos.Descargar
        else -> AioIconos.Reloj
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 40.n), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.n)) {
        AioIcono(icono, color, 64.n)
        if (e is EstadoActualizacion.Descargando) Box(Modifier.fillMaxWidth().height(12.n).clip(CircleShape).background(ColoresAjustes.Riel)) {
            Box(Modifier.fillMaxWidth(e.parte).fillMaxHeight().clip(CircleShape).background(color))
        }
    }
}

/** Lo que dice Respaldo. */
class DatosRespaldo(
    /** Último respaldo de esta sesión («AIO-respaldo-2026-12-15.zip · 142 archivos · 3.2 MB») o lo que falló. */
    val aviso: String?,
    /** Hay un respaldo esperando a que se vuelva a abrir AIO. */
    val importacionPendiente: Boolean,
    val config: DatosConfig = DatosConfig(),
)

class AccionesRespaldo(
    val alExportar: () -> Unit = {}, val alImportar: () -> Unit = {}, val alCancelarImportacion: () -> Unit = {},
    val config: AccionesConfig = AccionesConfig(),
)

/** Exportar e importar la configuración: lo que hay para llevar, lo marcado y en qué va. */
class DatosConfig(
    /** Lo que tienes ahora («3 fuentes»); las partes que no están no tienen nada que llevar. */
    val hay: Map<ParteConfig, String> = emptyMap(),
    val exportar: Set<ParteConfig> = ParteConfig.entries.filter { it.deFabrica }.toSet(),
    val conContrasena: Boolean = false,
    val contrasena: String = "",
    val repetida: String = "",
    val avisoExportar: String? = null,
    /** El archivo elegido para importar y lo que trae (null: ninguno). */
    val archivo: String? = null,
    val trae: Map<ParteConfig, String>? = null,
    val importar: Set<ParteConfig> = emptySet(),
    val modo: ModoImportar = ModoImportar.Combinar,
    val pideContrasena: Boolean = false,
    val contrasenaImportar: String = "",
    val avisoImportar: String? = null,
    /** Lista para ponerse al volver a abrir AIO. */
    val lista: Boolean = false,
    val sePuedeDeshacer: Boolean = false,
    val sePuedeReiniciar: Boolean = false,
    val ocupado: Boolean = false,
) {
    /** Por qué todavía no se puede exportar (null: ya). */
    val falta: String? get() = when {
        exportar.none { it in hay } -> "Marca al menos una parte."
        !conContrasena -> null
        contrasena.length < 8 -> "La contraseña debe tener 8 letras o más."
        contrasena != repetida -> "Las dos contraseñas no son iguales."
        else -> null
    }
}

class AccionesConfig(
    val alMarcarExportar: (ParteConfig) -> Unit = {}, val alPonerContrasena: (Boolean) -> Unit = {}, val alEscribirContrasena: (String) -> Unit = {}, val alRepetir: (String) -> Unit = {},
    val alExportar: () -> Unit = {},
    val alElegirArchivo: () -> Unit = {}, val alEscribirContrasenaImportar: (String) -> Unit = {}, val alAbrirConContrasena: () -> Unit = {}, val alMarcarImportar: (ParteConfig) -> Unit = {},
    val alCambiarModo: (ModoImportar) -> Unit = {}, val alImportar: () -> Unit = {}, val alCancelar: () -> Unit = {}, val alDeshacer: () -> Unit = {}, val alReiniciar: () -> Unit = {},
)

private fun partes(l: List<ParteConfig>, cuanto: Map<ParteConfig, String>, marcadas: Set<ParteConfig>, prefijo: String, alMarcar: (ParteConfig) -> Unit) = l.map { p ->
    FilaMarca("$prefijo:${p.id}", p.nombre, p.explicacion + p.aviso?.let { ". $it" }.orEmpty(), p in marcadas && p in cuanto, valor = cuanto[p] ?: "Nada", activa = p in cuanto) { alMarcar(p) }
}

private fun filasExportar(d: DatosConfig, a: AccionesConfig): List<GrupoCineAjustes> {
    val delicadas = d.exportar.filter { it.delicada && it in d.hay }
    return listOf(
        GrupoCineAjustes("", partes(ParteConfig.entries.filterNot { it.delicada }, d.hay, d.exportar, "exp", a.alMarcarExportar)),
        GrupoCineAjustes("Personal: márcalo solo si el archivo es para ti", partes(ParteConfig.entries.filter { it.delicada }, d.hay, d.exportar, "exp", a.alMarcarExportar)),
        GrupoCineAjustes(
            "Guardar",
            listOfNotNull(
                si("exp:contrasena", "Proteger con contraseña", "Sin ella no se puede leer nada del archivo. Si la olvidas, no hay forma de recuperarla.", d.conContrasena, cambiar = a.alPonerContrasena),
                if (d.conContrasena) FilaCampo("exp:c1", "Contraseña", d.contrasena, "8 letras o más", contrasena = true, escribir = a.alEscribirContrasena) else null,
                if (d.conContrasena) FilaCampo("exp:c2", "Otra vez la contraseña", d.repetida, "La misma", contrasena = true, escribir = a.alRepetir) else null,
                boton(
                    "exp:guardar", "Guardar el archivo", d.falta ?: d.avisoExportar ?: "Eliges la carpeta y AIO le pone nombre con la fecha.", if (d.ocupado) "Guardando…" else "Elegir carpeta…", d.falta == null && !d.ocupado,
                    confirmar = if (delicadas.isEmpty()) null
                    else "El archivo lleva ${delicadas.joinToString(", ") { it.nombre.lowercase() }}. " + (if (d.conContrasena) "Va con contraseña, pero" else "Va SIN contraseña: cualquiera que lo abra puede leerlo.") + " no lo compartas ni lo subas a internet.",
                    hacer = a.alExportar,
                ),
            ),
        ),
    )
}

private fun filasImportar(d: DatosConfig, a: AccionesConfig): List<GrupoCineAjustes> {
    if (d.lista) return listOf(
        GrupoCineAjustes("", listOfNotNull(
            FilaDato("imp:lista", "Lista para ponerse", "Se pone al volver a abrir AIO, con una copia de lo que tienes ahora por si quieres regresar."),
            if (d.sePuedeReiniciar) boton("imp:reiniciar", "Reiniciar AIO ahora", "AIO se cierra y se abre sola en un momento.", "Reiniciar", hacer = a.alReiniciar) else null,
            boton("imp:cancelar", "Cancelar la importación", "Tu configuración se queda como está.", "Cancelar", hacer = a.alCancelar),
        )),
    )
    val trae = d.trae
    return listOfNotNull(
        GrupoCineAjustes("", listOfNotNull(
            boton("imp:archivo", if (d.archivo == null) "Elegir el archivo" else d.archivo, d.avisoImportar ?: if (d.archivo == null) "Un archivo .json que hayas exportado desde AIO." else "Elige lo que quieres poner. Nada cambia hasta que lo confirmes.", if (d.archivo == null) "Elegir…" else "Otro…", !d.ocupado, hacer = a.alElegirArchivo),
            if (d.pideContrasena) FilaCampo("imp:contrasena", "Contraseña del archivo", d.contrasenaImportar, "La que pusiste al exportar", contrasena = true, escribir = a.alEscribirContrasenaImportar) else null,
            if (d.pideContrasena) boton("imp:abrir", "Abrir el archivo", "", if (d.ocupado) "Abriendo…" else "Abrir", d.contrasenaImportar.isNotEmpty() && !d.ocupado, hacer = a.alAbrirConContrasena) else null,
        )),
        if (trae != null) GrupoCineAjustes("Qué trae", partes(ParteConfig.entries.filter { it in trae }, trae, d.importar, "imp", a.alMarcarImportar)) else null,
        if (trae != null) GrupoCineAjustes("Ponerlo", ModoImportar.entries.map { m -> FilaMarca("imp:modo:${m.name}", m.titulo, m.detalle, d.modo == m, unica = true) { a.alCambiarModo(m) } } +
            boton(
                "imp:poner", "Importar lo marcado", "Se pone al volver a abrir AIO. Antes se guarda una copia para poder deshacerlo.", "Importar", d.importar.isNotEmpty() && !d.ocupado,
                confirmar = (if (d.modo == ModoImportar.Reemplazar) "Lo que tienes ahora en estas partes se quita y queda lo del archivo: " else "Se agrega a lo que tienes: ") + d.importar.joinToString(", ") { it.nombre.lowercase() } + ".",
                hacer = a.alImportar,
            )) else null,
    )
}

/** La configuración en un archivo que se puede llevar a otra PC, y el respaldo completo de la carpeta de datos. */
fun apartadoRespaldo(d: DatosRespaldo, a: AccionesRespaldo = AccionesRespaldo()) = ContenidoPagina(
    listOf(
        grupo(
            "Configuración en un archivo",
            FilaPanel("configExportar", "Exportar configuración", "Tus ajustes, fuentes, complementos, catálogos y claves en un solo archivo. Tú eliges qué lleva.", "Elegir…") { filasExportar(d.config, a.config) },
            FilaPanel("configImportar", "Importar configuración", d.config.avisoImportar ?: "Trae un archivo de configuración y pone cada cosa en su lugar. Eliges qué.", if (d.config.lista) "Lista" else "Elegir…", if (d.config.lista) TonoFila.Bien else TonoFila.Normal) { filasImportar(d.config, a.config) },
            if (d.config.sePuedeDeshacer && !d.config.lista) boton("configDeshacer", "Deshacer la última importación", "Regresa los ajustes que cambió la importación a como estaban antes.", "Deshacer", confirmar = "Se pierden los cambios que hayas hecho en esos ajustes desde entonces. Se aplica al volver a abrir AIO.", hacer = a.config.alDeshacer) else null,
            nota = "Con claves, complementos o cuentas dentro, guarda ese archivo como una contraseña: no lo compartas.",
        ),
        grupo(
            "Respaldo completo",
            boton("respaldoExportar", "Guardar un respaldo", "Todos tus ajustes, biblioteca de juegos y de Música en un solo archivo .zip.", "Guardar…", hacer = a.alExportar),
            boton(
                "respaldoImportar", "Traer un respaldo",
                if (d.importacionPendiente) "Listo: se pone la próxima vez que abras AIO. Elígelo para cancelarlo." else "Elige un respaldo de AIO. Se pone al volver a abrir AIO; antes se guarda lo que tienes ahora.",
                if (d.importacionPendiente) "Cancelar" else "Elegir…",
            ) { if (d.importacionPendiente) a.alCancelarImportacion() else a.alImportar() },
            d.aviso?.let { FilaDato("respaldoAviso", "Último respaldo", it) },
            nota = "El respaldo lleva tus claves de servicios: guárdalo como una contraseña. No lleva tus videos de inicio, las portadas bajadas, la música descargada ni lo de Cine (para eso, exporta la configuración).",
        ),
    ),
)

/** Ayuda: volver a ver las guías de primera vez y qué cambió en cada versión. [pedida]: ya se pidió y saldrá al entrar a la pantalla. */
fun apartadoAyuda(pedida: Boolean, version: String, alVerGuia: () -> Unit, alVerNovedades: () -> Unit, /** El grupo «Diagnóstico». */ diagnostico: GrupoCineAjustes? = null): ContenidoPagina = ContenidoPagina(
    listOfNotNull(
        grupo(
            "Ayuda",
            boton(
                "verGuia", "Ver guía de nuevo",
                if (pedida) "Listo: la guía sale la próxima vez que entres a una película o serie en Cine." else "Los pasos que señalan los botones de Cine la primera vez que entras a una película o serie.",
                if (pedida) "Lista" else "Ver de nuevo", !pedida, hacer = alVerGuia,
            ),
            boton("verNovedades", "Novedades", "Qué se agregó, se mejoró o se corrigió en cada actualización. $version", "Ver", hacer = alVerNovedades),
        ),
        diagnostico,
    ),
)

/** Diagnóstico: cuánto tarda AIO en abrir en esta PC (los últimos arranques), para copiarlo. null: todavía se está leyendo. */
internal fun grupoDiagnostico(arranques: List<com.aio.sistema.Arranque>?, copiado: Boolean, alCopiar: () -> Unit): GrupoCineAjustes {
    fun seg(a: com.aio.sistema.Arranque) = com.aio.sistema.RegistroDeArranque.segundos(a.de(com.aio.sistema.RegistroDeArranque.Lista))
    val ultimo = arranques?.firstOrNull()
    return grupo(
                "Diagnóstico",
                FilaPanel(
                    "arranques", "Cuánto tarda en abrir",
                    if (ultimo == null) "Los últimos 20 arranques de AIO en esta PC, con lo que tardó cada parte. No se manda a ningún lado."
                    else "Arranque rápido: ${ultimo.archivo.replaceFirstChar { it.lowercase() }}. Los últimos 20, con lo que tardó cada parte. No se manda a ningún lado.",
                    valor = if (arranques == null) "Leyendo…" else ultimo?.let(::seg) ?: "Sin datos", activa = ultimo != null,
                ) {
                    listOf(
                        GrupoCineAjustes("", listOf(boton("copiarArranques", "Copiar todo", "Para pegarlo en un mensaje.", if (copiado) "Copiado" else "Copiar", hacer = alCopiar))),
                        GrupoCineAjustes(
                            "Últimos arranques",
                            arranques.orEmpty().mapIndexed { i, a ->
                                com.aio.cine.FilaDato(
                                    "arranque:$i", com.aio.sistema.RegistroDeArranque.fecha(a),
                                    "Versión ${a.version} ${a.tipo}. Arranque rápido: ${a.archivo.replaceFirstChar { it.lowercase() }}. " +
                                        a.marcas.joinToString(" · ") { (n, ms) -> "$n ${com.aio.sistema.RegistroDeArranque.segundos(ms)}" },
                                    seg(a),
                                )
                            },
                        ),
                    )
                },
    )
}
