using System;
using System.Collections.Generic;
using System.Windows.Automation;
using Safeguard.Core;

namespace Safeguard.Windows
{
    /// <summary>
    /// Reads which page a browser window is on, the way a screen reader would: from the page
    /// itself, which says its own address, and failing that from the address bar. Nothing is
    /// installed into the browser.
    /// </summary>
    internal static class Browser
    {
        private static readonly HashSet<string> known = new HashSet<string>
        {
            "chrome", "msedge", "firefox", "brave", "opera", "opera_gx", "vivaldi", "chromium", "iexplore", "waterfox", "librewolf", "arc", "thorium",
        };

        public static bool Is(string app) => known.Contains(app);

        /// <summary>What was read of a window: the address taken, and where each part came from.</summary>
        public sealed class Reading
        {
            public string? Address;
            /// <summary>What the page says its address is.</summary>
            public string? Page;
            /// <summary>What stands in the address bar, which is what was typed while someone is typing.</summary>
            public string? Bar;
            public bool Typing;
            public string? Error;
        }

        private sealed class Seen
        {
            public AutomationElement? Bar;
            public string? Last;
        }

        private static readonly Dictionary<IntPtr, Seen> windows = new Dictionary<IntPtr, Seen>();

        public static Reading Read(IntPtr window, string app)
        {
            var reading = new Reading();
            if (windows.Count > 64) windows.Clear();
            if (!windows.TryGetValue(window, out var seen)) windows[window] = seen = new Seen();
            try
            {
                var root = AutomationElement.FromHandle(window);

                // The page in front is a document, and a document's value is its address.
                var page = root.FindFirst(TreeScope.Descendants, new PropertyCondition(AutomationElement.ControlTypeProperty, ControlType.Document));
                if (page != null) reading.Page = Value(page);

                if (seen.Bar == null) seen.Bar = Bar(root, app);
                if (seen.Bar != null)
                {
                    try
                    {
                        reading.Bar = Value(seen.Bar);
                        reading.Typing = (bool)seen.Bar.GetCurrentPropertyValue(AutomationElement.HasKeyboardFocusProperty);
                    }
                    // Whatever went wrong with it, the bar is looked for afresh the next time.
                    catch (Exception) { seen.Bar = null; }
                }
            }
            catch (Exception e)
            {
                seen.Bar = null;
                reading.Error = e.GetType().Name + ": " + e.Message;
            }

            if (Usable(reading.Page)) reading.Address = reading.Page;
            // The address bar holds the page's address only while nobody is typing in it.
            else if (!string.IsNullOrWhiteSpace(reading.Bar) && !reading.Typing) reading.Address = reading.Bar;
            else reading.Address = seen.Last;
            seen.Last = reading.Address;
            return reading;
        }

        private static bool Usable(string? address) =>
            !string.IsNullOrWhiteSpace(address) && (address!.Contains("://") || address.StartsWith("about:", StringComparison.Ordinal) || Page.HostOf(address) != null);

        private static string? Value(AutomationElement element) =>
            element.TryGetCurrentPattern(ValuePattern.Pattern, out var pattern) ? ((ValuePattern)pattern).Current.Value : null;

        private static AutomationElement? Bar(AutomationElement root, string app)
        {
            AutomationElement? bar = null;
            if (app == "firefox" || app == "waterfox" || app == "librewolf")
                bar = root.FindFirst(TreeScope.Descendants, new PropertyCondition(AutomationElement.AutomationIdProperty, "urlbar-input"));
            // Chrome, Edge and the browsers built from them.
            if (bar == null)
                bar = root.FindFirst(TreeScope.Descendants, new AndCondition(
                    new PropertyCondition(AutomationElement.ControlTypeProperty, ControlType.Edit),
                    new PropertyCondition(AutomationElement.ClassNameProperty, "OmniboxViewViews")));
            // Anything else: the first box that can be typed in, which in a browser's window is the address bar.
            if (bar == null)
                bar = root.FindFirst(TreeScope.Descendants, new PropertyCondition(AutomationElement.ControlTypeProperty, ControlType.Edit));
            return bar;
        }
    }
}
