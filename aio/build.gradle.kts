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
