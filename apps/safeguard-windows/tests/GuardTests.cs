using System;
using System.Collections.Generic;
using System.Linq;
using System.Net;
using System.Net.Http;
using System.Net.Sockets;
using System.Text;
using Safeguard.Core;
using Safeguard.Guard;

namespace Safeguard.Tests
{
    /// <summary>A PC that isn't one: its clock and its running time are set by the test.</summary>
    public sealed class FakeHost : IHost
    {
        public long WallMs = 1_800_000_000_000;
        public long UptimeMs = 600_000;
        public DateTime Now = new DateTime(2026, 11, 23, 20, 0, 0);
        public string? Kept;
        public int Keeps;

        public long Wall() => WallMs;
        public long Uptime() => UptimeMs;
        public DateTime Time() => Now;
        public string? Read() => Kept;
        public void Keep(string state) { Kept = state; Keeps++; }

        public void Pass(double seconds)
        {
            var ms = (long)(seconds * 1000);
            WallMs += ms;
            UptimeMs += ms;
            Now = Now.AddMilliseconds(ms);
        }
    }

    public sealed class EngineTests
    {
        private readonly FakeHost pc = new FakeHost();
        private Engine New() => new Engine(pc, "1.0");

        private static Front Chrome(string address, string title = "") =>
            new Front { App = "chrome", Label = "Google Chrome", Browser = true, Address = address, Title = title };
        private static readonly Front Desk = new Front { App = "explorer", Label = "Windows Explorer" };

        private static Change Add(Listed l, string v) => new Change.Add(l, v);

        // The watcher's second-by-second reports for a while.
        private Reply Watch(Engine e, Front front, double seconds, long window = 1)
        {
            var reply = e.Report(front, window, "en-US", null);
            for (var i = 0; i < (int)seconds; i++) { pc.Pass(1); reply = e.Report(front, window, "en-US", null); }
            return reply;
        }

        [Test("a first run starts with the three limits and the working hours, free to set for an hour")]
        public void FirstRun()
        {
            var e = New();
            Check.Equal(3, e.Rules.Limits.Count);
            Check.Equal(Presets.Working, e.Rules.Work);
            Check.True(pc.Kept != null, "kept at once");
            Check.Equal("done", e.Ask(new Change.DropLimit("facebook")).Result);
            pc.Pass(2 * 3600);
            Check.Equal("queued", e.Ask(new Change.DropLimit("instagram")).Result);
        }

        [Test("time in front counts against the limit, and the page is closed once the day's minutes are used up")]
        public void CountsAndCloses()
        {
            var e = New();
            Check.Equal("none", Watch(e, Chrome("youtube.com/watch?v=1"), 29 * 60).Act);
            Check.Equal("none", Watch(e, Desk, 600).Act);
            var closed = Watch(e, Chrome("youtube.com/watch?v=1"), 61);
            Check.Equal("page", closed.Act);
            Check.Equal("Tomorrow", closed.Cover!.When);
            var limit = e.State().Get("limits").List().Select(l => l.Map()).First(l => l.Str("id") == "youtube");
            Check.Equal("spent", limit.Str("state"));
            // The next day it is open again.
            pc.Pass(24 * 3600);
            Check.Equal("none", Watch(e, Chrome("youtube.com"), 5).Act);
        }

        [Test("a gap between reports, as when the PC slept, isn't counted")]
        public void GapsDontCount()
        {
            var e = New();
            Watch(e, Chrome("youtube.com"), 10);
            pc.Pass(3600);
            Watch(e, Chrome("youtube.com"), 10);
            var used = e.State().Get("limits").List().Select(l => l.Map()).First(l => l.Str("id") == "youtube").Long("usedSeconds");
            Check.True(used >= 20 && used <= 26, "used " + used);
        }

        [Test("in its closed hours a limited website is closed, and the screen says when it opens")]
        public void ClosedHours()
        {
            pc.Now = new DateTime(2026, 11, 23, 10, 0, 0);
            var e = New();
            var reply = e.Report(Chrome("www.facebook.com/"), 1, "ar-SA", null);
            Check.Equal("page", reply.Act);
            Check.Equal("17:00", reply.Cover!.When);
            Check.True(reply.Cover.Rtl, "the watcher's language is Arabic");
            e.SetLanguage("en");
            Check.False(e.Report(Chrome("www.facebook.com/"), 1, "ar-SA", null).Cover!.Rtl, "the language chosen on the pages wins");
        }

        [Test("a blocked program is to be ended, and a blocked website's tab closed")]
        public void BlockedThings()
        {
            var e = New();
            e.Ask(Add(Listed.App, "TikTok"));
            e.Ask(Add(Listed.Site, "https://www.Reddit.com/r/all"));
            Check.Equal(Names.Of("reddit.com"), e.Rules.Sites);
            Check.Equal("kill", e.Report(new Front { App = "tiktok", Label = "TikTok" }, 1, null, null).Act);
            Check.Equal("page", e.Report(Chrome("old.reddit.com"), 1, null, null).Act);
            Check.Equal("invalid", e.Ask(Add(Listed.Site, "not a site")).Result);
        }

        [Test("a short video opened is a video like any other; scrolling on is counted and then closed")]
        public void ShortVideos()
        {
            var e = New();
            e.Ask(new Change.Feed(2));
            Check.Equal("none", e.Report(Chrome("youtube.com/shorts/a"), 1, null, null).Act);
            Check.Equal(0, e.State().Get("feed").Map().Int("used"), "opening one isn't counted");
            Check.Equal("none", e.Report(Chrome("youtube.com/shorts/a?x=1"), 1, null, null).Act);
            Check.Equal("none", e.Report(Chrome("youtube.com/shorts/b"), 1, null, null).Act);
            // Another program in front for a moment, then back: not a scroll.
            e.Report(Desk, 2, null, null);
            Check.Equal("none", e.Report(Chrome("youtube.com/shorts/b"), 1, null, null).Act);
            Check.Equal("none", e.Report(Chrome("youtube.com/shorts/c"), 1, null, null).Act);
            Check.Equal(2, e.State().Get("feed").Map().Int("used"));
            var closed = e.Report(Chrome("youtube.com/shorts/d"), 1, null, null);
            Check.Equal("page", closed.Act);
            Check.Equal("Tomorrow", closed.Cover!.When);
            Check.Equal("page", e.Report(Chrome("youtube.com/shorts/d"), 1, null, null).Act, "it stays closed while it is still there");
            // Leaving and opening one from a link still plays; going on from it doesn't.
            e.Report(Chrome("youtube.com/"), 1, null, null);
            Check.Equal("none", e.Report(Chrome("instagram.com/reel/x/"), 1, null, null).Act);
            Check.Equal("page", e.Report(Chrome("instagram.com/reel/y/"), 1, null, null).Act);
            Check.Equal(2, e.State().Get("feed").Map().Int("used"));
        }

        [Test("taking an entry off needs the list in sight, the sentence typed and thirty seconds gone by, and then it waits")]
        public void SlowRemoval()
        {
            var e = New();
            e.Ask(Add(Listed.Keyword, "casino"));
            pc.Pass(600);
            e.Tick();
            Check.Equal("invalid", e.Ask(new Change.Drop(Listed.Keyword, "casino")).Result, "not by the quick way");
            Check.Equal("hidden", e.BeginRemoval(Listed.Keyword, "casino").Result);
            Show(e);
            var begun = e.BeginRemoval(Listed.Keyword, "casino");
            Check.Equal("ticket", begun.Result);
            Check.Equal(30, begun.Seconds);
            Check.Equal("early", e.ConfirmRemoval(begun.Ticket!, Words.PhraseEn).Result);
            pc.Pass(30);
            Check.Equal("wrong", e.ConfirmRemoval(begun.Ticket!, "let me out").Result);
            var asked = e.ConfirmRemoval(begun.Ticket!, "I have decided to stop blocking this");
            Check.Equal("queued", asked.Result);
            Check.Equal(24 * 3_600_000L, asked.Left);
            Check.Equal("expired", e.ConfirmRemoval(begun.Ticket!, Words.PhraseEn).Result, "a ticket is good once");
            Check.Equal(Names.Of("casino"), e.Rules.Keywords);
            pc.Pass(24 * 3600);
            e.Tick();
            Check.True(e.Rules.Keywords.IsEmpty);
        }

        [Test("an entry added a moment ago comes off at once, hidden or not")]
        public void Slip()
        {
            var e = New();
            e.Ask(Add(Listed.Keyword, "the"));
            pc.Pass(60);
            Check.Equal("done", e.BeginRemoval(Listed.Keyword, "the").Result);
            Check.True(e.Rules.Keywords.IsEmpty);
        }

        private void Show(Engine e)
        {
            e.Report(Desk, 1, null, null);
            Check.Equal("locking", e.AskToShow().Result);
            Check.True(e.Report(Desk, 1, null, null).Lock, "the watcher is told to lock the PC");
            Check.False(e.Report(Desk, 1, null, null).Lock, "once");
            e.SignedIn();
        }

        [Test("what is blocked is counted and not named until the PC has been signed in to again")]
        public void Hidden()
        {
            var e = New();
            e.Ask(Add(Listed.Site, "reddit.com"));
            pc.Pass(600);
            e.Tick();
            var list = e.State().Get("lists").Map().Get("site").Map();
            Check.Equal(1, list.Int("count"));
            Check.Null(list.Get("items"));
            Check.False(pc.Kept!.Contains("\"shown\""), "being in sight is never kept");
            Check.Equal("unwatched", e.AskToShow().Result, "with no watcher there is nothing to lock the PC");
            e.SignedIn();
            Check.False(e.State().Bool("shown"), "signing in unasked shows nothing");
            Show(e);
            var items = e.State().Get("lists").Map().Get("site").Map().Get("items").List();
            Check.Equal("reddit.com", items.Single().Map().Str("value"));
            pc.Pass(6 * 60);
            Check.Null(e.State().Get("lists").Map().Get("site").Map().Get("items"), "and out of sight again after five minutes");
        }

        [Test("a waiting removal doesn't say which entry while the lists are hidden")]
        public void WaitingIsDiscreet()
        {
            var e = New();
            e.Ask(Add(Listed.Site, "reddit.com"));
            pc.Pass(600);
            Show(e);
            var t = e.BeginRemoval(Listed.Site, "reddit.com");
            pc.Pass(31);
            e.ConfirmRemoval(t.Ticket!, Words.PhraseEn);
            e.Hide();
            var waiting = e.State().Get("pending").List().Single().Map();
            Check.Equal("drop", waiting.Get("change").Map().Str("kind"));
            Check.Null(waiting.Get("change").Map().Get("value"));
            // It can still be kept, by its token.
            Check.Equal("done", e.Cancel(waiting.Str("token")).Result);
            Check.Equal(0, e.State().Get("pending").List().Count);
        }

        [Test("blocking for good needs the entry typed out, and warms up for 72 hours")]
        public void ForGood()
        {
            var e = New();
            e.Ask(Add(Listed.App, "TikTok"));
            Show(e);
            Check.Equal("wrong", e.Forever(Listed.App, "TikTok", "tik").Result);
            var asked = e.Forever(Listed.App, "TikTok", "tiktok");
            Check.Equal("queued", asked.Result);
            Check.Equal(72 * 3_600_000L, asked.Left);
            pc.Pass(72 * 3600);
            e.Tick();
            Check.True(e.Rules.Bound);
            Check.True(e.Rules.Locked);
            Check.Equal("nothing", e.Ask(new Change.Unlock()).Result);
        }

        [Test("during the working hours a loosening is turned away, with when they end")]
        public void WorkingHours()
        {
            var e = New();
            pc.Pass(2 * 3600);
            pc.Now = new DateTime(2026, 11, 24, 10, 0, 0);
            var held = e.Ask(new Change.Wait(1));
            Check.Equal("held", held.Result);
            Check.Equal("17:00", held.Until);
            Check.Equal("done", e.Ask(new Change.Wait(48)).Result, "tightening is taken up at any hour");
            Check.True(e.State().Bool("working"));
        }

        [Test("a wait survives the service stopping, and a restart of the PC is told by its running time starting over")]
        public void KeptAcrossRestarts()
        {
            var e = New();
            e.Ask(new Change.Lock());
            e.Ask(new Change.Unlock());
            pc.Pass(3600);
            e.Tick();
            e.Flush();
            // The service starts again on the same run of the PC: an hour has gone by.
            var again = New();
            Check.True(again.Rules.Locked);
            Check.Equal(23 * 3_600_000L, again.State().Get("pending").List().Single().Map().Long("left"));
            // The PC restarts, with its clock set two days ahead while it was off: only the clock is left to go by.
            pc.UptimeMs = 30_000;
            pc.WallMs += 48 * 3_600_000L;
            var after = New();
            Check.False(after.Rules.Locked, "across a restart the wait goes by the clock");
            // But while it stays on, setting the clock gains nothing.
            after.Ask(new Change.Lock());
            after.Ask(new Change.Unlock());
            pc.WallMs += 48 * 3_600_000L;
            after.Tick();
            Check.True(after.Rules.Locked);
        }

        [Test("a state file that can't be read starts over instead of stopping the service")]
        public void BrokenFile()
        {
            pc.Kept = "{ not json";
            Check.Equal(3, New().Rules.Limits.Count);
        }

        [Test("blocked programs are ended wherever they run, but never what is part of Windows")]
        public void Sweep()
        {
            var e = New();
            e.Ask(Add(Listed.App, "Host"));
            var running = new[]
            {
                new Running(10, "gamehost", "Game Host"),
                new Running(11, "svchost", "Host Process for Windows Services") { Spared = true },
                new Running(12, "chrome", "Google Chrome"),
            };
            Check.Same(new[] { 10 }, e.Sweep(running).Select(r => r.Pid));
        }

        [Test("locked, with nobody watching, what has a limit stays closed; unlocked, it doesn't")]
        public void Unwatched()
        {
            var e = New();
            e.Ask(new Change.PutLimit(new Limit("games", "Games") { Apps = Names.Of("steam"), MinutesPerDay = 60 }));
            e.Ask(Add(Listed.Site, "reddit.com"));
            var steam = new[] { new Running(20, "steam", "Steam") };
            e.Session(true);
            pc.Pass(60);
            Check.False(e.Unwatched, "unlocked");
            Check.Equal(0, e.Sweep(steam).Count);
            Check.Equal(Names.Of("reddit.com"), e.ClosedSites());

            e.Ask(new Change.Lock());
            Check.True(e.Unwatched);
            Check.Same(new[] { 20 }, e.Sweep(steam).Select(r => r.Pid));
            Check.True(e.ClosedSites().Has("youtube.com"));
            // The watcher is back.
            e.Report(Desk, 1, null, null);
            Check.False(e.Unwatched);
            Check.Equal(0, e.Sweep(steam).Count);
            Check.Equal(Names.Of("reddit.com"), e.ClosedSites());
            // Nobody signed in: nothing ought to be watching.
            pc.Pass(60);
            e.Session(false);
            Check.False(e.Unwatched);
        }

        [Test("a PC that slept is not taken to be unwatched until the watcher has had its time to speak again")]
        public void WokenUp()
        {
            var e = New();
            e.Ask(new Change.PutLimit(new Limit("games", "Games") { Apps = Names.Of("steam"), MinutesPerDay = 60 }));
            e.Ask(new Change.Lock());
            var steam = new[] { new Running(20, "steam", "Steam") };
            e.Session(true);
            // Watched and ticking, second by second.
            for (var i = 0; i < 5; i++) { pc.Pass(1); e.Tick(); e.Report(Desk, 1, null, null); }
            Check.False(e.Unwatched);
            Check.True(e.Heard(5_000));
            // Asleep for an hour: the service's next tick comes before the watcher's next word.
            pc.Pass(3600);
            e.Tick();
            Check.False(e.Heard(5_000), "the watcher has not spoken since");
            Check.False(e.Unwatched, "just woken");
            Check.Equal(0, e.Sweep(steam).Count);
            // It wakes too and speaks: watched as before.
            pc.Pass(1); e.Tick(); e.Report(Desk, 1, null, null);
            Check.False(e.Unwatched);
            // Had it stayed quiet for its whole time, with the service ticking on, nothing would be watching.
            for (var i = 0; i < 25; i++) { pc.Pass(1); e.Tick(); }
            Check.True(e.Unwatched, "quiet for 25 s after waking");
            Check.Same(new[] { 20 }, e.Sweep(steam).Select(r => r.Pid));
        }

        [Test("the day's use is kept once a minute, and a change at once")]
        public void Keeping()
        {
            var e = New();
            var before = pc.Keeps;
            for (var i = 0; i < 30; i++) { pc.Pass(1); e.Report(Chrome("youtube.com"), 1, null, null); e.Tick(); }
            Check.Equal(before, pc.Keeps);
            for (var i = 0; i < 40; i++) { pc.Pass(1); e.Report(Chrome("youtube.com"), 1, null, null); e.Tick(); }
            Check.Equal(before + 1, pc.Keeps);
            e.Ask(Add(Listed.Keyword, "casino"));
            Check.Equal(before + 2, pc.Keeps);
        }
    }

    public sealed class CodecTests
    {
        [Test("the book comes back from its file as it went in")]
        public void RoundTrip()
        {
            var stamp = new Stamp(1_000, 2_000, 3);
            var book = new Book(
                new Rules
                {
                    Limits = Presets.Limits.Plus(new Limit("games", "Games") { Apps = Names.Of("steam"), MinutesPerDay = 0 }),
                    Sites = Names.Of("reddit.com"), Keywords = Names.Of("casino", "قمار"), Apps = Names.Of("TikTok"),
                    WaitHours = 48, Locked = true, ForeverApps = Names.Of("TikTok"), SafeSearch = true, FeedSwipes = 10, Work = Presets.Working,
                },
                new[]
                {
                    new Pending(new Change.Drop(Listed.Site, "reddit.com"), 5_000, stamp),
                    new Pending(new Change.PutLimit(Presets.Limits[0] with { MinutesPerDay = null, Hours = null }), 6_000, stamp),
                    new Pending(new Change.Feed(null), 7_000, stamp), new Pending(new Change.Work(null), 8_000, stamp),
                    new Pending(new Change.Unlock(), 9_000, stamp), new Pending(new Change.Wait(1), 10_000, stamp),
                    new Pending(new Change.Safe(false), 11_000, stamp), new Pending(new Change.Forever(Listed.Keyword, "casino"), 12_000, stamp),
                    new Pending(new Change.DropLimit("games"), 13_000, stamp),
                },
                new[] { new Pending(new Change.Add(Listed.Keyword, "قمار"), 100, stamp) });
            var text = Json.Write(Codec.Write(book));
            Check.Equal(book, Codec.ReadBook(Json.Parse(text)));
        }

        [Test("JSON is read and written, with what a page could take for markup written as codes")]
        public void JsonText()
        {
            var text = Json.Write(Json.Obj(("a", "x<y>\"z\"\n"), ("n", 12), ("list", new List<object?> { true, null, 1.5 })));
            Check.False(text.Contains("<"));
            var back = Json.Parse(text).Map();
            Check.Equal("x<y>\"z\"\n", back.Str("a"));
            Check.Equal(12, back.Int("n"));
            Check.Equal(3, back.Get("list").List().Count);
            try { Json.Parse("{\"a\":1} trailing"); throw new Failed("should not parse"); } catch (FormatException) { }
        }
    }

    public sealed class HostsTests
    {
        private const string Original = "# Copyright (c) Microsoft Corp.\r\n#\r\n127.0.0.1 my.local\r\n";

        [Test("the blocked websites are written under the names they go by, and the rest of the file is left as it was")]
        public void Merge()
        {
            var text = Hosts.Merge(Original, new[] { "reddit.com" });
            Check.True(text.StartsWith(Original, StringComparison.Ordinal));
            Check.True(text.Contains("0.0.0.0 reddit.com\r\n") && text.Contains("0.0.0.0 www.reddit.com\r\n") && text.Contains(":: m.reddit.com\r\n"));
            // Written again with other websites, the part is replaced, not added to.
            var again = Hosts.Merge(text, new[] { "x.com" });
            Check.False(again.Contains("reddit.com"));
            Check.Equal(1, again.Split(new[] { Hosts.Begin }, StringSplitOptions.None).Length - 1);
            Check.Equal(again, Hosts.Merge(again, new[] { "x.com" }), "writing the same again changes nothing");
            // With nothing blocked the file is as it was.
            Check.Equal(Original, Hosts.Merge(again, new string[0]));
        }

        [Test("a website in another script is written the way the file needs it")]
        public void OtherScripts()
        {
            Check.True(Hosts.Lines(new[] { "موقع.com" })[0].StartsWith("0.0.0.0 xn--", StringComparison.Ordinal));
            Check.Equal(0, Hosts.Lines(new[] { "bad name" }).Count);
        }
    }

    public sealed class ResolverTests
    {
        private static byte[] Ask(string name, int type = 1, int id = 0x1234, bool sized = false)
        {
            var bytes = new List<byte> { (byte)(id >> 8), (byte)id, 1, 0, 0, 1, 0, 0, 0, 0, 0, (byte)(sized ? 1 : 0) };
            foreach (var part in name.Split('.')) { bytes.Add((byte)part.Length); bytes.AddRange(Encoding.ASCII.GetBytes(part)); }
            bytes.AddRange(new byte[] { 0, (byte)(type >> 8), (byte)type, 0, 1 });
            if (sized) bytes.AddRange(new byte[] { 0, 0, 41, 0x04, 0xD0, 0, 0, 0, 0, 0, 0 });
            return bytes.ToArray();
        }

        // What a name server would send back: the question, and one address with a minute to live.
        private static byte[] Upstream(byte[] query, byte[] address)
        {
            var q = Question.Read(query)!;
            var bytes = new List<byte>(query.Take(q.End));
            bytes[2] = 0x81; bytes[3] = 0x80; bytes[7] = 1; bytes[10] = 0; bytes[11] = 0;
            bytes.AddRange(new byte[] { 0xC0, 0x0C, 0, 1, 0, 1, 0, 0, 0, 60, 0, (byte)address.Length });
            bytes.AddRange(address);
            return bytes.ToArray();
        }

        private static byte[] LastFour(byte[] answer) => answer.Skip(answer.Length - 4).ToArray();

        // The first address among an answer's records, wherever it stands: a real answer can carry more after it.
        private static byte[] FirstAddress(byte[] answer)
        {
            int Skip(int i)
            {
                while (answer[i] != 0)
                {
                    if ((answer[i] & 0xC0) == 0xC0) return i + 2;
                    i += answer[i] + 1;
                }
                return i + 1;
            }
            var at = 12;
            for (var q = 0; q < ((answer[4] << 8) | answer[5]); q++) at = Skip(at) + 4;
            for (var a = 0; a < ((answer[6] << 8) | answer[7]); a++)
            {
                at = Skip(at);
                var type = (answer[at] << 8) | answer[at + 1];
                var length = (answer[at + 8] << 8) | answer[at + 9];
                if (type == 1 && length == 4) return answer.Skip(at + 10).Take(4).ToArray();
                at += 10 + length;
            }
            return new byte[0];
        }

        [Test("a blocked website and everything under it is answered with nowhere, without asking anyone")]
        public void Blocked()
        {
            var asked = 0;
            var r = new Resolver(name => Page.On(name, "reddit.com"), q => { asked++; return null; });
            var answer = r.Answer(Ask("old.Reddit.com"))!;
            Check.Equal(0x12, (int)answer[0]);
            Check.Equal(0, answer[3] & 15, "no error");
            Check.Equal(1, (int)answer[7], "one address");
            Check.Same(new byte[] { 0, 0, 0, 0 }, LastFour(answer));
            Check.Equal(16 + 12, r.Answer(Ask("reddit.com", 28))!.Length - Ask("reddit.com", 28).Length, "and nowhere in the longer kind of address too");
            Check.Equal(0, asked);
        }

        [Test("anything else is carried to the filter, and its answer handed back and remembered")]
        public void Forwarded()
        {
            var asked = new List<byte[]>();
            var r = new Resolver(_ => false, q => { asked.Add(q); return Upstream(q, new byte[] { 216, 239, 38, 120 }); });
            var answer = r.Answer(Ask("www.google.com", id: 0x7777))!;
            Check.Same(new byte[] { 216, 239, 38, 120 }, LastFour(answer));
            Check.Equal(0x77, (int)answer[0]);
            Check.Equal(0, asked[0][0] + asked[0][1], "the filter is asked with no id");
            var again = r.Answer(Ask("WWW.google.com", id: 0x0102))!;
            Check.Equal(1, asked.Count, "remembered");
            Check.Equal(0x01, (int)again[0]);
            Check.Equal(0x02, (int)again[1]);
            Check.True(r.Healthy);
            r.Forget();
            r.Answer(Ask("www.google.com"));
            Check.Equal(2, asked.Count);
        }

        [Test("with the filter out of reach the answer is a failure, never a way round it")]
        public void FilterDown()
        {
            var r = new Resolver(_ => false, q => null);
            var answer = r.Answer(Ask("example.com"))!;
            Check.Equal(2, answer[3] & 15);
            Check.False(r.Healthy);
            Check.Null(r.Answer(new byte[] { 1, 2, 3 }));
        }

        [Test("the filter's own name is answered from memory, or it could never be reached")]
        public void OwnName()
        {
            var r = new Resolver(_ => false, q => throw new Failed("asked the filter for itself"));
            var answer = r.Answer(Ask(SafeSearch.DohHost))!;
            Check.Equal(SafeSearch.DohAddresses.Length, (int)answer[7]);
            Check.Equal(0, (int)r.Answer(Ask(SafeSearch.DohHost, 28))![7]);
        }

        [Test("lookups are answered over both ways they can arrive, and an answer too large is marked as cut")]
        public void OverTheWire()
        {
            var big = Enumerable.Repeat((byte)7, 2000).ToArray();
            using (var r = new Resolver(name => name == "blocked.example", q => Question.Read(q)!.Name == "big.example" ? Upstream(q, big) : Upstream(q, new byte[] { 1, 2, 3, 4 })))
            {
                var port = FreePort();
                r.Listen(new IPEndPoint(IPAddress.Loopback, port));
                using (var udp = new UdpClient())
                {
                    udp.Client.ReceiveTimeout = 3000;
                    udp.Connect(IPAddress.Loopback, port);
                    var from = new IPEndPoint(IPAddress.Any, 0);
                    udp.Send(Ask("example.com"), Ask("example.com").Length);
                    Check.Same(new byte[] { 1, 2, 3, 4 }, LastFour(udp.Receive(ref from)));
                    udp.Send(Ask("blocked.example"), Ask("blocked.example").Length);
                    Check.Same(new byte[] { 0, 0, 0, 0 }, LastFour(udp.Receive(ref from)));
                    udp.Send(Ask("big.example", sized: true), Ask("big.example", sized: true).Length);
                    var cut = udp.Receive(ref from);
                    Check.Equal(2, cut[2] & 2, "marked as cut");
                    Check.True(cut.Length < 100);
                }
                using (var tcp = new TcpClient())
                {
                    tcp.Connect(IPAddress.Loopback, port);
                    var stream = tcp.GetStream();
                    var q = Ask("big.example");
                    stream.Write(new[] { (byte)(q.Length >> 8), (byte)q.Length }, 0, 2);
                    stream.Write(q, 0, q.Length);
                    var head = new byte[2];
                    stream.Read(head, 0, 2);
                    Check.True(((head[0] << 8) | head[1]) > 2000, "whole, over the other way");
                }
            }
        }

        [Test("(needs the internet; set SAFEGUARD_ONLINE=1) the filter forces safe search and refuses adult websites")]
        public void TheRealFilter()
        {
            if (Environment.GetEnvironmentVariable("SAFEGUARD_ONLINE") != "1") return;
            using (var filter = new Filter())
            {
                var r = new Resolver(_ => false, filter.Ask);
                Check.Same(new byte[] { 216, 239, 38, 120 }, FirstAddress(r.Answer(Ask("www.google.com"))!), "forcesafesearch.google.com");
                Check.Same(new byte[] { 216, 239, 38, 119 }, FirstAddress(r.Answer(Ask("www.youtube.com"))!), "restrict.youtube.com");
                Check.Equal(3, r.Answer(Ask("pornhub.com"))![3] & 15, "no such name");
                Check.True(r.Healthy);
            }
        }

        public static int FreePort()
        {
            var l = new TcpListener(IPAddress.Loopback, 0);
            l.Start();
            var port = ((IPEndPoint)l.LocalEndpoint).Port;
            l.Stop();
            return port;
        }
    }

    public sealed class SiteTests : IDisposable
    {
        private readonly FakeHost pc = new FakeHost();
        private readonly Engine engine;
        private readonly Site site;
        private readonly HttpClient http = new HttpClient();
        private readonly string at;

        public SiteTests()
        {
            engine = new Engine(pc, "1.0");
            var port = ResolverTests.FreePort();
            site = new Site(engine, port, "secret-key");
            site.Start();
            at = "http://127.0.0.1:" + port;
        }

        public void Dispose() { site.Dispose(); http.Dispose(); }

        private HttpResponseMessage Send(HttpMethod method, string path, string? body = null, string? key = "secret-key", string? host = null, string? origin = null)
        {
            var request = new HttpRequestMessage(method, at + path);
            if (key != null) request.Headers.Add("X-Safeguard-Key", key);
            if (host != null) request.Headers.Host = host;
            if (origin != null) request.Headers.Add("Origin", origin);
            if (body != null) request.Content = new StringContent(body, Encoding.UTF8, "application/json");
            return http.SendAsync(request).GetAwaiter().GetResult();
        }

        private static Dictionary<string, object?> Read(HttpResponseMessage r) => Json.Parse(r.Content.ReadAsStringAsync().GetAwaiter().GetResult()).Map();

        [Test("the pages are served, and what they talk to answers only with the key")]
        public void KeyNeeded()
        {
            var page = Send(HttpMethod.Get, "/", key: null);
            Check.Equal(HttpStatusCode.OK, page.StatusCode);
            Check.True(page.Headers.Contains("Content-Security-Policy"));
            Check.Equal(HttpStatusCode.Unauthorized, Send(HttpMethod.Get, "/api/state", key: null).StatusCode);
            Check.Equal(HttpStatusCode.Unauthorized, Send(HttpMethod.Get, "/api/state", key: "wrong-key!").StatusCode);
            Check.Equal("1.0", Read(Send(HttpMethod.Get, "/api/state")).Str("version"));
            Check.Equal(HttpStatusCode.NotFound, Send(HttpMethod.Get, "/../secret").StatusCode);
        }

        [Test("a page from elsewhere is turned away, even one that has been pointed at this PC")]
        public void OtherOrigins()
        {
            Check.False(Send(HttpMethod.Get, "/api/state", host: "evil.example").IsSuccessStatusCode);
            Check.Equal(HttpStatusCode.Forbidden, Send(HttpMethod.Post, "/api/ask", "{}", origin: "https://evil.example").StatusCode);
        }

        [Test("its own pages are never closed, whatever word is blocked, and a page elsewhere with that word still is")]
        public void OwnPages()
        {
            Send(HttpMethod.Post, "/api/ask", "{\"change\":{\"kind\":\"add\",\"list\":\"keyword\",\"value\":\"limit\"}}");
            var port = at.Substring(at.LastIndexOf(':') + 1);
            string Act(string address) => Read(Send(HttpMethod.Post, "/api/report",
                Json.Write(Json.Obj(("app", "chrome"), ("label", "Google Chrome"), ("browser", true), ("address", address), ("title", "Safeguard limit"), ("window", 1))))).Str("act");
            Check.Equal("none", Act("127.0.0.1:" + port + "/#/limit/youtube"));
            Check.Equal("none", Act("http://localhost:" + port + "/#/limit/youtube"));
            Check.Equal("page", Act("127.0.0.1:" + port + "0/#/limit/youtube"), "another port is another website");
            Check.Equal("page", Act("example.com/limit"));
        }

        [Test("a change asked for on the pages is taken up, and the watcher's report is answered")]
        public void AskAndReport()
        {
            var asked = Read(Send(HttpMethod.Post, "/api/ask", "{\"change\":{\"kind\":\"add\",\"list\":\"site\",\"value\":\"Reddit.com\"}}"));
            Check.Equal("done", asked.Str("result"));
            Check.Equal(Names.Of("reddit.com"), engine.Rules.Sites);
            var reply = Read(Send(HttpMethod.Post, "/api/report", "{\"app\":\"chrome.exe\",\"label\":\"Google Chrome\",\"browser\":true,\"address\":\"old.reddit.com/r\",\"title\":\"x\",\"window\":5,\"culture\":\"en-GB\"}"));
            Check.Equal("page", reply.Str("act"));
            Check.True(reply.Get("cover").Map().Str("reason").Contains("reddit.com"));
            Check.Equal(HttpStatusCode.BadRequest, Send(HttpMethod.Post, "/api/ask", "{ not json").StatusCode);
            // Taking it off is not for the quick way, once the moment in which it was a slip has passed.
            pc.Pass(600);
            Check.Equal("invalid", Read(Send(HttpMethod.Post, "/api/ask", "{\"change\":{\"kind\":\"drop\",\"list\":\"site\",\"value\":\"reddit.com\"}}")).Str("result"));
        }
    }
}
