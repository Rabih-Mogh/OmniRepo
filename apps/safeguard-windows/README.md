# Safeguard (Windows)

Safeguard for a Windows 10 PC. It does two things: it keeps adult content out of every
browser, and it blocks the websites you list. Both are hard to undo, in the way of
[Safeguard for Android](../safeguard/): taking a website off or switching the filter off
waits a day, and once locked the program can't be stopped or removed.

It leaves out what the phone app does besides: there are no time limits, no blocked
programs or words, and nothing counts short videos.

> **Hardly run on Windows.** This was written and tested on a Mac. The rules, the waits,
> the settings pages and the part that answers the PC's lookups are tested there and pass.
> Of the parts that touch Windows itself, installing, the service starting and the filter
> coming to work have happened once, on a Windows machine in the cloud; blocking a website,
> removing it and the lock have not been seen to work anywhere, and none of it has run on
> a Windows 10 PC. [What has and hasn't been tried](#what-has-and-hasnt-been-tried)
> says exactly which is which. Try it first on a PC where a restart in safe mode is no
> trouble, and don't lock it until it has worked unlocked for a few days.

## What it does

- **Adult content filter**, on from the moment it is installed. Safeguard answers this
  PC's lookups itself and carries them, over an encrypted connection, to
  [CleanBrowsing's Family Filter](https://cleanbrowsing.org/filters/), which refuses adult
  websites and sends Google, Bing and YouTube to their safe-search addresses. It applies
  to every browser and program. While it is on, Chrome, Edge, Brave and Firefox are told
  not to use a "secure DNS" of their own, which would go past it.
- **Blocked websites**: the websites you list are closed for every browser and program.
  While the filter is on, everything under a website is closed with it (`example.com`
  also closes `m.example.com`). While it is off, a website is closed under the names it
  most often goes by: `example.com`, `www.`, `m.` and `mobile.`.
- **Out of sight like a password**: the blocked websites are counted on the first page
  and not named. To see them, or to take one off, Safeguard locks the PC; signing in
  again the way you always do shows them for five minutes. More can be added without
  that. They are kept on the PC in a form only Windows itself can read.
- **Slow removal**: taking a website off the list means typing a sentence by hand and
  sitting through a 30-second hold, and then the whole waiting period: an hour to a week,
  a day to start with. One click keeps it at any time before. Only a website added in
  the last five minutes comes off at once.
- **Every loosening waits**, locked or not: taking a website off, switching the filter
  off, shortening the waiting period, shortening the working hours, unlocking. Adding a
  website and switching the filter on are immediate. Switching the filter off waits from
  the first minute after installing; removing Safeguard, while it is unlocked, does not.
- **Waits are measured by the time the PC has been running**, not by the clock, so
  setting the clock forward gains nothing.
- **Working hours** (Monday to Friday, 9 to 5 to start with): during them nothing can be
  loosened or even asked to be, and a wait that runs out is held until they end.
- **Blocked for good**: a website can be made permanent. It takes effect after 72 hours,
  in which it can be withdrawn. After that nothing lifts it, and Safeguard stays locked.
- **Locking**: once locked, Safeguard refuses to be stopped, switched off or removed, and
  unlocking is a loosening like any other: it waits.
- English and Arabic, light and dark. No account, no analytics; nothing leaves the PC
  except the lookups sent to the filter.

## Getting it onto a PC

`exe/Safeguard.exe` is the whole thing: one file of about 200 KB. It needs Windows 10 or
11 and nothing else (it runs on the .NET Framework 4.8 that Windows already has).

1. Copy `Safeguard.exe` to the PC and double-click it. It asks whether to install, and
   Windows asks for an administrator. The file isn't signed, so Windows may first show
   "Windows protected your PC": choose *More info*, then *Run anyway*.
2. It copies itself to `C:\Program Files\Safeguard`, starts, switches the filter on, and
   opens its settings in your browser. *Safeguard* in the Start menu opens them again.

To **update**, double-click a newer `Safeguard.exe`; it takes the place of the old one
and keeps the list and every wait. It doesn't update itself.

To **remove** it: *Settings → Apps → Safeguard → Uninstall*. This puts back everything
it changed. It is refused while Safeguard is locked.

### The way out if something goes wrong

While Safeguard is **not locked**, removing it is the way out, and it is immediate.

Safeguard does not run in **safe mode**. If it misbehaves while locked, restart into
safe mode (hold Shift while choosing *Restart*, then *Troubleshoot → Advanced options →
Startup Settings → Restart → 4*) and, in a command prompt opened as administrator:

```bash
sc delete Safeguard
```

then delete `C:\Program Files\Safeguard` and `C:\ProgramData\Safeguard`, and take the
lines between the two `# Safeguard` marks out of `C:\Windows\System32\drivers\etc\hosts`.

If the PC is left **with no internet** (names can't be looked up), an adapter is still
pointed at Safeguard and nothing is answering. Put it back to automatic, for each adapter:

```bash
netsh interface ipv4 set dnsservers name="Wi-Fi" source=dhcp
```

```bash
netsh interface ipv6 set dnsservers name="Wi-Fi" source=dhcp
```

If a browser still says its secure DNS is "managed by your organisation" after Safeguard
is gone, delete the value `DnsOverHttpsMode` under `HKLM\SOFTWARE\Policies\Google\Chrome`,
`…\Microsoft\Edge` and `…\BraveSoftware\Brave`, and the key
`HKLM\SOFTWARE\Policies\Mozilla\Firefox\DNSOverHTTPS`.

## How it works

One program, and one part of it that runs:

- **The service** (`Safeguard.exe service`) runs as the system from when the PC starts.
  It keeps the rules and the waits; serves the settings pages to this PC only; writes the
  blocked websites into the `hosts` file; and answers the PC's lookups through the
  filter. Nothing runs on the desktop and nothing is installed into a browser.
- **The settings** are web pages the service serves at `http://127.0.0.1:47613`, opened
  with a key only this PC has. They hold no rules: they show what the service says and
  ask it for changes, and the service decides what waits. The hold and the typed sentence
  are checked by the service, not by the page.

**The filter** needs explaining. The Android app points the phone at the filter's
private DNS. Windows 10 has no such setting, and plain lookups sent to the filter can be
answered by the network in its place (the network this was written on does exactly
that). So the service answers lookups itself on `127.0.0.1`, carries each to the filter
over HTTPS, and points every network adapter at itself, remembering what each was set to.
It points them only once the filter has answered, and lets them go when the filter has
been out of reach for a minute, so a network that keeps the filter out leaves the PC with
an internet connection and without the filter, instead of with neither. Shutting down
puts the adapters back; starting up points them again.

**The browsers' own secure DNS** would carry a browser's lookups past all this. While
the filter is on, the service sets the policy each of Chrome, Edge, Brave and Firefox
reads for it (`DnsOverHttpsMode` off; for Firefox `DNSOverHTTPS` disabled and locked),
remembers what was there before, and puts that back when the filter goes off or
Safeguard is removed. Firefox reads its policy when it starts. The service also answers
the name Firefox asks about before using a name server of its own
(`use-application-dns.net`) as not there, which is the sign it looks for to leave that off.

**To show the hidden list**, the service starts Windows' own lock screen on the desktop
of whoever is signed in, and takes the next sign-in as the answer. If the PC doesn't
lock by itself, pressing the Windows key and L does the same.

**Locked**, the service tells Windows it can't be stopped, takes from administrators the
right to stop, reconfigure or delete it, sets itself to start with Windows again if that
was changed, refuses the uninstaller, and is started again by Windows two seconds after
being ended by force.

## What gets round it

An honest list. Safeguard is for someone who wants to be held to what they decided; it
is not proof against the administrator of the PC, and on your own PC that is you.

- **An administrator who sets out to.** Safe mode, as above. Taking ownership of the
  service and giving the rights back. Starting from another disk. None of these is one
  click, and that is all the lock amounts to.
- **A VPN or a proxy.** Either carries a browser's lookups, or the whole page, somewhere
  the filter and the hosts file don't reach.
- **A browser's own secure DNS**, in a browser other than Chrome, Edge, Brave and
  Firefox, or in a Firefox that was open before the filter came on and hasn't been
  restarted.
- **A network that blocks the filter.** After a minute the PC's lookups go the usual
  way, unfiltered, until the filter answers again. Blocked websites are then closed only
  under the four names the hosts file holds.
- **A website by its number.** Typing a website's address as numbers, where the website
  answers to that, needs no lookup.
- **What the filter doesn't know.** It is a list kept by someone else. It also refuses
  some mixed websites, Reddit among them, and it sees the names of the websites the PC
  looks up. Names that only a workplace VPN's DNS knows won't resolve while it is on.
- **Another answerer of lookups on the PC** (AdGuard Home, dnscrypt-proxy and the like)
  holds the place the filter needs. The filter then says so and does nothing, and leaves
  that program's settings alone.
- **Signing in without a password.** The hidden list is shown after signing in again;
  on an account with no password or PIN that is one click.
- **If every browser is gone**, the settings can't be opened, since they are pages.

## What has and hasn't been tried

**Tried on a Mac, and passing** (`dotnet run --project tests`, 60 tests):

- The rules, ported from the Android app test for test: every wait, the five-minute slip,
  working hours, blocked for good and its 72 hours, the clock set forward or back, a
  restart in the middle of a wait. The rule book is the phone's whole one; a PC is only
  let to ask it for websites, the filter, the lock, the waiting period and working hours,
  and that is tested.
- The engine behind the pages: the typed sentence and the 30-second hold enforced by the
  service, the list hidden until sign-in, what is kept and read back.
- The pages server: answers only with the key, and only to this PC.
- The lookups: real questions over UDP and TCP on this Mac answered, blocked websites
  answered with nowhere, and, against the real filter over the internet,
  `www.google.com` and `www.youtube.com` answered with their safe-search addresses and
  an adult website refused.
- The settings pages, looked at in a browser against a made-up PC, in English and
  Arabic, with the hidden list shown.

**Seen once on a Windows machine** (Windows Server 2025 in a GitHub job, version 0.2.0):
installing ended well; the service was running; the program was in Program Files; a new
install had the filter on, nothing blocked and was not locked; the pages were served and
answered nothing without the key; the filter came to work by itself and both of the
machine's adapters were pointed at `127.0.0.1` and `::1`. There the job's own script
broke on a mistake of its own, so nothing after that was tried in that run.

**Not seen to work anywhere**: lookups being answered through the filter on Windows;
the browsers' policies; writing the hosts file; removing it and putting the adapters
back; locking the PC to show the list; everything the lock does; the service starting
with Windows after a restart. And nothing at all on a Windows 10 PC. It compiles for
.NET Framework 4.8 with no warnings.

An earlier, wider version of this program (with time limits and a part that watched the
screen) was read through once by a second pair of eyes for what would go wrong on
Windows. What that found in the parts that are still here is put right: lookups running
out of threads, another program's network settings being undone, the filter being looked
for through a proxy, removal leaving its folder behind. The browsers' policies and the
locking of the PC were written after that reading and have had none.

The Windows job (`.github/workflows/safeguard-windows.yml`) runs the tests and the build
on a Windows machine, where both pass, and then `tests/on-windows.ps1`: it installs the
program, waits for the filter, checks that Google is answered with its safe-search
address and an adult website refused, blocks a website, removes the program and checks
everything is as it was, installs it again, locks it and tries to stop it. What it finds
is left on the run as notes anyone can read. The two mistakes that run showed, one in
the script and one in what `check` asks of itself, are put right and not yet run again.
That machine is Windows Server, not Windows 10, and nobody is signed in on it, so
locking the PC to show the list is not tried there.

On a first run on a PC,

```bash
Safeguard.exe check check.txt
```

writes what it finds (administrator, port 53, the adapters, the filter asked directly and
through this program) and changes nothing.

## Building

Any computer with the [.NET SDK](https://dotnet.microsoft.com/download) 10, Windows or not.
The first build downloads the .NET Framework 4.8 reference assemblies, about 21 MB.

```bash
dotnet run --project tests
```

```bash
dotnet build windows -c Release
```

The program is then `windows/bin/Release/Safeguard.exe`.

To look at the settings pages without Windows, against a made-up PC:

```bash
dotnet run --project tests -- pages full 47613
```

and open `http://127.0.0.1:47613/#k=preview`.

## Layout

```
safeguard-windows/
├── core/      The phone's rule book: lists, waits, what counts as a loosening. No Windows in it.
├── engine/    The rules at work: what a PC may ask, the hidden list, the pages server,
│              the hosts file's lines, the answering of lookups. No Windows in it either.
├── web/       The settings pages (HTML, CSS, JavaScript; English and Arabic), carried inside the program.
├── windows/   The program: the service, the installer, and what they ask of Windows.
├── tests/     Tests for core and engine, the pages preview, and the script the Windows job runs.
└── exe/       The built program.
```

## Not done

- It doesn't update itself.
- It has no icon and isn't signed.
- Browsers other than Chrome, Edge, Brave and Firefox aren't told to leave their own
  secure DNS off.
