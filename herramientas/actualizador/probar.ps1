# Prueba de verdad del actualizador en Windows (la corre .github/workflows/probar-actualizador.yml). Instala y desinstala AIO: no la
# corras en tu PC.
$ErrorActionPreference = 'Stop'
$t = Join-Path $env:RUNNER_TEMP 'aio-prueba'
New-Item -ItemType Directory -Force $t | Out-Null
$v = @(gh release list --limit 30 --exclude-drafts --json tagName --jq '.[].tagName' | Where-Object { $_ -match '^aio-\d+$' } | ForEach-Object { [int]($_ -replace 'aio-', '') } | Sort-Object -Descending)
$nueva = $v[0]; $vieja = $v[1]
Write-Host "De $vieja a $nueva"
foreach ($n in $vieja, $nueva) { New-Item -ItemType Directory -Force "$t\$n" | Out-Null; gh release download "aio-$n" --dir "$t\$n" --pattern 'AIO-Windows-*' --pattern 'aio-version.json' --clobber; if ($LASTEXITCODE) { throw 'descarga' } }
python -I herramientas/actualizador/cambios.py --nueva "$t\$nueva\AIO-Windows-x64-portable.zip" --vieja "$t\$vieja\AIO-Windows-x64-portable.zip" --desde $vieja --numero $nueva --salida "$t\$nueva\AIO-cambios-$vieja-a-$nueva.zip"
if ($LASTEXITCODE) { throw 'cambios.py' }
$chico = Get-Item "$t\$nueva\AIO-cambios-$vieja-a-$nueva.zip"
$json = Get-Content "$t\$nueva\aio-version.json" -Raw | ConvertFrom-Json
$sinCambios = $json | Select-Object numero, commit, fecha, notas, portable, instalador
$conCambios = $json | Select-Object numero, commit, fecha, notas, portable, instalador, @{ n = 'cambios'; e = { , @(@{ desde = $vieja; archivo = $chico.Name; bytes = $chico.Length; sha256 = (Get-FileHash $chico).Hash.ToLowerInvariant() }) } }

Expand-Archive "$t\$nueva\AIO-Windows-x64-portable.zip" "$t\esperada"
Expand-Archive "$t\$vieja\AIO-Windows-x64-portable.zip" "$t\de-antes"
$ignorar = 'app\.jpackage.xml', 'app\.package', '.aio-resultado.txt'
function Huellas($de) {
  $h = @{}
  Get-ChildItem $de -Recurse -File -Force | ForEach-Object { $r = $_.FullName.Substring($de.Length + 1); if ($ignorar -notcontains $r -and $r -notlike 'AIOData\*') { $h[$r] = (Get-FileHash -LiteralPath $_.FullName).Hash } }
  $h
}
function Igual($a, $b, $que) {
  $x = Huellas $a; $y = Huellas $b
  $mal = @($x.Keys | Where-Object { $y[$_] -ne $x[$_] }) + @($y.Keys | Where-Object { -not $x.ContainsKey($_) } | ForEach-Object { "+$_" })
  if ($mal) { throw "$que - no quedó igual: $($mal[0..9] -join ', ')" }
  Write-Host "OK $que - $($x.Count) archivos idénticos a los publicados"
}
function Cerrar { Get-Process AIO -ErrorAction SilentlyContinue | Stop-Process -Force; Start-Sleep 2 }
function Abierta($programa, $si = $true) {
  $fin = (Get-Date).AddSeconds(240)
  while ((Get-Date) -lt $fin) { if (Get-Process AIO -ErrorAction SilentlyContinue | Where-Object { $_.Path -eq $programa }) { Start-Sleep 25; if (Get-Process AIO -ErrorAction SilentlyContinue | Where-Object { $_.Path -eq $programa }) { Write-Host 'OK AIO se abrió sola y sigue abierta'; return }; throw 'AIO se abrió y se cerró' }; Start-Sleep 1 }
  throw 'AIO no se abrió'
}
function Instalar($n, $donde) {
  $p = Start-Process msiexec.exe -Wait -PassThru -ArgumentList '/i', "`"$t\$n\AIO-Windows-x64-instalador.msi`"", '/qn', '/norestart', "INSTALLDIR=`"$donde`""
  if ($p.ExitCode) { throw "msiexec $($p.ExitCode)" }
}
function En-Windows { @(Get-ItemProperty 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Uninstall\*' | Where-Object { $_.PSObject.Properties['DisplayName'] -and $_.DisplayName -eq 'AIO' }) }
# corre el actualizador de AIO (Kotlin) contra la instalada; el script espera a que cierre Gradle
function Actualizar($programa, $portable = '0') {
  $env:AIO_PRUEBA_PROGRAMA = $programa; $env:AIO_PRUEBA_SALIDA = "$t\$nueva"; $env:AIO_PRUEBA_DESDE = "$vieja"; $env:AIO_PRUEBA_PORTABLE = $portable
  $env:AIO_PRUEBA_CARPETA = "$t\con espacio y ñ"
  $reloj = [Diagnostics.Stopwatch]::StartNew()
  & .\gradlew.bat :aio:desktopTest --tests "com.aio.actualizar.ActualizadorTest.deVerdadEnWindows" "-Paio.depurar=1" --no-daemon --console=plain | Select-String 'BAJA|QUEDA|FAILED|BUILD|Error' | ForEach-Object { Write-Host "   $($_.Line)" }
  if ($LASTEXITCODE) { throw 'la prueba de Kotlin falló' }
}
function Registro { if (Test-Path "$($env:AIO_PRUEBA_CARPETA)\registro.txt") { Get-Content "$($env:AIO_PRUEBA_CARPETA)\registro.txt" -Encoding utf8 } }
function Limpia($donde) { foreach ($x in '.aio-nueva', '.aio-anterior') { if (Test-Path "$donde\$x") { throw "quedó $x" } } }

$casa = "$env:ProgramFiles\AIO"; $exe = "$casa\AIO.exe"
try {
  Write-Host "`n== 1. Instalada, solo lo que cambió ($([math]::Round($chico.Length / 1MB, 1)) MB)"
  $conCambios | ConvertTo-Json -Depth 5 | Out-File -Encoding utf8NoBOM "$t\$nueva\aio-version.json"
  Instalar $vieja $casa; Igual "$t\de-antes" $casa 'instalada la vieja'
  Actualizar $exe; Abierta $exe; Registro
  Igual "$t\esperada" $casa 'actualizada'; Limpia $casa
  Write-Host "Windows dice: $((En-Windows).DisplayVersion)"; if ((En-Windows).DisplayVersion -notlike "*.$nueva") { throw 'versión en Windows' }

  Write-Host "`n== 2. Algo falla a la mitad: vuelve a como estaba"
  Cerrar; Start-Process msiexec.exe -Wait -ArgumentList '/x', (En-Windows).PSChildName, '/qn', '/norestart'
  if (Test-Path $casa) { throw 'al desinstalar quedaron archivos' }; Write-Host 'OK desinstalada sin dejar nada'
  Instalar $vieja $casa
  $jar = Get-ChildItem "$casa\app\composeApp-desktop-*.jar" | Select-Object -First 1
  $script = "$t\suelto\actualizar.ps1"; New-Item -ItemType Directory -Force "$t\suelto" | Out-Null
  Copy-Item aio/src/desktopMain/resources/actualizar/actualizar.ps1 $script
  Copy-Item "$($env:AIO_PRUEBA_CARPETA)\cambios.json", "$($env:AIO_PRUEBA_CARPETA)\nueva" "$t\suelto" -Recurse -Force
  $h = (Get-FileHash "$t\suelto\cambios.json").Hash.ToLowerInvariant()
  $ps = "$env:SystemRoot\System32\WindowsPowerShell\v1.0\powershell.exe"
  function Suelto($modo, $de, $huella) { Remove-Item "$t\suelto\registro.txt" -ErrorAction SilentlyContinue; & $ps -NoProfile -NonInteractive -ExecutionPolicy Bypass -File $script -Programa $exe -Modo $modo -Nueva $de -Registro "$t\suelto\registro.txt" -Huella $huella -Numero $nueva -Elevar; Get-Content "$t\suelto\registro.txt" -Encoding utf8 }
  $toma = [IO.File]::Open($jar.FullName, 'Open', 'Read', 'Read')
  $r = Suelto 'cambios' "$t\suelto\nueva" $h; $toma.Dispose(); $r
  if ("$r" -notmatch 'ERROR') { throw 'debía fallar' }
  Abierta $exe; Igual "$t\de-antes" $casa 'como estaba'; Limpia $casa; Cerrar

  Write-Host "`n== 3. Lo preparado cambió después de comprobarse: no se pone"
  $r = Suelto 'cambios' "$t\suelto\nueva" ('0' * 64); $r; if ("$r" -notmatch 'ERROR') { throw 'debía negarse' }
  Cerrar; $uno = Get-ChildItem "$t\suelto\nueva\app\*.jar" | Select-Object -First 1; Add-Content $uno 'x'
  $r = Suelto 'cambios' "$t\suelto\nueva" $h; $r; if ("$r" -notmatch 'no es el publicado') { throw 'debía negarse' }
  Cerrar; Igual "$t\de-antes" $casa 'intacta'

  Write-Host "`n== 4. Instalador completo, en otra carpeta"
  Start-Process msiexec.exe -Wait -ArgumentList '/x', (En-Windows).PSChildName, '/qn', '/norestart'
  $casa = "$t\Otra carpeta\AIO"; $exe = "$casa\AIO.exe"
  $sinCambios | ConvertTo-Json -Depth 5 | Out-File -Encoding utf8NoBOM "$t\$nueva\aio-version.json"
  Instalar $vieja $casa
  Actualizar $exe; Abierta $exe; Registro; Igual "$t\esperada" $casa 'instalador completo encima'
  if ((En-Windows).Count -ne 1) { throw 'quedó dos veces en Windows' }
  Cerrar

  Write-Host "`n== 5. Actualizada con lo chico y después con el instalador completo"
  Start-Process msiexec.exe -Wait -ArgumentList '/x', (En-Windows).PSChildName, '/qn', '/norestart'
  $casa = "$env:ProgramFiles\AIO"; $exe = "$casa\AIO.exe"
  $conCambios | ConvertTo-Json -Depth 5 | Out-File -Encoding utf8NoBOM "$t\$nueva\aio-version.json"
  Instalar $vieja $casa; Actualizar $exe; Abierta $exe; Cerrar
  Instalar $nueva $casa; Igual "$t\esperada" $casa 'instalador sobre lo chico'
  if ((En-Windows).Count -ne 1) { throw 'quedó dos veces en Windows' }

  Write-Host "`n== 6. Portable, solo lo que cambió"
  $casa = "$t\de-antes"; $exe = "$casa\AIO.exe"; New-Item -ItemType Directory -Force "$casa\AIOData" | Out-Null; 'mio' | Out-File "$casa\AIOData\mio.txt"
  Actualizar $exe '1'; Abierta $exe; Registro; Igual "$t\esperada" $casa 'portable'; Limpia $casa
  if ((Get-Content "$casa\AIOData\mio.txt") -ne 'mio') { throw 'se tocaron los datos' }
  Write-Host "`nTODO BIEN"
} catch { Registro; if (Test-Path "$casa\.aio-resultado.txt") { Get-Content "$casa\.aio-resultado.txt" }; throw } finally { Cerrar }
