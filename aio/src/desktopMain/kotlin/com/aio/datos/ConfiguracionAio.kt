package com.aio.datos

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.SecureRandom
import java.util.Base64
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/*
 * Exportar e importar la configuración de AIO en un solo archivo .json («aio-config»): tú eliges qué entra y qué se aplica.
 *
 *   { "esquema": "aio-config", "version": 1, "minima": 1, "creado": "2026-12-23T15:37:00",
 *     "contenido": { "<parte>": { "<almacén>": { "<clave>": <valor> } } } }
 *
 * Con contraseña, en lugar de «contenido» va «cifrado» (AES-256-GCM con una clave de PBKDF2-HMAC-SHA256) y ni siquiera se sabe qué
 * partes trae. Compatible hacia adelante: un AIO anterior lee uno más nuevo si «minima» se lo permite, e ignora lo que no conoce.
 *
 * Un archivo así puede venir de otra persona: solo se escriben claves conocidas en archivos conocidos, nunca rutas ni nombres que
 * diga el archivo, y no se guarda ni se ejecuta código (el de los plugins no se exporta: Cine lo baja de su repositorio).
 */

/** Las partes que se eligen. [aviso]: por qué hay que pensarlo antes de compartirla (vienen desmarcadas). */
enum class ParteConfig(val id: String, val nombre: String, val explicacion: String, val aviso: String? = null, /** Se lleva aunque no se marque nada. */ val deFabrica: Boolean = aviso == null) {
    General("general", "Pantalla, sonido y controles", "Color, letra, hora, sonidos, animaciones, botones del control, teclado y puntero"),
    Juegos("juegos", "Ajustes de Juegos", "Biblioteca, tiendas, descargas, qué pasa al jugar y tus favoritos de Descubrir"),
    Cine("cine", "Ajustes de Cine", "Reproductor, idiomas, subtítulos, calidad, tráileres y servicios (sin sus claves)"),
    Catalogos("catalogos", "Catálogos y carpetas de Cine", "Qué filas salen, su orden, sus nombres y tus colecciones"),
    Musica("musica", "Ajustes de Música", "Aspecto, calidad, letras y volumen"),
    Guias("guias", "Guías que ya viste", "Para que en la otra PC no vuelvan a salir las guías de primera vez", deFabrica = false),
    Fuentes("fuentes", "Fuentes externas de juegos", "Las listas que agregaste en Descubrir", "Son tuyas: sus enlaces pueden ser privados."),
    Complementos("complementos", "Complementos de Cine", "Los complementos (Stremio) instalados y cuáles están encendidos", "Muchos llevan tu cuenta o tu clave dentro del enlace."),
    Plugins("plugins", "Plugins de Cine", "Los repositorios de plugins y sus ajustes", "Sus ajustes pueden llevar datos de tus cuentas."),
    Claves("claves", "Claves de servicios", "TorBox, Real-Debrid, AllDebrid, TMDB, MDBList, SteamGridDB, Steam, IGDB y las demás", "Quien las tenga puede usar tus cuentas."),
    Sesiones("sesiones", "Cuentas conectadas", "Trakt, MDBList y tus servidores de video", "Con esto se entra a tus cuentas sin contraseña."),
    Seguidos("seguidos", "Series y películas que sigues", "Lo que agregaste al Calendario", "Dice qué ves."),
    Rutas("rutas", "Carpetas de esta PC", "Dónde guardas juegos y música. En otra PC solo se ponen las que existan", "Pueden decir tu nombre de usuario de Windows."),
    ;

    val delicada: Boolean get() = aviso != null

    companion object { fun de(id: String) = entries.firstOrNull { it.id == id } }
}

/** Qué se hace con lo que ya hay en cada parte. */
enum class ModoImportar(val titulo: String, val detalle: String) {
    Combinar("Combinar", "Se agrega a lo que tienes; donde haya diferencia manda el archivo"),
    Reemplazar("Reemplazar", "En las partes elegidas queda solo lo del archivo"),
}

/** Lo que no se pudo hacer con un archivo, dicho para el usuario. */
class ErrorConfig(val motivo: Motivo, mensaje: String) : Exception(mensaje) {
    enum class Motivo { NoEsDeAio, Danado, VersionNueva, PideContrasena, ContrasenaMala }
}

/** Un archivo leído y revisado. [partes]: cuántos ajustes trae cada una. [ignorados]: los que este AIO no conoce. */
class PaqueteConfig internal constructor(internal val contenido: Map<ParteConfig, Map<String, Map<String, Any>>>, val creado: String, val ignorados: Int, val masNuevo: Boolean, val cifrado: Boolean) {
    val partes: Map<ParteConfig, Int> get() = contenido.mapValues { (_, a) -> a.values.sumOf { it.size } }

    /** «3 fuentes», «2 complementos», «12 ajustes». */
    fun resumen(p: ParteConfig): String {
        val a = contenido[p] ?: return "Nada"
        fun n(x: Int, uno: String, varios: String) = "$x ${if (x == 1) uno else varios}"
        fun json(prefijo: String) = a.values.flatMap { it.entries }.filter { it.key.startsWith(prefijo) }.map { it.value }
        return when (p) {
            ParteConfig.Fuentes -> n(json("download_sources").sumOf { (it as? JSONArray)?.length() ?: 0 }, "fuente", "fuentes")
            ParteConfig.Complementos -> n(json("installed_addon_urls").sumOf { lista(it).size }, "complemento", "complementos")
            ParteConfig.Plugins -> n(json("plugins_state").sumOf { objeto(it)?.optJSONArray("repositories")?.length() ?: 0 }, "repositorio", "repositorios")
            ParteConfig.Claves -> n(a.values.sumOf { m -> m.keys.count { !it.endsWith(".estado") } }, "clave", "claves")
            ParteConfig.Seguidos -> n(json("agregados").sumOf { (it as? JSONArray)?.length() ?: 0 }, "título", "títulos")
            ParteConfig.Rutas -> n(a.values.sumOf { it.size }, "carpeta", "carpetas")
            ParteConfig.Guias -> n(json("guias.vistas").sumOf { it.toString().split(',').count(String::isNotBlank) }, "guía", "guías")
            ParteConfig.Sesiones -> n(a.values.sumOf { it.size }, "cuenta", "cuentas")
            else -> n(a.values.sumOf { it.size }, "ajuste", "ajustes")
        }
    }
}

/** Cómo quedó: cuántos ajustes se pusieron y lo que no se pudo (carpetas que aquí no existen). */
class ResultadoConfig(val puestos: Int, val omitidos: Int)

private fun objeto(v: Any?): JSONObject? = v as? JSONObject ?: (v as? String)?.let { runCatching { JSONObject(it) }.getOrNull() }
private fun arreglo(v: Any?): JSONArray? = v as? JSONArray ?: (v as? String)?.let { runCatching { JSONArray(it) }.getOrNull() }
private fun lista(v: Any?): List<String> = arreglo(v)?.let { a -> (0 until a.length()).mapNotNull { i -> a.opt(i) as? String } }.orEmpty()
private fun JSONArray.objetos(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

/** La configuración que está en [datos] (AIO) y [nuvio] (el motor de Cine). Lee y escribe archivos: fuera del hilo de la interfaz. */
class ConfiguracionAio(private val datos: File, private val nuvio: File) {

    // ───────────── Qué hay en cada archivo y de qué parte es cada clave

    private enum class Tipo { Propiedades, Json }

    /** Un archivo de ajustes. [dentro]: los ajustes son el objeto con ese nombre. */
    private class Almacen(val id: String, val archivo: File, val tipo: Tipo, val dentro: String? = null)

    private val almacenes: Map<String, Almacen> = (
        listOf(
            Almacen("aio", File(datos, "aio.properties"), Tipo.Propiedades),
            Almacen("claves", File(datos, "claves.properties"), Tipo.Propiedades),
            Almacen("juegos", File(datos, "Juegos/Ajustes.json"), Tipo.Json),
            Almacen("musica", File(datos, "musica/biblioteca.json"), Tipo.Json, dentro = "ajustes"),
            Almacen("reproductor", File(datos, "cine-reproductor.json"), Tipo.Json),
            Almacen("seguidos", File(datos, "cine-seguidos.json"), Tipo.Json),
        ) + DeNuvio.keys.map { Almacen(it, File(nuvio, "$it.properties"), Tipo.Propiedades) }
        ).associateBy { it.id }

    companion object {
        const val ESQUEMA = "aio-config"
        const val VERSION = 1
        const val MaximoBytes = 64L * 1024 * 1024
        private const val MaximoValor = 24 * 1024 * 1024
        private const val Iteraciones = 600_000

        /** Los almacenes de Nuvio que llevan ajustes y de qué parte son. Los demás (historial, progreso, cachés, identidad) no se tocan. */
        private val DeNuvio: Map<String, ParteConfig> = mapOf(
            "nuvio_addons" to ParteConfig.Complementos,
            "nuvio_plugins" to ParteConfig.Plugins,
            "nuvio_home_catalog_settings" to ParteConfig.Catalogos, "nuvio_collections" to ParteConfig.Catalogos, "nuvio_collection_mobile_settings" to ParteConfig.Catalogos,
            "nuvio_player_settings" to ParteConfig.Cine, "nuvio_continue_watching_preferences" to ParteConfig.Cine, "nuvio_meta_screen_settings" to ParteConfig.Cine,
            "nuvio_poster_card_style" to ParteConfig.Cine, "nuvio_card_depth_style" to ParteConfig.Cine, "nuvio_stream_badge_settings" to ParteConfig.Cine,
            "nuvio_library_display_settings" to ParteConfig.Cine, "nuvio_season_view_mode" to ParteConfig.Cine, "nuvio_theme_settings" to ParteConfig.Cine,
            "torrent_settings" to ParteConfig.Cine, "nuvio_tmdb_settings" to ParteConfig.Cine, "nuvio_mdblist_settings" to ParteConfig.Cine, "nuvio_debrid_settings" to ParteConfig.Cine,
            "nuvio_trakt_settings" to ParteConfig.Cine, "nuvio_trakt_comments" to ParteConfig.Cine, "nuvio_autosync_settings" to ParteConfig.Cine, "audio_sync_settings" to ParteConfig.Cine,
            "nuvio_custom_poster_url" to ParteConfig.Claves,
            "nuvio_trakt_auth" to ParteConfig.Sesiones, "nuvio_mdblist_auth" to ParteConfig.Sesiones, "server_credentials" to ParteConfig.Sesiones,
        )

        private val secreta = Regex("""(?i)(api_?key|token|secret|passw|npsso|credential|client_id|steam_id|^dl_key_|_key$|publishable|session|cookie|refresh)""")
        private val rutasJuegos = setOf("data_root", "dl_folder", "dl_7z", "aio_ls_ruta", "music_folder", "scan_folders", "recomp_folders")
        /** De esta PC, de este momento o permisos que cada quien da: nunca van. */
        private val nunca = setOf("primerInicioHecho", "cine.estrenoAnimado", "tipo_cambio", "onboarding_done", "dl_notice", "gamer_avatar", "gamer_banner", "bg_custom_tracks", "bg_music_track", "controles.elegido", "pending_external_playback")

        /**
         * De qué parte es [clave] en [almacen]; null: no se exporta. Cualquier clave con nombre de secreto cuenta como tal, esté
         * donde esté: así un ajuste nuevo de Cine con una clave dentro no se va con los ajustes normales.
         */
        fun parteDe(almacen: String, clave: String): ParteConfig? {
            // qué novedades se leyeron depende de la versión de esta PC
            if (clave in nunca || clave.startsWith("novedades.") || clave.startsWith("scraper_code_") || clave.startsWith("pending_") || "pending_device" in clave) return null
            return when (almacen) {
                "aio" -> when (clave) { "carpetaPrincipal", "video.elegido" -> ParteConfig.Rutas; "guias.vistas" -> ParteConfig.Guias; else -> ParteConfig.General }
                "claves" -> ParteConfig.Claves
                "juegos" -> when {
                    clave == "download_sources" -> ParteConfig.Fuentes
                    clave in rutasJuegos -> ParteConfig.Rutas
                    secreta.containsMatchIn(clave) -> ParteConfig.Claves
                    clave.startsWith("aio_sonidos") || clave == "aio_transiciones" || clave == "aio_reducir_sin_cargador" || clave.startsWith("pad_") -> ParteConfig.General
                    else -> ParteConfig.Juegos
                }
                "musica" -> if (clave == "carpeta" || clave == "carpetasPc") ParteConfig.Rutas else if (clave == "salidaAudio") null else ParteConfig.Musica
                "reproductor" -> if (clave == "retardos") null else ParteConfig.Cine
                "seguidos" -> if (clave == "agregados" || clave == "quitados") ParteConfig.Seguidos else null
                else -> when (val p = DeNuvio[almacen]) {
                    null -> null
                    ParteConfig.Cine -> when {
                        clave == "stream_auto_play_selected_addons" -> ParteConfig.Complementos
                        clave == "stream_auto_play_selected_plugins" -> ParteConfig.Plugins
                        secreta.containsMatchIn(clave) -> ParteConfig.Claves
                        else -> p
                    }
                    else -> p
                }
            }
        }

        fun nombreSugerido(ahora: java.time.LocalDateTime = java.time.LocalDateTime.now()): String =
            "AIO-configuracion-${ahora.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm"))}.json"

        private fun clave(contrasena: CharArray, sal: ByteArray, iteraciones: Int): SecretKeySpec {
            val spec = PBEKeySpec(contrasena, sal, iteraciones, 256)
            try { return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES") } finally { spec.clearPassword() }
        }

        /** Lo que se firma junto con lo cifrado: cambiar cualquiera de estos datos en el archivo lo invalida. */
        private fun firmado(version: Int, minima: Int, creado: String, iteraciones: Int) = "$ESQUEMA|$version|$minima|$creado|$iteraciones".toByteArray()

        private fun danado(que: String = "El archivo está dañado o incompleto.") = ErrorConfig(ErrorConfig.Motivo.Danado, "$que No se cambió nada.")

        /** Lee y revisa [texto]. Lanza [ErrorConfig]; nunca toca lo que tienes. */
        fun leer(texto: String, contrasena: String? = null): PaqueteConfig {
            if (texto.length > MaximoBytes) throw danado("El archivo es demasiado grande para ser una configuración.")
            val j = try { JSONObject(texto.removePrefix("\uFEFF")) } catch (e: JSONException) { throw danado("El archivo no se puede leer.") } catch (e: StackOverflowError) { throw danado() }
            if (j.optString("esquema") != ESQUEMA) throw ErrorConfig(ErrorConfig.Motivo.NoEsDeAio, "Ese archivo no es una configuración de AIO.")
            val version = j.optInt("version", -1); val minima = j.optInt("minima", version)
            if (version < 1) throw danado()
            if (minima > VERSION) throw ErrorConfig(ErrorConfig.Motivo.VersionNueva, "Este archivo se hizo con un AIO más nuevo. Actualiza AIO (Sistema › Actualizaciones) y vuelve a importarlo.")
            val creado = j.optString("creado")
            val c = j.optJSONObject("cifrado")
            val contenido = if (c == null) j.optJSONObject("contenido") ?: throw danado() else {
                if (contrasena.isNullOrEmpty()) throw ErrorConfig(ErrorConfig.Motivo.PideContrasena, "Este archivo tiene contraseña.")
                val iteraciones = c.optInt("iteraciones")
                if (c.optString("algoritmo") != "AES-256-GCM" || c.optString("derivacion") != "PBKDF2-HMAC-SHA256" || iteraciones !in 10_000..5_000_000) throw danado()
                val claro = try {
                    fun b(k: String) = Base64.getDecoder().decode(c.getString(k))
                    val sal = b("sal"); val iv = b("iv")
                    if (sal.size !in 8..64 || iv.size != 12) throw danado()
                    Cipher.getInstance("AES/GCM/NoPadding").run {
                        init(Cipher.DECRYPT_MODE, clave(contrasena.toCharArray(), sal, iteraciones), GCMParameterSpec(128, iv))
                        updateAAD(firmado(version, minima, creado, iteraciones))
                        doFinal(b("datos"))
                    }
                } catch (e: AEADBadTagException) {
                    throw ErrorConfig(ErrorConfig.Motivo.ContrasenaMala, "La contraseña no es esa (o el archivo está dañado).")
                } catch (e: ErrorConfig) { throw e } catch (e: Exception) { throw danado() }
                try { JSONObject(String(claro, Charsets.UTF_8)) } catch (e: JSONException) { throw danado() }
            }
            var ignorados = 0
            val partes = LinkedHashMap<ParteConfig, Map<String, Map<String, Any>>>()
            for (id in contenido.keySet()) {
                val o = contenido.optJSONObject(id) ?: throw danado()
                val parte = ParteConfig.de(id) ?: run { ignorados++; null } ?: continue
                val porAlmacen = LinkedHashMap<String, Map<String, Any>>()
                for (almacen in o.keySet()) {
                    val valores = o.optJSONObject(almacen) ?: throw danado()
                    val buenos = LinkedHashMap<String, Any>()
                    for (k in valores.keySet()) {
                        val v = valores.get(k)
                        // solo claves conocidas y en la parte que les toca: así una clave no puede ir escondida entre los ajustes
                        if (parteDe(almacen, k) != parte || k.length > 300 || (v is String && v.length > MaximoValor)) { ignorados++; continue }
                        buenos[k] = Limpieza.valor(almacen, k, v) ?: run { ignorados++; null } ?: continue
                    }
                    if (buenos.isNotEmpty()) porAlmacen[almacen] = buenos
                }
                if (porAlmacen.isNotEmpty()) partes[parte] = porAlmacen
            }
            if (partes.isEmpty()) throw ErrorConfig(ErrorConfig.Motivo.Danado, "El archivo no trae ningún ajuste que este AIO conozca. No se cambió nada.")
            return PaqueteConfig(partes, creado, ignorados, version > VERSION, c != null)
        }

        /** Escribe por un temporal: un corte de luz nunca deja el archivo a medias. */
        internal fun escribir(f: File, bytes: ByteArray) {
            f.absoluteFile.parentFile?.mkdirs()
            val t = File(f.absoluteFile.parentFile, f.name + ".nuevo")
            t.writeBytes(bytes)
            runCatching { Files.move(t.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
                .getOrElse { Files.move(t.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING) }
        }
    }

    // ───────────── Leer y escribir los archivos de ajustes

    private fun leerAlmacen(a: Almacen): Map<String, Any> {
        if (!a.archivo.isFile) return emptyMap()
        return when (a.tipo) {
            Tipo.Propiedades -> Properties().apply { a.archivo.inputStream().use { load(it) } }.entries.associate { it.key.toString() to it.value.toString() as Any }
            Tipo.Json -> {
                val o = JSONObject(a.archivo.readText()).let { if (a.dentro != null) it.optJSONObject(a.dentro) ?: JSONObject() else it }
                o.keySet().filter { !o.isNull(it) }.associateWith { o.get(it) }
            }
        }
    }

    private fun escribirAlmacen(a: Almacen, valores: Map<String, Any>) {
        val bytes = when (a.tipo) {
            Tipo.Propiedades -> java.io.ByteArrayOutputStream().also { s -> Properties().apply { valores.forEach { (k, v) -> setProperty(k, v.toString()) } }.store(s, "AIO") }.toByteArray()
            Tipo.Json -> {
                val nuevo = JSONObject().also { o -> valores.forEach { (k, v) -> o.put(k, v) } }
                (if (a.dentro == null) nuevo else (if (a.archivo.isFile) JSONObject(a.archivo.readText()) else JSONObject().put("version", 1)).put(a.dentro, nuevo)).toString(1).toByteArray()
            }
        }
        escribir(a.archivo, bytes)
    }

    // ───────────── Exportar

    private fun carpetaFuentes() = File(datos, "Juegos/Descargas/Fuentes")

    /** Lo que hay ahora, por partes. */
    fun actual(): PaqueteConfig {
        val m = LinkedHashMap<ParteConfig, LinkedHashMap<String, LinkedHashMap<String, Any>>>()
        for (a in almacenes.values) for ((k, v) in runCatching { leerAlmacen(a) }.getOrDefault(emptyMap())) {
            val p = parteDe(a.id, k) ?: continue
            val limpio = (if (a.id == "juegos" && k == "download_sources") conContenido(v) else if (a.id == "nuvio_plugins" && k.startsWith("plugins_state")) sinCodigo(v) else v) ?: continue
            if (v is String && v.isEmpty()) continue
            m.getOrPut(p) { LinkedHashMap() }.getOrPut(a.id) { LinkedHashMap() }[k] = limpio
        }
        return PaqueteConfig(m, "", 0, masNuevo = false, cifrado = false)
    }

    /** Las fuentes, y la lista completa de las que salieron de un archivo de tu PC (en otra no existiría). */
    private fun conContenido(v: Any): JSONArray? = arreglo(v)?.objetos()?.let { l ->
        JSONArray(l.map { f ->
            val url = f.optString("url").takeIf { !f.isNull("url") }
            val o = JSONObject()
            for (k in listOf("id", "name", "url", "enabled", "favorite", "trust", "addedMs", "notes")) if (f.has(k) && !f.isNull(k)) o.put(k, f.get(k))
            if (url == null || !url.startsWith("http", true)) {
                o.remove("url")
                val id = f.optString("id")
                if (Limpieza.id.matches(id)) File(carpetaFuentes(), "$id.json").takeIf { it.isFile && it.length() < 20L * 1024 * 1024 }?.let { o.put("contenido", it.readText()) }
            }
            o
        })
    }

    /** Los plugins sin su código: Cine lo vuelve a bajar de su repositorio (fecha 0) y respeta cuáles están encendidos. */
    private fun sinCodigo(v: Any): String? = objeto(v)?.apply {
        optJSONArray("scrapers")?.objetos()?.forEach { it.put("code", "") }
        optJSONArray("repositories")?.objetos()?.forEach { it.put("lastUpdated", 0) }
    }?.toString()

    /** El archivo con [partes]; con [contrasena], cifrado. */
    fun exportar(partes: Set<ParteConfig>, contrasena: String? = null, ahora: java.time.LocalDateTime = java.time.LocalDateTime.now()): String {
        val contenido = JSONObject()
        actual().contenido.filterKeys { it in partes }.forEach { (p, al) -> contenido.put(p.id, JSONObject().also { o -> al.forEach { (a, v) -> o.put(a, JSONObject().also { x -> v.forEach { (k, y) -> x.put(k, y) } }) } }) }
        val creado = ahora.withNano(0).toString()
        val j = JSONObject().put("esquema", ESQUEMA).put("version", VERSION).put("minima", 1).put("creado", creado)
            .put("app", com.aio.actualizar.VersionAio.esta.texto)
        if (contrasena.isNullOrEmpty()) return j.put("contenido", contenido).toString(1)
        val azar = SecureRandom()
        val sal = ByteArray(16).also(azar::nextBytes); val iv = ByteArray(12).also(azar::nextBytes)
        val cifrado = Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, clave(contrasena.toCharArray(), sal, Iteraciones), GCMParameterSpec(128, iv))
            updateAAD(firmado(VERSION, 1, creado, Iteraciones))
            doFinal(contenido.toString().toByteArray())
        }
        fun b(x: ByteArray) = Base64.getEncoder().encodeToString(x)
        return j.put("cifrado", JSONObject().put("algoritmo", "AES-256-GCM").put("derivacion", "PBKDF2-HMAC-SHA256").put("iteraciones", Iteraciones).put("sal", b(sal)).put("iv", b(iv)).put("datos", b(cifrado))).toString(1)
    }

    // ───────────── Aplicar

    /** Los archivos que cambiaría [p] con [partes]. */
    private fun tocados(p: PaqueteConfig, partes: Set<ParteConfig>, modo: ModoImportar): List<Almacen> =
        almacenes.values.filter { a -> partes.any { x -> x in p.contenido && (a.id in p.contenido.getValue(x) || (modo == ModoImportar.Reemplazar && runCatching { leerAlmacen(a).keys.any { parteDe(a.id, it) == x } }.getOrDefault(false))) } }

    /**
     * Pone [partes] de [p]. Antes guarda los archivos que va a cambiar en [copia]; si algo falla a la mitad, todo regresa a como
     * estaba y se lanza la falla. Se llama con AIO sin haber leído sus ajustes (ver [ConfiguracionPendiente]).
     */
    fun aplicar(p: PaqueteConfig, partes: Set<ParteConfig>, modo: ModoImportar, copia: File): ResultadoConfig {
        val cambian = tocados(p, partes, modo)
        guardarCopia(cambian, copia)
        var puestos = 0; var omitidos = 0
        try {
            for (a in cambian) {
                // un archivo de ajustes ilegible no se pisa a ciegas: se detiene todo
                val valores = LinkedHashMap(leerAlmacen(a))
                for (x in partes) {
                    val nuevos = p.contenido[x]?.get(a.id).orEmpty()
                    if (x !in p.contenido) continue
                    if (modo == ModoImportar.Reemplazar) valores.keys.filter { parteDe(a.id, it) == x && it !in nuevos }.forEach { valores.remove(it) }
                    for ((k, v) in nuevos) {
                        val listo = if (x == ParteConfig.Rutas) Limpieza.ruta(k, v) else if (k == "download_sources") fuentes(valores[k], v as JSONArray, modo) else if (modo == ModoImportar.Combinar) juntar(a.id, k, valores[k], v) else v
                        if (listo == null) { omitidos++; continue }
                        valores[k] = listo; puestos++
                    }
                }
                escribirAlmacen(a, valores)
            }
        } catch (e: Exception) {
            restaurar(copia)
            throw e
        }
        return ResultadoConfig(puestos, omitidos)
    }

    /** En «Combinar», las listas se suman; lo demás lo decide el archivo. */
    private fun juntar(almacen: String, k: String, hay: Any?, nuevo: Any): Any {
        if (hay == null) return nuevo
        fun porClave(a: JSONArray?, b: JSONArray?, clave: (JSONObject) -> String): JSONArray {
            val m = LinkedHashMap<String, JSONObject>()
            a?.objetos()?.forEach { m[clave(it)] = it }; b?.objetos()?.forEach { m[clave(it)] = it }
            return JSONArray(m.values.toList())
        }
        return when {
            almacen == "nuvio_addons" && k.startsWith("installed_addon_urls") -> JSONArray((lista(hay) + lista(nuevo)).distinct()).toString()
            almacen == "nuvio_addons" && k.startsWith("addon_enabled_states") -> objeto(hay)?.let { o -> objeto(nuevo)?.let { n -> n.keySet().forEach { o.put(it, n.get(it)) } }; o.toString() } ?: nuevo
            almacen == "nuvio_plugins" && k.startsWith("plugins_state") -> {
                val a = objeto(hay) ?: return nuevo; val b = objeto(nuevo) ?: return hay
                // de un repositorio que ya tienes, los tuyos se quedan (con su código)
                val mios = a.optJSONArray("repositories")?.objetos().orEmpty().map { it.optString("manifestUrl") }.toSet()
                b.put("repositories", porClave(b.optJSONArray("repositories"), a.optJSONArray("repositories")) { it.optString("manifestUrl") })
                b.put("scrapers", porClave(JSONArray(b.optJSONArray("scrapers")?.objetos().orEmpty().filter { it.optString("repositoryUrl") !in mios }), a.optJSONArray("scrapers")) { it.optString("id") })
                b.toString()
            }
            almacen == "nuvio_collections" -> { val a = arreglo(hay); val b = arreglo(nuevo); if (a == null || b == null) nuevo else porClave(a, b) { it.optString("id") }.toString() }
            almacen == "nuvio_home_catalog_settings" -> {
                val a = objeto(hay) ?: return nuevo; val b = objeto(nuevo) ?: return hay
                // el orden del archivo primero; los catálogos que solo tienes tú, después
                val traidos = b.optJSONArray("items")?.objetos().orEmpty()
                val claves = traidos.map { it.optString("key") }.toSet()
                val ultimo = traidos.maxOfOrNull { it.optInt("order") } ?: 0
                val mios = a.optJSONArray("items")?.objetos().orEmpty().filter { it.optString("key") !in claves }.sortedBy { it.optInt("order") }.mapIndexed { i, o -> o.put("order", ultimo + 1 + i) }
                b.put("items", JSONArray(traidos + mios))
                b.put("hiddenFolders", JSONArray((lista(a.optJSONArray("hiddenFolders")) + lista(b.optJSONArray("hiddenFolders"))).distinct()))
                b.toString()
            }
            almacen == "seguidos" && k == "agregados" -> porClave(hay as? JSONArray, nuevo as? JSONArray) { "${it.optString("tipo")}:${it.optString("id")}" }
            almacen == "seguidos" && k == "quitados" -> JSONArray((lista(hay) + lista(nuevo)).distinct())
            k == "descubrir_favoritos" -> JSONArray((lista(hay) + lista(nuevo)).distinct()).toString()
            else -> nuevo
        }
    }

    /** Las fuentes de Descubrir: las que ya tienes (por su enlace) no se repiten, y a las de un archivo se les escribe su lista. */
    private fun fuentes(hay: Any?, nuevas: JSONArray, modo: ModoImportar): String {
        val lista = ArrayList(if (modo == ModoImportar.Combinar) arreglo(hay)?.objetos().orEmpty() else emptyList())
        for (f in nuevas.objetos()) {
            val url = f.optString("url").takeIf { it.isNotBlank() }
            val contenido = f.optString("contenido").takeIf { it.isNotBlank() }
            f.remove("contenido")
            val ya = lista.indexOfFirst { x -> if (url != null) x.optString("url").equals(url, true) else x.isNull("url") && x.optString("name") == f.optString("name") }
            val id = if (ya >= 0) lista[ya].optString("id") else f.optString("id").takeIf { i -> Limpieza.id.matches(i) && lista.none { it.optString("id") == i } } ?: "imp-${java.util.UUID.randomUUID().toString().take(8)}"
            f.put("id", id)
            if (contenido != null) escribir(File(carpetaFuentes(), "$id.json"), contenido.toByteArray())
            // sin fecha: se lee en cuanto se abra AIO
            if (ya >= 0) lista[ya] = f else lista += f
        }
        return JSONArray(lista.toList()).toString()
    }

    // ───────────── La copia de antes

    private fun ruta(a: Almacen) = if (a.archivo.toPath().startsWith(nuvio.toPath())) "nuvio/${a.archivo.name}" else "aio/${a.id}"

    private fun guardarCopia(l: List<Almacen>, copia: File) {
        val s = java.io.ByteArrayOutputStream()
        ZipOutputStream(s).use { z ->
            z.putNextEntry(ZipEntry("lista.txt")); z.write(l.joinToString("\n") { "${it.id} ${if (it.archivo.isFile) 1 else 0}" }.toByteArray()); z.closeEntry()
            l.filter { it.archivo.isFile }.forEach { a -> z.putNextEntry(ZipEntry(ruta(a))); a.archivo.inputStream().use { it.copyTo(z) }; z.closeEntry() }
        }
        escribir(copia, s.toByteArray())
    }

    /** Todo como estaba antes de importar. */
    fun restaurar(copia: File) = ZipFile(copia).use { z ->
        z.getInputStream(z.getEntry("lista.txt")).readBytes().decodeToString().lines().filter { it.isNotBlank() }.forEach { l ->
            val a = almacenes[l.substringBefore(' ')] ?: return@forEach
            if (l.endsWith("1")) escribir(a.archivo, z.getInputStream(z.getEntry(ruta(a))).readBytes()) else a.archivo.delete()
        }
    }
}

/** Lo que puede entrar de un archivo que quizá hizo otra persona. null: no se acepta. */
private object Limpieza {
    val id = Regex("[A-Za-z0-9_-]{1,64}")
    private fun web(u: String) = (u.startsWith("https://", true) || u.startsWith("http://", true)) && u.length < 8_000 && u.none { it.isWhitespace() }

    fun valor(almacen: String, k: String, v: Any): Any? = when {
        v == JSONObject.NULL -> null
        almacen == "juegos" && k == "download_sources" -> arreglo(v)?.objetos()?.filter { f -> f.optString("url").let { it.isBlank() || web(it) } && (f.has("url") || f.optString("contenido").isNotBlank()) }?.let { JSONArray(it) }
        almacen == "nuvio_addons" && k.startsWith("installed_addon_urls") -> arreglo(v)?.let { JSONArray(lista(it).filter { u -> web(u) || u.startsWith("stremio://", true) }).toString() }
        almacen == "nuvio_plugins" && k.startsWith("plugins_state") -> objeto(v)?.apply {
            put("repositories", JSONArray(optJSONArray("repositories")?.objetos().orEmpty().filter { web(it.optString("manifestUrl")) }.onEach { it.put("lastUpdated", 0) }))
            // aunque el archivo traiga código, no entra
            put("scrapers", JSONArray(optJSONArray("scrapers")?.objetos().orEmpty().filter { web(it.optString("repositoryUrl")) }.onEach { it.put("code", "") }))
        }?.toString()
        almacen == "nuvio_addons" || almacen == "nuvio_home_catalog_settings" -> objeto(v)?.toString()
        almacen == "nuvio_collections" -> arreglo(v)?.toString()
        almacen == "seguidos" || (almacen == "musica" && k == "carpetasPc") -> v as? JSONArray
        // las propiedades son texto; en los .json de AIO, texto, número o sí/no (y las listas del reproductor)
        almacen == "reproductor" || almacen == "musica" -> v
        v is String -> v
        v is Number || v is Boolean -> v.toString()
        else -> null
    }

    /** Una carpeta (o el programa de 7-Zip o Lossless Scaling) solo si existe en esta PC; nunca una de red. */
    fun ruta(k: String, v: Any): Any? {
        fun carpeta(t: String) = t.isNotBlank() && !t.startsWith("\\\\") && !t.startsWith("//") && runCatching { File(t).isAbsolute && File(t).isDirectory }.getOrDefault(false)
        return when (k) {
            "video.elegido" -> (v as? String)?.takeIf { it.none { c -> c == '/' || c == '\\' } }
            "dl_7z" -> (v as? String)?.takeIf { File(it).name.lowercase() in setOf("7z.exe", "7za.exe", "7z") && !it.startsWith("\\\\") && File(it).isFile }
            "aio_ls_ruta" -> (v as? String)?.takeIf { carpeta(it) || (File(it).name.equals("LosslessScaling.exe", true) && !it.startsWith("\\\\") && File(it).isFile) }
            "scan_folders", "recomp_folders" -> lista(v).filter(::carpeta).takeIf { it.isNotEmpty() }?.let { JSONArray(it).toString() }
            "carpetasPc" -> lista(v).filter(::carpeta).takeIf { it.isNotEmpty() }?.let { JSONArray(it) }
            else -> (v as? String)?.takeIf(::carpeta)
        }
    }
}

/**
 * Una importación espera a que AIO se cierre y se vuelva a abrir: con AIO abierta sus ajustes están en la memoria y al cerrarse
 * los volvería a escribir encima. [alEmpezar] corre antes de que nadie lea nada (ver [Rutas.datos]).
 */
object ConfiguracionPendiente {
    const val PENDIENTE = "config-pendiente.json"
    const val COPIA = "antes-de-importar-config.zip"
    const val RESULTADO = "config-resultado.txt"
    private const val DESHACER = "config-deshacer.txt"

    fun programar(datos: File, p: PaqueteConfig, partes: Set<ParteConfig>, modo: ModoImportar) {
        val contenido = JSONObject()
        p.contenido.filterKeys { it in partes }.forEach { (x, al) -> contenido.put(x.id, JSONObject().also { o -> al.forEach { (a, v) -> o.put(a, JSONObject().also { y -> v.forEach { (k, z) -> y.put(k, z) } }) } }) }
        val j = JSONObject().put("esquema", ConfiguracionAio.ESQUEMA).put("version", ConfiguracionAio.VERSION).put("creado", p.creado).put("modo", modo.name).put("contenido", contenido)
        File(datos, DESHACER).delete()
        ConfiguracionAio.escribir(File(datos, PENDIENTE), j.toString().toByteArray())
    }

    fun hay(datos: File) = File(datos, PENDIENTE).isFile || File(datos, DESHACER).isFile
    fun cancelar(datos: File) { File(datos, PENDIENTE).delete(); File(datos, DESHACER).delete() }

    /** ¿Se puede regresar a antes de la última importación? */
    fun sePuedeDeshacer(datos: File) = File(datos, COPIA).isFile
    fun programarDeshacer(datos: File) { File(datos, PENDIENTE).delete(); File(datos, DESHACER).writeText("1") }

    /** Lo que pasó la última vez, para decirlo en Configuración. */
    fun ultimoResultado(datos: File): String? = runCatching { File(datos, RESULTADO).readText().trim().ifEmpty { null } }.getOrNull()

    fun alEmpezar(datos: File, nuvio: File) {
        val pendiente = File(datos, PENDIENTE); val deshacer = File(datos, DESHACER); val copia = File(datos, COPIA)
        if (!pendiente.isFile && !deshacer.isFile) return
        val c = ConfiguracionAio(datos, nuvio)
        val dice = try {
            if (deshacer.isFile) { c.restaurar(copia); copia.delete(); "Se deshizo la última importación." }
            else {
                val texto = pendiente.readText()
                val p = ConfiguracionAio.leer(texto)
                val modo = runCatching { ModoImportar.valueOf(JSONObject(texto).getString("modo")) }.getOrDefault(ModoImportar.Combinar)
                val r = c.aplicar(p, p.partes.keys, modo, copia)
                "Configuración importada: ${r.puestos} ${if (r.puestos == 1) "ajuste" else "ajustes"}." + if (r.omitidos > 0) " ${r.omitidos} ${if (r.omitidos == 1) "carpeta no existe" else "carpetas no existen"} en esta PC y se ${if (r.omitidos == 1) "omitió" else "omitieron"}." else ""
            }
        } catch (e: Exception) { "No se pudo importar la configuración: ${e.message ?: "error"}. Todo quedó como estaba." }
        finally { pendiente.delete(); deshacer.delete() } // lleva tus claves sin cifrar: no se queda
        runCatching { File(datos, RESULTADO).writeText(dice) }
    }
}
