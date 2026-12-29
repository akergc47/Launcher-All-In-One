package com.aio.sistema

import com.aio.app.FormatoHora
import java.time.LocalTime
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

/** La hora del menú lateral, como se pide en Configuración › Pantalla y sonido › Inicio, color y hora. */
object Hora {
    /** ¿La configuración regional de la PC escribe la hora con a. m. / p. m.? */
    fun sistemaEsDeDoceHoras(locale: Locale = Locale.getDefault()): Boolean =
        runCatching {
            DateTimeFormatterBuilder.getLocalizedDateTimePattern(FormatStyle.SHORT, null, IsoChronology.INSTANCE, locale).contains('a')
        }.getOrDefault(false)

    /** «7:24 p. m.» (12 horas) o «19:24» (24 horas). */
    fun texto(formato: FormatoHora, hora: LocalTime, sistemaDoce: Boolean = sistemaEsDeDoceHoras()): String {
        val doce = when (formato) {
            FormatoHora.Doce -> true
            FormatoHora.Veinticuatro -> false
            FormatoHora.Sistema -> sistemaDoce
        }
        val m = "%02d".format(hora.minute)
        if (!doce) return "%02d:%s".format(hora.hour, m)
        val h = (hora.hour % 12).let { if (it == 0) 12 else it }
        return "$h:$m ${if (hora.hour < 12) "a. m." else "p. m."}"
    }

    /** ¿Se escribe de 0 a 24? */
    fun en24(formato: FormatoHora, sistemaDoce: Boolean = sistemaEsDeDoceHoras()): Boolean = formato == FormatoHora.Veinticuatro || (formato == FormatoHora.Sistema && !sistemaDoce)

    /** «Buenos días», «Buenas tardes» o «Buenas noches». */
    fun saludo(hora: LocalTime): String = when (hora.hour) {
        in 5..11 -> "Buenos días"
        in 12..19 -> "Buenas tardes"
        else -> "Buenas noches"
    }
}
