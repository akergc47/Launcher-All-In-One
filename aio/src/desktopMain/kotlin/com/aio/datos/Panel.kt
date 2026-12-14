package com.aio.datos

import androidx.compose.ui.graphics.Color

/** Un amigo en línea: su letra, color y qué hace (verde si está jugando). */
data class AmigoEnLinea(val nombre: String, val estado: String, val color: Color, val jugando: Boolean)

/** Lo que muestran los widgets del Inicio Panel. */
data class DatosPanel(
    val continuar: ContinuarJugando,
    val avataresJugando: List<Pair<String, Color>>,
    val sonando: UltimaCancion,
    /** null: nada descargando. */
    val descarga: DescargaActiva?,
    val amigos: List<AmigoEnLinea>,
    /** Alto de cada barra (px de la ilustración) de lunes a domingo y cuál va resaltada. */
    val semana: List<Int>,
    val diaResaltado: Int,
    val resumenSemana: String,
    val tvPartido: String,
    val tvCanal: String,
    val nuevoEnFuentes: List<Color>,
    val fijados: List<JuegoReciente>,
    val seguirViendo: SeguirViendo,
    val control: String,
    val estadoControl: String,
    /** Lo que dice «Amigos en línea» cuando no hay ninguno. */
    val sinAmigos: String = "Nadie en línea ahora",
    /** Portadas e ids (en Descubrir) de «Nuevo en tus fuentes», en el orden de [nuevoEnFuentes]. */
    val portadasNuevas: List<String?> = emptyList(),
    val idsNuevos: List<String> = emptyList(),
)

object MuestraPanel {
    val panel = DatosPanel(
        continuar = ContinuarJugando(JuegoReciente("HELLDIVERS 2", "315 h", Color(0xFF2E4A7A), Tienda.Steam), "ayer", 2),
        avataresJugando = listOf("A" to Color(0xFFE5484D), "B" to Color(0xFF2F7BFF)),
        sonando = UltimaCancion("Luces de neón", "Los Satélites", "1:42 de 3:58", Color(0xFF2E4A7A), progreso = 0.43f),
        descarga = DescargaActiva("Bodycam", 62, "48 MB/s", falta = "faltan 3 min", siguiente = "Hades II – parche"),
        amigos = listOf(
            AmigoEnLinea("Carlos", "HELLDIVERS 2", Color(0xFFE5484D), true),
            AmigoEnLinea("Mafer", "Fortnite", Color(0xFF2F7BFF), true),
            AmigoEnLinea("Dani", "En línea", Color(0xFF3FCF8E), false),
        ),
        semana = listOf(24, 43, 14, 57, 36, 74, 31),
        diaResaltado = 5,
        resumenSemana = "14.2 h esta semana · +3 h",
        tvPartido = "Águilas vs Halcones",
        tvCanal = "Red Deportiva 2",
        nuevoEnFuentes = listOf(Color(0xFF7A5A2E), Color(0xFF4A4F5C), Color(0xFF2E5F7A), Color(0xFF6B2E5A)),
        fijados = listOf(
            JuegoReciente("Bodycam", "", Color(0xFF3D2E7A), Tienda.Steam),
            JuegoReciente("Forza Horizon 5", "", Color(0xFF2E6B5A), Tienda.Xbox),
            JuegoReciente("Hades II", "", Color(0xFF7A5A2E), Tienda.Steam),
            JuegoReciente("The Witcher 3", "", Color(0xFF4A4F5C), Tienda.Gog),
            JuegoReciente("Fortnite", "", Color(0xFF2E5F7A), Tienda.Epic),
            JuegoReciente("Diablo IV", "", Color(0xFF6B2E5A), Tienda.BattleNet),
        ),
        seguirViendo = SeguirViendo("The Last of Us", "T1 E3", "faltan 24 min", 0.6f, Color(0xFF2E4A3A)),
        control = "DualSense",
        estadoControl = "70 % · USB-C",
    )
}
