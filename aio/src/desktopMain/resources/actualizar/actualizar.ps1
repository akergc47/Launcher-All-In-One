# Pone una version nueva de AIO cuando AIO ya se cerro, y la vuelve a abrir.
# Lo escribe y lo lanza com.aio.actualizar.Aplicador. Solo ASCII: Windows PowerShell 5.1 lee mal los acentos sin BOM.
#
# Con -Elevar (AIO instalada en Archivos de programa) corre dos veces: esta, sin permisos, pide el permiso a Windows, espera y al
# final abre AIO (asi AIO no queda abierta como administrador); la otra, con -Trabajo, es la que cambia los archivos.
param(
    [int]$Proceso = 0,
    [Parameter(Mandatory = $true)][string]$Programa,
    [Parameter(Mandatory = $true)][ValidateSet('portable', 'instalador', 'cambios')][string]$Modo,
    # portable: la carpeta con todo lo nuevo; cambios: la carpeta con lo que cambio (cambios.json queda junto a ella); instalador: el .msi
    [Parameter(Mandatory = $true)][string]$Nueva,
    [Parameter(Mandatory = $true)][string]$Registro,
    # SHA-256 de cambios.json o del .msi
    [string]$Huella = '',
    [int]$Numero = 0,
    [switch]$Elevar,
    [switch]$Trabajo,
    [int]$EsperaSegundos = 60
)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$Destino = Split-Path -Parent $Programa
# lo que dice la parte con permisos: en la carpeta de AIO, donde solo escribe un administrador
$Resultado = Join-Path $Destino '.aio-resultado.txt'

function Anotar([string]$texto) {
    $a = $Registro
    if ($Trabajo) { $a = $Resultado }
    try { Add-Content -LiteralPath $a -Value ((Get-Date -Format s) + ' ' + $texto) -Encoding UTF8 } catch { }
}

function Abrir-Aio {
    if (Test-Path -LiteralPath $Programa) { Start-Process -FilePath $Programa -WorkingDirectory $Destino }
    else { Anotar "No esta $Programa" }
}

function Sigue-Abierto {
    if ($Proceso -gt 0 -and (Get-Process -Id $Proceso -ErrorAction SilentlyContinue)) { return $true }
    $nombre = [IO.Path]::GetFileNameWithoutExtension($Programa)
    foreach ($p in @(Get-Process -Name $nombre -ErrorAction SilentlyContinue)) {
        try { if ($p.Path -eq $Programa) { return $true } } catch { }
    }
    return $false
}

function Esperar-Cierre {
    $limite = (Get-Date).AddSeconds($EsperaSegundos)
    while (Sigue-Abierto) {
        if ((Get-Date) -gt $limite) { return $false }
        Start-Sleep -Milliseconds 300
    }
    return $true
}

# el antivirus puede tener un archivo tomado un momento
function Mover([string]$de, [string]$a) {
    for ($i = 1; ; $i++) {
        try { Move-Item -LiteralPath $de -Destination $a -Force; return }
        catch { if ($i -ge 20) { throw }; Start-Sleep -Milliseconds 500 }
    }
}

function Huella-De([IO.Stream]$de) {
    $s = [Security.Cryptography.SHA256]::Create()
    try { return ([BitConverter]::ToString($s.ComputeHash($de)) -replace '-', '').ToLowerInvariant() } finally { $s.Dispose() }
}

function Huella-Archivo([string]$ruta) {
    $f = [IO.File]::Open($ruta, 'Open', 'Read', 'Read')
    try { return (Huella-De $f) } finally { $f.Dispose() }
}

function Ruta-Buena([string]$r) {
    if (-not $r -or $r -match '[\\:*?"<>|]') { return $false }
    foreach ($p in $r.Split('/')) { if (-not $p -or $p -ne $p.TrimEnd('.', ' ')) { return $false } }
    return ($r.Split('/')[0] -notmatch '^(AIOData|\.aio-.*)$')
}

function Asegurar-Carpeta([string]$de) {
    $c = Split-Path -Parent $de
    if (-not (Test-Path -LiteralPath $c)) { New-Item -ItemType Directory -Path $c -Force | Out-Null }
}

# Cambia solo los archivos de cambios.json. Primero los copia dentro de la carpeta de AIO y ahi comprueba su huella (con permisos,
# nadie mas puede tocarlos ya); despues los mueve a su lugar. Si algo falla, todo vuelve a como estaba.
function Poner-Cambios {
    $prep = Join-Path $Destino '.aio-nueva'
    $antes = Join-Path $Destino '.aio-anterior'
    $quitados = New-Object Collections.ArrayList
    $puestos = New-Object Collections.ArrayList
    try {
        foreach ($c in $prep, $antes) {
            if (Test-Path -LiteralPath $c) { Remove-Item -LiteralPath $c -Recurse -Force }
            New-Item -ItemType Directory -Path $c | Out-Null
        }
        $bytes = [IO.File]::ReadAllBytes((Join-Path (Split-Path -Parent $Nueva) 'cambios.json'))
        $m = New-Object IO.MemoryStream(, $bytes)
        if ((Huella-De $m) -ne $Huella) { throw 'lo descargado cambio antes de ponerse' }
        $lista = [Text.Encoding]::UTF8.GetString($bytes) | ConvertFrom-Json
        $poner = @($lista.poner | Where-Object { $_ })
        $quitar = @($lista.quitar | Where-Object { $_ })
        foreach ($r in @($poner | ForEach-Object { $_.ruta }) + $quitar) { if (-not (Ruta-Buena $r)) { throw "ruta que no debe: $r" } }
        foreach ($x in $poner) {
            $a = Join-Path $prep $x.ruta
            Asegurar-Carpeta $a
            Copy-Item -LiteralPath (Join-Path $Nueva $x.ruta) -Destination $a
            if ((Huella-Archivo $a) -ne $x.sha256) { throw "$($x.ruta) no es el publicado" }
        }
        if (-not (Esperar-Cierre)) { throw 'AIO no se cerro a tiempo; no se cambio nada' }
        foreach ($r in @($poner | ForEach-Object { $_.ruta }) + $quitar) {
            $aqui = Join-Path $Destino $r
            if (-not (Test-Path -LiteralPath $aqui)) { continue }
            $a = Join-Path $antes $r
            Asegurar-Carpeta $a
            Mover $aqui $a
            [void]$quitados.Add($r)
        }
        foreach ($x in $poner) {
            $aqui = Join-Path $Destino $x.ruta
            Asegurar-Carpeta $aqui
            Mover (Join-Path $prep $x.ruta) $aqui
            [void]$puestos.Add($x.ruta)
        }
        Anotar 'OK cambios'
        $bien = $true
    } catch {
        Anotar ('ERROR ' + $_.Exception.Message)
        $bien = $false
        foreach ($r in $puestos) { try { Remove-Item -LiteralPath (Join-Path $Destino $r) -Force } catch { Anotar ('al regresar: ' + $_.Exception.Message) } }
        foreach ($r in $quitados) { try { Mover (Join-Path $antes $r) (Join-Path $Destino $r) } catch { Anotar ('al regresar: ' + $_.Exception.Message); $antes = $null } }
    }
    # si algo no pudo regresar, la copia de antes se queda
    foreach ($c in $prep, $antes) { if ($c) { try { Remove-Item -LiteralPath $c -Recurse -Force } catch { } } }
    return $bien
}

# En Configuracion de Windows > Aplicaciones queda el numero nuevo (el .msi ya lo pone solo).
function Anotar-Version {
    if ($Numero -le 0) { return }
    foreach ($k in @(Get-ChildItem 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Uninstall' -ErrorAction SilentlyContinue)) {
        try {
            $v = Get-ItemProperty -LiteralPath $k.PSPath
            if ($v.DisplayName -eq 'AIO' -and $v.InstallLocation -and $v.InstallLocation.TrimEnd('\') -eq $Destino -and $v.DisplayVersion -match '^(\d+\.\d+)\.\d+$') {
                Set-ItemProperty -LiteralPath $k.PSPath -Name DisplayVersion -Value ($Matches[1] + '.' + $Numero)
            }
        } catch { }
    }
}

function Correr-Instalador {
    try {
        if (-not (Esperar-Cierre)) { throw 'AIO no se cerro a tiempo; no se cambio nada' }
        # abierto mientras corre: nadie puede cambiarlo despues de comprobarlo
        $f = [IO.File]::Open($Nueva, 'Open', 'Read', 'Read')
        try {
            if ((Huella-De $f) -ne $Huella) { throw 'el instalador no es el publicado' }
            # encima de la que esta, aunque se haya instalado en otra carpeta
            $con = @('/i', ('"' + $Nueva + '"'), '/passive', '/norestart', ('INSTALLDIR="' + $Destino + '"'))
            $p = Start-Process -FilePath (Join-Path $env:SystemRoot 'System32\msiexec.exe') -ArgumentList $con -Wait -PassThru
        } finally { $f.Dispose() }
        if (@(0, 1641, 3010) -contains $p.ExitCode) { Anotar 'OK instalador'; return $true }
        throw ('el instalador termino con ' + $p.ExitCode)
    } catch { Anotar ('ERROR ' + $_.Exception.Message); return $false }
}

# ---- con permisos: hace el trabajo y termina ----
if ($Trabajo) {
    try { if (Test-Path -LiteralPath $Resultado) { Remove-Item -LiteralPath $Resultado -Force } } catch { }
    if ($Modo -eq 'instalador') { $bien = Correr-Instalador }
    else { $bien = Poner-Cambios; if ($bien) { Anotar-Version } }
    if ($bien) { exit 0 } else { exit 1 }
}

# ---- la instalada: pide permiso y espera ----
if ($Elevar) {
    try {
        # lo que corre con permisos es este mismo texto: se comprueba al leerlo
        $yo = [IO.File]::ReadAllBytes($PSCommandPath)
        $m = New-Object IO.MemoryStream(, $yo)
        $h = Huella-De $m
        function Entre([string]$t) { return "'" + ($t -replace "'", "''") + "'" }
        $orden = @"
`$b = [IO.File]::ReadAllBytes($(Entre $PSCommandPath))
`$s = [Security.Cryptography.SHA256]::Create()
if ((([BitConverter]::ToString(`$s.ComputeHash(`$b)) -replace '-', '').ToLowerInvariant()) -ne '$h') { exit 9 }
& ([scriptblock]::Create([Text.Encoding]::ASCII.GetString(`$b))) -Trabajo -Proceso $Proceso -Programa $(Entre $Programa) -Modo $Modo -Nueva $(Entre $Nueva) -Registro $(Entre $Registro) -Huella '$Huella' -Numero $Numero -EsperaSegundos $EsperaSegundos
"@
        $codigo = [Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($orden))
        $ps = Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe'
        # el permiso se pide ya, mientras AIO se cierra: asi la pregunta de Windows sale al frente
        $p = Start-Process -FilePath $ps -Verb RunAs -WindowStyle Hidden -PassThru -ArgumentList @('-NoProfile', '-NonInteractive', '-ExecutionPolicy', 'Bypass', '-EncodedCommand', $codigo)
        [void]$p.Handle
        $p.WaitForExit()
        if (Test-Path -LiteralPath $Resultado) { foreach ($l in @(Get-Content -LiteralPath $Resultado -Encoding UTF8)) { try { Add-Content -LiteralPath $Registro -Value $l -Encoding UTF8 } catch { } } }
        elseif ($p.ExitCode -ne 0) { Anotar ('ERROR no se pudo preparar (' + $p.ExitCode + ')') }
    } catch {
        $e = $_.Exception
        while ($e.InnerException) { $e = $e.InnerException }
        # 1223: dijo que No
        if ($e -is [ComponentModel.Win32Exception] -and $e.NativeErrorCode -ne 1223) { Anotar ('ERROR Windows no dio el permiso: ' + $e.Message) }
        else { Anotar 'ERROR Windows necesita tu permiso para instalarla (elige Si)' }
    }
    # si no se cerro, ya esta abierta
    if (Esperar-Cierre) { Abrir-Aio }
    exit 0
}

# ---- la portable, solo lo que cambio ----
if ($Modo -eq 'cambios') {
    $bien = Poner-Cambios
    if (-not (Sigue-Abierto)) { Abrir-Aio }
    if ($bien) { exit 0 } else { exit 1 }
}

# ---- la portable completa ----
if (-not (Esperar-Cierre)) { Anotar 'ERROR AIO no se cerro a tiempo; no se cambio nada'; exit 2 }
$anterior = Join-Path $Destino '.aio-anterior'
$quitados = @()
$puestos = @()
try {
    if (Test-Path -LiteralPath $anterior) { Remove-Item -LiteralPath $anterior -Recurse -Force }
    New-Item -ItemType Directory -Path $anterior | Out-Null
    foreach ($x in @(Get-ChildItem -LiteralPath $Nueva -Force)) {
        # los datos del usuario no se tocan nunca
        if ($x.Name -eq 'AIOData') { continue }
        $aqui = Join-Path $Destino $x.Name
        if (Test-Path -LiteralPath $aqui) { Mover $aqui (Join-Path $anterior $x.Name); $quitados += $x.Name }
        Mover $x.FullName $aqui
        $puestos += $x.Name
    }
    Anotar 'OK portable'
} catch {
    Anotar ('ERROR ' + $_.Exception.Message)
    # todo vuelve a como estaba
    foreach ($n in $puestos) { try { Remove-Item -LiteralPath (Join-Path $Destino $n) -Recurse -Force } catch { Anotar ('ERROR al regresar: ' + $_.Exception.Message) } }
    foreach ($n in $quitados) { try { Mover (Join-Path $anterior $n) (Join-Path $Destino $n) } catch { Anotar ('ERROR al regresar: ' + $_.Exception.Message) } }
    Abrir-Aio
    exit 1
}
Abrir-Aio
try { Remove-Item -LiteralPath $anterior -Recurse -Force } catch { }
exit 0
