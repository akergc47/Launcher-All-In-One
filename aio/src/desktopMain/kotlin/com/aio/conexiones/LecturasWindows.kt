package com.aio.conexiones

import org.json.JSONArray
import org.json.JSONObject

/*
 * De lo que contesta el ayudante de Windows (JSON) a los datos de AIO, y de los códigos de Windows a lo que se le dice al usuario. Son
 * funciones sin efectos: se prueban sin Windows. Nada depende del idioma de Windows: se usan sus funciones y no el texto de sus comandos.
 */
internal object LecturasWindows {
    private fun JSONArray?.objetos(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
    private fun JSONArray?.textos(): List<String> = if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).ifEmpty { null } }
    private fun JSONObject.texto(k: String) = if (isNull(k)) "" else optString(k).trim()
    private fun JSONObject.entero(k: String): Int? = if (isNull(k)) null else optInt(k, Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }

    // ───────────── Bluetooth

    private val Mac = Regex("(?:[0-9a-f]{2}:){5}[0-9a-f]{2}", RegexOption.IGNORE_CASE)

    /** La dirección: la que dice Windows o la del final de su id («Bluetooth#Bluetooth<la de la PC>-<la suya>»). */
    fun direccion(o: JSONObject): String = (Mac.find(o.texto("direccion")) ?: Mac.findAll(o.texto("id")).lastOrNull())?.value?.uppercase().orEmpty()

    private val DeControl = Regex("controller|gamepad|joy-?con|dualsense|dualshock|xbox|8bitdo|control inal", RegexOption.IGNORE_CASE)
    private val DeAudio = Regex("buds|airpods|headphone|headset|earphone|audífono|audifono|speaker|bocina|soundbar|soundcore|jbl|wh-|wf-", RegexOption.IGNORE_CASE)

    /** Qué es, por su nombre, su clase (Bluetooth clásico) o su apariencia (el de bajo consumo). */
    fun tipo(nombre: String, clase: Int?, apariencia: Int?): TipoBluetooth = when {
        DeControl.containsMatchIn(nombre) -> TipoBluetooth.Control
        clase == 4 || DeAudio.containsMatchIn(nombre) -> TipoBluetooth.Audio
        clase == 2 || apariencia == 1 -> TipoBluetooth.Telefono
        clase == 1 || apariencia == 2 -> TipoBluetooth.Computadora
        clase == 5 || apariencia == 15 -> TipoBluetooth.Teclado
        clase == 7 || apariencia == 3 -> TipoBluetooth.Reloj
        else -> TipoBluetooth.Otro
    }

    /** Los dispositivos, uno por cada uno: Windows da dos veces al que habla los dos Bluetooth. Los conectados primero. */
    fun dispositivos(a: JSONArray?): List<DispositivoBluetooth> = a.objetos().filter { it.texto("id").isNotEmpty() }
        .map { o ->
            val nombre = o.texto("nombre")
            DispositivoBluetooth(
                listOf(o.texto("id")), nombre, direccion(o), o.texto("contenedor"), tipo(nombre, o.entero("clase"), o.entero("apariencia")),
                o.optBoolean("conectado"), o.entero("bateria")?.takeIf { it in 0..100 },
            )
        }
        .groupBy { it.clave }.values
        .map { l ->
            val mejor = l.firstOrNull { it.nombre.isNotEmpty() } ?: l.first()
            mejor.copy(
                ids = l.flatMap { it.ids }.distinct(), nombre = mejor.nombre.ifEmpty { "Dispositivo sin nombre" }, contenedor = l.firstOrNull { it.contenedor.isNotEmpty() }?.contenedor.orEmpty(),
                tipo = l.firstOrNull { it.tipo != TipoBluetooth.Otro }?.tipo ?: TipoBluetooth.Otro, conectado = l.any { it.conectado }, bateria = l.firstNotNullOfOrNull { it.bateria },
            )
        }
        .sortedWith(compareByDescending<DispositivoBluetooth> { it.conectado }.thenBy { it.nombre.lowercase() })

    fun bluetooth(o: JSONObject) = EstadoBluetooth(o.optBoolean("encendido"), dispositivos(o.optJSONArray("dispositivos")))
    fun busqueda(o: JSONObject) = BusquedaBluetooth(o.optBoolean("sigue"), dispositivos(o.optJSONArray("dispositivos")))

    fun pregunta(o: JSONObject): PreguntaPareja? = when (o.texto("pregunta")) {
        "escribir" -> PreguntaPareja(PreguntaPareja.Que.Escribir, o.texto("pin"))
        "confirmar" -> PreguntaPareja(PreguntaPareja.Que.Confirmar, o.texto("pin"))
        "pedir" -> PreguntaPareja(PreguntaPareja.Que.Pedir)
        else -> null
    }

    /** Por qué no se emparejó (DevicePairingResultStatus de Windows). */
    fun motivoPareja(estado: String): String = when (estado) {
        "NotReadyToPair", "NotPaired" -> "No está listo para emparejarse. Ponlo en modo de emparejamiento y busca otra vez."
        "ConnectionRejected", "RejectedByHandler", "PairingCanceled" -> "Se canceló el emparejamiento."
        "TooManyConnections" -> "El dispositivo ya está conectado a demasiados equipos."
        "AuthenticationTimeout" -> "El dispositivo tardó demasiado en contestar."
        "AuthenticationFailure", "AuthenticationNotAllowed", "InvalidCeremonyData" -> "El PIN no coincidió."
        "NoSupportedProfiles" -> "Windows no sabe usar este dispositivo."
        "AccessDenied" -> "Windows no dio permiso para emparejarlo."
        "OperationAlreadyInProgress" -> "Windows ya lo está emparejando."
        "RemoteDeviceHasAssociation" -> "El dispositivo ya está emparejado con este equipo. Olvídalo en él e intenta otra vez."
        "HardwareFailure" -> "El Bluetooth del equipo falló. Apágalo y enciéndelo."
        else -> "No se pudo emparejar. Acércalo y revisa que esté en modo de emparejamiento."
    }

    // ───────────── Wi-Fi

    /** DOT11_AUTH_ALGORITHM y DOT11_CIPHER_ALGORITHM de Windows. */
    fun seguridad(autenticacion: Int, cifrado: Int): SeguridadWifi = when (autenticacion) {
        1 -> if (cifrado == 0) SeguridadWifi.Abierta else SeguridadWifi.Otra // abierta con WEP
        4 -> if (cifrado == 2) SeguridadWifi.WpaTkip else SeguridadWifi.Wpa
        7 -> if (cifrado == 2) SeguridadWifi.Wpa2Tkip else SeguridadWifi.Wpa2
        9 -> SeguridadWifi.Wpa3
        10 -> SeguridadWifi.Mejorada
        3, 6, 8, 11 -> SeguridadWifi.Empresa
        else -> SeguridadWifi.Otra
    }

    fun wifi(o: JSONObject): EstadoWifi {
        if (!o.optBoolean("encendido")) return EstadoWifi(false)
        val ahora = o.optJSONObject("actual")
        val hexActual = ahora?.texto("hex").orEmpty()
        // Windows repite una red por cada perfil o forma de entrar; las que no dicen su nombre no se pueden elegir
        val redes = o.optJSONArray("redes").objetos().filter { it.texto("hex").trim('0').isNotEmpty() }
            .groupBy { it.texto("hex") }
            .map { (hex, l) ->
                val conPerfil = l.firstOrNull { it.optBoolean("guardada") && it.optString("perfil").isNotEmpty() }
                val mejor = conPerfil ?: l.maxBy { it.optInt("senal") }
                RedWifi(
                    mejor.optString("ssid"), hex, l.maxOf { it.optInt("senal") }.coerceIn(0, 100), seguridad(mejor.optInt("autenticacion"), mejor.optInt("cifrado")),
                    conPerfil?.optString("perfil"), l.any { it.optBoolean("conectada") } || hex == hexActual,
                )
            }
            .sortedWith(compareByDescending<RedWifi> { it.conectada }.thenByDescending { it.senal }.thenBy { it.ssid.lowercase() })
        val actual = redes.firstOrNull { it.conectada }
            ?: ahora?.takeIf { hexActual.isNotEmpty() }?.let { RedWifi(it.optString("ssid"), hexActual, it.optInt("senal").coerceIn(0, 100), SeguridadWifi.Otra, it.optString("perfil").ifEmpty { null }, true) }
        val cerca = redes.mapNotNull { it.perfil }.toSet() + listOfNotNull(actual?.perfil)
        return EstadoWifi(
            true, actual, redes, o.optJSONArray("perfiles").textos().filter { it !in cerca }.distinct(),
            sinUbicacion = o.has("ubicacion") && !o.optBoolean("ubicacion"), mbps = (ahora?.optInt("bajada") ?: 0) / 1000,
        )
    }

    /** Lo que le falta a una contraseña para poder probarla (null: nada). WPA pide de 8 a 63 letras, o 64 cifras hexadecimales. */
    fun problemaDeClave(c: String): String? = when {
        c.length < 8 -> "La contraseña tiene al menos 8 caracteres."
        c.length == 64 && c.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' } -> null
        c.length > 63 -> "La contraseña tiene a lo más 63 caracteres."
        c.any { it.code !in 32..126 } -> "Una contraseña de Wi-Fi no lleva acentos ni ñ."
        else -> null
    }

    // ───────────── Monitores

    private val Modo = Regex("(\\d+)x(\\d+)@(\\d+)")

    /** De la más grande a la más chica y, en cada una, de la más rápida a la más lenta. */
    fun modos(l: List<String>): List<ModoMonitor> = l.mapNotNull { Modo.matchEntire(it)?.destructured?.let { (w, h, hz) -> ModoMonitor(w.toInt(), h.toInt(), hz.toInt()) } }
        .filter { it.hz > 1 && minOf(it.ancho, it.alto) >= 600 }.distinct()
        .sortedWith(compareByDescending<ModoMonitor> { it.ancho.toLong() * it.alto }.thenByDescending { it.ancho }.thenByDescending { it.hz })

    fun pantallas(o: JSONObject): EstadoPantallas {
        val l = o.optJSONArray("monitores").objetos().mapIndexed { i, m ->
            val integrada = m.optBoolean("integrada")
            val modo = ModoMonitor(m.optInt("ancho"), m.optInt("alto"), m.optInt("hz"))
            MonitorPc(
                m.texto("id"), m.texto("nombre").ifEmpty { if (integrada) "Pantalla de este equipo" else "Monitor ${i + 1}" }, m.optBoolean("principal"), modo,
                (modos(m.optJSONArray("modos").textos()) + modo).distinct(), integrada,
            )
        }
        return EstadoPantallas(Proyeccion.entries.firstOrNull { it.numero == o.optInt("proyeccion") }, l)
    }

    // ───────────── Sonido, brillo y sistema

    private fun aparatos(a: JSONArray?) = a.objetos().map { AparatoSonido(it.texto("id"), it.texto("nombre").ifEmpty { "Sin nombre" }, it.optBoolean("actual")) }

    fun sonido(o: JSONObject) = EstadoSonido(
        o.entero("volumen")?.coerceIn(0, 100), o.optBoolean("silencio"), aparatos(o.optJSONArray("salidas")), aparatos(o.optJSONArray("entradas")),
        o.optJSONArray("apps").objetos().map { SonidoApp(it.optString("nombre"), it.optInt("volumen").coerceIn(0, 100), it.optBoolean("silencio"), it.optBoolean("sonando")) }
            .sortedWith(compareByDescending<SonidoApp> { it.sonando }.thenBy { it.nombre.isEmpty() }.thenBy { it.nombre.lowercase() }),
    )

    fun brillo(o: JSONObject): List<BrilloPantalla> = o.optJSONArray("pantallas").objetos().map { b ->
        val id = b.texto("id")
        BrilloPantalla(id, if (id.startsWith("wmi:")) "Pantalla de este equipo" else b.texto("nombre").takeUnless { it.isEmpty() || it.startsWith("Generic", true) || it.contains("PnP") } ?: "Monitor externo", b.optInt("nivel").coerceIn(0, 100))
    }

    /** Las radios encendidas («WiFi», «Bluetooth»…). */
    fun radiosEncendidas(o: JSONObject): List<String> = o.optJSONArray("radios").objetos().filter { it.texto("estado") == "On" }.map { it.texto("clase") }

    fun sistema(o: JSONObject, bateria: Int?, cargando: Boolean) = SistemaPc(
        avion = o.optJSONArray("radios").objetos().takeIf { it.isNotEmpty() }?.none { it.texto("estado") == "On" },
        energia = ModoEnergia.entries.getOrNull(o.optInt("energia", -1)), bateria = bateria, cargando = cargando,
        redes = o.optJSONArray("red").objetos().map { ConexionRed(it.texto("tipo") == "ethernet", it.texto("tipo") == "wifi", it.texto("nombre"), it.optInt("mbps").coerceAtLeast(0), it.texto("ip")) },
    )

    // ───────────── Lo que falló

    fun motivo(codigo: String): String = when (codigo) {
        "sin_ayudante" -> "Windows no dejó abrir PowerShell, que AIO usa para esto."
        "tarda" -> "Windows tardó demasiado en contestar."
        "sin_bluetooth" -> "Este equipo no tiene Bluetooth, o está desactivado en Windows."
        "sin_wifi" -> "Este equipo no tiene Wi-Fi, o está desactivado en Windows."
        "servicio_wifi" -> "El servicio de Wi-Fi de Windows está detenido."
        "sin_radio" -> "Este equipo no tiene esa conexión."
        "radio_apagado" -> "Está apagado desde Windows o con el interruptor del equipo."
        "permiso" -> "Windows no dio permiso para hacerlo."
        "no_esta" -> "Ya no está disponible."
        "no_se_suelta" -> "Este dispositivo no se deja desconectar desde aquí. Apágalo para soltarlo."
        "perfil" -> "Windows no aceptó los datos de la red. Revisa la contraseña."
        "seguridad" -> "Esta red usa una seguridad que AIO no sabe configurar. Conéctala una vez desde Windows."
        "modo" -> "El monitor no admite ese modo."
        "reiniciar" -> "Ese modo necesita reiniciar Windows."
        "un_monitor" -> "No se pudo cambiar. Revisa que haya otra pantalla conectada."
        "sin_sonido" -> "No hay ninguna salida de sonido."
        "app_cerrada" -> "Esa aplicación ya no está sonando."
        "brillo" -> "Esta pantalla no deja cambiar su brillo desde Windows."
        else -> "Windows no pudo hacerlo."
    }
}
