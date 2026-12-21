package com.aio.juegos

import com.aio.juegos.motor.DetectorLossless
import com.aio.reproduccion.LosslessScaling
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lossless Scaling se encuentra donde esté (cualquier biblioteca de Steam, suelto o con una ruta puesta a mano), con carpetas de mentira. */
class LosslessDeteccionTest {
    private fun carpeta(): Path = Files.createTempDirectory("aio-ls")

    private fun exe(carpeta: Path): Path {
        Files.createDirectories(carpeta)
        return Files.writeString(carpeta.resolve("LosslessScaling.exe"), "MZ")
    }

    /** Una carpeta de Steam con su libraryfolders.vdf que apunta a [otras] bibliotecas. */
    private fun steam(raiz: Path, otras: List<Path> = emptyList()): Path {
        Files.createDirectories(raiz.resolve("steamapps"))
        val bloques = (listOf(raiz) + otras).withIndex().joinToString("\n") { (i, b) ->
            "\t\"$i\"\n\t{\n\t\t\"path\"\t\t\"${b.toString().replace("\\", "\\\\")}\"\n\t}"
        }
        Files.writeString(raiz.resolve("steamapps/libraryfolders.vdf"), "\"libraryfolders\"\n{\n$bloques\n}\n")
        otras.forEach { Files.createDirectories(it.resolve("steamapps")) }
        return raiz
    }

    private fun detector(
        steam: List<Path> = emptyList(), programas: List<Path> = emptyList(), local: Path? = null, registro: List<String> = emptyList(),
    ) = DetectorLossless({ steam }, { programas }, { local }, { registro })

    @Test fun laBibliotecaDeSteamDeLaCarpetaDeSteam() {
        val raiz = steam(carpeta().resolve("Steam"))
        val e = exe(raiz.resolve("steamapps/common/Lossless Scaling"))
        val r = detector(steam = listOf(raiz)).buscar(null)
        assertEquals(e, r.exe, "con la instalación normal de Steam")
    }

    @Test fun otraBibliotecaDeSteamEnOtroDisco() {
        // la ruta que se armaba antes repetía «steamapps» y nunca encontraba nada fuera de la primera biblioteca
        val otra = carpeta().resolve("SteamLibrary")
        val raiz = steam(carpeta().resolve("Steam"), otras = listOf(otra))
        val d = detector(steam = listOf(raiz))
        assertNull(d.buscar(null).exe)
        val e = exe(otra.resolve("steamapps/common/Lossless Scaling"))
        assertEquals(e, d.buscar(null).exe, "una biblioteca de libraryfolders.vdf")
    }

    @Test fun elManifiestoDiceEnQueCarpetaEstaInstalado() {
        val raiz = steam(carpeta().resolve("Steam"))
        Files.writeString(
            raiz.resolve("steamapps/appmanifest_993090.acf"),
            "\"AppState\"\n{\n\t\"appid\"\t\t\"993090\"\n\t\"name\"\t\t\"Lossless Scaling\"\n\t\"installdir\"\t\t\"LosslessScaling_Otro\"\n}\n",
        )
        val e = exe(raiz.resolve("steamapps/common/LosslessScaling_Otro"))
        assertEquals(e, detector(steam = listOf(raiz)).buscar(null).exe)
    }

    @Test fun elInstaladorSueltoEnArchivosDePrograma() {
        val pf = carpeta()
        val e = exe(pf.resolve("Lossless Scaling"))
        assertEquals(e, detector(programas = listOf(pf)).buscar(null).exe, "sin Steam")
        val local = carpeta()
        val e2 = exe(local.resolve("Programs/Lossless Scaling"))
        assertEquals(e2, detector(local = local).buscar(null).exe, "en %LOCALAPPDATA%\\Programs")
    }

    @Test fun laUbicacionDelRegistro() {
        val donde = carpeta().resolve("Juegos viejos/LS")
        val e = exe(donde)
        assertEquals(e, detector(registro = listOf("\"$donde\"")).buscar(null).exe)
    }

    @Test fun laRutaALaManoGanaYAceptaArchivoOCarpeta() {
        val raiz = steam(carpeta().resolve("Steam"))
        exe(raiz.resolve("steamapps/common/Lossless Scaling"))
        val mio = carpeta().resolve("Mi LS")
        val e = exe(mio)
        val d = detector(steam = listOf(raiz))
        assertEquals(e, d.buscar(mio.toString()).exe, "la carpeta")
        assertEquals(e, d.buscar(e.toString()).exe, "el archivo")
        assertEquals(e, d.buscar("  \"$e\"  ").exe, "con comillas y espacios")
        // un archivo con otro nombre también se acepta: si existe, se abre
        val otro = Files.writeString(mio.resolve("LS-portable.exe"), "MZ")
        assertEquals(otro, d.buscar(otro.toString()).exe)
    }

    @Test fun unaRutaQueNoExisteSigueConLaDeteccionAutomatica() {
        val raiz = steam(carpeta().resolve("Steam"))
        val e = exe(raiz.resolve("steamapps/common/Lossless Scaling"))
        val r = detector(steam = listOf(raiz)).buscar("Z:\\no\\existe\\LosslessScaling.exe")
        assertEquals(e, r.exe)
        assertTrue(r.probadas.first().toString().contains("existe"), "la que puso el usuario se probó primero")
    }

    @Test fun siNoEstaElAvisoDiceExactamenteDondeSeBusco() {
        val raiz = steam(carpeta().resolve("Steam"), otras = listOf(carpeta().resolve("Biblio2")))
        val pf = carpeta()
        val mia = carpeta().resolve("manual")
        val r = detector(steam = listOf(raiz), programas = listOf(pf), registro = listOf(mia.resolve("reg").toString())).buscar(mia.toString())
        assertNull(r.exe)
        val mensaje = r.mensajeNoEncontrado()
        assertTrue(mensaje.startsWith("No encontré LosslessScaling.exe."), mensaje)
        assertTrue(mensaje.contains(mia.resolve("LosslessScaling.exe").toString()), "la ruta que puso el usuario")
        assertTrue(mensaje.contains(raiz.resolve("steamapps/common/Lossless Scaling/LosslessScaling.exe").toString()), "la biblioteca de Steam")
        assertTrue(mensaje.contains(pf.resolve("Lossless Scaling/LosslessScaling.exe").toString()), "Archivos de programa")
        assertTrue(mensaje.contains("Ruta de Lossless Scaling"), "dice dónde indicarla")
        assertTrue(!mensaje.contains("comprado") && !mensaje.contains("solo lo activa si ya lo tienes"), "no se pregunta si se compró")
        assertTrue(r.probadas.size == r.probadas.toSet().size, "sin repetir rutas")
    }

    @Test fun siElEjecutableExisteSeAbreSinPreguntarSiSeCompro() = runBlocking {
        val raiz = steam(carpeta().resolve("Steam"))
        val e = exe(raiz.resolve("steamapps/common/Lossless Scaling"))
        val r = detector(steam = listOf(raiz)).buscar(null)
        var abiertoCon: Path? = null
        var corriendo = false
        val error = LosslessScaling.asegurarAbierto(r, { corriendo }, { exe -> abiertoCon = exe; corriendo = true; true }, esperaMs = 1, pausaFinalMs = 1)
        assertNull(error)
        assertEquals(e, abiertoCon)
        // ya abierto: no se abre otro
        abiertoCon = null
        assertNull(LosslessScaling.asegurarAbierto(r, { true }, { abiertoCon = it; true }, esperaMs = 1, pausaFinalMs = 1))
        assertNull(abiertoCon)
        // no está: el aviso trae las rutas probadas
        val vacio = detector().buscar(null)
        val sin = LosslessScaling.asegurarAbierto(vacio, { false }, { true }, esperaMs = 1, pausaFinalMs = 1)
        assertNotNull(sin)
        assertTrue(sin.startsWith("No encontré LosslessScaling.exe."))
    }
}
