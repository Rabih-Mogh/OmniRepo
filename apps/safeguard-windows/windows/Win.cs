using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;

namespace Safeguard.Windows
{
    /// <summary>The parts of Windows that have no managed name.</summary>
    internal static class Win
    {
        // ---- Windows on screen ----

        [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
        [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr window, out uint process);
        [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern int GetWindowText(IntPtr window, StringBuilder text, int max);
        [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr window);
        [DllImport("user32.dll")] public static extern bool IsWindow(IntPtr window);
        [DllImport("user32.dll")] public static extern bool IsIconic(IntPtr window);
        [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr window, int command);
        [DllImport("user32.dll")] public static extern IntPtr GetWindow(IntPtr window, uint which);
        [DllImport("user32.dll")] private static extern int GetWindowLong(IntPtr window, int index);
        [DllImport("user32.dll")] private static extern bool EnumWindows(EnumWindowsProc each, IntPtr state);
        [DllImport("user32.dll")] private static extern bool EnumChildWindows(IntPtr window, EnumWindowsProc each, IntPtr state);
        private delegate bool EnumWindowsProc(IntPtr window, IntPtr state);
        [DllImport("user32.dll")] public static extern bool LockWorkStation();
        [DllImport("user32.dll", SetLastError = true)] private static extern uint SendInput(uint count, INPUT[] inputs, int size);
        [DllImport("user32.dll")] private static extern short GetAsyncKeyState(int key);

        public const int Minimize = 6;

        public static string Title(IntPtr window)
        {
            var text = new StringBuilder(512);
            GetWindowText(window, text, text.Capacity);
            return text.ToString();
        }

        /// <summary>The windows a person would call open: on screen, with a title, not a tool window and not owned by another.</summary>
        public static List<IntPtr> OpenWindows()
        {
            var found = new List<IntPtr>();
            EnumWindows((window, _) =>
            {
                if (IsWindowVisible(window) && GetWindow(window, 4) == IntPtr.Zero && (GetWindowLong(window, -20) & 0x80) == 0 && Title(window).Length > 0)
                    found.Add(window);
                return true;
            }, IntPtr.Zero);
            return found;
        }

        /// <summary>
        /// The program shown inside <paramref name="frame"/>, a window that belongs to
        /// <paramref name="host"/>; 0 when there is none. An app from the Store is shown this
        /// way, inside a frame that is part of Windows.
        /// </summary>
        public static uint Inside(IntPtr frame, uint host)
        {
            uint found = 0;
            EnumChildWindows(frame, (child, _) =>
            {
                GetWindowThreadProcessId(child, out var process);
                if (process == 0 || process == host) return true;
                found = process;
                return false;
            }, IntPtr.Zero);
            return found;
        }

        /// <summary>The program a window belongs to and where its file is, looking inside the frame of an app from the Store.</summary>
        public static (uint Process, string? Path) Owner(IntPtr window)
        {
            GetWindowThreadProcessId(window, out var process);
            var path = PathOf(process);
            if (NameOf(path) == "applicationframehost")
            {
                var inside = Inside(window, process);
                if (inside != 0) return (inside, PathOf(inside));
            }
            return (process, path);
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct INPUT { public uint Type; public InputUnion U; }
        [StructLayout(LayoutKind.Explicit)]
        private struct InputUnion
        {
            [FieldOffset(0)] public MOUSEINPUT Mouse;
            [FieldOffset(0)] public KEYBDINPUT Key;
        }
        [StructLayout(LayoutKind.Sequential)]
        private struct MOUSEINPUT { public int X, Y; public uint Data, Flags, Time; public IntPtr Extra; }
        [StructLayout(LayoutKind.Sequential)]
        private struct KEYBDINPUT { public ushort Vk, Scan; public uint Flags, Time; public IntPtr Extra; }

        private static INPUT Key(ushort vk, bool up) =>
            new INPUT { Type = 1, U = new InputUnion { Key = new KEYBDINPUT { Vk = vk, Flags = up ? 2u : 0u } } };

        /// <summary>Presses Ctrl+W, which closes the tab in front in every browser. Not while Shift or Alt is held, when it would mean something else.</summary>
        public static bool CloseTab()
        {
            const ushort Control = 0x11, W = 0x57;
            if ((GetAsyncKeyState(0x10) & 0x8000) != 0 || (GetAsyncKeyState(0x12) & 0x8000) != 0) return false;
            var keys = new[] { Key(Control, false), Key(W, false), Key(W, true), Key(Control, true) };
            return SendInput((uint)keys.Length, keys, Marshal.SizeOf(typeof(INPUT))) == keys.Length;
        }

        // ---- Programs ----

        [DllImport("kernel32.dll", SetLastError = true)] private static extern IntPtr OpenProcess(uint access, bool inherit, uint process);
        [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
        private static extern bool QueryFullProcessImageName(IntPtr process, uint flags, StringBuilder name, ref uint size);
        [DllImport("kernel32.dll", SetLastError = true)] public static extern bool CloseHandle(IntPtr handle);
        [DllImport("kernel32.dll")] public static extern ulong GetTickCount64();
        [DllImport("kernel32.dll")] public static extern bool ProcessIdToSessionId(uint process, out uint session);
        [DllImport("kernel32.dll")] public static extern bool AttachConsole(int process);
        [DllImport("kernel32.dll", CharSet = CharSet.Unicode)] private static extern bool DeleteFile(string path);

        /// <summary>Takes off a file the note that it came from the internet, which a copy of a downloaded file carries with it.</summary>
        public static void Trust(string path) => DeleteFile(path + ":Zone.Identifier");

        /// <summary>Where a running program's file is; null when Windows won't say.</summary>
        public static string? PathOf(uint process)
        {
            var handle = OpenProcess(0x1000 /* query limited information */, false, process);
            if (handle == IntPtr.Zero) return null;
            try
            {
                var name = new StringBuilder(1024);
                var size = (uint)name.Capacity;
                return QueryFullProcessImageName(handle, 0, name, ref size) ? name.ToString() : null;
            }
            finally { CloseHandle(handle); }
        }

        private static readonly Dictionary<string, string> labels = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);

        /// <summary>What a program calls itself, as its file says: "Google Chrome" for chrome.exe.</summary>
        public static string LabelOf(string? path)
        {
            if (string.IsNullOrEmpty(path)) return "";
            lock (labels)
            {
                if (labels.TryGetValue(path!, out var known)) return known;
                var label = "";
                try { label = (FileVersionInfo.GetVersionInfo(path!).FileDescription ?? "").Trim(); } catch (Exception) { }
                if (labels.Count > 2000) labels.Clear();
                labels[path!] = label;
                return label;
            }
        }

        private static readonly string windowsFolder = Environment.GetFolderPath(Environment.SpecialFolder.Windows).TrimEnd('\\') + "\\";
        private static readonly string own = System.Reflection.Assembly.GetExecutingAssembly().Location;

        /// <summary>Whether a program is part of Windows, or Safeguard itself: such a one is never closed.</summary>
        public static bool PartOfWindows(string? path) =>
            path == null || path.StartsWith(windowsFolder, StringComparison.OrdinalIgnoreCase) || string.Equals(path, own, StringComparison.OrdinalIgnoreCase);

        public static string NameOf(string? path) => path == null ? "" : Path.GetFileNameWithoutExtension(path).ToLowerInvariant();

        // ---- Sessions, for the service ----

        [DllImport("kernel32.dll")] private static extern uint WTSGetActiveConsoleSessionId();
        [DllImport("wtsapi32.dll", SetLastError = true)] private static extern bool WTSQueryUserToken(uint session, out IntPtr token);
        [DllImport("wtsapi32.dll", SetLastError = true)] private static extern bool WTSEnumerateSessions(IntPtr server, int reserved, int version, out IntPtr sessions, out int count);
        [DllImport("wtsapi32.dll")] private static extern void WTSFreeMemory(IntPtr memory);
        [DllImport("userenv.dll", SetLastError = true)] private static extern bool CreateEnvironmentBlock(out IntPtr environment, IntPtr token, bool inherit);
        [DllImport("userenv.dll", SetLastError = true)] private static extern bool DestroyEnvironmentBlock(IntPtr environment);
        [DllImport("advapi32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
        private static extern bool CreateProcessAsUser(IntPtr token, string? application, StringBuilder command, IntPtr processSecurity, IntPtr threadSecurity,
            bool inherit, uint flags, IntPtr environment, string? directory, ref STARTUPINFO startup, out PROCESS_INFORMATION made);

        [StructLayout(LayoutKind.Sequential)]
        private struct WTS_SESSION_INFO { public int Session; public IntPtr Station; public int State; }

        [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
        private struct STARTUPINFO
        {
            public int Size;
            public string? Reserved, Desktop, Title;
            public int X, Y, XSize, YSize, XCountChars, YCountChars, FillAttribute, Flags;
            public short ShowWindow, Reserved2Size;
            public IntPtr Reserved2, StdInput, StdOutput, StdError;
        }

        [StructLayout(LayoutKind.Sequential)]
        private struct PROCESS_INFORMATION { public IntPtr Process, Thread; public int ProcessId, ThreadId; }

        /// <summary>The session someone is signed in to and using, or null: the one at the PC itself, or one reached from another PC.</summary>
        public static uint? ActiveSession()
        {
            if (WTSEnumerateSessions(IntPtr.Zero, 0, 1, out var sessions, out var count))
            {
                try
                {
                    var size = Marshal.SizeOf(typeof(WTS_SESSION_INFO));
                    for (var i = 0; i < count; i++)
                    {
                        var info = (WTS_SESSION_INFO)Marshal.PtrToStructure(new IntPtr(sessions.ToInt64() + (long)i * size), typeof(WTS_SESSION_INFO));
                        if (info.State == 0 /* active */ && info.Session != 0 && HasUser((uint)info.Session)) return (uint)info.Session;
                    }
                }
                finally { WTSFreeMemory(sessions); }
            }
            var console = WTSGetActiveConsoleSessionId();
            return console != 0xFFFFFFFF && console != 0 && HasUser(console) ? console : (uint?)null;
        }

        private static bool HasUser(uint session)
        {
            if (!WTSQueryUserToken(session, out var token)) return false;
            CloseHandle(token);
            return true;
        }

        /// <summary>Starts a program as the person signed in to <paramref name="session"/>, on their desktop. Only the system can.</summary>
        public static int StartAsUser(uint session, string command)
        {
            if (!WTSQueryUserToken(session, out var token)) throw new InvalidOperationException("no user in session " + session + " (" + Marshal.GetLastWin32Error() + ")");
            var environment = IntPtr.Zero;
            try
            {
                CreateEnvironmentBlock(out environment, token, false);
                var startup = new STARTUPINFO { Desktop = "winsta0\\default" };
                startup.Size = Marshal.SizeOf(typeof(STARTUPINFO));
                if (!CreateProcessAsUser(token, null, new StringBuilder(command), IntPtr.Zero, IntPtr.Zero, false,
                    0x400 /* the environment is Unicode */, environment, null, ref startup, out var made))
                    throw new InvalidOperationException("could not start it (" + Marshal.GetLastWin32Error() + ")");
                CloseHandle(made.Process);
                CloseHandle(made.Thread);
                return made.ProcessId;
            }
            finally
            {
                if (environment != IntPtr.Zero) DestroyEnvironmentBlock(environment);
                CloseHandle(token);
            }
        }

        // ---- The service's standing with Windows ----

        [StructLayout(LayoutKind.Sequential)]
        private struct SERVICE_STATUS { public int Type, State, Accepts, ExitCode, SpecificExitCode, CheckPoint, WaitHint; }
        [DllImport("advapi32.dll", SetLastError = true)] private static extern bool SetServiceStatus(IntPtr service, ref SERVICE_STATUS status);

        /// <summary>Tells Windows the service is running, and whether it may be asked to stop.</summary>
        public static bool Running(IntPtr service, bool stoppable)
        {
            var status = new SERVICE_STATUS
            {
                Type = 0x10, // a program of its own
                State = 4,   // running
                Accepts = 0x04 /* shutdown */ | 0x80 /* signing in and out */ | (stoppable ? 0x01 : 0),
            };
            return SetServiceStatus(service, ref status);
        }
    }
}
