// Módulo de AIO: sistema de diseño, barra, Inicio, temas y demás pantallas propias.
// Solo escritorio (JVM). composeApp (Nuvio) lo usa para mostrar AIO y dibujar Cine con el mismo diseño.
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvm("desktop")

    sourceSets {
        val desktopMain by getting {
            dependencies {
                implementation(libs.compose.runtime)
                implementation(libs.compose.foundation)
                implementation(libs.compose.ui)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.jna)
                // motor de juegos (del repo anterior): JSON, registro de Windows y bases SQLite de GOG y Amazon
                implementation("org.json:json:20240303")
                implementation("net.java.dev.jna:jna-platform:${libs.versions.jna.get()}")
                implementation("org.xerial:sqlite-jdbc:3.47.1.0")
                // manifiesto de Ludusavi (dónde guarda cada juego sus partidas)
                implementation("org.yaml:snakeyaml:2.3")
                // .ogg para «Mis sonidos» (javax.sound solo lee .wav): se decodifica con JOrbis
                implementation("com.googlecode.soundlibs:jorbis:0.0.17.4")
                // Música: YouTube Music (búsqueda, álbumes, artistas, playlists y el audio) con NewPipeExtractor (GPL-3.0)
                implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.27.1")
                // Música › En mi PC: etiquetas de MP3, FLAC, OGG/Opus, M4A, WMA… (LGPL-2.1)
                implementation("net.jthink:jaudiotagger:3.0.1")
                // el código QR de «Enviar a pantalla» (Apache-2.0)
                implementation("com.google.zxing:core:3.5.3")
            }
        }
        val desktopTest by getting {
            dependencies {
                implementation(kotlin("test"))
                implementation(compose.desktop.currentOs)
            }
        }
    }
}

// El número de compilación de GitHub y su commit, para saber si hay una versión más nueva (com.aio.actualizar). Fuera de GitHub, 0.
val versionAio = tasks.register("versionAio") {
    val numero = providers.environmentVariable("AIO_BUILD_NUMBER").orElse("0")
    val commit = providers.environmentVariable("AIO_COMMIT").orElse("")
    val fecha = providers.environmentVariable("AIO_FECHA").orElse("")
    // las notas del Release (los mensajes de los cambios), una por renglón: Novedades las usa si novedades.json no trae nada nuevo
    val notas = providers.environmentVariable("AIO_NOTAS").orElse("")
    val carpeta = layout.buildDirectory.dir("generated/aio-version")
    inputs.property("numero", numero); inputs.property("commit", commit); inputs.property("fecha", fecha); inputs.property("notas", notas)
    outputs.dir(carpeta)
    doLast { carpeta.get().file("aio-version.properties").asFile.apply { parentFile.mkdirs() }.writeText("numero=${numero.get()}\ncommit=${commit.get()}\nfecha=${fecha.get()}\n"); carpeta.get().file("aio-notas.txt").asFile.writeText(notas.get()) }
}
kotlin.sourceSets.named("desktopMain") { resources.srcDir(versionAio) }

// Capturas de las pantallas de AIO para compararlas con diseno/referencias.
tasks.matching { it.name == "desktopTest" }.configureEach {
    (this as Test).apply {
        systemProperty("aio.capturas", rootProject.layout.buildDirectory.dir("aio-capturas").get().asFile.absolutePath)
        systemProperty("java.awt.headless", "true")
        providers.gradleProperty("aio.depurar").orNull?.let { systemProperty("aio.depurar", it); testLogging.showStandardStreams = true }
        // «-Paio.red=true»: corre también las pruebas de Música que van a internet (YouTube Music, LRCLIB)
        providers.gradleProperty("aio.red").orNull?.let { systemProperty("aio.red", it); testLogging.showStandardStreams = true }
        outputs.upToDateWhen { false }
    }
}
