using System;
using System.Collections.Generic;
using System.IO;
using System.Reflection;
using System.Security.AccessControl;
using System.Security.Cryptography;
using System.Security.Principal;
using System.Text;
using Safeguard.Guard;

namespace Safeguard.Windows
{
    /// <summary>Where everything is kept.</summary>
    internal static class Files
    {
        public const string Name = "Safeguard";

        /// <summary>Where the program lives once installed.</summary>
        public static string Home => Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), Name);
        public static string Exe => Path.Combine(Home, "Safeguard.exe");
        /// <summary>The copy that is running.</summary>
        public static string Own => Assembly.GetExecutingAssembly().Location;
        public static string Version => Assembly.GetExecutingAssembly().GetName().Version.ToString(3);

        /// <summary>What the service keeps: the rules, the waits and the day's use. Only the system and administrators get in.</summary>
        public static string Data => Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.CommonApplicationData), Name);
        public static string State => Path.Combine(Data, "state.dat");
        public static string StateCopy => Path.Combine(Data, "state.bak");
        /// <summary>Where the pages are and the key to them, which whoever is signed in may read.</summary>
        public static string Ui => Path.Combine(Data, "ui.json");
        /// <summary>How each network adapter looked names up before safe search pointed it here.</summary>
        public static string DnsBefore => Path.Combine(Data, "dns.json");
        /// <summary>There while Safeguard is locked, for the uninstaller to see when the service can't be asked.</summary>
        public static string LockedMark => Path.Combine(Data, "locked");
        public static string ServiceLog => Path.Combine(Data, "service.log");
        public static string WatchLog => Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), Name, "watch.log");

        public static string HostsFile => Path.Combine(Environment.SystemDirectory, "drivers", "etc", "hosts");

        private static SecurityIdentifier Sid(WellKnownSidType type) => new SecurityIdentifier(type, null);

        /// <summary>
        /// Makes the folder for what is kept, closed to everyone but the system and administrators;
        /// others may only look up a file in it by name. It is given to the administrators as its
        /// owner, since an owner can always let themself back in; false when that could not be done.
        /// </summary>
        public static bool Secure()
        {
            try { Close(true); return true; }
            catch (Exception) { Close(false); return false; }
        }

        private static void Close(bool own)
        {
            var security = new DirectorySecurity();
            if (own) security.SetOwner(Sid(WellKnownSidType.BuiltinAdministratorsSid));
            security.SetAccessRuleProtection(true, false);
            var everything = InheritanceFlags.ContainerInherit | InheritanceFlags.ObjectInherit;
            security.AddAccessRule(new FileSystemAccessRule(Sid(WellKnownSidType.LocalSystemSid), FileSystemRights.FullControl, everything, PropagationFlags.None, AccessControlType.Allow));
            security.AddAccessRule(new FileSystemAccessRule(Sid(WellKnownSidType.BuiltinAdministratorsSid), FileSystemRights.FullControl, everything, PropagationFlags.None, AccessControlType.Allow));
            security.AddAccessRule(new FileSystemAccessRule(Sid(WellKnownSidType.BuiltinUsersSid), FileSystemRights.ReadAndExecute, InheritanceFlags.None, PropagationFlags.None, AccessControlType.Allow));
            if (!Directory.Exists(Data)) Directory.CreateDirectory(Data, security);
            else new DirectoryInfo(Data).SetAccessControl(security);
        }

        /// <summary>Lets whoever is signed in read one file in that folder.</summary>
        public static void Share(string path)
        {
            var security = File.GetAccessControl(path);
            security.AddAccessRule(new FileSystemAccessRule(Sid(WellKnownSidType.BuiltinUsersSid), FileSystemRights.Read, AccessControlType.Allow));
            File.SetAccessControl(path, security);
        }
    }

    /// <summary>A few lines about what happened, in a file that doesn't grow without end.</summary>
    internal sealed class Log
    {
        private readonly string path;
        private readonly object gate = new object();

        public Log(string path)
        {
            this.path = path;
            try { Directory.CreateDirectory(Path.GetDirectoryName(path)!); } catch (Exception) { }
        }

        public void Write(string line)
        {
            lock (gate)
            {
                try
                {
                    var file = new FileInfo(path);
                    if (file.Exists && file.Length > 512 * 1024)
                    {
                        File.Delete(path + ".old");
                        File.Move(path, path + ".old");
                    }
                    File.AppendAllText(path, DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss", System.Globalization.CultureInfo.InvariantCulture) + "  " + line + Environment.NewLine, Encoding.UTF8);
                }
                catch (Exception) { }
            }
        }
    }

    /// <summary>
    /// The PC as the engine sees it. What is kept is written twice, so a write cut short by
    /// the power going leaves the other copy whole, and in a form only the system can read,
    /// since the lists in it are meant to stay out of sight.
    /// </summary>
    internal sealed class Pc : IHost, IDisposable
    {
        private static readonly byte[] salt = Encoding.ASCII.GetBytes("Safeguard state v1");
        private readonly Log log;
        private readonly FileStream main;
        private readonly FileStream copy;

        public Pc(Log log)
        {
            this.log = log;
            // Held open for as long as the service runs, so nothing else can write them meanwhile.
            main = new FileStream(Files.State, FileMode.OpenOrCreate, FileAccess.ReadWrite, FileShare.Read);
            copy = new FileStream(Files.StateCopy, FileMode.OpenOrCreate, FileAccess.ReadWrite, FileShare.Read);
        }

        public long Wall() => DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
        public long Uptime() => (long)Win.GetTickCount64();
        public DateTime Time() => DateTime.Now;

        public string? Read()
        {
            var first = Open(main);
            if (first != null) return first;
            var second = Open(copy);
            if (second != null) log.Write("state: the first copy could not be read, the second was used");
            else if (main.Length > 0 || copy.Length > 0) log.Write("state: neither copy could be read, starting afresh");
            return second;
        }

        public void Keep(string state)
        {
            byte[] sealedUp;
            try { sealedUp = ProtectedData.Protect(Encoding.UTF8.GetBytes(state), salt, DataProtectionScope.CurrentUser); }
            catch (Exception e) { log.Write("state: could not be sealed (" + e.Message + "), kept plain"); sealedUp = Encoding.UTF8.GetBytes(state); }
            foreach (var file in new[] { copy, main })
            {
                try
                {
                    file.Position = 0;
                    file.SetLength(0);
                    file.Write(sealedUp, 0, sealedUp.Length);
                    file.Flush(true);
                }
                catch (Exception e) { log.Write("state: could not be written (" + e.Message + ")"); }
            }
        }

        private static string? Open(FileStream file)
        {
            try
            {
                if (file.Length == 0 || file.Length > 16 * 1024 * 1024) return null;
                var bytes = new byte[file.Length];
                file.Position = 0;
                var got = 0;
                while (got < bytes.Length)
                {
                    var n = file.Read(bytes, got, bytes.Length - got);
                    if (n <= 0) return null;
                    got += n;
                }
                return Text(bytes);
            }
            catch (Exception) { return null; }
        }

        /// <summary>What a kept state says, or null when it can't be read: sealed by the system, or plain.</summary>
        public static string? Text(byte[] bytes)
        {
            string text;
            try { text = Encoding.UTF8.GetString(ProtectedData.Unprotect(bytes, salt, DataProtectionScope.CurrentUser)); }
            catch (Exception) { text = Encoding.UTF8.GetString(bytes); }
            try { return Json.Parse(text) is Dictionary<string, object?> ? text : null; }
            catch (FormatException) { return null; }
        }

        public void Dispose()
        {
            main.Dispose();
            copy.Dispose();
        }
    }

    /// <summary>Where the pages are served and the key they answer to.</summary>
    internal sealed class Door
    {
        public int Port;
        public string Key = "";

        public string Address => "http://127.0.0.1:" + Port;

        public static Door? Read()
        {
            try
            {
                var m = Json.Parse(File.ReadAllText(Files.Ui)).Map();
                var door = new Door { Port = m.Int("port"), Key = m.Str("key") };
                return door.Port > 0 && door.Key.Length >= 16 ? door : null;
            }
            catch (Exception) { return null; }
        }

        public void Write()
        {
            File.WriteAllText(Files.Ui, Json.Write(Json.Obj(("port", Port), ("key", Key))));
            Files.Share(Files.Ui);
        }

        public static string NewKey()
        {
            var bytes = new byte[24];
            using (var random = RandomNumberGenerator.Create()) random.GetBytes(bytes);
            var text = new StringBuilder();
            foreach (var b in bytes) text.Append(b.ToString("x2"));
            return text.ToString();
        }
    }
}
