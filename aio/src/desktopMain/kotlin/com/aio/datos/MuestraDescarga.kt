package com.aio.datos

import androidx.compose.ui.graphics.Color
import com.aio.juegos.DatosDescarga
import com.aio.juegos.DescargaEnCurso
import com.aio.juegos.EnColaResumen
import com.aio.juegos.EstadoFuente
import com.aio.juegos.OpcionDescarga

/** Página de descarga de ejemplo de la ilustración (capturas de revisión). */
object MuestraDescarga {
    val datos = DatosDescarga(
        id = "clair-obscur-expedition-33",
        nombre = "Clair Obscur: Expedition 33",
        etiqueta = "NUEVO EN TUS FUENTES",
        datos = listOf("RPG por turnos", "Steam 95 %", "Lanzamiento 2025"),
        descripcion = "Un RPG por turnos con combate estratégico y una historia de expedición. Texto de ejemplo.",
        carpeta = "Carpeta: D:\\Juegos\\Clair Obscur",
        degradadoPortada = listOf(0f to Color(0xFF2E4A7A), 0.55f to Color(0xFF7A5A2E), 1f to Color(0xFF2E4A7A)),
        degradadoFondo = listOf(0f to Color(0xFF2E4A7A), 0.55f to Color(0xFF3D2E7A), 1f to Color(0xFF0B0D12)),
        opciones = listOf(
            OpcionDescarga("fitgirl", "FitGirl", "Versión completa · v1.0.4", "46 GB · Español, Inglés · Confiable · Actualizado hace 2 días", EstadoFuente.Favorita, 46.0, espanol = true, confianza = 5),
            OpcionDescarga("dodi", "DODI", "Versión completa · v1.0.4", "46 GB · Español · Confiable · Preinstalada en tu PC: no", EstadoFuente.Disponible, 46.0, espanol = true, confianza = 4),
            OpcionDescarga("mi-fuente-3", "Mi fuente 3", "Versión compacta · v1.0.2", "28 GB · Inglés · Sin verificar · Revisa antes de instalar", EstadoFuente.SinVerificar, 28.0, confianza = 3),
            OpcionDescarga("mi-fuente-4", "Mi fuente 4", "Versión completa · v0.9.8", "52 GB · Español · Sin verificar", EstadoFuente.SinVerificar, 52.0, espanol = true, confianza = 2),
            OpcionDescarga("mi-fuente-5", "Mi fuente 5", "Edición GOTY · v1.0.5", "61 GB · Español, Francés · Confiable", EstadoFuente.Disponible, 61.0, espanol = true, confianza = 1),
        ),
        descargando = DescargaEnCurso("Clair Obscur: Expedition 33 · FitGirl", 0.38f, "38 % · 12.4 MB/s · 28 min"),
        cola = listOf(EnColaResumen("Hades II · DODI", "46 GB"), EnColaResumen("Bodycam · FitGirl", "12 GB")),
    )
}

/** La pestaña Descargas de la ilustración (capturas de revisión). */
object MuestraDescargas {
    val resultados = listOf(
        com.aio.juegos.ResultadoBusqueda("1", "Bodycam (v1.4, preinstalado)", listOf("Mi fuente 1", "18.2 GB", "hace 3 días"), listOf("Preinstalado", "Español")),
        com.aio.juegos.ResultadoBusqueda("2", "Bodycam – actualización 1.4", listOf("Mi fuente 2", "2.1 GB", "hace 3 días"), listOf("Actualización")),
        com.aio.juegos.ResultadoBusqueda("3", "Bodycam (v1.2)", listOf("Mi fuente 1", "17.9 GB", "hace 1 mes"), listOf("Portable")),
    )
    val enCurso = listOf(
        com.aio.juegos.FilaDescarga("a", "Bodycam", "62%", 0.62f, "11.3 de 18.2 GB · faltan 3 min · se descomprime y se agrega a tu biblioteca", com.aio.juegos.EstadoFila.Descargando),
        com.aio.juegos.FilaDescarga("b", "Hades II – parche", "100%", 1f, "Listo · instalado en Juegos\\Hades II", com.aio.juegos.EstadoFila.Lista),
    )
    val fuentes = listOf(
        com.aio.juegos.FilaFuente("f1", "Mi fuente 1", "https://ejemplo.com/fuente-1.json", "8 420 juegos · hace 2 h", confianza = 0),
        com.aio.juegos.FilaFuente("f2", "Mi fuente 2", "D:\\AIO\\Juegos\\fuentes\\mi-lista.json", "3 615 juegos · hace 2 h", confianza = 0),
        com.aio.juegos.FilaFuente("f3", "Fuente de prueba", "https://ejemplo.org/lista.json", "No se pudo leer", error = true),
    )
}
