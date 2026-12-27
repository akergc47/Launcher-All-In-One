// Lo de Windows que usa "Conexiones rapidas" (com.aio.conexiones). Lo compila ayudante.ps1 al arrancar, con el compilador de
// Windows PowerShell 5.1: solo C# 5 (sin "?.", sin "$" y sin "out var") y solo ASCII.
using System;
using System.Collections;
using System.Collections.Concurrent;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.Net.NetworkInformation;
using System.Runtime.InteropServices;
using System.Security;
using System.Text;
using System.Threading;

namespace AioConexiones
{
    /// Un error con un codigo que AIO sabe explicar en espanol.
    public class Falla : Exception { public Falla(string codigo) : base("AIO:" + codigo) { } }

    /// JSON de salida: siempre en una linea y solo ASCII.
    public static class Json
    {
        public static string Escribir(object o) { StringBuilder b = new StringBuilder(); Poner(b, o); return b.ToString(); }

        static void Poner(StringBuilder b, object o)
        {
            // lo que pasa por la tuberia de PowerShell llega envuelto
            while (o != null && o.GetType().FullName == "System.Management.Automation.PSObject") o = o.GetType().GetProperty("BaseObject").GetValue(o, null);
            if (o == null) { b.Append("null"); return; }
            if (o is string) { Cadena(b, (string)o); return; }
            if (o is bool) { b.Append((bool)o ? "true" : "false"); return; }
            if (o is int || o is long || o is uint || o is short || o is byte || o is ushort) { b.Append(Convert.ToString(o, CultureInfo.InvariantCulture)); return; }
            if (o is double || o is float) { b.Append(Convert.ToDouble(o).ToString("0.###", CultureInfo.InvariantCulture)); return; }
            IDictionary d = o as IDictionary;
            if (d != null)
            {
                b.Append('{'); bool uno = false;
                foreach (DictionaryEntry e in d) { if (uno) b.Append(','); uno = true; Cadena(b, e.Key.ToString()); b.Append(':'); Poner(b, e.Value); }
                b.Append('}'); return;
            }
            IEnumerable l = o as IEnumerable;
            if (l != null)
            {
                b.Append('['); bool uno = false;
                foreach (object e in l) { if (uno) b.Append(','); uno = true; Poner(b, e); }
                b.Append(']'); return;
            }
            Cadena(b, o.ToString());
        }

        static void Cadena(StringBuilder b, string s)
        {
            b.Append('"');
            foreach (char c in s)
            {
                if (c == '"' || c == '\\') b.Append('\\').Append(c);
                else if (c < 32 || c > 126) b.Append("\\u").Append(((int)c).ToString("x4"));
                else b.Append(c);
            }
            b.Append('"');
        }
    }

    // ------------------------------------------------------------------ Sonido (Core Audio)

    [ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")] class MMDeviceEnumerator { }
    [ComImport, Guid("870AF99C-171D-4F9E-AF0D-E63DF40C2BC9")] class PolicyConfigClient { }

    [ComImport, Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDeviceEnumerator
    {
        [PreserveSig] int EnumAudioEndpoints(int flujo, int estados, out IMMDeviceCollection lista);
        [PreserveSig] int GetDefaultAudioEndpoint(int flujo, int rol, out IMMDevice d);
        [PreserveSig] int GetDevice([MarshalAs(UnmanagedType.LPWStr)] string id, out IMMDevice d);
    }

    [ComImport, Guid("0BD7A1BE-7A1A-44DB-8397-CC5392387B5E"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDeviceCollection { [PreserveSig] int GetCount(out int n); [PreserveSig] int Item(int i, out IMMDevice d); }

    [ComImport, Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDevice
    {
        [PreserveSig] int Activate(ref Guid iid, int contexto, IntPtr p, [MarshalAs(UnmanagedType.IUnknown)] out object o);
        [PreserveSig] int OpenPropertyStore(int acceso, out IPropertyStore p);
        [PreserveSig] int GetId([MarshalAs(UnmanagedType.LPWStr)] out string id);
        [PreserveSig] int GetState(out int estado);
    }

    [StructLayout(LayoutKind.Sequential)] struct ClaveProp { public Guid G; public int Pid; public ClaveProp(string g, int p) { G = new Guid(g); Pid = p; } }
    [StructLayout(LayoutKind.Sequential)] struct ValorProp { public ushort Vt; public ushort R1, R2, R3; public IntPtr P; public IntPtr P2; }

    [ComImport, Guid("886D8EEB-8CF2-4446-8D02-CDBA1DBDCF99"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IPropertyStore { [PreserveSig] int GetCount(out int n); [PreserveSig] int GetAt(int i, out ClaveProp k); [PreserveSig] int GetValue(ref ClaveProp k, out ValorProp v); }

    [ComImport, Guid("5CDF2C82-841E-4546-9722-0CF74078229A"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioEndpointVolume
    {
        [PreserveSig] int N1(IntPtr p); [PreserveSig] int N2(IntPtr p); [PreserveSig] int GetChannelCount(out int n);
        [PreserveSig] int SetMasterVolumeLevel(float db, ref Guid g);
        [PreserveSig] int SetMasterVolumeLevelScalar(float v, ref Guid g);
        [PreserveSig] int GetMasterVolumeLevel(out float db);
        [PreserveSig] int GetMasterVolumeLevelScalar(out float v);
        [PreserveSig] int N3(int c, float v, ref Guid g); [PreserveSig] int N4(int c, float v, ref Guid g);
        [PreserveSig] int N5(int c, out float v); [PreserveSig] int N6(int c, out float v);
        [PreserveSig] int SetMute([MarshalAs(UnmanagedType.Bool)] bool si, ref Guid g);
        [PreserveSig] int GetMute([MarshalAs(UnmanagedType.Bool)] out bool si);
    }

    [ComImport, Guid("77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionManager2 { [PreserveSig] int N1(IntPtr a, int b, out IntPtr c); [PreserveSig] int N2(IntPtr a, int b, out IntPtr c); [PreserveSig] int GetSessionEnumerator(out IAudioSessionEnumerator e); }

    [ComImport, Guid("E2F5BB11-0570-40CA-ACDD-3AA01277DEE8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionEnumerator { [PreserveSig] int GetCount(out int n); [PreserveSig] int GetSession(int i, [MarshalAs(UnmanagedType.IUnknown)] out object s); }

    [ComImport, Guid("BFB7FF88-7239-4FC9-8FA2-07C950BE9C6D"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionControl2
    {
        [PreserveSig] int GetState(out int estado); // 0 quieta, 1 sonando, 2 terminada
        [PreserveSig] int GetDisplayName([MarshalAs(UnmanagedType.LPWStr)] out string n);
        [PreserveSig] int N1(IntPtr a, IntPtr b); [PreserveSig] int N2(out IntPtr a); [PreserveSig] int N3(IntPtr a, IntPtr b);
        [PreserveSig] int N4(out Guid a); [PreserveSig] int N5(IntPtr a, IntPtr b); [PreserveSig] int N6(IntPtr a); [PreserveSig] int N7(IntPtr a);
        [PreserveSig] int N8(out IntPtr a); [PreserveSig] int N9(out IntPtr a);
        [PreserveSig] int GetProcessId(out int pid);
        [PreserveSig] int IsSystemSoundsSession();
    }

    [ComImport, Guid("87CE5498-68D6-44E5-9215-6DA47EF883D8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface ISimpleAudioVolume
    {
        [PreserveSig] int SetMasterVolume(float v, ref Guid g); [PreserveSig] int GetMasterVolume(out float v);
        [PreserveSig] int SetMute([MarshalAs(UnmanagedType.Bool)] bool si, ref Guid g); [PreserveSig] int GetMute([MarshalAs(UnmanagedType.Bool)] out bool si);
    }

    [ComImport, Guid("F8679F50-850A-41CF-9C72-430F290290C8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IPolicyConfig
    {
        [PreserveSig] int N1(); [PreserveSig] int N2(); [PreserveSig] int N3(); [PreserveSig] int N4(); [PreserveSig] int N5();
        [PreserveSig] int N6(); [PreserveSig] int N7(); [PreserveSig] int N8(); [PreserveSig] int N9(); [PreserveSig] int N10();
        [PreserveSig] int SetDefaultEndpoint([MarshalAs(UnmanagedType.LPWStr)] string id, int rol);
    }

    [ComImport, Guid("2A07407E-6497-4A18-9787-32F79BD0D98F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IDeviceTopology { [PreserveSig] int GetConnectorCount(out int n); [PreserveSig] int GetConnector(int i, out IConnector c); }

    [ComImport, Guid("9C2C4058-23F5-41DE-877A-DF3AF236A09E"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IConnector
    {
        [PreserveSig] int N1(out int a); [PreserveSig] int N2(out int a); [PreserveSig] int N3(IntPtr a); [PreserveSig] int N4();
        [PreserveSig] int N5(out int a); [PreserveSig] int N6(out IntPtr a); [PreserveSig] int N7(out IntPtr a);
        [PreserveSig] int GetDeviceIdConnectedTo([MarshalAs(UnmanagedType.LPWStr)] out string id);
    }

    [StructLayout(LayoutKind.Sequential)] struct KsPropiedad { public Guid Conjunto; public int Id; public int Banderas; }

    [ComImport, Guid("28F54685-06FD-11D2-B27A-00A0C9223196"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IKsControl { [PreserveSig] int KsProperty(ref KsPropiedad p, int largo, IntPtr datos, int largoDatos, out int leidos); }

    public static class Sonido
    {
        const int Activos = 1, Desenchufados = 8;
        [DllImport("ole32.dll")] static extern int PropVariantClear(ref ValorProp v);

        static IMMDeviceEnumerator Lista() { return (IMMDeviceEnumerator)new MMDeviceEnumerator(); }

        static T Activar<T>(IMMDevice d) where T : class
        {
            Guid g = typeof(T).GUID; object o;
            return d.Activate(ref g, 23, IntPtr.Zero, out o) == 0 ? o as T : null;
        }

        static object Propiedad(IMMDevice d, ClaveProp k)
        {
            IPropertyStore p; ValorProp v;
            if (d.OpenPropertyStore(0, out p) != 0 || p.GetValue(ref k, out v) != 0) return null;
            object r = null;
            if (v.Vt == 31 && v.P != IntPtr.Zero) r = Marshal.PtrToStringUni(v.P);
            else if (v.Vt == 72 && v.P != IntPtr.Zero) r = (Guid)Marshal.PtrToStructure(v.P, typeof(Guid));
            PropVariantClear(ref v);
            return r;
        }

        static IMMDevice Predeterminado(int flujo) { IMMDevice d; return Lista().GetDefaultAudioEndpoint(flujo, 1, out d) == 0 ? d : null; }

        static List<object> Dispositivos(int flujo)
        {
            List<object> r = new List<object>();
            string actual = null; IMMDevice p = Predeterminado(flujo);
            if (p != null) p.GetId(out actual);
            IMMDeviceCollection c; int n;
            if (Lista().EnumAudioEndpoints(flujo, Activos, out c) != 0) return r;
            c.GetCount(out n);
            for (int i = 0; i < n; i++)
            {
                IMMDevice d; string id;
                if (c.Item(i, out d) != 0 || d.GetId(out id) != 0) continue;
                Hashtable h = new Hashtable();
                h["id"] = id; h["actual"] = id == actual;
                h["nombre"] = Propiedad(d, new ClaveProp("a45c254e-df1c-4efd-8020-67d146a850e0", 14)) as string;
                r.Add(h);
            }
            return r;
        }

        class Sesion { public ISimpleAudioVolume V; public string Nombre; public bool Sonando; }

        static readonly Dictionary<int, string> nombres = new Dictionary<int, string>();
        static string NombreDe(int pid)
        {
            string n;
            if (nombres.TryGetValue(pid, out n)) return n;
            try
            {
                using (Process p = Process.GetProcessById(pid))
                {
                    n = p.ProcessName;
                    try { string d = p.MainModule.FileVersionInfo.FileDescription; if (!string.IsNullOrEmpty(d) && d.Trim().Length > 0) n = d.Trim(); } catch (Exception) { }
                }
            }
            catch (Exception) { return null; }
            if (nombres.Count > 300) nombres.Clear();
            nombres[pid] = n; return n;
        }

        static List<Sesion> Sesiones()
        {
            List<Sesion> r = new List<Sesion>();
            IMMDevice d = Predeterminado(0); if (d == null) return r;
            IAudioSessionManager2 m = Activar<IAudioSessionManager2>(d); IAudioSessionEnumerator e; int n;
            if (m == null || m.GetSessionEnumerator(out e) != 0) return r;
            e.GetCount(out n);
            for (int i = 0; i < n; i++)
            {
                object o; if (e.GetSession(i, out o) != 0) continue;
                IAudioSessionControl2 c = o as IAudioSessionControl2; ISimpleAudioVolume v = o as ISimpleAudioVolume;
                int estado, pid; if (c == null || v == null) continue;
                c.GetState(out estado); if (estado == 2) continue;
                // la de los sonidos de Windows no es de ninguna aplicacion
                bool sistema = c.IsSystemSoundsSession() == 0;
                c.GetProcessId(out pid);
                string nombre = sistema ? "" : NombreDe(pid);
                if (nombre != null) r.Add(new Sesion { V = v, Nombre = nombre, Sonando = estado == 1 });
            }
            return r;
        }

        public static object Leer()
        {
            Hashtable h = new Hashtable();
            IMMDevice d = Predeterminado(0);
            h["salidas"] = Dispositivos(0); h["entradas"] = Dispositivos(1);
            if (d == null) return h;
            IAudioEndpointVolume v = Activar<IAudioEndpointVolume>(d); float x; bool m;
            if (v != null && v.GetMasterVolumeLevelScalar(out x) == 0) { v.GetMute(out m); h["volumen"] = (int)Math.Round(x * 100); h["silencio"] = m; }
            Dictionary<string, Hashtable> apps = new Dictionary<string, Hashtable>(); List<object> lista = new List<object>();
            foreach (Sesion s in Sesiones())
            {
                float y; bool q; s.V.GetMasterVolume(out y); s.V.GetMute(out q);
                Hashtable a;
                if (apps.TryGetValue(s.Nombre, out a)) { if (s.Sonando) a["sonando"] = true; continue; }
                a = new Hashtable(); a["nombre"] = s.Nombre; a["volumen"] = (int)Math.Round(y * 100); a["silencio"] = q; a["sonando"] = s.Sonando;
                apps[s.Nombre] = a; lista.Add(a);
            }
            h["apps"] = lista;
            return h;
        }

        public static void Volumen(int n)
        {
            IMMDevice d = Predeterminado(0); IAudioEndpointVolume v = d == null ? null : Activar<IAudioEndpointVolume>(d); Guid g = Guid.Empty;
            if (v == null || v.SetMasterVolumeLevelScalar(Math.Max(0, Math.Min(100, n)) / 100f, ref g) < 0) throw new Falla("sin_sonido");
        }

        public static void Silencio(bool si)
        {
            IMMDevice d = Predeterminado(0); IAudioEndpointVolume v = d == null ? null : Activar<IAudioEndpointVolume>(d); Guid g = Guid.Empty;
            if (v == null || v.SetMute(si, ref g) < 0) throw new Falla("sin_sonido");
        }

        public static void App(string nombre, int volumen, bool silencio)
        {
            Guid g = Guid.Empty; bool hecho = false;
            foreach (Sesion s in Sesiones()) if (s.Nombre == nombre) { s.V.SetMasterVolume(Math.Max(0, Math.Min(100, volumen)) / 100f, ref g); s.V.SetMute(silencio, ref g); hecho = true; }
            if (!hecho) throw new Falla("app_cerrada");
        }

        public static void Elegir(string id)
        {
            IMMDevice d; if (Lista().GetDevice(id, out d) != 0) throw new Falla("no_esta");
            IPolicyConfig p = (IPolicyConfig)new PolicyConfigClient();
            // para todo: sonidos, multimedia y llamadas
            for (int rol = 0; rol < 3; rol++) if (p.SetDefaultEndpoint(id, rol) != 0) throw new Falla("no_se_pudo");
        }

        /// Los aparatos de sonido Bluetooth se conectan y se sueltan pidiendoselo a su controlador de audio (lo mismo que el boton
        /// "Conectar" de Windows). Devuelve cuantos lo recibieron; 0: este dispositivo no es de sonido.
        public static int Bluetooth(string contenedor, string direccion, bool conectar)
        {
            Guid buscado; Guid.TryParse(contenedor, out buscado);
            string mac = (direccion ?? "").Replace(":", "").ToLowerInvariant();
            List<IKsControl> controles = new List<IKsControl>(); List<string> vistos = new List<string>();
            IMMDeviceEnumerator en = Lista(); IMMDeviceCollection c; int n;
            if (en.EnumAudioEndpoints(2, Activos | Desenchufados, out c) != 0) return 0;
            c.GetCount(out n);
            for (int i = 0; i < n; i++)
            {
                IMMDevice d; IConnector k; string id;
                if (c.Item(i, out d) != 0) continue;
                IDeviceTopology t = Activar<IDeviceTopology>(d);
                if (t == null || t.GetConnector(0, out k) != 0 || k.GetDeviceIdConnectedTo(out id) != 0 || id == null) continue;
                string bajo = id.ToLowerInvariant();
                if (bajo.IndexOf("bth") < 0 || vistos.Contains(bajo)) continue;
                object cont = Propiedad(d, new ClaveProp("8c7ed206-3f8a-4827-b3ab-ae9e1faefc6c", 2));
                bool es = (cont is Guid && buscado != Guid.Empty && (Guid)cont == buscado) || (mac.Length == 12 && bajo.IndexOf(mac) >= 0);
                IMMDevice filtro; if (!es || en.GetDevice(id, out filtro) != 0) continue;
                IKsControl ks = Activar<IKsControl>(filtro);
                if (ks != null) { controles.Add(ks); vistos.Add(bajo); }
            }
            if (controles.Count == 0) return 0;
            // tarda lo que tarde el dispositivo en contestar: aparte, para no detener lo demas
            Thread h = new Thread(delegate()
            {
                foreach (IKsControl ks in controles) try
                {
                    KsPropiedad p = new KsPropiedad(); int leidos;
                    p.Conjunto = new Guid("7FA06C40-B8F6-4C7E-8556-E8C33A12E54D"); p.Id = conectar ? 0 : 1; p.Banderas = 1;
                    ks.KsProperty(ref p, Marshal.SizeOf(typeof(KsPropiedad)), IntPtr.Zero, 0, out leidos);
                }
                catch (Exception) { }
            });
            h.IsBackground = true; h.SetApartmentState(ApartmentState.MTA); h.Start();
            return controles.Count;
        }
    }

    // ------------------------------------------------------------------ Bluetooth

    /// Recibe los avisos de los objetos de Windows Runtime (buscar dispositivos, emparejar) sin depender de sus tipos al compilar.
    public class Avisos
    {
        public readonly ConcurrentQueue<object[]> Cola = new ConcurrentQueue<object[]>();
        readonly string nombre;
        Avisos(string n) { nombre = n; }
        public void Recibir(object quien, object que) { Cola.Enqueue(new object[] { nombre, que }); }

        public static Avisos Unir(Type tipo, object objeto, string evento)
        {
            Avisos a = new Avisos(evento);
            System.Reflection.EventInfo e = tipo.GetEvent(evento);
            Delegate d = Delegate.CreateDelegate(e.EventHandlerType, a, typeof(Avisos).GetMethod("Recibir"));
            e.GetAddMethod().Invoke(objeto, new object[] { d });
            return a;
        }

        /// Una propiedad de un DeviceInformation (null: no la trae).
        public static object Propiedad(object mapa, string clave)
        {
            IEnumerable<KeyValuePair<string, object>> m = mapa as IEnumerable<KeyValuePair<string, object>>;
            if (m != null) foreach (KeyValuePair<string, object> p in m) if (p.Key == clave) return p.Value;
            return null;
        }
    }

    /// Un emparejamiento en marcha: contesta solo lo que no compromete nada; el PIN lo confirma el usuario en AIO.
    public class Emparejar
    {
        object pedido, aplazado; Type tipo;
        public string Pregunta = ""; public string Pin = "";
        public void Recibir(object quien, object args)
        {
            try
            {
                Type t = args.GetType();
                string clase = Convert.ToString(t.GetProperty("PairingKind").GetValue(args, null));
                string pin = t.GetProperty("Pin").GetValue(args, null) as string;
                if (clase == "ConfirmOnly") { t.GetMethod("Accept", Type.EmptyTypes).Invoke(args, null); return; }
                if (clase == "DisplayPin") { Pin = pin; Pregunta = "escribir"; t.GetMethod("Accept", Type.EmptyTypes).Invoke(args, null); return; }
                // se queda esperando la respuesta
                object a = t.GetMethod("GetDeferral").Invoke(args, null);
                lock (this) { pedido = args; aplazado = a; tipo = t; Pin = pin; Pregunta = clase == "ProvidePin" ? "pedir" : "confirmar"; }
            }
            catch (Exception) { Pregunta = "error"; }
        }

        public static Emparejar Unir(Type t, object personalizado)
        {
            Emparejar x = new Emparejar();
            System.Reflection.EventInfo e = t.GetEvent("PairingRequested");
            Delegate d = Delegate.CreateDelegate(e.EventHandlerType, x, typeof(Emparejar).GetMethod("Recibir"));
            e.GetAddMethod().Invoke(personalizado, new object[] { d });
            return x;
        }

        public void Responder(bool si, string pin)
        {
            lock (this)
            {
                if (aplazado == null) return;
                try
                {
                    if (si && string.IsNullOrEmpty(pin)) tipo.GetMethod("Accept", Type.EmptyTypes).Invoke(pedido, null);
                    else if (si) tipo.GetMethod("Accept", new Type[] { typeof(string) }).Invoke(pedido, new object[] { pin });
                }
                finally { object a = aplazado; aplazado = null; Pregunta = ""; Pin = ""; a.GetType().GetMethod("Complete").Invoke(a, null); }
            }
        }
    }

    public static class Bt
    {
        [StructLayout(LayoutKind.Sequential)] struct Buscar { public int Tamano; }
        [DllImport("bthprops.cpl", SetLastError = true)] static extern IntPtr BluetoothFindFirstRadio(ref Buscar p, out IntPtr radio);
        [DllImport("bthprops.cpl", SetLastError = true)] static extern bool BluetoothFindNextRadio(IntPtr busca, out IntPtr radio);
        [DllImport("bthprops.cpl")] static extern bool BluetoothFindRadioClose(IntPtr busca);
        [DllImport("kernel32.dll")] static extern bool CloseHandle(IntPtr h);
        [DllImport("kernel32.dll", SetLastError = true)]
        static extern bool DeviceIoControl(IntPtr h, uint codigo, ref long entra, int largo, IntPtr sale, int largoSale, out int leidos, IntPtr o);

        /// Corta el enlace de un dispositivo clasico (control, teclado...). Sigue emparejado.
        public static bool Soltar(string direccion)
        {
            long mac; if (!long.TryParse((direccion ?? "").Replace(":", ""), NumberStyles.HexNumber, CultureInfo.InvariantCulture, out mac)) return false;
            Buscar b = new Buscar(); b.Tamano = 4; IntPtr radio; bool hecho = false;
            IntPtr f = BluetoothFindFirstRadio(ref b, out radio);
            if (f == IntPtr.Zero) return false;
            do { int n; if (DeviceIoControl(radio, 0x41000C, ref mac, 8, IntPtr.Zero, 0, out n, IntPtr.Zero)) hecho = true; CloseHandle(radio); }
            while (BluetoothFindNextRadio(f, out radio));
            BluetoothFindRadioClose(f);
            return hecho;
        }
    }

    // ------------------------------------------------------------------ Wi-Fi (wlanapi)

    public static class Wifi
    {
        delegate void Aviso(ref Notificacion n, IntPtr c);
        [StructLayout(LayoutKind.Sequential)] struct Notificacion { public int Origen; public int Codigo; public Guid Interfaz; public int Largo; public IntPtr Datos; }
        [StructLayout(LayoutKind.Sequential)] struct Conexion { public int Modo; public IntPtr Perfil; public IntPtr Ssid; public IntPtr Bssid; public int Tipo; public int Banderas; }

        [DllImport("wlanapi.dll")] static extern int WlanOpenHandle(int version, IntPtr r, out int acordada, out IntPtr h);
        [DllImport("wlanapi.dll")] static extern int WlanEnumInterfaces(IntPtr h, IntPtr r, out IntPtr lista);
        [DllImport("wlanapi.dll")] static extern int WlanGetAvailableNetworkList(IntPtr h, ref Guid i, int banderas, IntPtr r, out IntPtr lista);
        [DllImport("wlanapi.dll")] static extern int WlanGetProfileList(IntPtr h, ref Guid i, IntPtr r, out IntPtr lista);
        [DllImport("wlanapi.dll")] static extern int WlanQueryInterface(IntPtr h, ref Guid i, int que, IntPtr r, out int largo, out IntPtr datos, IntPtr tipo);
        [DllImport("wlanapi.dll")] static extern int WlanScan(IntPtr h, ref Guid i, IntPtr a, IntPtr b, IntPtr c);
        [DllImport("wlanapi.dll")] static extern int WlanConnect(IntPtr h, ref Guid i, ref Conexion c, IntPtr r);
        [DllImport("wlanapi.dll")] static extern int WlanDisconnect(IntPtr h, ref Guid i, IntPtr r);
        [DllImport("wlanapi.dll", CharSet = CharSet.Unicode)] static extern int WlanDeleteProfile(IntPtr h, ref Guid i, string nombre, IntPtr r);
        [DllImport("wlanapi.dll", CharSet = CharSet.Unicode)] static extern int WlanSetProfile(IntPtr h, ref Guid i, int banderas, string xml, string seguridad, bool encima, IntPtr r, out int motivo);
        [DllImport("wlanapi.dll")] static extern int WlanRegisterNotification(IntPtr h, int origen, bool sinRepetir, Aviso f, IntPtr c, IntPtr r, IntPtr antes);
        [DllImport("wlanapi.dll")] static extern void WlanFreeMemory(IntPtr p);

        static IntPtr mano = IntPtr.Zero; static readonly Aviso alAvisar = Recibir;
        /// Como va lo ultimo que se pidio conectar: "", "corriendo", "lista" o "error", y el motivo de Windows.
        static volatile string estado = ""; static int motivo; static string nuevo;

        static IntPtr Mano()
        {
            if (mano != IntPtr.Zero) return mano;
            int v; int e;
            try { e = WlanOpenHandle(2, IntPtr.Zero, out v, out mano); } catch (DllNotFoundException) { throw new Falla("sin_wifi"); }
            if (e != 0) { mano = IntPtr.Zero; throw new Falla(e == 1062 ? "servicio_wifi" : "sin_wifi"); }
            WlanRegisterNotification(mano, 8, false, alAvisar, IntPtr.Zero, IntPtr.Zero, IntPtr.Zero);
            return mano;
        }

        static void Recibir(ref Notificacion n, IntPtr c)
        {
            // 10: termino de conectar (bien o mal); 11: fallo un intento. El motivo va en 560
            if (estado != "corriendo" || (n.Codigo != 10 && n.Codigo != 11) || n.Datos == IntPtr.Zero || n.Largo < 564) return;
            int m = Marshal.ReadInt32(n.Datos, 560);
            if (n.Codigo == 10 && m == 0) estado = "lista"; else { motivo = m; estado = "error"; }
        }

        static bool Interfaz(out Guid g, out int como)
        {
            g = Guid.Empty; como = 0; IntPtr l;
            if (WlanEnumInterfaces(Mano(), IntPtr.Zero, out l) != 0) return false;
            try
            {
                int n = Marshal.ReadInt32(l); if (n <= 0) return false;
                // con varias tarjetas, la que este conectada; si no, la primera
                for (int i = n - 1; i >= 0; i--)
                {
                    IntPtr p = new IntPtr(l.ToInt64() + 8 + 532 * i); int e = Marshal.ReadInt32(p, 528);
                    if (como != 1 || e == 1) { g = (Guid)Marshal.PtrToStructure(p, typeof(Guid)); como = e; }
                }
                return true;
            }
            finally { WlanFreeMemory(l); }
        }

        static Guid Tarjeta() { Guid g; int e; if (!Interfaz(out g, out e)) throw new Falla("sin_wifi"); return g; }

        static string Ssid(IntPtr p, int largo, out string hex)
        {
            byte[] b = new byte[Math.Max(0, Math.Min(32, largo))]; Marshal.Copy(p, b, 0, b.Length);
            hex = BitConverter.ToString(b).Replace("-", "");
            try { return new UTF8Encoding(false, true).GetString(b); } catch (ArgumentException) { return Encoding.GetEncoding("iso-8859-1").GetString(b); }
        }

        static string Fijo(IntPtr p, int letras) { string s = Marshal.PtrToStringUni(p, letras); int f = s.IndexOf('\0'); return f < 0 ? s : s.Substring(0, f); }

        public static object Leer()
        {
            Hashtable h = new Hashtable(); Guid g; int como;
            if (!Interfaz(out g, out como)) throw new Falla("sin_wifi");
            IntPtr l; int largo;
            h["estado"] = como;
            if (como == 1)
            {
                int e = WlanQueryInterface(mano, ref g, 7, IntPtr.Zero, out largo, out l, IntPtr.Zero);
                if (e == 0)
                {
                    string hex; Hashtable a = new Hashtable();
                    a["perfil"] = Fijo(new IntPtr(l.ToInt64() + 8), 256);
                    a["ssid"] = Ssid(new IntPtr(l.ToInt64() + 524), Marshal.ReadInt32(l, 520), out hex); a["hex"] = hex;
                    a["senal"] = Marshal.ReadInt32(l, 576); a["bajada"] = Marshal.ReadInt32(l, 580);
                    h["actual"] = a; WlanFreeMemory(l);
                }
                else if (e == 5) h["ubicacion"] = false;
            }
            List<object> redes = new List<object>();
            int r = WlanGetAvailableNetworkList(mano, ref g, 0, IntPtr.Zero, out l);
            if (r == 5) h["ubicacion"] = false; // Windows 11 24H2: sin permiso de ubicacion no deja ver las redes
            else if (r == 0)
            {
                int n = Marshal.ReadInt32(l);
                for (int i = 0; i < n; i++)
                {
                    IntPtr p = new IntPtr(l.ToInt64() + 8 + 628L * i); string hex; Hashtable a = new Hashtable();
                    a["perfil"] = Fijo(p, 256); a["ssid"] = Ssid(new IntPtr(p.ToInt64() + 516), Marshal.ReadInt32(p, 512), out hex); a["hex"] = hex;
                    a["senal"] = Marshal.ReadInt32(p, 604); a["autenticacion"] = Marshal.ReadInt32(p, 612); a["cifrado"] = Marshal.ReadInt32(p, 616);
                    int b = Marshal.ReadInt32(p, 620); a["conectada"] = (b & 1) != 0; a["guardada"] = (b & 2) != 0;
                    redes.Add(a);
                }
                WlanFreeMemory(l);
            }
            h["redes"] = redes;
            List<object> perfiles = new List<object>();
            if (WlanGetProfileList(mano, ref g, IntPtr.Zero, out l) == 0)
            {
                int n = Marshal.ReadInt32(l);
                for (int i = 0; i < n; i++) perfiles.Add(Fijo(new IntPtr(l.ToInt64() + 8 + 516L * i), 256));
                WlanFreeMemory(l);
            }
            h["perfiles"] = perfiles;
            return h;
        }

        public static void Buscar() { Guid g = Tarjeta(); WlanScan(mano, ref g, IntPtr.Zero, IntPtr.Zero, IntPtr.Zero); }

        public static void Desconectar() { Guid g = Tarjeta(); if (WlanDisconnect(mano, ref g, IntPtr.Zero) != 0) throw new Falla("no_se_pudo"); }

        public static void Olvidar(string perfil)
        {
            Guid g = Tarjeta(); int e = WlanDeleteProfile(mano, ref g, perfil, IntPtr.Zero);
            if (e != 0) throw new Falla(e == 5 ? "permiso" : e == 1168 ? "no_esta" : "no_se_pudo");
        }

        /// El perfil de una red nueva. La clave solo existe en la memoria: de aqui pasa a Windows, que la guarda cifrada.
        public static string Perfil(string ssid, string hex, string seguridad, string clave)
        {
            string aut, cif = "AES";
            switch (seguridad)
            {
                case "abierta": aut = "open"; cif = "none"; break;
                case "owe": aut = "OWE"; break;
                case "wpa": aut = "WPAPSK"; break;
                case "wpa-tkip": aut = "WPAPSK"; cif = "TKIP"; break;
                case "wpa2": aut = "WPA2PSK"; break;
                case "wpa2-tkip": aut = "WPA2PSK"; cif = "TKIP"; break;
                case "wpa3": aut = "WPA3SAE"; break;
                default: throw new Falla("seguridad");
            }
            StringBuilder b = new StringBuilder("<?xml version=\"1.0\"?><WLANProfile xmlns=\"http://www.microsoft.com/networking/WLAN/profile/v1\"><name>");
            b.Append(SecurityElement.Escape(ssid)).Append("</name><SSIDConfig><SSID><hex>").Append(hex).Append("</hex></SSID></SSIDConfig>");
            b.Append("<connectionType>ESS</connectionType><connectionMode>auto</connectionMode><MSM><security><authEncryption><authentication>").Append(aut);
            b.Append("</authentication><encryption>").Append(cif).Append("</encryption><useOneX>false</useOneX></authEncryption>");
            if (aut != "open" && aut != "OWE")
                b.Append("<sharedKey><keyType>").Append(clave.Length == 64 ? "networkKey" : "passPhrase").Append("</keyType><protected>false</protected><keyMaterial>")
                    .Append(SecurityElement.Escape(clave)).Append("</keyMaterial></sharedKey>");
            return b.Append("</security></MSM></WLANProfile>").ToString();
        }

        public static void Conectar(string perfil)
        {
            Guid g = Tarjeta(); Conexion c = new Conexion(); c.Tipo = 1; c.Perfil = Marshal.StringToHGlobalUni(perfil);
            motivo = 0; estado = "corriendo";
            try { int e = WlanConnect(mano, ref g, ref c, IntPtr.Zero); if (e != 0) { estado = ""; throw new Falla(e == 5 ? "permiso" : e == 1168 ? "no_esta" : "no_se_pudo"); } }
            finally { Marshal.FreeHGlobal(c.Perfil); }
        }

        public static void ConectarNueva(string ssid, string hex, string seguridad, string clave)
        {
            Guid g = Tarjeta(); int m; string xml = Perfil(ssid, hex, seguridad, clave);
            int e = WlanSetProfile(mano, ref g, 0, xml, null, true, IntPtr.Zero, out m);
            // sin permiso para guardarla para todos los usuarios: solo para este
            if (e == 5) e = WlanSetProfile(mano, ref g, 2, xml, null, true, IntPtr.Zero, out m);
            if (e != 0) throw new Falla(e == 5 ? "permiso" : "perfil");
            nuevo = ssid; Conectar(ssid);
        }

        public static object Conexion_()
        {
            Hashtable h = new Hashtable(); h["estado"] = estado; h["motivo"] = motivo; h["nueva"] = nuevo != null;
            if (estado == "lista") nuevo = null;
            return h;
        }

        /// No conecto: si era una red nueva, su perfil (con la clave equivocada) no se queda.
        public static void Rendirse() { string n = nuevo; nuevo = null; estado = ""; if (n != null) try { Olvidar(n); } catch (Falla) { } }
    }

    // ------------------------------------------------------------------ Monitores

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    public struct Modo
    {
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 32)] public string Dispositivo;
        public short Version, Controlador, Tamano, Extra; public int Campos, X, Y, Orientacion, Fijo;
        public short Color, Duplex, YRes, Tt, Colacion;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 32)] public string Forma;
        public short Pulgada; public int Bits, Ancho, Alto, Banderas, Hz, A1, A2, A3, A4, A5, A6, A7, A8;
    }

    public static class Pantallas
    {
        [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
        struct Tarjeta
        {
            public int Tamano;
            [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 32)] public string Nombre;
            [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 128)] public string Texto;
            public int Banderas;
            [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 128)] public string Id;
            [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 128)] public string Clave;
        }
        [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern bool EnumDisplayDevicesW(string d, int i, ref Tarjeta t, int banderas);
        [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern bool EnumDisplaySettingsW(string d, int i, ref Modo m);
        [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern int ChangeDisplaySettingsExW(string d, ref Modo m, IntPtr v, int banderas, IntPtr p);
        [DllImport("user32.dll", CharSet = CharSet.Unicode, EntryPoint = "ChangeDisplaySettingsExW")] static extern int Aplicar(string d, IntPtr m, IntPtr v, int banderas, IntPtr p);
        [DllImport("user32.dll")] static extern int SetDisplayConfig(int a, IntPtr b, int c, IntPtr d, int banderas);
        [DllImport("user32.dll")] static extern int GetDisplayConfigBufferSizes(int banderas, out int rutas, out int modos);
        [DllImport("user32.dll")] static extern int QueryDisplayConfig(int banderas, ref int rutas, IntPtr r, ref int modos, IntPtr m, IntPtr topologia);
        [DllImport("user32.dll")] static extern int DisplayConfigGetDeviceInfo(IntPtr p);

        static Modo Nuevo() { Modo m = new Modo(); m.Tamano = (short)Marshal.SizeOf(typeof(Modo)); return m; }

        /// Lo que dice Windows de cada pantalla: su nombre comercial y si es la integrada. Clave: \\.\DISPLAY1.
        static Dictionary<string, Hashtable> Nombres(out int proyeccion)
        {
            Dictionary<string, Hashtable> res = new Dictionary<string, Hashtable>(); proyeccion = 0;
            foreach (int que in new int[] { 4, 2 }) // 4: la proyeccion guardada; 2: solo las encendidas
            {
                int nr, nm; if (GetDisplayConfigBufferSizes(que, out nr, out nm) != 0 || nr <= 0) continue;
                IntPtr r = Marshal.AllocHGlobal(72 * nr), m = Marshal.AllocHGlobal(64 * Math.Max(1, nm)), t = Marshal.AllocHGlobal(4), q = Marshal.AllocHGlobal(420);
                try
                {
                    Marshal.WriteInt32(t, 0);
                    if (QueryDisplayConfig(que, ref nr, r, ref nm, m, que == 4 ? t : IntPtr.Zero) != 0) continue;
                    if (que == 4) { proyeccion = Marshal.ReadInt32(t); continue; }
                    for (int i = 0; i < nr; i++)
                    {
                        long ruta = r.ToInt64() + 72 * i;
                        string gdi = Pedir(q, 1, 84, new IntPtr(ruta), 0, 8) ? Marshal.PtrToStringUni(new IntPtr(q.ToInt64() + 20)) : null;
                        if (gdi == null || !Pedir(q, 2, 420, new IntPtr(ruta), 20, 28)) continue;
                        int salida = Marshal.ReadInt32(q, 24); Hashtable h = new Hashtable();
                        h["nombre"] = Marshal.PtrToStringUni(new IntPtr(q.ToInt64() + 36));
                        h["integrada"] = salida == unchecked((int)0x80000000) || salida == 11 || salida == 6 || salida == 13;
                        // en duplicado, dos monitores comparten la misma imagen
                        Hashtable ya; if (res.TryGetValue(gdi, out ya)) { ya["nombre"] = ya["nombre"] + " + " + h["nombre"]; if ((bool)h["integrada"]) ya["integrada"] = true; } else res[gdi] = h;
                    }
                }
                finally { Marshal.FreeHGlobal(r); Marshal.FreeHGlobal(m); Marshal.FreeHGlobal(t); Marshal.FreeHGlobal(q); }
            }
            return res;
        }

        static bool Pedir(IntPtr q, int tipo, int largo, IntPtr ruta, int adaptador, int id)
        {
            for (int i = 0; i < largo; i += 4) Marshal.WriteInt32(q, i, 0);
            Marshal.WriteInt32(q, 0, tipo); Marshal.WriteInt32(q, 4, largo);
            Marshal.WriteInt64(q, 8, Marshal.ReadInt64(ruta, adaptador)); Marshal.WriteInt32(q, 16, Marshal.ReadInt32(ruta, id));
            return DisplayConfigGetDeviceInfo(q) == 0;
        }

        static List<Tarjeta> Encendidas()
        {
            List<Tarjeta> r = new List<Tarjeta>();
            for (int i = 0; ; i++)
            {
                Tarjeta t = new Tarjeta(); t.Tamano = Marshal.SizeOf(typeof(Tarjeta));
                if (!EnumDisplayDevicesW(null, i, ref t, 0)) return r;
                if ((t.Banderas & 1) != 0) r.Add(t);
            }
        }

        public static object Leer()
        {
            int proyeccion; Dictionary<string, Hashtable> nombres = Nombres(out proyeccion);
            List<object> lista = new List<object>();
            foreach (Tarjeta t in Encendidas())
            {
                Modo a = Nuevo(); if (!EnumDisplaySettingsW(t.Nombre, -1, ref a)) continue;
                Hashtable h = new Hashtable(), n; h["id"] = t.Nombre; h["principal"] = (t.Banderas & 4) != 0;
                if (nombres.TryGetValue(t.Nombre, out n)) { h["nombre"] = n["nombre"]; h["integrada"] = n["integrada"]; }
                h["ancho"] = a.Ancho; h["alto"] = a.Alto; h["hz"] = a.Hz;
                List<string> modos = new List<string>(); Modo m = Nuevo();
                for (int i = 0; EnumDisplaySettingsW(t.Nombre, i, ref m); i++)
                {
                    // entrelazados y con otra cantidad de colores, no
                    if (m.Bits != a.Bits || (m.Banderas & 2) != 0) continue;
                    string s = m.Ancho + "x" + m.Alto + "@" + m.Hz; if (!modos.Contains(s)) modos.Add(s);
                }
                h["modos"] = modos; lista.Add(h);
            }
            Hashtable r = new Hashtable(); r["proyeccion"] = proyeccion; r["monitores"] = lista; return r;
        }

        /// guardar: false lo pone sin anotarlo en Windows (se puede deshacer); true lo deja puesto para siempre.
        public static void Poner(string id, int ancho, int alto, int hz, bool guardar)
        {
            Modo m = Nuevo(); if (!EnumDisplaySettingsW(id, -1, ref m)) throw new Falla("no_esta");
            m.Campos = 0x80000 | 0x100000 | 0x400000; m.Ancho = ancho; m.Alto = alto; m.Hz = hz;
            if (ChangeDisplaySettingsExW(id, ref m, IntPtr.Zero, 2, IntPtr.Zero) != 0) throw new Falla("modo");
            int e = ChangeDisplaySettingsExW(id, ref m, IntPtr.Zero, guardar ? 1 : 0, IntPtr.Zero);
            if (e != 0) throw new Falla(e == 1 ? "reiniciar" : "modo");
        }

        public static void Principal(string id)
        {
            Modo n = Nuevo(); if (!EnumDisplaySettingsW(id, -1, ref n)) throw new Falla("no_esta");
            int x = n.X, y = n.Y;
            // el principal siempre esta en 0,0: los demas se corren lo mismo
            foreach (Tarjeta t in Encendidas())
            {
                Modo m = Nuevo(); if (!EnumDisplaySettingsW(t.Nombre, -1, ref m)) continue;
                m.Campos = 0x20; m.X -= x; m.Y -= y;
                if (ChangeDisplaySettingsExW(t.Nombre, ref m, IntPtr.Zero, 1 | 0x10000000 | (t.Nombre == id ? 0x10 : 0), IntPtr.Zero) != 0) throw new Falla("no_se_pudo");
            }
            if (Aplicar(null, IntPtr.Zero, IntPtr.Zero, 0, IntPtr.Zero) != 0) throw new Falla("no_se_pudo");
        }

        /// 1 solo la PC, 2 duplicar, 4 extender, 8 solo la segunda (lo mismo que Windows + P).
        public static void Proyectar(int que)
        {
            if (que != 1 && que != 2 && que != 4 && que != 8) throw new Falla("modo");
            if (SetDisplayConfig(0, IntPtr.Zero, 0, IntPtr.Zero, 0x80 | que) != 0) throw new Falla("un_monitor");
        }
    }

    // ------------------------------------------------------------------ Brillo de monitores externos (DDC/CI)

    public static class Ddc
    {
        delegate bool PorMonitor(IntPtr m, IntPtr dc, IntPtr r, IntPtr d);
        [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)] struct Fisico { public IntPtr H; [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 128)] public string Nombre; }
        [DllImport("user32.dll")] static extern bool EnumDisplayMonitors(IntPtr dc, IntPtr r, PorMonitor f, IntPtr d);
        [DllImport("dxva2.dll")] static extern bool GetNumberOfPhysicalMonitorsFromHMONITOR(IntPtr m, out int n);
        [DllImport("dxva2.dll")] static extern bool GetPhysicalMonitorsFromHMONITOR(IntPtr m, int n, [Out] Fisico[] l);
        [DllImport("dxva2.dll")] static extern bool GetMonitorBrightness(IntPtr h, out int min, out int ahora, out int max);
        [DllImport("dxva2.dll")] static extern bool SetMonitorBrightness(IntPtr h, int v);
        [DllImport("dxva2.dll")] static extern bool DestroyPhysicalMonitor(IntPtr h);

        static List<Fisico> Todos()
        {
            List<Fisico> r = new List<Fisico>();
            EnumDisplayMonitors(IntPtr.Zero, IntPtr.Zero, delegate(IntPtr m, IntPtr dc, IntPtr rc, IntPtr d)
            {
                int n; if (GetNumberOfPhysicalMonitorsFromHMONITOR(m, out n) && n > 0) { Fisico[] l = new Fisico[n]; if (GetPhysicalMonitorsFromHMONITOR(m, n, l)) r.AddRange(l); }
                return true;
            }, IntPtr.Zero);
            return r;
        }

        /// Los que contestan. poner = -1: solo leer.
        static List<object> Recorrer(int cual, int poner)
        {
            List<object> r = new List<object>(); int i = 0;
            foreach (Fisico f in Todos())
            {
                int min, ahora, max;
                if (GetMonitorBrightness(f.H, out min, out ahora, out max) && max > min)
                {
                    if (poner >= 0 && i == cual && !SetMonitorBrightness(f.H, min + (max - min) * poner / 100)) { DestroyPhysicalMonitor(f.H); throw new Falla("brillo"); }
                    Hashtable h = new Hashtable(); h["id"] = "ddc:" + i; h["nombre"] = f.Nombre; h["nivel"] = (ahora - min) * 100 / (max - min); r.Add(h);
                }
                i++; DestroyPhysicalMonitor(f.H);
            }
            return r;
        }

        public static List<object> Leer() { return Recorrer(-1, -1); }
        public static void Poner(int cual, int nivel) { Recorrer(cual, Math.Max(0, Math.Min(100, nivel))); }
    }

    // ------------------------------------------------------------------ Energia y red

    public static class Sistema
    {
        [DllImport("powrprof.dll")] static extern int PowerGetEffectiveOverlayScheme(out Guid g);
        [DllImport("powrprof.dll")] static extern int PowerSetActiveOverlayScheme(Guid g);
        static readonly string[] Modos = { "961cc777-2547-4f9d-8174-7d86181b8a7a", "00000000-0000-0000-0000-000000000000", "ded574b5-45a0-4f42-8737-46345c09c238" };

        /// 0 ahorro, 1 equilibrado, 2 mejor rendimiento; -1: no se sabe o el equipo no lo tiene.
        public static int Energia()
        {
            try { Guid g; if (PowerGetEffectiveOverlayScheme(out g) != 0) return -1; return Array.IndexOf(Modos, g.ToString()); }
            catch (Exception) { return -1; }
        }

        public static void PonerEnergia(int n)
        {
            if (n < 0 || n > 2) throw new Falla("modo");
            try { if (PowerSetActiveOverlayScheme(new Guid(Modos[n])) != 0) throw new Falla("no_se_pudo"); } catch (EntryPointNotFoundException) { throw new Falla("no_se_pudo"); }
        }

        /// Las conexiones que salen a otra red (con puerta de enlace): asi no cuentan las virtuales.
        public static List<object> Red()
        {
            List<object> r = new List<object>();
            foreach (NetworkInterface i in NetworkInterface.GetAllNetworkInterfaces()) try
            {
                if (i.OperationalStatus != OperationalStatus.Up || i.NetworkInterfaceType == NetworkInterfaceType.Loopback) continue;
                IPInterfaceProperties p = i.GetIPProperties(); if (p.GatewayAddresses.Count == 0) continue;
                Hashtable h = new Hashtable(); h["tipo"] = i.NetworkInterfaceType == NetworkInterfaceType.Wireless80211 ? "wifi" : i.NetworkInterfaceType == NetworkInterfaceType.Ethernet || i.NetworkInterfaceType == NetworkInterfaceType.GigabitEthernet ? "ethernet" : "otra";
                h["nombre"] = i.Name; h["mbps"] = i.Speed > 0 ? (int)(i.Speed / 1000000) : 0;
                foreach (UnicastIPAddressInformation a in p.UnicastAddresses) if (a.Address.AddressFamily == System.Net.Sockets.AddressFamily.InterNetwork) h["ip"] = a.Address.ToString();
                r.Add(h);
            }
            catch (Exception) { }
            return r;
        }
    }

    /// Para la prueba: lo que miden las estructuras que se le pasan a Windows.
    public static class Medidas { public static int DeModo() { return Marshal.SizeOf(typeof(Modo)); } }
}
