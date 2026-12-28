package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aio.cine.GrupoCineAjustes
import com.aio.configuracion.grupoDiagnostico
import com.aio.sistema.Arranque
import com.aio.sistema.RegistroDeArranque
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Configuración › Ayuda › Diagnóstico, con los arranques de esta PC. */
@Composable
internal fun diagnosticoVivo(estado: EstadoAio): GrupoCineAjustes {
    val arranques by produceState<List<Arranque>?>(null, estado) {
        value = withContext(Dispatchers.IO) { RegistroDeArranque.leer(java.io.File(estado.carpetaDatos, "arranques.json")) }
    }
    var copiado by remember { mutableStateOf(false) }
    return grupoDiagnostico(arranques, copiado) {
        copiado = runCatching {
            java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(RegistroDeArranque.comoTexto(arranques.orEmpty())), null)
        }.isSuccess
    }
}
