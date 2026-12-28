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
        [DllImport("kernel32.dll", SetLastError = true)] public static extern bool CloseHandle(IntPtr handle);
        [DllImport("kernel32.dll")] public static extern ulong GetTickCount64();
        [DllImport("kernel32.dll")] public static extern bool AttachConsole(int process);
        [DllImport("kernel32.dll", CharSet = CharSet.Unicode)] private static extern bool DeleteFile(string path);

        /// <summary>Takes off a file the note that it came from the internet, which a copy of a downloaded file carries with it.</summary>
        public static void Trust(string path) => DeleteFile(path + ":Zone.Identifier");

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
