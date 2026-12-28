using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.Http;
using System.Text;
using System.Threading;
using System.Windows.Forms;
using Safeguard.Core;
using Safeguard.Guard;

namespace Safeguard.Windows
{
    /// <summary>What is in front of the person at the PC.</summary>
    internal sealed class InFront
    {
        public IntPtr Window;
        public uint Process;
        public string App = "", Label = "", Title = "";
        public bool Browser;
        public bool Own;
        public Browser.Reading? Reading;

        public static InFront Look()
        {
            var front = new InFront { Window = Win.GetForegroundWindow() };
            if (front.Window == IntPtr.Zero) return front;
            var owner = Win.Owner(front.Window);
            front.Process = owner.Process;
            front.Own = front.Process == (uint)System.Diagnostics.Process.GetCurrentProcess().Id;
            var path = owner.Path;
            front.App = Win.NameOf(path);
            front.Label = Win.LabelOf(path);
            front.Title = Win.Title(front.Window);
            front.Browser = Windows.Browser.Is(front.App);
            if (front.Browser) front.Reading = Windows.Browser.Read(front.Window, front.App);
            return front;
        }
    }

    /// <summary>
    /// The part that runs on the desktop of whoever is signed in. Once a second it tells the
    /// service which program and which page are in front, and does what the service answers:
    /// closes the tab, puts the window away, ends the program, shows why. It decides nothing
    /// itself and keeps nothing.
    /// </summary>
    internal sealed class Watcher
    {
        private readonly Log log = new Log(Files.WatchLog);
        // Straight to this PC, whatever proxy the person has set for the internet.
        private readonly HttpClient http = new HttpClient(new HttpClientHandler { UseProxy = false }) { Timeout = TimeSpan.FromSeconds(5) };
        private readonly DateTime built = Stamp();
        private Door? door;
        private Control ui = null!;
        private CoverForm? cover;
        private bool sendPrograms;
        private IntPtr closing;
        private int attempts;
        private bool quiet;

        private static DateTime Stamp()
        {
            try { return File.GetLastWriteTimeUtc(Files.Own); } catch (Exception) { return DateTime.MinValue; }
        }

        public static int Run()
        {
            // One watcher to a desktop.
            using (var one = new Mutex(true, "Local\\SafeguardWatch", out var first))
            {
                if (!first) return 0;
                Application.EnableVisualStyles();
                Application.SetCompatibleTextRenderingDefault(false);
                var watcher = new Watcher { ui = new Control() };
                watcher.ui.CreateControl();
                var _ = watcher.ui.Handle;
                var thread = new Thread(watcher.Loop) { IsBackground = true, Name = "watch" };
                thread.SetApartmentState(ApartmentState.MTA);
                thread.Start();
                Application.Run();
                GC.KeepAlive(one);
                return 0;
            }
        }

        private void Loop()
        {
            log.Write("watching, version " + Files.Version);
            var n = 0;
            while (true)
            {
                try { Step(); }
                catch (Exception e)
                {
                    if (!quiet) log.Write("watch: " + e.Message);
                    quiet = true;
                    door = null;
                    Thread.Sleep(2000);
                }
                // A newer copy has taken this one's place: this one ends, and the service starts the new one.
                if (++n % 10 == 0 && Stamp() != built)
                {
                    log.Write("a newer copy is in place: ending");
                    Environment.Exit(0);
                }
                Thread.Sleep(1000);
            }
        }

        private void Step()
        {
            if (door == null) door = Door.Read();
            if (door == null) throw new InvalidOperationException("the service has not said where it is");

            var front = InFront.Look();
            var report = Json.Obj(
                ("app", front.Own ? "safeguard" : front.App),
                ("label", front.Own ? "Safeguard" : front.Label),
                ("browser", front.Browser),
                ("address", front.Reading?.Address),
                ("title", front.Own ? "" : front.Title),
                ("window", front.Window.ToInt64()),
                ("culture", CultureInfo.CurrentUICulture.Name));
            if (sendPrograms) report["programs"] = Open();

            var request = new HttpRequestMessage(HttpMethod.Post, door.Address + "/api/report")
            {
                Content = new StringContent(Json.Write(report), Encoding.UTF8, "application/json"),
            };
            request.Headers.Add("X-Safeguard-Key", door.Key);
            Dictionary<string, object?> reply;
            using (var response = http.SendAsync(request).GetAwaiter().GetResult())
            {
                if (response.StatusCode == HttpStatusCode.Unauthorized) { door = null; throw new InvalidOperationException("the key has changed"); }
                response.EnsureSuccessStatusCode();
                reply = Json.Parse(response.Content.ReadAsStringAsync().GetAwaiter().GetResult()).Map();
            }
            if (quiet) log.Write("watch: heard by the service again");
            quiet = false;

            sendPrograms = reply.Bool("programs");
            if (reply.Bool("lock")) Win.LockWorkStation();
            Act(reply.Str("act", "none"), reply.Get("cover") as Dictionary<string, object?>, front);
        }

        private void Act(string act, Dictionary<string, object?>? words, InFront front)
        {
            if (act == "none" || front.Own || front.Window == IntPtr.Zero)
            {
                closing = IntPtr.Zero;
                attempts = 0;
                return;
            }
            if (closing != front.Window) { closing = front.Window; attempts = 0; }
            attempts++;
            // Only while it is still what is in front: a moment has passed since it was looked at.
            if (Win.GetForegroundWindow() == front.Window)
            {
                switch (act)
                {
                    case "page":
                        // Closing the tab is tried three times, then the whole window is put away.
                        if (attempts > 3 || !Win.CloseTab()) Win.ShowWindow(front.Window, Win.Minimize);
                        break;
                    case "kill":
                        try { using (var process = Process.GetProcessById((int)front.Process)) process.Kill(); }
                        catch (Exception) { Win.ShowWindow(front.Window, Win.Minimize); }
                        break;
                    default:
                        Win.ShowWindow(front.Window, Win.Minimize);
                        break;
                }
            }
            if (words == null) return;
            var cover = Cover.FromJson(words);
            var screen = Screen.FromHandle(front.Window).WorkingArea;
            // Shown a moment later, so the keys that close the tab have reached the browser first.
            Thread.Sleep(150);
            ui.BeginInvoke(new Action(() => Present(cover, screen)));
        }

        private void Present(Cover words, Rectangle screen)
        {
            try
            {
                if (cover == null || cover.IsDisposed) cover = new CoverForm();
                cover.Present(words, screen);
            }
            catch (Exception e) { log.Write("cover: " + e.Message); }
        }

        // The programs that have a window open, for choosing one from on the pages.
        private static List<object?> Open()
        {
            var seen = new HashSet<uint>();
            var programs = new List<object?>();
            foreach (var window in Win.OpenWindows())
            {
                var (process, path) = Win.Owner(window);
                if (!seen.Add(process)) continue;
                if (path == null) continue;
                programs.Add(Json.Obj(("pid", (int)process), ("app", Win.NameOf(path)), ("label", Win.LabelOf(path)), ("spared", Win.PartOfWindows(path))));
            }
            return programs;
        }

        /// <summary>
        /// Writes what the watcher sees, once a second for a while, without telling the
        /// service or closing anything: for finding out why a page isn't being recognised.
        /// </summary>
        public static int Look(int seconds, TextWriter output)
        {
            output.WriteLine("Safeguard " + Files.Version + ", looking for " + seconds + " s. Bring the window to look at to the front.");
            for (var i = 0; i < seconds; i++)
            {
                try
                {
                    var front = InFront.Look();
                    output.WriteLine(DateTime.Now.ToString("HH:mm:ss") + "  " + (front.App.Length == 0 ? "(nothing)" : front.App) + "  \"" + front.Label + "\"  title \"" + front.Title + "\"");
                    if (front.Reading != null)
                    {
                        var r = front.Reading;
                        output.WriteLine("          page says   " + (r.Page ?? "(nothing)"));
                        output.WriteLine("          address bar " + (r.Bar ?? "(nothing)") + (r.Typing ? "  (being typed in)" : ""));
                        output.WriteLine("          taken as    " + (r.Address ?? "(nothing)") + "   website " + (Page.HostOf(r.Address) ?? "(none)") + "   short video " + (Feed.Video(r.Address) ?? "(no)"));
                        if (r.Error != null) output.WriteLine("          error       " + r.Error);
                    }
                }
                catch (Exception e) { output.WriteLine("          error       " + e); }
                output.Flush();
                Thread.Sleep(1000);
            }
            return 0;
        }
    }
}
