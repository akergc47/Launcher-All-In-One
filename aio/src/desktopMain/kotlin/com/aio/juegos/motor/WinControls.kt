package com.aio.juegos.motor

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.json.JSONObject

internal data class AudioDevice(val id: String, val name: String)
internal data class AudioState(val volume: Float, val muted: Boolean, val currentId: String?, val devices: List<AudioDevice>)
internal data class RadioInfo(val kind: String, val on: Boolean, val name: String)
internal data class WifiStatus(val connected: Boolean, val ssid: String?, val signal: Int?)
internal data class WifiNetwork(val ssid: String, val signal: Int?, val secured: Boolean)

/** How a second screen is used (Windows + P). */
internal enum class ProjectionMode(val label: String, val argument: String) {
    INTERNAL("Solo esta pantalla", "/internal"),
    CLONE("Duplicar", "/clone"),
    EXTEND("Extender", "/extend"),
    EXTERNAL("Solo la segunda pantalla", "/external"),
}

/**
 * Volume, audio outputs, radios (Wi‑Fi / Bluetooth) and brightness through one long-lived
 * Windows PowerShell process: Core Audio (via a small C# helper), the WinRT radio API and WMI.
 * Starting PowerShell once keeps every later change instant. Every call can fail (no admin,
 * no such hardware); callers show a "not available" state instead.
 */
internal object WinControls {
    private val lock = Any()
    private var process: Process? = null
    private var writer: OutputStreamWriter? = null
    private val lines = LinkedBlockingQueue<String>()
    var scriptDir: Path? = null

    val available: Boolean get() = WinEnv.isWindows

    // ---------------------------------------------------------------------------------- audio

    fun audio(): AudioState? = call("Get-AioAudio")?.let { o ->
        val devices = o.optJSONArray("devices")
        AudioState(
            volume = o.optDouble("volume", 0.0).toFloat().coerceIn(0f, 1f),
            muted = o.optBoolean("muted", false),
            currentId = o.optStringOrNull("current"),
            devices = if (devices == null) emptyList() else (0 until devices.length()).mapNotNull { i ->
                devices.optJSONObject(i)?.let { d -> AudioDevice(d.optString("id"), d.optString("name").ifBlank { "Salida de audio" }) }
            },
        )
    }

    fun setVolume(level: Float): Boolean = call("Set-AioVolume " + String.format(java.util.Locale.ROOT, "%.3f", level.coerceIn(0f, 1f))) != null
    fun setMute(muted: Boolean): Boolean = call("Set-AioMute " + (if (muted) "\$true" else "\$false")) != null
    fun setOutput(id: String): Boolean = call("Set-AioOutput " + psQuote(id)) != null

    // --------------------------------------------------------------------------------- radios

    fun radios(): List<RadioInfo> = call("Get-AioRadios", timeoutMs = 20_000)?.optJSONArray("radios")?.let { array ->
        (0 until array.length()).mapNotNull { i ->
            array.optJSONObject(i)?.let { r -> RadioInfo(r.optString("kind"), r.optString("state").equals("On", true), r.optString("name")) }
        }
    }.orEmpty()

    /** [kind] is "Bluetooth" or "WiFi". */
    fun setRadio(kind: String, on: Boolean): Boolean =
        call("Set-AioRadio " + psQuote(kind) + " " + psQuote(if (on) "On" else "Off"), timeoutMs = 20_000) != null

    // ----------------------------------------------------------------------------- brightness

    /** 0–100, or null where the screen can't be controlled (most desktop monitors). */
    fun brightness(): Int? = call("Get-AioBrightness")?.optInt("level", -1)?.takeIf { it in 0..100 }
    fun setBrightness(level: Int): Boolean = call("Set-AioBrightness ${level.coerceIn(0, 100)}") != null

    // ---------------------------------------------------------------------------------- Wi‑Fi

    fun wifiStatus(): WifiStatus? {
        if (!WinEnv.isWindows) return null
        val result = ProcessRunner.run(listOf("netsh", "wlan", "show", "interfaces"), 8)
        return if (result.ok) parseInterfaces(result.output) else null
    }

    fun wifiNetworks(): List<WifiNetwork> {
        if (!WinEnv.isWindows) return emptyList()
        val result = ProcessRunner.run(listOf("netsh", "wlan", "show", "networks", "mode=bssid"), 12)
        return if (result.ok) parseNetworks(result.output) else emptyList()
    }

    /** Connects to a network with a saved profile; new networks go through Windows' own panel. */
    fun connectWifi(ssid: String): Boolean {
        if (!WinEnv.isWindows) return false
        val result = ProcessRunner.run(listOf("netsh", "wlan", "connect", "name=$ssid", "ssid=$ssid"), 12)
        return result.ok
    }

    fun openWifiPanel() = ProcessRunner.openUri("ms-availablenetworks:")
    fun openBluetoothSettings() = ProcessRunner.openUri("ms-settings:bluetooth")
    fun openSoundSettings() = ProcessRunner.openUri("ms-settings:sound")
    fun openDisplaySettings() = ProcessRunner.openUri("ms-settings:display")

    /** Windows + K: connect to a wireless display (Miracast). */
    fun openCastPanel() = ProcessRunner.openUri("ms-settings-connectabledevices:devicediscovery")

    fun project(mode: ProjectionMode): Boolean {
        if (!WinEnv.isWindows) return false
        val exe = WinEnv.winDir.resolve("System32").resolve("DisplaySwitch.exe").toString()
        return ProcessRunner.spawn(listOf(exe, mode.argument)) != null
    }

    // ------------------------------------------------------------------------- netsh parsing

    /** "netsh wlan show interfaces": the keys are translated, but "SSID" and the "%" are not. */
    fun parseInterfaces(text: String): WifiStatus {
        var ssid: String? = null
        var signal: Int? = null
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val key = line.substring(0, colon).trim()
            val value = line.substring(colon + 1).trim()
            if (key.equals("SSID", ignoreCase = true) && value.isNotBlank()) ssid = value
            if (signal == null && value.endsWith("%")) signal = value.removeSuffix("%").trim().toIntOrNull()
        }
        return WifiStatus(connected = ssid != null, ssid = ssid, signal = signal)
    }

    /** "netsh wlan show networks mode=bssid": blocks that start with "SSID n : name". */
    fun parseNetworks(text: String): List<WifiNetwork> {
        val ssidLine = Regex("""^SSID\s+\d+\s*:\s*(.*)$""", RegexOption.IGNORE_CASE)
        val result = mutableListOf<WifiNetwork>()
        var name: String? = null
        var signal: Int? = null
        var secured = true
        fun flush() {
            name?.takeIf { it.isNotBlank() }?.let { n -> if (result.none { it.ssid == n }) result += WifiNetwork(n, signal, secured) }
        }
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            val match = ssidLine.find(line)
            if (match != null) {
                flush()
                name = match.groupValues[1].trim()
                signal = null
                secured = true
                continue
            }
            if (name == null) continue
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val value = line.substring(colon + 1).trim()
            if (signal == null && value.endsWith("%")) signal = value.removeSuffix("%").trim().toIntOrNull()
            if (value.equals("Open", true) || value.equals("Abierta", true) || value.equals("Ninguna", true) || value.equals("None", true)) secured = false
        }
        flush()
        return result.sortedByDescending { it.signal ?: 0 }
    }

    // ------------------------------------------------------------------------- the process

    fun psQuote(value: String): String = "'" + value.replace("'", "''") + "'"

    /** Runs one of the script's commands; null when it failed or Windows isn't available. */
    fun call(command: String, timeoutMs: Long = 12_000): JSONObject? {
        if (!WinEnv.isWindows) return null
        synchronized(lock) {
            repeat(2) { attempt ->
                val w = ensureProcess() ?: return null
                lines.clear()
                val ok = runCatching {
                    w.write(command + "\n")
                    w.flush()
                }.isSuccess
                if (!ok) {
                    stopLocked()
                    return@repeat
                }
                val deadline = System.currentTimeMillis() + timeoutMs
                while (true) {
                    val left = deadline - System.currentTimeMillis()
                    if (left <= 0) {
                        // A hung call (a WMI query that never returns): start a fresh process next time.
                        stopLocked()
                        return null
                    }
                    val line = lines.poll(left, TimeUnit.MILLISECONDS) ?: continue
                    when {
                        line.startsWith("NUVIO-OK ") -> return runCatching { JSONObject(line.removePrefix("NUVIO-OK ")) }.getOrNull() ?: JSONObject()
                        line.startsWith("NUVIO-ERR ") -> return null
                        line == "NUVIO-EXIT" -> {
                            stopLocked()
                            if (attempt == 1) return null
                            break
                        }
                    }
                }
            }
            return null
        }
    }

    fun shutdown() = synchronized(lock) { stopLocked() }

    private fun stopLocked() {
        runCatching { writer?.close() }
        process?.let { p -> runCatching { p.destroy(); if (!p.waitFor(1, TimeUnit.SECONDS)) p.destroyForcibly() } }
        process = null
        writer = null
    }

    private fun ensureProcess(): OutputStreamWriter? {
        process?.takeIf { it.isAlive }?.let { return writer }
        val dir = scriptDir ?: return null
        val script = runCatching {
            Files.createDirectories(dir)
            dir.resolve("aio-controls.ps1").also { Files.writeString(it, SCRIPT, StandardCharsets.UTF_8) }
        }.getOrNull() ?: return null
        val exe = WinEnv.winDir.resolve("System32").resolve("WindowsPowerShell").resolve("v1.0").resolve("powershell.exe")
        val started = runCatching {
            ProcessBuilder(
                if (Files.exists(exe)) exe.toString() else "powershell.exe",
                "-NoLogo", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", script.toString(),
            ).redirectErrorStream(true).start()
        }.getOrNull() ?: return null
        process = started
        writer = OutputStreamWriter(started.outputStream, StandardCharsets.UTF_8)
        Thread({
            runCatching {
                BufferedReader(InputStreamReader(started.inputStream, StandardCharsets.UTF_8)).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.startsWith("NUVIO-")) lines.offer(line)
                    }
                }
            }
            lines.offer("NUVIO-EXIT")
        }, "aio-controls-reader").apply { isDaemon = true }.start()
        return writer
    }

    /**
     * Windows PowerShell 5.1 script. Reads one command per line and answers one line:
     * "NUVIO-OK {json}" or "NUVIO-ERR message". The C# part is the usual Core Audio interop
     * (IMMDeviceEnumerator, IAudioEndpointVolume) plus IPolicyConfig to pick the output.
     */
    private val SCRIPT = """
${'$'}ErrorActionPreference = 'Stop'
try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch { }
${'$'}script:audioReady = ${'$'}false
${'$'}script:radioReady = ${'$'}false

function Initialize-AioAudio {
  if (${'$'}script:audioReady) { return }
  Add-Type -TypeDefinition @'
using System;
using System.Collections.Generic;
using System.Runtime.InteropServices;
namespace AioAudio {
  [StructLayout(LayoutKind.Sequential)] public struct PropertyKey { public Guid fmtid; public int pid; }
  [StructLayout(LayoutKind.Sequential)] public struct PropVariant { public ushort vt; public ushort r1; public ushort r2; public ushort r3; public IntPtr p1; public IntPtr p2; }
  [ComImport, Guid("886d8eeb-8cf2-4446-8d02-cdba1dbdcf99"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
  interface IPropertyStore {
    int GetCount(out int count);
    int GetAt(int index, out PropertyKey key);
    int GetValue(ref PropertyKey key, out PropVariant value);
    int SetValue(ref PropertyKey key, ref PropVariant value);
    int Commit();
  }
  [ComImport, Guid("5CDF2C82-841E-4546-9722-0CF74078229A"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
  interface IAudioEndpointVolume {
    int RegisterControlChangeNotify(IntPtr notify);
    int UnregisterControlChangeNotify(IntPtr notify);
    int GetChannelCount(out int count);
    int SetMasterVolumeLevel(float levelDb, ref Guid context);
    int SetMasterVolumeLevelScalar(float level, ref Guid context);
    int GetMasterVolumeLevel(out float levelDb);
    int GetMasterVolumeLevelScalar(out float level);
    int SetChannelVolumeLevel(int channel, float levelDb, ref Guid context);
    int SetChannelVolumeLevelScalar(int channel, float level, ref Guid context);
    int GetChannelVolumeLevel(int channel, out float levelDb);
    int GetChannelVolumeLevelScalar(int channel, out float level);
    int SetMute([MarshalAs(UnmanagedType.Bool)] bool mute, ref Guid context);
    int GetMute([MarshalAs(UnmanagedType.Bool)] out bool mute);
  }
  [ComImport, Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
  interface IMMDevice {
    int Activate(ref Guid iid, int clsCtx, IntPtr activationParams, [MarshalAs(UnmanagedType.IUnknown)] out object instance);
    int OpenPropertyStore(int access, out IPropertyStore store);
    int GetId([MarshalAs(UnmanagedType.LPWStr)] out string id);
    int GetState(out int state);
  }
  [ComImport, Guid("0BD7A1BE-7A1A-44DB-8397-CC5392387B5E"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
  interface IMMDeviceCollection {
    int GetCount(out int count);
    int Item(int index, out IMMDevice device);
  }
  [ComImport, Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
  interface IMMDeviceEnumerator {
    int EnumAudioEndpoints(int dataFlow, int stateMask, out IMMDeviceCollection devices);
    int GetDefaultAudioEndpoint(int dataFlow, int role, out IMMDevice device);
    int GetDevice([MarshalAs(UnmanagedType.LPWStr)] string id, out IMMDevice device);
    int RegisterEndpointNotificationCallback(IntPtr client);
    int UnregisterEndpointNotificationCallback(IntPtr client);
  }
  [ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")] class MMDeviceEnumeratorObject { }
  [ComImport, Guid("f8679f50-850a-41cf-9c72-430f290290c8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
  interface IPolicyConfig {
    int GetMixFormat(); int GetDeviceFormat(); int ResetDeviceFormat(); int SetDeviceFormat();
    int GetProcessingPeriod(); int SetProcessingPeriod(); int GetShareMode(); int SetShareMode();
    int GetPropertyValue(); int SetPropertyValue();
    int SetDefaultEndpoint([MarshalAs(UnmanagedType.LPWStr)] string id, int role);
    int SetEndpointVisibility();
  }
  [ComImport, Guid("870af99c-171d-4f9e-af0d-e63df40c2bc9")] class PolicyConfigObject { }
  public static class Api {
    [DllImport("ole32.dll")] static extern int PropVariantClear(ref PropVariant value);
    static IMMDeviceEnumerator Enumerator() { return (IMMDeviceEnumerator)(new MMDeviceEnumeratorObject()); }
    static IMMDevice DefaultDevice() {
      IMMDevice device;
      Marshal.ThrowExceptionForHR(Enumerator().GetDefaultAudioEndpoint(0, 1, out device));
      return device;
    }
    static IAudioEndpointVolume Volume() {
      Guid iid = typeof(IAudioEndpointVolume).GUID;
      object instance;
      Marshal.ThrowExceptionForHR(DefaultDevice().Activate(ref iid, 23, IntPtr.Zero, out instance));
      return (IAudioEndpointVolume)instance;
    }
    public static float GetVolume() { float v; Marshal.ThrowExceptionForHR(Volume().GetMasterVolumeLevelScalar(out v)); return v; }
    public static void SetVolume(float v) { Guid g = Guid.Empty; Marshal.ThrowExceptionForHR(Volume().SetMasterVolumeLevelScalar(Math.Max(0f, Math.Min(1f, v)), ref g)); }
    public static bool GetMute() { bool m; Marshal.ThrowExceptionForHR(Volume().GetMute(out m)); return m; }
    public static void SetMute(bool m) { Guid g = Guid.Empty; Marshal.ThrowExceptionForHR(Volume().SetMute(m, ref g)); }
    public static string DefaultId() { string id; Marshal.ThrowExceptionForHR(DefaultDevice().GetId(out id)); return id; }
    static string Name(IMMDevice device) {
      IPropertyStore store;
      if (device.OpenPropertyStore(0, out store) != 0 || store == null) return "";
      PropertyKey key = new PropertyKey();
      key.fmtid = new Guid("a45c254e-df1c-4efd-8020-67d146a850e0");
      key.pid = 14;
      PropVariant value;
      if (store.GetValue(ref key, out value) != 0) return "";
      string name = value.vt == 31 ? Marshal.PtrToStringUni(value.p1) : "";
      PropVariantClear(ref value);
      return name ?? "";
    }
    public static string[] Outputs() {
      IMMDeviceCollection devices;
      Marshal.ThrowExceptionForHR(Enumerator().EnumAudioEndpoints(0, 1, out devices));
      int count;
      Marshal.ThrowExceptionForHR(devices.GetCount(out count));
      List<string> list = new List<string>();
      for (int i = 0; i < count; i++) {
        IMMDevice device;
        if (devices.Item(i, out device) != 0) continue;
        string id;
        if (device.GetId(out id) != 0) continue;
        list.Add(id + "\t" + Name(device));
      }
      return list.ToArray();
    }
    public static void SetDefault(string id) {
      IPolicyConfig policy = (IPolicyConfig)(new PolicyConfigObject());
      for (int role = 0; role < 3; role++) Marshal.ThrowExceptionForHR(policy.SetDefaultEndpoint(id, role));
    }
  }
}
'@
  ${'$'}script:audioReady = ${'$'}true
}

function Get-AioAudio {
  Initialize-AioAudio
  ${'$'}devices = @()
  foreach (${'$'}entry in [AioAudio.Api]::Outputs()) {
    ${'$'}parts = ${'$'}entry.Split([char]9, 2)
    ${'$'}devices += [pscustomobject]@{ id = ${'$'}parts[0]; name = ${'$'}(if (${'$'}parts.Length -gt 1) { ${'$'}parts[1] } else { '' }) }
  }
  [pscustomobject]@{ volume = [double][AioAudio.Api]::GetVolume(); muted = [AioAudio.Api]::GetMute(); current = [AioAudio.Api]::DefaultId(); devices = @(${'$'}devices) }
}
function Set-AioVolume([double]${'$'}level) { Initialize-AioAudio; [AioAudio.Api]::SetVolume([float]${'$'}level); [pscustomobject]@{ ok = ${'$'}true } }
function Set-AioMute([bool]${'$'}muted) { Initialize-AioAudio; [AioAudio.Api]::SetMute(${'$'}muted); [pscustomobject]@{ ok = ${'$'}true } }
function Set-AioOutput([string]${'$'}id) { Initialize-AioAudio; [AioAudio.Api]::SetDefault(${'$'}id); [pscustomobject]@{ ok = ${'$'}true } }

function Initialize-AioRadios {
  if (${'$'}script:radioReady) { return }
  Add-Type -AssemblyName System.Runtime.WindowsRuntime
  ${'$'}script:asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { ${'$'}_.Name -eq 'AsTask' -and ${'$'}_.GetParameters().Count -eq 1 -and ${'$'}_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
  [Windows.Devices.Radios.Radio,Windows.System.Devices,ContentType=WindowsRuntime] | Out-Null
  [Windows.Devices.Radios.RadioAccessStatus,Windows.System.Devices,ContentType=WindowsRuntime] | Out-Null
  [Windows.Devices.Radios.RadioState,Windows.System.Devices,ContentType=WindowsRuntime] | Out-Null
  ${'$'}script:radioReady = ${'$'}true
  Wait-AioAsync ([Windows.Devices.Radios.Radio]::RequestAccessAsync()) ([Windows.Devices.Radios.RadioAccessStatus]) | Out-Null
}
function Wait-AioAsync(${'$'}operation, [Type]${'$'}resultType) {
  ${'$'}task = ${'$'}script:asTask.MakeGenericMethod(${'$'}resultType).Invoke(${'$'}null, @(${'$'}operation))
  ${'$'}task.Wait(-1) | Out-Null
  ${'$'}task.Result
}
function Get-AioRadioList {
  Initialize-AioRadios
  Wait-AioAsync ([Windows.Devices.Radios.Radio]::GetRadiosAsync()) ([System.Collections.Generic.IReadOnlyList[Windows.Devices.Radios.Radio]])
}
function Get-AioRadios {
  ${'$'}list = @()
  foreach (${'$'}radio in (Get-AioRadioList)) { ${'$'}list += [pscustomobject]@{ kind = "${'$'}(${'$'}radio.Kind)"; state = "${'$'}(${'$'}radio.State)"; name = "${'$'}(${'$'}radio.Name)" } }
  [pscustomobject]@{ radios = @(${'$'}list) }
}
function Set-AioRadio([string]${'$'}kind, [string]${'$'}state) {
  ${'$'}radio = Get-AioRadioList | Where-Object { "${'$'}(${'$'}_.Kind)" -eq ${'$'}kind } | Select-Object -First 1
  if (${'$'}radio -eq ${'$'}null) { throw "No radio ${'$'}kind" }
  Wait-AioAsync (${'$'}radio.SetStateAsync(${'$'}state)) ([Windows.Devices.Radios.RadioAccessStatus]) | Out-Null
  Get-AioRadios
}

function Get-AioBrightness {
  ${'$'}b = Get-CimInstance -Namespace root/WMI -ClassName WmiMonitorBrightness -ErrorAction SilentlyContinue | Select-Object -First 1
  if (${'$'}b -eq ${'$'}null) { [pscustomobject]@{ level = -1 } } else { [pscustomobject]@{ level = [int]${'$'}b.CurrentBrightness } }
}
function Set-AioBrightness([int]${'$'}level) {
  ${'$'}m = Get-CimInstance -Namespace root/WMI -ClassName WmiMonitorBrightnessMethods | Select-Object -First 1
  Invoke-CimMethod -InputObject ${'$'}m -MethodName WmiSetBrightness -Arguments @{ Timeout = [uint32]0; Brightness = [byte]${'$'}level } | Out-Null
  Get-AioBrightness
}

while (${'$'}true) {
  ${'$'}line = [Console]::In.ReadLine()
  if (${'$'}line -eq ${'$'}null) { break }
  if (${'$'}line.Trim().Length -eq 0) { continue }
  try {
    ${'$'}result = Invoke-Expression ${'$'}line
    ${'$'}json = ConvertTo-Json -InputObject ${'$'}result -Compress -Depth 5
    # Plain ASCII whatever the console code page: accents travel as \uXXXX escapes.
    ${'$'}json = [regex]::Replace(${'$'}json, '[^\x00-\x7F]', { param(${'$'}m) '\u{0:x4}' -f [int][char]${'$'}m.Value })
    [Console]::Out.WriteLine('NUVIO-OK ' + ${'$'}json)
  } catch {
    [Console]::Out.WriteLine('NUVIO-ERR ' + (${'$'}_.Exception.Message -replace "`r?`n", ' '))
  }
  [Console]::Out.Flush()
}
""".trimIndent()
}
