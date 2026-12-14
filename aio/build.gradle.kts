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

// Capturas de las pantallas de AIO para compararlas con diseno/referencias.
tasks.matching { it.name == "desktopTest" }.configureEach {
    (this as Test).apply {
        systemProperty("aio.capturas", rootProject.layout.buildDirectory.dir("aio-capturas").get().asFile.absolutePath)
        systemProperty("java.awt.headless", "true")
        providers.gradleProperty("aio.depurar").orNull?.let { systemProperty("aio.depurar", it); testLogging.showStandardStreams = true }
        outputs.upToDateWhen { false }
    }
}
