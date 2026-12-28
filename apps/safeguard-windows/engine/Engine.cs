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

    /// <summary>A program that is running.</summary>
    public sealed record Running(int Pid, string App, string Label)
    {
        /// <summary>Part of Windows itself, or something that runs without a user: never closed.</summary>
        public bool Spared { get; init; }
    }

    /// <summary>What the watcher is to do about what it reported.</summary>
    public sealed record Reply
    {
        /// <summary>"none"; "page" to close the browser's tab; "app" to put the program's window away; "kill" to end the program.</summary>
        public string Act { get; init; } = "none";
        public Cover? Cover { get; init; }
        /// <summary>The watcher is to lock the PC, so that signing in again shows what is hidden.</summary>
        public bool Lock { get; init; }
        /// <summary>The watcher is to send the programs that have a window, for choosing from.</summary>
        public bool Programs { get; init; }
        public string Version { get; init; } = "";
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
    /// The rules at work: it keeps the book and the day's use, decides what the watcher is to
    /// close, takes what the pages ask for, and says what the PC is to be made to do. It
    /// touches nothing of Windows itself, so it is tested on any computer.
    /// </summary>
    public sealed class Engine
    {
        /// <summary>How long without a word from the watcher before nothing is taken to be watching.</summary>
        public const long Quiet = 20_000;
        /// <summary>A gap between two ticks longer than this is the PC having slept.</summary>
        public const long Jump = 10_000;
        /// <summary>How long the answer to taking an entry off is held back.</summary>
        public const int Pause = 30;
        /// <summary>How long what is hidden stays in sight once it is shown.</summary>
        public const long ShownFor = 5 * 60_000L;

        private readonly object gate = new object();
        private readonly IHost host;
        private readonly string version;

        private Book book = new Book();
        private int boot;
        private string day = "";
        private readonly Dictionary<string, long> used = new Dictionary<string, long>();
        private int swipes;
        private string lang = "";
        // What has changed since it was last kept: something that matters at once, or only the day's use.
        private bool dirty;
        private bool usedDirty;
        private long kept;

        // The watcher.
        private long startedAt;
        private long tickedAt = -1;
        private long heardAt = -1;
        private long lastReport = -1;
        private string culture = "en";
        private long sessionSince = -1;
        private List<Running> programs = new List<Running>();
        private long programsWanted = -1;
        private bool lockWanted;

        // Short videos: the one last seen, in which window, and one that was scrolled to past the limit.
        private string? video;
        private long videoWindow;
        private string? barred;

        // What is hidden, and the entries on their way off.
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
            startedAt = uptime;
            Dictionary<string, object?>? m = null;
            try { m = Json.Parse(host.Read() ?? "") as Dictionary<string, object?>; } catch (FormatException) { }
            if (m == null)
            {
                // A first run starts with the three limits most people come for and the usual working
                // hours, and gives an hour in which those limits can be set as one wants them.
                boot = 1;
                book = Book.Starting(new Rules { Limits = Presets.Limits, Work = Presets.Working }, Now());
                day = Day(host.Time());
                dirty = true;
                Save();
                return;
            }
            // The PC has started again when it has been running for less time than it had when this was last kept.
            boot = m.Int("boot", 1) + (uptime < m.Long("elapsed") ? 1 : 0);
            book = Codec.ReadBook(m.Get("book"));
            lang = m.Str("lang");
            var u = m.Get("used").Map();
            day = u.Str("day");
            swipes = u.Int("swipes");
            foreach (var pair in u.Get("ms").Map()) if (pair.Value is double d) used[pair.Key] = (long)d;
            Roll();
            book = book.At(Now(), host.Time());
            dirty = true;
            Save();
        }

        private static string Day(DateTime t) => t.ToString("yyyy-MM-dd", CultureInfo.InvariantCulture);

        // A new day starts with nothing used.
        private void Roll()
        {
            var today = Day(host.Time());
            if (today == day) return;
            day = today;
            used.Clear();
            swipes = 0;
            barred = null;
            dirty = true;
        }

        private void Save()
        {
            if (!dirty && !usedDirty) return;
            var state = Json.Obj(
                ("v", 1), ("boot", boot), ("elapsed", host.Uptime()), ("lang", lang),
                ("book", Codec.Write(book)),
                ("used", Json.Obj(("day", day), ("swipes", swipes), ("ms", used.ToDictionary(p => p.Key, p => (object?)p.Value)))));
            host.Keep(Json.Write(state));
            dirty = false;
            usedDirty = false;
            kept = host.Uptime();
        }

        private void Set(Book next)
        {
            if (next.Equals(book)) return;
            // A wait that has only moved on is kept with the day's use, once a minute: it is
            // measured from when it was last seen, so nothing is lost by keeping it late.
            var same = next.Rules.Equals(book.Rules) &&
                next.Pending.Select(p => p.Change).SequenceEqual(book.Pending.Select(p => p.Change)) &&
                next.Fresh.Select(p => p.Change).SequenceEqual(book.Fresh.Select(p => p.Change));
            book = next;
            if (same) usedDirty = true; else dirty = true;
        }

        // The book as it stands at this moment.
        private void Refresh() => Set(book.At(Now(), host.Time()));

        /// <summary>Moves the waits on. Called every second or so.</summary>
        public void Tick()
        {
            lock (gate)
            {
                Roll();
                Set(book.At(Now(), host.Time()));
                var now = host.Uptime();
                // Time that went by without this being called is the PC asleep, or held up: the
                // watcher was held up with it, and is given as long to speak as when it starts.
                if (tickedAt >= 0 && now - tickedAt > Jump) startedAt = now;
                tickedAt = now;
                foreach (var gone in tickets.Where(t => t.Value.Expires < now).Select(t => t.Key).ToList()) tickets.Remove(gone);
                // The day's use changes every second; it is kept once a minute, and anything else at once.
                if (dirty || (usedDirty && now - kept > 60_000)) Save();
            }
        }

        public Rules Rules { get { lock (gate) return book.Rules; } }

        // ---- The watcher ----

        /// <summary>Whether a user is signed in, which is when something ought to be watching.</summary>
        public void Session(bool active)
        {
            lock (gate)
            {
                if (active && sessionSince < 0) sessionSince = host.Uptime();
                if (!active) sessionSince = -1;
            }
        }

        /// <summary>Whether the watcher has been heard from lately.</summary>
        public bool Watching => Heard(Quiet);

        /// <summary>Whether the watcher has said anything in the last <paramref name="within"/> milliseconds.</summary>
        public bool Heard(long within) { lock (gate) return heardAt >= 0 && host.Uptime() - heardAt <= within; }

        /// <summary>
        /// Whether nothing is watching though something should be: a user is signed in and the
        /// watcher has been quiet for too long. A locked Safeguard then keeps what has a limit
        /// closed, so that ending the watcher gains nothing.
        /// </summary>
        public bool Unwatched
        {
            get
            {
                lock (gate)
                {
                    if (!book.Rules.Locked || sessionSince < 0) return false;
                    var since = Math.Max(Math.Max(heardAt, sessionSince), startedAt);
                    return host.Uptime() - since > Quiet;
                }
            }
        }

        /// <summary>What to do about the window the watcher sees in front.</summary>
        public Reply Report(Front front, long window, string? watcherCulture, IEnumerable<Running>? running)
        {
            lock (gate)
            {
                Roll();
                var uptime = host.Uptime();
                var time = host.Time();
                var gone = lastReport < 0 ? 0 : Math.Min(Math.Max(uptime - lastReport, 0), 5_000);
                lastReport = uptime;
                heardAt = uptime;
                if (watcherCulture != null) culture = Words.Language(watcherCulture);
                if (running != null) programs = running.ToList();

                var verdict = Judge.Look(book.Rules, front, time, id => (used.TryGetValue(id, out var ms) ? ms : 0) / 1000);
                if (!(verdict is Verdict.Closed)) verdict = Scrolled(front, window) ?? verdict;
                if (verdict is Verdict.Counting counting && gone > 0)
                {
                    used[counting.Limit] = (used.TryGetValue(counting.Limit, out var ms) ? ms : 0) + gone;
                    usedDirty = true;
                }

                var reply = new Reply
                {
                    Version = version,
                    Lock = lockWanted,
                    Programs = programsWanted >= 0 && uptime - programsWanted < 15_000,
                };
                lockWanted = false;
                if (verdict is Verdict.Closed closed)
                {
                    reply = reply with
                    {
                        Act = closed.Why is Why.Never ? "kill" : closed.Page ? "page" : "app",
                        Cover = Words.For(closed.Why, time, lang.Length > 0 ? lang : culture),
                    };
                }
                return reply;
            }
        }

        // Going on from one short video to the next is counted, and closed once the day's count is used up.
        private Verdict? Scrolled(Front front, long window)
        {
            var limit = book.Rules.FeedSwipes;
            var now = front.Browser ? Core.Feed.Video(front.Address) : null;
            if (now == null)
            {
                // A browser on some other page has left the videos. Another program in front has only covered them.
                if (front.Browser) { video = null; barred = null; }
                return null;
            }
            if (limit == null) { video = now; videoWindow = window; barred = null; return null; }
            if (now == barred) return new Verdict.Closed(new Why.Feed(limit.Value), true);
            if (video == null || window != videoWindow)
            {
                // Opened, from a link say: a video like any other.
                video = now;
                videoWindow = window;
                return null;
            }
            if (now == video) return null;
            if (swipes >= limit.Value)
            {
                barred = now;
                return new Verdict.Closed(new Why.Feed(limit.Value), true);
            }
            swipes++;
            usedDirty = true;
            video = now;
            return null;
        }

        /// <summary>The programs among <paramref name="running"/> that are to be ended.</summary>
        public List<Running> Sweep(IEnumerable<Running> running)
        {
            lock (gate)
            {
                var rules = book.Rules;
                var unwatched = Unwatched;
                return running.Where(r => !r.Spared &&
                    (Judge.Named(rules, r.App, r.Label) != null || (unwatched && Judge.Limiting(rules, r.App) != null))).ToList();
            }
        }

        /// <summary>The websites that are to be closed for the whole PC, whatever program asks for them.</summary>
        public Names ClosedSites()
        {
            lock (gate)
            {
                var sites = book.Rules.Sites;
                if (Unwatched) foreach (var limit in book.Rules.Limits) sites = sites.Plus(limit.Sites);
                return sites;
            }
        }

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

        /// <summary>
        /// Takes up a change asked for on the pages. Taking an entry off a list doesn't come
        /// this way unless it was added a moment ago: it goes through <see cref="BeginRemoval"/>.
        /// </summary>
        public Outcome Ask(Change change)
        {
            lock (gate)
            {
                Refresh();
                var clean = Clean(change);
                if (clean == null) return new Outcome("invalid");
                if (clean is Change.Forever) return new Outcome("invalid");
                if (clean is Change.Drop && !book.Slip(clean)) return new Outcome("invalid");
                return Take(clean);
            }
        }

        // An entry as the lists keep it: a website as its bare name, a word or a program's name with no space around it.
        private static Change? Clean(Change change)
        {
            switch (change)
            {
                case Change.Add a:
                    var added = Entry(a.List, a.Value);
                    return added == null ? null : new Change.Add(a.List, added);
                case Change.PutLimit p:
                    var name = p.Limit.Name.Trim();
                    if (name.Length == 0 || name.Length > 60 || p.Limit.Id.Length > 60) return null;
                    return new Change.PutLimit(p.Limit with { Name = name });
                default: return change;
            }
        }

        private static string? Entry(Listed list, string value)
        {
            var v = value.Trim();
            if (v.Length == 0 || v.Length > 100) return null;
            return list == Listed.Site ? Page.Site(v) : v;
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
        /// Starts taking an entry off a list. One added a moment ago comes off at once.
        /// Otherwise the answer is a ticket, good only once <see cref="Pause"/> seconds have
        /// gone by and the sentence has been typed.
        /// </summary>
        public Outcome BeginRemoval(Listed list, string value)
        {
            lock (gate)
            {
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

        /// <summary>Keeps an entry on its list for good, once it has been typed out.</summary>
        public Outcome Forever(Listed list, string value, string typed)
        {
            lock (gate)
            {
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

        /// <summary>Asks for what is hidden to be shown: the watcher locks the PC, and signing in again shows it.</summary>
        public Outcome AskToShow()
        {
            lock (gate)
            {
                if (!(heardAt >= 0 && host.Uptime() - heardAt <= Quiet)) return new Outcome("unwatched");
                lockWanted = true;
                showAsked = host.Uptime();
                return new Outcome("locking");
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

        public void WantPrograms() { lock (gate) programsWanted = host.Uptime(); }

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
                Roll();
                var time = host.Time();
                Set(book.At(Now(), time));
                var rules = book.Rules;
                var shown = Shown;
                var uptime = host.Uptime();
                var limits = rules.Limits.Select(l =>
                {
                    var spent = used.TryGetValue(l.Id, out var ms) ? ms / 1000 : 0;
                    var closed = l.Hours != null && l.Hours.Holds(time);
                    var until = closed ? l.Hours!.Until(time) : null;
                    var m = Codec.Write(l);
                    m["usedSeconds"] = spent;
                    m["state"] = closed ? "hours" : l.MinutesPerDay != null && spent >= l.MinutesPerDay.Value * 60L ? "spent" : "open";
                    m["until"] = until == null ? null : Words.Clock(until.Value);
                    m["waiting"] = book.Pending.Any(p => p.Change.LimitId == l.Id || p.Change.Equals(new Change.DropLimit(l.Id)));
                    return (object?)m;
                }).ToList();
                var working = book.Working(time);
                var safeOff = book.Pending.FirstOrDefault(p => p.Change is Change.Safe);
                return Json.Obj(
                    ("version", version),
                    ("lang", lang),
                    ("culture", culture),
                    ("clock", Words.Clock(time)),
                    ("watching", heardAt >= 0 && uptime - heardAt <= Quiet),
                    ("locked", rules.Locked),
                    ("bound", rules.Bound),
                    ("waitHours", rules.WaitHours),
                    ("warmUpHours", Book.WarmUpHours),
                    ("working", working),
                    ("workingUntil", working && rules.Work!.Until(time) is DateTime end ? Words.Clock(end) : null),
                    ("work", Codec.Write(rules.Work)),
                    ("limits", limits),
                    ("lists", Json.Obj(
                        ("site", ListState(Listed.Site, shown)), ("keyword", ListState(Listed.Keyword, shown)), ("app", ListState(Listed.App, shown)))),
                    ("pending", book.Pending.Select(p => (object?)Waiting(p, shown)).ToList()),
                    ("safe", Json.Obj(("on", rules.SafeSearch), ("leaving", safeOff == null ? (object?)null : Math.Max(0, safeOff.Left)))),
                    ("feed", Json.Obj(("limit", rules.FeedSwipes), ("used", swipes))),
                    ("shown", shown),
                    ("shownLeft", shown ? shownUntil - uptime : 0),
                    ("showAsked", showAsked >= 0 && uptime - showAsked < 3 * 60_000L),
                    ("pause", Pause),
                    ("phraseEn", Words.PhraseEn),
                    ("phraseAr", Words.PhraseAr));
            }
        }

        /// <summary>The programs that have a window, as the watcher last saw them, for choosing from.</summary>
        public List<object?> Programs()
        {
            lock (gate)
            {
                return programs.Where(p => !p.Spared)
                    .GroupBy(p => p.App).Select(g => g.First()).OrderBy(p => p.Label, StringComparer.OrdinalIgnoreCase)
                    .Select(p => (object?)Json.Obj(("app", p.App), ("label", p.Label.Length > 0 ? p.Label : p.App))).ToList();
            }
        }

        /// <summary>Keeps what has changed, for when the service is about to stop.</summary>
        public void Flush() { lock (gate) Save(); }
    }
}
