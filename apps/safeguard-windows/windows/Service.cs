using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.Sockets;
using System.ServiceProcess;
using System.Text;
using System.Threading;
using Microsoft.Win32;
using Safeguard.Core;
using Safeguard.Guard;

namespace Safeguard.Windows
{
    /// <summary>
    /// The part that runs as the system, from when the PC starts, and the only part there is:
    /// it keeps the rules and the waits, serves the settings pages, writes the blocked
    /// websites into the hosts file, and answers the PC's lookups through the filter.
    /// </summary>
    internal sealed class Service : ServiceBase
    {
        public const string Id = "Safeguard";

        // Who may do what to the service. Locked, administrators may see it and start it, and no more.
        private const string Everything = "CCDCLCSWRPWPDTLOCRSDRCWDWO";
        private const string Open = "D:(A;;" + Everything + ";;;SY)(A;;" + Everything + ";;;BA)(A;;CCLCSWLOCRRC;;;IU)(A;;CCLCSWLOCRRC;;;SU)";
        private const string Shut = "D:(A;;" + Everything + ";;;SY)(A;;CCLCSWRPLOCRRC;;;BA)(A;;CCLCSWLOCRRC;;;IU)(A;;CCLCSWLOCRRC;;;SU)";

        private Log log = null!;
        private Pc pc = null!;
        private Engine engine = null!;
        private Site? site;
        private Dns dns = null!;
        private Thread? loop;
        private volatile bool stopping;
        private volatile string[] closed = new string[0];
        private Names? written;
        private long writtenAt = -1;
        private bool? guarded;
        private readonly bool asService;

        public Service(bool asService = true)
        {
            this.asService = asService;
            ServiceName = Id;
            CanStop = true;
            CanShutdown = true;
            CanHandleSessionChangeEvent = true;
            AutoLog = false;
        }

        protected override void OnStart(string[] args)
        {
            try { Begin(); }
            catch (Exception e)
            {
                // Its own log may be what could not be had, so this is said where a log can always be written.
                try { new Log(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Windows), "Temp", "safeguard-service.log")).Write("could not start: " + e); }
                catch (Exception) { }
                throw;
            }
        }

        protected override void OnStop()
        {
            // Asked to stop while locked: Windows is told no, and the service goes on.
            if (engine != null && engine.Rules.Locked)
            {
                log.Write("asked to stop while locked: refused");
                throw new InvalidOperationException("Safeguard is locked.");
            }
            End(false);
        }

        protected override void OnShutdown() => End(true);

        protected override void OnSessionChange(SessionChangeDescription change)
        {
            // Signing in again is what shows the hidden lists, when that was asked for a moment ago.
            if (change.Reason == SessionChangeReason.SessionUnlock || change.Reason == SessionChangeReason.SessionLogon)
                engine?.SignedIn();
        }

        /// <summary>Starts everything. Also used when run by hand in a console, to see it work.</summary>
        public void Begin()
        {
            ServicePointManager.SecurityProtocol |= SecurityProtocolType.Tls12;
            ServicePointManager.DefaultConnectionLimit = 16;
            ServicePointManager.Expect100Continue = false;
            ServicePointManager.UseNagleAlgorithm = false;
            // A lookup waits on the filter, and the request to the filter itself needs a thread to
            // start on. Left to grow by one every half second, the threads run out on the first
            // page that asks for a dozen names at once.
            ThreadPool.GetMinThreads(out var workers, out var ports);
            ThreadPool.SetMinThreads(Math.Max(workers, 64), Math.Max(ports, 64));

            var owned = Files.Secure();
            log = new Log(Files.ServiceLog);
            log.Write("starting, version " + Files.Version);
            if (!owned) log.Write("the folder for what is kept could not be given to the administrators; it stays with whoever made it");
            pc = new Pc(log);
            engine = new Engine(pc, Files.Version);
            dns = new Dns(log, name => closed.Any(site => Page.On(name, site)));
            Serve();
            Tidy();
            loop = new Thread(Loop) { IsBackground = true, Name = "rules" };
            loop.Start();
        }

        // The pages, at the place they were at before if it is still free.
        private void Serve()
        {
            var door = Door.Read() ?? new Door { Port = 47613, Key = Door.NewKey() };
            for (var attempt = 0; attempt < 5; attempt++)
            {
                var pages = new Site(engine, door.Port, door.Key) { Safe = dns.State, Restart = Restart, Log = log.Write };
                try
                {
                    pages.Start();
                    site = pages;
                    door.Write();
                    log.Write("pages at " + door.Address);
                    return;
                }
                catch (Exception e)
                {
                    pages.Dispose();
                    log.Write("pages: port " + door.Port + " can't be had (" + e.Message + ")");
                    door.Port = FreePort();
                }
            }
            log.Write("pages: could not be served");
        }

        private static int FreePort()
        {
            var listener = new TcpListener(IPAddress.Loopback, 0);
            listener.Start();
            try { return ((IPEndPoint)listener.LocalEndpoint).Port; }
            finally { listener.Stop(); }
        }

        // What an earlier copy left behind when a newer one took its place.
        private void Tidy()
        {
            try
            {
                foreach (var old in Directory.GetFiles(Path.GetDirectoryName(Files.Own)!, "Safeguard.old-*.exe"))
                    try { File.Delete(old); } catch (Exception) { }
            }
            catch (Exception) { }
        }

        private void Loop()
        {
            // Asked of Windows from here, once the service has said it is running.
            if (asService) Command.Run("sc.exe", "failure " + Id + " reset= 86400 actions= restart/2000/restart/2000/restart/5000");
            for (long n = 0; !stopping; n++)
            {
                try { Step(n); }
                catch (Exception e) { log.Write("rules: " + e); }
                Thread.Sleep(1000);
            }
        }

        private void Step(long n)
        {
            engine.Tick();
            var rules = engine.Rules;
            if (engine.TakeLock()) LockPc();
            if (n % 5 == 0)
            {
                Sites();
                dns.Apply(rules.SafeSearch);
                Browsers.Apply(rules.SafeSearch, log);
            }
            if (n % 10 == 2) Guard(rules.Locked);
        }

        // Asked for on the pages, to see what is hidden: the PC is locked, and signing in again is what shows it.
        private void LockPc()
        {
            if (!asService) return;
            try
            {
                var session = Win.ActiveSession();
                if (session == null) { log.Write("lock: nobody is signed in"); return; }
                Win.StartAsUser(session.Value, "\"" + Path.Combine(Environment.SystemDirectory, "rundll32.exe") + "\" user32.dll,LockWorkStation");
            }
            catch (Exception e) { log.Write("lock: " + e.Message); }
        }

        // The blocked websites, in the hosts file for every program and in memory for the lookups answered here.
        private void Sites()
        {
            var sites = engine.ClosedSites();
            closed = sites.Select(Hosts.Ascii).Where(s => s != null).Select(s => s!).ToArray();
            var now = pc.Uptime();
            // Written when the list changes, and looked at again every half minute in case something else rewrote the file.
            if (written != null && written.Equals(sites) && now - writtenAt < 30_000) return;
            var changed = written == null || !written.Equals(sites);
            written = sites;
            writtenAt = now;
            if (WriteHosts(sites, log) || changed)
            {
                dns.Forget();
                Command.Run("ipconfig.exe", "/flushdns");
            }
        }

        /// <summary>Puts <paramref name="sites"/> into the hosts file, leaving the rest of it as it is. True when the file changed.</summary>
        public static bool WriteHosts(IEnumerable<string> sites, Log log)
        {
            try
            {
                var path = Files.HostsFile;
                var encoding = new UTF8Encoding(false);
                var before = File.Exists(path) ? File.ReadAllText(path, encoding) : "";
                var after = Hosts.Merge(before, sites);
                if (after == before) return false;
                if (File.Exists(path))
                {
                    var attributes = File.GetAttributes(path);
                    if ((attributes & FileAttributes.ReadOnly) != 0) File.SetAttributes(path, attributes & ~FileAttributes.ReadOnly);
                }
                File.WriteAllText(path, after, encoding);
                log.Write("hosts file written");
                return true;
            }
            catch (Exception e)
            {
                log.Write("hosts file: " + e.Message);
                return false;
            }
        }

        // Locked, the service can't be stopped, switched off or removed by the usual means; unlocked, it can.
        private void Guard(bool locked)
        {
            if (!asService || stopping) return;
            Win.Running(ServiceHandle, !locked);
            try
            {
                if (locked) File.WriteAllText(Files.LockedMark, "");
                else if (File.Exists(Files.LockedMark)) File.Delete(Files.LockedMark);
            }
            catch (Exception) { }
            if (guarded != locked)
            {
                var done = Command.Run("sc.exe", "sdset " + Id + " \"" + (locked ? Shut : Open) + "\"");
                if (done.Code == 0) guarded = locked;
                else log.Write("guard: " + done.Output);
            }
            try
            {
                if (locked)
                {
                    using (var key = Registry.LocalMachine.OpenSubKey(@"SYSTEM\CurrentControlSet\Services\" + Id, true))
                        if (key != null && !(key.GetValue("Start") is int start && start == 2))
                        {
                            key.SetValue("Start", 2, RegistryValueKind.DWord);
                            log.Write("guard: set to start with Windows again");
                        }
                }
            }
            catch (Exception e) { log.Write("guard: " + e.Message); }
        }

        // A newer copy has been put in this one's place. Ending without a word makes Windows start the service again, from the new file.
        private void Restart()
        {
            log.Write("a newer copy is in place: starting again");
            engine.Flush();
            Environment.Exit(1);
        }

        /// <summary>Stops everything and puts the PC's lookups back as they were.</summary>
        public void End(bool shutdown)
        {
            stopping = true;
            try { engine.Flush(); } catch (Exception) { }
            try { dns.Close(shutdown); } catch (Exception) { }
            // Stopped by hand, the browsers get their own settings back; shutting down, they are the same when the PC starts again.
            if (!shutdown) try { Browsers.Release(log); } catch (Exception) { }
            try { site?.Dispose(); } catch (Exception) { }
            if (!shutdown) try { loop?.Join(3000); } catch (Exception) { }
            try { pc.Dispose(); } catch (Exception) { }
            log.Write(shutdown ? "the PC is shutting down" : "stopped");
        }
    }
}
