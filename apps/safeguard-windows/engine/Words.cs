using System;
using System.Collections.Generic;
using System.Globalization;
using Safeguard.Core;

namespace Safeguard.Guard
{
    /// <summary>What the screen over something closed says.</summary>
    public sealed record Cover
    {
        public string Title { get; init; } = "";
        /// <summary>Why it was closed, in a sentence.</summary>
        public string Reason { get; init; } = "";
        /// <summary>What stands over the time it opens again, when it does by itself.</summary>
        public string? Opens { get; init; }
        /// <summary>When it opens again, shown largest: a time, or "Tomorrow".</summary>
        public string? When { get; init; }
        public string Ok { get; init; } = "OK";
        public bool Rtl { get; init; }

        public Dictionary<string, object?> ToJson() => Json.Obj(
            ("title", Title), ("reason", Reason), ("opens", Opens), ("when", When), ("ok", Ok), ("rtl", Rtl));

        public static Cover FromJson(Dictionary<string, object?> m) => new Cover
        {
            Title = m.Str("title"), Reason = m.Str("reason"), Opens = m.Get("opens") as string, When = m.Get("when") as string,
            Ok = m.Str("ok", "OK"), Rtl = m.Bool("rtl"),
        };
    }

    /// <summary>The words of the screen over something closed, in English and Arabic.</summary>
    public static class Words
    {
        /// <summary>The sentence typed by hand before an entry is taken off a list.</summary>
        public const string PhraseEn = "I have decided to stop blocking this";
        public const string PhraseAr = "قررت إيقاف حظر هذا";

        private static readonly string[] DaysEn = { "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday" };
        private static readonly string[] DaysAr = { "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت" };

        /// <summary>"ar" for a language tag that is Arabic, "en" for anything else.</summary>
        public static string Language(string? tag) =>
            tag != null && tag.Trim().ToLowerInvariant().StartsWith("ar", StringComparison.Ordinal) ? "ar" : "en";

        public static string Clock(DateTime t) => t.ToString("HH:mm", CultureInfo.InvariantCulture);

        public static Cover For(Why why, DateTime now, string lang)
        {
            var ar = lang == "ar";
            var cover = new Cover { Title = ar ? "أغلقه «الحارس»" : "Closed by Safeguard", Ok = ar ? "حسناً" : "OK", Rtl = ar };
            switch (why)
            {
                case Why.Hours h:
                    if (h.Until == null)
                        return cover with { Reason = ar ? h.Name + " مغلق في كل الساعات." : h.Name + " is closed at all hours." };
                    var until = h.Until.Value;
                    var today = until.Date == now.Date;
                    var day = (ar ? DaysAr : DaysEn)[(int)until.DayOfWeek];
                    return cover with
                    {
                        Reason = ar ? h.Name + " مغلق حتى " + Clock(until) + "." : h.Name + " is closed until " + Clock(until) + ".",
                        Opens = today
                            ? (ar ? "يُفتح " + h.Name + " مجدداً الساعة" : h.Name + " opens again at")
                            : (ar ? "يُفتح " + h.Name + " مجدداً يوم " + day + " الساعة" : h.Name + " opens again on " + day + " at"),
                        When = Clock(until),
                    };
                case Why.Spent s:
                    return cover with
                    {
                        Reason = ar ? "انتهت دقائق اليوم الـ" + s.Minutes + "." : "Today's " + s.Minutes + " minutes are used up.",
                        Opens = ar ? "يُفتح " + s.Name + " مجدداً" : s.Name + " opens again",
                        When = ar ? "غداً" : "Tomorrow",
                    };
                case Why.Never n:
                    return cover with { Reason = ar ? n.Name + " في قائمة التطبيقات المحظورة." : n.Name + " is on your list of blocked apps." };
                case Why.Site s:
                    return cover with { Reason = ar ? s.Name + " في قائمة المواقع المحظورة." : s.Name + " is on your list of blocked websites." };
                case Why.Keyword k:
                    return cover with { Reason = ar ? "ظهرت في تلك الصفحة الكلمة «" + k.Word + "» التي حظرتها." : "That page showed “" + k.Word + "”, a word you blocked." };
                case Why.Feed f:
                    return cover with
                    {
                        Reason = f.Limit == 0
                            ? (ar ? "تمرير الفيديوهات القصيرة مغلق. الفيديو الذي تفتحه من رابط يُعرض." : "Scrolling through short videos is closed. A video you open from a link still plays.")
                            : (ar ? "انتهت مرات تمرير الفيديوهات القصيرة لهذا اليوم وعددها " + f.Limit + ". الفيديو الذي تفتحه من رابط يُعرض."
                                  : "Today's " + f.Limit + " scrolls through short videos are used up. A video you open from a link still plays."),
                        Opens = f.Limit == 0 ? null : (ar ? "يُفتح تمرير الفيديوهات القصيرة مجدداً" : "Scrolling short videos opens again"),
                        When = f.Limit == 0 ? null : (ar ? "غداً" : "Tomorrow"),
                    };
                case Why.Unwatched u:
                    return cover with
                    {
                        Reason = ar
                            ? "«الحارس» مقفل ولا شيء يراقب الآن، لذا يبقى " + u.Name + " مغلقاً إلى أن تعود المراقبة."
                            : "Safeguard is locked and nothing is watching right now, so " + u.Name + " stays closed until it is.",
                    };
                default: return cover;
            }
        }
    }
}
