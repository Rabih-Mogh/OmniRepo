using System;
using System.Collections.Generic;
using System.Linq;
using System.Reflection;

namespace Safeguard.Tests
{
    /// <summary>Marks a method as a test; the name says what is expected.</summary>
    [AttributeUsage(AttributeTargets.Method)]
    public sealed class TestAttribute : Attribute
    {
        public string Name { get; }
        public TestAttribute(string name) { Name = name; }
    }

    public sealed class Failed : Exception
    {
        public Failed(string message) : base(message) { }
    }

    public static class Check
    {
        public static void Equal<T>(T expected, T actual, string? what = null)
        {
            if (!EqualityComparer<T>.Default.Equals(expected, actual))
                throw new Failed((what == null ? "" : what + ": ") + "expected " + Show(expected) + " but was " + Show(actual));
        }

        public static void Same<T>(IEnumerable<T> expected, IEnumerable<T> actual, string? what = null)
        {
            if (!expected.SequenceEqual(actual))
                throw new Failed((what == null ? "" : what + ": ") + "expected [" + string.Join(", ", expected) + "] but was [" + string.Join(", ", actual) + "]");
        }

        public static void True(bool condition, string? what = null) { if (!condition) throw new Failed(what ?? "expected true"); }
        public static void False(bool condition, string? what = null) { if (condition) throw new Failed(what ?? "expected false"); }
        public static void Null(object? value, string? what = null) { if (value != null) throw new Failed((what ?? "expected null") + " but was " + value); }

        private static string Show<T>(T value) => value == null ? "null" : value.ToString() ?? "";
    }

    public static class Run
    {
        public static int Main(string[] args)
        {
            if (args.Length > 0 && args[0] == "pages") return Pages.Serve(args.Skip(1).ToArray());
            var only = args.Length > 0 ? args[0] : null;
            var tests = typeof(Run).Assembly.GetTypes()
                .SelectMany(t => t.GetMethods(BindingFlags.Public | BindingFlags.Instance | BindingFlags.Static))
                .Select(m => (Method: m, Test: m.GetCustomAttribute<TestAttribute>()))
                .Where(t => t.Test != null && (only == null || (t.Method.DeclaringType!.Name + " " + t.Test.Name).Contains(only, StringComparison.OrdinalIgnoreCase)))
                .OrderBy(t => t.Method.DeclaringType!.Name).ToList();
            var failed = 0;
            foreach (var (method, test) in tests)
            {
                var name = method.DeclaringType!.Name + ": " + test!.Name;
                if (Environment.GetEnvironmentVariable("SAFEGUARD_VERBOSE") == "1") Console.WriteLine("        " + name);
                try
                {
                    var target = method.IsStatic ? null : Activator.CreateInstance(method.DeclaringType!);
                    method.Invoke(target, null);
                    (target as IDisposable)?.Dispose();
                }
                catch (TargetInvocationException e)
                {
                    failed++;
                    var inner = e.InnerException!;
                    Console.WriteLine("FAILED  " + name + "\n        " + (inner is Failed ? inner.Message : inner.ToString()));
                }
            }
            Console.WriteLine(tests.Count + " tests, " + failed + " failed");
            return failed == 0 && tests.Count > 0 ? 0 : 1;
        }
    }
}
