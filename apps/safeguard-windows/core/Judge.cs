using System;
using System.Collections.Generic;
using System.Linq;

namespace Safeguard.Core
{
    /// <summary>The window in front of the user.</summary>
    public sealed record Front
    {
        /// <summary>The program's name: its file without ".exe", in small letters.</summary>
        public string App { get; init; } = "";
        /// <summary>The program's name as its maker gave it, which is what Windows shows.</summary>
        public string Label { get; init; } = "";
        public bool Browser { get; init; }
        /// <summary>What the browser's address bar says, when it could be read.</summary>
        public string? Address { get; init; }
        /// <summary>The window's title, which for a browser is the page's.</summary>
        public string Title { get; init; } = "";
    }

    /// <summary>Why something was closed.</summary>
    public abstract record Why
    {
        public sealed record Hours(string Name, DateTime? Until) : Why;
        public sealed record Spent(string Name, int Minutes) : Why;
        public sealed record Never(string Name) : Why;
        public sealed record Site(string Name) : Why;
        public sealed record Keyword(string Word) : Why;
        /// <summary>The day's limit of scrolling on through short videos is used up.</summary>
        public sealed record Feed(int Limit) : Why;
        /// <summary>Nothing is watching, so what has a limit stays closed until something is.</summary>
        public sealed record Unwatched(string Name) : Why;
    }

    public abstract record Verdict
    {
        public sealed record Free : Verdict;

        /// <summary>Allowed, and the time spent counts against the limit with this id.</summary>
        public sealed record Counting(string Limit) : Verdict;

        /// <summary><see cref="Page"/> when what is closed is a page inside a browser and not the program itself.</summary>
        public sealed record Closed(Why Why, bool Page) : Verdict;
    }

    public static class Judge
    {
        /// <summary>The name <paramref name="app"/> goes by on the lists: without ".exe", in small letters.</summary>
        public static string Program(string app)
        {
            var name = app.Trim().ToLowerInvariant();
            return name.EndsWith(".exe", StringComparison.Ordinal) ? name.Substring(0, name.Length - 4) : name;
        }

        /// <summary>The entry on the list of blocked programs that the program <paramref name="app"/>, called <paramref name="label"/> by its maker, falls under.</summary>
        public static string? Named(Rules rules, string app, string label)
        {
            var program = Program(app);
            return rules.Apps.FirstOrDefault(name => Program(name) == program || Page.Mentions(label, name) || Page.Mentions(program, name));
        }

        /// <summary>The limit that covers the program <paramref name="app"/>, if one does.</summary>
        public static Limit? Limiting(Rules rules, string app)
        {
            var program = Program(app);
            return rules.Limits.FirstOrDefault(l => l.Apps.Has(program));
        }

        /// <summary>What to do about <paramref name="front"/> at <paramref name="now"/>; <paramref name="usedSeconds"/> is today's use of a limit.</summary>
        public static Verdict Look(Rules rules, Front front, DateTime now, Func<string, long> usedSeconds)
        {
            var named = Named(rules, front.App, front.Label);
            if (named != null) return new Verdict.Closed(new Why.Never(named), false);

            var host = front.Browser ? Page.HostOf(front.Address) : null;
            if (front.Browser)
            {
                if (host != null)
                {
                    var site = rules.Sites.FirstOrDefault(s => Page.On(host, s));
                    if (site != null) return new Verdict.Closed(new Why.Site(site), true);
                }
                var word = rules.Keywords.FirstOrDefault(w => Page.Mentions(front.Address, w) || Page.Mentions(front.Title, w));
                if (word != null) return new Verdict.Closed(new Why.Keyword(word), true);
            }

            var program = Program(front.App);
            string? counting = null;
            foreach (var limit in rules.Limits)
            {
                var app = limit.Apps.Has(program);
                var onSite = host != null && limit.Sites.Any(s => Page.On(host, s));
                if (!app && !onSite) continue;
                if (limit.Hours != null && limit.Hours.Holds(now))
                    return new Verdict.Closed(new Why.Hours(limit.Name, limit.Hours.Until(now)), !app);
                if (limit.MinutesPerDay != null && usedSeconds(limit.Id) >= limit.MinutesPerDay.Value * 60L)
                    return new Verdict.Closed(new Why.Spent(limit.Name, limit.MinutesPerDay.Value), !app);
                if (counting == null) counting = limit.Id;
            }
            return counting != null ? (Verdict)new Verdict.Counting(counting) : new Verdict.Free();
        }
    }
}
