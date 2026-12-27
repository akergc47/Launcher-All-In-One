# El ayudante de "Conexiones rapidas" (com.aio.conexiones.Ayudante): un solo PowerShell, abierto mientras se usa el panel.
# Lee una peticion por renglon (JSON, por la entrada) y contesta una por renglon. Nada de lo que llega se arma como comando: todo
# son datos. Solo ASCII; los textos en espanol los pone AIO a partir del codigo de cada falla.
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$utf8 = New-Object System.Text.UTF8Encoding($false)
$entrada = New-Object System.IO.StreamReader([Console]::OpenStandardInput(), $utf8)
$salida = New-Object System.IO.StreamWriter([Console]::OpenStandardOutput(), $utf8)
$salida.AutoFlush = $true

function Falla([string]$codigo) { throw "AIO:$codigo" }

try {
    $codigo = [System.IO.File]::ReadAllText((Join-Path $PSScriptRoot 'ayudante.cs'))
    Add-Type -TypeDefinition $codigo -Language CSharp -WarningAction SilentlyContinue -IgnoreWarnings
} catch { $salida.WriteLine('@AIO {"id":0,"ok":false,"codigo":"sin_ayudante"}'); exit 1 }

# ---------------------------------------------------------------- Windows Runtime
$winrt = $false
$asTask = $null
try {
    Add-Type -AssemblyName System.Runtime.WindowsRuntime
    $null = [Windows.Devices.Radios.Radio, Windows.Devices.Radios, ContentType = WindowsRuntime]
    $null = [Windows.Devices.Enumeration.DeviceInformation, Windows.Devices.Enumeration, ContentType = WindowsRuntime]
    $null = [Windows.Devices.Enumeration.DeviceWatcher, Windows.Devices.Enumeration, ContentType = WindowsRuntime]
    $null = [Windows.Devices.Enumeration.DeviceInformationCustomPairing, Windows.Devices.Enumeration, ContentType = WindowsRuntime]
    $null = [Windows.Devices.Bluetooth.BluetoothDevice, Windows.Devices.Bluetooth, ContentType = WindowsRuntime]
    $null = [Windows.Devices.Bluetooth.BluetoothLEDevice, Windows.Devices.Bluetooth, ContentType = WindowsRuntime]
    $asTask = @([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
        $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
    $winrt = $true
} catch { }

function Tarea($operacion, [Type]$tipo) { $asTask.MakeGenericMethod($tipo).Invoke($null, @($operacion)) }
function Esperar($operacion, [Type]$tipo, [int]$ms = 8000) {
    $t = Tarea $operacion $tipo
    if (-not $t.Wait($ms)) { Falla 'tarda' }
    $t.Result
}

$props = [string[]]@('System.Devices.Aep.IsConnected', 'System.Devices.Aep.DeviceAddress', 'System.Devices.Aep.ContainerId',
    'System.Devices.Aep.Bluetooth.Cod.Major', 'System.Devices.Aep.Bluetooth.Le.Appearance.Category', 'System.Devices.Aep.SignalStrength')

function Radios {
    if (-not $winrt) { return @() }
    @(Esperar ([Windows.Devices.Radios.Radio]::GetRadiosAsync()) ([System.Collections.Generic.IReadOnlyList[Windows.Devices.Radios.Radio]]))
}

function PonerRadio($radios, [bool]$encender) {
    $quiero = if ($encender) { 'On' } else { 'Off' }
    foreach ($r in $radios) {
        if ("$($r.State)" -eq $quiero) { continue }
        if ("$($r.State)" -eq 'Disabled') { Falla 'radio_apagado' }
        $a = Esperar ($r.SetStateAsync([Windows.Devices.Radios.RadioState]$quiero)) ([Windows.Devices.Radios.RadioAccessStatus])
        if ("$a" -ne 'Allowed') { Falla 'permiso' }
    }
}

function Dispositivo($d) {
    $p = $d.Properties
    $c = [AioConexiones.Avisos]::Propiedad($p, 'System.Devices.Aep.ContainerId')
    @{
        id = [string]$d.Id; nombre = [string]$d.Name
        conectado = ([AioConexiones.Avisos]::Propiedad($p, 'System.Devices.Aep.IsConnected') -eq $true)
        direccion = [string][AioConexiones.Avisos]::Propiedad($p, 'System.Devices.Aep.DeviceAddress')
        contenedor = [string]$c
        clase = [string][AioConexiones.Avisos]::Propiedad($p, 'System.Devices.Aep.Bluetooth.Cod.Major')
        apariencia = [string][AioConexiones.Avisos]::Propiedad($p, 'System.Devices.Aep.Bluetooth.Le.Appearance.Category')
    }
}

$tipoLista = $null
if ($winrt) { $tipoLista = [Windows.Devices.Enumeration.DeviceInformationCollection] }

function Emparejados {
    foreach ($s in @([Windows.Devices.Bluetooth.BluetoothDevice]::GetDeviceSelectorFromPairingState($true), [Windows.Devices.Bluetooth.BluetoothLEDevice]::GetDeviceSelectorFromPairingState($true))) {
        foreach ($d in (Esperar ([Windows.Devices.Enumeration.DeviceInformation]::FindAllAsync($s, $props)) $tipoLista)) { Dispositivo $d }
    }
}

# la bateria la publica el controlador de cada dispositivo; se busca por su contenedor y solo de vez en cuando
$bateria = '{104EA319-6EE2-4701-BD47-8DDBF425BBE5} 2'
$baterias = @{}
$bateriasDe = [DateTime]::MinValue
function Baterias($lista) {
    if (([DateTime]::UtcNow - $script:bateriasDe).TotalSeconds -gt 60) {
        $script:bateriasDe = [DateTime]::UtcNow
        $script:baterias = @{}
        foreach ($c in @($lista | Where-Object { $_.conectado -and $_.contenedor } | ForEach-Object { $_.contenedor } | Select-Object -Unique)) {
            try {
                $q = 'System.Devices.ContainerId:="{' + ([Guid]$c).ToString() + '}"'
                $l = Esperar ([Windows.Devices.Enumeration.DeviceInformation]::FindAllAsync($q, [string[]]@($bateria), [Windows.Devices.Enumeration.DeviceInformationKind]::Device)) $tipoLista 3000
                foreach ($d in $l) { $b = [AioConexiones.Avisos]::Propiedad($d.Properties, $bateria); if ($null -ne $b) { $script:baterias[$c] = [int]$b } }
            } catch { }
        }
    }
    foreach ($d in $lista) { if ($d.conectado -and $script:baterias.ContainsKey($d.contenedor)) { $d.bateria = $script:baterias[$d.contenedor] } }
}

$busca = $null
$vistos = @{}
function PararBusqueda {
    if ($script:busca) { foreach ($b in $script:busca) { try { $b.vigia.Stop() } catch { } } }
    $script:busca = $null
}

$empareja = $null
$gestos = New-Object System.Collections.ArrayList

function Hacer([string]$c, $p) {
    switch ($c) {
        'hola' { return @{ winrt = $winrt } }

        'radios' {
            return @{ radios = @(Radios | ForEach-Object { @{ clase = "$($_.Kind)"; nombre = "$($_.Name)"; estado = "$($_.State)" } }) }
        }
        'radio.poner' {
            $l = @(Radios)
            if ($p.clase -ne 'todas') { $l = @($l | Where-Object { "$($_.Kind)" -eq $p.clase }) }
            elseif ($p.solo) { $l = @($l | Where-Object { @($p.solo) -contains "$($_.Kind)" }) }
            if ($l.Count -eq 0) { Falla 'sin_radio' }
            PonerRadio $l ([bool]$p.encender)
            return @{}
        }

        'bt.leer' {
            if (-not $winrt) { Falla 'sin_bluetooth' }
            $r = @(Radios | Where-Object { "$($_.Kind)" -eq 'Bluetooth' })
            if ($r.Count -eq 0) { Falla 'sin_bluetooth' }
            $si = "$($r[0].State)" -eq 'On'
            $l = @(Emparejados)
            if ($si) { Baterias $l }
            return @{ encendido = $si; dispositivos = $l }
        }
        'bt.buscar' {
            PararBusqueda
            $script:vistos = @{}
            $script:busca = @()
            foreach ($s in @([Windows.Devices.Bluetooth.BluetoothDevice]::GetDeviceSelectorFromPairingState($false), [Windows.Devices.Bluetooth.BluetoothLEDevice]::GetDeviceSelectorFromPairingState($false))) {
                $w = [Windows.Devices.Enumeration.DeviceInformation]::CreateWatcher($s, $props)
                $t = [Windows.Devices.Enumeration.DeviceWatcher]
                $a = [AioConexiones.Avisos]::Unir($t, $w, 'Added')
                # sin escuchar tambien estos, Windows no termina de avisar
                $u = [AioConexiones.Avisos]::Unir($t, $w, 'Updated')
                $q = [AioConexiones.Avisos]::Unir($t, $w, 'Removed')
                $f = [AioConexiones.Avisos]::Unir($t, $w, 'EnumerationCompleted')
                $w.Start()
                $script:busca += @{ vigia = $w; nuevos = $a; otros = @($u, $q); fin = $f }
            }
            return @{}
        }
        'bt.vistos' {
            $sigue = $false
            foreach ($b in @($script:busca)) {
                if (-not $b) { continue }
                $x = $null
                while ($b.nuevos.Cola.TryDequeue([ref]$x)) { $d = Dispositivo $x[1]; if ($d.nombre) { $script:vistos[$d.id] = $d } }
                foreach ($o in $b.otros) { while ($o.Cola.TryDequeue([ref]$x)) { } }
                if ($b.fin.Cola.Count -eq 0) { $sigue = $true }
            }
            return @{ sigue = $sigue; dispositivos = @($script:vistos.Values) }
        }
        'bt.parar' { PararBusqueda; return @{} }
        'bt.emparejar' {
            PararBusqueda
            $d = Esperar ([Windows.Devices.Enumeration.DeviceInformation]::CreateFromIdAsync([string]$p.id)) ([Windows.Devices.Enumeration.DeviceInformation])
            $u = $d.Pairing.Custom
            $e = [AioConexiones.Emparejar]::Unir([Windows.Devices.Enumeration.DeviceInformationCustomPairing], $u)
            # ConfirmOnly, DisplayPin, ProvidePin y ConfirmPinMatch
            $o = $u.PairAsync([Windows.Devices.Enumeration.DevicePairingKinds]15)
            $script:empareja = @{ avisos = $e; dispositivo = $d; tarea = (Tarea $o ([Windows.Devices.Enumeration.DevicePairingResult])) }
            return @{}
        }
        'bt.pareja' {
            $e = $script:empareja
            if (-not $e) { return @{ estado = '' } }
            if (-not $e.tarea.IsCompleted) { return @{ estado = 'corriendo'; pregunta = [string]$e.avisos.Pregunta; pin = [string]$e.avisos.Pin } }
            $script:empareja = $null
            if ($e.tarea.IsFaulted) { return @{ estado = 'error'; motivo = 'Failed' } }
            $r = "$($e.tarea.Result.Status)"
            if ($r -eq 'Paired' -or $r -eq 'AlreadyPaired') { return @{ estado = 'lista' } }
            return @{ estado = 'error'; motivo = $r }
        }
        'bt.responder' { if ($script:empareja) { $script:empareja.avisos.Responder([bool]$p.si, [string]$p.pin) }; return @{} }
        'bt.olvidar' {
            foreach ($id in @($p.ids)) {
                $d = Esperar ([Windows.Devices.Enumeration.DeviceInformation]::CreateFromIdAsync([string]$id)) ([Windows.Devices.Enumeration.DeviceInformation])
                $r = Esperar ($d.Pairing.UnpairAsync()) ([Windows.Devices.Enumeration.DeviceUnpairingResult]) 15000
                if (@('Unpaired', 'AlreadyUnpaired') -notcontains "$($r.Status)") { Falla $(if ("$($r.Status)" -eq 'AccessDenied') { 'permiso' } else { 'no_se_pudo' }) }
            }
            return @{}
        }
        'bt.conectar' {
            $n = 0
            try { $n = [AioConexiones.Sonido]::Bluetooth([string]$p.contenedor, [string]$p.direccion, $true) } catch { }
            if ($n -gt 0) { return @{ medio = 'sonido' } }
            # a lo demas se le habla: si esta cerca y encendido, Windows abre el enlace
            foreach ($id in @($p.ids)) {
                try {
                    if ("$id" -like 'BluetoothLE*') {
                        $d = Esperar ([Windows.Devices.Bluetooth.BluetoothLEDevice]::FromIdAsync([string]$id)) ([Windows.Devices.Bluetooth.BluetoothLEDevice]) 3000
                        $null = $script:gestos.Add($d.GetGattServicesAsync([Windows.Devices.Bluetooth.BluetoothCacheMode]::Uncached))
                    } else {
                        $d = Esperar ([Windows.Devices.Bluetooth.BluetoothDevice]::FromIdAsync([string]$id)) ([Windows.Devices.Bluetooth.BluetoothDevice]) 3000
                        $null = $script:gestos.Add($d.GetRfcommServicesAsync([Windows.Devices.Bluetooth.BluetoothCacheMode]::Uncached))
                    }
                    $null = $script:gestos.Add($d)
                } catch { }
            }
            return @{ medio = 'aviso' }
        }
        'bt.desconectar' {
            $script:gestos.Clear()
            $n = 0
            try { $n = [AioConexiones.Sonido]::Bluetooth([string]$p.contenedor, [string]$p.direccion, $false) } catch { }
            if ($n -gt 0) { return @{ medio = 'sonido' } }
            if ([AioConexiones.Bt]::Soltar([string]$p.direccion)) { return @{ medio = 'enlace' } }
            Falla 'no_se_suelta'
        }

        'wifi.leer' {
            $w = @(Radios | Where-Object { "$($_.Kind)" -eq 'WiFi' })
            if ($w.Count -gt 0 -and "$($w[0].State)" -ne 'On') { return @{ encendido = $false } }
            $r = [AioConexiones.Wifi]::Leer()
            $r['encendido'] = $true
            return $r
        }
        'wifi.buscar' { [AioConexiones.Wifi]::Buscar(); return @{} }
        'wifi.conectar' {
            if ($p.perfil) { [AioConexiones.Wifi]::Conectar([string]$p.perfil) }
            else { [AioConexiones.Wifi]::ConectarNueva([string]$p.ssid, [string]$p.hex, [string]$p.seguridad, [string]$p.clave) }
            return @{}
        }
        'wifi.conexion' { return [AioConexiones.Wifi]::Conexion_() }
        'wifi.rendirse' { [AioConexiones.Wifi]::Rendirse(); return @{} }
        'wifi.desconectar' { [AioConexiones.Wifi]::Desconectar(); return @{} }
        'wifi.olvidar' { [AioConexiones.Wifi]::Olvidar([string]$p.perfil); return @{} }

        'pantallas.leer' { return [AioConexiones.Pantallas]::Leer() }
        'pantallas.modo' { [AioConexiones.Pantallas]::Poner([string]$p.id, [int]$p.ancho, [int]$p.alto, [int]$p.hz, [bool]$p.guardar); return @{} }
        'pantallas.principal' { [AioConexiones.Pantallas]::Principal([string]$p.id); return @{} }
        'pantallas.proyectar' { [AioConexiones.Pantallas]::Proyectar([int]$p.que); return @{} }

        'sonido.leer' { return [AioConexiones.Sonido]::Leer() }
        'sonido.volumen' { [AioConexiones.Sonido]::Volumen([int]$p.nivel); return @{} }
        'sonido.silencio' { [AioConexiones.Sonido]::Silencio([bool]$p.si); return @{} }
        'sonido.app' { [AioConexiones.Sonido]::App([string]$p.nombre, [int]$p.nivel, [bool]$p.silencio); return @{} }
        'sonido.elegir' { [AioConexiones.Sonido]::Elegir([string]$p.id); return @{} }

        'brillo.leer' {
            $l = @()
            try {
                $i = 0
                foreach ($m in @(Get-CimInstance -Namespace root/wmi -ClassName WmiMonitorBrightness -ErrorAction Stop)) { $l += @{ id = "wmi:$i"; nombre = ''; nivel = [int]$m.CurrentBrightness }; $i++ }
            } catch { }
            try { $l += @([AioConexiones.Ddc]::Leer()) } catch { }
            return @{ pantallas = $l }
        }
        'brillo.poner' {
            $q = ([string]$p.id).Split(':')
            if ($q[0] -eq 'ddc') { [AioConexiones.Ddc]::Poner([int]$q[1], [int]$p.nivel); return @{} }
            $m = @(Get-CimInstance -Namespace root/wmi -ClassName WmiMonitorBrightnessMethods -ErrorAction Stop)[[int]$q[1]]
            if (-not $m) { Falla 'brillo' }
            $null = Invoke-CimMethod -InputObject $m -MethodName WmiSetBrightness -Arguments @{ Timeout = [uint32]0; Brightness = [byte][Math]::Max(0, [Math]::Min(100, [int]$p.nivel)) }
            return @{}
        }

        'sistema.leer' {
            return @{
                energia = [AioConexiones.Sistema]::Energia(); red = [AioConexiones.Sistema]::Red()
                radios = @(Radios | ForEach-Object { @{ clase = "$($_.Kind)"; estado = "$($_.State)" } })
            }
        }
        'sistema.energia' { [AioConexiones.Sistema]::PonerEnergia([int]$p.modo); return @{} }
        default { Falla 'desconocido' }
    }
}

while ($null -ne ($renglon = $entrada.ReadLine())) {
    if (-not $renglon) { continue }
    $id = 0
    try {
        $pide = $renglon | ConvertFrom-Json
        $id = [int]$pide.id
        $r = Hacer ([string]$pide.pide) $pide.con
        $texto = [AioConexiones.Json]::Escribir(@{ id = $id; ok = $true; datos = $r })
    } catch {
        # solo el codigo o la clase de la falla: el mensaje podria repetir algo de lo que se mando
        $e = $_.Exception
        while ($e.InnerException) { $e = $e.InnerException }
        $k = if ("$($e.Message)" -match '^AIO:([a-z_]+)$') { $Matches[1] } else { 'windows' }
        $texto = [AioConexiones.Json]::Escribir(@{ id = $id; ok = $false; codigo = $k; clase = $e.GetType().Name })
    }
    $salida.WriteLine('@AIO ' + $texto)
}
PararBusqueda
