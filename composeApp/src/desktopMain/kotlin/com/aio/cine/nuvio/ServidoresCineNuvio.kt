package com.aio.cine.nuvio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aio.cine.FilaBoton
import com.aio.cine.FilaCineAjuste
import com.aio.cine.FilaDato
import com.aio.cine.FilaInterruptor
import com.aio.cine.FilaTexto
import com.aio.cine.GrupoCineAjustes
import com.aio.cine.ServiciosCine
import com.nuvio.app.features.servers.ServerConnection
import com.nuvio.app.features.servers.ServerFailure
import com.nuvio.app.features.servers.ServerProviders
import com.nuvio.app.features.servers.ServerRepository
import com.nuvio.app.features.servers.message
import com.nuvio.app.features.servers.plex.PlexProvider
import com.nuvio.app.features.servers.silo.SiloProvider
import com.nuvio.app.features.settings.PlexCodeMode
import com.nuvio.app.features.settings.PlexSignInFlow
import com.nuvio.app.features.settings.PlexSignInState
import com.nuvio.app.features.settings.PlexSignInStep
import com.nuvio.app.features.settings.SiloSignInFlow
import com.nuvio.app.features.settings.SiloSignInState
import com.nuvio.app.features.settings.SiloSignInStep
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/**
 * Configuración › Cine › Servidores multimedia: Jellyfin y Emby con usuario y contraseña, Plex y Silo con código,
 * con lo mismo que usa Nuvio (ServerRepository y sus flujos de inicio de sesión).
 */
internal class ServidoresCineNuvio(private val alcance: CoroutineScope, private val servicios: () -> ServiciosCine) {
    private var direccion by mutableStateOf("")
    private var usuario by mutableStateOf("")
    private var clave by mutableStateOf("")
    private var mensaje by mutableStateOf<String?>(null)
    private var plex by mutableStateOf<PlexSignInFlow?>(null)
    private var silo by mutableStateOf<SiloSignInFlow?>(null)

    private fun conectado(c: ServerConnection) {
        servicios().aviso("Se conectó ${c.name}.")
        cerrar()
    }

    private fun cerrar() {
        plex?.close()
        silo?.close()
        plex = null
        silo = null
        clave = ""
    }

    private fun conectarConClave(id: String) {
        val proveedor = ServerProviders.forId(id) ?: return
        mensaje = "Conectando…"
        alcance.launch {
            mensaje = try {
                conectado(ServerRepository.connect(proveedor, direccion.trim(), usuario.trim(), clave))
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                (e as? com.nuvio.app.features.servers.ServerException)?.let { getString(it.failure.message()) } ?: "No se pudo conectar."
            }
        }
    }

    @Composable
    private fun texto(f: ServerFailure?): String? {
        if (f == null) return null
        return org.jetbrains.compose.resources.stringResource(f.message())
    }

    @Composable
    fun pagina(): List<GrupoCineAjustes> {
        val s by remember { ServerRepository.ensureLoaded(); ServerRepository.uiState }.collectAsState()
        val grupos = mutableListOf<GrupoCineAjustes>()
        for (c in s.connections) {
            val tipo = ServerProviders.forId(c.providerId)?.displayName ?: c.providerId
            grupos += GrupoCineAjustes(
                "$tipo · ${c.name}",
                buildList<FilaCineAjuste> {
                    add(FilaInterruptor("s:${c.id}", "Usar este servidor", listOf(c.userName, c.address).filter { it.isNotBlank() }.joinToString(" · "), c.enabled) { ServerRepository.setEnabled(c.id, it) })
                    c.libraries.forEach { l ->
                        add(FilaInterruptor("s:${c.id}:${l.id}", l.name, "Biblioteca del servidor", l.selected, c.enabled) { ServerRepository.setLibrarySelected(c.id, l.id, it) })
                    }
                    add(FilaInterruptor("s:${c.id}:meta", "Usar las fichas del catálogo", "En lugar de las del servidor", c.useCatalogMetadata, c.enabled) { ServerRepository.setCatalogMetadata(c.id, it) })
                    add(FilaInterruptor("s:${c.id}:vistos", "Traer lo ya visto", "El avance y los vistos del servidor", c.importWatchState, c.enabled) { ServerRepository.setImportWatchState(c.id, it) })
                    add(FilaBoton("s:${c.id}:act", "Actualizar bibliotecas", "", "Actualizar", activa = c.enabled) {
                        alcance.launch { runCatching { ServerRepository.refreshLibraries(c.id) }.onFailure { servicios().aviso("No se pudo actualizar ${c.name}.") } }
                    })
                    add(FilaBoton("s:${c.id}:quitar", "Quitar el servidor", "", "Quitar", confirmar = "Se borra ${c.name} y su sesión de este equipo.") { ServerRepository.remove(c.id) })
                },
                s.failures[c.id]?.let { texto(it) },
            )
        }
        val flujoPlex = plex
        val flujoSilo = silo
        when {
            flujoPlex != null -> {
                val estado by flujoPlex.state.collectAsState()
                grupos += grupoPlex(flujoPlex, estado)
            }
            flujoSilo != null -> {
                val estado by flujoSilo.state.collectAsState()
                grupos += grupoSilo(flujoSilo, estado)
            }
            else -> {
                grupos += GrupoCineAjustes(
                    "Agregar Jellyfin o Emby",
                    listOf(
                        FilaTexto("n:dir", "Dirección del servidor", "", direccion, "http://192.168.1.10:8096") { direccion = it },
                        FilaTexto("n:usu", "Usuario", "", usuario, "usuario") { usuario = it },
                        FilaTexto("n:cla", "Contraseña", "", clave, "contraseña", secreto = true) { clave = it },
                        FilaBoton("n:jelly", "Conectar Jellyfin", "", "Conectar", activa = direccion.isNotBlank() && usuario.isNotBlank()) { conectarConClave("jellyfin") },
                        FilaBoton("n:emby", "Conectar Emby", "", "Conectar", activa = direccion.isNotBlank() && usuario.isNotBlank()) { conectarConClave("emby") },
                    ),
                    mensaje,
                )
                grupos += GrupoCineAjustes(
                    "Agregar Plex o Silo",
                    listOf(
                        FilaBoton("n:plex", "Conectar Plex", "Con un código en plex.tv/link", "Conectar") {
                            val p = ServerProviders.forId(PlexProvider.ID) as? PlexProvider ?: return@FilaBoton
                            plex = PlexSignInFlow(p, alcance, ::conectado).also { it.newCode(PlexCodeMode.LINK) }
                        },
                        FilaBoton("n:silo", "Conectar Silo", "Con la dirección y un código", "Conectar") {
                            val p = ServerProviders.forId(SiloProvider.ID) as? SiloProvider ?: return@FilaBoton
                            silo = SiloSignInFlow(p, alcance, ::conectado).also { it.start() }
                        },
                    ),
                )
            }
        }
        return grupos
    }

    private fun cancelar() = FilaBoton("n:no", "Cancelar", "", "Cancelar") { cerrar() }

    @Composable
    private fun grupoPlex(flujo: PlexSignInFlow, e: PlexSignInState): GrupoCineAjustes {
        val filas = buildList<FilaCineAjuste> {
            when (e.step) {
                PlexSignInStep.CODE -> {
                    val codigo = e.pin?.code
                    if (codigo != null) add(FilaBoton("n:codigo", "Código: $codigo", "Escríbelo en plex.tv/link", "Abrir página") { servicios().abrirEnlace("https://plex.tv/link") })
                    else add(FilaDato("n:codigo", "Pidiendo el código…", ""))
                    add(FilaBoton("n:otro", "Pedir otro código", "", "Pedir") { flujo.newCode(PlexCodeMode.LINK) })
                }
                PlexSignInStep.SERVERS -> {
                    if (e.serversLoading) add(FilaDato("n:carga", "Buscando tus servidores…", ""))
                    e.servers.forEach { s -> add(FilaBoton("n:s:${s.machineId}", s.name, if (s.owned) "Tu servidor" else "Compartido contigo", "Elegir", activa = !e.busy) { flujo.pickServer(s) }) }
                }
                PlexSignInStep.USERS -> e.users.forEach { u ->
                    add(FilaBoton("n:u:${u.id}", u.name, if (u.hasPin) "Con PIN" else "", "Elegir", activa = !e.busy) { flujo.pickUser(u) })
                }
                PlexSignInStep.PIN -> add(FilaTexto("n:pin", "PIN de ${e.pinFor?.name.orEmpty()}", if (e.pinWrong) "Ese PIN no es correcto" else "", "", "PIN", secreto = true) { flujo.submitPin(it) })
                PlexSignInStep.SIGNING_IN -> add(FilaDato("n:carga", "Conectando…", ""))
                PlexSignInStep.FAILED -> add(FilaBoton("n:otro", "No se pudo conectar", "", "Reintentar") { flujo.newCode(PlexCodeMode.LINK) })
            }
            add(cancelar())
        }
        return GrupoCineAjustes("Conectar Plex", filas, texto(e.error))
    }

    @Composable
    private fun grupoSilo(flujo: SiloSignInFlow, e: SiloSignInState): GrupoCineAjustes {
        val filas = buildList<FilaCineAjuste> {
            when (e.step) {
                SiloSignInStep.ADDRESS -> add(FilaTexto("n:silo:dir", "Dirección del servidor Silo", "", direccion, "http://192.168.1.10") { direccion = it; flujo.find(it) })
                SiloSignInStep.FINDING -> add(FilaDato("n:carga", "Buscando el servidor…", ""))
                SiloSignInStep.CODE -> {
                    val c = e.code
                    if (c != null) add(FilaBoton("n:codigo", "Código: ${c.userCode}", "Apruébalo en ${c.link}", "Abrir página") { servicios().abrirEnlace(c.linkWithCode) })
                    else add(FilaDato("n:carga", "Pidiendo el código…", ""))
                    add(FilaBoton("n:otro", "Pedir otro código", "", "Pedir") { flujo.newCode() })
                    if (e.server?.passwordSignIn == true) add(FilaBoton("n:pass", "Entrar con contraseña", "", "Elegir") { flujo.usePassword() })
                }
                SiloSignInStep.PASSWORD -> {
                    add(FilaTexto("n:usu", "Usuario", "", usuario, "usuario") { usuario = it })
                    add(FilaTexto("n:cla", "Contraseña", "", clave, "contraseña", secreto = true) { clave = it })
                    add(FilaBoton("n:entrar", "Entrar", "", "Conectar", activa = usuario.isNotBlank() && !e.busy) { flujo.signInWithPassword(usuario.trim(), clave) })
                }
                SiloSignInStep.PROFILES -> e.profiles.forEach { p ->
                    add(FilaBoton("n:p:${p.id}", p.name, if (p.hasPin) "Con PIN" else "", "Elegir", activa = !e.busy) { flujo.pickProfile(p) })
                }
                SiloSignInStep.PIN -> add(FilaTexto("n:pin", "PIN de ${e.pinFor?.name.orEmpty()}", if (e.pinWrong) "Ese PIN no es correcto" else "", "", "PIN", secreto = true) { flujo.submitPin(it) })
                SiloSignInStep.SIGNING_IN -> add(FilaDato("n:carga", "Conectando…", ""))
                SiloSignInStep.FAILED -> add(FilaBoton("n:otro", "No se pudo conectar", "", "Volver") { flujo.backToAddress() })
            }
            add(cancelar())
        }
        return GrupoCineAjustes("Conectar Silo", filas, texto(e.error))
    }
}
