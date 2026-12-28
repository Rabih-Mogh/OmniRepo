using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Net.Http;
using System.Security.Principal;
using System.ServiceProcess;
using System.Threading;
using System.Windows.Forms;
using Microsoft.Win32;
using Safeguard.Guard;

namespace Safeguard.Windows
{
    /// <summary>Putting Safeguard on the PC, and taking it off again when it isn't locked.</summary>
    internal static class Install
    {
        public const string RunKey = @"SOFTWARE\Microsoft\Windows\CurrentVersion\Run";
        private const string UninstallKey = @"SOFTWARE\Microsoft\Windows\CurrentVersion\Uninstall\" + Service.Id;

        private static bool Arabic => CultureInfo.CurrentUICulture.TwoLetterISOLanguageName == "ar";

        /// <summary>One of two wordings, by the language Windows is shown in.</summary>
        public static string Say(string english, string arabic) => Arabic ? arabic : english;

        public static void Tell(string text, bool quiet, bool problem = false)
        {
            if (quiet) { Console.Error.WriteLine(text); return; }
            MessageBox.Show(text, "Safeguard", MessageBoxButtons.OK, problem ? MessageBoxIcon.Warning : MessageBoxIcon.Information,
                MessageBoxDefaultButton.Button1, Arabic ? MessageBoxOptions.RtlReading | MessageBoxOptions.RightAlign : 0);
        }

        public static bool Ask(string text) =>
            MessageBox.Show(text, "Safeguard", MessageBoxButtons.YesNo, MessageBoxIcon.Question,
                MessageBoxDefaultButton.Button1, Arabic ? MessageBoxOptions.RtlReading | MessageBoxOptions.RightAlign : 0) == DialogResult.Yes;

        public static bool Elevated
        {
            get { using (var me = WindowsIdentity.GetCurrent()) return new WindowsPrincipal(me).IsInRole(WindowsBuiltInRole.Administrator); }
        }

        private static ServiceController? Registered()
        {
            try { return ServiceController.GetServices().FirstOrDefault(s => string.Equals(s.ServiceName, Service.Id, StringComparison.OrdinalIgnoreCase)); }
            catch (Exception) { return null; }
        }

        public static bool Installed => File.Exists(Files.Exe) && Registered() != null;

        /// <summary>Whether the copy that is running is the one installed, or the same as it.</summary>
        public static bool Current
        {
            get
            {
                try
                {
                    if (string.Equals(Files.Own, Files.Exe, StringComparison.OrdinalIgnoreCase)) return true;
                    var mine = new FileInfo(Files.Own);
                    var theirs = new FileInfo(Files.Exe);
                    return theirs.Exists && mine.Length == theirs.Length && mine.LastWriteTimeUtc == theirs.LastWriteTimeUtc;
                }
                catch (Exception) { return false; }
            }
        }

        // What the service answers when asked something, or null when it can't be asked.
        private static Dictionary<string, object?>? AskService(HttpMethod method, string what)
        {
            var door = Door.Read();
            if (door == null) return null;
            try
            {
                using (var http = new HttpClient(new HttpClientHandler { UseProxy = false }) { Timeout = TimeSpan.FromSeconds(5) })
                {
                    var request = new HttpRequestMessage(method, door.Address + "/api/" + what);
                    request.Headers.Add("X-Safeguard-Key", door.Key);
                    if (method == HttpMethod.Post) request.Content = new StringContent("{}", System.Text.Encoding.UTF8, "application/json");
                    using (var response = http.SendAsync(request).GetAwaiter().GetResult())
                        return response.IsSuccessStatusCode ? Json.Parse(response.Content.ReadAsStringAsync().GetAwaiter().GetResult()).Map() : null;
                }
            }
            catch (Exception) { return null; }
        }

        /// <summary>Puts this copy on the PC and starts it, or puts it in place of the copy that is there. Needs an administrator.</summary>
        public static int Run(bool quiet)
        {
            if (!Elevated) { Tell(Say("Installing needs an administrator.", "التثبيت يحتاج إلى مسؤول."), quiet, true); return 5; }
            var log = new Log(Path.Combine(Path.GetTempPath(), "safeguard-install.log"));
            try
            {
                Directory.CreateDirectory(Files.Home);
                var service = Registered();
                var running = service != null && service.Status != ServiceControllerStatus.Stopped;
                if (!string.Equals(Files.Own, Files.Exe, StringComparison.OrdinalIgnoreCase))
                {
                    // A copy that is running can't be written over, but it can be moved aside.
                    if (File.Exists(Files.Exe))
                    {
                        try { File.Delete(Files.Exe); }
                        catch (Exception) { File.Move(Files.Exe, Path.Combine(Files.Home, "Safeguard.old-" + DateTime.UtcNow.Ticks + ".exe")); }
                    }
                    File.Copy(Files.Own, Files.Exe, true);
                    Win.Trust(Files.Exe);
                    log.Write("copied to " + Files.Exe);
                }
                Files.Secure();

                if (service == null)
                {
                    var made = Command.Run("sc.exe", "create " + Service.Id + " binPath= \"\\\"" + Files.Exe + "\\\" service\" start= auto DisplayName= \"Safeguard\"");
                    if (made.Code != 0) throw new InvalidOperationException("the service could not be made: " + made.Output);
                    Command.Run("sc.exe", "description " + Service.Id + " \"Time limits, blocked apps, websites and words, and safe search for this PC.\"");
                    Command.Run("sc.exe", "failure " + Service.Id + " reset= 86400 actions= restart/2000/restart/2000/restart/5000");
                }

                using (var run = Registry.LocalMachine.CreateSubKey(RunKey))
                    run.SetValue(Service.Id, "\"" + Files.Exe + "\" watch", RegistryValueKind.String);
                using (var entry = Registry.LocalMachine.CreateSubKey(UninstallKey))
                {
                    entry.SetValue("DisplayName", "Safeguard");
                    entry.SetValue("DisplayVersion", Files.Version);
                    entry.SetValue("Publisher", "Safeguard");
                    entry.SetValue("InstallLocation", Files.Home);
                    entry.SetValue("DisplayIcon", Files.Exe);
                    entry.SetValue("UninstallString", "\"" + Files.Exe + "\" uninstall");
                    entry.SetValue("NoModify", 1, RegistryValueKind.DWord);
                    entry.SetValue("NoRepair", 1, RegistryValueKind.DWord);
                }
                Shortcut(true, log);

                if (running)
                {
                    // The service that is running lets go by itself and Windows starts it again, from the new file.
                    var asked = AskService(HttpMethod.Post, "restart");
                    log.Write(asked == null ? "the running service could not be asked to start again" : "the running service was asked to start again");
                    if (asked == null) Command.Run("sc.exe", "start " + Service.Id);
                }
                else
                {
                    var started = Command.Run("sc.exe", "start " + Service.Id);
                    if (started.Code != 0) throw new InvalidOperationException("the service could not be started: " + started.Output);
                }

                // Until it answers.
                for (var i = 0; i < 40; i++)
                {
                    Thread.Sleep(500);
                    var state = AskService(HttpMethod.Get, "state");
                    if (state != null && (!running || i >= 6)) { log.Write("installed, version " + state.Str("version")); return 0; }
                }
                throw new InvalidOperationException("the service was started and has not answered");
            }
            catch (Exception e)
            {
                log.Write("install: " + e);
                Tell(Say("Safeguard could not be installed.\n\n", "تعذّر تثبيت «الحارس».\n\n") + e.Message, quiet, true);
                return 1;
            }
        }

        /// <summary>Takes Safeguard off the PC and puts back what it changed. Refused while it is locked.</summary>
        public static int Remove(bool quiet)
        {
            if (!Elevated) { Tell(Say("Removing Safeguard needs an administrator.", "إزالة «الحارس» تحتاج إلى مسؤول."), quiet, true); return 5; }
            var log = new Log(Path.Combine(Path.GetTempPath(), "safeguard-install.log"));
            var state = AskService(HttpMethod.Get, "state");
            var locked = state != null ? state.Bool("locked") : File.Exists(Files.LockedMark);
            if (locked)
            {
                Tell(Say(
                    "Safeguard is locked, so it can't be removed.\n\nOpen Safeguard, ask to unlock it under Locking, and remove it once the waiting period is over.",
                    "«الحارس» مقفل، فلا يمكن إزالته.\n\nافتح «الحارس» واطلب فتح القفل من صفحة القفل، ثم أزله بعد انقضاء مدة الانتظار."), quiet, true);
                return 2;
            }
            if (!quiet && !Ask(Say("Remove Safeguard from this PC? Its limits and lists go with it.", "إزالة «الحارس» من هذا الحاسوب؟ ستزول معه الحدود والقوائم."))) return 3;
            try
            {
                var service = Registered();
                if (service != null)
                {
                    // A service that has only just been unlocked takes a few seconds to let itself be stopped, so it is asked more than once.
                    for (var attempt = 0; attempt < 3 && service.Status != ServiceControllerStatus.Stopped; attempt++)
                    {
                        Command.Run("sc.exe", "stop " + Service.Id);
                        try { service.WaitForStatus(ServiceControllerStatus.Stopped, TimeSpan.FromSeconds(12)); } catch (Exception) { }
                        service.Refresh();
                    }
                    if (service.Status != ServiceControllerStatus.Stopped)
                    {
                        // Nothing has been taken away yet, and nothing is: a service that is still running would be left half removed.
                        log.Write("remove: the service did not stop");
                        Tell(Say("Safeguard could not be stopped, so nothing was removed. Try again in a minute.",
                            "تعذّر إيقاف «الحارس»، فلم يُزَل شيء. حاول مرة أخرى بعد دقيقة."), quiet, true);
                        return 4;
                    }
                    var deleted = Command.Run("sc.exe", "delete " + Service.Id);
                    log.Write("service deleted: " + deleted.Code + " " + deleted.Output);
                }
                foreach (var other in Process.GetProcessesByName("Safeguard"))
                    using (other)
                        if (other.Id != Process.GetCurrentProcess().Id) try { other.Kill(); } catch (Exception) { }

                // What the service changed on the PC, put back in case it didn't get to.
                try { Adapters.Release(log); } catch (Exception e) { log.Write("adapters: " + e.Message); }
                Service.WriteHosts(new string[0], log);
                Command.Run("ipconfig.exe", "/flushdns");

                using (var run = Registry.LocalMachine.OpenSubKey(RunKey, true)) run?.DeleteValue(Service.Id, false);
                Registry.LocalMachine.DeleteSubKeyTree(UninstallKey, false);
                Shortcut(false, log);
                try { Directory.Delete(Files.Data, true); } catch (Exception e) { log.Write("data: " + e.Message); }

                log.Write("removed");
                Tell(Say("Safeguard has been removed.", "أُزيل «الحارس»."), quiet);
                // The program's own folder goes last, once this copy has ended: started after the
                // message has been read, and from a folder that isn't the one going.
                Process.Start(new ProcessStartInfo(Path.Combine(Environment.SystemDirectory, "cmd.exe"),
                    "/c ping -n 4 127.0.0.1 >nul & rmdir /s /q \"" + Files.Home + "\"")
                    { CreateNoWindow = true, UseShellExecute = false, WorkingDirectory = Environment.SystemDirectory });
                return 0;
            }
            catch (Exception e)
            {
                log.Write("remove: " + e);
                Tell(Say("Safeguard could not be removed completely.\n\n", "تعذّرت إزالة «الحارس» كاملاً.\n\n") + e.Message, quiet, true);
                return 1;
            }
        }

        // The entry in the Start menu.
        private static void Shortcut(bool make, Log log)
        {
            var path = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.CommonPrograms), "Safeguard.lnk");
            try
            {
                if (!make) { File.Delete(path); return; }
                var shell = Activator.CreateInstance(Type.GetTypeFromProgID("WScript.Shell")!);
                dynamic link = ((dynamic)shell!).CreateShortcut(path);
                link.TargetPath = Files.Exe;
                link.WorkingDirectory = Files.Home;
                link.Description = "Safeguard";
                link.Save();
            }
            catch (Exception e) { log.Write("shortcut: " + e.Message); }
        }

        /// <summary>Opens the settings pages in the browser, as whoever is signed in.</summary>
        public static int OpenPages()
        {
            Door? door = null;
            for (var i = 0; i < 30 && door == null; i++)
            {
                door = Door.Read();
                if (door == null) Thread.Sleep(500);
            }
            if (door == null)
            {
                Tell(Say("Safeguard isn't running. Restart the PC, or install it again.", "«الحارس» لا يعمل. أعد تشغيل الحاسوب أو ثبّته من جديد."), false, true);
                return 1;
            }
            // The key travels after the #, which a browser never sends anywhere.
            Process.Start(new ProcessStartInfo(door.Address + "/#k=" + door.Key) { UseShellExecute = true });
            return 0;
        }
    }
}
