# Rakaat (Android)

A small Android app that counts the rakaat of a prayer through the phone's camera and
looks at the positions as it goes, the ruku most of all. Stand the phone to your side,
pray, and afterwards see each ruku drawn as it was measured, with what was off.

Nothing has been tried on a real phone yet. The counting and the measuring are tested on
a jointed figure moved through whole prayers, not on video of a person; see
[What is and isn't tested](#what-is-and-isnt-tested).

## Features

- **Counts rakaat**: the count stands on the screen as large as the screen allows, so it
  can be read at a glance from where you pray, with the position you are in above it.
  A rakaa is counted at its second sujud.
- **Checks the ruku**, from the part of it where the back was lowest:
  - **Back**: how many degrees the line from hips to shoulders is off level. A note
    begins at 20°, and says whether to bow further or not as far.
  - **Knees**: how far they are bent. A note begins at 25°.
  - **Head**: hanging below the line of the back, or lifted above it.
  - **Hands**: on the knees or not.
  - **Pause**: how long the body stayed still. Under a second is noted.
- **And the rest of the rakaa**: standing up straight after ruku before going down, a
  pause in each sujud, and sitting up between the two.
- **A prayer looked back at**: every ruku is drawn from the side on squared paper, the
  way a posture chart is: the body, a dashed line where level is, and the angle between
  the two filled in and numbered when the back is off it. Whatever a note is about is
  drawn in the note's colour. The rakaat of a prayer stand side by side in a row first,
  then one by one with everything that was found.
- **Getting into view**: before counting starts the camera's view is shown with the body
  it reads drawn over it, and one line saying what is in the way: step into view, head
  to feet, come closer, turn your side to the phone, stand straight, leave room in front.
  Once you stand ready for two seconds, counting starts by itself.
- **Earlier prayers** are listed on the first page, the last sixty of them, with how many
  rakaat and how many things to note. A prayer can be deleted.
- **Private**: each picture from the camera is read on the phone and dropped. No photo or
  video is kept and none leaves the phone. What is kept of a ruku is the place of eight
  joints, enough to draw the figure.
- **English and Arabic**: the app follows the phone's language.
- **Updates itself** from this repo. See [Updates](#updates).

## Using it

1. Stand the phone up **to your side**, two or three steps away, low or at waist height,
   so it sees you from the side as you face the qibla. It reads the back and the legs,
   which it can't from the front.
2. Tap **Start counting** and step into view. The whole of you has to be in the picture,
   head to feet, with room in front for sujud. Upright the phone has less room to the
   sides; if it says **Leave room in front**, move it back or turn it on its side.
3. When the line at the bottom fills and the big number appears, pray. Leave the phone
   where it is: everything is measured against where you stood when counting began.
4. Afterwards tap **Finish**. If at least one rakaa was counted, the prayer opens to be
   looked back at.

The front camera is used to start with, so the count faces you. The button at the top of
the camera's view switches to the back camera, which is usually the better one.

## How it counts

Each picture from the camera goes through Google's ML Kit pose detection on the phone,
which gives the places of the body's joints. From the side the app uses the ear,
shoulder, elbow, wrist, hip, knee, ankle, heel and toe of whichever side it reads
better. Two things then say which position the body is in: how high the hips are,
against how high they were standing, and how far the back leans from upright.

| Position | Hips | Back |
|---|---|---|
| Standing | up | upright, within 25° |
| Ruku | up | leaning 40° or more |
| Sujud | down | shoulders at or below the hips |
| Sitting | down near the floor | upright |

A position is taken up once it has been seen for 0.4 seconds without a break, so one
misread picture changes nothing.

- A rakaa is counted at its **second sujud**, as long as you stood before it. The two
  sujud of forgetfulness, made from sitting, add nothing.
- If only **one sujud** of a rakaa was made out, the rakaa is counted when you are
  standing again, provided its ruku was seen, and the second sujud is listed as not seen.
- A rakaa whose **ruku wasn't made out** still counts at its second sujud, and says so.
- Rising from a sujud and going straight back down is two sujud with nothing sat between.

The rules are in `core/` and have no Android in them: `Posture.kt` tells the positions
apart, `Tracker.kt` counts, `Rakaa.kt` turns what was measured into notes, and
`Session.kt` is the wait for you to stand ready.

## What it can't do

- **It isn't a ruling on a prayer.** It measures angles and times from a phone on the
  floor and compares them with fixed limits. Take the angles as a guide: they shift by a
  few degrees with where the phone stands and how it is tilted.
- It reads **one person**, from the **side**. From the front or the back it can't see the
  line of the back and says so before it starts.
- It doesn't know which prayer it is, so it doesn't say that a rakaa is missing or extra.
- It doesn't see the feet, fingers or forehead closely enough to say anything about them.
- Praying sitting down isn't counted.
- Loose clothing hides the joints; the reading is worse in dim light.

## What is and isn't tested

Tested on the JVM, with no phone:

- the positions told apart on a jointed figure, facing either way;
- whole prayers acted out by that figure, twenty pictures a second: two and four rakaat,
  each fault in turn (back high and low, knees, head, hands, no pause, not standing up
  after ruku, not sitting between the sujud), the sujud of forgetfulness, a rakaa with a
  sujud or a ruku the camera lost, the reading shaking, the body out of sight for a moment;
- the screens in English and Arabic, light and dark, upright and on its side, with a
  picture of each saved to `app/build/screens`;
- storage, and the updater.

Not tested: the camera, ML Kit's reading of a real person in these positions, and the
limits against real prayers. The figure is an idealised body; a real one will be read
less cleanly, sujud most of all. Expect the limits in `core/.../Posture.kt` and
`Rakaa.kt` (`Limits`) to need adjusting after the first real prayers.

## Build & install

Requirements: Android Studio (Ladybug or newer) or the Android SDK with platform 35, and JDK 17+.

```bash
cd apps/rakaat
./gradlew :core:test              # positions, counting and notes on the jointed figure (no Android SDK needed)
./gradlew :app:testDebugUnitTest  # storage, the updater's download and background service, and the screens in English and Arabic (pictures in app/build/screens)
./gradlew :app:assembleDebug      # → app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/debug/app-debug.apk
```

Or open `apps/rakaat/` in Android Studio and press Run. Min Android version: 8.0 (API 26).
The APKs are built for ARM phones (`arm64-v8a` and `armeabi-v7a`), which is what phones are;
an x86 emulator needs the `abiFilters` line in `app/build.gradle.kts` taken out.

## Layout

```
apps/rakaat/
├── core/       Plain Kotlin: reading a body, telling positions apart, counting, notes
├── app/        The Android app: camera, screens, storage, updater
├── apk/        Ready-to-install builds and version.json
└── licenses/   The licence of the typeface
```

## Languages

The app shows Arabic when the phone's language is Arabic and English otherwise. There is no
language setting in the app: change the phone's language, or on Android 13 and later set
the app's own language under the phone's **Settings → Apps → Rakaat → Language**.

All text is in `app/src/main/res/values/strings.xml` (English) and
`values-ar/strings.xml` (Arabic). To add a language, copy the English file into
`values-<language code>/` and translate it.

## Updates

The app updates itself from this repo. Each time it opens it looks for a newer build, and
a pop-up offers it with an **Update** button when there is one. **Later** closes the pop-up
for now. The version and a **Check for updates** button, which brings the pop-up back, are
at the bottom of the first page. The pop-up never comes up over a prayer being counted.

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
- The app closes when the update is installed; open it again afterwards. The prayers
  counted are kept.
- Publishing a build: see [Updates](../../README.md#updates) in the repo's README.

## Permissions and why

| Permission | Why |
|---|---|
| `CAMERA` | Watching the positions of the prayer. Pictures are read on the phone and dropped |
| `INTERNET` | Only to check for and download the app's own updates |
| `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION` | Installing those updates |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` | Keep an update downloading when the screen turns off |
| `WAKE_LOCK` | Keep the phone awake while an update downloads |
| `POST_NOTIFICATIONS` | An update's download progress (Android 13+) |

## Credits

Joints are found with [ML Kit pose detection](https://developers.google.com/ml-kit/vision/pose-detection),
which runs on the phone. Text is set in [Barlow](https://github.com/jpt/barlow) by
Jeremy Tribby, under the SIL Open Font License 1.1 ([licenses/Barlow-OFL.txt](licenses/Barlow-OFL.txt)).
