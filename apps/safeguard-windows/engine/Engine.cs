using System;
using System.Collections.Generic;
using System.Globalization;
using System.Linq;
using Safeguard.Core;

namespace Safeguard.Guard
{
    /// <summary>What the engine needs from the PC it runs on.</summary>
    public interface IHost
    {
        /// <summary>The clock, in milliseconds since 1970. It can be set by hand.</summary>
        long Wall();
        /// <summary>Milliseconds since the PC started. It can't.</summary>
        long Uptime();
        /// <summary>The time of day where the PC is.</summary>
        DateTime Time();
        /// <summary>What was last kept; null when nothing was.</summary>
        string? Read();
        void Keep(string state);
    }

    /// <summary>What became of something that was asked for.</summary>
    public sealed record Outcome(string Result)
    {
        /// <summary>Milliseconds it now waits, for "queued".</summary>
        public long Left { get; init; }
        /// <summary>When the working hours end, for "held".</summary>
        public string? Until { get; init; }
        public string? Ticket { get; init; }
        public int Seconds { get; init; }

        public Dictionary<string, object?> ToJson() =>
            Json.Obj(("result", Result), ("left", Left), ("until", Until), ("ticket", Ticket), ("seconds", Seconds));
    }

    /// <summary>
    /// The rules at work. On a PC Safeguard keeps two things: the filter that keeps adult
    /// content out, and a list of blocked websites. This keeps the book of them and of the
    /// waits, takes what the pages ask for, and says what the PC is to be made to do. It
    /// touches nothing of Windows itself, so it is tested on any computer.
    /// </summary>
    public sealed class Engine
    {
        /// <summary>How long the answer to taking a website off is held back.</summary>
        public const int Pause = 30;
        /// <summary>How long what is hidden stays in sight once it is shown.</summary>
        public const long ShownFor = 5 * 60_000L;

        private readonly object gate = new object();
        private readonly IHost host;
        private readonly string version;

        private Book book = new Book();
        private int boot;
        private string lang = "";
        // What has changed since it was last kept: something that matters at once, or only a wait that moved on.
        private bool dirty;
        private bool moved;
        private long kept;

        // What is hidden, and the websites on their way off.
        private bool lockWanted;
        private long shownUntil = -1;
        private long showAsked = -1;
        private readonly Dictionary<string, (Listed List, string Value, long NotBefore, long Expires)> tickets =
            new Dictionary<string, (Listed, string, long, long)>();
        private int ticketCount;

        public Engine(IHost host, string version)
        {
            this.host = host;
            this.version = version;
            Load();
        }

        public string Version => version;

        private Stamp Now() => new Stamp(host.Wall(), host.Uptime(), boot);

        private void Load()
        {
            var uptime = host.Uptime();
            Dictionary<string, object?>? m = null;
            try { m = Json.Parse(host.Read() ?? "") as Dictionary<string, object?>; } catch (FormatException) { }
            if (m == null)
            {
                // A first run starts with the filter on, which is what it is installed for, and
                // the usual working hours, and gives an hour in which things can be set as one wants them.
                boot = 1;
                book = Book.Starting(new Rules { SafeSearch = true, Work = Presets.Working }, Now());
                dirty = true;
                Save();
                return;
            }
            // The PC has started again when it has been running for less time than it had when this was last kept.
            boot = m.Int("boot", 1) + (uptime < m.Long("elapsed") ? 1 : 0);
            book = Codec.ReadBook(m.Get("book"));
            lang = m.Str("lang");
            book = book.At(Now(), host.Time());
            dirty = true;
            Save();
        }

        private void Save()
        {
            if (!dirty && !moved) return;
            var state = Json.Obj(("v", 2), ("boot", boot), ("elapsed", host.Uptime()), ("lang", lang), ("book", Codec.Write(book)));
            host.Keep(Json.Write(state));
            dirty = false;
            moved = false;
            kept = host.Uptime();
        }

        private void Set(Book next)
        {
            if (next.Equals(book)) return;
            // A wait that has only moved on is kept once a minute: it is measured from when
            // it was last seen, so nothing is lost by keeping it late.
            var same = next.Rules.Equals(book.Rules) &&
                next.Pending.Select(p => p.Change).SequenceEqual(book.Pending.Select(p => p.Change)) &&
                next.Fresh.Select(p => p.Change).SequenceEqual(book.Fresh.Select(p => p.Change));
            book = next;
            if (same) moved = true; else dirty = true;
        }

        // The book as it stands at this moment.
        private void Refresh() => Set(book.At(Now(), host.Time()));

        /// <summary>Moves the waits on. Called every second or so.</summary>
        public void Tick()
        {
            lock (gate)
            {
                Refresh();
                var now = host.Uptime();
                foreach (var gone in tickets.Where(t => t.Value.Expires < now).Select(t => t.Key).ToList()) tickets.Remove(gone);
                if (dirty || (moved && now - kept > 60_000)) Save();
            }
        }

        public Rules Rules { get { lock (gate) return book.Rules; } }

        /// <summary>The websites that are closed for the whole PC, whatever program asks for them.</summary>
        public Names ClosedSites() { lock (gate) return book.Rules.Sites; }

        // ---- What the pages ask for ----

        private Outcome Take(Change change)
        {
            var now = Now();
            var time = host.Time();
            Set(book.At(now, time));
            if (book.Held(change, time))
                return new Outcome("held") { Until = book.Rules.Work?.Until(time) is DateTime end ? Words.Clock(end) : null };
            var before = book;
            Set(book.Ask(change, now, time));
            Save();
            var waiting = book.Pending.FirstOrDefault(p => p.Change.Equals(change));
            if (waiting != null) return new Outcome("queued") { Left = waiting.Left };
            return new Outcome(before.Equals(book) ? "nothing" : "done");
        }

        // The rule book is the phone's, which keeps more than a PC is asked to: only these changes are taken here.
        private static bool Kept(Change change)
        {
            switch (change)
            {
                case Change.Add a: return a.List == Listed.Site;
                case Change.Drop d: return d.List == Listed.Site;
                case Change.Safe _:
                case Change.Wait _:
                case Change.Work _:
                case Change.Lock _:
                case Change.Unlock _:
                    return true;
                default: return false;
            }
        }

        /// <summary>
        /// Takes up a change asked for on the pages. Taking a website off the list doesn't come
        /// this way unless it was added a moment ago: it goes through <see cref="BeginRemoval"/>.
        /// </summary>
        public Outcome Ask(Change change)
        {
            lock (gate)
            {
                Refresh();
                if (!Kept(change)) return new Outcome("invalid");
                var clean = Clean(change);
                if (clean == null) return new Outcome("invalid");
                if (clean is Change.Drop && !book.Slip(clean)) return new Outcome("invalid");
                return Take(clean);
            }
        }

        // A website as the list keeps it: its bare name.
        private static Change? Clean(Change change)
        {
            if (!(change is Change.Add a)) return change;
            var v = a.Value.Trim();
            if (v.Length == 0 || v.Length > 100) return null;
            var site = Page.Site(v);
            return site == null ? null : new Change.Add(a.List, site);
        }

        public Outcome Cancel(string token)
        {
            lock (gate)
            {
                var waiting = book.Pending.FirstOrDefault(p => Token(p.Change) == token);
                if (waiting == null) return new Outcome("nothing");
                Set(book.Cancel(waiting.Change));
                Save();
                return new Outcome("done");
            }
        }

        /// <summary>
        /// Starts taking a website off the list. One added a moment ago comes off at once.
        /// Otherwise the answer is a ticket, good only once <see cref="Pause"/> seconds have
        /// gone by and the sentence has been typed.
        /// </summary>
        public Outcome BeginRemoval(Listed list, string value)
        {
            lock (gate)
            {
                if (list != Listed.Site) return new Outcome("invalid");
                Refresh();
                var drop = new Change.Drop(list, value);
                if (book.Slip(drop)) return Take(drop);
                if (!Shown) return new Outcome("hidden");
                if (!book.Rules.Of(list).Has(value)) return new Outcome("nothing");
                var time = host.Time();
                if (book.Held(drop, time))
                    return new Outcome("held") { Until = book.Rules.Work?.Until(time) is DateTime end ? Words.Clock(end) : null };
                var now = host.Uptime();
                var id = "t" + (++ticketCount) + "-" + (now % 100_000);
                tickets[id] = (list, value, now + Pause * 1000L, now + 15 * 60_000L);
                return new Outcome("ticket") { Ticket = id, Seconds = Pause };
            }
        }

        public Outcome ConfirmRemoval(string ticket, string typed)
        {
            lock (gate)
            {
                if (!tickets.TryGetValue(ticket, out var t)) return new Outcome("expired");
                var now = host.Uptime();
                if (now < t.NotBefore) return new Outcome("early") { Seconds = (int)((t.NotBefore - now + 999) / 1000) };
                if (!Typed.Same(typed, Words.PhraseEn) && !Typed.Same(typed, Words.PhraseAr)) return new Outcome("wrong");
                tickets.Remove(ticket);
                return Take(new Change.Drop(t.List, t.Value));
            }
        }

        /// <summary>Keeps a website on the list for good, once it has been typed out.</summary>
        public Outcome Forever(Listed list, string value, string typed)
        {
            lock (gate)
            {
                if (list != Listed.Site) return new Outcome("invalid");
                if (!Shown) return new Outcome("hidden");
                if (!book.Rules.Of(list).Has(value)) return new Outcome("nothing");
                if (!Typed.Same(typed, value)) return new Outcome("wrong");
                return Take(new Change.Forever(list, value));
            }
        }

        public void SetLanguage(string value)
        {
            lock (gate)
            {
                var next = value == "en" || value == "ar" ? value : "";
                if (next == lang) return;
                lang = next;
                dirty = true;
                Save();
            }
        }

        // ---- What is hidden ----

        private bool Shown => shownUntil >= 0 && host.Uptime() < shownUntil;

        /// <summary>Asks for what is hidden to be shown: the PC is locked, and signing in again shows it.</summary>
        public Outcome AskToShow()
        {
            lock (gate)
            {
                lockWanted = true;
                showAsked = host.Uptime();
                return new Outcome("locking");
            }
        }

        /// <summary>Whether the PC is to be locked now, which is said once for each time it was asked.</summary>
        public bool TakeLock()
        {
            lock (gate)
            {
                var wanted = lockWanted;
                lockWanted = false;
                return wanted;
            }
        }

        /// <summary>The PC was signed in to again. If that was asked for a moment ago, what is hidden is shown.</summary>
        public void SignedIn()
        {
            lock (gate)
            {
                var now = host.Uptime();
                if (showAsked >= 0 && now - showAsked < 3 * 60_000L) shownUntil = now + ShownFor;
                showAsked = -1;
            }
        }

        public void Hide()
        {
            lock (gate)
            {
                shownUntil = -1;
                showAsked = -1;
                tickets.Clear();
            }
        }

        // ---- What the pages show ----

        /// <summary>A name for a waiting change that doesn't give away what it is about.</summary>
        public static string Token(Change change)
        {
            var text = Json.Write(Codec.Write(change));
            ulong h = 14695981039346656037UL;
            foreach (var c in text) { h ^= c; h *= 1099511628211UL; }
            return h.ToString("x16", CultureInfo.InvariantCulture);
        }

        private Dictionary<string, object?> Waiting(Pending p, bool shown)
        {
            var change = Codec.Write(p.Change);
            // What is hidden is not named: a waiting change says "Stop blocking a website" and not which one.
            var secret = (p.Change is Change.Drop || p.Change is Change.Forever) && !shown;
            if (secret) change.Remove("value");
            // A wait that has run out and is still here is being held until the working hours end.
            var held = p.Left <= 0;
            return Json.Obj(("token", Token(p.Change)), ("change", change), ("left", Math.Max(0, p.Left)), ("held", held));
        }

        private Dictionary<string, object?> ListState(Listed list, bool shown)
        {
            var rules = book.Rules;
            var entries = rules.Of(list);
            List<object?>? items = null;
            if (shown)
            {
                items = new List<object?>();
                foreach (var value in entries)
                {
                    var leaving = book.Pending.FirstOrDefault(p => p.Change.Equals(new Change.Drop(list, value)));
                    var warming = book.Pending.FirstOrDefault(p => p.Change.Equals(new Change.Forever(list, value)));
                    var state =
                        rules.Forever(list).Has(value) ? "forever" :
                        warming != null ? "warming" :
                        leaving != null ? "leaving" :
                        book.Fresh.Any(f => f.Change.Equals(new Change.Add(list, value))) ? "fresh" : "plain";
                    var waiting = warming ?? leaving;
                    items.Add(Json.Obj(
                        ("value", value), ("state", state),
                        ("left", waiting == null ? 0 : Math.Max(0, waiting.Left)),
                        ("token", waiting == null ? null : Token(waiting.Change))));
                }
            }
            return Json.Obj(("count", entries.Count), ("items", items));
        }

        /// <summary>Everything the pages show, as it stands now.</summary>
        public Dictionary<string, object?> State()
        {
            lock (gate)
            {
                var time = host.Time();
                Set(book.At(Now(), time));
                var rules = book.Rules;
                var shown = Shown;
                var uptime = host.Uptime();
                var working = book.Working(time);
                var safeOff = book.Pending.FirstOrDefault(p => p.Change is Change.Safe);
                return Json.Obj(
                    ("version", version),
                    ("lang", lang),
                    ("clock", Words.Clock(time)),
                    ("locked", rules.Locked),
                    ("bound", rules.Bound),
                    ("waitHours", rules.WaitHours),
                    ("warmUpHours", Book.WarmUpHours),
                    ("working", working),
                    ("workingUntil", working && rules.Work!.Until(time) is DateTime end ? Words.Clock(end) : null),
                    ("work", Codec.Write(rules.Work)),
                    ("lists", Json.Obj(("site", ListState(Listed.Site, shown)))),
                    ("pending", book.Pending.Select(p => (object?)Waiting(p, shown)).ToList()),
                    ("safe", Json.Obj(("on", rules.SafeSearch), ("leaving", safeOff == null ? (object?)null : Math.Max(0, safeOff.Left)))),
                    ("shown", shown),
                    ("shownLeft", shown ? shownUntil - uptime : 0),
                    ("showAsked", showAsked >= 0 && uptime - showAsked < 3 * 60_000L),
                    ("pause", Pause),
                    ("phraseEn", Words.PhraseEn),
                    ("phraseAr", Words.PhraseAr));
            }
        }

        /// <summary>Keeps what has changed, for when the service is about to stop.</summary>
        public void Flush() { lock (gate) Save(); }
    }
}
