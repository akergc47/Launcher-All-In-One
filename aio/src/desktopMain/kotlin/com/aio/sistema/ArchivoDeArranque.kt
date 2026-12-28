package com.aio.sistema

import java.io.File
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.nio.file.attribute.AclEntry
import java.nio.file.attribute.AclEntryPermission
import java.nio.file.attribute.AclEntryType
import java.nio.file.attribute.AclFileAttributeView

/**
 * El archivo con el que Java abre AIO en la mitad de tiempo: sus clases ya preparadas (CDS, unos 80 MB). Lo escribe la propia Java al
 * cerrar AIO (-XX:+AutoCreateSharedArchive) en la dirección que dice AIO.cfg (-XX:SharedArchiveFile, ver composeApp/build.gradle.kts):
 *
 * - En C:\ProgramData\AIO (o la raíz del disco de la portable), no junto al programa: en Archivos de programa AIO no tiene permiso y
 *   nunca se creaba. AIO.cfg no admite variables como %LOCALAPPDATA%, así que tiene que ser una dirección igual para todos.
 * - Con el número de compilación en el nombre: Java no rehace un archivo cuyos .jar cambiaron de nombre, y con cada versión cambian. Con
 *   otro nombre no lo encuentra y lo crea; el de la versión anterior se borra aquí.
 *
 * Si algo de esto falla, AIO abre como siempre, solo que más despacio.
 */
internal object ArchivoDeArranque {
    enum class Uso(val texto: String) { Usado("Sí"), NoUsado("No"), NoHay("No: se crea al cerrar AIO"), SinSaber("No se sabe") }

    private val opcion = "-XX:SharedArchiveFile="

    /** Dónde va (null: esta AIO no lo usa, por ejemplo desde el código). */
    val archivo: File? by lazy {
        runCatching { ManagementFactory.getRuntimeMXBean().inputArguments }.getOrDefault(emptyList())
            .lastOrNull { it.startsWith(opcion) }?.removePrefix(opcion)?.let { File(it).toPath().toAbsolutePath().normalize().toFile() }
    }

    /** ¿Java abrió con él? Lo dice cuántas de las clases cargadas salieron de un archivo compartido (sin él, solo las de Java, unas pocas). */
    fun uso(): Uso {
        val f = archivo ?: return Uso.SinSaber
        if (!f.isFile) return Uso.NoHay
        val (compartidas, todas) = runCatching { contadores() }.getOrNull() ?: return Uso.SinSaber
        return if (compartidas * 2 > todas) Uso.Usado else Uso.NoUsado
    }

    /** Las clases que salieron de un archivo compartido y todas: de los contadores que Java publica de sí misma (los que lee jstat). */
    private fun contadores(): Pair<Long, Long> {
        val f = File(System.getProperty("java.io.tmpdir"), "hsperfdata_${System.getProperty("user.name")}/${ProcessHandle.current().pid()}")
        val b = java.nio.ByteBuffer.wrap(f.readBytes())
        b.order(if (b.get(4).toInt() == 1) java.nio.ByteOrder.LITTLE_ENDIAN else java.nio.ByteOrder.BIG_ENDIAN)
        val valores = HashMap<String, Long>()
        var en = b.getInt(24)
        repeat(b.getInt(28)) {
            // cada contador: su largo, dónde va el nombre, cuántos valores, el tipo («J»: un número largo) y dónde va el valor
            val nombre = en + b.getInt(en + 4)
            if (b.get(en + 12).toInt().toChar() == 'J' && b.getInt(en + 8) == 0) {
                var fin = nombre
                while (b.get(fin).toInt() != 0) fin++
                valores[String(b.array(), nombre, fin - nombre, Charsets.US_ASCII)] = b.getLong(en + b.getInt(en + 16))
            }
            en += b.getInt(en)
        }
        val compartidas = valores.getValue("java.cls.sharedLoadedClasses")
        return compartidas to compartidas + valores.getValue("java.cls.loadedClasses")
    }

    /**
     * Deja todo listo para que Java lo escriba al cerrar: su carpeta, sin los de otras versiones y sin el de esta si no sirvió (Java no
     * lo rehace sola: sin él, la próxima vez que cierres lo crea). Lee el disco: fuera de la interfaz.
     */
    fun preparar(uso: Uso = uso(), f: File? = archivo) {
        f ?: return
        runCatching {
            val carpeta = f.parentFile
            val nueva = !carpeta.isDirectory
            if (!carpeta.isDirectory && !carpeta.mkdirs()) return
            if (nueva) soloTuya(carpeta)
            carpeta.listFiles { x -> x.name != f.name && x.name.matches(Regex("""arranque-\d+\.jsa""")) }?.forEach { it.delete() }
            if (uso == Uso.NoUsado) f.delete()
        }
        // el que las versiones anteriores dejaban junto a la app (en la portable; en la instalada nunca se pudo crear)
        runCatching { File(File(ArchivoDeArranque::class.java.protectionDomain.codeSource.location.toURI()).parentFile, "app.jsa").takeIf { it.isFile && it != f }?.delete() }
    }

    /** En ProgramData cualquier usuario de la PC podría dejar archivos: aquí solo puede escribir quien usa AIO (y los administradores). */
    private fun soloTuya(carpeta: File) {
        val vista = Files.getFileAttributeView(carpeta.toPath(), AclFileAttributeView::class.java) ?: return
        val escribir = setOf(
            AclEntryPermission.WRITE_DATA, AclEntryPermission.APPEND_DATA, AclEntryPermission.WRITE_NAMED_ATTRS, AclEntryPermission.WRITE_ATTRIBUTES,
            AclEntryPermission.DELETE, AclEntryPermission.DELETE_CHILD, AclEntryPermission.WRITE_ACL, AclEntryPermission.WRITE_OWNER,
        )
        val todo = AclEntryPermission.entries.toSet()
        val yo = vista.owner
        val otros = vista.acl.filter { it.type() == AclEntryType.ALLOW && it.principal() != yo }
            // los que ya tienen el control completo (el sistema y los administradores) siguen igual; los demás, solo leer
            .map { e -> if (e.permissions().containsAll(todo - AclEntryPermission.SYNCHRONIZE)) e else AclEntry.newBuilder(e).setPermissions(e.permissions() - escribir).build() }
            .filter { it.permissions().isNotEmpty() }
        val mia = AclEntry.newBuilder().setType(AclEntryType.ALLOW).setPrincipal(yo).setPermissions(todo)
            .setFlags(java.nio.file.attribute.AclEntryFlag.FILE_INHERIT, java.nio.file.attribute.AclEntryFlag.DIRECTORY_INHERIT).build()
        vista.acl = listOf(mia) + otros
    }
}
