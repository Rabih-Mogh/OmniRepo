using System;
using System.Collections.Generic;
using System.Globalization;
using System.Linq;
using System.Text;
using Safeguard.Core;

namespace Safeguard.Guard
{
    /// <summary>
    /// The part of Windows' hosts file that is Safeguard's: the blocked websites, pointed at
    /// nowhere, for every program on the PC. The file can't say "and everything under it",
    /// so each website is written with the names it most often goes by.
    /// </summary>
    public static class Hosts
    {
        public const string Begin = "# Safeguard: blocked websites. This part is rewritten by Safeguard.";
        public const string End = "# Safeguard: end";

        private static readonly string[] Under = { "", "www.", "m.", "mobile." };

        /// <summary>The name as the file needs it, in plain letters; null when it can't be written so.</summary>
        public static string? Ascii(string site)
        {
            try
            {
                var ascii = new IdnMapping().GetAscii(site).ToLowerInvariant();
                return ascii.All(c => (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '.' || c == '-') ? ascii : null;
            }
            catch (ArgumentException) { return null; }
        }

        /// <summary>The lines that close <paramref name="sites"/>.</summary>
        public static List<string> Lines(IEnumerable<string> sites)
        {
            var lines = new List<string>();
            foreach (var site in sites.Select(Ascii).Where(s => s != null).Distinct().OrderBy(s => s, StringComparer.Ordinal))
                foreach (var prefix in Under)
                {
                    lines.Add("0.0.0.0 " + prefix + site);
                    lines.Add(":: " + prefix + site);
                }
            return lines;
        }

        /// <summary>
        /// The file's text with Safeguard's part made to close <paramref name="sites"/>, and
        /// everything else in it left as it was. With no sites the part is taken out.
        /// </summary>
        public static string Merge(string text, IEnumerable<string> sites)
        {
            var newline = text.Contains("\r\n") || !text.Contains("\n") ? "\r\n" : "\n";
            var kept = new List<string>();
            var inside = false;
            foreach (var line in text.Replace("\r\n", "\n").Split('\n'))
            {
                var t = line.Trim();
                if (t == Begin) { inside = true; continue; }
                if (t == End) { inside = false; continue; }
                if (!inside) kept.Add(line);
            }
            while (kept.Count > 0 && kept[kept.Count - 1].Trim().Length == 0) kept.RemoveAt(kept.Count - 1);
            var lines = Lines(sites);
            var sb = new StringBuilder();
            foreach (var line in kept) sb.Append(line).Append(newline);
            if (lines.Count > 0)
            {
                if (kept.Count > 0) sb.Append(newline);
                sb.Append(Begin).Append(newline);
                foreach (var line in lines) sb.Append(line).Append(newline);
                sb.Append(End).Append(newline);
            }
            return sb.ToString();
        }
    }
}
