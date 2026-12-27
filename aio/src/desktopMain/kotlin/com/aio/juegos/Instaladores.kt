package com.aio.juegos

import com.aio.juegos.motor.WinEnv
import com.sun.jna.Native
import com.sun.jna.platform.win32.Shell32
import com.sun.jna.platform.win32.ShellAPI
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

/** Un instalador hallado en lo que se bajó. [donde]: su ruta dentro de la carpeta («Disc1\setup.exe»). */
data class Instalador(val ruta: Path, val donde: String, val puntos: Int)

/** Busca el instalador de un juego en su carpeta y en todo lo que tenga adentro. */
object Instaladores {
    private const val Profundidad = 7
    private const val MaximoDeArchivos = 60_000

    /** Carpetas con lo que instala el propio juego (Visual C++, DirectX…): ahí no está su instalador. */
    private val carpetasDeMas = Regex("""(?i)^(_?common_?redist|_?redist(ributables?)?|vc_?redist.*|directx.*|dotnet.*|physx|prereq.*|dependencies|__installer|support|_support)$""")
    private val ajenos = Regex("""(?i)^(unins|uninstall|desinstal|vc_?redist|vcredist|dxsetup|dxwebsetup|dotnet|ndp\d|oalinst|physx|directx|ue\dprereq|easyanticheat|eac|battleye|be_?service|crash|quicksfv|touchup|cleanup|xnafx|windowsdesktop|gfwl|social-?club|rockstar-games|epiconlineservices|openal|webview2|microsoftedge).*""")
    /** «setup», «install», «instalar»… como palabra suelta o al final («GameSetup»). */
    private val palabra = Regex("""(?i)(^|[^a-z])(setup|install(er)?|instala(r|dor)?)([^a-z]|$)|(setup|installer)$""")
    private val disco = Regex("""(?i)^(disc|disk|disco|cd|dvd)[\s_.-]*(\d+)$""")

    /** Todos los que parecen instalador, del más probable al menos. */
    fun buscar(carpeta: Path): List<Instalador> {
        if (!Files.isDirectory(carpeta)) return emptyList()
        val hallados = ArrayList<Instalador>()
        val deAutorun = HashSet<Path>()
        var vistos = 0
        runCatching {
            Files.walkFileTree(carpeta, emptySet(), Profundidad, object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(dir: Path, a: BasicFileAttributes) =
                    if (dir != carpeta && carpetasDeMas.matches(dir.fileName.toString())) FileVisitResult.SKIP_SUBTREE else FileVisitResult.CONTINUE

                override fun visitFile(f: Path, a: BasicFileAttributes): FileVisitResult {
                    if (++vistos > MaximoDeArchivos) return FileVisitResult.TERMINATE
                    val n = f.fileName.toString()
                    if (n.equals("autorun.inf", true)) abreAutorun(f)?.let { deAutorun.add(it) }
                    if (a.isRegularFile) puntuar(n)?.let { p -> hallados += Instalador(f, relativa(carpeta, f), p - castigo(carpeta, f)) }
                    return FileVisitResult.CONTINUE
                }

                // una carpeta sin permiso no detiene la búsqueda
                override fun visitFileFailed(f: Path, e: java.io.IOException) = FileVisitResult.CONTINUE
            })
        }
        val yaEstan = hallados.map { it.ruta }.toSet()
        deAutorun.filter { it !in yaEstan }.forEach { hallados += Instalador(it, relativa(carpeta, it), 45 - castigo(carpeta, it)) }
        return hallados.sortedWith(compareByDescending<Instalador> { it.puntos }.thenBy { it.donde.lowercase() })
    }

    /** Los que hay que ofrecer: uno solo si es claro cuál es; si hay varios parecidos, todos esos. */
    fun paraElegir(todos: List<Instalador>): List<Instalador> = todos.firstOrNull()?.let { mejor -> todos.filter { it.puntos >= mejor.puntos - 12 }.take(6) }.orEmpty()

    /** Qué tanto parece instalador por su nombre; null: no lo es. */
    internal fun puntuar(nombre: String): Int? {
        val n = nombre.lowercase()
        val sin = n.substringBeforeLast('.')
        if (ajenos.matches(sin)) return null
        return when (n.substringAfterLast('.', "")) {
            "exe" -> when {
                sin == "setup" -> 100
                sin == "install" || sin == "installer" || sin == "instalar" || sin == "instalador" -> 92
                Regex("""^(setup|install)""").containsMatchIn(sin) && palabra.containsMatchIn(sin) -> 84
                palabra.containsMatchIn(sin) -> 76
                sin == "autorun" || sin == "autoplay" -> 45
                else -> null
            }
            "msi" -> if (palabra.containsMatchIn(sin)) 80 else 60
            else -> null
        }
    }

    /** Lo más adentro vale menos, y del segundo disco en adelante mucho menos: se empieza por el primero. */
    private fun castigo(carpeta: Path, f: Path): Int {
        val partes = carpeta.relativize(f).toList().dropLast(1).map { it.toString() }
        val otroDisco = partes.any { p -> (disco.matchEntire(p)?.groupValues?.get(2)?.toIntOrNull() ?: 1) > 1 }
        return partes.size * 3 + if (otroDisco) 40 else 0
    }

    private fun relativa(carpeta: Path, f: Path) = carpeta.relativize(f).toString().replace('/', '\\')

    /** El programa que dice autorun.inf («open=setup.exe /x»), si existe y está dentro de su carpeta. */
    private fun abreAutorun(inf: Path): Path? = runCatching {
        val linea = Files.readAllLines(inf, Charsets.ISO_8859_1).firstOrNull { Regex("""(?i)^\s*(open|shellexecute)\s*=""").containsMatchIn(it) } ?: return null
        val valor = linea.substringAfter('=').trim()
        val nombre = (if (valor.startsWith('"')) valor.drop(1).substringBefore('"') else Regex("""(?i)^.*?\.(exe|msi)""").find(valor)?.value ?: valor).replace('\\', '/').trimStart('/', '.')
        val base = inf.parent.normalize()
        val f = base.resolve(nombre).normalize()
        f.takeIf { it.startsWith(base) && Files.isRegularFile(it) && it.fileName.toString().lowercase().let { n -> n.endsWith(".exe") || n.endsWith(".msi") } && !ajenos.matches(it.fileName.toString().substringBeforeLast('.')) }
    }.getOrNull()
}

/** Cómo salió abrir un instalador. */
sealed interface ResultadoAbrir {
    data object Abierto : ResultadoAbrir
    /** Se dijo que no en la pregunta de Windows. */
    data object Cancelado : ResultadoAbrir
    data class Fallo(val motivo: String) : ResultadoAbrir
}

/**
 * Abre un instalador como lo hace el Explorador (ShellExecuteEx). Casi todos piden permiso de administrador, y a esos un proceso
 * normal no los puede iniciar (Windows contesta el error 740 y no pasa nada): así Windows hace su pregunta y lo abre.
 */
internal object AbrirInstalador {
    fun abrir(f: Path): ResultadoAbrir {
        if (!Files.isRegularFile(f)) return ResultadoAbrir.Fallo("Ese archivo ya no está: ${f.fileName}")
        if (!WinEnv.isWindows) return ResultadoAbrir.Fallo("Los instaladores solo se abren en Windows")
        return runCatching {
            val i = ShellAPI.SHELLEXECUTEINFO().apply {
                fMask = SEE_MASK_NOASYNC
                lpVerb = "open"
                lpFile = f.toAbsolutePath().toString()
                // muchos buscan sus archivos (.bin) en la carpeta desde donde se abren
                lpDirectory = f.toAbsolutePath().parent.toString()
                nShow = SW_SHOWNORMAL
            }
            if (Shell32.INSTANCE.ShellExecuteEx(i)) ResultadoAbrir.Abierto else error(Native.getLastError())
        }.getOrElse { ResultadoAbrir.Fallo("No se pudo abrir ${f.fileName}: ${it.message}") }
    }

    internal fun error(codigo: Int): ResultadoAbrir = when (codigo) {
        1223 -> ResultadoAbrir.Cancelado
        2, 3 -> ResultadoAbrir.Fallo("Windows no encontró el instalador. Puede que tu antivirus lo haya quitado")
        5 -> ResultadoAbrir.Fallo("Windows no dejó abrir el instalador (sin permiso). Revisa tu antivirus")
        225, 226 -> ResultadoAbrir.Fallo("Microsoft Defender bloqueó el instalador porque lo considera peligroso")
        193, 216 -> ResultadoAbrir.Fallo("Ese instalador está dañado o no es para esta versión de Windows")
        1155 -> ResultadoAbrir.Fallo("Windows no tiene con qué abrir ese archivo")
        else -> ResultadoAbrir.Fallo("Windows no pudo abrir el instalador (error $codigo)")
    }

    private const val SEE_MASK_NOASYNC = 0x100
    private const val SW_SHOWNORMAL = 1
}

/** Lo que pasó al pedir «Instalar» en una descarga. */
sealed interface ResultadoInstalar {
    data class Abierto(val nombre: String) : ResultadoInstalar
    data object Cancelado : ResultadoInstalar
    /** Hay varios igual de probables: que elija el usuario. */
    data class Elegir(val opciones: List<Instalador>) : ResultadoInstalar
    /** No trae instalador; [juego]: el .exe del juego, si se reconoce (es portable). */
    data class SinInstalador(val juego: Path?) : ResultadoInstalar
    /** Quedaron comprimidos sin extraer. */
    data class SinExtraer(val archivo: String) : ResultadoInstalar
    data class Fallo(val motivo: String) : ResultadoInstalar
}
