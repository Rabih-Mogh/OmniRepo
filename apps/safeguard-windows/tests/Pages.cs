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
    /// The engine and the pages server are the real ones; the PC being locked and signed in to again is played here.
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
            var engine = new Engine(pc, "0.2 preview");

            if (scene == "full")
            {
                foreach (var name in new[] { "reddit.com", "example-games.com", "news.example.org" }) engine.Ask(new Change.Add(Listed.Site, name));
                pc.Skip(6 * 60_000);
                engine.Tick();
                engine.Ask(new Change.Add(Listed.Site, "added-just-now.example"));
                engine.Ask(new Change.Lock());
                // One website on its way off, taken off the slow way: shown, the hold sat through, the sentence typed.
                engine.AskToShow();
                engine.TakeLock();
                engine.SignedIn();
                var ticket = engine.BeginRemoval(Listed.Site, "news.example.org").Ticket;
                pc.Skip(31_000);
                if (ticket != null) engine.ConfirmRemoval(ticket, Words.PhraseEn);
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

            // The service's part: when asked to lock the PC, it is "signed in to" again two seconds later.
            while (true)
            {
                Thread.Sleep(1000);
                engine.Tick();
                if (engine.TakeLock())
                {
                    Thread.Sleep(2000);
                    engine.SignedIn();
                }
            }
        }
    }
}
