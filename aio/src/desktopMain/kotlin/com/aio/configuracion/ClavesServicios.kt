package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.aio.cine.FilaCampo
import com.aio.cine.FilaPanel
import com.aio.cine.GrupoCineAjustes
import com.aio.cine.TonoFila
import com.aio.ui.AioColores
import com.aio.ui.AioIconos
import com.aio.ui.Texto
import com.aio.ui.texto
import kotlinx.coroutines.launch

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
            "Toca «Generate API Key», cópiala y pégala abajo. AIO la prueba sola.",
        ),
    ),
    SteamWeb(
        GrupoClaves.Juegos, { AioIconos.Amigos }, "Steam Web API", "Amigos que tienen tus juegos, sus horas y tus logros",
        "steamcommunity.com/dev/apikey", "en «Domain name» escribe localhost; tu cuenta debe tener algún juego",
        listOf(
            "Entra a steamcommunity.com/dev/apikey con tu cuenta de Steam.",
            "En «Domain name» escribe localhost, acepta los términos y toca «Register».",
            "Copia la clave que aparece («Key») y pégala abajo. Tu cuenta debe tener algún juego.",
        ),
    ),
    Igdb(
        GrupoClaves.Juegos, { AioIconos.Libro }, "IGDB (cuenta de Twitch)", "Catálogo de Descubrir: géneros, modo de juego, sagas, fechas y próximos estrenos",
        "dev.twitch.tv/console/apps", "registra una app y copia Client ID y Client Secret; pide verificación en dos pasos",
        listOf(
            "Activa la verificación en dos pasos de tu cuenta de Twitch (Twitch lo pide para crear apps).",
            "En dev.twitch.tv/console/apps toca «Register Your Application»: cualquier nombre, en «OAuth Redirect URLs» pon http://localhost y en categoría «Application Integration».",
            "Abre la app, copia el Client ID, toca «New Secret» y copia el Client Secret. Pega los dos abajo (Pegar los pide uno por uno).",
        ),
        dosCampos = true,
    ),
    OpenCritic(
        GrupoClaves.Juegos, { AioIconos.Estrella }, "OpenCritic", "Calificación de OpenCritic en filtros y estadísticas",
        "rapidapi.com · OpenCritic API", "plan Basic gratis",
        listOf(
            "Crea una cuenta gratis en rapidapi.com.",
            "Busca «OpenCritic API» y suscríbete al plan «Basic» (gratis).",
            "En la pestaña «Endpoints» copia el valor de «X-RapidAPI-Key» y pégalo abajo.",
        ),
        opcional = true,
    ),
    MdbList(
        GrupoClaves.Cine, { AioIconos.Estadisticas }, "MDBList", "Calificaciones de IMDb, Rotten Tomatoes y más en las fichas",
        "mdblist.com/preferences", "sección «API Access»; puedes entrar con tu cuenta de Trakt",
        listOf(
            "Entra a mdblist.com (puedes iniciar sesión con tu cuenta de Trakt).",
            "Abre Preferences y baja a la sección «API Access».",
            "Copia tu «API Key» y pégala abajo.",
        ),
    ),
    Tmdb(
        GrupoClaves.Cine, { AioIconos.Cine }, "TMDB", "Nuvio ya trae una; pon la tuya solo si ves límites",
        "themoviedb.org/settings/api", "pide una clave de API de uso personal",
        listOf(
            "Crea una cuenta gratis en themoviedb.org y confirma tu correo.",
            "En Settings › API toca «Create» y elige uso personal («Developer»); llena el formulario corto.",
            "Copia la «API Key» y pégala abajo.",
        ),
        opcional = true,
    ),
    Trakt(
        GrupoClaves.Cine, { AioIconos.Sincronizar }, "Trakt", "Tu avance, tu lista y lo que ya viste, también en otros equipos",
        "trakt.tv/oauth/applications", "crea una app gratis y copia su Client ID y su Client Secret",
        listOf(
            "Entra a trakt.tv/oauth/applications con tu cuenta (es gratis) y crea una aplicación nueva («New Application» o el botón +).",
            "Name: AIO. En «Redirect URI» escribe exactamente urn:ietf:wg:oauth:2.0:oob y guarda. Lo demás puede quedar vacío.",
            "Copia el Client ID y pégalo abajo; después copia el Client Secret y pégalo también.",
            "Luego ve a Configuración › Cine › Servicios conectados › Seguimiento (Trakt) y presiona Conectar.",
        ),
        dosCampos = true,
    ),
    TorBox(
        GrupoClaves.Descargas, { AioIconos.Nube }, "TorBox", "Descargas en la nube y fuentes rápidas en Cine",
        "torbox.app/settings", "sección «API Key»",
        listOf("Entra a torbox.app con tu cuenta.", "Abre Settings y busca la sección «API Key».", "Copia la clave y pégala abajo."),
        conectada = true,
    ),
    RealDebrid(
        GrupoClaves.Descargas, { AioIconos.Nube }, "Real-Debrid", "Fuentes en caché para Cine y descargas de juegos",
        "real-debrid.com/apitoken", "la clave aparece al entrar",
        listOf("Inicia sesión en real-debrid.com.", "Abre real-debrid.com/apitoken: la clave aparece en la página.", "Cópiala y pégala abajo."),
        conectada = true,
    ),
    AllDebrid(
        GrupoClaves.Descargas, { AioIconos.Nube }, "AllDebrid", "Fuentes en caché para Cine y descargas de juegos",
        "alldebrid.com/apikeys", "crea una clave nueva",
        listOf("Inicia sesión en alldebrid.com.", "Abre alldebrid.com/apikeys y crea una clave nueva (ponle AIO de nombre).", "Cópiala y pégala abajo."),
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

/** Cómo va una clave. */
enum class EstadoClave { SinClave, Probando, Funciona, NoFunciona }

/** Una clave guardada y cómo salió su última prueba. */
@Immutable
data class Clave(val valor: String = "", val estado: EstadoClave = EstadoClave.SinClave)

/** Lo que hacen los botones de una clave. */
class AccionesClaves(
    val alEscribir: (ServicioClave, String) -> Unit = { _, _ -> },
    val alPegar: (ServicioClave) -> Unit = {},
    val alProbar: (ServicioClave) -> Unit = {},
    val alProbarTodas: () -> Unit = {},
    val alMostrar: () -> Unit = {},
    val alAbrirPagina: (ServicioClave) -> Unit = {},
)

/** Lo que se lee a la derecha de una clave: Funciona/Conectada, Sin clave, Opcional, Probando… o No funciona. */
internal fun estadoDeClave(s: ServicioClave, c: Clave): Pair<String, TonoFila> = when {
    c.estado == EstadoClave.Funciona -> (if (s.conectada) "Conectada" else "Funciona") to TonoFila.Bien
    c.estado == EstadoClave.Probando -> "Probando…" to TonoFila.Normal
    c.estado == EstadoClave.NoFunciona -> "No funciona" to TonoFila.Mal
    c.valor.isNotBlank() -> "Sin probar" to TonoFila.Aviso
    s.opcional -> "Opcional" to TonoFila.Normal
    else -> "Sin clave" to TonoFila.Normal
}

/**
 * Cuentas: una fila por servicio con cómo va su clave; A abre su panel con los pasos para conseguirla, la caja (con mostrar y
 * pegar), probarla y abrir su página. [usos]: para qué sirve cuando el texto de siempre no es cierto en esta compilación.
 */
fun apartadoClaves(claves: Map<ServicioClave, Clave>, mostrar: Boolean, a: AccionesClaves = AccionesClaves(), usos: Map<ServicioClave, String> = emptyMap(), /** Lo que va arriba de las claves. */ antes: GrupoCineAjustes? = null) = ContenidoPagina(
    listOfNotNull(antes) + GrupoClaves.entries.mapIndexed { n, g ->
        val filas = ServicioClave.entries.filter { it.grupo == g }.map { s ->
            val c = claves[s] ?: Clave()
            val (texto, tono) = estadoDeClave(s, c)
            FilaPanel(claveDe(s), "Clave de ${s.nombre}", usos[s] ?: s.uso, texto, tono, cuerpo = { PasosDeClave(s) }) {
                listOf(
                    grupo(
                        "",
                        FilaCampo("clave", s.nombre, c.valor, if (s.dosCampos) "Client ID:Client Secret" else "Pega o escribe tu clave", secreto = !mostrar) { a.alEscribir(s, it.trim()) },
                        boton("pegar", "Pegar del portapapeles", if (s.dosCampos) "Primero el Client ID y luego el Client Secret; al completar los dos, AIO los prueba sola" else "AIO la prueba sola", "Pegar") { a.alPegar(s) },
                        boton("probar", "Probar la clave", "", texto, c.valor.isNotBlank()) { a.alProbar(s) },
                        si("mostrar", "Mostrar la clave completa", "", mostrar) { a.alMostrar() },
                        boton("pagina", "Abrir su página en el navegador", listOf(s.pagina, s.pista).filter { it.isNotEmpty() }.joinToString(" · "), "Abrir") { a.alAbrirPagina(s) },
                        boton("quitar", "Quitar la clave", "", "Quitar", c.valor.isNotBlank(), confirmar = "Se borra la clave de ${s.nombre} de esta PC.") { a.alEscribir(s, "") },
                    ),
                )
            }
        }
        val todas = if (n == 0) listOf(boton("probarTodas", "Probar todas las claves", "Revisa con cada servicio si tus claves funcionan.", "Probar", claves.values.any { it.valor.isNotBlank() }, hacer = a.alProbarTodas)) else emptyList()
        GrupoCineAjustes(
            g.nombre, todas + filas,
            "Todas son gratis. Se guardan solo en esta PC, nunca se suben ni se comparten. La de Trakt solo prepara la conexión: después entra a Cine › Servicios conectados › Seguimiento.",
        )
    },
)

/** «Cómo conseguirla · gratis, 1 minuto» con sus pasos numerados. */
@Composable
private fun PasosDeClave(s: ServicioClave) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.n)).background(AioColores.Fondo).padding(horizontal = 24.n, vertical = 18.n), verticalArrangement = Arrangement.spacedBy(10.n)) {
        Texto("Cómo conseguirla · gratis, 1 minuto", texto(17.ns, FontWeight.Bold), sinCorte = true)
        s.pasos.forEachIndexed { i, p ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.n)) {
                Box(Modifier.size(28.n).clip(CircleShape).background(ColoresAjustes.Apagado), contentAlignment = Alignment.Center) { Texto("${i + 1}", texto(15.ns, FontWeight.Bold), sinCorte = true) }
                Texto(p, texto(17.ns, color = ColoresAjustes.Ayuda), Modifier.weight(1f).padding(top = 3.n))
            }
        }
    }
}

/**
 * Las claves de verdad: carga lo guardado, guarda cada cambio en esta PC y prueba la clave sola al pegarla. [abrirPagina] abre
 * la dirección (en el navegador del sistema).
 */
@Composable
fun clavesVivas(usos: Map<ServicioClave, String>, abrirPagina: (String) -> Unit, antes: GrupoCineAjustes? = null, alGuardar: () -> Unit = {}): ContenidoPagina {
    var claves by remember { mutableStateOf(AlmacenClaves.cargar()) }
    var mostrar by remember { mutableStateOf(false) }
    val alcance = rememberCoroutineScope()
    var vista by remember { mutableIntStateOf(AlmacenClaves.version) }
    // las cambió otra parte («Desconectar» de las fuentes de descarga): se leen otra vez
    LaunchedEffect(AlmacenClaves.version) { if (AlmacenClaves.version != vista) { claves = AlmacenClaves.cargar(); vista = AlmacenClaves.version } }
    fun cambiar(s: ServicioClave, c: Clave) {
        claves = claves + (s to c)
        AlmacenClaves.guardar(claves)
        vista = AlmacenClaves.version
        alGuardar()
    }
    fun probar(s: ServicioClave) {
        val c = claves[s] ?: return
        if (c.valor.isBlank()) return
        cambiar(s, c.copy(estado = EstadoClave.Probando))
        alcance.launch {
            val bien = probarClave(s, c.valor)
            // si la clave cambió mientras se probaba, la prueba ya no cuenta
            if (claves[s]?.valor == c.valor) cambiar(s, c.copy(estado = if (bien) EstadoClave.Funciona else EstadoClave.NoFunciona))
        }
    }
    return apartadoClaves(
        claves, mostrar,
        AccionesClaves(
            alEscribir = { s, v -> cambiar(s, Clave(v)) },
            alPegar = { s ->
                textoDelPortapapeles()?.let { pegado ->
                    val v = pegarEn(s, claves[s]?.valor ?: "", pegado)
                    cambiar(s, Clave(v))
                    if (!s.dosCampos || v.substringAfter(':', "").isNotEmpty()) probar(s)
                }
            },
            alProbar = { probar(it) },
            alProbarTodas = { claves.keys.toList().forEach { probar(it) } },
            alMostrar = { mostrar = !mostrar },
            alAbrirPagina = { abrirPagina(it.direccion) },
        ),
        usos, antes,
    )
}
