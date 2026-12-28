using System;
using System.Collections;
using System.Collections.Generic;
using System.Globalization;
using System.Linq;
using System.Text;

namespace Safeguard.Guard
{
    /// <summary>
    /// Reading and writing JSON, small enough to need nothing that isn't already on a
    /// Windows 10 PC. An object is a dictionary, an array a list, a number a double.
    /// </summary>
    public static class Json
    {
        public static Dictionary<string, object?> Obj(params (string Key, object? Value)[] pairs)
        {
            var d = new Dictionary<string, object?>();
            foreach (var (key, value) in pairs) d[key] = value;
            return d;
        }

        public static string Write(object? value)
        {
            var sb = new StringBuilder();
            Write(sb, value);
            return sb.ToString();
        }

        private static void Write(StringBuilder sb, object? value)
        {
            switch (value)
            {
                case null: sb.Append("null"); break;
                case string s: Quote(sb, s); break;
                case bool b: sb.Append(b ? "true" : "false"); break;
                case int i: sb.Append(i.ToString(CultureInfo.InvariantCulture)); break;
                case long l: sb.Append(l.ToString(CultureInfo.InvariantCulture)); break;
                case double d: sb.Append(d.ToString("R", CultureInfo.InvariantCulture)); break;
                case IDictionary<string, object?> map:
                    sb.Append('{');
                    var first = true;
                    foreach (var pair in map)
                    {
                        if (!first) sb.Append(',');
                        first = false;
                        Quote(sb, pair.Key);
                        sb.Append(':');
                        Write(sb, pair.Value);
                    }
                    sb.Append('}');
                    break;
                case IEnumerable list:
                    sb.Append('[');
                    var start = true;
                    foreach (var item in list)
                    {
                        if (!start) sb.Append(',');
                        start = false;
                        Write(sb, item);
                    }
                    sb.Append(']');
                    break;
                default: throw new ArgumentException("Not JSON: " + value.GetType());
            }
        }

        private static void Quote(StringBuilder sb, string s)
        {
            sb.Append('"');
            foreach (var c in s)
            {
                switch (c)
                {
                    case '"': sb.Append("\\\""); break;
                    case '\\': sb.Append("\\\\"); break;
                    case '\n': sb.Append("\\n"); break;
                    case '\r': sb.Append("\\r"); break;
                    case '\t': sb.Append("\\t"); break;
                    default:
                        // Anything a page could read as markup or a line end is written as a code.
                        if (c < 32 || c == '<' || c == '>' || c == '&' || c == '\u2028' || c == '\u2029')
                            sb.Append("\\u").Append(((int)c).ToString("x4", CultureInfo.InvariantCulture));
                        else sb.Append(c);
                        break;
                }
            }
            sb.Append('"');
        }

        /// <summary>The value <paramref name="text"/> holds; throws a FormatException when it isn't JSON.</summary>
        public static object? Parse(string text)
        {
            var at = 0;
            var value = Value(text, ref at, 0);
            Space(text, ref at);
            if (at != text.Length) throw new FormatException("Something follows the JSON");
            return value;
        }

        private static void Space(string s, ref int at)
        {
            while (at < s.Length && (s[at] == ' ' || s[at] == '\n' || s[at] == '\r' || s[at] == '\t')) at++;
        }

        private static object? Value(string s, ref int at, int depth)
        {
            if (depth > 40) throw new FormatException("Too deep");
            Space(s, ref at);
            if (at >= s.Length) throw new FormatException("Ended early");
            var c = s[at];
            if (c == '{')
            {
                at++;
                var map = new Dictionary<string, object?>();
                Space(s, ref at);
                if (at < s.Length && s[at] == '}') { at++; return map; }
                while (true)
                {
                    Space(s, ref at);
                    var key = Text(s, ref at);
                    Space(s, ref at);
                    Expect(s, ref at, ':');
                    map[key] = Value(s, ref at, depth + 1);
                    Space(s, ref at);
                    if (at < s.Length && s[at] == ',') { at++; continue; }
                    Expect(s, ref at, '}');
                    return map;
                }
            }
            if (c == '[')
            {
                at++;
                var list = new List<object?>();
                Space(s, ref at);
                if (at < s.Length && s[at] == ']') { at++; return list; }
                while (true)
                {
                    list.Add(Value(s, ref at, depth + 1));
                    Space(s, ref at);
                    if (at < s.Length && s[at] == ',') { at++; continue; }
                    Expect(s, ref at, ']');
                    return list;
                }
            }
            if (c == '"') return Text(s, ref at);
            if (Word(s, ref at, "true")) return true;
            if (Word(s, ref at, "false")) return false;
            if (Word(s, ref at, "null")) return null;
            var from = at;
            while (at < s.Length && (char.IsDigit(s[at]) || s[at] == '-' || s[at] == '+' || s[at] == '.' || s[at] == 'e' || s[at] == 'E')) at++;
            if (from == at || !double.TryParse(s.Substring(from, at - from), NumberStyles.Float, CultureInfo.InvariantCulture, out var number))
                throw new FormatException("Not JSON at " + from);
            return number;
        }

        private static bool Word(string s, ref int at, string word)
        {
            if (string.CompareOrdinal(s, at, word, 0, word.Length) != 0) return false;
            at += word.Length;
            return true;
        }

        private static void Expect(string s, ref int at, char c)
        {
            if (at >= s.Length || s[at] != c) throw new FormatException("Expected " + c + " at " + at);
            at++;
        }

        private static string Text(string s, ref int at)
        {
            Expect(s, ref at, '"');
            var sb = new StringBuilder();
            while (true)
            {
                if (at >= s.Length) throw new FormatException("Text never ends");
                var c = s[at++];
                if (c == '"') return sb.ToString();
                if (c != '\\') { sb.Append(c); continue; }
                if (at >= s.Length) throw new FormatException("Text never ends");
                var e = s[at++];
                switch (e)
                {
                    case 'n': sb.Append('\n'); break;
                    case 'r': sb.Append('\r'); break;
                    case 't': sb.Append('\t'); break;
                    case 'b': sb.Append('\b'); break;
                    case 'f': sb.Append('\f'); break;
                    case 'u':
                        if (at + 4 > s.Length) throw new FormatException("Short code");
                        sb.Append((char)int.Parse(s.Substring(at, 4), NumberStyles.HexNumber, CultureInfo.InvariantCulture));
                        at += 4;
                        break;
                    default: sb.Append(e); break;
                }
            }
        }
    }

    /// <summary>Taking things out of parsed JSON without tripping over what isn't there.</summary>
    public static class JsonReading
    {
        public static Dictionary<string, object?> Map(this object? value) => value as Dictionary<string, object?> ?? new Dictionary<string, object?>();
        public static List<object?> List(this object? value) => value as List<object?> ?? new List<object?>();
        public static object? Get(this Dictionary<string, object?> map, string key) => map.TryGetValue(key, out var v) ? v : null;
        public static string Str(this Dictionary<string, object?> map, string key, string fallback = "") => map.Get(key) as string ?? fallback;
        public static bool Bool(this Dictionary<string, object?> map, string key, bool fallback = false) => map.Get(key) is bool b ? b : fallback;
        public static long Long(this Dictionary<string, object?> map, string key, long fallback = 0) => Number(map.Get(key)) ?? fallback;
        public static int Int(this Dictionary<string, object?> map, string key, int fallback = 0) => (int)map.Long(key, fallback);
        public static int? IntOrNull(this Dictionary<string, object?> map, string key) => (int?)Number(map.Get(key));

        // A number as it was read from text, or as it was put there by the program.
        private static long? Number(object? value) =>
            value is double d ? (long)d : value is long l ? l : value is int i ? i : (long?)null;
        public static IEnumerable<string> Strings(this Dictionary<string, object?> map, string key) => map.Get(key).List().OfType<string>();
    }
}
