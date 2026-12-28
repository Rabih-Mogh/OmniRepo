using System;
using System.Collections.Generic;
using System.Linq;

namespace Safeguard.Core
{
    /// <summary>Something the user asks to change in the <see cref="Rules"/>.</summary>
    public abstract record Change
    {
        public sealed record Add(Listed List, string Value) : Change;
        public sealed record Drop(Listed List, string Value) : Change;

        /// <summary>Keeps an entry on its list for good. It always warms up for <see cref="Book.WarmUp"/> first.</summary>
        public sealed record Forever(Listed List, string Value) : Change;

        /// <summary>Adds the limit, or replaces the one with the same id.</summary>
        public sealed record PutLimit(Limit Limit) : Change;
        public sealed record DropLimit(string Id) : Change;
        public sealed record Wait(int Hours) : Change;

        /// <summary>Switches safe search on or off.</summary>
        public sealed record Safe(bool Enabled) : Change;

        /// <summary>Sets how many times a day short videos may be scrolled on; null lifts the limit.</summary>
        public sealed record Feed(int? Swipes) : Change;

        /// <summary>Sets the working hours, during which nothing is loosened; null for none.</summary>
        public sealed record Work(Hours? Hours) : Change;
        public sealed record Lock : Change;
        public sealed record Unlock : Change;

        public Rules On(Rules rules)
        {
            switch (this)
            {
                case Add a: return rules.With(a.List, rules.Of(a.List).With(a.Value));
                case Drop d: return rules.With(d.List, rules.Of(d.List).Without(d.Value));
                // An entry that has gone from its list in the meantime has nothing to keep. Otherwise
                // the rules lock with it, and stay locked.
                case Forever f:
                    return !rules.Of(f.List).Has(f.Value)
                        ? rules
                        : rules.WithForever(f.List, rules.Forever(f.List).With(f.Value)) with { Locked = true };
                case PutLimit p:
                    return rules.Limits.Any(l => l.Id == p.Limit.Id)
                        ? rules with { Limits = rules.Limits.Select(l => l.Id == p.Limit.Id ? p.Limit : l).ToSeq() }
                        : rules with { Limits = rules.Limits.Plus(p.Limit) };
                case DropLimit d: return rules with { Limits = rules.Limits.Where(l => l.Id != d.Id).ToSeq() };
                case Wait w: return rules with { WaitHours = w.Hours };
                case Safe s: return rules with { SafeSearch = s.Enabled };
                case Feed f: return rules with { FeedSwipes = f.Swipes };
                case Work w: return rules with { Work = w.Hours };
                case Lock _: return rules with { Locked = true };
                case Unlock _: return rules with { Locked = false };
                default: throw new InvalidOperationException();
            }
        }

        /// <summary>Whether this lets through anything <paramref name="rules"/> holds back.</summary>
        public bool Loosens(Rules rules)
        {
            switch (this)
            {
                case Add _: case Forever _: case Lock _: return false;
                case Drop _: case DropLimit _: return true;
                case Unlock _: return rules.Locked;
                case PutLimit p:
                    var old = rules.Limits.FirstOrDefault(l => l.Id == p.Limit.Id);
                    return old != null && !p.Limit.AsStrictAs(old);
                case Wait w: return w.Hours < rules.WaitHours;
                case Safe s: return !s.Enabled && rules.SafeSearch;
                case Feed f: return Looser(f.Swipes, rules.FeedSwipes);
                // Fewer working hours loosen: there are then hours in which the rules can be loosened that there weren't.
                case Work w: return rules.Work != null && (w.Hours == null || !w.Hours.Covers(rules.Work));
                default: throw new InvalidOperationException();
            }
        }

        /// <summary>
        /// Whether this has to wait its turn. Whatever loosens the rules does, locked or not:
        /// the moment one wants a rule gone is the moment it was made for. Blocking an entry
        /// for good waits too, though it loosens nothing: its wait is the time left to think
        /// again. Locking only adds that the program itself can't be switched off or removed.
        /// </summary>
        public bool Waits(Rules rules) => this is Forever || Loosens(rules);

        /// <summary>Whether a limit of <paramref name="a"/> scrolls a day lets through more than one of <paramref name="b"/>; null is no limit at all.</summary>
        internal static bool Looser(int? a, int? b) => b != null && (a == null || a > b);

        internal string? LimitId => (this as PutLimit)?.Limit.Id;

        // A second request about the same thing takes the place of the first, and waits afresh.
        internal bool Replaces(Change old)
        {
            switch (this)
            {
                case PutLimit p: return old.LimitId == p.Limit.Id;
                case Wait _: return old is Wait;
                case Feed _: return old is Feed;
                case Work _: return old is Work;
                // Keeping an entry for good withdraws its coming off, as adding it again does.
                case Forever f: return old.Equals(new Drop(f.List, f.Value));
                default: return false;
            }
        }
    }

    /// <summary>
    /// A moment as the PC gives it: the clock (<see cref="Wall"/>), the milliseconds since it
    /// started (<see cref="Elapsed"/>) and how many times it has started (<see cref="Boot"/>).
    /// The clock can be set by hand; the other two can't, which is what a wait is measured by.
    /// </summary>
    public sealed record Stamp(long Wall, long Elapsed, int Boot);

    /// <summary>A change that is waiting its turn: <see cref="Left"/> milliseconds were still to go at <see cref="Seen"/>.</summary>
    public sealed record Pending(Change Change, long Left, Stamp Seen)
    {
        /// <summary>
        /// The same wait at <paramref name="now"/>. While the PC stays on, the time gone by is
        /// read off its running time, so setting the clock forward gains nothing. Across a
        /// restart only the clock is left to go by.
        /// </summary>
        public Pending At(Stamp now)
        {
            var sameRun = now.Boot == Seen.Boot && now.Elapsed >= Seen.Elapsed;
            var gone = sameRun ? now.Elapsed - Seen.Elapsed : now.Wall - Seen.Wall;
            return this with { Left = Left - Math.Max(0, gone), Seen = now };
        }
    }

    /// <summary>
    /// The rules in force, the changes waiting to loosen them (<see cref="Pending"/>), and
    /// what was changed a moment ago and can still be put back at once (<see cref="Fresh"/>),
    /// each with what is left of that moment. For an entry put on a blocked list it is the
    /// adding of it. For a limit it is the limit as it was before it was made stricter, which
    /// it can go back to, and, for one that is new, its removal. For the scroll limit it is
    /// what it was before.
    /// </summary>
    public sealed record Book
    {
        public Rules Rules { get; init; } = new Rules();
        public Seq<Pending> Pending { get; init; } = Seq<Pending>.Empty;
        public Seq<Pending> Fresh { get; init; } = Seq<Pending>.Empty;

        public Book() { }

        public Book(Rules rules, IEnumerable<Pending>? pending = null, IEnumerable<Pending>? fresh = null)
        {
            Rules = rules;
            Pending = pending.ToSeqOrEmpty();
            Fresh = fresh.ToSeqOrEmpty();
        }

        /// <summary>How long a new entry can still be taken back at once, in milliseconds.</summary>
        public const long Grace = 5 * 60_000L;

        /// <summary>How long the limits a first run starts with can be changed freely, while they are being set up.</summary>
        public const long Settle = 60 * 60_000L;

        /// <summary>How long blocking an entry for good warms up: until then it can be withdrawn.</summary>
        public const int WarmUpHours = 72;
        public const long WarmUp = WarmUpHours * 3_600_000L;

        /// <summary>The book of a first run: the rules, with their limits free to change or remove for <see cref="Settle"/>.</summary>
        public static Book Starting(Rules rules, Stamp now) =>
            new Book(rules, null, rules.Limits.SelectMany(l => Free(l.Id)).Select(c => new Pending(c, Settle, now)));

        // What makes a limit free to change and to remove: it may go back to no limit at all, or go.
        private static IEnumerable<Change> Free(string id) => new Change[] { new Change.PutLimit(new Limit(id, "")), new Change.DropLimit(id) };

        /// <summary>
        /// Takes up <paramref name="change"/>: after the wait if it is one that waits, at once
        /// otherwise. <paramref name="time"/> is the time of day, which the working hours go by:
        /// during them nothing that loosens is taken up at all (see <see cref="Held"/>).
        /// </summary>
        public Book Ask(Change change, Stamp now, DateTime? time = null)
        {
            // What is blocked for good keeps the rules locked, and nothing asks otherwise.
            if (change is Change.Unlock && Rules.Bound) return this;
            if (change is Change.Forever f && (!Rules.Of(f.List).Has(f.Value) || Rules.Forever(f.List).Has(f.Value))) return this;
            if (change is Change.Drop d)
            {
                if (!Rules.Of(d.List).Has(d.Value)) return this;
                // An entry that is there for good doesn't come off, and one that is on its way
                // to being so has that withdrawn first.
                if (Rules.Forever(d.List).Has(d.Value) || Pending.Any(p => p.Change.Equals(new Change.Forever(d.List, d.Value)))) return this;
            }
            var undone = Undone(change);
            if (undone != null) return undone;
            if (Held(change, time)) return this;
            if (!change.Waits(Rules))
            {
                // A change that tightens withdraws its looser opposite that was waiting: that one
                // was drawn up without this change, and would undo it on arriving.
                IEnumerable<Pending> still;
                switch (change)
                {
                    case Change.PutLimit p: still = Pending.Where(x => x.Change.LimitId != p.Limit.Id); break;
                    case Change.Add a: still = Pending.Where(x => !x.Change.Equals(new Change.Drop(a.List, a.Value))); break;
                    case Change.Wait _: still = Pending.Where(x => !(x.Change is Change.Wait)); break;
                    case Change.Safe _: still = Pending.Where(x => !(x.Change is Change.Safe)); break;
                    case Change.Feed _: still = Pending.Where(x => !(x.Change is Change.Feed)); break;
                    case Change.Work _: still = Pending.Where(x => !(x.Change is Change.Work)); break;
                    default: still = Pending; break;
                }
                // What this change can be put back to, for a moment.
                var back = new List<Change>();
                if (change is Change.Add add && !Rules.Of(add.List).Has(add.Value)) back.Add(change);
                else if (change is Change.PutLimit put && !Fresh.Any(x => x.Change.LimitId == put.Limit.Id))
                {
                    var old = Rules.Limits.FirstOrDefault(l => l.Id == put.Limit.Id);
                    if (old == null) back.AddRange(Free(put.Limit.Id));
                    else if (!old.Equals(put.Limit)) back.Add(new Change.PutLimit(old));
                }
                else if (change is Change.Feed feed && feed.Swipes != Rules.FeedSwipes && !Fresh.Any(x => x.Change is Change.Feed))
                {
                    back.Add(new Change.Feed(Rules.FeedSwipes));
                }
                return new Book(change.On(Rules), still, Fresh.Concat(back.Select(c => new Pending(c, Grace, now))));
            }
            if (Pending.Any(p => p.Change.Equals(change))) return this;
            var others = Pending.Where(p => !change.Replaces(p.Change));
            var wait = change is Change.Forever ? WarmUp : Rules.WaitHours * 3_600_000L;
            return this with { Pending = others.Concat(new[] { new Pending(change, wait, now) }).ToSeq() };
        }

        /// <summary>
        /// <paramref name="change"/> as the putting right of a slip, which is done at once and
        /// at any hour: an entry that was added a moment ago comes off; a limit made stricter
        /// a moment ago goes back to no looser than it was, and one made a moment ago goes
        /// altogether; the scroll limit goes back to no looser than it was. Null when the
        /// change isn't that.
        /// </summary>
        private Book? Undone(Change change)
        {
            switch (change)
            {
                case Change.Drop d:
                    var added = new Change.Add(d.List, d.Value);
                    if (Fresh.Any(x => x.Change.Equals(added)))
                        return new Book(change.On(Rules), Pending, Fresh.Where(x => !x.Change.Equals(added)));
                    break;
                case Change.PutLimit p:
                    if (change.Loosens(Rules))
                    {
                        var was = Fresh.Select(x => (x.Change as Change.PutLimit)?.Limit).FirstOrDefault(l => l != null && l.Id == p.Limit.Id);
                        if (was != null && p.Limit.AsStrictAs(was))
                            return this with { Rules = change.On(Rules), Pending = Pending.Where(x => x.Change.LimitId != p.Limit.Id).ToSeq() };
                    }
                    break;
                case Change.DropLimit dl:
                    if (Fresh.Any(x => x.Change.Equals(change)))
                        return new Book(
                            change.On(Rules),
                            Pending.Where(x => x.Change.LimitId != dl.Id),
                            Fresh.Where(x => !x.Change.Equals(change) && x.Change.LimitId != dl.Id));
                    break;
                case Change.Feed f:
                    if (change.Loosens(Rules))
                    {
                        var was = Fresh.Select(x => x.Change as Change.Feed).FirstOrDefault(x => x != null);
                        if (was != null && !Change.Looser(f.Swipes, was.Swipes))
                            return this with { Rules = change.On(Rules), Pending = Pending.Where(x => !(x.Change is Change.Feed)).ToSeq() };
                    }
                    break;
            }
            return null;
        }

        /// <summary>
        /// Whether <paramref name="change"/> is turned away at <paramref name="time"/> because
        /// it would loosen something during the working hours. Then it can't even be asked
        /// for: the hours meant for work are not the hours to be bargaining with the rules in.
        /// </summary>
        public bool Held(Change change, DateTime? time) => Working(time) && change.Loosens(Rules) && Undone(change) == null;

        /// <summary>Whether <paramref name="change"/> would be done at once as the putting right of a slip.</summary>
        public bool Slip(Change change) => Undone(change) != null;

        public bool Working(DateTime? time) => time != null && Rules.Work != null && Rules.Work.Holds(time.Value);

        public Book Cancel(Change change) => this with { Pending = Pending.Where(p => !p.Change.Equals(change)).ToSeq() };

        /// <summary>
        /// The book at <paramref name="now"/>: waits that have run out are applied, and so is
        /// whatever no longer has to wait. A wait that runs out during the working hours, by
        /// <paramref name="time"/>, is held until they are over: nothing is loosened in them.
        /// </summary>
        public Book At(Stamp now, DateTime? time = null)
        {
            if (Pending.Count == 0 && Fresh.Count == 0) return this;
            var rules = Rules;
            var still = new List<Pending>();
            foreach (var p in Pending)
            {
                var q = p.At(now);
                // An unlock that was waiting when something became blocked for good is dropped.
                if (q.Change is Change.Unlock && rules.Bound) continue;
                var held = time != null && rules.Work != null && rules.Work.Holds(time.Value) && q.Change.Loosens(rules);
                var due = q.Left <= 0 && !held;
                if (due || !q.Change.Waits(rules)) rules = q.Change.On(rules); else still.Add(q);
            }
            return new Book(rules, still, Fresh.Select(x => x.At(now)).Where(x => x.Left > 0));
        }
    }

    internal static class BookExtensions
    {
        public static Seq<T> ToSeqOrEmpty<T>(this IEnumerable<T>? values) => values == null ? Seq<T>.Empty : Seq<T>.From(values);
    }
}
