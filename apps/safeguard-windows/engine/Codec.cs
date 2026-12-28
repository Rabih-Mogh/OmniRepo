using System;
using System.Collections.Generic;
using System.Linq;
using Safeguard.Core;

namespace Safeguard.Guard
{
    /// <summary>The rules and the waiting changes as JSON, for the file they are kept in and for the pages.</summary>
    public static class Codec
    {
        public static object? Write(Hours? hours) =>
            hours == null ? null : Json.Obj(("from", hours.From), ("to", hours.To), ("days", hours.Days));

        public static Hours? ReadHours(object? value)
        {
            if (!(value is Dictionary<string, object?> m)) return null;
            return new Hours(Clamp(m.Int("from"), 0, 1439), Clamp(m.Int("to"), 0, 1439), m.Int("days") & Hours.EveryDay);
        }

        public static Dictionary<string, object?> Write(Limit limit) => Json.Obj(
            ("id", limit.Id), ("name", limit.Name), ("apps", limit.Apps.ToList()), ("sites", limit.Sites.ToList()),
            ("minutes", limit.MinutesPerDay), ("hours", Write(limit.Hours)));

        public static Limit ReadLimit(object? value)
        {
            var m = value.Map();
            var minutes = m.IntOrNull("minutes");
            return new Limit(m.Str("id"), m.Str("name"))
            {
                Apps = Names.From(m.Strings("apps").Select(a => a.Trim().ToLowerInvariant()).Where(a => a.Length > 0)),
                Sites = Names.From(m.Strings("sites").Select(s => Page.Site(s)).Where(s => s != null).Select(s => s!)),
                MinutesPerDay = minutes == null ? (int?)null : Clamp(minutes.Value, 0, 1440),
                Hours = ReadHours(m.Get("hours")),
            };
        }

        public static Dictionary<string, object?> Write(Rules rules) => Json.Obj(
            ("limits", rules.Limits.Select(Write).ToList()),
            ("sites", rules.Sites.ToList()), ("keywords", rules.Keywords.ToList()), ("apps", rules.Apps.ToList()),
            ("wait", rules.WaitHours), ("locked", rules.Locked),
            ("foreverSites", rules.ForeverSites.ToList()), ("foreverKeywords", rules.ForeverKeywords.ToList()), ("foreverApps", rules.ForeverApps.ToList()),
            ("safe", rules.SafeSearch), ("feed", rules.FeedSwipes), ("work", Write(rules.Work)));

        public static Rules ReadRules(object? value)
        {
            var m = value.Map();
            return new Rules
            {
                Limits = m.Get("limits").List().Select(ReadLimit).Where(l => l.Id.Length > 0).ToSeq(),
                Sites = Names.From(m.Strings("sites")),
                Keywords = Names.From(m.Strings("keywords")),
                Apps = Names.From(m.Strings("apps")),
                WaitHours = Clamp(m.Int("wait", 24), 1, 168),
                Locked = m.Bool("locked"),
                ForeverSites = Names.From(m.Strings("foreverSites")),
                ForeverKeywords = Names.From(m.Strings("foreverKeywords")),
                ForeverApps = Names.From(m.Strings("foreverApps")),
                SafeSearch = m.Bool("safe"),
                FeedSwipes = m.IntOrNull("feed"),
                Work = ReadHours(m.Get("work")),
            };
        }

        public static string Name(Listed list) => list == Listed.Site ? "site" : list == Listed.Keyword ? "keyword" : "app";

        public static Listed? ReadListed(string name) =>
            name == "site" ? Listed.Site : name == "keyword" ? Listed.Keyword : name == "app" ? Listed.App : (Listed?)null;

        public static Dictionary<string, object?> Write(Change change)
        {
            switch (change)
            {
                case Change.Add a: return Json.Obj(("kind", "add"), ("list", Name(a.List)), ("value", a.Value));
                case Change.Drop d: return Json.Obj(("kind", "drop"), ("list", Name(d.List)), ("value", d.Value));
                case Change.Forever f: return Json.Obj(("kind", "forever"), ("list", Name(f.List)), ("value", f.Value));
                case Change.PutLimit p: return Json.Obj(("kind", "limit"), ("limit", Write(p.Limit)));
                case Change.DropLimit d: return Json.Obj(("kind", "dropLimit"), ("id", d.Id));
                case Change.Wait w: return Json.Obj(("kind", "wait"), ("hours", w.Hours));
                case Change.Safe s: return Json.Obj(("kind", "safe"), ("on", s.Enabled));
                case Change.Feed f: return Json.Obj(("kind", "feed"), ("swipes", f.Swipes));
                case Change.Work w: return Json.Obj(("kind", "work"), ("hours", Write(w.Hours)));
                case Change.Lock _: return Json.Obj(("kind", "lock"));
                case Change.Unlock _: return Json.Obj(("kind", "unlock"));
                default: throw new InvalidOperationException();
            }
        }

        /// <summary>The change <paramref name="value"/> describes; null when it describes none.</summary>
        public static Change? ReadChange(object? value)
        {
            var m = value.Map();
            var kind = m.Str("kind");
            switch (kind)
            {
                case "add":
                case "drop":
                case "forever":
                    var list = ReadListed(m.Str("list"));
                    var entry = m.Str("value").Trim();
                    if (list == null || entry.Length == 0 || entry.Length > 200) return null;
                    return kind == "add" ? new Change.Add(list.Value, entry) : kind == "drop" ? (Change)new Change.Drop(list.Value, entry) : new Change.Forever(list.Value, entry);
                case "limit":
                    var limit = ReadLimit(m.Get("limit"));
                    return limit.Id.Length == 0 ? null : new Change.PutLimit(limit);
                case "dropLimit": return m.Str("id").Length == 0 ? null : new Change.DropLimit(m.Str("id"));
                case "wait": return new Change.Wait(Clamp(m.Int("hours", 24), 1, 168));
                case "safe": return new Change.Safe(m.Bool("on"));
                case "feed":
                    var swipes = m.IntOrNull("swipes");
                    return new Change.Feed(swipes == null ? (int?)null : Clamp(swipes.Value, 0, 10_000));
                case "work": return new Change.Work(ReadHours(m.Get("hours")));
                case "lock": return new Change.Lock();
                case "unlock": return new Change.Unlock();
                default: return null;
            }
        }

        public static Dictionary<string, object?> Write(Pending p) => Json.Obj(
            ("change", Write(p.Change)), ("left", p.Left), ("wall", p.Seen.Wall), ("elapsed", p.Seen.Elapsed), ("boot", p.Seen.Boot));

        public static Pending? ReadPending(object? value)
        {
            var m = value.Map();
            var change = ReadChange(m.Get("change"));
            return change == null ? null : new Pending(change, m.Long("left"), new Stamp(m.Long("wall"), m.Long("elapsed"), m.Int("boot")));
        }

        public static Dictionary<string, object?> Write(Book book) => Json.Obj(
            ("rules", Write(book.Rules)), ("pending", book.Pending.Select(Write).ToList()), ("fresh", book.Fresh.Select(Write).ToList()));

        public static Book ReadBook(object? value)
        {
            var m = value.Map();
            return new Book(
                ReadRules(m.Get("rules")),
                m.Get("pending").List().Select(ReadPending).Where(p => p != null).Select(p => p!),
                m.Get("fresh").List().Select(ReadPending).Where(p => p != null).Select(p => p!));
        }

        private static int Clamp(int value, int low, int high) => value < low ? low : value > high ? high : value;
    }
}
