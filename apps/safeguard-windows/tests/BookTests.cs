using System;
using System.Linq;
using Safeguard.Core;

namespace Safeguard.Tests
{
    /// <summary>The Android app's BookTest, carried over test for test.</summary>
    public sealed class BookTests
    {
        private const long Hour = 3_600_000L;
        private static readonly Stamp Start = new Stamp(1_000_000_000_000, 50_000, 7);

        private static Stamp Later(double hours, Stamp? from = null)
        {
            var f = from ?? Start;
            return f with { Wall = f.Wall + (long)(hours * Hour), Elapsed = f.Elapsed + (long)(hours * Hour) };
        }

        private static readonly Limit Youtube = Presets.Limits[0];
        private static readonly Book Locked = new Book(new Rules { Limits = Presets.Limits, Sites = Names.Of("reddit.com"), Locked = true });

        private static Change.Add Add(Listed l, string v) => new Change.Add(l, v);
        private static Change.Drop Drop(Listed l, string v) => new Change.Drop(l, v);
        private static Change.Forever Forever(Listed l, string v) => new Change.Forever(l, v);
        private static Change.PutLimit Put(Limit l) => new Change.PutLimit(l);
        private static readonly Change Unlock = new Change.Unlock();

        [Test("unlocked too, whatever tightens is immediate and whatever loosens waits")]
        public void TightensAtOnce()
        {
            var book = new Book(new Rules { Limits = Presets.Limits, Sites = Names.Of("reddit.com") })
                .Ask(Add(Listed.Keyword, "casino"), Start)
                .Ask(Put(Youtube with { MinutesPerDay = 10 }), Start)
                .Ask(new Change.Wait(48), Start);
            Check.Equal(0, book.Pending.Count);
            Check.Equal(Names.Of("casino"), book.Rules.Keywords);
            Check.Equal(10, book.Rules.Limits[0].MinutesPerDay);
            Check.Equal(48, book.Rules.WaitHours);

            // Long enough after for none of it to be a slip put right.
            var asked = book.At(Later(1))
                .Ask(Drop(Listed.Site, "reddit.com"), Later(1))
                .Ask(Put(Youtube with { MinutesPerDay = 90 }), Later(1))
                .Ask(new Change.DropLimit("facebook"), Later(1))
                .Ask(new Change.Wait(1), Later(1));
            Check.Equal(book.Rules, asked.Rules);
            Check.Same(new[] { 48 * Hour, 48 * Hour, 48 * Hour, 48 * Hour }, asked.Pending.Select(p => p.Left));
            var done = asked.At(Later(49));
            Check.Equal(90, done.Rules.Limits[0].MinutesPerDay);
            Check.Equal(2, done.Rules.Limits.Count);
            // Unlocked, there is nothing to unlock.
            Check.Equal(0, book.Ask(Unlock, Start).Pending.Count);
        }

        [Test("a limit made stricter a moment ago goes back at once, and no looser than it was")]
        public void SlipOfALimit()
        {
            var book = new Book(new Rules { Limits = Presets.Limits });
            var slip = book.Ask(Put(Youtube with { MinutesPerDay = 3 }), Start);
            var minute = Later(1.0 / 60);
            Check.Equal(30, slip.At(minute).Ask(Put(Youtube), minute).Rules.Limits[0].MinutesPerDay);
            Check.Equal(20, slip.At(minute).Ask(Put(Youtube with { MinutesPerDay = 20 }), minute).Rules.Limits[0].MinutesPerDay);
            var more = slip.At(minute).Ask(Put(Youtube with { MinutesPerDay = 60 }), minute);
            Check.Equal(3, more.Rules.Limits[0].MinutesPerDay);
            Check.Equal(1, more.Pending.Count);
            var late = Later(10.0 / 60);
            Check.Equal(1, slip.At(late).Ask(Put(Youtube), late).Pending.Count);
        }

        [Test("a limit made a moment ago can be changed and removed freely, and so can the ones a first run starts with, for an hour")]
        public void NewLimitsAreFree()
        {
            var games = new Limit("games", "Games") { Apps = Names.Of("game"), MinutesPerDay = 15 };
            var made = new Book().Ask(Put(games), Start);
            var minute = Later(1.0 / 60);
            Check.Equal(60, made.At(minute).Ask(Put(games with { MinutesPerDay = 60 }), minute).Rules.Limits.Single().MinutesPerDay);
            Check.Equal(0, made.At(minute).Ask(new Change.DropLimit("games"), minute).Rules.Limits.Count);
            Check.Equal(1, made.At(Later(1)).Ask(new Change.DropLimit("games"), Later(1)).Pending.Count);

            var first = Book.Starting(new Rules { Limits = Presets.Limits }, Start);
            var half = Later(0.5);
            var set = first.At(half).Ask(Put(Youtube with { MinutesPerDay = 45, Hours = null }), half).Ask(new Change.DropLimit("facebook"), half);
            Check.Equal(0, set.Pending.Count);
            Check.Equal(45, set.Rules.Limits[0].MinutesPerDay);
            Check.Equal(2, set.Rules.Limits.Count);
            var after = Later(1.5);
            Check.Equal(1, first.At(after).Ask(Put(Youtube with { MinutesPerDay = 45 }), after).Pending.Count);
        }

        [Test("unlocked too, an entry comes off a list only after the waiting period")]
        public void EntriesWait()
        {
            var asked = new Book(new Rules { Apps = Names.Of("TikTok"), Keywords = Names.Of("casino") })
                .Ask(Drop(Listed.App, "TikTok"), Start)
                .Ask(Drop(Listed.Keyword, "casino"), Later(1));
            Check.Equal(Names.Of("TikTok"), asked.At(Later(23.9)).Rules.Apps);
            var day = asked.At(Later(24));
            Check.True(day.Rules.Apps.IsEmpty);
            Check.Equal(Names.Of("casino"), day.Rules.Keywords);
            Check.True(day.At(Later(25)).Rules.Keywords.IsEmpty);
        }

        [Test("an entry added a moment ago comes off at once, and only for that moment")]
        public void FreshEntries()
        {
            var added = Locked.Ask(Add(Listed.Keyword, "the"), Start);
            var minute = Later(1.0 / 60);
            var taken = added.At(minute).Ask(Drop(Listed.Keyword, "the"), minute);
            Check.True(taken.Rules.Keywords.IsEmpty);
            Check.Equal(0, taken.Pending.Count);
            Check.Equal(0, taken.Fresh.Count);

            var ten = Later(10.0 / 60);
            var late = added.At(ten).Ask(Drop(Listed.Keyword, "the"), ten);
            Check.Equal(Names.Of("the"), late.Rules.Keywords);
            Check.Equal(24 * Hour, late.Pending.Single().Left);
        }

        [Test("adding an entry again doesn't make an old one new")]
        public void AddingAgain()
        {
            var again = new Book(new Rules { Sites = Names.Of("reddit.com") }).Ask(Add(Listed.Site, "reddit.com"), Start);
            Check.Equal(0, again.Fresh.Count);
            Check.Equal(1, again.Ask(Drop(Listed.Site, "reddit.com"), Start).Pending.Count);
        }

        [Test("setting the clock back doesn't make an entry new again")]
        public void ClockBack()
        {
            var added = new Book().Ask(Add(Listed.App, "TikTok"), Start).At(Later(1));
            Check.Equal(0, added.Fresh.Count);
            var back = new Stamp(Start.Wall, 60_000, Start.Boot + 1);
            Check.Equal(1, added.At(back).Ask(Drop(Listed.App, "TikTok"), back).Pending.Count);
        }

        [Test("adding an entry back keeps it, and an entry that isn't listed has nothing to wait for")]
        public void AddingBack()
        {
            var asked = new Book(new Rules { Sites = Names.Of("reddit.com") }).Ask(Drop(Listed.Site, "reddit.com"), Start);
            var kept = asked.Ask(Add(Listed.Site, "reddit.com"), Later(2));
            Check.Equal(0, kept.Pending.Count);
            Check.Equal(Names.Of("reddit.com"), kept.At(Later(30)).Rules.Sites);
            Check.Equal(0, kept.Ask(Drop(Listed.Site, "x.com"), Start).Pending.Count);
        }

        [Test("lengthening the wait withdraws a shortening that was waiting")]
        public void LongerWait()
        {
            var asked = new Book().Ask(new Change.Wait(1), Start);
            Check.Equal(24, asked.Rules.WaitHours);
            var longer = asked.Ask(new Change.Wait(72), Later(1));
            Check.Equal(0, longer.Pending.Count);
            Check.Equal(72, longer.At(Later(100)).Rules.WaitHours);
        }

        [Test("locked, a change that tightens is immediate")]
        public void LockedTightens()
        {
            var stricter = Youtube with { MinutesPerDay = 10, Apps = Youtube.Apps.With("revanced") };
            var book = Locked
                .Ask(Add(Listed.Site, "x.com"), Start)
                .Ask(Add(Listed.App, "TikTok"), Start)
                .Ask(Put(stricter), Start)
                .Ask(Put(new Limit("new", "Games") { Apps = Names.Of("game"), MinutesPerDay = 15 }), Start)
                .Ask(new Change.Wait(48), Start);
            Check.Equal(0, book.Pending.Count);
            Check.Equal(Names.Of("reddit.com", "x.com"), book.Rules.Sites);
            Check.Equal(Names.Of("TikTok"), book.Rules.Apps);
            Check.Equal(stricter, book.Rules.Limits[0]);
            Check.Equal(4, book.Rules.Limits.Count);
            Check.Equal(48, book.Rules.WaitHours);
        }

        [Test("locked, a change that loosens waits out the waiting period")]
        public void LockedLoosens()
        {
            var asked = Locked.Ask(Drop(Listed.Site, "reddit.com"), Start);
            Check.Equal(Locked.Rules, asked.Rules);
            Check.Equal(24 * Hour, asked.Pending.Single().Left);
            var almost = asked.At(Later(23.9));
            Check.Equal(Names.Of("reddit.com"), almost.Rules.Sites);
            var done = almost.At(Later(24));
            Check.True(done.Rules.Sites.IsEmpty);
            Check.Equal(0, done.Pending.Count);
        }

        [Test("what counts as loosening a limit")]
        public void WhatLoosens()
        {
            var rules = Locked.Rules;
            Check.True(Put(Youtube with { MinutesPerDay = 45 }).Loosens(rules));
            Check.True(Put(Youtube with { MinutesPerDay = null }).Loosens(rules));
            Check.True(Put(Youtube with { Hours = null }).Loosens(rules));
            Check.True(Put(Youtube with { Hours = Youtube.Hours! with { To = 16 * 60 } }).Loosens(rules));
            Check.True(Put(Youtube with { Sites = Names.None }).Loosens(rules));
            Check.True(new Change.DropLimit("youtube").Loosens(rules));
            Check.True(new Change.Wait(1).Loosens(rules));
            Check.True(Unlock.Loosens(rules));
            Check.False(Put(Youtube with { Name = "Videos", MinutesPerDay = 0 }).Loosens(rules));
            Check.False(Put(Youtube with { Hours = Youtube.Hours! with { Days = Hours.EveryDay } }).Loosens(rules));
            Check.False(new Change.Wait(24).Loosens(rules));
        }

        [Test("setting the clock forward doesn't shorten a wait")]
        public void ClockForward()
        {
            var asked = Locked.Ask(Unlock, Start);
            // A minute of running time later, the clock claims two days have passed.
            var cheated = new Stamp(Start.Wall + 48 * Hour, Start.Elapsed + 60_000, Start.Boot);
            var book = asked.At(cheated);
            Check.True(book.Rules.Locked);
            Check.Equal(24 * Hour - 60_000, book.Pending.Single().Left);
            Check.True(book.At(Later(23, cheated)).Rules.Locked);
            Check.False(book.At(Later(24, cheated)).Rules.Locked);
        }

        [Test("a wait carries on across a restart by the clock")]
        public void AcrossARestart()
        {
            var asked = Locked.Ask(Unlock, Start).At(Later(10));
            // The PC was off for six hours and has been on for two minutes.
            var restarted = new Stamp(Start.Wall + 16 * Hour, 120_000, Start.Boot + 1);
            Check.Equal(8 * Hour, asked.At(restarted).Pending.Single().Left);
            // A clock set back never adds to a wait.
            var back = restarted with { Wall = Start.Wall };
            Check.Equal(14 * Hour, asked.At(back).Pending.Single().Left);
        }

        [Test("unlocking loosens nothing else, and what was waiting waits on")]
        public void UnlockingAlone()
        {
            var asked = Locked
                .Ask(Unlock, Start)
                .Ask(Drop(Listed.Site, "reddit.com"), Later(12))
                .Ask(new Change.DropLimit("youtube"), Later(12));
            Check.Equal(3, asked.Pending.Count);
            var unlocked = asked.At(Later(24)).At(Later(24));
            Check.False(unlocked.Rules.Locked);
            Check.Equal(3, unlocked.Rules.Limits.Count);
            Check.Equal(Names.Of("reddit.com"), unlocked.Rules.Sites);
            Check.Same(new[] { 12 * Hour, 12 * Hour }, unlocked.Pending.Select(p => p.Left));
            var done = unlocked.At(Later(36));
            Check.True(done.Rules.Sites.IsEmpty);
            Check.Equal(2, done.Rules.Limits.Count);
            Check.Equal(0, done.Pending.Count);
        }

        [Test("asking twice doesn't start the wait again, and a request can be withdrawn")]
        public void AskingTwice()
        {
            var asked = Locked.Ask(Unlock, Start).At(Later(5)).Ask(Unlock, Later(5));
            Check.Equal(19 * Hour, asked.Pending.Single().Left);
            var withdrawn = asked.Cancel(Unlock);
            Check.Equal(0, withdrawn.Pending.Count);
            Check.True(withdrawn.At(Later(30)).Rules.Locked);
        }

        [Test("tightening a limit withdraws a looser version that was waiting")]
        public void TighteningWithdraws()
        {
            var asked = Locked.Ask(Put(Youtube with { MinutesPerDay = 60 }), Start);
            Check.Equal(1, asked.Pending.Count);
            var tightened = asked.Ask(Put(Youtube with { MinutesPerDay = 20 }), Later(1));
            Check.Equal(0, tightened.Pending.Count);
            Check.Equal(20, tightened.At(Later(30)).Rules.Limits[0].MinutesPerDay);
        }

        [Test("a second loosening of the same limit takes the place of the first")]
        public void SecondLoosening()
        {
            var asked = Locked
                .Ask(Put(Youtube with { MinutesPerDay = 60 }), Start)
                .Ask(Put(Youtube with { MinutesPerDay = 90 }), Later(2));
            Check.Equal<Change>(Put(Youtube with { MinutesPerDay = 90 }), asked.Pending.Single().Change);
            Check.Equal(24 * Hour, asked.Pending.Single().Left);
        }

        [Test("blocking an entry for good warms up for 72 hours, locked or not, and can be withdrawn until then")]
        public void ForGoodWarmsUp()
        {
            var forever = Forever(Listed.Keyword, "casino");
            var asked = new Book(new Rules { Keywords = Names.Of("casino"), WaitHours = 1 }).Ask(forever, Start);
            Check.Equal(72 * Hour, asked.Pending.Single().Left);
            Check.False(asked.Rules.Bound);
            var almost = asked.At(Later(71.9));
            Check.False(almost.Rules.Bound);
            Check.False(almost.Rules.Locked);
            Check.False(almost.Cancel(forever).At(Later(100)).Rules.Bound);

            var done = asked.At(Later(72));
            Check.Equal(Names.Of("casino"), done.Rules.Forever(Listed.Keyword));
            Check.Equal(0, done.Pending.Count);
            Check.Equal(62 * Hour, asked.At(Later(10)).Ask(forever, Later(10)).Pending.Single().Left);
        }

        [Test("an entry blocked for good never comes off, and the rules lock with it and stay locked")]
        public void ForGoodStays()
        {
            var bound = new Book(new Rules { Apps = Names.Of("TikTok"), Keywords = Names.Of("casino") })
                .Ask(Forever(Listed.App, "TikTok"), Start)
                .At(Later(72));
            Check.True(bound.Rules.Locked);
            Check.True(bound.Rules.Bound);

            var tried = bound.Ask(Drop(Listed.App, "TikTok"), Later(73)).Ask(Unlock, Later(73));
            Check.Equal(0, tried.Pending.Count);
            var muchLater = tried.At(Later(10_000));
            Check.Equal(Names.Of("TikTok"), muchLater.Rules.Apps);
            Check.True(muchLater.Rules.Locked);
            var other = bound.Ask(Drop(Listed.Keyword, "casino"), Later(73));
            Check.True(other.At(Later(73 + 24)).Rules.Keywords.IsEmpty);
            Check.Equal(bound, bound.Ask(Forever(Listed.App, "TikTok"), Later(80)));
        }

        [Test("while an entry warms up it can't be taken off, and a removal already waiting is withdrawn")]
        public void WarmingUpHolds()
        {
            var leaving = new Book(new Rules { Sites = Names.Of("reddit.com") }).Ask(Drop(Listed.Site, "reddit.com"), Start);
            var asked = leaving.Ask(Forever(Listed.Site, "reddit.com"), Later(1));
            Check.Equal<Change>(Forever(Listed.Site, "reddit.com"), asked.Pending.Single().Change);
            Check.Equal(asked, asked.Ask(Drop(Listed.Site, "reddit.com"), Later(2)));
            Check.Equal(Names.Of("reddit.com"), asked.At(Later(200)).Rules.Forever(Listed.Site));
            var fresh = new Book().Ask(Add(Listed.Keyword, "the"), Start).Ask(Forever(Listed.Keyword, "the"), Start);
            Check.Equal(Names.Of("the"), fresh.Ask(Drop(Listed.Keyword, "the"), Start).Rules.Keywords);
            Check.True(fresh.Cancel(Forever(Listed.Keyword, "the")).Ask(Drop(Listed.Keyword, "the"), Start).Rules.Keywords.IsEmpty);
        }

        [Test("an unlock that was waiting is dropped once something is blocked for good, and an entry that isn't listed has nothing to keep")]
        public void UnlockDropped()
        {
            var asked = (Locked with { Rules = Locked.Rules with { WaitHours = 168 } })
                .Ask(Unlock, Start)
                .Ask(Forever(Listed.Site, "reddit.com"), Start);
            var done = asked.At(Later(200));
            Check.True(done.Rules.Locked);
            Check.Equal(0, done.Pending.Count);
            Check.True(done.Rules.Bound);

            Check.Equal(Locked, Locked.Ask(Forever(Listed.Site, "example.com"), Start));
            var forward = Start with { Wall = Start.Wall + 100 * Hour };
            Check.False(Locked.Ask(Forever(Listed.Site, "reddit.com"), Start).At(forward).Rules.Bound);
        }

        [Test("safe search goes on at once, and off only after the waiting period, locked or not")]
        public void SafeSearchWaits()
        {
            var on = new Book().Ask(new Change.Safe(true), Start);
            Check.True(on.Rules.SafeSearch);
            Check.Equal(0, on.Pending.Count);

            var asked = on.Ask(new Change.Safe(false), Start);
            Check.True(asked.Rules.SafeSearch);
            Check.Equal(24 * Hour, asked.Pending.Single().Left);
            Check.True(asked.At(Later(23.9)).Rules.SafeSearch);
            Check.False(asked.At(Later(24)).Rules.SafeSearch);
            var kept = asked.Ask(new Change.Safe(true), Later(1));
            Check.Equal(0, kept.Pending.Count);
            Check.True(kept.At(Later(100)).Rules.SafeSearch);
            Check.Equal(0, new Book().Ask(new Change.Safe(false), Start).Pending.Count);
        }

        [Test("the scroll limit tightens at once and loosens only after the wait, but for a slip")]
        public void ScrollLimit()
        {
            var on = new Book().Ask(new Change.Feed(10), Start);
            Check.Equal(10, on.Rules.FeedSwipes);
            Check.Equal(0, on.Pending.Count);
            Check.Null(on.At(Later(0.01)).Ask(new Change.Feed(null), Later(0.01)).Rules.FeedSwipes);

            var settled = on.At(Later(1));
            Check.Equal(0, settled.Ask(new Change.Feed(0), Later(1)).Rules.FeedSwipes);
            var more = settled.Ask(new Change.Feed(30), Later(1));
            Check.Equal(10, more.Rules.FeedSwipes);
            Check.Equal(24 * Hour, more.Pending.Single().Left);
            var off = more.Ask(new Change.Feed(null), Later(2));
            Check.Equal<Change>(new Change.Feed(null), off.Pending.Single().Change);
            Check.Null(off.At(Later(26)).Rules.FeedSwipes);
            Check.Equal(0, more.Ask(new Change.Feed(5), Later(2)).Pending.Count);
        }

        // Monday 23 November 2026 at ten in the morning is inside nine to five, Monday to Friday; eight that evening is not.
        private static readonly DateTime AtWork = new DateTime(2026, 11, 23, 10, 0, 0);
        private static readonly DateTime Evening = new DateTime(2026, 11, 23, 20, 0, 0);
        private static readonly Book Working = new Book(new Rules
        {
            Limits = Presets.Limits, Sites = Names.Of("reddit.com"), FeedSwipes = 10, SafeSearch = true, Locked = true, Work = Presets.Working,
        });

        [Test("during the working hours nothing that loosens is taken up, and whatever tightens still is")]
        public void WorkingHoursHold()
        {
            var loosenings = new Change[]
            {
                Drop(Listed.Site, "reddit.com"), Put(Youtube with { MinutesPerDay = 90 }), new Change.DropLimit("youtube"),
                new Change.Feed(null), new Change.Safe(false), new Change.Wait(1), Unlock, new Change.Work(null),
            };
            foreach (var change in loosenings)
            {
                Check.True(Working.Held(change, AtWork), change + " is turned away");
                Check.Equal(Working, Working.Ask(change, Start, AtWork));
                Check.False(Working.Held(change, Evening));
                Check.Equal(1, Working.Ask(change, Start, Evening).Pending.Count, change + " is taken up in the evening");
            }
            var tightened = Working
                .Ask(Add(Listed.Keyword, "casino"), Start, AtWork)
                .Ask(Put(Youtube with { MinutesPerDay = 5 }), Start, AtWork)
                .Ask(new Change.Feed(0), Start, AtWork)
                .Ask(Forever(Listed.Site, "reddit.com"), Start, AtWork);
            Check.Equal(Names.Of("casino"), tightened.Rules.Keywords);
            Check.Equal(5, tightened.Rules.Limits[0].MinutesPerDay);
            Check.Equal(0, tightened.Rules.FeedSwipes);
            Check.Equal<Change>(Forever(Listed.Site, "reddit.com"), tightened.Pending.Single().Change);
            // A slip is still put right, whatever the hour.
            Check.False(tightened.Held(Put(Youtube), AtWork));
            Check.Equal(30, tightened.Ask(Put(Youtube), Start, AtWork).Rules.Limits[0].MinutesPerDay);
        }

        [Test("a wait that runs out during the working hours is held until they are over")]
        public void HeldUntilTheEvening()
        {
            var asked = Working.Ask(Drop(Listed.Site, "reddit.com"), Start, Evening);
            var held = asked.At(Later(24), AtWork.AddDays(1));
            Check.Equal(Names.Of("reddit.com"), held.Rules.Sites);
            Check.True(held.Pending.Single().Left <= 0);
            Check.True(held.At(Later(34), Evening.AddDays(1)).Rules.Sites.IsEmpty);
        }

        [Test("fewer working hours loosen, more don't")]
        public void FewerWorkingHours()
        {
            var shorter = new Hours(10 * 60, 16 * 60, Presets.Working.Days);
            var longer = new Hours(8 * 60, 18 * 60, Hours.EveryDay);
            Check.True(new Change.Work(shorter).Loosens(Working.Rules));
            Check.True(new Change.Work(null).Loosens(Working.Rules));
            Check.False(new Change.Work(longer).Loosens(Working.Rules));
            Check.False(new Change.Work(Presets.Working).Loosens(Working.Rules with { Work = null }));
            Check.Equal(longer, Working.Ask(new Change.Work(longer), Start, AtWork).Rules.Work);
            Check.Equal(24 * Hour, Working.Ask(new Change.Work(shorter), Start, Evening).Pending.Single().Left);
        }
    }
}
