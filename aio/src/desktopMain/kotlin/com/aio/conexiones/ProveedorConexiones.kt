package com.aio.conexiones

import com.aio.juegos.motor.WinEnv
import java.io.File

/**
 * Lo que «Conexiones rápidas» lee y cambia del equipo. Todo tarda (se llama desde una corrutina y nunca detiene la interfaz) y, si algo
 * no se puede, avisa con [FallaConexion]. Conectar y emparejar terminan cuando de verdad quedó o cuando ya no va a quedar.
 */
interface ProveedorConexiones {
    suspend fun bluetooth(): EstadoBluetooth
    suspend fun encenderBluetooth(si: Boolean)
    suspend fun buscarBluetooth()
    suspend fun vistosBluetooth(): BusquedaBluetooth
    suspend fun pararBluetooth()
    /** [preguntar]: el dispositivo pide algo (null: ya no); se le contesta con [responderPareja]. */
    suspend fun emparejar(d: DispositivoBluetooth, preguntar: (PreguntaPareja?) -> Unit)
    suspend fun responderPareja(si: Boolean, pin: String = "")
    suspend fun conectar(d: DispositivoBluetooth)
    suspend fun desconectar(d: DispositivoBluetooth)
    suspend fun olvidar(d: DispositivoBluetooth)

    suspend fun wifi(): EstadoWifi
    suspend fun encenderWifi(si: Boolean)
    /** Pide a Windows que vuelva a mirar qué redes hay. */
    suspend fun buscarRedes()
    /** A una red guardada, por su [perfil]. */
    suspend fun conectarGuardada(perfil: String)
    /** A una nueva. La [contrasena] no se anota en ninguna parte: la guarda Windows, cifrada. */
    suspend fun conectarNueva(red: RedWifi, contrasena: String)
    suspend fun desconectarWifi()
    suspend fun olvidarRed(perfil: String)

    suspend fun pantallas(): EstadoPantallas
    suspend fun proyectar(p: Proyeccion)
    /** [guardar] false: puesto, pero sin anotarlo en Windows (mientras se decide si se conserva). */
    suspend fun ponerModo(monitor: String, modo: ModoMonitor, guardar: Boolean)
    suspend fun ponerPrincipal(monitor: String)

    suspend fun sonido(): EstadoSonido
    suspend fun ponerVolumen(n: Int)
    suspend fun silenciar(si: Boolean)
    suspend fun ponerVolumenApp(nombre: String, n: Int, silencio: Boolean)
    suspend fun elegirAparato(id: String)

    suspend fun brillo(): List<BrilloPantalla>
    suspend fun ponerBrillo(id: String, n: Int)

    suspend fun sistema(): SistemaPc
    suspend fun modoAvion(si: Boolean)
    suspend fun ponerEnergia(m: ModoEnergia)

    /** Abre en Windows el permiso de ubicación (lo pide Windows 11 para ver las redes). */
    suspend fun abrirUbicacion() {}

    /** Ya no se usa: suelta lo que tenga abierto. Se puede volver a usar después. */
    fun cerrar() {}

    companion object {
        /** El de esta PC; [real] false (pruebas): uno simulado. Fuera de Windows no hay nada que manejar y cada sección lo dice. */
        fun crear(real: Boolean, carpeta: () -> File): ProveedorConexiones = when {
            !real -> ProveedorSimulado()
            WinEnv.isWindows -> ProveedorWindows(Ayudante(carpeta()))
            else -> ProveedorSimulado(sinNada = "Solo está disponible en Windows.")
        }
    }
}
