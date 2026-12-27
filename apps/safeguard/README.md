# Safeguard (Android)

A small Android app for taking your time back from your phone. It gives the apps and
websites you choose a daily allowance and hours when they stay closed, keeps named apps
off the phone, closes websites and words you list in any browser, and, once locked,
resists being switched off, loosened or uninstalled.

## Features

- **Time limits**: a limit covers one or more apps and websites (YouTube the app and
  youtube.com in a browser are one limit). Each limit has:
  - a **daily allowance** in minutes. When it is used up, the app or site is closed until
    the next day.
  - **closed hours**: a start, an end and the days they apply. During them it doesn't open at all.

  A new install starts with limits for YouTube, Facebook and Instagram: 30 minutes a day,
  closed Monday to Friday from 9:00 to 17:00. Change them, or add limits for other apps.
- **Blocked apps**: apps that can't be opened. Choose them from the apps on the phone, or
  type the name of one that isn't on it. A blocked app is closed whenever it is opened.
  Nothing else is closed for showing its name: app stores, chats and web pages stay open.
  If a blocked app is installed, Safeguard asks Android to remove it the moment it lands,
  and Android's own prompt for installing one from a file is closed.
- **The first page says how things stand**: a band that is deep green when Safeguard is
  watching and locked, plain when it is watching and not locked, and red only when it
  isn't watching; in amber on it, how many changes are waiting and how long the soonest
  has left. Under it, today's use of each limit as figures and a bar, then how much is
  on each blocked list.
- **Out of sight like a password**: the blocked apps, websites and words are counted on
  the first page but not named. Their pages show them only after the phone's own lock is
  entered (fingerprint or face where set up, or its PIN, pattern or password), and they
  go out of sight again when the app is left. More can be added without it. While they
  are out of sight a waiting change says "Stop blocking a website" and not which one.
- **Blocked websites**: closed in any browser, with everything under them
  (`example.com` also covers `m.example.com`).
- **Blocked words**: a browser page that shows one of them, in its address or its text, is closed.
- **Taking a block off is slow on purpose**, locked or not. Asking for an app, a website
  or a word to come off its list opens a page, amber like everything that waits, where a
  sentence is typed out by hand over the sentence itself and the answer is held back for
  30 seconds, drawn as a ring that empties, with **Keep it blocked** as the big button. After
  that the entry stays blocked for the whole **waiting period** (an hour to a week; a day
  to start with) and only then comes off; until it does, one tap keeps it. Shortening the
  waiting period waits out the period in force, so it can't be cut down first. Only an
  entry added in the last five minutes comes off at once, so a slip of the finger (a word
  that turns out to close every page, say) doesn't cost a day.
- **Blocked for good**: an app, a website or a word can be kept on its list permanently.
  Asking for it opens a page that says what it means and has the entry typed out. Then
  it warms up for 72 hours, in which nothing changes and it can be withdrawn. After that
  nothing in the app takes the entry off, and Safeguard locks and can no longer be
  unlocked, because switching it off would lift the block.
- **Safe search**: a switch that keeps search results safe on Google, Bing and YouTube,
  in every browser and app. The phone does the work itself once its **Private DNS**
  setting names CleanBrowsing's Family Filter (`family-filter-dns.cleanbrowsing.org`),
  which also blocks adult websites. An app can't make that setting, so Safeguard gives
  the three steps that set it, says on its first page when it isn't set, and, while
  locked, keeps the box that holds the name shut. Switching safe search off waits out
  the waiting period like taking any other block off.
- **Short videos**: a limit on scrolling, not on watching. A short video you open, from a
  link someone sent you say, plays as usual. Going on from it to the next one is counted,
  so many times a day (none, 3, 5, 10, 20 or 30) across YouTube Shorts and Instagram Reels
  in their apps and Shorts, Reels, Facebook reels and TikTok videos in a browser. Past
  the day's count a swipe steps back out of the player and says why.
- **Every loosening waits**, locked or not: raising or removing a limit, taking a block
  off, raising the scroll limit, switching safe search off, shortening the waiting period
  or the working hours. Only a slip is put right at once: for five minutes a limit goes
  back to no looser than it was, and a new install has an hour to set its three limits.
- **Working hours** (Monday to Friday, nine to five to start with): during them nothing
  can be loosened or even asked to be, and a wait that runs out is held until they end.
- **Locking** adds that Safeguard itself can't be got rid of: the settings pages that
  could switch it off, stop it or uninstall it are closed, and unlocking waits out the
  waiting period. Changes that are waiting are listed on the **Waiting** page, reached
  from the first page, with the time left, and can be withdrawn.
- **The screen over what was closed** is deep green in light and dark alike, with the
  app's shield, whose tick draws itself once as the screen appears. When what was closed
  opens again by itself it says when, largest: a time for closed hours, "Tomorrow" when
  the day's minutes are used up.
- **Light**: the release APK is about 1.4 MB. It has no account, no ads and no analytics.
- **English and Arabic**: the app follows the phone's language.
- **Updates itself** from this repo. See [Updates](#updates).

## Setting up

Install `apk/safeguard-release.apk` and open the app. Until Safeguard is watching, the band
at the top of its first page is red and has a **Finish setup** button. Setup is three
numbered steps with how many are done; the first that is still off stands open with a
button that opens the right settings page, and the others open when tapped.

1. **Accessibility**: switch Safeguard on under the phone's Accessibility settings. This is
   what lets it see which app is in front. On Android 13 and later the phone may say the
   setting is restricted for an app installed from a file: open the app's info page, tap
   the three dots at the top, choose **Allow restricted settings**, then try again.
2. **Device admin app**: allow it. Android won't uninstall a device admin app until that
   is switched off again.
3. **Updates**: allow Safeguard to install its own updates, so an update never needs a
   settings page that a locked Safeguard keeps closed.
4. Set the limits and lists the way you want them: a limit opens from the first page,
   **Change limits** adds one, and the three counts under **Blocked** open the lists. Then
   open **Locking**, choose the waiting period, and tap **Lock**.

## How it works, and its limits

- **Seeing what is in front**: an accessibility service is told by Android when the window
  in front changes. For most apps it only learns which app that is. In browsers, Android's
  install prompt and the phone's settings it also reads the text on screen: the address
  bar and page for websites and words, the prompt for the app it is about, and the
  settings page to see whether it is about Safeguard. Nothing it reads is kept, and
  nothing leaves the phone.
- **Closing**: a closed app is covered by a screen that says why, and **OK** goes to the
  home screen. A closed page (a website, an install prompt, a settings page) is stepped
  back out of first, a step at a time until what is in front is allowed, and only then
  is the reason shown, so the app it was in stays usable. A page that three steps don't
  get out of is covered like a whole app. Either way it ends: nothing is closed in a circle.
- **Counting time**: a limit's time runs while one of its apps, or a browser on one of its
  sites, is in front with the screen on. Picture-in-picture and sound playing in the
  background don't count.
- **Any browser**: a browser is any app that offers to open web links, so no list of
  browsers is needed. The address is read from the box that can be typed into, or one
  named like an address bar. A browser that shows its address some other way won't have
  its websites recognised; blocked words on the page still are.
- **Blocked apps go by name**: an app is blocked when its name on the phone contains the
  name on the list, so "TikTok" also covers "TikTok Lite".
- **A blocked app can still be installed from an app store.** Android gives an ordinary
  app no say in what a store installs, so the stores are left alone. When a blocked app
  lands on the phone, Safeguard asks Android to remove it; Android asks you, and the
  answer is yours. Until it is yes the app sits on the phone and is closed whenever it
  is opened. Only an install from a file goes through Android's own prompt, and that
  prompt is closed for a blocked app (recognised in English and Arabic).
- **The waiting period can't be skipped by setting the clock**: it is measured by how long
  the phone has been running, not by the clock. Across a restart it goes by the clock.
- **Unlocked, the wait on taking a block off can be got round by removing Safeguard** or
  clearing its data in the phone's settings, which starts it again with nothing blocked.
  Locking closes those pages; the wait on its own doesn't.
- **Closed hours and the daily allowance do go by the phone's clock.** Setting the time or
  the time zone by hand gets round them. This is not closed off yet.
- **Short videos are told by what each app calls its player.** YouTube and Instagram
  rename those parts in updates, and then scrolling stops being counted until Safeguard
  is updated; neither has been tried on a phone yet. Facebook's and TikTok's own apps
  aren't covered, because there a single video can't be told from the feed: give them a
  time limit or block them. The first swipe after a player opens isn't counted, in case
  it is the player settling, so each opening allows one.
- **Unlocked, Safeguard can still be removed**, which lifts everything at once. The waits
  and the working hours govern its rules; only locking keeps the app itself in place.
- **Safe search is the phone's setting, watched.** Unlocked, Private DNS can be changed
  in the phone's settings and Safeguard only says so. A VPN app goes round the filter.
  The filter is run by a third party, which sees the names of the websites the phone
  looks up, and a network that blocks it leaves the phone without internet.
- **"For good" means within the app.** Erasing the phone, safe mode or a computer with
  adb still gets round it, and so would a later version of the app that dropped the block.
- **Not tamper-proof.** A locked Safeguard closes its own pages in the settings, and that
  works by reading those pages, so a phone whose settings are laid out unusually may leave
  one open. Starting the phone in **safe mode** switches every installed app's
  accessibility service off, Safeguard's included. A computer with developer access to
  the phone can also stop it. Closing those would need the phone set up with Safeguard as
  its device owner, which this version doesn't do.
- **Locked, any settings page that names Safeguard is closed**, including the list of all
  apps while Safeguard's row is on screen. Use the search in the settings to reach other apps.
- **What the hiding doesn't cover**: the screen that comes up over something closed still
  says what it was (the website, or the word a page showed), and the time limits and their
  websites are always in sight. A phone with no screen lock has nothing to ask for, so
  there the blocked entries are shown on a tap.
- **Not tried on a phone yet.** The rules, the waiting, the service's decisions and the
  screens are tested on a computer (see below). How each phone's settings, stores and
  browsers present themselves to the service is only known from running it there.

### If something goes wrong while it is locked

Start the phone in safe mode (hold the power button, then press and hold **Power off**
until it offers safe mode). Safeguard doesn't run there. Under **Settings → Security →
Device admin apps** switch Safeguard off, then uninstall it, and restart the phone.

## Project layout

```
safeguard/
├── core/   Pure Kotlin/JVM: the rules, closed hours, what counts as loosening, waits, reading an address (unit-tested)
└── app/    Android app (Kotlin, Jetpack Compose, Material 3)
    ├── data/    The rules, waiting changes and the day's use, kept in SharedPreferences
    ├── guard/   The accessibility service that watches and closes; the device admin receiver
    ├── ui/      The first page and the page for each kind of rule, the limit editor, the screen shown over what was closed;
    │            the icons, drawn in code so that no icon library ships with the app
    └── update/  The self-updater
```

## Build & install

Requirements: Android Studio (Ladybug or newer) or the Android SDK with platform 35, and JDK 17+.

```bash
cd apps/safeguard
./gradlew :core:test              # the rules, hours, waits and address reading (no Android SDK needed)
./gradlew :app:testDebugUnitTest  # the watching service on made-up windows, storage, the updater's download and background service, and the screens in English and Arabic (pictures in app/build/screens)
./gradlew :app:assembleDebug      # → app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/debug/app-debug.apk
```

Or open `apps/safeguard/` in Android Studio and press Run. Min Android version: 8.0 (API 26).

## Languages

The app shows Arabic when the phone's language is Arabic and English otherwise. There is no
language setting in the app: change the phone's language, or on Android 13 and later set
the app's own language under the phone's **Settings → Apps → Safeguard → Language** (while
Safeguard is unlocked; locked, that page is closed).

All text is in `app/src/main/res/values/strings.xml` (English) and
`values-ar/strings.xml` (Arabic). To add a language, copy the English file into
`values-<language code>/` and translate it.

## Updates

The app updates itself from this repo. Each time it opens it looks for a newer build, and
a pop-up offers it with an **Update** button when there is one. **Later** closes the pop-up
for now. The version and a **Check for updates** button, which brings the pop-up back, are
at the bottom of the first page.

- The download is checked against the published SHA-256 before Android installs it.
- The download carries on when the screen turns off or you leave the app, and shows its
  progress in a notification. Android 13 and later ask once to allow that notification;
  the update downloads either way.
- If Android needs your yes to install and the app isn't on screen by then, a notification
  says the update is downloaded. Open the app and tap **Install**; nothing is fetched again.
- If Android's install prompt is closed without an answer, the app notices when you come
  back to it and offers the downloaded update again with **Install**.
- It looks for a newer build again each time you come back to it, at most every ten
  minutes. A build newer than the one the pop-up was closed on brings the pop-up back.
- A download that stops halfway (no signal, the app closed) carries on from where it
  stopped on the next try. A finished download isn't fetched again if the install is put off.
- The download sits in the app's cache until it is installed and is deleted right after.
  Anything older is deleted each time the app looks for an update.
- The first update asks you to confirm. On Android 12 and later, updates after that
  install without asking again.
- The app closes when the update is installed; open it again afterwards. The rules, the
  lock and the changes that are waiting are kept, and Android switches the watching back
  on by itself.
- A locked Safeguard lets Android's install prompt through while its own update is being installed.
- Publishing a build: see [Updates](../../README.md#updates) in the repo's README.

## Permissions and why

| Permission | Why |
|---|---|
| Accessibility service | See which app is in front, read browser pages, Android's install prompt and settings pages, and step back out of what is closed |
| Device admin app (no policies) | Android won't uninstall the app while this is on |
| `INTERNET` | Only to check for and download the app's own updates |
| `USE_BIOMETRIC` | Asking for the phone's own lock before what is blocked is shown. The check is Android's; the app never sees what is entered |
| `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION` | Installing those updates |
| `REQUEST_DELETE_PACKAGES` | Asking Android to remove a blocked app that has just been installed; Android still asks you |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` | Keep an update downloading when the screen turns off |
| `WAKE_LOCK` | Keep the phone awake while an update downloads |
| `POST_NOTIFICATIONS` | An update's download progress (Android 13+) |
| `ACCESS_NETWORK_STATE` | See whether the phone's Private DNS is set to the filter that safe search rests on |

The app also asks Android which apps have an icon on the home screen (to choose the ones
to limit) and which apps open web links (to know the browsers).
