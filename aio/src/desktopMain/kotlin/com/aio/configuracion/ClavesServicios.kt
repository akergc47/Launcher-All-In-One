package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import com.aio.entrada.marcarCampoDeTexto
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AioLetras
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.flexCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo
import com.aio.entrada.accion

/** Grupos de la página, en orden. */
enum class GrupoClaves(val nombre: String) { Juegos("Juegos"), Cine("Cine"), Descargas("Descargas · Juegos y Cine usan la misma") }

/**
 * Las claves gratuitas que usa AIO, con para qué sirven, dónde se consiguen y los pasos. [opcional]: AIO funciona sin
 * ella (sale «Opcional» en lugar de «Sin clave»). [conectada]: con clave dice «Conectada» (cuentas de descarga) en
 * lugar de «Funciona». [dosCampos]: pide Client ID y Client Secret (se pegan juntos, separados por «:»).
 */
enum class ServicioClave(
    val grupo: GrupoClaves,
    val icono: () -> ImageVector,
    val nombre: String,
    val uso: String,
    val pagina: String,
    val pista: String,
    val pasos: List<String>,
    val opcional: Boolean = false,
    val conectada: Boolean = false,
    val dosCampos: Boolean = false,
) {
    SteamGridDB(
        GrupoClaves.Juegos, { AioIconos.Imagen }, "SteamGridDB", "Portadas, fondos, logos e íconos (también animados) para tus juegos y apps",
        "steamgriddb.com/profile/preferences/api", "",
        listOf(
            "Entra a steamgriddb.com e inicia sesión con tu cuenta de Steam. No hay que llenar nada más.",
            "Abre tu perfil › Preferences › API.",
            "Toca «Generate API Key», cópiala y pégala arriba. AIO la prueba sola.",
        ),
    ),
    SteamWeb(
        GrupoClaves.Juegos, { AioIconos.Amigos }, "Steam Web API", "Amigos que tienen tus juegos, sus horas y tus logros",
        "steamcommunity.com/dev/apikey", "en «Domain name» escribe localhost; tu cuenta debe tener algún juego",
        listOf(
            "Entra a steamcommunity.com/dev/apikey con tu cuenta de Steam.",
            "En «Domain name» escribe localhost, acepta los términos y toca «Register».",
            "Copia la clave que aparece («Key») y pégala arriba. Tu cuenta debe tener algún juego.",
        ),
    ),
    Igdb(
        GrupoClaves.Juegos, { AioIconos.Libro }, "IGDB (cuenta de Twitch)", "Catálogo de Descubrir: géneros, modo de juego, sagas, fechas y próximos estrenos",
        "dev.twitch.tv/console/apps", "registra una app y copia Client ID y Client Secret; pide verificación en dos pasos",
        listOf(
            "Activa la verificación en dos pasos de tu cuenta de Twitch (Twitch lo pide para crear apps).",
            "En dev.twitch.tv/console/apps toca «Register Your Application»: cualquier nombre, en «OAuth Redirect URLs» pon http://localhost y en categoría «Application Integration».",
            "Abre la app, copia el Client ID, toca «New Secret» y copia el Client Secret. Pega los dos arriba (Pegar los pide uno por uno).",
        ),
        dosCampos = true,
    ),
    OpenCritic(
        GrupoClaves.Juegos, { AioIconos.Estrella }, "OpenCritic", "Calificación de OpenCritic en filtros y estadísticas",
        "rapidapi.com · OpenCritic API", "plan Basic gratis",
        listOf(
            "Crea una cuenta gratis en rapidapi.com.",
            "Busca «OpenCritic API» y suscríbete al plan «Basic» (gratis).",
            "En la pestaña «Endpoints» copia el valor de «X-RapidAPI-Key» y pégalo arriba.",
        ),
        opcional = true,
    ),
    MdbList(
        GrupoClaves.Cine, { AioIconos.Estadisticas }, "MDBList", "Calificaciones de IMDb, Rotten Tomatoes y más en las fichas",
        "mdblist.com/preferences", "sección «API Access»; puedes entrar con tu cuenta de Trakt",
        listOf(
            "Entra a mdblist.com (puedes iniciar sesión con tu cuenta de Trakt).",
            "Abre Preferences y baja a la sección «API Access».",
            "Copia tu «API Key» y pégala arriba.",
        ),
    ),
    Tmdb(
        GrupoClaves.Cine, { AioIconos.Cine }, "TMDB", "Nuvio ya trae una; pon la tuya solo si ves límites",
        "themoviedb.org/settings/api", "pide una clave de API de uso personal",
        listOf(
            "Crea una cuenta gratis en themoviedb.org y confirma tu correo.",
            "En Settings › API toca «Create» y elige uso personal («Developer»); llena el formulario corto.",
            "Copia la «API Key» y pégala arriba.",
        ),
        opcional = true,
    ),
    TorBox(
        GrupoClaves.Descargas, { AioIconos.Nube }, "TorBox", "Descargas en la nube y fuentes rápidas en Cine",
        "torbox.app/settings", "sección «API Key»",
        listOf("Entra a torbox.app con tu cuenta.", "Abre Settings y busca la sección «API Key».", "Copia la clave y pégala arriba."),
        conectada = true,
    ),
    RealDebrid(
        GrupoClaves.Descargas, { AioIconos.Nube }, "Real-Debrid", "Fuentes en caché para Cine y descargas de juegos",
        "real-debrid.com/apitoken", "la clave aparece al entrar",
        listOf("Inicia sesión en real-debrid.com.", "Abre real-debrid.com/apitoken: la clave aparece en la página.", "Cópiala y pégala arriba."),
        conectada = true,
    ),
    AllDebrid(
        GrupoClaves.Descargas, { AioIconos.Nube }, "AllDebrid", "Fuentes en caché para Cine y descargas de juegos",
        "alldebrid.com/apikeys", "crea una clave nueva",
        listOf("Inicia sesión en alldebrid.com.", "Abre alldebrid.com/apikeys y crea una clave nueva (ponle AIO de nombre).", "Cópiala y pégala arriba."),
        conectada = true,
    ),
    ;

    /** La dirección para abrir (las de RapidAPI no son una sola página: se abre la de la API). */
    val direccion: String
        get() = when (this) {
            OpenCritic -> "https://rapidapi.com/opencritic-opencritic-default/api/opencritic-api"
            SteamGridDB -> "https://www.steamgriddb.com/profile/preferences/api"
            else -> "https://" + pagina
        }
}

/** En la app real, para qué sirve cada clave cuando el texto de la ilustración no es cierto en esta compilación. */
val LocalUsosDeClaves = androidx.compose.runtime.staticCompositionLocalOf<Map<ServicioClave, String>> { emptyMap() }

/** Cómo va una clave. */
enum class EstadoClave { SinClave, Probando, Funciona, NoFunciona }

/** Una clave guardada y cómo salió su última prueba. */
@Immutable
data class Clave(val valor: String = "", val estado: EstadoClave = EstadoClave.SinClave)

/** Lo que muestra la página: las claves y cuál está abierta (con su campo y sus pasos). */
@Immutable
data class EstadoClaves(
    val claves: Map<ServicioClave, Clave> = emptyMap(),
    val abierta: ServicioClave? = ServicioClave.SteamGridDB,
    val mostrar: Boolean = false,
)

/** Monoespaciada del sistema (Consolas en Windows), como «ui-monospace, Consolas, monospace». */
private val Mono = FontFamily.Monospace

/**
 * «Claves de servicios» (diseno/ilustraciones/AjustesClaves.dc.html): cada clave con su estado, Pegar y cómo
 * conseguirla. La que está abierta muestra el campo, Probar y los pasos con «Abrir en el navegador».
 */
@Composable
fun PaginaClaves(
    estado: EstadoClaves,
    alAbrir: (ServicioClave?) -> Unit = {},
    alEscribir: (ServicioClave, String) -> Unit = { _, _ -> },
    alPegar: (ServicioClave) -> Unit = {},
    alProbar: (ServicioClave) -> Unit = {},
    alProbarTodas: () -> Unit = {},
    alMostrar: () -> Unit = {},
    alAbrirPagina: (ServicioClave) -> Unit = {},
) {
    FilaCss(Modifier.fillMaxWidth(), separacion = 16.dp, alinear = AlinearCss.Fin, justificar = Justificar.Entre, envolver = true) {
        ColumnaCss(separacion = 4.dp) {
            Texto("Claves de servicios", titulo(22.sp, FontWeight.Normal), sinCorte = true)
            Texto("Todas son gratis. Se guardan solo en esta PC, nunca se suben ni se comparten. Cada una se pega una vez.", texto(12.sp, color = AioColores.Apagado))
        }
        Boton(Modifier.accion("probarTodas", 12.dp, alElegir = alProbarTodas)) { Texto("Probar todas", texto(14.sp), sinCorte = true) }
    }
    for (g in GrupoClaves.entries) {
        ColumnaCss(separacion = 8.dp) {
            EtiquetaGrupo(g.nombre)
            ColumnaCss(Modifier.tarjeta().padding(4.dp)) {
                val servicios = ServicioClave.entries.filter { it.grupo == g }
                servicios.forEachIndexed { i, s ->
                    val ultima = i == servicios.lastIndex
                    val clave = estado.claves[s] ?: Clave()
                    if (estado.abierta == s) FilaClaveAbierta(s, clave, !ultima, estado.mostrar, alEscribir, alPegar, alProbar, alMostrar, alAbrirPagina) { alAbrir(s) }
                    else FilaClave(s, clave, !ultima, { alAbrir(s) }, { alPegar(s) })
                }
            }
        }
    }
    Texto(
        "Trakt no usa clave: se conecta con un código en Configuración › Cine › Seguimiento. Con control, «Abrir en el navegador» abre la página con el teclado en pantalla listo.",
        texto(12.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp),
    )
}

/** Pastilla del estado: Funciona/Conectada (verde con palomita), Sin clave, Opcional (ámbar) o No funciona (roja). */
@Composable
private fun PastillaClave(s: ServicioClave, c: Clave) {
    val (texto, fondo, color, palomita) = when {
        c.estado == EstadoClave.Funciona -> listOf(if (s.conectada) "Conectada" else "Funciona", Color(63, 207, 142).copy(alpha = 0.16f), AioColores.Verde, true)
        c.estado == EstadoClave.Probando -> listOf("Probando…", AioColores.Boton, AioColores.Apagado, false)
        c.estado == EstadoClave.NoFunciona -> listOf("No funciona", Color(229, 72, 77).copy(alpha = 0.16f), AioColores.Rojo, false)
        s.opcional -> listOf("Opcional", Color(245, 165, 36).copy(alpha = 0.14f), AioColores.Naranja, false)
        else -> listOf("Sin clave", AioColores.Boton, AioColores.Apagado, false)
    }
    FilaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(fondo as Color).padding(vertical = 4.dp, horizontal = 10.dp), separacion = 5.dp) {
        if (palomita as Boolean) AioIcono(AioIconos.Palomita, color as Color, 14.dp)
        Texto(texto as String, texto(12.sp, FontWeight.SemiBold, color as Color), sinCorte = true)
    }
}

/** «url · pista»: la dirección en monoespaciada y la pista en Inter (11.5 px, #8A94A8). */
private fun lineaPista(s: ServicioClave): AnnotatedString = buildAnnotatedString {
    append(s.pagina)
    if (s.pista.isNotEmpty()) withStyle(SpanStyle(fontFamily = AioLetras.Inter)) { append(" · " + s.pista) }
}

/** Fila cerrada: ícono, nombre, para qué sirve y dónde se consigue; estado, Pegar y la flecha para abrirla. */
@Composable
private fun FilaClave(s: ServicioClave, c: Clave, linea: Boolean, alAbrir: () -> Unit, alPegar: () -> Unit) {
    FilaCss(Modifier.fillMaxWidth().let { if (linea) it.lineaAbajo() else it }.padding(vertical = 13.dp, horizontal = 16.dp), separacion = 14.dp) {
        IconoFila(s.icono())
        ColumnaCss(Modifier.pesoCss(), separacion = 2.dp) {
            Texto(s.nombre, texto(14.sp, FontWeight.SemiBold))
            Texto(LocalUsosDeClaves.current[s] ?: s.uso, texto(12.sp, color = AioColores.Apagado))
            Texto(lineaPista(s), texto(11.5.sp, color = Color(0xFF8A94A8), familia = Mono))
        }
        PastillaClave(s, c)
        Boton(
            Modifier.accion("pegar:$s", 12.dp, alElegir = alPegar),
            relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp),
        ) {
            AioIcono(AioIconos.Portapapeles, AioColores.Texto, 15.dp)
            Texto("Pegar", texto(13.sp), sinCorte = true)
        }
        CajaCss(
            Modifier.flexCss(encoger = 0f).size(32.dp).medida("caja", "ib").accion("abrir:$s", 12.dp, alElegir = alAbrir)
                .clip(RoundedCornerShape(12.dp)),
            alineacion = Alignment.Center,
        ) { AioIcono(AioIconos.FlechaDerecha, AioColores.Apagado, 18.dp) }
    }
}

/** La clave tapada: puntos y los últimos 4 caracteres (o todo, con el ojo). */
private class ClaveTapada(private val mostrar: Boolean) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (mostrar || text.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val visibles = minOf(4, text.length)
        val t = "•".repeat(text.length - visibles) + text.text.takeLast(visibles)
        return TransformedText(AnnotatedString(t), OffsetMapping.Identity)
    }
}

/** Fila abierta: el campo de la clave con mostrar, Pegar y Probar, y «Cómo conseguirla» con sus pasos. */
@Composable
private fun FilaClaveAbierta(
    s: ServicioClave,
    c: Clave,
    linea: Boolean,
    mostrar: Boolean,
    alEscribir: (ServicioClave, String) -> Unit,
    alPegar: (ServicioClave) -> Unit,
    alProbar: (ServicioClave) -> Unit,
    alMostrar: () -> Unit,
    alAbrirPagina: (ServicioClave) -> Unit,
    alCerrar: () -> Unit,
) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(Modifier.fillMaxWidth().let { if (linea) it.lineaAbajo() else it }.padding(vertical = 14.dp, horizontal = 16.dp), separacion = 12.dp) {
        FilaCss(Modifier.accion("cerrar:$s", 12.dp, alElegir = alCerrar), separacion = 14.dp) {
            IconoFila(s.icono())
            ColumnaCss(Modifier.pesoCss(), separacion = 2.dp) {
                Texto(s.nombre, texto(14.sp, FontWeight.SemiBold))
                Texto(LocalUsosDeClaves.current[s] ?: s.uso, texto(12.sp, color = AioColores.Apagado))
            }
            PastillaClave(s, c)
        }
        FilaCss(separacion = 8.dp) {
            // flex:1; alto 42; radio 10; fondo negro al 30 %; borde #2A3142; relleno 0 12; monoespaciada con espaciado 1
            val forma = RoundedCornerShape(10.dp)
            FilaCss(Modifier.pesoCss().height(42.dp).clip(forma).background(Color.Black.copy(alpha = 0.3f)).border(1.dp, AioColores.Circulo, forma).padding(1.dp).padding(horizontal = 12.dp)) {
                // lo que se ve es un Texto (en la línea base del navegador); el campo para escribir va encima, sin
                // color, y solo pone el cursor
                val estiloCampo = texto(14.sp, color = AioColores.TextoSecundario, espaciado = 1.sp, familia = Mono)
                // el teclado en pantalla escribe aquí cuando el campo recibe el foco con el control
                val teclado = com.aio.teclado.rememberCampoTeclado(c.valor, { alEscribir(s, it.trim()) }, oculto = !mostrar)
                BasicTextField(
                    value = teclado.valorCampo,
                    onValueChange = teclado::alCambiarCampo,
                    singleLine = true,
                    textStyle = estiloCampo.copy(color = Color.Transparent),
                    cursorBrush = SolidColor(AioColores.Texto),
                    visualTransformation = ClaveTapada(mostrar),
                    modifier = Modifier.fillMaxWidth().marcarCampoDeTexto().then(teclado.modificador),
                    decorationBox = { campo ->
                        CajaCss(alineacion = Alignment.CenterStart) {
                            Texto(ClaveTapada(mostrar).filter(AnnotatedString(c.valor)).text.text, estiloCampo, sinCorte = true)
                            campo()
                        }
                    },
                )
            }
            CajaCss(
                Modifier.flexCss(encoger = 0f).size(40.dp).medida("caja", "ib").accion("mostrar", 12.dp, alElegir = alMostrar)
                    .clip(RoundedCornerShape(12.dp)).background(AioColores.Boton),
                alineacion = Alignment.Center,
            ) { AioIcono(AioIconos.i040, AioColores.TextoSecundario, 18.dp) }
            Boton(Modifier.accion("pegarAbierta", 12.dp) { alPegar(s) }) {
                AioIcono(AioIconos.Portapapeles, AioColores.Texto, 16.dp)
                Texto("Pegar", texto(14.sp), sinCorte = true)
            }
            Boton(Modifier.accion("probar", 12.dp) { alProbar(s) }) { Texto("Probar", texto(14.sp), sinCorte = true) }
        }
        ColumnaCss(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF10131A)).padding(vertical = 14.dp, horizontal = 16.dp), separacion = 10.dp) {
            Texto("Cómo conseguirla · gratis, 1 minuto", texto(12.sp, FontWeight.Bold))
            s.pasos.forEachIndexed { i, p ->
                FilaCss(separacion = 10.dp, alinear = AlinearCss.Inicio) {
                    CajaCss(Modifier.flexCss(encoger = 0f).size(20.dp).clip(CircleShape).background(AioColores.Boton), alineacion = Alignment.Center) {
                        Texto("${i + 1}", texto(11.sp, FontWeight.Bold), sinCorte = true)
                    }
                    Texto(p, texto(12.sp, color = AioColores.TextoSecundario), Modifier.pesoCss().padding(top = 1.dp))
                }
            }
            FilaCss(Modifier.padding(top = 2.dp), separacion = 10.dp, envolver = true) {
                Boton(Modifier.accion("pagina", 12.dp) { alAbrirPagina(s) }, fondo = acento) {
                    AioIcono(AioIconos.Navegador, Color.White, 17.dp)
                    Texto("Abrir en el navegador", texto(14.sp, FontWeight.Bold, Color.White), sinCorte = true)
                }
                Texto(s.pagina, texto(12.sp, color = Color(0xFF8A94A8), familia = Mono), sinCorte = true)
            }
        }
    }
}

/**
 * La página de claves con su estado: carga lo guardado, guarda cada cambio en esta PC y prueba la clave sola al
 * pegarla («AIO la prueba sola»). [abrirPagina] abre la dirección (en el navegador del sistema).
 */
@Composable
fun PaginaClavesViva(abrirPagina: (String) -> Unit, abierta: ServicioClave? = ServicioClave.SteamGridDB, alGuardar: () -> Unit = {}) {
    var estado by remember(abierta) { mutableStateOf(EstadoClaves(AlmacenClaves.cargar(), abierta = abierta)) }
    val alcance = rememberCoroutineScope()
    fun cambiar(s: ServicioClave, c: Clave) {
        estado = estado.copy(claves = estado.claves + (s to c))
        AlmacenClaves.guardar(estado.claves)
        alGuardar()
    }
    fun probar(s: ServicioClave) {
        val c = estado.claves[s] ?: return
        if (c.valor.isBlank()) return
        cambiar(s, c.copy(estado = EstadoClave.Probando))
        alcance.launch {
            val bien = probarClave(s, c.valor)
            // si la clave cambió mientras se probaba, la prueba ya no cuenta
            if (estado.claves[s]?.valor == c.valor) cambiar(s, c.copy(estado = if (bien) EstadoClave.Funciona else EstadoClave.NoFunciona))
        }
    }
    PaginaClaves(
        estado,
        alAbrir = { s -> estado = estado.copy(abierta = if (estado.abierta == s) null else s) },
        alEscribir = { s, v -> cambiar(s, Clave(v)) },
        alPegar = { s ->
            textoDelPortapapeles()?.let { pegado ->
                val v = pegarEn(s, estado.claves[s]?.valor ?: "", pegado)
                cambiar(s, Clave(v))
                if (!s.dosCampos || v.substringAfter(':', "").isNotEmpty()) probar(s)
            }
        },
        alProbar = { probar(it) },
        alProbarTodas = { estado.claves.keys.toList().forEach { probar(it) } },
        alMostrar = { estado = estado.copy(mostrar = !estado.mostrar) },
        alAbrirPagina = { abrirPagina(it.direccion) },
    )
}
