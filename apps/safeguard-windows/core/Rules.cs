using System;
using System.Collections.Generic;
using System.Linq;

namespace Safeguard.Core
{
    /// <summary>
    /// Hours of the week during which something stays closed: from From to To, counted in
    /// minutes from midnight, starting on each of Days. A To earlier than From runs past
    /// midnight into the next day; the two being equal means the whole day.
    /// </summary>
    public sealed record Hours(int From, int To, int Days)
    {
        /// <summary>The days as a mask: bit 0 is Sunday, bit 6 Saturday.</summary>
        public static int Mask(params DayOfWeek[] days) => days.Aggregate(0, (m, d) => m | (1 << (int)d));
        public const int EveryDay = 127;
        /// <summary>Monday to Friday.</summary>
        public const int Weekdays = 62;

        public bool On(DayOfWeek day) => (Days & (1 << (int)day)) != 0;

        public bool Holds(DayOfWeek day, int minute)
        {
            if (From == To) return On(day);
            if (From < To) return On(day) && minute >= From && minute < To;
            var before = (DayOfWeek)(((int)day + 6) % 7);
            return (On(day) && minute >= From) || (On(before) && minute < To);
        }

        public bool Holds(DateTime at) => Holds(at.DayOfWeek, at.Hour * 60 + at.Minute);

        /// <summary>When the hours that hold at <paramref name="at"/> end; null when they never do.</summary>
        public DateTime? Until(DateTime at)
        {
            var t = new DateTime(at.Year, at.Month, at.Day, at.Hour, at.Minute, 0);
            for (var i = 0; i < 8 * 24 * 60; i++)
            {
                if (!Holds(t)) return t;
                t = t.AddMinutes(1);
            }
            return null;
        }

        /// <summary>Whether these are closed at every minute of the week that <paramref name="other"/> is.</summary>
        public bool Covers(Hours other)
        {
            for (var day = 0; day < 7; day++)
                for (var minute = 0; minute < 24 * 60; minute++)
                    if (other.Holds((DayOfWeek)day, minute) && !Holds((DayOfWeek)day, minute)) return false;
            return true;
        }
    }

    /// <summary>
    /// A group of programs and websites that share one daily allowance and one set of closed
    /// hours: a game and its website, say, or youtube.com in any browser.
    /// </summary>
    public sealed record Limit(string Id, string Name)
    {
        /// <summary>Program names, as their files are called without ".exe", in small letters.</summary>
        public Names Apps { get; init; } = Names.None;
        public Names Sites { get; init; } = Names.None;
        /// <summary>Minutes it may be used each day; null for as long as one likes.</summary>
        public int? MinutesPerDay { get; init; }
        public Hours? Hours { get; init; }

        /// <summary>Whether this closes everything <paramref name="old"/> closes, at least as much of the time.</summary>
        public bool AsStrictAs(Limit old) =>
            Apps.HasAll(old.Apps) && Sites.HasAll(old.Sites) &&
            (old.MinutesPerDay == null || (MinutesPerDay != null && MinutesPerDay <= old.MinutesPerDay)) &&
            (old.Hours == null || (Hours != null && Hours.Covers(old.Hours)));
    }

    /// <summary>The lists a single entry can be added to or taken off.</summary>
    public enum Listed { Site, Keyword, App }

    /// <summary>Everything the user has asked to be kept from.</summary>
    public sealed record Rules
    {
        public Seq<Limit> Limits { get; init; } = Seq<Limit>.Empty;
        /// <summary>Websites closed in any browser.</summary>
        public Names Sites { get; init; } = Names.None;
        /// <summary>Words that close a browser page showing them.</summary>
        public Names Keywords { get; init; } = Names.None;
        /// <summary>Names of blocked programs, which are closed whenever they run; they need not be on the PC.</summary>
        public Names Apps { get; init; } = Names.None;
        /// <summary>How long a change that loosens anything waits.</summary>
        public int WaitHours { get; init; } = 24;
        /// <summary>Locked, the program also guards itself against being stopped or removed.</summary>
        public bool Locked { get; init; }
        /// <summary>The entries of the blocked lists that are there for good, list by list.</summary>
        public Names ForeverSites { get; init; } = Names.None;
        public Names ForeverKeywords { get; init; } = Names.None;
        public Names ForeverApps { get; init; } = Names.None;
        /// <summary>Whether searches are to be kept safe, through the filter (see <see cref="SafeSearch"/>).</summary>
        public bool SafeSearch { get; init; }
        /// <summary>How many times a day short videos may be scrolled on from one to the next; null for as often as one likes.</summary>
        public int? FeedSwipes { get; init; }
        /// <summary>The working hours, during which nothing is loosened. Null for none.</summary>
        public Hours? Work { get; init; }

        /// <summary>The entries of one of the blocked lists that are there for good.</summary>
        public Names Forever(Listed list) => list == Listed.Site ? ForeverSites : list == Listed.Keyword ? ForeverKeywords : ForeverApps;

        public Rules WithForever(Listed list, Names names) =>
            list == Listed.Site ? this with { ForeverSites = names } :
            list == Listed.Keyword ? this with { ForeverKeywords = names } : this with { ForeverApps = names };

        /// <summary>Whether anything is blocked for good, which keeps the rules locked.</summary>
        public bool Bound => !ForeverSites.IsEmpty || !ForeverKeywords.IsEmpty || !ForeverApps.IsEmpty;

        /// <summary>The entries of one of the blocked lists.</summary>
        public Names Of(Listed list) => list == Listed.Site ? Sites : list == Listed.Keyword ? Keywords : Apps;

        public Rules With(Listed list, Names names) =>
            list == Listed.Site ? this with { Sites = names } :
            list == Listed.Keyword ? this with { Keywords = names } : this with { Apps = names };
    }

    /// <summary>
    /// Safe search. A search engine gives safe results to a PC that looks it up through a
    /// filtering name server. Windows 10 can only ask a name server in the clear, and a
    /// network can answer such a question itself, so the lookups are carried to the filter
    /// over an encrypted connection by this program.
    /// </summary>
    public static class SafeSearch
    {
        /// <summary>CleanBrowsing's Family Filter, which forces safe results on Google, Bing and YouTube.</summary>
        public const string Host = "family-filter-dns.cleanbrowsing.org";
        /// <summary>Where that filter answers lookups sent over HTTPS.</summary>
        public const string DohHost = "doh.cleanbrowsing.org";
        public const string DohPath = "/doh/family-filter/";
        /// <summary>The addresses that name is known to live at, for when nothing can be looked up yet.</summary>
        public static readonly string[] DohAddresses = { "185.228.168.168", "185.228.169.168", "185.228.168.10" };
    }

    /// <summary>What a new install starts with.</summary>
    public static class Presets
    {
        /// <summary>Monday to Friday, nine to five: the working hours a new install starts with, and its limits' closed hours.</summary>
        public static readonly Hours Working = new Hours(9 * 60, 17 * 60, Hours.Weekdays);

        public static readonly Seq<Limit> Limits = new[]
        {
            new Limit("youtube", "YouTube") { Sites = Names.Of("youtube.com", "youtu.be"), MinutesPerDay = 30, Hours = Working },
            new Limit("facebook", "Facebook") { Sites = Names.Of("facebook.com", "fb.com", "fb.watch"), MinutesPerDay = 30, Hours = Working },
            new Limit("instagram", "Instagram") { Sites = Names.Of("instagram.com"), MinutesPerDay = 30, Hours = Working },
        }.ToSeq();
    }
}
