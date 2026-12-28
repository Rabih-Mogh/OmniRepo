using System;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.ServiceProcess;
using System.Text;
using System.Threading;
using System.Windows.Forms;

namespace Safeguard.Windows
{
    /// <summary>
    /// One file that is everything, by how it is started:
    ///   Safeguard.exe             opens the settings, installing first if this copy isn't installed
    ///   Safeguard.exe service     the part that runs as the system (Windows starts it)
    ///   Safeguard.exe install     installs or updates; add --quiet for no windows
    ///   Safeguard.exe uninstall   removes it, unless it is locked
    ///   Safeguard.exe check [file]             writes what it finds on this PC, and changes nothing
    /// </summary>
    internal static class Program
    {
        [STAThread]
        private static int Main(string[] args)
        {
            var mode = args.Length > 0 ? args[0].ToLowerInvariant() : "";
            var quiet = args.Contains("--quiet");
            // Every part talks to the service on this PC, and is not to wait to be told to go on.
            System.Net.ServicePointManager.Expect100Continue = false;
            try
            {
                switch (mode)
                {
                    case "service":
                        ServiceBase.Run(new Service());
                        return 0;
                    case "install":
                        return quiet || Install.Elevated ? Install.Run(quiet) : Elevated(mode);
                    case "uninstall":
                        return quiet || Install.Elevated ? Install.Remove(quiet) : Elevated(mode);
                    case "check":
                        using (var output = Output(args.Length > 1 ? args[1] : null)) return Check.Run(output);
                    case "version":
                        using (var output = Output(null)) output.WriteLine(Files.Version);
                        return 0;
                    case "":
                        return Open();
                    default:
                        Install.Tell("Safeguard.exe [install | uninstall | check | version]", quiet);
                        return 64;
                }
            }
            catch (Exception e)
            {
                try { new Log(Path.Combine(Path.GetTempPath(), "safeguard.log")).Write(mode + ": " + e); } catch (Exception) { }
                return 1;
            }
        }

        // Started with a double click: the settings, with the installing done first when this copy isn't the one installed.
        private static int Open()
        {
            Application.EnableVisualStyles();
            if (!Install.Installed || !Install.Current)
            {
                var question = Install.Installed
                    ? Install.Say("Put this copy of Safeguard in place of the one installed?", "استبدال نسخة «الحارس» المثبَّتة بهذه النسخة؟")
                    : Install.Say(
                        "Install Safeguard on this PC?\n\nIt runs from when the PC starts, for everyone who uses it. It keeps adult content out of every browser, starting at once, and blocks the websites you list. Windows will ask for an administrator.",
                        "تثبيت «الحارس» على هذا الحاسوب؟\n\nيعمل منذ تشغيل الحاسوب لكل من يستخدمه. يمنع المحتوى الإباحي في كل المتصفحات فور تثبيته، ويحظر المواقع التي تحددها. سيطلب Windows صلاحية مسؤول.");
                if (!Install.Ask(question)) return Install.Installed ? Install.OpenPages() : 3;
                var done = Elevated("install");
                if (done != 0) return done;
            }
            return Install.OpenPages();
        }

        // The same program again, as an administrator: Windows asks for one. Removing from Windows' own list of apps comes this way.
        private static int Elevated(string mode)
        {
            try
            {
                using (var again = Process.Start(new ProcessStartInfo(Files.Own, mode) { Verb = "runas", UseShellExecute = true })!)
                {
                    again.WaitForExit();
                    return again.ExitCode;
                }
            }
            catch (System.ComponentModel.Win32Exception) { return 5; } // the administrator's consent was not given
        }

        // Somewhere to write for the modes that say things: a file when one is named, else the console this was started from.
        private static TextWriter Output(string? file)
        {
            if (file != null) return new StreamWriter(file, false, new UTF8Encoding(false)) { AutoFlush = true };
            Win.AttachConsole(-1);
            return new StreamWriter(Console.OpenStandardOutput(), new UTF8Encoding(false)) { AutoFlush = true };
        }
    }
}
