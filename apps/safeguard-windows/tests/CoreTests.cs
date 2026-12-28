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

        [Test("the typed sentence is forgiven its capitals, punctuation and the signs Arabic may go without")]
        public void TypedSentence()
        {
            Check.True(Typed.Same("i have decided,  to stop blocking THIS.", Words.PhraseEn));
            Check.False(Typed.Same("I have decided to stop blocking", Words.PhraseEn));
            Check.True(Typed.Same("قررتُ ايقاف حظر هذا", Words.PhraseAr));
            Check.False(Typed.Same("", Words.PhraseEn));
        }
    }
}
