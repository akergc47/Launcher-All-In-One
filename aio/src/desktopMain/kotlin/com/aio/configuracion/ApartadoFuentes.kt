package com.aio.configuracion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.cine.FilaBoton
import com.aio.cine.FilaCampo
import com.aio.cine.FilaDato
import com.aio.cine.FilaPanel
import com.aio.cine.GrupoCineAjustes
import com.aio.cine.TonoFila
import com.aio.descargas.AtajoDescarga
import com.aio.descargas.LugarDescarga

/** Una de tus fuentes de juegos en Configuración. */
data class FuenteAjuste(
    val id: String,
    val nombre: String,
    /** El enlace o la ruta del archivo. */
    val direccion: String,
    /** «2 431 juegos · hace 3 h» o el problema. */
    val detalle: String,
    val error: Boolean = false,
    val activa: Boolean = true,
    /** Lo que pasó al leerla (para «Ver detalle»). */
    val informe: String? = null,
    /** 0 Confiable, 1 Sin evaluar, 2 Con precaución, 3 No confiable. */
    val confianza: Int = 1,
    val favorita: Boolean = false,
)

/** «Al descargar». */
data class AjustesAlDescargar(val carpeta: String, val aLaVez: Int, val extraer: Boolean)

/** El enlace que se está escribiendo en «Agregar una fuente». */
class EstadoPaginaFuentes {
    var direccion by mutableStateOf("")
}

/** Lo que hacen los botones de las fuentes. */
class AccionesFuentes(
    val alAgregar: (String) -> Unit = {},
    /** Recibe qué hacer con la ruta elegida. */
    val alElegirArchivo: ((String) -> Unit) -> Unit = {},
    val alActualizarTodas: () -> Unit = {},
    val alActivar: (FuenteAjuste, Boolean) -> Unit = { _, _ -> },
    val alActualizar: (FuenteAjuste) -> Unit = {},
    val alQuitar: (FuenteAjuste) -> Unit = {},
    val alConfianza: (FuenteAjuste, Int) -> Unit = { _, _ -> },
    val alFavorita: (FuenteAjuste) -> Unit = {},
    val alCambiarCarpeta: () -> Unit = {},
    val alCambiarALaVez: (Int) -> Unit = {},
    val alExtraer: (Boolean) -> Unit = {},
    /** Cierra el panel (después de agregar). */
    val alCerrarPanel: () -> Unit = {},
)

private val Confianzas = listOf("Confiable", "Sin evaluar", "Con precaución", "No confiable")

/**
 * Descargas de otras fuentes: tus listas JSON (agregar, actualizar y, en el panel de cada una, prenderla, su confianza y
 * quitarla) y qué pasa al descargar. [ocupado]: «Leyendo Mi fuente 1…» mientras se lee una.
 */
fun apartadoFuentes(
    fuentes: List<FuenteAjuste>, ajustes: AjustesAlDescargar,
    estado: EstadoPaginaFuentes = EstadoPaginaFuentes(), a: AccionesFuentes = AccionesFuentes(), ocupado: String? = null,
    /** Donde se guarda cómo es la notificación de descarga (null: sus ajustes no se muestran). */
    p: com.aio.juegos.PreferenciasJuegos? = null,
) = ContenidoPagina(
    listOf(
        GrupoCineAjustes(
            "Mis fuentes",
            listOf(
                FilaPanel("agregarFuente", "Agregar una fuente de descargas", "Pega el enlace de una lista JSON (como las de Hydra) o elige un archivo de tu PC.", "Agregar") {
                    fun agregar() { if (estado.direccion.isNotBlank()) { a.alAgregar(estado.direccion.trim()); estado.direccion = ""; a.alCerrarPanel() } }
                    listOf(
                        grupo(
                            "",
                            FilaCampo("direccionFuente", "Enlace o ruta", estado.direccion, "https://… o la ruta de un archivo .json") { estado.direccion = it },
                            boton("elegirArchivoFuente", "Elegir un archivo de mi PC", "", "Elegir…") { a.alElegirArchivo { estado.direccion = it } },
                            boton("pegarFuente", "Pegar del portapapeles", "", "Pegar") { textoDelPortapapeles()?.let { estado.direccion = it } },
                            boton("confirmarFuente", "Agregar esta fuente", "", "Agregar", estado.direccion.isNotBlank(), hacer = ::agregar),
                        ),
                    )
                },
            ) + fuentes.map { f ->
                FilaPanel(
                    "fuente:${f.id}", if (f.favorita) "${f.nombre} ★" else f.nombre, f.direccion,
                    if (!f.activa) "Apagada" else f.detalle, if (f.error) TonoFila.Mal else if (f.activa) TonoFila.Bien else TonoFila.Normal,
                ) { panelDeFuente(f, a) }
            } + listOfNotNull(
                if (fuentes.isNotEmpty()) FilaBoton("actualizarTodas", "Actualizar todas las fuentes", ocupado ?: "Vuelve a leer todas tus listas.", if (ocupado != null) "Leyendo…" else "Actualizar", hacer = a.alActualizarTodas) else null,
            ),
            "AIO no trae fuentes incluidas. Solo se usan las listas JSON que tú agregues; tú eres responsable de lo que descargas. Las claves de TorBox, Real-Debrid y AllDebrid se ponen en Cuentas.",
        ),
        grupo(
            "Al descargar",
            boton("carpetaJuegos", "Carpeta de juegos descargados", ajustes.carpeta.trimEnd('\\', '/') + "\\<juego>", "Cambiar…", hacer = a.alCambiarCarpeta),
            uno("aLaVez", "Descargas a la vez", "Las demás esperan su turno.", (1..4).toList(), ajustes.aLaVez, { "$it" }, elegir = a.alCambiarALaVez),
            si("extraer", "Instalar o extraer al terminar", "Y borrar los archivos temporales.", ajustes.extraer, cambiar = a.alExtraer),
            p?.let(::panelAvisoDescarga),
        ),
    ),
)

/** La notificación con la barra verde que acompaña mientras se baja un juego: una sola fila, con lo suyo dentro. */
private fun panelAvisoDescarga(p: com.aio.juegos.PreferenciasJuegos) = FilaPanel(
    "avisoDescarga", "Notificación de descarga", "Una barra verde con el avance que te acompaña por toda la app hasta que el juego termina de bajar.",
    if (p.avisoDescarga) p.avisoDescargaLugar.titulo else "Apagada",
) {
    listOf(
        grupo(
            "",
            si("avisoDescargaVer", "Ver la descarga en toda la app", "Con el avance, pausar y abrir su carpeta.", p.avisoDescarga) { p.avisoDescarga = it },
            if (p.avisoDescarga) uno(
                "avisoDescargaLugar", "Dónde va", "Se cambia de lugar sola si ahí taparía el reproductor de Música, el teclado o la película en la ventanita. Sobre una película va arriba.",
                LugarDescarga.entries, p.avisoDescargaLugar, { it.titulo }, detalle = { it.detalle },
            ) { p.avisoDescargaLugar = it } else null,
            if (p.avisoDescarga) uno(
                "avisoDescargaAtajo", "Ocultarla y regresarla", "El botón se mantiene presionado; un toque sigue haciendo lo de siempre. Solo cuenta mientras hay una descarga.",
                AtajoDescarga.entries, p.avisoDescargaAtajo, { it.titulo }, detalle = { it.detalle },
            ) { p.avisoDescargaAtajo = it } else null,
            if (p.avisoDescarga) si("avisoDescargaSonido", "Sonido al terminar", "Usa el volumen de sonidos de AIO: si está en 0, tampoco suena.", p.avisoDescargaSonido) { p.avisoDescargaSonido = it } else null,
        ),
    )
}

private fun panelDeFuente(f: FuenteAjuste, a: AccionesFuentes) = listOf(
    grupo(
        "",
        si("activa", "Usar esta fuente", "Por ahora se usan en «Similares», en la página de un juego.", f.activa) { a.alActivar(f, it) },
        uno("confianza", "Confianza", "Lo que piensas de esta fuente; se ve al descargar.", Confianzas.indices.toList(), f.confianza, { Confianzas[it] }) { a.alConfianza(f, it) },
        si("favorita", "Favorita", "Se prefiere cuando un juego está en varias.", f.favorita) { a.alFavorita(f) },
        FilaDato("estado", if (f.error) "Problema al leerla" else "Última lectura", f.informe.orEmpty(), f.detalle),
        boton("actualizar", "Actualizar", "Vuelve a leer la lista.", "Actualizar") { a.alActualizar(f) },
        boton("quitar", "Quitar fuente", "", "Quitar", confirmar = "Se quita «${f.nombre}» y sus juegos dejan de salir en Similares. Lo que ya descargaste se queda.") { a.alQuitar(f) },
    ),
)
