package com.aio.cine.nuvio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.aio.cine.AccionesCatalogos
import com.aio.cine.CarpetaCatalogoCine
import com.aio.cine.CatalogoCine
import com.aio.cine.EstadoCatalogos
import com.aio.cine.GrupoCineAjustes
import com.aio.cine.OrigenCatalogos
import com.aio.cine.OrigenColecciones
import com.aio.cine.gruposDeCatalogos
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.ManagedAddon
import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionRepository
import com.nuvio.app.features.home.HomeCatalogSettingsRepository
import com.nuvio.app.features.home.HomeCatalogSettingsUiState
import com.nuvio.app.features.home.canBeHomeRow
import com.nuvio.app.features.home.collectionFolderKey

/** Configuración › Cine › Catálogos con lo de Nuvio: los de todos los complementos y las colecciones, en el orden del Inicio. */
internal object CatalogosCineNuvio {
    private val estado = EstadoCatalogos()

    private val acciones = object : AccionesCatalogos {
        override fun activar(claves: Set<String>, activo: Boolean) = HomeCatalogSettingsRepository.setEnabled(claves, activo)
        override fun ordenar(claves: List<String>) = HomeCatalogSettingsRepository.setOrder(claves)
        override fun renombrar(clave: String, nombre: String) = HomeCatalogSettingsRepository.setCustomTitle(clave, nombre)
        override fun verCarpeta(clave: String, carpeta: String, visible: Boolean) = HomeCatalogSettingsRepository.setFolderVisible(collectionFolderKey(clave.removePrefix("collection_"), carpeta), visible)
    }

    @Composable
    fun grupos(): List<GrupoCineAjustes> {
        val ajustes by HomeCatalogSettingsRepository.uiState.collectAsState()
        val addons by AddonRepository.uiState.collectAsState()
        val colecciones by remember { CollectionRepository.initialize(); CollectionRepository.collections }.collectAsState()
        val catalogos = remember(ajustes, colecciones) { catalogosDe(ajustes, colecciones) }
        val origenes = remember(addons) { origenesDe(addons.addons) }
        return gruposDeCatalogos(catalogos, origenes, estado, acciones)
    }
}

internal fun catalogosDe(ajustes: HomeCatalogSettingsUiState, colecciones: List<Collection>): List<CatalogoCine> = ajustes.items.map { c ->
    val col = if (c.isCollection) colecciones.firstOrNull { it.id == c.collectionId } else null
    CatalogoCine(
        clave = c.key, titulo = c.displayTitle, tipo = c.type,
        origen = if (c.isCollection) OrigenColecciones else c.addonKey.orEmpty(), nombreOrigen = if (c.isCollection) "Tus colecciones" else c.addonName,
        carpeta = c.folder, enCarpeta = c.nameInFolder, activo = c.enabled, renombrado = c.customTitle.isNotBlank(), fijo = c.isPinnedToTop,
        carpetas = col?.folders.orEmpty().map { f -> CarpetaCatalogoCine(f.id, f.title, collectionFolderKey(col!!.id, f.id) !in ajustes.hiddenFolders) },
    )
}

internal fun origenesDe(addons: List<ManagedAddon>): List<OrigenCatalogos> = addons.map { m ->
    val catalogos = m.manifest?.catalogs.orEmpty()
    OrigenCatalogos(
        m.manifestUrl, m.displayTitle, fuera = catalogos.count { !it.canBeHomeRow() },
        estado = when { !m.enabled -> "Desactivado"; m.manifest == null && m.isRefreshing -> "Leyendo…"; m.manifest == null -> "No se pudo leer"; else -> null },
        aviso = when {
            // sin catálogos no hay nada que echar de menos aquí
            !m.enabled -> if (m.manifest != null && catalogos.isEmpty()) null else "Está desactivado. Actívalo en Configuración › Cine › Complementos para usar sus catálogos"
            m.manifest == null && m.isRefreshing -> "Leyendo sus catálogos…"
            m.manifest == null -> "No se pudo leer: ${m.errorMessage ?: "su dirección no responde"}"
            else -> null
        },
    )
}
