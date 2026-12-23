# Pone una version nueva de AIO cuando AIO ya se cerro, y la vuelve a abrir.
# Lo escribe y lo lanza com.aio.actualizar.Aplicador. Solo ASCII: Windows PowerShell 5.1 lee mal los acentos sin BOM.
param(
    [int]$Proceso = 0,
    [Parameter(Mandatory = $true)][string]$Programa,
    [Parameter(Mandatory = $true)][ValidateSet('portable', 'instalador')][string]$Modo,
    # portable: la carpeta con lo nuevo ya extraido; instalador: el .msi
    [Parameter(Mandatory = $true)][string]$Nueva,
    [Parameter(Mandatory = $true)][string]$Registro,
    [int]$EsperaSegundos = 60
)
$ErrorActionPreference = 'Stop'
$Destino = Split-Path -Parent $Programa

function Anotar([string]$texto) {
    try { Add-Content -LiteralPath $Registro -Value ((Get-Date -Format s) + ' ' + $texto) -Encoding UTF8 } catch { }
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

# el antivirus puede tener un archivo tomado un momento
function Mover([string]$de, [string]$a) {
    for ($i = 1; ; $i++) {
        try { Move-Item -LiteralPath $de -Destination $a -Force; return }
        catch { if ($i -ge 20) { throw }; Start-Sleep -Milliseconds 500 }
    }
}

$limite = (Get-Date).AddSeconds($EsperaSegundos)
while (Sigue-Abierto) {
    if ((Get-Date) -gt $limite) { Anotar 'ERROR AIO no se cerro a tiempo; no se cambio nada'; exit 2 }
    Start-Sleep -Milliseconds 300
}

if ($Modo -eq 'instalador') {
    try {
        $p = Start-Process -FilePath (Join-Path $env:SystemRoot 'System32\msiexec.exe') -ArgumentList @('/i', ('"' + $Nueva + '"'), '/passive', '/norestart') -Wait -PassThru
        if (@(0, 1641, 3010) -contains $p.ExitCode) { Anotar 'OK instalador' } else { Anotar ('ERROR el instalador termino con ' + $p.ExitCode) }
    } catch { Anotar ('ERROR ' + $_.Exception.Message) }
    Abrir-Aio
    exit 0
}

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
