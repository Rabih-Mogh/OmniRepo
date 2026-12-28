using System;
using System.Globalization;
using System.Linq;
using System.Text.RegularExpressions;

namespace Safeguard.Core
{
    /// <summary>Reading what a browser shows: the website it is on, and whether a word is there.</summary>
    public static class Page
    {
        /// <summary>The host in an address as a browser shows it, with or without "https://"; null for anything else, a search say.</summary>
        public static string? HostOf(string? address)
        {
            if (address == null) return null;
            // Browsers put invisible direction marks around an address.
            var s = new string(address.Where(c => char.GetUnicodeCategory(c) != UnicodeCategory.Format).ToArray()).Trim().ToLowerInvariant();
            if (s.Length == 0 || s.Any(char.IsWhiteSpace)) return null;
            var scheme = s.IndexOf("://", StringComparison.Ordinal);
            if (scheme >= 0) s = s.Substring(scheme + 3);
            var end = s.IndexOfAny(new[] { '/', '?', '#' });
            if (end >= 0) s = s.Substring(0, end);
            var at = s.LastIndexOf('@');
            if (at >= 0) s = s.Substring(at + 1);
            var port = s.IndexOf(':');
            if (port >= 0) s = s.Substring(0, port);
            if (s.IndexOf('.') < 0 || s.StartsWith(".", StringComparison.Ordinal) || s.EndsWith(".", StringComparison.Ordinal)) return null;
            if (!s.All(c => char.IsLetterOrDigit(c) || c == '.' || c == '-')) return null;
            return s;
        }

        /// <summary>A website as the user typed it, in the form the lists keep; null when it isn't one.</summary>
        public static string? Site(string entry)
        {
            var host = HostOf(entry);
            if (host == null) return null;
            return host.StartsWith("www.", StringComparison.Ordinal) ? host.Substring(4) : host;
        }

        /// <summary>Whether <paramref name="host"/> is <paramref name="site"/> or sits under it, as m.example.com does under example.com.</summary>
        public static bool On(string host, string site) => host == site || host.EndsWith("." + site, StringComparison.Ordinal);
    }

    /// <summary>Comparing a sentence typed by hand with the one it was to be.</summary>
    public static class Typed
    {
        private static readonly Regex Marks = new Regex("[\u064B-\u0652\u0640]");
        private static readonly Regex Alifs = new Regex("[أإآ]");
        private static readonly Regex Gaps = new Regex(@"[^\p{L}\p{N}]+");

        /// <summary>The words alone: no capitals, punctuation, or the signs Arabic may be written with or without.</summary>
        public static string Plain(string text) =>
            Gaps.Replace(Alifs.Replace(Marks.Replace(text.ToLowerInvariant(), ""), "ا"), " ").Trim();

        public static bool Same(string typed, string wanted) => Plain(typed) == Plain(wanted);
    }
}
