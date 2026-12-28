using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.Http;
using System.Net.Sockets;
using System.Text;
using System.Threading;
using Safeguard.Core;

namespace Safeguard.Guard
{
    /// <summary>A lookup as a program sent it: the name asked about and what is asked of it.</summary>
    public sealed class Question
    {
        public int Id;
        public string Name = "";
        public int Type;
        public int Class;
        /// <summary>Where the question ends in the message.</summary>
        public int End;
        /// <summary>The largest answer the asker takes in one piece.</summary>
        public int Room = 512;

        public const int A = 1, Aaaa = 28, Opt = 41;

        /// <summary>The question in <paramref name="message"/>; null when it isn't one that can be read.</summary>
        public static Question? Read(byte[] message)
        {
            if (message.Length < 17) return null;
            var q = new Question { Id = (message[0] << 8) | message[1] };
            if ((message[2] & 0x80) != 0) return null;
            if (((message[4] << 8) | message[5]) != 1) return null;
            var at = 12;
            var name = new StringBuilder();
            while (true)
            {
                if (at >= message.Length) return null;
                int length = message[at++];
                if (length == 0) break;
                if (length > 63 || at + length > message.Length) return null;
                if (name.Length > 0) name.Append('.');
                for (var i = 0; i < length; i++) name.Append((char)message[at + i]);
                at += length;
            }
            if (at + 4 > message.Length) return null;
            q.Name = name.ToString().ToLowerInvariant();
            q.Type = (message[at] << 8) | message[at + 1];
            q.Class = (message[at + 2] << 8) | message[at + 3];
            q.End = at + 4;
            // A note at the end says how large an answer the asker takes.
            var extra = (message[10] << 8) | message[11];
            var others = ((message[6] << 8) | message[7]) + ((message[8] << 8) | message[9]);
            if (extra == 1 && others == 0 && q.End + 11 <= message.Length && message[q.End] == 0 &&
                ((message[q.End + 1] << 8) | message[q.End + 2]) == Opt)
            {
                q.Room = Math.Max(512, (message[q.End + 3] << 8) | message[q.End + 4]);
            }
            return q;
        }
    }

    /// <summary>
    /// Answers the PC's lookups. A blocked website, and everything under it, is answered
    /// with nowhere. Everything else is carried to the filter over an encrypted connection
    /// and its answer handed back, so a network can neither read the question nor answer it
    /// in the filter's place.
    /// </summary>
    public sealed class Resolver : IDisposable
    {
        private readonly Func<string, bool> blocked;
        private readonly Func<byte[], byte[]?> upstream;
        private readonly Stopwatch clock = Stopwatch.StartNew();
        private readonly Dictionary<string, (byte[] Answer, long Until)> cache = new Dictionary<string, (byte[], long)>();
        private readonly List<IDisposable> listening = new List<IDisposable>();
        private volatile bool closed;
        public const string Canary = "use-application-dns.net";
        private long lastGood = -1;
        private long lastBad = -1;

        public Resolver(Func<string, bool> blocked, Func<byte[], byte[]?> upstream)
        {
            this.blocked = blocked;
            this.upstream = upstream;
        }

        /// <summary>Whether the filter answered the last time it was asked.</summary>
        public bool Healthy => lastGood >= 0 && lastGood >= lastBad;
        public bool Asked => lastGood >= 0 || lastBad >= 0;

        /// <summary>The answer to <paramref name="query"/>; null when it isn't a question at all.</summary>
        public byte[]? Answer(byte[] query)
        {
            var q = Question.Read(query);
            if (q == null) return null;
            if (q.Class == 1 && q.Name == SafeSearch.DohHost)
            {
                // The filter's own name is answered from memory, or it could never be reached to be asked.
                return Reply(query, q, 0, q.Type == Question.A ? SafeSearch.DohAddresses.Select(a => IPAddress.Parse(a).GetAddressBytes()).ToList() : null, 300);
            }
            // Firefox asks for this name before it takes its lookups to a name server of its own
            // choosing, past this one, and doesn't when the answer is that there is no such name.
            if (q.Name == Canary) return Reply(query, q, 3, null, 0);
            if (blocked(q.Name))
            {
                var nowhere = q.Type == Question.A ? new List<byte[]> { new byte[4] } : q.Type == Question.Aaaa ? new List<byte[]> { new byte[16] } : null;
                return Reply(query, q, 0, nowhere, 30);
            }
            var key = q.Name + "|" + q.Type + "|" + q.Class;
            lock (cache)
            {
                if (cache.TryGetValue(key, out var hit) && hit.Until > clock.ElapsedMilliseconds) return WithId(hit.Answer, q.Id);
            }
            // Asked with no id of its own, as such questions are when sent over HTTPS.
            var asked = (byte[])query.Clone();
            asked[0] = 0;
            asked[1] = 0;
            var answer = upstream(asked);
            if (answer == null || answer.Length < 12)
            {
                lastBad = clock.ElapsedMilliseconds;
                return Reply(query, q, 2, null, 0);
            }
            lastGood = clock.ElapsedMilliseconds;
            var life = Math.Min(Math.Max(Life(answer), 5), 300);
            lock (cache)
            {
                if (cache.Count > 4000) cache.Clear();
                cache[key] = (answer, clock.ElapsedMilliseconds + life * 1000L);
            }
            return WithId(answer, q.Id);
        }

        /// <summary>Forgets what was answered before, for when the list of blocked websites changes.</summary>
        public void Forget() { lock (cache) cache.Clear(); }

        private static byte[] WithId(byte[] answer, int id)
        {
            var copy = (byte[])answer.Clone();
            copy[0] = (byte)(id >> 8);
            copy[1] = (byte)id;
            return copy;
        }

        // An answer made here: the question back, with these addresses or with none.
        private static byte[] Reply(byte[] query, Question q, int code, List<byte[]>? addresses, int life)
        {
            var count = addresses?.Count ?? 0;
            var ms = new MemoryStream();
            ms.WriteByte(query[0]);
            ms.WriteByte(query[1]);
            ms.WriteByte((byte)(0x80 | (query[2] & 0x01)));   // an answer; asked to look further, as the question was
            ms.WriteByte((byte)(0x80 | code));                // looking further is on offer
            ms.Write(new byte[] { 0, 1, (byte)(count >> 8), (byte)count, 0, 0, 0, 0 }, 0, 8);
            ms.Write(query, 12, q.End - 12);
            for (var i = 0; i < count; i++)
            {
                var address = addresses![i];
                ms.Write(new byte[] { 0xC0, 0x0C, (byte)(q.Type >> 8), (byte)q.Type, 0, 1 }, 0, 6);
                ms.Write(new byte[] { (byte)(life >> 24), (byte)(life >> 16), (byte)(life >> 8), (byte)life }, 0, 4);
                ms.Write(new byte[] { (byte)(address.Length >> 8), (byte)address.Length }, 0, 2);
                ms.Write(address, 0, address.Length);
            }
            return ms.ToArray();
        }

        // How long an answer may be remembered: the shortest life among what it holds, in seconds.
        private static int Life(byte[] m)
        {
            try
            {
                var questions = (m[4] << 8) | m[5];
                var answers = (m[6] << 8) | m[7];
                var at = 12;
                for (var i = 0; i < questions; i++) at = SkipName(m, at) + 4;
                if (answers == 0) return 30;
                var least = int.MaxValue;
                for (var i = 0; i < answers; i++)
                {
                    at = SkipName(m, at);
                    var life = (m[at + 4] << 24) | (m[at + 5] << 16) | (m[at + 6] << 8) | m[at + 7];
                    var length = (m[at + 8] << 8) | m[at + 9];
                    at += 10 + length;
                    if (life >= 0 && life < least) least = life;
                }
                return least == int.MaxValue ? 30 : least;
            }
            catch (IndexOutOfRangeException) { return 5; }
        }

        private static int SkipName(byte[] m, int at)
        {
            while (true)
            {
                int length = m[at];
                if (length == 0) return at + 1;
                if ((length & 0xC0) == 0xC0) return at + 2;
                at += length + 1;
            }
        }

        // An answer too large for the asker is cut to its question, marked as cut, so that it is asked for again whole.
        private static byte[] Fit(byte[] answer, byte[] query, Question q)
        {
            if (answer.Length <= q.Room) return answer;
            var cut = new byte[q.End];
            Array.Copy(query, cut, q.End);
            cut[0] = answer[0];
            cut[1] = answer[1];
            cut[2] = (byte)(0x82 | (query[2] & 0x01));
            cut[3] = 0x80;
            cut[6] = cut[7] = cut[8] = cut[9] = cut[10] = cut[11] = 0;
            return cut;
        }

        /// <summary>Starts answering at <paramref name="where"/>, both ways a lookup can arrive. Throws when the place is taken.</summary>
        public void Listen(IPEndPoint where)
        {
            var udp = new UdpClient(where.AddressFamily);
            // Windows would otherwise end the listening when one asker has gone away without waiting.
            if (Environment.OSVersion.Platform == PlatformID.Win32NT)
                try { udp.Client.IOControl(unchecked((int)0x9800000C), new byte[] { 0 }, null); } catch (SocketException) { }
            udp.Client.Bind(where);
            // The wait for a lookup ends every second, so that closing never has to wait on it.
            udp.Client.ReceiveTimeout = 1000;
            var tcp = new TcpListener(where);
            try { tcp.Start(); }
            catch { udp.Close(); throw; }
            listening.Add(udp);
            listening.Add(new Stopper(tcp.Stop));
            new Thread(() => Datagrams(udp)) { IsBackground = true, Name = "lookups" }.Start();
            new Thread(() => Streams(tcp)) { IsBackground = true, Name = "lookups (tcp)" }.Start();
        }

        private void Datagrams(UdpClient udp)
        {
            while (!closed)
            {
                try
                {
                    var from = new IPEndPoint(IPAddress.Any, 0);
                    var query = udp.Receive(ref from);
                    ThreadPool.QueueUserWorkItem(_ =>
                    {
                        try
                        {
                            var answer = Answer(query);
                            if (answer == null) return;
                            var q = Question.Read(query)!;
                            answer = Fit(answer, query, q);
                            udp.Send(answer, answer.Length, from);
                        }
                        catch (Exception) { }
                    });
                }
                catch (ObjectDisposedException) { return; }
                catch (SocketException) { if (closed) return; }
            }
        }

        private void Streams(TcpListener tcp)
        {
            while (!closed)
            {
                TcpClient client;
                try
                {
                    if (!tcp.Pending()) { Thread.Sleep(50); continue; }
                    client = tcp.AcceptTcpClient();
                }
                catch (Exception) { if (closed) return; Thread.Sleep(200); continue; }
                ThreadPool.QueueUserWorkItem(_ =>
                {
                    try
                    {
                        using (client)
                        {
                            client.ReceiveTimeout = 5000;
                            client.SendTimeout = 5000;
                            var stream = client.GetStream();
                            while (true)
                            {
                                var head = Exactly(stream, 2);
                                if (head == null) return;
                                var query = Exactly(stream, (head[0] << 8) | head[1]);
                                if (query == null) return;
                                var answer = Answer(query);
                                if (answer == null) return;
                                stream.Write(new[] { (byte)(answer.Length >> 8), (byte)answer.Length }, 0, 2);
                                stream.Write(answer, 0, answer.Length);
                            }
                        }
                    }
                    catch (Exception) { }
                });
            }
        }

        private static byte[]? Exactly(Stream stream, int count)
        {
            var buffer = new byte[count];
            var got = 0;
            while (got < count)
            {
                var n = stream.Read(buffer, got, count - got);
                if (n <= 0) return null;
                got += n;
            }
            return buffer;
        }

        public void Dispose()
        {
            closed = true;
            foreach (var l in listening) try { l.Dispose(); } catch (Exception) { }
            listening.Clear();
        }

        private sealed class Stopper : IDisposable
        {
            private readonly Action stop;
            public Stopper(Action stop) { this.stop = stop; }
            public void Dispose() => stop();
        }
    }

    /// <summary>Carries a lookup to the filter over HTTPS.</summary>
    public sealed class Filter : IDisposable
    {
        private readonly HttpClient http;
        private readonly string address;

        public Filter(string? address = null)
        {
            this.address = address ?? "https://" + SafeSearch.DohHost + SafeSearch.DohPath;
            // Straight to the filter. Looking for a proxy first costs seconds on Windows, and the
            // looking is itself a lookup that would come back here.
            http = new HttpClient(new HttpClientHandler { UseProxy = false }) { Timeout = TimeSpan.FromSeconds(6) };
        }

        /// <summary>The filter's answer to <paramref name="query"/>; null when it couldn't be had.</summary>
        public byte[]? Ask(byte[] query)
        {
            try
            {
                var content = new ByteArrayContent(query);
                content.Headers.ContentType = new System.Net.Http.Headers.MediaTypeHeaderValue("application/dns-message");
                var request = new HttpRequestMessage(HttpMethod.Post, address) { Content = content };
                request.Headers.Accept.ParseAdd("application/dns-message");
                using (var response = http.SendAsync(request).GetAwaiter().GetResult())
                {
                    if (!response.IsSuccessStatusCode) return null;
                    return response.Content.ReadAsByteArrayAsync().GetAwaiter().GetResult();
                }
            }
            catch (Exception) { return null; }
        }

        public void Dispose() => http.Dispose();
    }
}
