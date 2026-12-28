using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Linq;
using System.Threading;
using Safeguard.Core;
using Safeguard.Guard;

namespace Safeguard.Tests
{
    /// <summary>
    /// The settings pages served against a made-up PC, to look at them on a computer that isn't
    /// running Windows: <c>dotnet run --project tests -- pages [full|new] [port] [yyyy-MM-ddTHH:mm]</c>.
    /// The engine and the pages server are the real ones; the watcher is played by a thread here.
    /// </summary>
    public static class Pages
    {
        private sealed class MadeUp : IHost
        {
            private readonly Stopwatch running = Stopwatch.StartNew();
            private readonly DateTime start;
            private string? kept;
            private long skipped;
            public MadeUp(DateTime? at) { start = at ?? DateTime.Now; }
            public long Wall() => new DateTimeOffset(Time().ToUniversalTime()).ToUnixTimeMilliseconds();
            public long Uptime() => 3_600_000 + skipped + running.ElapsedMilliseconds;
            public DateTime Time() => start + running.Elapsed + TimeSpan.FromMilliseconds(skipped);
            public void Skip(long ms) { skipped += ms; }
            public string? Read() => kept;
            public void Keep(string state) { kept = state; }
        }

        public static int Serve(string[] args)
        {
            var scene = args.Length > 0 ? args[0] : "full";
            var port = args.Length > 1 ? int.Parse(args[1]) : 8765;
            var at = args.Length > 2 ? DateTime.Parse(args[2]) : (DateTime?)null;
            var pc = new MadeUp(at);
            var engine = new Engine(pc, "0.1 preview");
            engine.Session(true);

            var desk = new Front { App = "explorer", Label = "Windows Explorer" };
            var open = new List<Running>
            {
                new Running(100, "chrome", "Google Chrome"), new Running(101, "steam", "Steam"),
                new Running(102, "vlc", "VLC media player"), new Running(103, "explorer", "Windows Explorer") { Spared = true },
            };
            engine.Report(desk, 1, null, open);

            if (scene == "full")
            {
                // Some of today's allowance used: ten minutes on the first limit's first website.
                var first = engine.Rules.Limits.FirstOrDefault();
                if (first != null && first.Sites.Count > 0)
                {
                    var there = new Front { App = "chrome", Label = "Google Chrome", Browser = true, Address = "https://www." + first.Sites.First() + "/", Title = "" };
                    engine.Report(there, 1, null, null);
                    for (var i = 0; i < 150; i++) { pc.Skip(4000); engine.Report(there, 1, null, null); }
                    engine.Report(desk, 1, null, open);
                }
                foreach (var name in new[] { "reddit.com", "example-games.com", "news.example.org" }) engine.Ask(new Change.Add(Listed.Site, name));
                foreach (var word in new[] { "casino", "slots" }) engine.Ask(new Change.Add(Listed.Keyword, word));
                engine.Ask(new Change.Add(Listed.App, "steam"));
                engine.Ask(new Change.Safe(true));
                engine.Ask(new Change.Feed(20));
                pc.Skip(6 * 60_000);
                engine.Tick();
                engine.Ask(new Change.Add(Listed.Site, "added-just-now.example"));
                engine.Ask(new Change.Lock());
                // One entry on its way off, taken off the slow way: shown, the hold sat through, the sentence typed.
                engine.Report(desk, 1, null, open);
                engine.AskToShow();
                engine.SignedIn();
                var ticket = engine.BeginRemoval(Listed.Site, "news.example.org").Ticket;
                pc.Skip(31_000);
                if (ticket != null) engine.ConfirmRemoval(ticket, Words.PhraseEn);
                engine.Report(desk, 1, null, open);
                engine.Hide();
                engine.Ask(new Change.Wait(12));
            }

            var site = new Site(engine, port, "preview")
            {
                Safe = () => Json.Obj(
                    ("state", engine.Rules.SafeSearch ? "working" : "off"),
                    ("detail", engine.Rules.SafeSearch ? "Wi-Fi: 127.0.0.1" : null)),
                Log = Console.WriteLine,
            };
            site.Start();
            Console.WriteLine("Pages at http://127.0.0.1:" + port + "/#k=preview  (" + scene + ")");

            // The watcher's part: it reports what is in front, and when asked to lock the PC it
            // "signs in" again two seconds later.
            while (true)
            {
                Thread.Sleep(1000);
                engine.Tick();
                var reply = engine.Report(desk, 1, null, open);
                if (reply.Lock)
                {
                    Thread.Sleep(2000);
                    engine.SignedIn();
                }
            }
        }
    }
}
