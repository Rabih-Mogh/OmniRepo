using System;
using System.Collections;
using System.Collections.Generic;
using System.Linq;

namespace Safeguard.Core
{
    /// <summary>A set of names that is equal to another holding the same names, kept in order.</summary>
    public sealed class Names : IEnumerable<string>, IEquatable<Names>
    {
        private readonly string[] items;

        public static readonly Names None = new Names(new string[0]);

        private Names(string[] sorted) { items = sorted; }

        public static Names Of(params string[] values) => From(values);

        public static Names From(IEnumerable<string>? values)
        {
            if (values == null) return None;
            var sorted = values.Distinct(StringComparer.Ordinal).OrderBy(v => v, StringComparer.Ordinal).ToArray();
            return sorted.Length == 0 ? None : new Names(sorted);
        }

        public int Count => items.Length;
        public bool IsEmpty => items.Length == 0;
        public bool Has(string value) => Array.BinarySearch(items, value, StringComparer.Ordinal) >= 0;
        public bool HasAll(Names other) => other.items.All(Has);
        public Names With(string value) => Has(value) ? this : From(items.Concat(new[] { value }));
        public Names Without(string value) => Has(value) ? From(items.Where(v => v != value)) : this;
        public Names Plus(Names other) => From(items.Concat(other.items));

        public IEnumerator<string> GetEnumerator() => ((IEnumerable<string>)items).GetEnumerator();
        IEnumerator IEnumerable.GetEnumerator() => items.GetEnumerator();

        public bool Equals(Names? other) => other != null && items.SequenceEqual(other.items, StringComparer.Ordinal);
        public override bool Equals(object? obj) => Equals(obj as Names);
        public override int GetHashCode() => items.Aggregate(17, (h, v) => unchecked(h * 31 + StringComparer.Ordinal.GetHashCode(v)));
        public override string ToString() => "{" + string.Join(", ", items) + "}";
    }

    /// <summary>A list that is equal to another holding equal things in the same order.</summary>
    public sealed class Seq<T> : IReadOnlyList<T>, IEquatable<Seq<T>>
    {
        private readonly T[] items;

        public static readonly Seq<T> Empty = new Seq<T>(new T[0]);

        private Seq(T[] items) { this.items = items; }

        public static Seq<T> From(IEnumerable<T>? values)
        {
            if (values == null) return Empty;
            if (values is Seq<T> seq) return seq;
            var array = values.ToArray();
            return array.Length == 0 ? Empty : new Seq<T>(array);
        }

        public int Count => items.Length;
        public T this[int index] => items[index];
        public Seq<T> Plus(T value) => From(items.Concat(new[] { value }));
        public Seq<T> Plus(IEnumerable<T> values) => From(items.Concat(values));

        public IEnumerator<T> GetEnumerator() => ((IEnumerable<T>)items).GetEnumerator();
        IEnumerator IEnumerable.GetEnumerator() => items.GetEnumerator();

        public bool Equals(Seq<T>? other) => other != null && items.SequenceEqual(other.items);
        public override bool Equals(object? obj) => Equals(obj as Seq<T>);
        public override int GetHashCode() => items.Aggregate(17, (h, v) => unchecked(h * 31 + (v == null ? 0 : v.GetHashCode())));
        public override string ToString() => "[" + string.Join(", ", items) + "]";
    }

    public static class SeqExtensions
    {
        public static Seq<T> ToSeq<T>(this IEnumerable<T> values) => Seq<T>.From(values);
    }
}

namespace System.Runtime.CompilerServices
{
    // What records need, which .NET Framework doesn't have.
    internal static class IsExternalInit { }
}
