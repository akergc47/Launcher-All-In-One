package com.aio.cine.nuvio

import com.nuvio.app.features.mdblist.MdbListSettingsRepository
import com.nuvio.app.features.mdblist.MdbListSettingsStorage
import com.nuvio.app.features.p2p.P2pSettingsRepository
import com.nuvio.app.features.p2p.P2pSettingsStorage
import com.nuvio.app.features.tmdb.TmdbSettingsRepository
import com.nuvio.app.features.tmdb.TmdbSettingsStorage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** TMDB, MDBList y P2P vienen encendidos, sin pasar por encima de lo que el usuario apagó. */
class ServiciosDeFabricaTest {
    @Test fun vienenEncendidosYLoApagadoSigueApagado() {
        // nadie los ha tocado (instalación nueva, o una de antes donde nunca se abrieron)
        if (TmdbSettingsStorage.loadEnabled() == null && MdbListSettingsStorage.loadEnabled() == null && P2pSettingsStorage.loadP2pEnabled() == null) {
            EleccionNuvio.serviciosDeFabrica()
            assertTrue(TmdbSettingsRepository.snapshot().enabled); assertTrue(MdbListSettingsRepository.snapshot().enabled)
            assertEquals(P2pSettingsRepository.isVisible, P2pSettingsRepository.uiState.value.p2pEnabled)
        }
        // los apagó: se quedan apagados en los arranques que siguen
        TmdbSettingsRepository.setEnabled(true); TmdbSettingsRepository.setEnabled(false)
        MdbListSettingsRepository.setEnabled(true); MdbListSettingsRepository.setEnabled(false)
        P2pSettingsRepository.setP2pEnabled(true); P2pSettingsRepository.setP2pEnabled(false)
        repeat(2) { EleccionNuvio.serviciosDeFabrica() }
        assertFalse(TmdbSettingsRepository.snapshot().enabled); assertFalse(MdbListSettingsRepository.snapshot().enabled); assertFalse(P2pSettingsRepository.uiState.value.p2pEnabled)
    }
}
