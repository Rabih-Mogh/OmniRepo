using System;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.ServiceProcess;
using System.Text;
using System.Windows.Automation;
using Safeguard.Guard;

namespace Safeguard.Windows
{
    /// <summary>
    /// Tries, one at a time, the things Safeguard needs of a PC, and writes what it finds.
    /// It changes nothing: for a first look at a PC it has never run on.
    /// </summary>
    internal static class Check
    {
        public static int Run(TextWriter output)
        {
            var failed = 0;
            void Try(string what, Func<string> find)
            {
                try { output.WriteLine("ok      " + what + ": " + find()); }
                catch (Exception e) { failed++; output.WriteLine("FAILED  " + what + ": " + e.GetType().Name + ": " + e.Message); }
            }

            output.WriteLine("Safeguard " + Files.Version + " on " + Environment.OSVersion.VersionString + (Environment.Is64BitProcess ? ", 64-bit" : ", 32-bit"));
            Try("administrator", () => Install.Elevated ? "yes" : "no");
            Try("installed", () => Install.Installed ? "yes, at " + Files.Exe : "no");
            Try("service", () =>
            {
                var service = ServiceController.GetServices().FirstOrDefault(s => s.ServiceName == Service.Id);
                return service == null ? "not registered" : service.Status.ToString();
            });
            Try("pages", () =>
            {
                var door = Door.Read();
                return door == null ? "not served" : door.Address;
            });
            Try("signed-in session", () => Win.ActiveSession()?.ToString() ?? "none found (only the service itself can tell, so this says nothing when run by a person)");
            Try("running programs", () =>
            {
                var programs = Service.Programs();
                var mine = programs.FirstOrDefault(p => p.Pid == System.Diagnostics.Process.GetCurrentProcess().Id);
                if (mine == null || !mine.Spared) throw new InvalidOperationException("this program was not found among them, or would not be spared");
                var others = programs.Where(p => !p.Spared).ToList();
                return programs.Count + ", of which " + others.Count + " could be closed, such as " +
                    string.Join(", ", others.Take(5).Select(p => p.App + (p.Label.Length > 0 ? " (" + p.Label + ")" : "")));
            });
            Try("window in front", () =>
            {
                var front = InFront.Look();
                return front.App.Length == 0 ? "none" : front.App + " \"" + front.Label + "\"";
            });
            Try("reading other programs' windows", () => "desktop is \"" + AutomationElement.RootElement.Current.Name + "\"");
            Try("keeping things sealed", () =>
            {
                var salt = Encoding.ASCII.GetBytes("check");
                var back = ProtectedData.Unprotect(ProtectedData.Protect(Encoding.UTF8.GetBytes("kept"), salt, DataProtectionScope.CurrentUser), salt, DataProtectionScope.CurrentUser);
                return Encoding.UTF8.GetString(back) == "kept" ? "works" : throw new InvalidOperationException("came back different");
            });
            Try("hosts file", () =>
            {
                var text = File.ReadAllText(Files.HostsFile);
                return Files.HostsFile + ", " + text.Length + " characters" + (text.Contains(Hosts.Begin) ? ", with Safeguard's part in it" : "");
            });
            Try("network adapters", () => string.Join("; ", Adapters.Describe()));
            Try("port 53 on this PC", () =>
            {
                using (var socket = new Socket(AddressFamily.InterNetwork, SocketType.Dgram, ProtocolType.Udp))
                {
                    try { socket.Bind(new IPEndPoint(IPAddress.Loopback, 53)); return "free"; }
                    catch (SocketException e) { return "taken (" + e.SocketErrorCode + "): by Safeguard itself when safe search is on, and otherwise by something that would keep safe search from starting"; }
                }
            });
            Try("the filter, asked directly", () =>
            {
                ServicePointManager.SecurityProtocol |= SecurityProtocolType.Tls12;
                using (var filter = new Filter())
                    return Address(filter.Ask(Dns.Query("www.google.com"))) is string a ? "www.google.com is at " + a + (a == "216.239.38.120" ? ", which is Google's safe search" : "") : throw new InvalidOperationException("no answer");
            });
            Try("answering lookups here", () =>
            {
                using (var filter = new Filter())
                using (var resolver = new Resolver(name => name == "blocked.example", filter.Ask))
                {
                    var port = 20000 + new Random().Next(20000);
                    resolver.Listen(new IPEndPoint(IPAddress.Loopback, port));
                    using (var asker = new UdpClient())
                    {
                        asker.Client.ReceiveTimeout = 8000;
                        asker.Connect(IPAddress.Loopback, port);
                        string Ask(string name)
                        {
                            var query = Dns.Query(name);
                            asker.Send(query, query.Length);
                            var from = new IPEndPoint(IPAddress.Any, 0);
                            return Address(asker.Receive(ref from)) ?? "nowhere";
                        }
                        var blocked = Ask("www.blocked.example");
                        if (blocked != "0.0.0.0") throw new InvalidOperationException("a blocked website was answered with " + blocked);
                        return "a blocked website is nowhere, www.youtube.com is at " + Ask("www.youtube.com");
                    }
                }
            });
            output.WriteLine(failed == 0 ? "Nothing failed." : failed + " failed.");
            return failed == 0 ? 0 : 1;
        }

        // The first address in an answer to a lookup.
        private static string? Address(byte[]? answer)
        {
            if (answer == null || answer.Length < 12) return null;
            var questions = (answer[4] << 8) | answer[5];
            var answers = (answer[6] << 8) | answer[7];
            var at = 12;
            int Skip(int i)
            {
                while (i < answer.Length)
                {
                    if (answer[i] == 0) return i + 1;
                    if ((answer[i] & 0xC0) == 0xC0) return i + 2;
                    i += answer[i] + 1;
                }
                return i;
            }
            for (var q = 0; q < questions; q++) at = Skip(at) + 4;
            for (var a = 0; a < answers && at < answer.Length; a++)
            {
                at = Skip(at);
                if (at + 10 > answer.Length) return null;
                var type = (answer[at] << 8) | answer[at + 1];
                var length = (answer[at + 8] << 8) | answer[at + 9];
                at += 10;
                if (type == 1 && length == 4 && at + 4 <= answer.Length) return new IPAddress(answer.Skip(at).Take(4).ToArray()).ToString();
                at += length;
            }
            return null;
        }
    }
}
