using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using Microsoft.Win32;
using Safeguard.Guard;

namespace Safeguard.Windows
{
    /// <summary>
    /// A browser's own "secure DNS" takes its lookups to a name server of the browser's
    /// choosing, past the filter. While the filter is on, Chrome, Edge, Brave and Firefox
    /// are told, the way a workplace tells them, not to; what each was told before is
    /// remembered and put back when the filter goes off.
    /// </summary>
    internal static class Browsers
    {
        private static readonly (string Key, string Name, object Value)[] Wanted =
        {
            (@"SOFTWARE\Policies\Google\Chrome", "DnsOverHttpsMode", "off"),
            (@"SOFTWARE\Policies\Microsoft\Edge", "DnsOverHttpsMode", "off"),
            (@"SOFTWARE\Policies\BraveSoftware\Brave", "DnsOverHttpsMode", "off"),
            (@"SOFTWARE\Policies\Mozilla\Firefox\DNSOverHTTPS", "Enabled", 0),
            (@"SOFTWARE\Policies\Mozilla\Firefox\DNSOverHTTPS", "Locked", 1),
        };

        private static string Before => Path.Combine(Files.Data, "browsers.json");

        // A value as it is remembered: nothing for one that wasn't there, else its kind and what it held.
        private static string Text(object? value) => value == null ? "" : value is int n ? "d:" + n : "s:" + value;

        private static Dictionary<string, string> Remembered()
        {
            var before = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
            try
            {
                foreach (var pair in Json.Parse(File.ReadAllText(Before)).Map())
                    if (pair.Value is string value) before[pair.Key] = value;
            }
            catch (Exception) { }
            return before;
        }

        /// <summary>Brings the browsers to where they should be. Called every few seconds.</summary>
        public static void Apply(bool on, Log log)
        {
            try
            {
                if (!on)
                {
                    if (File.Exists(Before)) Release(log);
                    return;
                }
                var before = Remembered();
                var changed = false;
                foreach (var (path, name, value) in Wanted)
                {
                    using (var key = Registry.LocalMachine.CreateSubKey(path))
                    {
                        if (key == null) continue;
                        var now = key.GetValue(name);
                        if (Text(now) == Text(value)) continue;
                        // Remembered once: what is found on a later look is this program's own setting, changed by someone.
                        if (!before.ContainsKey(path + "|" + name))
                        {
                            before[path + "|" + name] = Text(now);
                            File.WriteAllText(Before, Json.Write(before.ToDictionary(p => p.Key, p => (object?)p.Value)));
                        }
                        key.SetValue(name, value, value is int ? RegistryValueKind.DWord : RegistryValueKind.String);
                        changed = true;
                    }
                }
                if (changed) log.Write("browsers: told to look names up the way the PC does");
            }
            catch (Exception e) { log.Write("browsers: " + e.Message); }
        }

        /// <summary>Puts back what each browser was told before, where this program's setting still stands.</summary>
        public static void Release(Log log)
        {
            var before = Remembered();
            if (before.Count == 0) return;
            foreach (var (path, name, value) in Wanted)
            {
                if (!before.TryGetValue(path + "|" + name, out var was)) continue;
                try
                {
                    using (var key = Registry.LocalMachine.OpenSubKey(path, true))
                    {
                        if (key == null || Text(key.GetValue(name)) != Text(value)) continue;
                        if (was.Length == 0) key.DeleteValue(name, false);
                        else if (was.StartsWith("d:", StringComparison.Ordinal)) key.SetValue(name, int.Parse(was.Substring(2)), RegistryValueKind.DWord);
                        else key.SetValue(name, was.Substring(2), RegistryValueKind.String);
                    }
                }
                catch (Exception e) { log.Write("browsers: " + e.Message); }
            }
            try { File.Delete(Before); } catch (Exception) { }
            log.Write("browsers: left to look names up as they were set to");
        }
    }
}
