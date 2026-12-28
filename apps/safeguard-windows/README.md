# Safeguard (Windows)

Safeguard for a Windows 10 PC: the same idea as [Safeguard for Android](../safeguard/),
built for a computer. It gives the websites and programs you choose a daily allowance and
hours when they stay closed, keeps named programs from running, closes websites and words
you list, makes searches safe, and, once locked, resists being switched off, loosened or
removed.

> **Not yet run on Windows.** This was written and tested on a Mac. The rules, the waits,
> the settings pages and the part that answers the PC's lookups are tested there and pass.
> The parts that touch Windows itself (the service, the watcher, the installer) compile
> without a warning and have never run. [What has and hasn't been tried](#what-has-and-hasnt-been-tried)
> says exactly which is which. Try it first on a PC where a restart in safe mode is no
> trouble, and don't lock it until it has worked unlocked for a few days.

## What it does

- **Time limits**: a limit covers one or more websites and programs (youtube.com in a
  browser and a YouTube program are one limit). Each has a **daily allowance** in minutes,
  after which it is closed until the next day, and **closed hours**: a start, an end and
  the days they apply. A new install starts with limits for YouTube, Facebook and
  Instagram: 30 minutes a day, closed Monday to Friday from 9:00 to 17:00.
- **Blocked programs**: programs that are ended whenever they run. Choose one from the
  programs that are open, or type the name of its file (`steam`) or what it calls itself.
  Programs that are part of Windows are never ended, whatever is on the list.
- **Blocked websites**: closed in Chrome and Edge with everything under them
  (`example.com` also closes `m.example.com`), and for every other program under the
  names they most often go by.
- **Blocked words**: a page whose address or title has the word in it is closed, in
  Chrome and Edge.
- **Out of sight like a password**: the blocked programs, websites and words are counted
  on the first page and not named. To see them, or to take one off, Safeguard locks the
  PC; signing in again the way you always do shows them for five minutes. More can be
  added without that. They are kept on the PC in a form only Windows itself can read.
- **Slow removal**: taking an entry off a list means typing a sentence by hand and
  sitting through a 30-second hold, and then the whole waiting period: an hour to a week,
  a day to start with. One click keeps it at any time before. Only an entry added in the
  last five minutes comes off at once.
- **Every loosening waits**, locked or not: raising an allowance, shortening closed
  hours, removing a limit, switching safe search off, shortening the waiting period.
  Tightening is immediate. A new install has an hour in which its three limits can be set
  as you want them.
- **Waits are measured by the time the PC has been running**, not by the clock, so
  setting the clock forward gains nothing.
- **Working hours** (Monday to Friday, 9 to 5 to start with): during them nothing can be
  loosened or even asked to be, and a wait that runs out is held until they end.
- **Blocked for good**: an entry can be made permanent. It takes effect after 72 hours,
  in which it can be withdrawn. After that nothing lifts it, and Safeguard stays locked.
- **Locking**: once locked, Safeguard refuses to be stopped, switched off or removed, and
  unlocking is a loosening like any other: it waits.
- **Safe search**: Safeguard answers this PC's lookups itself and carries them, over an
  encrypted connection, to [CleanBrowsing's Family Filter](https://cleanbrowsing.org/filters/),
  which sends Google, Bing and YouTube to their safe-search addresses and refuses adult
  websites. It applies to every browser and program.
- **Short videos**: a short video you open from a link plays as usual. Going on from it
  to the next is counted, so many times a day; past the count, going on closes the tab.
  It counts YouTube Shorts, Instagram and Facebook reels and TikTok, in Chrome and Edge.
- English and Arabic, light and dark. No account, no analytics; nothing leaves the PC
  except the lookups sent to the filter when safe search is on.

## Getting it onto a PC

`exe/Safeguard.exe` is the whole thing: one file of about 260 KB. It needs Windows 10 or
11 and nothing else (it runs on the .NET Framework 4.8 that Windows already has).

1. Copy `Safeguard.exe` to the PC and double-click it. It asks whether to install, and
   Windows asks for an administrator. The file isn't signed, so Windows may first show
   "Windows protected your PC": choose *More info*, then *Run anyway*.
2. It copies itself to `C:\Program Files\Safeguard`, starts, and opens its settings in
   your browser. *Safeguard* in the Start menu opens them again.

To **update**, double-click a newer `Safeguard.exe`; it takes the place of the old one
and keeps every rule and wait. It doesn't update itself.

To **remove** it: *Settings → Apps → Safeguard → Uninstall*. This puts back everything
it changed. It is refused while Safeguard is locked.

### The way out if something goes wrong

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

## How it works

One program, started three ways:

- **The service** (`Safeguard.exe service`) runs as the system from when the PC starts.
  It keeps the rules, the waits and the day's use; serves the settings pages to this PC
  only; writes the blocked websites into the `hosts` file; answers lookups when safe
  search is on; ends blocked programs every two seconds; and keeps a watcher running.
- **The watcher** (`Safeguard.exe watch`) runs on the desktop of whoever is signed in.
  Once a second it tells the service which program is in front and, in a browser, which
  page, and does what the service answers: closes the tab (Ctrl+W), puts the window away,
  ends the program, and shows a small screen saying why. It reads the page's address the
  way a screen reader does, so nothing is installed into the browser. It decides nothing
  and keeps nothing.
- **The settings** are web pages the service serves at `http://127.0.0.1:47613`, opened
  with a key only this PC has. They hold no rules: they show what the service says and
  ask it for changes, and the service decides what waits. The hold and the typed sentence
  are checked by the service, not by the page.

**Safe search** needs explaining. The Android app points the phone at the filter's
private DNS. Windows 10 has no such setting, and plain lookups sent to the filter can be
answered by the network in its place (the network this was written on does exactly
that). So the service answers lookups itself on `127.0.0.1`, carries each to the filter
over HTTPS, and points every network adapter at itself, remembering what each was set to.
It points them only once the filter has answered, and lets them go when the filter has
been out of reach for a minute, so a network that keeps the filter out leaves the PC with
an internet connection and without safe search, instead of with neither. Shutting down
puts the adapters back; starting up points them again.

**Locked**, the service tells Windows it can't be stopped, takes from administrators the
right to stop, reconfigure or delete it, sets itself to start with Windows again if that
was changed, refuses the uninstaller, and is started again by Windows two seconds after
being ended by force. If the watcher is ended and stays away for 20 seconds, the programs
that have a limit are ended and the websites that have one are closed until it is back.

## What gets round it

An honest list. Safeguard is for someone who wants to be held to what they decided; it
is not proof against the administrator of the PC, and on your own PC that is you.

- **An administrator who sets out to.** Safe mode, as above. Taking ownership of the
  service and giving the rights back. Starting from another disk. None of these is one
  click, and that is all the lock amounts to.
- **Another browser.** Pages are read in Chrome, Edge, Firefox and browsers built from
  them. In a browser Safeguard doesn't know, time isn't counted and words aren't seen;
  blocked websites are still closed there, through the hosts file and the lookups.
  Block the browsers you don't use.
- **Blocked websites under other names.** Outside Chrome and Edge a blocked website is
  closed as `example.com`, `www.`, `m.` and `mobile.`; with safe search on, as every
  name under it. A browser's own "secure DNS", a VPN or a proxy goes round both.
- **A standard user's programs can pretend to be the watcher.** The key the watcher uses
  is readable by whoever is signed in, so a program could keep reporting an empty desktop
  while the real watcher is ended. It could not loosen a rule or see the lists.
- **Safe search**: a browser's own secure DNS, a VPN, or a network that blocks the
  filter. The filter also refuses some mixed websites, Reddit among them, and sees the
  names of the websites the PC looks up. Names that only a workplace VPN's DNS knows
  won't resolve while safe search is on.
- **Short videos and limits inside programs of their own** (a TikTok or Instagram app
  from the Store) aren't counted by page. Give the program a limit, or block it.
- **Another answerer of lookups on the PC** (AdGuard Home, dnscrypt-proxy and the like)
  holds the place safe search needs. Safe search then says so and does nothing, and
  leaves that program's settings alone.
- **Signing in without a password.** The hidden lists are shown after signing in again;
  on an account with no password or PIN that is one click.
- **If every browser is blocked**, the settings can't be opened, since they are pages.
- **Remote desktop and several people signed in at once**: only the session in use is
  watched.

## What has and hasn't been tried

**Tried on a Mac, and passing** (`dotnet run --project tests`, 72 tests):

- The rules, ported from the Android app test for test: every wait, the five-minute slip,
  the first hour, working hours, blocked for good and its 72 hours, the clock set forward
  or back, a restart in the middle of a wait.
- Limits, closed hours, blocked websites, words and programs judged against what is in
  front; short videos counted; the day's use rolling over at midnight.
- The engine behind the pages: the typed sentence and the 30-second hold enforced by the
  service, the lists hidden until sign-in, what is kept and read back.
- The pages server: answers only with the key, only to this PC, and never closes its own
  pages.
- The lookups: real questions over UDP and TCP on this Mac answered, blocked websites
  answered with nowhere, and, against the real filter over the internet,
  `www.google.com`, `www.youtube.com` and `www.bing.com` answered with their
  safe-search addresses and an adult website refused.
- The settings pages, looked at in a browser against a made-up PC, in English, Arabic
  and dark, with an entry taken off the slow way from start to finish.

**Never run** (everything in `windows/`): installing and removing; the service starting
with Windows; the watcher being started on the desktop; reading the address from Chrome,
Edge or Firefox; closing a tab; the screen that says why; ending programs; writing the
hosts file; pointing the adapters and putting them back; locking the PC to show the
lists; everything the lock does. It compiles for .NET Framework 4.8 with no warnings.

It has been read through once more by a second pair of eyes, looking only for what would
go wrong on Windows, and what that found has been put right in the code: lookups running
out of threads, another program's network settings being undone, a PC waking from sleep
being taken for one with the watcher ended, the filter being looked for through a proxy,
removal leaving its folder behind, apps from the Store all looking like one program.
None of those repairs has been run either. Three things that reading could not settle
are left to a first run:

- whether the screen that says why takes the keyboard, or shows while the keys still go
  to the window behind it;
- whether a window that has stopped answering holds the watcher up for long enough (20
  seconds) that a locked Safeguard takes the watcher for ended and closes what has a
  limit;
- whether a browser's side panel or developer tools is read as the page in front.

Two things on a first run will say most:

```bash
Safeguard.exe check check.txt
```

writes what it finds on the PC (administrator, port 53, the adapters, the filter, whether
it can read other windows) and changes nothing.

```bash
Safeguard.exe look 30 look.txt
```

writes, once a second for 30 seconds, what the watcher sees in front: the program, and
for a browser what the page says its address is, what stands in the address bar, and
which was taken. If websites aren't being recognised, this shows why.

`.github/workflows/safeguard-windows.yml` builds it on a Windows machine, runs the tests
there, installs it, blocks a website, switches safe search on, removes it, installs it
again, locks it and tries to stop it (`tests/on-windows.ps1`). That machine is Windows
Server, not Windows 10, and may have no desktop for the watcher to look at.

## Building

Needs the [.NET SDK](https://dotnet.microsoft.com/download) (10 or later), on any
computer. The first build downloads the .NET Framework 4.8 reference assemblies, about 21 MB.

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
├── core/      The rules: limits, lists, waits, what counts as a loosening. No Windows in it.
├── engine/    The rules at work: the day's use, the hidden lists, the pages server,
│              the hosts file's lines, the answering of lookups. No Windows in it either.
├── web/       The settings pages (HTML, CSS, JavaScript; English and Arabic), carried inside the program.
├── windows/   The program: service, watcher, installer, and what they ask of Windows.
├── tests/     Tests for core and engine, the pages preview, and the script the Windows job runs.
└── exe/       The built program.
```

## Not done

- It doesn't update itself.
- It has no icon and isn't signed.
- Browsers aren't told to leave their own secure DNS off; a policy could do that.
- Programs can't be given a limit by what they call themselves, only by their file's name.
