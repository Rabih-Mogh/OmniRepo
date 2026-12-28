using System;
using System.Linq;
using Safeguard.Core;
using Safeguard.Guard;

namespace Safeguard.Tests
{
    public sealed class HoursTests
    {
        private static readonly DateTime Monday = new DateTime(2026, 11, 23);

        [Test("closed hours hold from their start up to their end, on their days")]
        public void WithinTheDay()
        {
            var h = Presets.Working;
            Check.False(h.Holds(Monday.AddHours(8).AddMinutes(59)));
            Check.True(h.Holds(Monday.AddHours(9)));
            Check.True(h.Holds(Monday.AddHours(16).AddMinutes(59)));
            Check.False(h.Holds(Monday.AddHours(17)));
            Check.False(h.Holds(Monday.AddDays(5).AddHours(10)), "Saturday");
            Check.False(h.Holds(Monday.AddDays(6).AddHours(10)), "Sunday");
        }

        [Test("hours that end before they start run past midnight into the next day")]
        public void PastMidnight()
        {
            var night = new Hours(22 * 60, 6 * 60, Hours.Mask(DayOfWeek.Monday));
            Check.True(night.Holds(Monday.AddHours(23)));
            Check.True(night.Holds(Monday.AddDays(1).AddHours(5)), "Tuesday before six belongs to Monday's night");
            Check.False(night.Holds(Monday.AddDays(1).AddHours(23)));
            Check.False(night.Holds(Monday.AddHours(5)), "Monday before six would be Sunday's night");
        }

        [Test("a start equal to the end is the whole day, and hours on every day never end")]
        public void WholeDay()
        {
            var day = new Hours(0, 0, Hours.Mask(DayOfWeek.Monday));
            Check.True(day.Holds(Monday.AddHours(3)));
            Check.Equal<DateTime?>(Monday.AddDays(1), day.Until(Monday.AddHours(3)));
            Check.Null(new Hours(0, 0, Hours.EveryDay).Until(Monday));
            Check.Equal<DateTime?>(Monday.AddHours(17), Presets.Working.Until(Monday.AddHours(10).AddMinutes(30).AddSeconds(40)));
        }

        [Test("hours cover others when they are closed whenever the others are")]
        public void Covers()
        {
            Check.True(new Hours(8 * 60, 18 * 60, Hours.EveryDay).Covers(Presets.Working));
            Check.False(new Hours(10 * 60, 18 * 60, Hours.EveryDay).Covers(Presets.Working));
            Check.False(new Hours(9 * 60, 17 * 60, Hours.Mask(DayOfWeek.Monday)).Covers(Presets.Working));
            Check.True(Presets.Working.Covers(Presets.Working));
        }
    }

    public sealed class PageTests
    {
        [Test("the host is read from an address as a browser shows it")]
        public void HostOf()
        {
            Check.Equal("youtube.com", Page.HostOf("youtube.com/watch?v=abc"));
            Check.Equal("www.youtube.com", Page.HostOf("https://www.youtube.com/shorts/xyz"));
            Check.Equal("m.example.co.uk", Page.HostOf("HTTP://M.Example.co.uk:8080/a#b"));
            Check.Equal("example.com", Page.HostOf("user@example.com/path"));
            Check.Equal("example.com", Page.HostOf("\u200Eexample.com\u200F"), "direction marks around an address");
            Check.Null(Page.HostOf("how to bake bread"));
            Check.Null(Page.HostOf("localhost"));
            Check.Null(Page.HostOf(""));
            Check.Null(Page.HostOf(null));
            Check.Null(Page.HostOf("chrome://settings"));
        }

        [Test("a website is kept without www, and covers what sits under it")]
        public void Sites()
        {
            Check.Equal("reddit.com", Page.Site(" https://www.Reddit.com/r/all "));
            Check.Null(Page.Site("not a site"));
            Check.True(Page.On("m.example.com", "example.com"));
            Check.True(Page.On("example.com", "example.com"));
            Check.False(Page.On("notexample.com", "example.com"));
            Check.False(Page.On("example.com.evil.net", "example.com"));
        }

        [Test("an English word has to stand alone, an Arabic one is found anywhere")]
        public void Mentions()
        {
            Check.True(Page.Mentions("Place your BET now", "bet"));
            Check.False(Page.Mentions("a better way", "bet"));
            Check.True(Page.Mentions("online-casino.example", "casino"));
            Check.True(Page.Mentions("best online casino", "online casino"));
            Check.True(Page.Mentions("أخبار الرياضة اليوم", "رياضة"));
            Check.False(Page.Mentions("anything", "  "));
            Check.False(Page.Mentions(null, "bet"));
        }

        [Test("a short video is told by its address, the same for as long as it is the same video")]
        public void ShortVideos()
        {
            Check.Equal("youtube.com/shorts/abc-123", Feed.Video("https://www.youtube.com/shorts/abc-123?feature=share"));
            Check.Equal(Feed.Video("youtube.com/shorts/abc"), Feed.Video("https://m.youtube.com/shorts/abc#t=3"));
            Check.True(Feed.Video("youtube.com/shorts/abc") != Feed.Video("youtube.com/shorts/abd"));
            Check.True(Feed.Video("instagram.com/reel/Cxyz/") != null);
            Check.True(Feed.Video("www.instagram.com/someone/reels/Cxyz/") != null);
            Check.True(Feed.Video("https://www.facebook.com/reel/1234567") != null);
            Check.True(Feed.Video("https://www.tiktok.com/@some.one/video/7301234567") != null);
            Check.Null(Feed.Video("youtube.com/watch?v=abc"));
            Check.Null(Feed.Video("notyoutube.com/shorts/abc"));
            Check.Null(Feed.Video("instagram.com/someone/"));
            Check.Null(Feed.Video(null));
        }

        [Test("the typed sentence is forgiven its capitals, punctuation and the signs Arabic may go without")]
        public void TypedSentence()
        {
            Check.True(Typed.Same("i have decided,  to stop blocking THIS.", Words.PhraseEn));
            Check.False(Typed.Same("I have decided to stop blocking", Words.PhraseEn));
            Check.True(Typed.Same("قررتُ ايقاف حظر هذا", Words.PhraseAr));
            Check.False(Typed.Same("", Words.PhraseEn));
        }
    }

    public sealed class JudgeTests
    {
        private static readonly DateTime Evening = new DateTime(2026, 11, 23, 20, 0, 0);
        private static readonly DateTime AtWork = new DateTime(2026, 11, 23, 10, 0, 0);
        private static readonly Rules Rules = new Rules
        {
            Limits = Presets.Limits.Plus(new Limit("games", "Games") { Apps = Names.Of("steam"), MinutesPerDay = 60 }),
            Sites = Names.Of("reddit.com"), Keywords = Names.Of("casino"), Apps = Names.Of("TikTok", "discord.exe"),
        };

        private static Verdict Look(Front front, DateTime at, long used = 0) => Judge.Look(Rules, front, at, _ => used);
        private static Front Chrome(string address, string title = "") => new Front { App = "chrome", Label = "Google Chrome", Browser = true, Address = address, Title = title };

        [Test("a blocked program is told by its file's name or by the name its maker gave it")]
        public void BlockedPrograms()
        {
            Check.Equal<Verdict>(new Verdict.Closed(new Why.Never("TikTok"), false), Look(new Front { App = "tiktok", Label = "" }, Evening));
            Check.Equal<Verdict>(new Verdict.Closed(new Why.Never("TikTok"), false), Look(new Front { App = "tt-desktop", Label = "TikTok Live Studio" }, Evening));
            Check.Equal<Verdict>(new Verdict.Closed(new Why.Never("discord.exe"), false), Look(new Front { App = "Discord", Label = "" }, Evening));
            Check.Equal<Verdict>(new Verdict.Free(), Look(new Front { App = "notepad", Label = "Notepad" }, Evening));
            // A browser showing a blocked program's name is left alone.
            Check.Equal<Verdict>(new Verdict.Free(), Look(Chrome("example.com/tiktok", "TikTok is trending"), Evening));
        }

        [Test("a blocked website is closed with everything under it, in a browser only")]
        public void BlockedSites()
        {
            Check.Equal<Verdict>(new Verdict.Closed(new Why.Site("reddit.com"), true), Look(Chrome("old.reddit.com/r/all"), Evening));
            Check.Equal<Verdict>(new Verdict.Free(), Look(Chrome("notreddit.com"), Evening));
            Check.Equal<Verdict>(new Verdict.Free(), Look(new Front { App = "notepad", Address = "reddit.com" }, Evening));
        }

        [Test("a blocked word closes the page whose address or title shows it")]
        public void BlockedWords()
        {
            Check.Equal<Verdict>(new Verdict.Closed(new Why.Keyword("casino"), true), Look(Chrome("example.com/casino/slots"), Evening));
            Check.Equal<Verdict>(new Verdict.Closed(new Why.Keyword("casino"), true), Look(Chrome("example.com", "Best Casino Bonuses - Google Chrome"), Evening));
            Check.Equal<Verdict>(new Verdict.Free(), Look(Chrome("example.com", "Casinoland"), Evening));
        }

        [Test("a limit counts while it is open, and closes in its hours and when the day's minutes are used up")]
        public void Limits()
        {
            Check.Equal<Verdict>(new Verdict.Counting("youtube"), Look(Chrome("youtube.com/watch?v=1"), Evening));
            Check.Equal<Verdict>(new Verdict.Closed(new Why.Hours("YouTube", new DateTime(2026, 11, 23, 17, 0, 0)), true), Look(Chrome("m.youtube.com"), AtWork));
            Check.Equal<Verdict>(new Verdict.Closed(new Why.Spent("YouTube", 30), true), Look(Chrome("youtube.com"), Evening, 30 * 60));
            Check.Equal<Verdict>(new Verdict.Counting("youtube"), Look(Chrome("youtube.com"), Evening, 30 * 60 - 1));
            // A program under a limit is closed as a whole, not as a page.
            Check.Equal<Verdict>(new Verdict.Counting("games"), Look(new Front { App = "steam", Label = "Steam" }, AtWork));
            Check.Equal<Verdict>(new Verdict.Closed(new Why.Spent("Games", 60), false), Look(new Front { App = "Steam.exe", Label = "Steam" }, Evening, 3600));
        }
    }
}
