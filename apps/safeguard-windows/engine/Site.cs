using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Net;
using System.Reflection;
using System.Text;
using System.Threading;
using Safeguard.Core;

namespace Safeguard.Guard
{
    /// <summary>
    /// The settings pages and what they talk to, served to this PC alone: it listens on
    /// 127.0.0.1 only, and answers only a caller that knows the key, which a web page from
    /// elsewhere doesn't.
    /// </summary>
    public sealed class Site : IDisposable
    {
        private readonly Engine engine;
        private readonly string key;
        private readonly int port;
        private readonly HttpListener listener = new HttpListener();
        private volatile bool closed;

        /// <summary>How safe search stands on this PC, for the page about it.</summary>
        public Func<Dictionary<string, object?>>? Safe;
        /// <summary>Asked for by a newer copy that has taken this one's place on disk.</summary>
        public Action? Restart;
        /// <summary>Anything worth writing down.</summary>
        public Action<string>? Log;

        public Site(Engine engine, int port, string key)
        {
            this.engine = engine;
            this.port = port;
            this.key = key;
            listener.Prefixes.Add("http://127.0.0.1:" + port + "/");
        }

        public int Port => port;

        public void Start()
        {
            listener.Start();
            new Thread(Loop) { IsBackground = true, Name = "pages" }.Start();
        }

        private void Loop()
        {
            while (!closed)
            {
                HttpListenerContext context;
                try { context = listener.GetContext(); }
                catch (Exception) { if (closed) return; Thread.Sleep(200); continue; }
                ThreadPool.QueueUserWorkItem(_ => Serve(context));
            }
        }

        private void Serve(HttpListenerContext context)
        {
            try
            {
                var request = context.Request;
                var response = context.Response;
                response.Headers["Cache-Control"] = "no-store";
                response.Headers["X-Content-Type-Options"] = "nosniff";
                response.Headers["Referrer-Policy"] = "no-referrer";
                response.Headers["Content-Security-Policy"] = "default-src 'self'; img-src 'self' data:; frame-ancestors 'none'; base-uri 'none'; form-action 'none'";

                // Only this PC, asking for this PC by its own name: a page elsewhere that has been pointed here is turned away.
                var hostName = request.Headers["Host"] ?? "";
                if (hostName != "127.0.0.1:" + port && hostName != "localhost:" + port) { Send(response, 403, "text/plain", "No"); return; }
                var path = request.Url!.AbsolutePath;
                if (path.StartsWith("/api/", StringComparison.Ordinal))
                {
                    var origin = request.Headers["Origin"];
                    if (origin != null && origin != "http://127.0.0.1:" + port && origin != "http://localhost:" + port) { Send(response, 403, "text/plain", "No"); return; }
                    if (!Same(request.Headers["X-Safeguard-Key"] ?? "", key)) { Send(response, 401, "text/plain", "No key"); return; }
                    var body = request.HttpMethod == "POST" ? Body(request) : new Dictionary<string, object?>();
                    if (body == null) { Send(response, 400, "text/plain", "Not JSON"); return; }
                    var answer = Api(request.HttpMethod, path.Substring(5), body);
                    if (answer == null) { Send(response, 404, "text/plain", "Nothing here"); return; }
                    Send(response, 200, "application/json; charset=utf-8", Json.Write(answer));
                    return;
                }
                if (request.HttpMethod != "GET") { Send(response, 405, "text/plain", "No"); return; }
                var name = path == "/" ? "index.html" : path.Substring(1);
                var file = Asset(name);
                if (file == null) { Send(response, 404, "text/plain", "Nothing here"); return; }
                Send(response, 200, Kind(name), file);
            }
            catch (Exception e)
            {
                Log?.Invoke("pages: " + e.Message);
                try { context.Response.Abort(); } catch (Exception) { }
            }
        }

        // Compared without stopping at the first difference, so the time it takes says nothing about the key.
        private static bool Same(string a, string b)
        {
            if (a.Length != b.Length) return false;
            var diff = 0;
            for (var i = 0; i < a.Length; i++) diff |= a[i] ^ b[i];
            return diff == 0;
        }

        private static Dictionary<string, object?>? Body(HttpListenerRequest request)
        {
            if (request.ContentLength64 > 256 * 1024) return null;
            using (var reader = new StreamReader(request.InputStream, Encoding.UTF8))
            {
                var buffer = new char[256 * 1024 + 1];
                var n = reader.ReadBlock(buffer, 0, buffer.Length);
                if (n > 256 * 1024) return null;
                var text = new string(buffer, 0, n);
                if (text.Trim().Length == 0) return new Dictionary<string, object?>();
                try { return Json.Parse(text) as Dictionary<string, object?>; }
                catch (FormatException) { return null; }
            }
        }

        private object? Api(string method, string what, Dictionary<string, object?> body)
        {
            if (method == "GET")
            {
                switch (what)
                {
                    case "state":
                        var state = engine.State();
                        state["safeState"] = Safe?.Invoke();
                        return state;
                    case "programs":
                        engine.WantPrograms();
                        return Json.Obj(("programs", engine.Programs()));
                    default: return null;
                }
            }
            if (method != "POST") return null;
            switch (what)
            {
                case "ask":
                    var change = Codec.ReadChange(body.Get("change"));
                    return (change == null ? new Outcome("invalid") : engine.Ask(change)).ToJson();
                case "cancel": return engine.Cancel(body.Str("token")).ToJson();
                case "removal/begin":
                    var list = Codec.ReadListed(body.Str("list"));
                    return (list == null ? new Outcome("invalid") : engine.BeginRemoval(list.Value, body.Str("value"))).ToJson();
                case "removal/confirm": return engine.ConfirmRemoval(body.Str("ticket"), body.Str("typed")).ToJson();
                case "forever":
                    var which = Codec.ReadListed(body.Str("list"));
                    return (which == null ? new Outcome("invalid") : engine.Forever(which.Value, body.Str("value"), body.Str("typed"))).ToJson();
                case "show": return engine.AskToShow().ToJson();
                case "hide": engine.Hide(); return new Outcome("done").ToJson();
                case "lang": engine.SetLanguage(body.Str("lang")); return new Outcome("done").ToJson();
                case "report": return Report(body);
                case "restart":
                    var restart = Restart;
                    if (restart == null) return new Outcome("nothing").ToJson();
                    // Answered first, then done, so the caller hears that it was taken up.
                    new Thread(() => { Thread.Sleep(300); restart(); }) { IsBackground = true }.Start();
                    return new Outcome("done").ToJson();
                default: return null;
            }
        }

        private object Report(Dictionary<string, object?> body)
        {
            var front = new Front
            {
                App = Judge.Program(body.Str("app")),
                Label = body.Str("label"),
                Browser = body.Bool("browser"),
                Address = body.Get("address") as string,
                Title = body.Str("title"),
            };
            // Its own pages are never closed, whatever a list or a limit is called.
            if (front.Browser && Own(front.Address)) front = new Front { App = front.App, Label = front.Label };
            List<Running>? running = null;
            if (body.Get("programs") is List<object?> list)
                running = list.Select(p => p.Map()).Select(p => new Running(p.Int("pid"), Judge.Program(p.Str("app")), p.Str("label")) { Spared = p.Bool("spared") }).ToList();
            var reply = engine.Report(front, body.Long("window"), body.Get("culture") as string, running);
            return Json.Obj(
                ("act", reply.Act), ("cover", reply.Cover?.ToJson()), ("lock", reply.Lock), ("programs", reply.Programs), ("version", reply.Version));
        }

        private bool Own(string? address)
        {
            if (address == null) return false;
            var a = address.Trim();
            foreach (var scheme in new[] { "http://", "https://" })
                if (a.StartsWith(scheme, StringComparison.OrdinalIgnoreCase)) { a = a.Substring(scheme.Length); break; }
            foreach (var host in new[] { "127.0.0.1:" + port, "localhost:" + port })
                if (a == host || a.StartsWith(host + "/", StringComparison.Ordinal) || a.StartsWith(host + "#", StringComparison.Ordinal) || a.StartsWith(host + "?", StringComparison.Ordinal)) return true;
            return false;
        }

        private static string Kind(string name) =>
            name.EndsWith(".html", StringComparison.Ordinal) ? "text/html; charset=utf-8" :
            name.EndsWith(".css", StringComparison.Ordinal) ? "text/css; charset=utf-8" :
            name.EndsWith(".js", StringComparison.Ordinal) ? "text/javascript; charset=utf-8" :
            name.EndsWith(".svg", StringComparison.Ordinal) ? "image/svg+xml" : "application/octet-stream";

        /// <summary>A file of the pages, which travel inside the program.</summary>
        public static byte[]? Asset(string name)
        {
            if (name.Contains("..") || name.Contains("\\")) return null;
            using (var stream = typeof(Site).GetTypeInfo().Assembly.GetManifestResourceStream("web/" + name))
            {
                if (stream == null) return null;
                var ms = new MemoryStream();
                stream.CopyTo(ms);
                return ms.ToArray();
            }
        }

        private static void Send(HttpListenerResponse response, int status, string kind, string text) =>
            Send(response, status, kind, Encoding.UTF8.GetBytes(text));

        private static void Send(HttpListenerResponse response, int status, string kind, byte[] bytes)
        {
            response.StatusCode = status;
            response.ContentType = kind;
            response.ContentLength64 = bytes.Length;
            response.OutputStream.Write(bytes, 0, bytes.Length);
            response.OutputStream.Close();
        }

        public void Dispose()
        {
            closed = true;
            try { listener.Close(); } catch (Exception) { }
        }
    }
}
