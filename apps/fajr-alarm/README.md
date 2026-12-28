# Prayer Times (Android)

An Android app for the day's prayer times, built around an alarm that wakes you for **Fajr**.
Instead of a fixed clock time, it calculates Fajr (or sunrise) for your location every day and
rings relative to it, so the alarm follows the prayer time as it moves through the year. It
also shows every other prayer time, on the main screen, in widgets and on the lock screen.

The app was called Fajr Alarm until version 1.51. Its folder, package name (`app.fajralarm`)
and update address keep the old name, so installed copies update as before.

## Features

- **Rings relative to Fajr or sunrise**: at the time, or anywhere from 2 h before to 1 h after (5-min steps).
- **Recalculated daily**: after each alarm the next one is computed fresh, and again after a reboot, app update, clock change or timezone change.
- **On by default**: a fresh install has the alarm switched on, so it rings from the first Fajr after you set your location.
- **Pick which days it rings.**
- **It stays on before Fajr**: from four hours before Fajr until it has rung, the switch on the alarm's page doesn't turn it off and the day it is about to ring on can't be unticked; a note says why. The four hours are counted from the ringing where that is set earlier than Fajr, and an alarm set after Fajr is held until it has rung. An alarm that isn't due that morning can be turned off as at any other time. Everything else, the mission and the snooze included, can still be changed.
- **It comes back by itself**: an alarm that was turned off is on again three days later, to the minute, and rings at the next Fajr of a day it is set for. While it is off its page says when it comes back. Turning it off again starts another three days. An alarm that was already off before the app kept count of it is counted from the first time the app runs after that update.
- **Every prayer time of the day**: Fajr, Dhuhr, Asr, Maghrib and Isha, with Imsak, Shuruq (sunrise) and the optional times (Duha, midnight, and Qiyam in the last third of the night). The first page says which prayer it is and how long it has left. See [Prayer times, widgets and the lock screen](#prayer-times-widgets-and-the-lock-screen).
- **A notice for any of those times**, if you want one: a notification or a black full-screen notice, with a sound, a vibration or silently, set per time from the icon beside it. Never the alarm or a mission. Off until you set one.
- **A home screen widget**: every time of the day as a table from four cells by two, and the current prayer with a live countdown when it is smaller. It shows more when made bigger.
- **The current prayer on the lock screen**: a silent notification that counts down the time it has left.
- **Location** from the device (coarse, no Google Play services needed) or typed in manually.
- **Calculation methods**: Dar al-Fatwa (Lebanon), MWL, ISNA, Egypt, Umm al-Qura, Karachi, Tehran, Dubai, Gulf, Kuwait, Qatar, Singapore, Diyanet, UOIF, or custom Fajr and Isha angles. Asr by the standard rule or the Hanafi one. A ± minute adjustment for each of the five prayers lets you match your mosque's timetable. A fresh install starts on Dar al-Fatwa's, the timetable followed in Lebanon; a method already chosen on a phone is kept. See [Dar al-Fatwa, Lebanon](#dar-al-fatwa-lebanon).
- **High-latitude rules** (angle-based, one-seventh, middle of the night) for places where twilight never ends in summer.
- **Ringing**:
  - full-screen alarm over the lock screen
  - plays on the alarm stream with any alarm sound or ringtone on the phone (pick your own adhan file if you have one)
  - optional fade-in and vibration
- **Snooze** with a configurable length and a cap on how many times you can snooze. With the sink mission it turns off once sunrise is close.
- **Dismiss missions**: choose what it takes to turn the alarm off.
  - **Find a sink**: the alarm only stops once the live camera recognises a real sink from right in front of it. See below.
  - **Solve a sum**.
  - **None**: a normal dismiss button.

  With a mission on, the notification has no dismiss button, so the alarm screen is the only way to turn it off.
- **Auto-stop**: after 10 minutes with nobody answering, it snoozes if snoozes are left, otherwise it stops. With the sink mission it rings for up to 60 minutes and never past sunrise, so a phone left at home doesn't ring all day.
- **Last alarm**: the main screen shows when the alarm last rang and how it stopped (sink, sum, snooze, ringing out, or Android closing the app). On Android 11 and later it also says whether the app crashed, froze or was force-stopped.
- **"Test the alarm now"** button.
- **English and Arabic**: the app follows the phone's language. See [Languages](#languages).
- **Updates itself** from this repo. See [Updates](#updates).

## Sink mission

1. In **To turn the alarm off → Mission**, pick **Find a sink**. No photos are needed. **Test it** opens a dry run where you can check that your sink is recognised.
2. When the alarm rings, it keeps ringing while you walk to a sink: any bathroom or kitchen sink works. Stand at it and point the in-app camera at the basin, so it sits in the middle of the picture, and keep it there for about 2 seconds. The alarm stops on its own. A sink seen from across the room or through a doorway doesn't count: the screen says to go right up to it.

How it works and its limits:
- **On-phone recognition**: a bundled object-detection model (EfficientDet-Lite0, trained on the 80 everyday COCO objects, "sink" among them) runs on the phone through LiteRT, 3 times a second. It is the TensorFlow Lite build with box decoding built in; if the detector fails to start or errors, the alarm screen switches to a sum instead of closing. Nothing leaves the phone. The one frame that turned the alarm off is kept on the phone and shown under **Last alarm**, so a wrong call can be seen.
- **Why no photos**: there's nothing to set up, so there's no way to register a bedside object as "the sink".
- **Close up and facing it**: the sink's box must cover at least 15% of the picture, which a basin does from about a metre, and the centre of the box must be within a quarter of the picture of its middle. From a doorway two metres off a basin covers about 4%, so it can't be picked off from bed or from outside the bathroom. Both figures are estimates, not measured on real sinks; they are `minArea` and `maxOffCentre` in `SinkVerifier`.
- **Cheating checks**: nothing counts until the phone has been picked up (tilted at least 25° from where it lay, measured with the accelerometer; the alarm's vibration doesn't count). A sink that sits inside a detected phone, TV or laptop screen doesn't count. The sink must stay in view for 2 seconds while the camera moves by at least 5% of the frame, as it does in a hand. Dark frames reset the check.
- **Accuracy**: works best with the light on and the whole basin in view. A close-up of just the tap, or a very dark room, may not be recognised. If your sink isn't recognised from close up, **Test it** shows that before an alarm does. The thresholds haven't been tuned on many real sinks yet.
- **Fallback**: if the camera permission is off or the detector can't start, the alarm falls back to the sum, so you're never stuck with an alarm you can't stop.
- **No way round it from bed**: with a mission set, neither the ringing notification nor the "Snoozed until" notification can turn the alarm off. A snoozed alarm always rings again, and only the mission stops it.
- **Snooze stops near sunrise**: you can snooze as set under **Ringing**, until a snooze would bring the alarm back with less than 15 minutes before sunrise. From then on the snooze button is gone, the alarm screen says sunrise is close, and a snooze tap on the notification does nothing. After sunrise the rule no longer applies.
- **If nobody answers**: it rings for 60 minutes, or up to sunrise if that comes first (at least 10 minutes). If sunrise is still ahead and less than about an hour away, it rests for 5 minutes and rings again until sunrise. Then it gives up: two hours at the most, and one hour for an alarm set after sunrise.
- **Not tamper-proof**: a determined person can still snooze while sunrise is far off (set Snooze to Off), show the camera a printed photo of a sink, turn the camera permission off to get the sum, or force-stop the app from system settings.

## Prayer times, widgets and the lock screen

**The look.** Quiet grey surfaces and one green accent, light when the phone is in light mode and dark in dark mode. The ringing screen is always dark, and the full-screen notice always black. What is quiet can still be read: in the day's list a time that has gone is in the grey of the smaller writing at its full strength, a bell that is switched off is a grey that stands out from its card, and the smaller writing on a filled card is nearly as strong as the figures over it. The icon is a mosque's dome seen from above, green on near-black, with a one-colour version for themed icons.

**Pages.** A bar at the bottom has the four pages: **Today**, **Alarm**, **Qibla** and **Settings**. The app opens on Today. Back goes from a settings page to the Settings list, from the year's page to Today, from any page to Today, and then leaves the app. One page gives way to the next with a short fade.

- **Today** answers one thing first: which prayer it is and how long it has left. The date and the Hijri date are at the top with tonight's moon beside them, then the page's one filled card, then the day's times, then the moon.
- **Alarm** has the next alarm on its filled card, with how long it is until it rings (**Tomorrow · in 17 h 9 min**). Under it is one card of three rows, for the alarm, its sound and its mission, made like the rows of the Settings list: an icon, the name, and a line that says what is set, the alarm's with its days (**15 min before Fajr · Every day**). A row opens where it is when tapped. The last alarm is under them.
- **Qibla** finds the direction of the Kaaba from where you are, with the phone's compass or, on a phone without one, by the sun and the moon. See [The qibla](#the-qibla).
- **Settings** is a list in which each row says what is set and opens a page of its own: **Location**, **Calculation**, **Notifications** (how far ahead the reminders come, how long a notice stays, and the lock screen's notification), **Times on the strip**, **Widgets** and **About these times**, a key in which each icon stands beside what it means: the icon beside a time, the small marks under a name, and the ten times. The version and the check for updates are under the list.

**What can stop an alarm.** On Today and Alarm, each setting that can keep the alarm or a notice from showing has a warning with a button that opens the right system page. Two or more of them fold into one line that says how many there are, so they don't push the prayer off the first screen; **Fix** opens the line to show them.

**The card at the top of Today.** It has the prayer's name, the time left in large figures, what that count runs to (**left**, **left of its preferred time**, **left of its recommended time** or **until its disliked time**; **until it starts** when no prayer's time is on), and the next prayer. Across it is the day as a strip, the whole of it, from midnight to midnight:

- the 24 hours are each as wide as the next, with a tick under the strip for each and a longer one every six, so where a thing stands is where it is on the clock and how long it is drawn is how long it lasts;
- each prayer is a length of the strip as long as its time, with its icon where it starts. The night before Fajr is the evening before's Isha, cut square at midnight with no icon, and the evening's Isha runs off the end towards tomorrow's Fajr;
- what has gone by is filled, a mark stands at now, and the part of the current prayer still ahead is paler;
- where **Asr ends** or **Isha ends** puts a point inside the prayer's time, the length is solid up to that point and hatched after it;
- the morning between sunrise and Dhuhr, when no prayer's time is on, is a dotted line;
- nothing is moved along to make room for something else. An icon that would touch another stands in a second row over it, and one with room in neither row is left out;
- under the ticks are the clock times, each starting at its place and written without AM or PM: when each time on the strip starts, quietly, and the time the count runs to, which stands out (sunrise during Fajr, and a point chosen inside Asr's or Isha's time, are there as well). A time that would touch another goes on a second line, and one with room on neither is left out: the one the count runs to has its place first, then the lengths, then the marks;
- as the page opens the mark runs from midnight to now, once. In Arabic the day runs from the right;
- a tap on the strip, or on **Year** at the foot of the card, opens the strip over the whole year. A long press on it opens **Times on the strip**.

Until 1.147 the strip ran from one Fajr to the next, so it had no fixed hours; it had only the five prayers; and an icon or a clock time that would touch the one before was slid along, away from where its time was.

**Times on the strip.** **Settings → Times on the strip**, or a long press on the strip, lists the ten times of the day, each with a box to tick and how it is drawn. One choice goes for the strip on Today, the year's page and the widgets. The five prayers are on to begin with. A time that is taken off leaves its place empty: the faint line of the whole day shows there, and nothing else moves.

| Time | Drawn as |
|---|---|
| Fajr, Dhuhr, Asr, Maghrib, Isha | A filled length. Fajr's runs to sunrise and Isha's to the next Fajr |
| Duha | A length in outline, from a quarter of an hour after sunrise to ten minutes before Dhuhr, in place of the morning's dots |
| Qiyam (last third) | A line inside the night, from where the last third starts to Fajr |
| Imsak, Shuruq, Midnight | A thin mark across the strip, with its icon over it |

**Through the year.** The page **Year** opens is the day's strip with a second dimension: a row for each day of a year, top to bottom, and each time on the strip a ribbon down it, so the way the times move with the seasons can be seen at once. Back returns to Today.

- across the top is the same clock as the strip's, midnight to midnight, named every three hours (every six where the names would crowd) and ruled down every row, a little heavier every six hours, so a time or a length can be read off at any date. Isha is the two dark edges: the evening on one side and the night until Fajr on the other;
- the ribbons are the times chosen under **Times on the strip**, and one that is taken off leaves the card showing where it was. The prayers are one green from its lightest at Dhuhr to its darkest at Isha; Duha and the last third of the night are in the rose their icons have; Imsak, sunrise and midnight are thin lines. The morning between sunrise and Dhuhr is dotted as on the strip, where Duha isn't drawn in it, and the part of Asr's or Isha's time after a point chosen under **Asr ends** or **Isha ends** is paler;
- the times are by the clock on the wall, so where the clocks change for summer the ribbons step an hour sideways on that day;
- **Gregorian** or **Hijri** chooses the year: January to December, or Muharram to Dhu al-Hijjah, whose months slide back through the seasons by about eleven days a year. The arrows step a year back or on, and the months are named down the side. The Hijri year is the calculated one (Umm al-Qura) with the adjustment from **Calculation**, and goes as far as that calendar is tabulated;
- today's row is drawn as the strip itself, set into the chart on the chart's own hours with **Today** beside it and the mark at now: each length is over its own ribbon. A tap on any row picks that day, and so does a drag after holding a finger down (a drag without the hold scrolls the page); the picked day is set in the same way, with its date beside it;
- the icons are over the clock, each where its ribbon starts as the year begins, in a second row where two would touch; the voluntary prayers' are in their rose;
- **Today**, beside the year, goes back to today from any day or year and brings its row into view; it is there to take when another day is picked. The calendar button on the other side opens **Pick a date**: a year and a month to step through, in the calendar showing, and the month's days under the days of the week, with the picked day filled and today ringed. A tap on a day goes to it, in its own year;
- the card under the chart has the picked day: its date in the calendar showing and in the other, when each of the five prayers starts and how long its time runs (to the point chosen for Asr and Isha, otherwise Isha to the next Fajr), each under its icon and its name with a line that says which figure is which, the length of daylight from sunrise to sunset, and the time from Fajr to Maghrib;
- a day on which the sun doesn't rise or set has an empty row. In Arabic the clock runs from the right and the months are on the right.

Until 1.147 the clock was named only every six hours with nothing ruled down the year, the icons stood over the middle of each ribbon and again over the picked day, the picked day was a pill a little short of the chart at each end, and only the five prayers were drawn.

**The icons.** The ten are one set on one grid, and the day's six follow the sun round a mosque's dome, which stands where a horizon would. The dome is the app icon's, as the alarm's notification has it: seen a little from above, with the low wall as a band under it. It is filled and it is on top: the sun is an outline that stops at the dome's edge where it is behind it, and never shows through the gap over the wall. The sun's light is short strokes pointing away from it, in the weight of its outline, left out on the side toward the dome. At Fajr there is a mountain behind the dome's left, the east, filled like the dome and stopping short of it so the two are told apart, and the sun is still hidden behind the mountain, with only its light showing over the peak; at Shuruq it comes out from behind the dome's left with its light round the part that shows; at Duha the whole sun is out, still low, behind the dome's left shoulder; at Dhuhr it is alone, with no dome and light all round; at Asr it is at the dome's right shoulder, a little higher than at Duha; and at Maghrib it is going down into the sea at the dome's right, its centre still above the water so that more than half of it shows, with no light round it; the water is a level line out of the dome's wall, which the sun stands on, and short broken lines under it, two and two, set off from each other and clear of the dome. The night's are the moon at Isha, and the moon with a star in the corner of its hollow for Qiyam. Each of the ten is drawn to fill its square, the dome more than half the square's width, and is set so that the centre of gravity of what is drawn, not the middle of its outline, is in the middle of the square: a notification's icon is as large as the others in the status bar and does not sit to one side. So the moon's thick side is at the middle with its tips toward the corner, and midnight's disc stands a little to the side of its empty half. Each is drawn to be told from the others at 12 dp, the size the current prayer's has in a widget of one cell. Until 1.129 the six had a horizon line and a filled sun; in 1.130 the dome was two fifths of the square's width and the drawings sat low and to one side. Until 1.133 Maghrib's sun was cut exactly in half on the water and the sea was three long lines; the night's four (Imsak, Isha, midnight, Qiyam) were smaller than the six and sat to one side, and Qiyam's star was small.

| Time | How it is worked out |
|---|---|
| Imsak | A set number of minutes before Fajr, 10 unless changed under **Settings → Calculation → Imsak before Fajr**; 0 leaves it out |
| Fajr, Isha | The sun at the method's angle below the horizon. Umm al-Qura, Gulf and Qatar put Isha 90 minutes after Maghrib instead (Umm al-Qura's 120 minutes in Ramadan is not applied). The high-latitude rule applies to both |
| Shuruq (sunrise), Maghrib | The sun's upper edge on the horizon. The Tehran method puts Maghrib at 4.5° below it |
| Duha | 15 minutes after sunrise: the start of the Duha prayer's time, which is taken to run until 10 minutes before Dhuhr |
| Dhuhr | Solar noon, with no minutes added. On a Friday the list, the widgets and its notice call it Jumu'ah; the settings keep calling it Dhuhr |
| Asr | When a shadow is longer than at noon by the object's height (standard), or by twice its height (Hanafi) |
| Midnight | Halfway from sunset to the next Fajr |
| Qiyam (last third) | Two thirds of the way from sunset to the next Fajr, where the last third of the night begins: the time for the night prayer (Qiyam, Tahajjud), until that Fajr |

A prayer's time is taken to end when the next prayer starts. Fajr ends at sunrise, and Isha is counted until the next Fajr. Between sunrise and Dhuhr no prayer is current, and the app counts down to Dhuhr instead. Midnight and the last third usually fall after 12 at night, so they are listed with the day whose night they belong to; the list moves on to the next day once the last third has begun.

**Where a school puts the end.** In the four schools Asr's time lasts until Maghrib and Isha's until Fajr, and each school sets a point inside it. **Settings → Calculation → Asr ends** and **Isha ends** choose which point the list, the widgets, the countdown and the reminders take as the end. Each choice says what that point is and whose view it is, and two choices can share a moment and differ only in what they call it:

| Setting | Choice | What it is | Labelled |
|---|---|---|---|
| Asr ends | At Maghrib (the default) | The end of its time | |
| | When a shadow is twice its object's height longer than at noon | The end of the preferred time | Shafi'i, Hanbali |
| | 20 minutes before sunset, as the sun yellows | The end of the preferred time | Maliki, and a Hanbali view |
| | 20 minutes before sunset, as the sun yellows | Disliked after it | Hanafi, Shafi'i |
| Isha ends | At Fajr (the default) | The end of its time | |
| | After the first third of the night | The end of the preferred time | Shafi'i, Maliki, Hanbali |
| | After the first third of the night | The end of the recommended time | Hanafi |
| | At midnight, halfway from sunset to Fajr | The end of the preferred time | A view in the Shafi'i, Maliki and Hanbali schools |
| | At midnight | Disliked after it | Hanafi |
| | At midnight | The end of its time | Ibn Hazm, Ibn Uthaymin |

After the end of the preferred time (waqt al-ikhtiyar) the Maliki and Hanbali schools have a time of necessity, and hold delaying into it without an excuse to be a sin; the Shafi'i school allows it. The Hanafi school recommends Isha up to the first third of the night, allows it up to midnight and dislikes delaying it past that.

The countdown runs to the chosen point. From then until the next prayer starts no prayer is shown as current, as between sunrise and Dhuhr, and the countdown is to the next one; in the four schools the prayer is still on time until then. With Hanafi Asr, which starts when the shadow is twice as long, that choice for the end falls back to Maghrib. The 20 minutes for the yellowing sun is an approximation of mine, and which school each choice is labelled with is my reading of the schools' books: check them with a scholar you trust. When Asr starts is the separate **Asr** setting.

**What such an end is called.** A point chosen inside a prayer's time is not the end of that time, and the app words it as what the choice says it is, wherever it puts the end into words:

| | The end of its time | The end of the preferred time | The end of the recommended time | Disliked after it |
|---|---|---|---|---|
| Lock screen notification | Asr ends in | Asr's preferred time ends in | Isha's recommended time ends in | Asr's disliked time starts in |
| Current prayer widget, under the countdown | left | left of its preferred time | left of its recommended time | until its disliked time |
| A Current prayer widget one row high, under the name | time left | preferred time | recommended time | until disliked |
| The reminder | Asr ends at 4:09 PM | Asr's preferred time ends at 4:09 PM | Isha's recommended time ends at 8:35 PM | Asr's disliked time starts at 4:09 PM |
| The list, under the prayer | until 4:09 PM | preferred until 4:09 PM | recommended until 8:35 PM | disliked from 4:09 PM |
| The list, over it while the prayer is current | 1 h 10 min left | 1 h 10 min left of its preferred time | 1 h 10 min left of its recommended time | 1 h 10 min until its disliked time |
| The bell's sheet | 15 minutes before it ends | 15 minutes before its preferred time ends | 15 minutes before its recommended time ends | 15 minutes before its disliked time starts |

Asr left to end at Maghrib, Isha at Fajr, and Isha with midnight taken as the end of its time are worded as every other prayer is. Where a chosen end falls back to the end of the time, as with Hanafi Asr above, it is worded as that too. The widget has the prayer's name alone and says what is counted under the countdown; one row high, in a word or two.

**What the phone does at each time.** After every time is a button of one icon that says how the phone lets you know, and opens the choice when tapped. It is one icon wide whatever is set, so the times stand in one column:

| The button | Meaning |
|---|---|
| A bell struck through | Nothing |
| A bell | A notification with the phone's notification sound |
| A phone with lines either side | Vibration only |
| A bell in outline | Silent: it only shows |
| An alarm clock, on Fajr | The alarm rings (while it is on); Fajr's start has no notice of its own, but its sheet has the two reminders |

What else is set on a time is a line of small marks under its name, and a time with none of them has no line:

| Mark | Meaning |
|---|---|
| Four corners | A full-screen notice as well as the notification |
| A clock | A reminder a set time before it starts |
| An hourglass | A reminder a set time before it ends |
| A calculator or a drop of water, on Fajr | The mission that turns the alarm off: the sum or the sink |

Until 1.146 all of these stood in the button, one after another, so it grew wider with each thing set and pushed the times out of line.

These icons are in the app only; the widgets don't show them. Each time has its own setting, chosen on a sheet that comes up from the bottom of the screen with the time's icon, name and clock time at its head. It has three named groups, each with the control that shows how it works, and stays open so all can be set in one go: **When**, boxes to tick, any of them together or alone (**When it starts**, a set time **before it starts**, a set time **before it ends**); **On screen**, one of two (**Notification only** or **With full-screen notice**); and **Sound**, one of three (**Sound**, **Vibration** or **Silent**). At its foot **Turn Dhuhr's notice off**, with the time's own name, clears the time and closes the sheet, and so does taking the last "when" off; **Done** closes it. Fajr's sheet has the two reminders only and says that its start is the alarm's. Until 1.164 the choice was a menu of nine lines, with nothing to say which of them could be taken together.

**Reminders.** The reminder before a time starts comes 10 minutes ahead and the one before a prayer ends 15 minutes ahead; **Before a time starts** and **Before a prayer ends**, under **Settings → Notifications**, change that (5 minutes to an hour). The end is the one the list shows, so for Asr and Isha it is the end chosen under **Location & calculation**. Imsak, Shuruq and midnight are moments with no end to be reminded of. A reminder is always a plain notification, heard the way the time's bell is set, counts down to the moment, and goes once it has passed. Where the lock screen's notification is up and counts down to that same moment, the end of the current prayer or the start of the next time, the reminder is not a second notification: the lock screen's one takes the reminder's icon, the time's own over a ring, and is heard once the way the bell is set. A reminder that came before the lock screen's notification did gives way to it when it comes up.

**All times at once.** The bell above the list, **All times**, opens the same sheet and sets every time alike: each time takes what applies to it, so Fajr keeps the alarm for its start and a moment gets no reminder of an end. It shows what the times share, or **Set one by one** where they differ.

 None of it is the alarm: nothing rings on the alarm stream and there is no mission. The notification stays in the shade until it is cleared, or until 30 minutes after the time itself; **Keep the notification for**, under **Settings → Notifications**, changes that. One that would be more than 10 minutes late (the phone was off) is skipped.

**Full-screen notice.** It comes with the notification, never instead of it, and opens over the whole screen, lock screen included. The screen is black with a few pale marks, like a phone's always-on clock: the prayer's icon and name, its clock time large and thin, the date, and an **OK** button, which closes the screen and leaves the notification where it is. Left unanswered it closes by itself, after a minute unless **Close a full-screen notice after** under the list says otherwise (15 seconds to 10 minutes); the notification stays then too. On a phone that is unlocked and in use Android shows only the notification, as a banner. It needs the same "full-screen" permission as the alarm, which the warnings at the top ask for. When the time is one of the five prayers, the verse **وَأَقِمِ ٱلصَّلَوٰةَ لِذِكۡرِيٓ** (Ta-Ha 14) is written across the top between two fine rules, in the script of the Madinah mushaf, with its meaning in English under it when the phone is not in Arabic; a notice for any other time, such as sunrise or Duha, has no verse. The verse is always whole on one line: it is made smaller on a narrow screen and does not grow with the phone's text size. Its font is KFGQPC Uthmanic Script HAFS of the King Fahd Glorious Quran Printing Complex, free to use, copy and distribute unchanged ([licence](licenses/UthmanicHafs-KFGQPC.txt)).

**The icon on a notification.** A notification about one time (a time that has come, a reminder before it starts or ends, the current prayer on the lock screen) carries that time's own icon, the one beside it in the app, so the status bar says which time it is. A reminder has that icon at its full size over a wide ring at half strength, so it also says which way the reminder looks: before a time starts the ring is twelve dashes, none of it drawn yet, and before a prayer's time ends it is drawn three quarters of the way round, with three fainter dashes for what remains. The ring passes behind the picture and is as wide as the square allows. Until 1.133 a reminder had the plain icon, the same before a start and before an end, and from then the icon stood smaller inside a thin ring, of sixteen dots before a start. The alarm's notifications carry the app icon's dome, in one colour and redrawn for the size: a bigger crescent on a stouter pole, and the low wall as a band standing clear of the dome. Until 1.120 every notification had the two minarets of the app's earlier icon. The phone puts the app icon's emerald behind the icon, deeper in light mode. The notification of an update being downloaded keeps Android's own download arrow.

Android fixes a notification category's sound when the category is first made, so sound, vibration and silence each have a category of their own under the phone's settings for the app. Which sound plays is set there, under **Prayer time notifications**.

**The moon.** The **Moon** card shows tonight's moon, a real picture of the side that faces the Earth redrawn in the app's own tones with the night side in shade, inside a ring that fills through its cycle: empty at the new moon, half round at the full moon, with a notch at each of the four phases. Beside it are the phase's name, how much of it is lit and the day of the cycle, and under it the dates of the next new moon, first quarter, full moon and last quarter. It is worked out on the phone from low-precision positions of the sun and the moon; the tests hold the four phases of January 2024 to within 90 minutes of the almanac. South of the equator the moon is shown the other way up, as it is seen there. The picture is made from the colour map in NASA's Scientific Visualization Studio CGI Moon Kit (Lunar Reconnaissance Orbiter data). The day count is from the astronomical new moon and can differ by a day from the Hijri date.

**The widget.** There is one. From four cells by two it is **All times**, the table of every time of the day; smaller than that it is **Current prayer**, the current prayer and its countdown. Add it from **Settings → Widgets** in the app, where it is drawn at the top at four by two as it looks with the settings under it, or by touching and holding the home screen and choosing Widgets. The widget list has it once, as **All times**, starting at 4 × 2; touch and hold it and drag its edges to make it any size down to one cell.

Until 1.119 these were two widgets, and until 1.120 the list had a second entry, Current prayer, starting at 2 × 1. From 1.121 that entry is gone, since All times resizes to every size it had. **A widget added as Current prayer leaves the home screen when the app updates to 1.121**, as Android does with a widget whose entry is no longer there: add All times and make it the size the other was.
- **All times** (from 220 dp wide and 110 dp tall): tonight's moon, the Hijri date and the day's date, under them the day as a strip where there is room to spare, and then a table of the day's times in the order they come. The current prayer's row is highlighted, with the time left at its right, and the times that have passed are quieter.
- **Current prayer** (smaller than that): the current prayer's icon and name, the countdown, what it counts, and the day as a strip. It shrinks to one cell, with the prayer's name over the countdown and a line of how much of the count has gone by.

It shows more when you make it bigger (touch and hold the widget, then drag its edges):

| "All times" at least | Shows |
|---|---|
| 110 dp tall | The dates and the table in two columns, read down the first and then the second, with each time's start. Clock times are shown without AM/PM to fit |
| About 153 dp tall | Also the day as a strip under the dates (see **The strip**) |
| About 162 dp tall | The icons over the strip |
| About 180 dp tall | The clock times under the strip; all of it is bigger from about 207 dp and again from about 226 dp |
| 170 dp tall | Also a countdown to the next prayer, when the current one ends before it starts: Fajr, which ends at sunrise, or an end chosen in the settings |
| 250 dp tall | The table in one column, each prayer with its start and end as "4:52 – 6:20" |
| 250 dp tall and 340 dp wide | The same with AM/PM: "4:52 AM – 6:20 AM" |
| 330 dp tall | Also a bottom line with the next alarm |

**The dates.** The top line has the Hijri date, with its year from 280 dp wide, and the day's date. The Hijri date comes from the Umm al-Qura calendar built into Android, which is calculated, and moves on at Maghrib, when the Islamic day begins. **Settings → Calculation → Hijri date adjustment** adds or takes off up to two days where a country announced the month differently. The same date is at the top of **Today** in the app.

**The strip.** Under the dates, where the rows have room to spare, is the day as a strip, the one the smaller sizes and the Today page have: midnight to midnight, each time chosen under **Times on the strip** where it is on the clock, with a mark at now and a tick under it every six hours, and every hour where the ticks aren't crowded. It is as wide as the line of the dates. A current prayer's stretch is in the highlight colour, as its row is, and so is its icon; in a wait nothing on it is.

The rows of the table don't need all the height a bigger widget gives them, so what they can spare goes to the strip before the rows grow themselves. It is set out in six ways, and the widget has the roomiest one that leaves every row as high as that way asks, counted with the wait for the next prayer between two rows:

| The strip | Takes | Rows at least | Two columns, ten times | One column, ten times |
|---|---|---|---|---|
| Alone, 10 dp high, with 4 dp over and under it | 18 dp | 17 dp | from 153 dp tall | |
| 12 dp icons over an 8 dp strip, each prayer's where its time starts | 27 dp | 17 dp | from 162 dp | from 250 dp |
| The same with the clock times under it | 40 dp | 18 dp | from 180 dp | from 270 dp |
| 14 dp icons, a 10 dp strip and bigger times, with more room round them | 49 dp | 21.5 dp | from 207 dp | from about 314 dp |
| 16 dp icons and a 12 dp strip | 58 dp | 23.5 dp | from 226 dp | from about 361 dp |
| 20 dp icons and a 14 dp strip | 70 dp | 27 dp | | from about 408 dp |

The roomier ways ask for taller rows so that the rows keep their own biggest icons. With fewer times listed each comes sooner: with the five prayers alone the strip is there from 119 dp tall. Past the biggest the rows take the rest. The icons are in one row here, since the table under the strip names every time: one that would stand over another is left out, the icon of the prayer whose time is on having its place first. On a narrow widget that is usually Isha's, an hour and a half after Maghrib's. Current prayer, four cells wide and from about 140 dp tall, puts such an icon in a second row over the first, as Today does.

**The times under the strip** are the ones under the strip on Today: when each time on it starts, each starting at its place and written without AM or PM, and the time the countdown runs to at full strength. The start of the prayer whose time is on is in the highlight colour, with its icon and its stretch. There is one line of them, and none is moved: a time that would touch another is left out, the one the count runs to having its place first and the start of the current prayer next, which is what happens to Asr, Maghrib or Isha on a narrow widget; the table under the strip has every time in any case.

It all goes by the size and the times listed alone, so the strip doesn't come and go, or change its size, through the day. Under the lowest of these the widget has no strip. In 1.121 the strip was a thin line close under the dates at every size, with no icons or times.

**The time left.** While a prayer is current its row is highlighted and has a live countdown at its right, the size of the clock times: the time that prayer has left, to the end chosen for it in the settings, on a pill filled with the colour of the row's text and behind an hourglass. Where the widget is wide enough (360 dp in two columns, 280 dp in one) the row keeps its clock time as well and the pill has its icon; narrower than that, the countdown takes the clock time's place. Nothing else in the widget repeats it.

**The moon.** Wherever it has the Hijri date, the widget has tonight's moon right before it: the lit part of its disc in the colour of the date, over the whole disc drawn faintly, the other way round south of the equator. It is worked out as the Moon card's is.

**Between two prayers.** When no prayer is current (between sunrise and Dhuhr, or after an end chosen for Asr or Isha) no row is highlighted, so the next prayer is never marked as if its time had come. The wait for it is on a slim band between the rows instead, where the day has got to: under the times that have been and over those still to come. The highlight colour is the current prayer's alone, so the band has none of it: its words, its countdown and the outline around the countdown are in the colour of the text, on a faint ground of that colour. The band is set out as the highlighted row is: "Maghrib in" starts where the rows' names start, and the countdown is in the same frame and the same column as the highlighted row's, but behind a clock, not an hourglass, and with the frame only an outline, so a wait never reads as time left. In two columns the band is in the column it falls in, and the other column leaves the same room empty so the rows stay level; in the narrowest columns the band has the prayer's name alone. Two cells wide and tall, where the countdown is over the table, the band is only a line, in the quieter colour of the text.

**Which times.** **Settings → Widgets → Times in the widget** chooses the times the table lists; they fill two columns as evenly as they come. If the current prayer isn't among them no row is highlighted and the band between the rows has the wait for the next prayer; the line at the top still names the current one.

In the table, at every size, each time has the same icon before its name as in the app, pink for a voluntary prayer. The icons are 16, 20 or 24 dp: as big as the height of a row allows, so they grow when the widget is made taller or lists fewer times, and held back where the widget is too narrow for a bigger icon beside the name.

**Colours.** **Settings → Widgets → Theme** chooses the widget's theme: Frost (a white pane with blue text and a blue highlight; the default), Cobalt (deep blue with a green highlight), Emerald (the app's own near-black and emerald, as on its icon), See-through (a dark pane the wallpaper shows through), Night (dark blue and gold), Black, Light, Follow the phone, which is Light in light mode and Night in dark mode, or **Your own colours**. Under the choice are the three colours in use, the background, the text and the highlight behind the current prayer, and a slider for how solid the background is. Tapping a colour opens a palette of greys and eleven hues in six shades, and for the background also **Transparent**, which leaves the widget with no background at all; picking one starts from the theme in use, changes that colour and makes the theme your own. The quieter shades are mixed from the text and background colours. In every built-in theme a passed time is quieter than one to come but still well clear of the background; a test holds the contrast. On Android 12 and later the home screen switches "Follow the phone" by itself; before that it changes the next time the widget is drawn.

**Smaller than four cells by two**, as Current prayer, it is set out from one side, as the card at the top of Today is: the prayer's icon and name, the countdown under it in light figures, and under that what it counts, in the app's own words (**left of its preferred time**, **until it starts**). The name is the prayer's alone and is in the colour of the text. The highlight colour is kept for a prayer whose time is on: its icon and its stretch of the strip. While the wait is for the next prayer nothing in the widget is highlighted. By size:

| Size | What it has |
|---|---|
| One cell | The name over the countdown, centred; from 56 dp tall a line of how much of the count has gone by, and from 72 dp wide the icon |
| From 110 dp wide, one row high | Icon and name at one end with a word or two of what is counted under them, the countdown at the other, the strip along the bottom |
| From 84 dp tall | Icon and name, the countdown, what it counts, and the strip, one under the other |
| From 100 dp tall | The next prayer and its time under the strip |
| From 125 dp tall | The day's date and the Hijri date, one under the other |
| From 220 dp wide, under 110 dp tall | The next prayer and its time at the other end from the name, larger; from 100 dp tall the two dates on one line under the strip |
| From 290 dp tall, 160 to 220 dp wide | The table in one column under the countdown and the strip, with each time's start |
| From 220 dp wide and 110 dp tall | All times, as above |

How many cells that is depends on the phone: two cells are usually 150 to 220 dp tall. In Arabic, whose lines stand taller than Latin ones of the same size, each of these heights is a fifth more, so a line is never added before there is room for it.

On Android 12 and later the app hands the home screen a drawing for each of these sizes and the home screen shows the biggest one that fits, so resizing costs nothing. A home screen that doesn't do that tells the app the new size, and the widget is drawn again once.

The countdown ticks by itself, every second. Tapping a widget opens the app.

**Lock screen.** Samsung's own lock screen widgets (the small ones under the clock, added by touching and holding the lock screen) only take Samsung's apps: there is no way for another app to appear in that list, so Prayer Times can't be added there. Two things come close:
- Samsung's **Good Lock** app with its **LockStar** module puts any home screen widget on the lock screen, where the phone has it. The widget at one cell, or two cells wide, with the **See-through** colours is made for that. This has not been tried.
- **Settings → Notifications → Current prayer on the lock screen** keeps a silent notification up with the prayer's name and a live countdown: **Always**, or **Only the last 15 minutes before the next prayer**, when it goes up 15 minutes before the current prayer's time runs out (or before the next prayer starts, when none is current) and comes down when it does. On Samsung phones the lock screen shows notifications as icons until you choose **Settings → Lock screen → Notifications → Cards** (the wording varies by version). From Android 14 the notification can be swiped away; it comes back at the next prayer.

The widget is also marked as allowed on the lock screen for the devices whose Android takes widgets there, such as tablets from Android 15; that has not been tried either.

**How it stays current, and what it costs the phone.** Nothing runs between prayer times: no service, no timer, no network. The app queues an alarm for the next time that matters (the next time of the day, or the end chosen for the current prayer if that comes first) and is asleep until it fires; then it posts that time's notification if it is set to have one, redraws the widgets and the lock screen notification, and queues the next one.
- With nothing switched on (no time set to do anything, no widget, no lock screen notification) nothing is queued at all.
- A time set to do something wakes the phone once, at that time.
- The lock screen notification, set to Always, wakes it at each of the ten times of the day, so it is right the moment the screen lights up. Set to the last 15 minutes, it wakes it twice for each prayer: to put the notification up and to take it down.
- Widgets never wake the phone. Their alarm waits until the phone is awake anyway, and the countdown inside them is drawn by Android, not by the app.
- **The strip**, which the widget has at every size but the lowest cell and an All times table with no room to spare, is the one on the Today page: the day from midnight to midnight, each prayer a length of it, hatched after a point chosen inside Asr's or Isha's time, with a mark at now. It is two pictures, one over the other: the day in the colour of the widget's text, and over it the prayer whose time is on in the highlight colour, what has gone by of it solid and the rest paler. It runs from the right in Arabic. On Android 12 and later the home screen says how big a widget really is, and the strip is drawn to that width; the other sizes are kept for while the widget is being resized, when the strip is stretched to fit. The mark is where the day had got to when the widget was last drawn, so a widget with the strip is drawn again every 15 minutes, a hundredth of the strip; one without it, a cell under 56 dp tall or an All times too low for it, isn't. That redraw waits for the phone to be awake like the others.
- The widgets don't use Android's periodic widget refresh, which would wake the phone on a timer.

None of this adds a library: the widgets and notifications use what Android has built in. The app's size is still set almost entirely by the sink detector (about 10 MB as published in 1.51).

**Asked by another app.** Rakaat names each prayer it counts by the time it was said, and asks Prayer Times for that and doesn't work the times out by a place and a method of its own. `content://app.fajralarm.times/at/<epoch millis>` answers with one row where a prayer's time holds that moment, by the settings and the place as they are when it is asked: `prayer`, the name of the time (`FAJR`, `DUHA`, `DHUHR`, `ASR`, `MAGHRIB`, `ISHA`, `LAST_THIRD`), and `start` and `end` in epoch milliseconds, the time running from the first up to and not including the second. Any moment can be asked about, a day months back as well as today. A prayer's time here is the whole of it: a point chosen inside Asr's or Isha's time, the end of the preferred time say, doesn't end it, since a prayer said after that point is still Asr or Isha; only the choice that takes midnight as the end of Isha's time itself does. In the last third of the night, where Isha's time and the night prayer's both hold the moment, Isha is given. There is no row from sunrise to Duha, in the ten minutes kept clear before Dhuhr, after an Isha that ends at midnight until the last third, with no place set, or for an address that isn't one of these, and nothing is thrown. The times give away roughly where the phone is, so only an app signed with the same certificate as Prayer Times is answered, and any other gets no row; the app checks that itself and doesn't declare a permission for it, which an app installed before Prayer Times would never be given. Nothing can be written through it. Not tried between two apps on a phone yet.

## The qibla

The **Qibla** page has a dial. The direction the top of the phone points is at the dial's top, under a fixed mark. North, east, south and west are lettered inside a ring of ticks five degrees apart. The qibla is a filled marker on the rim, with a needle from the middle towards it. The sun and the moon sit on the rim where they are in the sky, while they are above the horizon. Under the dial the page gives the qibla in figures: its degrees from true north, the nearest of the eight points of the compass, and the distance to the Kaaba.

**With the phone's compass** the dial turns as the phone does. Hold the phone flat and turn: the page says **Turn right 62°** or **Turn left 38°**, and when the top of the phone is within three degrees of the qibla it says **Facing the qibla**, the dial takes the accent colour and the phone gives one short buzz. Once facing it, the phone stays so until it is more than six degrees off, so a hand that shakes a little doesn't flicker it. Held upright, where its top points at the sky, the phone goes by the way its back faces. The sun and the moon on the rim are a check: if the sun on the dial is not in line with the sun in the sky, the compass is off. When the phone says its magnet is unsure, the page asks for the phone to be moved in a figure of eight, away from metal. The compass is read only while the page is showing.

**Without a compass**, which many low-priced phones lack, or when **Sun and moon** is chosen on the switch over the dial, the dial is drawn with the qibla at its top and doesn't turn. The page says how far the sun is to the right or the left of the qibla, or the moon when the sun is down. Lay the phone flat and turn with it until the sun on the dial is in line with the sun in the sky; the top of the phone then points to the qibla. When neither is up the page says so.

**How it is worked out.** The qibla is the direction of the shortest way over the globe to the Kaaba (21.4225° N, 39.8262° E), counted from true north. The phone's compass goes by magnetic north, so its reading is turned by the difference between the two for the place, which Android's model of the earth's field gives. The sun's and the moon's places come from the same low-precision formulas as the times and the moon's phase: the sun to about a hundredth of a degree, the moon to about half a degree. The location is the one set for the times. The tests check the qibla against values worked a second way for Beirut, London, New York, Jakarta, Cape Town and Medina, the sun against the day's own sunrise, sunset and noon, and the moon against an eclipse of the sun and one of the moon.

## Dar al-Fatwa, Lebanon

The **Dar al-Fatwa, Lebanon** method follows Lebanon's official Sunni timetable, and is the one the app starts with. It is worked out from the sun for your own coordinates, with nothing downloaded, so it holds for any place in Lebanon and works offline.

| Time | Rule |
|---|---|
| Fajr | Sun 19.5° below the horizon, less 1 minute |
| Dhuhr | Solar noon |
| Asr | Standard (shadow as long as the object, on top of its noon shadow); the Asr setting is yours to change |
| Maghrib | Sunset plus 5 minutes |
| Isha | Sun 17.5° below the horizon, plus 1 minute |

**How far it has been checked: one day.** For Beirut on 25 Nov 2026 the published times were Fajr 4:43, sunrise 6:19, Dhuhr 11:24, Asr 2:11, Maghrib 4:35, Isha 5:56. The app gives the same six, and a test holds it to them. The angles and the 5 minutes come from a comparison of the published times with solar calculations. The 1 minute on Fajr and on Isha was added because the angles alone give 4:44 and 5:55 on that day; quarter-degree larger angles (19.75° and 17.75°) would fit that day equally well and differ by under a minute across the year. Dar al-Fatwa's own site could not be read from here (it turns away automated visitors), so other seasons are not checked, and neither is whether the 5 minutes at Maghrib is the same all year. If a time is off against the printed timetable, the per-prayer adjustments correct it; a few official days from other months would settle the rule.

## Project layout

```
fajr-alarm/
├── core/   Pure Kotlin/JVM: prayer-time astronomy, alarm planning, the year's rows, the qibla and the sky, sink check logic (unit-tested)
└── app/    Android app (Kotlin, Jetpack Compose, Material 3)
    ├── alarm/  AlarmScheduler (AlarmManager.setAlarmClock), receivers, ringing service
    ├── data/   SharedPreferences settings, one-shot location, the times another app can ask for
    ├── prayer/ The wake-up at each time of the day, its notification, the lock screen notification
    ├── widget/ The home screen widget
    ├── detect/ On-phone sink detector (LiteRT + bundled model in assets/)
    └── ui/     Settings screen, lock-screen alarm screen, theme
```

## Build & install

Requirements: Android Studio (Ladybug or newer) or the Android SDK with platform 35, and JDK 17+.

```bash
cd apps/fajr-alarm
./gradlew :core:test          # prayer-time unit tests (no Android SDK needed)
./gradlew :app:testDebugUnitTest  # opens the screens in Arabic and English, pictures in app/build/screens; also the sink mission, the prayer notifications and widgets, and the update's background service
./gradlew :app:assembleDebug  # → app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/debug/app-debug.apk
```

The APKs are built for 64-bit ARM phones only (`arm64-v8a`), which keeps the detection runtime
to one copy. Remove the `abiFilters` line in `app/build.gradle.kts` to build for every phone.

Or open `apps/fajr-alarm/` in Android Studio and press Run. Min Android version: 8.0 (API 26).

## Languages

The app shows Arabic when the phone's language is Arabic and English otherwise. There is no
language setting in the app: change the phone's language, or on Android 13 and later set
the app's own language under the phone's **Settings → Apps → Prayer Times → Language**.

- In Arabic the screens run right to left, and times, dates and numbers use the digits
  the phone uses for its region (٤:٣٣ in most Arab countries, 4:33 in others).
  Coordinates and the sum stay in 0-9 digits, left to right.
- All text is in `app/src/main/res/values/strings.xml` (English) and
  `values-ar/strings.xml` (Arabic). To add a language, copy the English file into
  `values-<language code>/` and translate it.

## Updates

The app updates itself from this repo. Each time it opens it looks for a newer build, and
a pop-up offers it with an **Update** button when there is one. **Later** closes the pop-up
for now. The version and a **Check for updates** button, which brings the pop-up back, are
at the bottom of the main screen.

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
- The first update asks you to allow the app to install apps, and to confirm. On Android 12
  and later, updates after that install without asking again.
- The app closes when the update is installed; open it again afterwards.
- It won't update while the alarm is ringing, and the next alarm is queued again right
  after an update.
- Publishing a build: see [Updates](../../README.md#updates) in the repo's README.

## Permissions and why

| Permission | Why |
|---|---|
| `USE_EXACT_ALARM` / `SCHEDULE_EXACT_ALARM` | Ring at the exact minute, even in Doze. Also moves the widgets and the lock screen countdown on at each prayer time |
| `POST_NOTIFICATIONS` | The ringing notification, a prayer time's notification, the lock screen countdown, and an update's download progress (Android 13+) |
| `USE_FULL_SCREEN_INTENT` | Show the alarm over the lock screen |
| `SYSTEM_ALERT_WINDOW` (Display over other apps) | Open the alarm screen by itself. Android only opens a full-screen alarm when the screen is off or locked, and some phones not even then; without this you'd get just a notification and have to open the app |
| `FOREGROUND_SERVICE(_MEDIA_PLAYBACK)` | Keep playing the alarm sound |
| `FOREGROUND_SERVICE_DATA_SYNC` | Keep an update downloading when the screen turns off |
| `RECEIVE_BOOT_COMPLETED` | Re-queue the alarm after a restart |
| `ACCESS_COARSE_LOCATION` | Optional; you can type coordinates instead |
| `CAMERA` | Sink mission (optional) |
| `WAKE_LOCK`, `VIBRATE` | Ringing. `WAKE_LOCK` also keeps the phone awake while an update downloads |
| `INTERNET` | Only to check for and download the app's own updates |
| `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION` | Installing those updates |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | One-tap fix when battery optimisation could put the alarm to sleep |

The app shows a banner, on the main screen and on the sink test screen, if notifications, exact alarms
or full-screen alarms are blocked, display over other apps is off, or battery optimisation is on, with a button that opens the
right settings page. On Samsung phones it also reminds you once to add the app to
**Never sleeping apps**, since apps can't check that list. Other brands (Xiaomi, Huawei, Oppo)
have similar autostart and background switches in the app's system settings.

## Accuracy

Times come from the standard solar-position formulas. The tests check Fajr and sunrise against
independently computed values (the `astral` library) for London, New York, Makkah and Sydney,
within 2 minutes, and Dhuhr, Asr, Maghrib and Isha against NOAA's solar equations worked
separately for the same places. They also cover a zone far from its longitude (Kiritimati,
UTC+14) and polar day. Local mosque timetables often add a few minutes of caution. Use "Fajr
adjustment" and the ones under it to match yours. Times are shown with the seconds dropped,
not rounded, as the Dar al-Fatwa check day needs.
