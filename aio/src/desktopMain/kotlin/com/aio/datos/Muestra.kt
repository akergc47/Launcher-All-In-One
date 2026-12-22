package com.aio.datos

import androidx.compose.ui.graphics.Color
import com.aio.ui.AioColores

/** Tienda de un juego y su insignia. */
enum class Tienda(val insignia: String, val color: Color, val nombre: String) {
    Steam("ST", AioColores.Steam, "Steam"),
    Ubisoft("UBI", AioColores.Ubisoft, "Ubisoft"),
    Epic("EP", AioColores.Epic, "Epic"),
    Xbox("XB", AioColores.Xbox, "Xbox"),
    Gog("GOG", AioColores.Gog, "GOG"),
    Ea("EA", AioColores.Ea, "EA"),
    BattleNet("BN", AioColores.BattleNet, "Battle.net"),
    Amazon("AMZ", AioColores.Amazon, "Amazon"),
    Aplicacion("APP", AioColores.Aplicacion, "Agregado a mano"),
}
