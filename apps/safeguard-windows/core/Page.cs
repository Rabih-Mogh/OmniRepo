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

        /// <summary>
        /// Whether <paramref name="text"/> says <paramref name="word"/>, whatever the capitals. An
        /// English word has to stand alone, so "bet" isn't found in "better". Other scripts join
        /// words to their neighbours (Arabic writes "the" onto the word), so there the word is
        /// looked for anywhere.
        /// </summary>
        public static bool Mentions(string? text, string word)
        {
            var w = word.Trim().ToLowerInvariant();
            if (w.Length == 0 || text == null) return false;
            var t = text.ToLowerInvariant();
            if (!w.All(c => c < 128)) return t.IndexOf(w, StringComparison.Ordinal) >= 0;
            var at = t.IndexOf(w, StringComparison.Ordinal);
            while (at >= 0)
            {
                var before = at == 0 || !char.IsLetterOrDigit(t[at - 1]);
                var after = at + w.Length == t.Length || !char.IsLetterOrDigit(t[at + w.Length]);
                if (before && after) return true;
                at = t.IndexOf(w, at + 1, StringComparison.Ordinal);
            }
            return false;
        }
    }

    /// <summary>
    /// Short videos that follow one another at a scroll: YouTube's Shorts, Instagram's and
    /// Facebook's reels, TikTok. One of them, opened from a link someone sent, is a video like
    /// any other. What is limited is going on from it to the next and the next, which is the
    /// scrolling the feed is built to keep going.
    /// </summary>
    public static class Feed
    {
        // On the web each short video has an address of its own.
        private static readonly Regex[] Pages =
        {
            new Regex(@"(?:^|\.)youtube\.com/shorts/([\w-]+)", RegexOptions.CultureInvariant),
            new Regex(@"(?:^|\.)instagram\.com/(?:[\w.]+/)?reels?/([\w-]+)", RegexOptions.CultureInvariant),
            new Regex(@"(?:^|\.)facebook\.com/(?:reel|share/r)/([\w-]+)", RegexOptions.CultureInvariant),
            new Regex(@"(?:^|\.)tiktok\.com/@[\w.-]+/video/(\d+)", RegexOptions.CultureInvariant),
        };

        /// <summary>
        /// The short video a browser is showing, told by its address: something that is the
        /// same for as long as it is the same video and differs for the next. Null when the
        /// address isn't that of a short video.
        /// </summary>
        public static string? Video(string? address)
        {
            if (address == null) return null;
            var plain = address.Trim().ToLowerInvariant();
            var scheme = plain.IndexOf("://", StringComparison.Ordinal);
            if (scheme >= 0) plain = plain.Substring(scheme + 3);
            var end = plain.IndexOfAny(new[] { '?', '#' });
            if (end >= 0) plain = plain.Substring(0, end);
            foreach (var page in Pages)
            {
                var m = page.Match(plain);
                if (m.Success) return m.Value.TrimStart('.');
            }
            return null;
        }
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
