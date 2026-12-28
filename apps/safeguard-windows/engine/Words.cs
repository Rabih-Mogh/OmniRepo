using System;
using System.Globalization;

namespace Safeguard.Guard
{
    /// <summary>The few words the service itself has to know, in English and Arabic.</summary>
    public static class Words
    {
        /// <summary>The sentence typed by hand before a website is taken off the list.</summary>
        public const string PhraseEn = "I have decided to stop blocking this";
        public const string PhraseAr = "قررت إيقاف حظر هذا";

        /// <summary>"ar" for a language tag that is Arabic, "en" for anything else.</summary>
        public static string Language(string? tag) =>
            tag != null && tag.Trim().ToLowerInvariant().StartsWith("ar", StringComparison.Ordinal) ? "ar" : "en";

        public static string Clock(DateTime t) => t.ToString("HH:mm", CultureInfo.InvariantCulture);
    }
}
