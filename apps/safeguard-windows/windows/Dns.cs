using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.NetworkInformation;
using Microsoft.Win32;
using Safeguard.Guard;

namespace Safeguard.Windows
{
    /// <summary>Runs a Windows command that has no window and says what it printed.</summary>
    internal static class Command
    {
        public static (int Code, string Output) Run(string program, string arguments, int seconds = 20)
        {
            try
            {
                var start = new ProcessStartInfo(Path.Combine(Environment.SystemDirectory, program), arguments)
                {
                    UseShellExecute = false, CreateNoWindow = true, RedirectStandardOutput = true, RedirectStandardError = true,
                };
                using (var process = Process.Start(start)!)
                {
                    var output = process.StandardOutput.ReadToEndAsync();
                    var errors = process.StandardError.ReadToEndAsync();
                    if (!process.WaitForExit(seconds * 1000))
                    {
                        try { process.Kill(); } catch (Exception) { }
                        return (-1, "took too long");
                    }
                    return (process.ExitCode, (output.Result + errors.Result).Trim());
                }
            }
            catch (Exception e) { return (-1, e.Message); }
        }
    }

    /// <summary>
    /// How this PC's network adapters look names up. Safe search points each of them at this
    /// PC itself, where Safeguard answers, and remembers what each was set to before so that
    /// it can be put back exactly.
    /// </summary>
    internal static class Adapters
    {
        private const string V4 = "ipv4", V6 = "ipv6";

        private static string Ours(string family) => family == V4 ? "127.0.0.1" : "::1";

        private static string Key(string family, string id) =>
            @"SYSTEM\CurrentControlSet\Services\" + (family == V4 ? "Tcpip" : "Tcpip6") + @"\Parameters\Interfaces\" + id;

        // What an adapter is set to by hand; empty when it takes what the network gives it.
        private static string Set(string family, string id)
        {
            using (var key = Registry.LocalMachine.OpenSubKey(Key(family, id)))
                return ((key?.GetValue("NameServer") as string) ?? "").Trim();
        }

        private static void Write(string family, string id, string value)
        {
            using (var key = Registry.LocalMachine.OpenSubKey(Key(family, id), true))
                key?.SetValue("NameServer", value, RegistryValueKind.String);
        }

        private sealed class Adapter
        {
            public string Id = "", Name = "";
            public int? Index4, Index6;
        }

        private static List<Adapter> Active()
        {
            var found = new List<Adapter>();
            foreach (var one in NetworkInterface.GetAllNetworkInterfaces())
            {
                if (one.OperationalStatus != OperationalStatus.Up || one.NetworkInterfaceType == NetworkInterfaceType.Loopback) continue;
                var adapter = new Adapter { Id = one.Id, Name = one.Name };
                try
                {
                    var properties = one.GetIPProperties();
                    try { adapter.Index4 = properties.GetIPv4Properties()?.Index; } catch (Exception) { }
                    try { adapter.Index6 = properties.GetIPv6Properties()?.Index; } catch (Exception) { }
                }
                catch (Exception) { }
                if (adapter.Index4 != null || adapter.Index6 != null) found.Add(adapter);
            }
            return found;
        }

        private static Dictionary<string, string> Before()
        {
            // Windows writes an adapter's name now in capitals and now not.
            var before = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
            try
            {
                foreach (var pair in Json.Parse(File.ReadAllText(Files.DnsBefore)).Map())
                    if (pair.Value is string value) before[pair.Key] = value;
            }
            catch (Exception) { }
            return before;
        }

        private static void Remember(Dictionary<string, string> before) =>
            File.WriteAllText(Files.DnsBefore, Json.Write(before.ToDictionary(p => p.Key, p => (object?)p.Value)));

        /// <summary>
        /// Points every adapter in use at this PC. Returns the names of those that are, and
        /// whether every one of them is. Adapters come and go, so this is done again and again.
        /// </summary>
        public static (List<string> Names, bool All) Point(bool six, Log log)
        {
            var names = new List<string>();
            var all = true;
            var before = Before();
            var changed = false;
            foreach (var adapter in Active())
            {
                foreach (var family in new[] { V4, V6 })
                {
                    var index = family == V4 ? adapter.Index4 : adapter.Index6;
                    if (index == null || (family == V6 && !six)) continue;
                    var now = Set(family, adapter.Id);
                    if (now != Ours(family))
                    {
                        before[family + "|" + adapter.Id] = now;
                        Remember(before);
                        var done = Command.Run("netsh.exe", "interface " + family + " set dnsservers name=" + index + " source=static address=" + Ours(family) +
                            (family == V4 ? " register=none" : "") + " validate=no");
                        changed = true;
                        if (Set(family, adapter.Id) != Ours(family))
                        {
                            log.Write("safe search: " + adapter.Name + " (" + family + ") could not be pointed here: " + done.Output);
                            all = false;
                            continue;
                        }
                        log.Write("safe search: " + adapter.Name + " (" + family + ") now looks names up here; it was " + (now.Length == 0 ? "left to the network" : now));
                    }
                    if (family == V4) names.Add(adapter.Name);
                }
            }
            if (changed) Command.Run("ipconfig.exe", "/flushdns");
            return (names, all);
        }

        /// <summary>Each adapter in use and how it looks names up, in words.</summary>
        public static List<string> Describe() =>
            Active().Select(a => a.Name + ": " + (a.Index4 == null ? "no IPv4" : Set(V4, a.Id).Length == 0 ? "as the network says" : Set(V4, a.Id)) +
                (a.Index6 != null && Set(V6, a.Id).Length > 0 ? ", IPv6 " + Set(V6, a.Id) : "")).ToList();

        // Whether an adapter looks names up here because Safeguard pointed it here. One that was
        // set to this PC by something else, another answerer of lookups say, is not Safeguard's to change.
        private static bool Mine(string family, string id, Dictionary<string, string> before) =>
            before.ContainsKey(family + "|" + id) && Set(family, id) == Ours(family);

        /// <summary>Whether any adapter looks names up here by Safeguard's doing.</summary>
        public static bool AnyPointed()
        {
            try
            {
                var before = Before();
                return before.Count > 0 && Active().Any(a => Mine(V4, a.Id, before) || Mine(V6, a.Id, before));
            }
            catch (Exception) { return false; }
        }

        /// <summary>
        /// Puts every adapter Safeguard pointed here back as it was, those not in use included,
        /// and leaves alone any that something else pointed here. When the PC is
        /// shutting down there is no time for commands, and <paramref name="quick"/> writes
        /// the settings where Windows reads them when it next starts.
        /// </summary>
        public static void Release(Log log, bool quick = false)
        {
            var before = Before();
            var active = Active();
            foreach (var family in new[] { V4, V6 })
            {
                string[] ids;
                using (var root = Registry.LocalMachine.OpenSubKey(Key(family, "").TrimEnd('\\')))
                    ids = root?.GetSubKeyNames() ?? new string[0];
                foreach (var id in ids)
                {
                    if (!Mine(family, id, before)) continue;
                    before.TryGetValue(family + "|" + id, out var was);
                    was = was ?? "";
                    var servers = was.Split(new[] { ',', ' ' }, StringSplitOptions.RemoveEmptyEntries);
                    var adapter = active.FirstOrDefault(a => string.Equals(a.Id, id, StringComparison.OrdinalIgnoreCase));
                    var index = adapter == null ? null : family == V4 ? adapter.Index4 : adapter.Index6;
                    if (index != null && !quick)
                    {
                        if (servers.Length == 0) Command.Run("netsh.exe", "interface " + family + " set dnsservers name=" + index + " source=dhcp");
                        else
                        {
                            Command.Run("netsh.exe", "interface " + family + " set dnsservers name=" + index + " source=static address=" + servers[0] + " validate=no");
                            for (var i = 1; i < servers.Length; i++)
                                Command.Run("netsh.exe", "interface " + family + " add dnsservers name=" + index + " address=" + servers[i] + " index=" + (i + 1) + " validate=no");
                        }
                    }
                    // An adapter that isn't in use, or that the command didn't change, is put back where its setting is kept.
                    if (Set(family, id) == Ours(family)) Write(family, id, string.Join(",", servers));
                    log.Write("safe search: " + (adapter?.Name ?? id) + " (" + family + ") looks names up " + (servers.Length == 0 ? "as the network says" : "at " + was) + " again");
                }
            }
            try { File.Delete(Files.DnsBefore); } catch (Exception) { }
            if (!quick) Command.Run("ipconfig.exe", "/flushdns");
        }
    }

    /// <summary>
    /// Safe search on this PC: an answerer for the PC's lookups on 127.0.0.1, which carries
    /// them to the filter over HTTPS, and the adapters pointed at it. The adapters are only
    /// pointed once the filter has answered, and are let go again when it has been out of
    /// reach for a minute, so a network that keeps the filter out leaves the PC with an
    /// internet connection instead of none.
    /// </summary>
    internal sealed class Dns : IDisposable
    {
        private readonly Log log;
        private readonly Func<string, bool> blocked;
        private readonly object gate = new object();
        private readonly Stopwatch clock = Stopwatch.StartNew();
        private Resolver? resolver;
        private Filter? filter;
        private bool six;
        private bool healthy;
        private bool probing;
        private bool closed;
        private long probed = -1;
        private long failingSince = -1;
        private string state = "off";
        private string? detail;
        // What the pages are told, kept apart so that asking never waits on a command that is running.
        private volatile Dictionary<string, object?> shown = Json.Obj(("state", "off"), ("detail", null));

        public Dns(Log log, Func<string, bool> blocked)
        {
            this.log = log;
            this.blocked = blocked;
        }

        public Dictionary<string, object?> State() => shown;

        /// <summary>Forgets earlier answers, for when the blocked websites have changed.</summary>
        public void Forget() { lock (gate) resolver?.Forget(); }

        /// <summary>Brings safe search to where it should be. Called every few seconds.</summary>
        public void Apply(bool on)
        {
            lock (gate)
            {
                // Once let go for good, nothing is taken up again by a call that was already on its way.
                if (closed) return;
                if (!on)
                {
                    if (resolver != null || state != "off" || File.Exists(Files.DnsBefore) || Adapters.AnyPointed())
                    {
                        Adapters.Release(log);
                        Stop();
                    }
                    Say("off", null);
                    return;
                }
                if (resolver == null && !Start())
                {
                    // Nothing can answer here, so no adapter may be left pointing here.
                    if (Adapters.AnyPointed()) Adapters.Release(log);
                    Say("taken", detail);
                    return;
                }
                var now = clock.ElapsedMilliseconds;
                if (!probing && (probed < 0 || now - probed > (healthy ? 30_000 : 5_000)))
                {
                    // Asked on the side: on a network that keeps the filter out the answer takes
                    // seconds not to come, and the rules are not to wait on it.
                    probing = true;
                    var asked = filter!;
                    new System.Threading.Thread(() =>
                    {
                        var answered = Probe(asked);
                        lock (gate)
                        {
                            if (filter == asked) { healthy = answered; probed = clock.ElapsedMilliseconds; }
                            probing = false;
                        }
                    }) { IsBackground = true, Name = "filter" }.Start();
                }
                if (probed < 0)
                {
                    Say("starting", null);
                    return;
                }
                if (healthy)
                {
                    failingSince = -1;
                    var pointed = Adapters.Point(six, log);
                    Say(pointed.All ? "working" : "notset", pointed.Names.Count == 0 ? null : string.Join(", ", pointed.Names) + ": " + (six ? "127.0.0.1, ::1" : "127.0.0.1"));
                    return;
                }
                if (failingSince < 0) failingSince = now;
                var stillPointed = Adapters.AnyPointed();
                if (stillPointed && now - failingSince > 60_000)
                {
                    log.Write("safe search: the filter has been out of reach for a minute, lookups go the usual way until it answers");
                    Adapters.Release(log);
                    stillPointed = false;
                }
                Say(stillPointed ? "unreachable" : "starting", null);
            }
        }

        private void Say(string what, string? more)
        {
            if (what != state) log.Write("safe search: " + what + (more == null ? "" : " (" + more + ")"));
            if (what != state || more != detail) shown = Json.Obj(("state", what), ("detail", more));
            state = what;
            detail = more;
        }

        private bool Start()
        {
            filter = new Filter();
            resolver = new Resolver(blocked, filter.Ask);
            try { resolver.Listen(new IPEndPoint(IPAddress.Loopback, 53)); }
            catch (Exception e)
            {
                detail = e.Message;
                Stop();
                return false;
            }
            try { resolver.Listen(new IPEndPoint(IPAddress.IPv6Loopback, 53)); six = true; }
            catch (Exception e)
            {
                six = false;
                log.Write("safe search: lookups over IPv6 can't be answered here (" + e.Message + ")");
            }
            healthy = false;
            probing = false;
            probed = -1;
            failingSince = -1;
            return true;
        }

        private void Stop()
        {
            resolver?.Dispose();
            filter?.Dispose();
            resolver = null;
            filter = null;
        }

        // Asks the filter itself where a search engine is, and takes any proper answer as a sign it is there.
        private static bool Probe(Filter filter)
        {
            var answer = filter.Ask(Query("www.google.com"));
            return answer != null && answer.Length >= 12 && (answer[3] & 0x0F) == 0 && ((answer[6] << 8) | answer[7]) > 0;
        }

        /// <summary>A lookup of <paramref name="name"/>'s address, as it travels.</summary>
        public static byte[] Query(string name)
        {
            var bytes = new List<byte> { 0, 0, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0 };
            foreach (var label in name.Split('.'))
            {
                bytes.Add((byte)label.Length);
                foreach (var c in label) bytes.Add((byte)c);
            }
            bytes.AddRange(new byte[] { 0, 0, 1, 0, 1 });
            return bytes.ToArray();
        }

        public void Dispose() => Close(false);

        /// <summary>Lets go of everything, for when the service stops or the PC shuts down.</summary>
        public void Close(bool quick)
        {
            lock (gate)
            {
                try { if (File.Exists(Files.DnsBefore) || Adapters.AnyPointed()) Adapters.Release(log, quick); } catch (Exception e) { log.Write("safe search: " + e.Message); }
                Stop();
                Say("off", null);
                closed = true;
            }
        }
    }
}
