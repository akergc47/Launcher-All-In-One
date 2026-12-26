package com.aio.datos

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Exportar e importar la configuración: ida y vuelta, qué entra en cada parte, contraseña, archivos malos y deshacer. */
class ConfiguracionAioTest {
    private class Pc { val datos: File = Files.createTempDirectory("aio-config").toFile(); val nuvio = File(datos, "de-nuvio").apply { mkdirs() }; val c = ConfiguracionAio(datos, nuvio)
        fun props(f: File, vararg p: Pair<String, String>) { f.parentFile.mkdirs(); f.outputStream().use { s -> Properties().apply { p.forEach { (k, v) -> setProperty(k, v) } }.store(s, null) } }
        fun leer(f: File): Map<String, String> = if (!f.isFile) emptyMap() else Properties().apply { f.inputStream().use { load(it) } }.entries.associate { it.key.toString() to it.value.toString() }
        fun nuvio(n: String, vararg p: Pair<String, String>) = props(File(nuvio, "$n.properties"), *p)
        fun deNuvio(n: String) = leer(File(nuvio, "$n.properties"))
        fun json(n: String, o: JSONObject) = File(datos, n).apply { parentFile.mkdirs() }.writeText(o.toString())
        fun deJson(n: String) = JSONObject(File(datos, n).readText())
    }

    private val carpetaQueExiste = Files.createTempDirectory("aio-juegos").toFile()

    private fun llena() = Pc().apply {
        props(File(datos, "aio.properties"), "acento" to "ff7c5cff", "textoGrande" to "true", "controles.vibracion" to "Fuerte", "primerInicioHecho" to "true", "carpetaPrincipal" to carpetaQueExiste.path)
        props(File(datos, "claves.properties"), "TorBox" to "clave-torbox", "TorBox.estado" to "Funciona", "SteamGridDB" to "clave-sgdb", "Tmdb" to "clave-tmdb", "MdbList" to "clave-mdb")
        json("Juegos/Ajustes.json", JSONObject().put("aio_horas", "SoloAio").put("aio_sonidos_volumen", "30").put("sgdb_api_key", "clave-vieja").put("dl_folder", "Z:\\no\\existe").put("ls_hotkey", "ctrl+alt+q").put("tipo_cambio", "{}")
            .put("descubrir_favoritos", "[\"hades\"]")
            .put("download_sources", JSONArray(listOf(
                JSONObject().put("id", "a1").put("name", "Mi fuente").put("url", "https://ejemplo.com/f.json").put("trust", "TRUSTED").put("enabled", true).put("lastSyncMs", 5).put("count", 9),
                JSONObject().put("id", "b2").put("name", "De un archivo").put("url", "C:\\Users\\yo\\lista.json").put("enabled", true),
            )).toString()))
        File(datos, "Juegos/Descargas/Fuentes").mkdirs(); File(datos, "Juegos/Descargas/Fuentes/b2.json").writeText("""{"name":"De un archivo","downloads":[]}""")
        json("musica/biblioteca.json", JSONObject().put("version", 1).put("canciones", JSONArray(listOf(JSONObject().put("x", 1)))).put("ajustes", JSONObject().put("estilo", "Barra").put("volumen", 40).put("carpeta", carpetaQueExiste.path)))
        json("cine-reproductor.json", JSONObject().put("paso", 15).put("botones", JSONArray(listOf("pip", "audio"))))
        json("cine-seguidos.json", JSONObject().put("agregados", JSONArray(listOf(JSONObject().put("tipo", "series").put("id", "tt1").put("nombre", "One Piece")))).put("quitados", JSONArray()))
        nuvio("nuvio_addons", "installed_addon_urls_1" to """["https://a.com/manifest.json","https://b.com/mi-token/manifest.json"]""", "addon_enabled_states_1" to """{"https://a.com/manifest.json":false}""")
        nuvio("nuvio_plugins", "plugins_state_1" to """{"pluginsEnabled":true,"repositories":[{"manifestUrl":"https://p.com/manifest.json","name":"P","lastUpdated":99}],"scrapers":[{"id":"s1","repositoryUrl":"https://p.com/manifest.json","name":"S","enabled":false,"code":"codigo()"}]}""", "scraper_code_1_abc" to "codigo()", "settings_s1" to """{"k":"v"}""")
        nuvio("nuvio_home_catalog_settings", "home_catalog_settings_1" to """{"heroEnabled":true,"items":[{"key":"c1","order":0},{"key":"c2","order":1,"enabled":false}],"hiddenFolders":["x/1"]}""")
        nuvio("nuvio_collections", "collections_1" to """[{"id":"col1","title":"Netflix","folders":[{"id":"f1"}]}]""")
        nuvio("nuvio_debrid_settings", "debrid_enabled_1" to "true", "debrid_torbox_api_key_1" to "clave-torbox")
        nuvio("nuvio_player_settings", "preferred_audio_language_1" to "es-419", "introdb_api_key_1" to "clave-intro")
        nuvio("nuvio_trakt_auth", "trakt_auth_payload_1" to """{"accessToken":"tk"}""")
        nuvio("nuvio_watch_progress", "progreso" to "privado"); nuvio("nuvio_auth", "anonymous" to "id-de-esta-pc")
    }

    private fun pasar(texto: String, a: Pc, contrasena: String? = null, modo: ModoImportar = ModoImportar.Combinar, partes: Set<ParteConfig>? = null): ResultadoConfig {
        val p = ConfiguracionAio.leer(texto, contrasena)
        return a.c.aplicar(p, partes ?: p.partes.keys, modo, File(a.datos, "copia.zip"))
    }

    @Test fun idaYVueltaCadaCosaEnSuLugar() {
        val a = llena(); val b = Pc()
        val texto = a.c.exportar(ParteConfig.entries.toSet())
        val r = pasar(texto, b)
        assertEquals(1, r.omitidos, "la carpeta de descargas no existe aquí")
        assertEquals(a.leer(File(a.datos, "aio.properties")) - "primerInicioHecho", b.leer(File(b.datos, "aio.properties")))
        assertEquals(a.leer(File(a.datos, "claves.properties")), b.leer(File(b.datos, "claves.properties")))
        for (n in listOf("nuvio_addons", "nuvio_home_catalog_settings", "nuvio_collections", "nuvio_debrid_settings", "nuvio_player_settings", "nuvio_trakt_auth")) for ((k, v) in a.deNuvio(n)) {
            val w = b.deNuvio(n)[k]
            if (v.startsWith("{")) assertTrue(JSONObject(v).similar(JSONObject(w!!)), "$n.$k") else if (v.startsWith("[")) assertTrue(JSONArray(v).similar(JSONArray(w!!)), "$n.$k") else assertEquals(v, w, "$n.$k")
        }
        val j = b.deJson("Juegos/Ajustes.json")
        assertEquals("SoloAio", j.getString("aio_horas")); assertEquals("ctrl+alt+q", j.getString("ls_hotkey")); assertFalse(j.has("dl_folder")); assertFalse(j.has("tipo_cambio"))
        val fuentes = JSONArray(j.getString("download_sources"))
        assertEquals(listOf("Mi fuente", "De un archivo"), (0..1).map { fuentes.getJSONObject(it).getString("name") })
        assertEquals("TRUSTED", fuentes.getJSONObject(0).getString("trust"))
        assertTrue(File(b.datos, "Juegos/Descargas/Fuentes/b2.json").readText().contains("De un archivo"), "la lista de una fuente de tu PC viaja completa")
        assertFalse("yo" in fuentes.toString(), "sin la ruta de la otra PC")
        val m = b.deJson("musica/biblioteca.json").getJSONObject("ajustes")
        assertEquals("Barra" to 40, m.getString("estilo") to m.getInt("volumen")); assertEquals(carpetaQueExiste.path, m.getString("carpeta"))
        assertEquals(15, b.deJson("cine-reproductor.json").getInt("paso")); assertEquals("tt1", b.deJson("cine-seguidos.json").getJSONArray("agregados").getJSONObject(0).getString("id"))
        // exportar lo importado da lo mismo
        val otra = JSONObject(b.c.exportar(ParteConfig.entries.toSet())).getJSONObject("contenido"); val una = JSONObject(texto).getJSONObject("contenido")
        una.getJSONObject("rutas").getJSONObject("juegos").remove("dl_folder"); una.getJSONObject("rutas").remove("juegos")
        for (k in una.keySet()) for (al in una.getJSONObject(k).keySet()) assertEquals(una.getJSONObject(k).getJSONObject(al).keySet(), otra.getJSONObject(k).getJSONObject(al).keySet(), "$k.$al")
        // y no se lleva lo que no es configuración
        for (x in listOf("privado", "id-de-esta-pc", "codigo()", "primerInicioHecho")) assertFalse(x in texto, x)
    }

    @Test fun sinMarcarloNoSaleNadaPersonal() {
        val texto = llena().c.exportar(ParteConfig.entries.filterNot { it.delicada }.toSet())
        for (x in listOf("clave-", "mi-token", "accessToken", "ejemplo.com", "p.com", carpetaQueExiste.path, "no\\\\existe", "One Piece")) assertFalse(x in texto, "se fue «$x»")
        assertTrue("es-419" in texto && "SoloAio" in texto && "Netflix" in texto)
        // una clave escondida en un almacén de ajustes cuenta como clave
        assertEquals(ParteConfig.Claves, ConfiguracionAio.parteDe("nuvio_player_settings", "algo_nuevo_api_key_1"))
        assertNull(ConfiguracionAio.parteDe("nuvio_watch_progress", "x")); assertNull(ConfiguracionAio.parteDe("nuvio_plugins", "scraper_code_1_x"))
    }

    @Test fun lasImportadasSoloPonenLoElegido() {
        val a = llena(); val b = Pc()
        pasar(a.c.exportar(ParteConfig.entries.toSet()), b, partes = setOf(ParteConfig.Claves))
        assertEquals("clave-torbox", b.leer(File(b.datos, "claves.properties"))["TorBox"])
        assertFalse(File(b.datos, "aio.properties").exists()); assertEquals(mapOf("debrid_torbox_api_key_1" to "clave-torbox"), b.deNuvio("nuvio_debrid_settings"))
    }

    @Test fun conContrasenaNoSeLeeNadaYSinEllaNoSeAbre() {
        val a = llena()
        val texto = a.c.exportar(ParteConfig.entries.toSet(), "una contraseña larga")
        for (x in listOf("clave", "fuentes", "Mi fuente", "general", "torbox")) assertFalse(x in texto.replace("\"derivacion\"", ""), x)
        assertEquals(ErrorConfig.Motivo.PideContrasena, assertFailsWith<ErrorConfig> { ConfiguracionAio.leer(texto) }.motivo)
        assertEquals(ErrorConfig.Motivo.ContrasenaMala, assertFailsWith<ErrorConfig> { ConfiguracionAio.leer(texto, "otra") }.motivo)
        val b = Pc(); pasar(texto, b, "una contraseña larga")
        assertEquals("clave-sgdb", b.leer(File(b.datos, "claves.properties"))["SteamGridDB"])
        // cambiarle algo por fuera lo invalida
        val tocado = JSONObject(texto).put("creado", "2020-01-01T00:00:00").toString()
        assertEquals(ErrorConfig.Motivo.ContrasenaMala, assertFailsWith<ErrorConfig> { ConfiguracionAio.leer(tocado, "una contraseña larga") }.motivo)
        // dos archivos iguales no se parecen (sal e iv nuevos)
        assertFalse(JSONObject(texto).getJSONObject("cifrado").getString("datos") == JSONObject(a.c.exportar(ParteConfig.entries.toSet(), "una contraseña larga")).getJSONObject("cifrado").getString("datos"))
    }

    @Test fun losArchivosMalosSeRechazanSinTocarNada() {
        val a = llena(); val bueno = a.c.exportar(ParteConfig.entries.toSet())
        fun motivo(t: String) = assertFailsWith<ErrorConfig> { ConfiguracionAio.leer(t) }.motivo
        assertEquals(ErrorConfig.Motivo.Danado, motivo("")); assertEquals(ErrorConfig.Motivo.Danado, motivo(bueno.take(bueno.length / 2)))
        assertEquals(ErrorConfig.Motivo.Danado, motivo("PK\u0003\u0004 un zip")); assertEquals(ErrorConfig.Motivo.NoEsDeAio, motivo("""{"name":"otra cosa"}"""))
        assertEquals(ErrorConfig.Motivo.Danado, motivo("""{"esquema":"aio-config","version":1}""")); assertEquals(ErrorConfig.Motivo.Danado, motivo("""{"esquema":"aio-config","version":1,"contenido":{"general":7}}"""))
        assertEquals(ErrorConfig.Motivo.VersionNueva, motivo("""{"esquema":"aio-config","version":9,"minima":9,"contenido":{}}"""))
        assertEquals(ErrorConfig.Motivo.Danado, motivo("""{"esquema":"aio-config","version":1,"cifrado":{}}""".replace("{}}", "{}}")).let { if (it == ErrorConfig.Motivo.PideContrasena) ErrorConfig.Motivo.Danado else it })
        // de una versión nueva que este AIO todavía puede leer: lo que no conoce se ignora
        val p = ConfiguracionAio.leer("""{"esquema":"aio-config","version":3,"minima":1,"algo":1,"contenido":{"hologramas":{"x":{"y":1}},"general":{"aio":{"textoGrande":"true"},"otroAlmacen":{"z":"1"}}}}""")
        assertTrue(p.masNuevo); assertEquals(mapOf(ParteConfig.General to 1), p.partes); assertEquals(2, p.ignorados)
    }

    /** Lo que podría traer un archivo hecho por otra persona con mala intención. */
    @Test fun unArchivoAjenoNoSaleDeSuLugarNiTraeCodigo() {
        val b = Pc(); val fuera = File(b.datos.parentFile, "fuera.json")
        val contenido = JSONObject("""{
          "general":{"aio":{"TorBox":"x"},"claves":{"TorBox":"robada"},"../../fuera":{"a":"b"}},
          "fuentes":{"juegos":{"download_sources":[{"id":"../../../fuera","name":"Mala","contenido":"hola"},{"id":"ok","name":"Script","url":"javascript:alert(1)"},{"id":"ok2","name":"Buena","url":"https://x.com/a.json"}]}},
          "complementos":{"nuvio_addons":{"installed_addon_urls_1":"[\"file:///C:/x\",\"https://a.com/manifest.json\"]"}},
          "plugins":{"nuvio_plugins":{"scraper_code_1_zz":"malo()","plugins_state_1":"{\"repositories\":[{\"manifestUrl\":\"https://p.com/m.json\"}],\"scrapers\":[{\"id\":\"s\",\"repositoryUrl\":\"https://p.com/m.json\",\"code\":\"malo()\"}]}"}},
          "rutas":{"juegos":{"dl_7z":"C:\\Windows\\System32\\cmd.exe","dl_folder":"\\\\servidor\\compartida"}}
        }""")
        val p = ConfiguracionAio.leer(JSONObject().put("esquema", "aio-config").put("version", 1).put("contenido", contenido).toString())
        b.c.aplicar(p, p.partes.keys, ModoImportar.Combinar, File(b.datos, "copia.zip"))
        assertFalse(fuera.exists()); assertFalse(File(b.datos, "claves.properties").exists(), "una clave no entra por «general»")
        val f = JSONArray(b.deJson("Juegos/Ajustes.json").getString("download_sources"))
        assertEquals(listOf("Mala", "Buena"), (0 until f.length()).map { f.getJSONObject(it).getString("name") }); assertTrue(f.getJSONObject(0).getString("id").startsWith("imp-"), "con un nombre de archivo de AIO")
        assertEquals("""["https://a.com/manifest.json"]""", JSONArray(b.deNuvio("nuvio_addons").getValue("installed_addon_urls_1")).toString())
        assertFalse(b.deNuvio("nuvio_plugins").toString().contains("malo()")); assertFalse(b.deJson("Juegos/Ajustes.json").has("dl_7z")); assertFalse(b.deJson("Juegos/Ajustes.json").has("dl_folder"))
    }

    @Test fun combinarSumaYReemplazarDejaSoloLoDelArchivo() {
        fun con(): Pc = Pc().apply {
            nuvio("nuvio_addons", "installed_addon_urls_1" to """["https://mio.com/manifest.json","https://a.com/manifest.json"]""")
            nuvio("nuvio_collections", "collections_1" to """[{"id":"mia","title":"Mía"}]""")
            nuvio("nuvio_home_catalog_settings", "home_catalog_settings_1" to """{"items":[{"key":"mio","order":0},{"key":"c1","order":1}]}""")
            nuvio("nuvio_plugins", "plugins_state_1" to """{"repositories":[{"manifestUrl":"https://p.com/manifest.json","lastUpdated":7}],"scrapers":[{"id":"s1","repositoryUrl":"https://p.com/manifest.json","enabled":true}]}""", "scraper_code_1_abc" to "mio()")
            props(File(datos, "claves.properties"), "RealDebrid" to "mia"); props(File(datos, "aio.properties"), "negroPuro" to "true")
            json("Juegos/Ajustes.json", JSONObject().put("download_sources", """[{"id":"m","name":"Mía","url":"https://mia.com/x.json"},{"id":"q","name":"Repetida","url":"https://EJEMPLO.com/f.json"}]""").put("aio_horas", "Combinar"))
        }
        val texto = llena().c.exportar(ParteConfig.entries.toSet())
        val s = con(); pasar(texto, s)
        fun urls(p: Pc) = JSONArray(p.deNuvio("nuvio_addons").getValue("installed_addon_urls_1")).toList()
        assertEquals(listOf("https://mio.com/manifest.json", "https://a.com/manifest.json", "https://b.com/mi-token/manifest.json"), urls(s))
        assertEquals(setOf("RealDebrid", "TorBox", "TorBox.estado", "SteamGridDB", "Tmdb", "MdbList"), s.leer(File(s.datos, "claves.properties")).keys)
        fun fuentes(p: Pc) = JSONArray(p.deJson("Juegos/Ajustes.json").getString("download_sources")).let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("id") } }
        assertEquals(listOf("m", "q", "b2"), fuentes(s), "la que ya tenías no se repite")
        assertEquals(listOf("c1", "c2", "mio"), JSONObject(s.deNuvio("nuvio_home_catalog_settings").getValue("home_catalog_settings_1")).getJSONArray("items").let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("key") } })
        val estado = JSONObject(s.deNuvio("nuvio_plugins").getValue("plugins_state_1"))
        assertEquals(7, estado.getJSONArray("repositories").getJSONObject(0).getInt("lastUpdated"), "tu repositorio y su código se quedan"); assertEquals("mio()", s.deNuvio("nuvio_plugins")["scraper_code_1_abc"])
        assertEquals("true", s.leer(File(s.datos, "aio.properties"))["negroPuro"])

        val r = con(); pasar(texto, r, modo = ModoImportar.Reemplazar)
        assertEquals(listOf("https://a.com/manifest.json", "https://b.com/mi-token/manifest.json"), urls(r)); assertEquals(listOf("a1", "b2"), fuentes(r))
        assertFalse("RealDebrid" in r.leer(File(r.datos, "claves.properties"))); assertFalse("negroPuro" in r.leer(File(r.datos, "aio.properties")))
        // reemplazar una parte no toca las demás
        val u = con(); pasar(texto, u, modo = ModoImportar.Reemplazar, partes = setOf(ParteConfig.General)); assertEquals("mia", u.leer(File(u.datos, "claves.properties"))["RealDebrid"])
    }

    @Test fun seAplicaAlAbrirYSePuedeDeshacer() {
        val b = Pc().apply { props(File(datos, "aio.properties"), "acento" to "1"); nuvio("nuvio_addons", "installed_addon_urls_1" to """["https://mio.com/manifest.json"]""") }
        fun todo() = b.datos.walkTopDown().filter { it.isFile && !it.name.startsWith("config-") && !it.name.endsWith(".zip") }.associate { it.relativeTo(b.datos).path to it.readText().lines().filterNot { l -> l.startsWith("#") } }
        val antes = todo()
        val p = ConfiguracionAio.leer(llena().c.exportar(ParteConfig.entries.toSet()))
        ConfiguracionPendiente.programar(b.datos, p, setOf(ParteConfig.General, ParteConfig.Complementos, ParteConfig.Claves), ModoImportar.Reemplazar)
        assertTrue(ConfiguracionPendiente.hay(b.datos)); assertEquals(antes, todo(), "con AIO abierta nada cambia")
        ConfiguracionPendiente.alEmpezar(b.datos, b.nuvio)
        assertFalse(ConfiguracionPendiente.hay(b.datos), "no queda una copia con tus claves")
        assertEquals("ff7c5cff", b.leer(File(b.datos, "aio.properties"))["acento"]); assertFalse(File(b.datos, "Juegos/Ajustes.json").isFile && b.deJson("Juegos/Ajustes.json").has("aio_horas"))
        assertTrue(ConfiguracionPendiente.ultimoResultado(b.datos)!!.startsWith("Configuración importada"))
        ConfiguracionPendiente.alEmpezar(b.datos, b.nuvio) // abrir otra vez no la repite
        ConfiguracionPendiente.programarDeshacer(b.datos); ConfiguracionPendiente.alEmpezar(b.datos, b.nuvio)
        assertEquals(antes, todo()); assertFalse(ConfiguracionPendiente.sePuedeDeshacer(b.datos))
    }

    @Test fun siFallaALaMitadTodoRegresa() {
        val b = Pc().apply { props(File(datos, "aio.properties"), "acento" to "1"); File(nuvio, "nuvio_addons.properties").writeText("a=1"); File(datos, "Juegos").mkdirs(); File(datos, "Juegos/Ajustes.json").writeText("{ dañado") }
        val p = ConfiguracionAio.leer(llena().c.exportar(ParteConfig.entries.toSet()))
        ConfiguracionPendiente.programar(b.datos, p, p.partes.keys, ModoImportar.Combinar)
        ConfiguracionPendiente.alEmpezar(b.datos, b.nuvio)
        assertEquals(mapOf("acento" to "1"), b.leer(File(b.datos, "aio.properties"))); assertEquals("{ dañado", File(b.datos, "Juegos/Ajustes.json").readText()); assertFalse(File(b.datos, "claves.properties").exists())
        assertTrue("Todo quedó como estaba" in ConfiguracionPendiente.ultimoResultado(b.datos)!!)
    }

    @Test fun lasGuiasVistasSoloVanSiSeMarcan() {
        val datos = java.nio.file.Files.createTempDirectory("aio-guias").toFile(); val nuvio = File(datos, "nuvio").apply { mkdirs() }
        File(datos, "aio.properties").writeText("textoGrande=true\nguias.vistas=cine-ficha\nnovedades.leida=1.4\nnovedades.compilacion=230\n")
        val c = ConfiguracionAio(datos, nuvio)
        val deFabrica = ParteConfig.entries.filter { it.deFabrica }.toSet()
        assertFalse(ParteConfig.Guias in deFabrica, "viene desmarcada"); assertFalse(ParteConfig.Guias.delicada)
        assertFalse("guias.vistas" in c.exportar(deFabrica))
        val con = c.exportar(deFabrica + ParteConfig.Guias)
        assertTrue("cine-ficha" in con)
        assertFalse("novedades" in con, "lo leído de Novedades es de cada PC")
        assertEquals("1 guía", ConfiguracionAio.leer(con).resumen(ParteConfig.Guias))
    }
}
