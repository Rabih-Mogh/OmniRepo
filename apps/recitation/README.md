# Tilawah

Tilawah (تلاوة, the reciting of the Quran) is an Android app for reading the Quran word by
word and following a recitation of it. It was called Recitation until 1.108: its folder here,
its package (`app.recitation`) and the address it looks for updates at keep that name, so
the app already on a phone updates in place and keeps what it has.
Every surah can be opened and read, each word with its meaning underneath. Give the app a
YouTube playlist of a recitation and it downloads the sound only, works out when each word
is recited, and plays along: the block of the word being recited is filled and
is kept at the middle of the page, and the letter being uttered is lit in amber,
the light walking from letter to letter and across from one word to the next.

The app is in English and Arabic, following the phone's language. It is made for readers
whose first language is Arabic and whose second is English, so wherever the two stand
together the Arabic comes first, each the way its page runs: in English a surah's row
reads number, Arabic name, then its Latin spelling and meaning at the far side, and a
surah named in a line of text is "الفاتحة · Al-Fatihah"; in Arabic the Arabic name stands
alone or first. In the reader, in English, the Latin spelling under the Arabic name has
the surah's number before it ("1 · Al-Fatihah").

The app's icon is a closed mushaf standing on a crossed wooden stand under a pointed
arch, on a floor of one colour: teal on near-black, with the cover's star and frame in
amber. All of it is turned 20 degrees and seen from 45 degrees above, and drawn large, so
the arch and the floor run out past the icon's edge. Android's themed icons get the same
drawing in one colour.

The look is plain, made to be read at a glance. In light mode it is black on white with
one colour, a deep teal; in dark mode, white on black with a pale mint. It follows the
phone's dark mode unless light or dark is chosen in its menu. Headings are bold, corners
are round and buttons have round ends. The bars at the top and bottom of every screen
are a colour of their own, teal by day and a dark teal by night, so the page stands apart
between them; the player sits on the bottom one. The phone's own status icons are drawn
light on the top bar. Its three navigation buttons stand on the bottom bar where a screen
has one: the bar's colour runs on down under them and they are drawn light (`BottomBand`
in `ui/Theme.kt`; on a screen with no bottom bar they stand on the page, dark by day).
Until 1.142 the bar stopped above the buttons, which were drawn light all the same, so
by day they stood white on the white page. With the phone on its side the buttons are
put away; when the phone shows them there all the same, they stand at the side on the
strip that has the bars' colour and are drawn light on every screen (`MainActivity`). Surah names are written in the calligraphy of the Madinah mushaf's
own surah headings once that has been fetched, and in the mushaf's text font until then. In the list of surahs each
number is large and plain, the rows are tall, and a faint line with the same margin at
either end parts them. A surah that has a recitation downloaded (at least one recording
whose sound is on the phone) is told apart by its number: in teal, with small bars of
sound under it, where the others are grey. Until one of its recordings has been listened
to the end, another mark stands in place of the bars: the picture of the work in its ring
while the surah is being worked on, an hourglass while it waits its turn, and the first
bars followed by dots when the listening was left off part-way.

That is what the app has done with a surah. What the reader has done with it is a mark of
its own at the far end of its row (`SurahMark` in `ui/Khatma.kt`): a flower of two rings,
read as a chart that goes round is. The outer ring is the listening: eight petals that
turn gold from the top round, clockwise, as far as the surah's verses have been heard, all
eight when all have. The inner ring is the completing: an arc that grows the same way as
the surah is recited to the phone, and closes into a ring with the dot in it once every
verse has been recited, or the reader has marked the surah recited by hand; and the petals
are all gold as well for a surah marked heard by hand. What isn't
gold yet is in faint line. A surah nothing has been done with has no mark. (In 1.118 the
mark was the eight-pointed star filling from its foot, with a ring and a dot at its heart:
how far the listening had got was hard to read off it.) A long press on a surah brings up where it stands (verses heard,
verses recited), two marks to put on by hand, **Mark as heard** for one listened to away
from the phone and **Mark as recited** for one read or recited away from it,
**Clear this surah's marks** (asked for twice, since it can't be put back), and what the
marks mean. The two marks are apart, as the listening and the reciting are: a surah
marked heard counts with those heard to their end, every verse of it as heard, and says
nothing of reciting it; either is taken off again in the same place, and a surah heard to
its end on the phone, or said in full to it, has no such mark to put on. The recited
mark closes the inner ring and turns no petal gold, and its button, like the two lines of
the legend that are about reciting, shows the flower that way. (Until 1.141
there was the one, **Mark as completed**, which stood for reciting.) At the head of the list are the khatma on one line (which it is, a bar of it, then how many surahs
are heard to their end and how many completed; a tap goes to the whole of it on Progress)
and filters, each with how many surahs it holds: all, not begun, begun, heard, completed.
A count of none is not written as a figure: the line says "4 heard" where none is completed and
"Nothing heard yet" where there is neither, and a filter that holds no surah has its name only, faint
(it can still be chosen). In Arabic a nought is a dot, and beside the dot that parts the two counts it
read as one more of them. (Until 1.169 the line stood in a box of its own with the bar under the
words, and noughts were written.) Under the khatma's line is the way to the last place listened to in it,
**Last heard** with the surah and the verse: a tap opens that surah at that verse, with its recitation
ready to go on from there. It is the verse heard most recently in this khatma, of whichever surah,
and the playback service keeps it as it counts what is heard, so it has moved on with a recitation
that went on from surah to surah with the app off the screen, where the card for carrying on, which
the surah's page keeps, has not. The same button is in the khatma's card on Progress. Nothing heard
in the khatma yet, and there is no such line; a surah's marks cleared, and a place in it is no place
any more. (`Listening.last` and `lastHeard` in `data/Stats.kt`, `LastHeard` in `ui/Khatma.kt`. What
1.174 and earlier kept says which verses were heard but not which was heard last: until a verse is
heard in 1.175 the place is told from where a recitation was last left, if anything of that surah
has been heard in this khatma.)

The marks belong to the khatma the reader is in. **Start a new khatma**, on the Progress
tab, clears them on all 114 surahs and begins the next: the days listened and recited on,
and so the run of days, the time listened, pins, collections and recordings are kept, and
the khatma left goes under the new one as it stood, with its dates and counts. It is
asked before it is done, and says so if the khatma being left isn't whole; when one is
whole (every surah heard to its end, or every one completed) the card says so and the
button is filled. What 1.117 and earlier kept is the first khatma. Until then the app
kept only how many verses were recited each day, not which: a verse recited to the phone
is now one more of its surah said (not one recited for an exercise on a single rule)
(`Listening`, `SurahProgress`, `Khatma` and `Stats.newKhatma` in `data/Stats.kt`).

The tab showing, at the
bottom of the first screen, has its icon in a soft pill, lighter than the bar, and its name in bold; the others are faint.
(Until 1.118 it had a short line at the top edge of the bar, which was easy to miss.)
A verse's number has an olive bough round it: the number in a fine ring, and one bough that
comes out from behind it, low on the right, goes once round by the left and over the top,
and draws away as it goes, so that its tip stands free. It is grown the way the boughs
behind a surah's name are (a stem that tapers, leaves in near-opposite pairs of which no
two are alike, some showing their paler side, young leaves at the tip, three olives
hanging from it), with another bough out of focus behind it and a soft shade under its
leaves; each verse's bough is its own, grown from the verse's number. Until something has
been done with the verse in this khatma the bough is a ghost of itself, in the very mist of
the title's boughs. Its leaves come up in a soft gold once the verse has been heard through in this
khatma (or its surah marked heard by hand); its olives, and the ring, once it has been recited through to the phone (or its surah marked
recited by hand); a new khatma makes it all mist again. The ring is a little wider for a
number of three figures, which is set a little smaller, and the number grows only a little
with the reader's text size (three figures not at all), so it never leaves its ring. One
who cannot see it is told "Heard in this khatma", "Recited in this
khatma" or both, after "Verse 12". The same bough is beside a verse found by searching;
the list of marks in Progress and in a surah's sheet has a line saying what its gold
means. (Until 1.131 it was a wreath of two sprigs of four leaves, one up each side of a
ring: the left gold for hearing, the right for reciting, each a faint outline until then.)
(`VerseBough` in `ui/VerseBough.kt` grows it and `VerseNumber` in `ui/Ornaments.kt` draws it; the surah's verses come to the page as
`LocalKhatmaVerses`, from `Listening.verses(surah)` in `ui/Khatma.kt`. Until 1.125 the
number sat in the flower the run of days is drawn with, an eight-pointed star with a petal
between each two of its points, which three figures crowded and which said nothing of the
verse; until 1.118 in the star alone. The star, `StarNumber`, still numbers a lesson's
steps.) A verse's words are laid out as blocks that share the verse's whole width between
them, touching one another and stopping a small margin short of the screen's edges; the
block of the word being recited, its meaning included, is filled in the app's colour,
with no line round it; on a verse's first and last rows the fill reaches the rules above
and below the verse. A meaning too long for one line goes onto a second, and the block is
as tall as both: the meaning is kept no wider than 132 dp (196 dp when it is over 48
characters) by `noWiderThan` in `ui/ReaderScreen.kt`, which gives that same width when
`WordBlocks` asks how tall the block has to be. (Until 1.142 the width was kept with
`widthIn`, which answers that question for the whole width of the block, so a meaning
that had to go onto a second line was given the height of one and the second line was
cut off: «ٱلْقَيُّومُ» in Ali 'Imran 3:2 read "the Sustainer of all that" with "exists"
gone, and the same was so of an Arabic meaning on two lines. Of 1,099 words in 62 verses,
on a screen 384 dp wide, 5 were cut so at the usual sizes and 29 with the phone's font
size at 1.3.) The meanings themselves are shown as Quran.com gives them, a part of a
phrase under each word, "breast" for «صَدْر» included. Where it gives a phrase's meaning
whole to each of two neighbouring words, the two stand in one block with the meaning
once, centred under them both: «مِن دُونِهِۦٓ» over one "besides Him" in Al-Kahf 18:14,
«يَـٰبَنِىٓ ءَادَمَ» over one "O Children of Adam" in Ya-Sin 36:60. `phrases` in
`ui/ReaderScreen.kt` finds them (neighbours whose meanings are the same to the letter and
have a letter in them, so the Arabic meanings' "…" joins nothing) and `PhraseBlock` lays
them out as one of the verse's blocks, so the pair is never parted onto two of the verse's
rows; each word is still its own block inside it, to light, to hold and to mark, and a tap
on the meaning is a tap on the word above it. While either word is recited the meaning's
row is filled from one end of the block to the other and the meaning is in the app's
colour, and above it only the word being recited is filled, so the light moves from the
one word to the other over a meaning that stays lit and is never cut in two by the fill;
the colour of something to go over stays on its word and stops above the meaning. Two words too wide to stand side by side, as
long ones are at the largest sizes of text, go one under the other in the block with the
meaning under the second. (Until 1.150 the meaning was written under each, which read as
two words that each mean the whole. Of 12,278 words in surahs 1, 2, 3, 18, 36, 67 and 112
it was so 38 times, always of two words and all of them in Al-Kahf and Ya-Sin.) The words of the verse recited before it keep a soft glow round
their letters until the verse is over, teal on the white page and amber on the black;
they are not made paler, and the colours of the rules on them stay as they are.

## How it works

The band at the top of the first screen has the app's name ("Tilawah" in English,
«التلاوة» in Arabic) between the menu button, at the side reading starts from, and the run
of days and the search button at the far end:

- **The menu** (three lines, before the app's name) opens a panel that stands beside the
  page: the whole page slides aside by the panel's width and the panel comes in behind it
  from the screen's edge. Its cross, a touch on what is left of the page, or Back closes
  it (`SidePanel` in `ui/SidePanel.kt`). The first screen is kept as it was left while a surah
  or anything else is open over it: coming back, its list is where it was, with the same
  filter. (Until 1.171 it came back at the top of the list of surahs.) (In 1.116 and 1.117 it was the sliders at the far
  end, which opened a page of its own; the button is back where it was and the panel
  pushes the page again.) It holds what belongs to the whole app: a switch between light and dark (or **Auto**,
  which follows the phone, as the app does until one is chosen), what every surah's
  **page** is made of (its script, the language of the words' meanings, the translation
  and the exegesis: see [What the page is made of](#what-the-page-is-made-of-script-word-meanings-translation-exegesis)),
  and the app's version with **Check for updates**. What is turned to while reading
  (meanings, text size, the tajweed colours) is in a surah's own menu, which has the
  page's four choices too. Under the version, **Copy a report** copies what the app
  knows about how it is running on this phone: the phone's model and Android version,
  the room left on it, the speech model and engine, how many recordings are ready, queued
  or failed and why, the state of the background work, and the last lines of a small
  journal the background work keeps (when it started and stopped, what went wrong, how
  fast each ten minutes of recitation was listened to). It is for pasting to whoever is
  looking into a problem, and goes nowhere unless it is pasted somewhere.
- **The verse of the day** stands at the head of the menu, under the app's opening line:
  the verse as the Madinah mushaf writes it, its translation as the reader has chosen it,
  and under them the surah it is from, in the calligraphy of the surahs' names, with its
  place ("Al-Baqarah 2:153"; in Arabic the calligraphy and the verse's number). A tap on
  the verse opens it in its surah; the play button recites on from it, and is there only
  where a recitation of that surah is on the phone and lined up; the graduation cap opens
  its explanation. Once any of the three has been done that day a gilded tick stands
  beside the heading, and not before: gold is for what the reader did (`VerseOfTheDay`
  in `ui/VerseOfDay.kt`).
  - **The app chooses the verse itself**, by the date, from its own list of 180 verses
    (`data/DailyVerse.kt`), so it is the same verse on every phone and needs no
    connection to know which. Quran.com has a verse of the day on its own pages and
    offers apps only a verse at random. The list is of verses of 25 words at most that
    stand on their own: a supplication, a promise, a command, a reminder. A verse that is
    the middle of a sentence, a ruling, or needs the verses round it is left out. Each
    place was looked up at Quran.com when the list was made. From one day to the next
    the list is stepped through 73 places at a time, which shares no factor with 180:
    every verse has its day before any comes round again, and two days running are
    never from one surah.
  - Only the verses' places are in the app. The words and the translation are read from
    the surah, which the app fetches and keeps like any other; until it has, the menu
    has no verse of the day, and the widget says its words are on their way.
  - **It can be put on the home screen.** The app has a second widget, "Verse of the
    day", in the phone's list of widgets, four cells by two as it is placed: the heading,
    the verse, its translation, and the surah's name with the verse's place. The verse
    is drawn in the mushaf's font at one of six sizes (26 to 16 sp): the largest that
    leaves room under it for the whole of its translation. What the room won't hold
    goes in this order: the end of the translation, down to two lines of it; then the
    translation; then the heading; and only when the verse alone doesn't fit at its
    smallest size is the verse itself cut short. One row high it is one line of the
    verse with its place beside it, the place only where it leaves the verse 110 dp.
    A tap opens the app at the verse, which counts as having opened it. It is in the
    colours of the app's top bar, light or dark as the app is set, and is drawn again
    when the app is opened, at the start of each day, when the clock, its zone or the
    phone's language changes, and every six hours besides (`widget/VerseWidget.kt`).
    Where the verse's surah isn't on the phone yet the widget says so under the
    verse's place and asks Quran.com for it there and then. Like the other widget it
    has been drawn and tested on the Mac only, not yet placed on a phone's home screen.
- **Search** turns the band into a search box. It finds a surah by its number or part of
  its name (Arabic or Latin letters, or what the name means), a verse by its numbers
  ("2:255", "kahf 10", "البقرة ٢٥٥"), and verses by their words: Arabic letters are
  looked for in the verses however they are vowelled or spelt, anything else in the
  translation. Words are searched in the surahs already on the phone. Tapping a result
  opens the surah, at the verse found.

Below it are five tabs, at the bottom: Quran, Adhkar, Saved, Practise and Progress. (In
1.116 to 1.118 there were four, and what was saved was a third list of the Quran's page.)

**Quran** has two lists, on one rounded track at its top with the one showing filled in the
app's colour: **Surahs** and **Playlists** (where the Quran's recitations come from, see
below). (Until 1.118 they were words with a line under the one showing.) The adhkar are
never among them: they have their own tab. **Saved** is the pins, the verses saved for
later and the collections (see [Pins and collections](#pins-and-collections)). Surahs lists the 114 surahs, under a card, **Continue reading**, for the place where the last
recitation was left: the surah's name, the verse's number and the verse's own words on one line. A tap
on the card opens the surah there; the round play button on it opens the surah and recites on from
there. (Until 1.169 the card was a sentence, "Last read: …", with a **Move to last read** button.)
Tap a surah to read it, whether or not a recitation of it has
been downloaded; a play mark shows the ones that have. The bar at the bottom of a surah
says how its recitation stands (none in the playlists, not downloaded, downloading,
ready) and has the button for the next step. The words are fetched from Quran.com the
first time a surah is opened, and the app fetches the rest quietly while it is open, so
the whole Quran ends up readable without a connection.

**Adhkar** is the morning adhkar's own page (see [The morning adhkar](#the-morning-adhkar)):
their name with a **Read** button, and under it the adhkar themselves, each by how it
begins, under how many times it is said and where it is reported. A press on one opens
the page at it.

**Practise** is where the reader's own voice comes in: **Recite and be corrected** (see
[Reciting to the phone](#reciting-to-the-phone)) and **Train your voice** (see
[Training the voice](#training-the-voice)).

**The days in a row that counted are an ornament that is gilded.** A day counts once a
verse has been recited to the phone on it, or a minute listened to. (At first only
listening counted, so the habit the app rewarded was hearing, not reciting.) Until 1.109
the run was a plant, as any habit app might draw; it is now drawn from what only a mushaf
has, its illumination, which is called gilding (تذهيب). The ornament is the calligrapher's
dot before the first day and has a band round it on the first; at three days it is the
eight-pointed star the app writes a lesson's step number in; petals stand between the star's
points at a week, buds on its points at a fortnight, and a pearl beyond each bud at a
month. Every part stands clear of the others, with the page showing between them. (Until
1.117 the petals ran under the star: gilded, they and the star were one gold lump held
apart only by a thin line, and not gilded their outlines crossed the star's.) On a day
that counts it is gilded: every part gold, and the dot at its heart in the app's teal.
Until then it is its outline alone, in grey, and no line crosses another; a day missed,
and it is the dot again. Gold
is used for nothing else on that card, so it always means something the reader did. It
stands small in the first screen's top bar with the number of days (as its shapes alone,
gold or dim: outlines would not show at that size), and a tap opens the whole of it: what today still asks
for, the longest run so far, how many verses were recited today, and the last seven days,
each marked as a verse's end is: a gilded star if it counted, with the dot at its heart if
its target of verses was recited, and the same star not gilded, its outline alone, if it
didn't: a day missed in grey, and today, which can still be gilded, heavier and in the
app's colour. (Until 1.117 both were rings, so a missed day looked like a day with nothing
to say.) The same card heads the Stats
tab (`Shamsa`, `drawShamsa` and `drawDayMark` in `ui/Streak.kt`).

**The ornament can be put on the home screen.** The app has a widget, "Days in a row", in
the phone's list of widgets: the ornament, the number of days, and under them the last
seven days marked as on the card. Made wide, it also says whether today counts yet. Made
one row high and three cells or more across (from 180 dp), it is the ornament, the number
and the seven days side by side, the days drawn smaller where the row is short of room;
one row high and narrower than that, it is the ornament beside the number. (Until 1.117 a
widget of one row never had the days, however wide.) Wherever the seven days are shown,
each is named under its mark, today's name the brighter: in short ("Mon") where a day has
room for it, and by its letter where it hasn't, as in Arabic, where a day's short name is
the whole word. The week is drawn for the room the widget has, across and down, so nothing
in it is scaled afterwards and its stars are as large as that room lets them be: on a
widget made wide the days stand further apart and their stars are larger, their names a
little larger too; in a short row the days stand closer and their stars are smaller, and
the names stay as large as they were. (Until 1.122 a star was never more than 16 dp,
however large the widget.) A tap opens the app. It is in the colours of the app's top bar, light or dark
as the app is set. It is drawn again when a day begins to count and with every verse
recited, when the app is opened, at the start of each day (by an alarm that doesn't wake
the phone), when the clock, its zone or the phone's language changes, and every six hours
besides (`widget/StreakWidget.kt`). The ornament is drawn by the same code in the app and
in the widget. The widget has been drawn and tested on the
Mac only, not yet placed on a phone's home screen.

**A day has a target of verses to recite.** Five until another is chosen (none, 3, 5, 10
or 20). Every verse recited to the phone counts, wherever it is recited: on the Practise
tab, in an exercise, or down a page. The card shows the day's count against the target
as a bar, and a day whose target was met has the dot at the heart of its star. The
Practise tab opens on a card for today: the same bar, how many verses put right
earlier have come back to be recited again, and how many rules learned are to be done
again (see [Tajweed lessons and exercises](#tajweed-lessons-and-exercises)).
**Target and reminder** on that card sets the target and a daily reminder: a
notification at a chosen time (eight in the evening until changed), shown only on a day
whose target isn't met yet, or that has verses back to go over; with no target, on a day
that doesn't count yet. It is off until turned on, and a tap on it opens the Practise
tab. Android runs it when it suits the phone, so it can come some minutes late
(`prepare/Reminder.kt`).

**Progress** opens with the run of days, and under it the khatma the reader is in
(`KhatmaCard` in `ui/Khatma.kt`): which it is and when it began, how many surahs have been
heard to their end and how many completed, and the whole Quran at a glance, the 114
surahs twelve to a row, each as the reader's mark on it (one nothing has been done with is
a point: in the app's colour where it has a recitation on the phone, faint where not),
with what the marks mean, the button that starts a new khatma, and the khatmas before.
Under it the tab shows what has been listened to: the time today, over the last seven days (as
bars, a day each) and in all; how many verses were recited to the phone today, over the
seven days and in all, and in how many of the week's there was nothing to correct;
how many days in a row; how many of the Quran's 6,236
verses, and how many whole surahs, have been heard at least once; how many recordings are
ready and how long they run; what is saved; and the room the app's files take on the
phone. Listening is counted whenever a recitation plays: with its surah on show, on another
screen of the app, and with the app off the screen or the phone locked, for every surah the
recitation goes on to. The playback service counts it, not the surah's page (`CountHeard`
in `player`), so there need be no screen there. (Until 1.172 the page counted it, and only
while it was on show: a surah the recitation went on to with the app off the screen was not
counted until the app was opened, and nothing was counted from another screen of the app.)
The time counted is the time sound was coming out. A verse is
marked only after the fact, and only if it happened. It is heard once the recitation has
played through it unbroken, from its first word to its end (where the next verse begins):
a verse the recitation was only in, one begun in the middle, one left before its end and
one jumped over are not heard. Pausing and going on from the same place doesn't break it;
going on from anywhere else begins again there. (`PlayedThrough` in `core`: the player is
asked where it is four times a second, so each end of a verse has 0.6 s to spare.) A
surah's last verse has no verse after it to end at: it is heard once its last sound has
begun, or when the recording runs out, which the player says the moment it happens,
whether it then stops, goes back to say the surah again, or goes on to the next recording.
(Until 1.171 the last verse was marked only if the player happened to be asked where it
was in the recording's last moments, and a surah listened to its end was left one verse
short.) And a
verse is recited once it has been said through to the phone: its words may have been
corrected, but a verse with a word left unsaid counts toward the day's verses and is not
marked as one of its surah recited. (Until 1.134 a verse was marked heard as soon as the
recitation was in it, every four seconds, and marked recited whatever was said of it.)
What was marked before stays as it is. It is kept in a file on the phone and nowhere else.

**Playlists**, on the Quran's page, is where its recitations come from. It is headed by
how many playlists there are, how many recordings and how much recitation they hold, and
has a button that floats over the list for adding one (with none yet, the page says what
a playlist is for and offers the same button):

1. **Add a playlist.** Paste a YouTube or YouTube Music playlist link, or use **Share** in
   YouTube and pick Tilawah. One surah per video is expected. The app reads which surah
   each video is from its title ("سورة البقرة", "Surah Al-Baqarah", "002 | …"); **Choose
   surah** in a recording's menu corrects it.
   - A playlist shows as a card: a tile (which holds the picture of the work while one
     of its recordings is being worked on), its title, its channel and how much
     recitation it holds; a round button that opens its first recording that can be
     played, or, while none can, asks for the ones that haven't been; one line cut in
     the shares of its recordings that are ready, wait their turn, couldn't be got ready
     or haven't been asked for; and the same in words ("2 of 7 ready", "2 waiting",
     "1 failed"). The ⋮ at the card's end, or a long press on the card, has **Remove
     playlist**: asked about first, by the playlist's name, since everything downloaded
     for it goes from the phone with it. Any playlist goes this way, one of adhkar
     included. (Until 1.141 a playlist could only be removed from its own page.)
   - Opened, it is headed by a card with how many are ready of how many, how much
     recitation that is, the same line, and **Get all … ready**. Under it a row chooses
     which recordings show: all, those ready, those waiting, or those with something to
     put right (an error, no surah chosen, or a recording that doesn't sound like its surah).
   - Each recording is a card: the surah's number on a tile in the colour of how it
     stands (the app's colour once it can be played, grey before, red when something is
     wrong) with the mark under it for where its recitation stands; the surah's name in
     calligraphy; the recording's own title; how it stands in a word ("Ready",
     "Waiting", or how far the work on it has got) and how long it is; a round button
     for the one thing to do next; and a menu. What went wrong is said in full.
   - What the app is doing is on a card at the top of these pages, in pictures and in
     words.
2. **Get recordings ready.** For each recording the app:
   - downloads the sound (not the video);
   - fetches the surah's words, each word's meaning, and the verse translation;
   - has a speech model listen to the recording on the phone, when it is opened;
   - lines the surah's words up with what the model heard.

   The downloading runs in the background with its progress in a notification, and the
   rest of the app stays usable meanwhile. Listening is the heavy step: while it goes on
   it keeps the phone's processor busy. So it is done live, for the recording being read
   along with, and not for whatever else is on the phone:
   - **A recording is listened to when it is opened, from where it is played.** The model
     hears a recitation several times faster than it is recited, so it keeps ahead of the
     reader: the words light up as they are reached, and the listening goes on to the end
     of that recording for as long as it stays open. Left unfinished, it is taken up from
     where it stopped the next time it is opened. **It begins while the sound is still
     arriving**: a recording opened before its download is done is listened to as it
     comes in, and once it is all there the listening carries on over the whole of it
     (what it heard as it arrived is not heard twice). If a sound can't be read before it
     is whole, nothing is lost: it is listened to once it is.
   - **Nothing is listened to by itself.** The recordings that are merely on the phone are
     not worked through in the background, with the app open or closed, and there is no
     run while the phone charges. Earlier versions did both; a recording they had put in
     line and not got to is in no line now, and is listened to when it is opened. A
     recording is still listened to without being open when it is asked for by name:
     **Listen again**, and **Listen again to some verses…**, in its menu.
   - **The listening goes on only while the app is on the screen.** Closed, or left for
     more than ten seconds, it stops at the end of the ten seconds of sound it is at and
     keeps what it has heard; the sounds still to come go on downloading, which costs the
     phone next to nothing, and then the work ends.
   - **It gives way to everything else.** The engine runs at a low priority, one step
     above Android's own for background work, so the screen, the playing and any other
     app get the processor first; it uses at most half the phone's cores, and fewer
     unless more are clearly faster; and it holds still while the reader recites to the
     phone, so that the checking of their recitation has the engine to itself.
   - **A recording can be played as soon as its sound is on the phone.** It has a play
     button from then on, whether or not it has been listened to: playing it is what has
     it listened to. Words light up as far as the listening has got; the player says how
     far. Past that point the recitation
     plays and the words are there to read, but none is lit until the listening catches
     up. Holding a word, or **Next verse**, jumps only to words that have been placed.
   - **The sounds are downloaded beside the listening, not in its way.** Downloading
     takes the connection and hardly any of the phone's strength; listening takes all of
     that strength and no connection. So the sounds are fetched one after another, with
     a short while between them so YouTube isn't asked for too much at once, while the
     open recording is listened to. The status card shows both: the listening, and under
     it the surah whose sound is being downloaded; each has its own ring on its row in
     the lists.
   - The recording that is open goes first: its sound is fetched ahead of the one being
     downloaded.
   - **Pause** stops the work where it is and keeps what was fetched; **Resume** carries
     on from there, also after the app was closed.
   - **Cancel** empties the queue. The cross on a recording takes just that one out.
   - What the app is at is shown in pictures, not told in words. Each kind of work has
     its own icon (an arrow for the sound being downloaded, a book for the verses, an ear
     for the listening, bars over words for the matching; and, only while the app is
     first being set up, a chip for the speech model, a cog for the engine and sliders
     for the trial of the fastest way to run it), and so has
     each way of waiting (an hourglass for a turn, a pause mark, a struck-through cloud
     for no connection, a struck-through circle for YouTube refusing). A ring round the
     icon fills as the work goes; work that can't say how far it is has a ring that turns.
     Only what went wrong is put in words.
   - It is in sight on every screen for as long as anything is being done or waited for:
     the icon in its ring, with the number of the surah it is for, stands at the end of
     the top bar, in the lists and in a surah. In a surah it shows only what is being
     done to other surahs: the work on the surah's own recording shows in its player,
     and nothing about other surahs does. Tapping it opens the whole of it, with the
     words for the picture and the buttons to pause or call it off.
   - A card at the top of the playlists, and of a playlist's recordings, shows the same larger: the icon, the surah's number
     and name, the row of a recording's four steps with the one being done marked (the three steps of setting the app up, only while that is being done), the listening's
     speed as a figure, and the pause and cancel buttons. In the list of surahs the surah
     being worked on has the icon under its number, and in a surah the player's line has
     a small mark standing on it at the place being listened to. After a connection problem, or
     a server that answers with an error or with half an answer, the app tries again a
     few times, then shows the error, in the system's own words, on the recording.
   - When YouTube refuses the phone for a while (it was asked too much, or wants proof
     that a person is asking), no recording is marked as failed. The card says so, the
     recordings whose sound is already on the phone are still listened to, and the
     downloads are tried again a quarter of an hour later.
   - A phone whose storage is full is told apart from a bad connection: the recording
     says the storage is full, at once, and before a download that wouldn't fit is begun.
   - What is kept on the phone (the playlists, the pins and collections, the listening
     figures, each recording's word timings, each surah's words) is written whole or not
     at all, so closing the app or losing power in the middle of a save leaves the last
     good copy. A half-finished download is carried on only with more of the same sound:
     if YouTube offers another for the video, it starts over.
   - Changing a recording's surah, forgetting it or removing its playlist while it is
     being worked on stops that work; a new surah's words are then placed from what was
     already heard.
   - Only fetching needs a connection. The listening runs on the phone, so with no
     connection the recordings that have their sound, their surah's words, the speech
     model and its engine on the phone are still listened to; the others wait for the
     connection to come back and are taken up by themselves when it does.
3. **Read along.** Open a recording that is ready, or its surah from the Quran tab.
   - A surah opens on its title page. Two hairlines run nearly from edge to edge, and
     between them stand its name in
     calligraphy, what the name means, how many verses it has, where it was revealed and
     its place in the order of revelation. Under them comes the basmala drawn as one
     calligraphic piece. (Not for Al-Fatihah, whose first verse is the basmala, nor for
     At-Tawbah, which has none.) The
     title page fills the top half, so the first verse starts at the middle of the page.
   - Behind the title, in the whole of its space, are olive boughs, as a mist of
     themselves: every leaf nearly the one pale tint, a shade off the page, so that they
     are barely there. They are grown, not kept as a picture (`ui/OliveBoughs.kt`): a stem
     that tapers; leaves in near-opposite pairs that get smaller toward the tip, each with
     a rib and a slight bend, some turned to show their paler side; twigs, a few olives,
     sprays of small blossom. Each surah grows its own leaves from its number, so no two
     title pages are quite the same, and a surah's is the same every time. They have
     depth: an echo of each bough larger and out of focus far behind it, another a little
     soft nearer, the bough itself, and nearest two short twigs of larger leaves.
     Where they are set and which way they turn is kept neat, and is the same for every
     surah. A bough's course is one clean arc: it comes in from off the screen, rises, and
     levels to its tip. One comes in from the left and bends over the name; a second, the
     first turned half round, comes in from the right and bends under the name's lines,
     so the two go round the title as a wreath would. Each of those two divides once, late,
     two thirds of the way along it, and so ends in two tips: its side branch leaves it
     going nearly the bough's own way (13° off it) and draws off toward the title in one
     arc, with no leaves on its first stretch, where it is still beside the bough. A bough
     that only fills room has none, and no blossom, so that the boughs themselves are what
     is seen. (Until 1.131 the side branch left the middle of its bough at 48° and stood
     off it.) Wherever the title's space has more room than the
     two boughs take, above the name or below its lines (most below Al-Fatihah's and
     At-Tawbah's, which have no basmala), the same bough is set again for each band of it,
     from the left and the right by turns, each the same distance from the last: the space
     is never made larger for them. A bough's echoes lie exactly behind it, and the two
     nearest twigs stand opposite each other across the title. Behind the title's words
     the boughs are thinned to about a third so that the words are what is read, and they
     die away at the foot of the space, where the verses begin. The adhkar's page has none.
   - The surah's name in the top bar is also the way to another surah: a tap opens the
     list of all of them at the one that is open. Opening another surah doesn't stop a
     recitation that is playing: it carries on, and is given up for the new surah's own
     recording only when play is pressed there.
   - Where a verse's words run out part-way (the listening hasn't got further yet), the
     page never goes back up to the verse's start: the verse is lit whole and the page
     stays, or goes on down to show the rest of it.
   - The top bar gets out of the way. Once the page goes on down the surah, whether a
     finger scrolls it or the recitation carries it, the bar slides up out of sight and
     the verses have its room; the strip behind the phone's status bar stays. It slides
     back when the page is pulled back a little, when the recitation is paused, and at
     the surah's start. While the page follows the recitation, a passage said again
     (which takes the page back a line or two) doesn't bring it back.
   - The app remembers how far each recitation was listened to. Opened again from the
     start, a bar offers **Move to last read** with the verse it had reached.
   - The page follows the recitation and keeps the word being recited at the middle of
     the page, so it is always in the same place for a glance. Where the page is short (a
     phone held on its side) and that would push the line just read off the top, the word
     sits lower instead, so that line stays in view above it.
   - Nothing is drawn under the camera's hole or notch: when the phone is on its side the
     page stops short of it, and the strip beside it takes the bars' colour. The page glides after
     the word rather than jumping, the block's fill and the light fade from one word to the next, and
     a jump to a far part of the surah is made out of sight: the page fades, is moved, and
     comes back drifting the last of the way from the side it travelled. Scrolling by hand
     stops the following until the follow button is tapped: a disc in the app's colour
     with lines of text on it and, beside them, an arrow up or down for the way along the
     page to the word being recited.
   - The recitation doesn't start by itself: it is loaded and waits for **play**.
   - While a recitation plays with its surah on show, the screen stays on: it doesn't dim
     or turn off, so the word can be glanced at without touching the phone. Paused, or
     with the surah left, the phone sleeps as usual.
   - **What to play.** Hold the play button, without moving the finger, and a sheet comes
     up over the page (`ui/PlaySheet.kt`). The same sheet opens from the label at the end of
     the player's row of times, which is always there and says **Whole surah** until something
     is chosen (below), and from **What to play** in the surah's settings; the first time a recording is open, a note over the
     play button says "Hold for verses and repeats", once.
     - **Whole surah** or **Some verses**. For some verses there are two shortcuts for the
       verse the recitation is at, **Only verse 5** and **Verse 5 to the end**, and under
       them a first and a last verse, each set by its number with the verse's opening
       words beside it, or by dragging the two ends of a line.
     - **How many times**: once, 2, 3, 5, 10, or until stopped by hand. Said more than
       once, the player goes back to the first verse by itself each time it reaches the
       end of the last. A whole surah is said over in the same way, from its end.
     - **Stop when the surah ends**, for a whole surah: the playlist's next recording
       doesn't follow. It is kept for every surah until it is turned off. Verses that were
       chosen always stop after their last time, also where they run to the surah's last
       verse: it is they that were asked for, not the next surah.
     - The sheet's button says what it is about to do ("Play verses 3 – 6, 3 times") and
       starts it. Where the recitation is already inside the verses chosen it goes on from
       where it is; otherwise it starts at their first.
     - While it plays, the label in the player says what is being played ("3 – 5 · 2 of
       3"), the play button carries the count (2/3, or ∞), and the verses chosen have a
       faint tint and a line down their edge on the page. A tap on the label changes it;
       the ✕ beside it goes back to the whole surah, once.
     - The label says **Once** only where the surah is said once and the recitation then
       stops: with **Stop when the surah ends** on, or where no recording comes after
       this one in its playlist. A whole surah said once with the playlist's next
       recording after it has no label at all (`ToPlay.worthSaying`), since that is what
       a player does when nothing is asked of it. (Until 1.142 the label said "Once" then
       too, of a recitation that went on into the next surah.)
     - The player itself is told where to stop and how often to go back (`StopAt` in
       `player/PlaybackService.kt`), so it does with the screen off or the app left, too,
       and tells the screen how many times have been said. Pressing play after it has
       stopped at the end starts the same again from its first verse.

     (Until 1.131 this was **Which verses to recite** in the surah's settings only: a
     first and a last verse, said once, three times or until stopped. A whole surah could
     not be said over or stopped at its end, and verses that ran to the surah's end went
     on into the next recording.)
   - Turning the phone on its side, or setting it in a car's cradle, keeps everything as
     it was: the place in the page, the verses chosen, a recitation waiting for a verse
     to be heard.
   - On its side the app has the whole screen: the phone's status bar and its navigation
     buttons are put away, and a swipe in from an edge shows them for a moment. Held
     upright again, they are back.
   - Hold a word, without moving the finger, to recite from it. A tap on a word is a tap on
     its verse: it shows the translation and leaves the recitation where it is, so a finger
     that lands on a word while reading or scrolling moves nothing. (Until 1.131 a tap on a
     word jumped the recitation to it.) The previous-verse and next-verse buttons are either side
     of the play button, each 48 dp across and the play button 56. Beside the three buttons is a thin time
     line, and under it: the time gone and the whole time side by side ("0:12 / 1:14"), then, in
     pictures, what is being done to the recording, and at the end the label of what will be played.
     (Until 1.169 the buttons were 40, 44 and 40 dp, the two times stood at either end of the line,
     and the label was there only once something had been chosen.) Its buttons, and the round one that
     takes up following the recitation again, carry icons only.
   - The player says which surah is being recited, on a row over its time line: the name in the
     mushaf's calligraphy, its number and its name in Latin letters ("1 · Al-Fatihah"; in Arabic the
     number and the calligraphy). The top bar slides away while the page is carried on and the
     player doesn't, so this is where the name can be seen at a glance. The player is no taller for
     it, 72 dp as before: the time line and the row under it are each a little lower. A name too
     long for the row is drawn smaller, to stay whole; only where that isn't enough does the Latin
     spelling end in dots. With the phone on its side, where there is width to spare, the name
     stands in the buttons' own row, between them and the time line, with the verse the recitation
     is at under it ("Verse 4 of 7"). The name only says: the way to another surah or verse is in
     the top bar, which is back as soon as the recitation is paused. (Until 1.169 the name was
     nowhere on the screen while a surah was recited.)
   - A surah's bar has the way back at one end and the surah's name in the middle (see
     [The bar over a surah](#the-bar-over-a-surah)). What belongs to reading a surah is in a
     panel at the page's far side (the right, in English): a finger swept across the page
     toward the other side brings it in after it, pushing the page aside, and a slim handle
     at the middle of that edge shows it is there and opens it at a tap. A sweep back, its
     cross, a touch on what is left of the page, or Back sends it out. (From 1.116 to 1.171
     it was a sheet from the foot of the screen, opened by sliders at the bar's end, with a
     moon or a sun beside them; before 1.116 it was a panel at the side, opened by a
     button.) At its head is light or dark (Auto, Light or Dark; it is the whole app's, and
     in the first screen's menu too), and under that how bright the screen is (see
     [Brightness](#brightness)). Then what to play, reciting to the phone, whether the
     meaning shows under each word, the size of the verses, meanings and translation (70%
     to 200%), and the tajweed colours with their legend. All of these are remembered.
     The script the verses are written in is chosen once for every surah, in the first
     screen's menu (see [Scripts](#scripts)).
   - Tap a verse to see its translation. It closes by itself after long enough to read
     it (6 to 25 seconds, by its length).
   - When a recording ends, the playlist's next prepared one follows.
   - The recitation carries on when the surah, or the app, is left: with the screen off,
     in another app, or after the app is swiped away. Play and pause are in the
     notification and on the lock screen. Next and previous there, on a headset and on a
     car's wheel go by verse, not by recording: next to the following verse (past the
     last, to the next recording), previous to the start of the verse being recited, or
     from there to the verse before. Tapping the notification opens the surah being
     recited. Play pressed on a headset or in a car while the app is closed takes up the
     recitation listened to last, where it was left. Android colours that player from the picture
     it is given, so each surah comes with one in the theme's colours: its name under the
     arch, on the bars' teal by day and their dark teal in dark mode. Inside the app, a bar at the bottom of the
     lists does what the player in the surah does: a thin line along its top for how
     far the recitation has got, previous verse, play or pause, next verse, the surah's
     name large enough to be known at a glance, in calligraphy with its number and its name in Latin
     letters ("2 · Al-Baqarah"), under it the verse being recited, of how many ("Verse 120 of 286"),
     and the time gone of the whole, a cross to stop it, and a tap to go back to its surah. Where the
     bar is too narrow for all of that (a long surah in a recording hours long), how many verses
     there are is left out first, and then the whole time: the line along the bar's top says how
     far the time gone is of the whole. A name too long for the bar is drawn smaller, to stay whole.
     In the list of surahs the row of the surah in the player is lit as the
     verses being recited are in the surah: tinted, with a bar at the edge reading starts from; a
     screen reader is told "Reciting now" or "Recitation paused" on it. (Until 1.169 the name on the
     bar was small and in calligraphy only, the verse stood without how many, and nothing in the
     list said which surah was playing: the bars of sound under a number mean only that a recitation
     of it is on the phone.)

### The morning adhkar

The Adhkar tab has the morning adhkar (أذكار الصباح): the morning chapter of Hisn
al-Muslim, 26 adhkar, 557 words, each with how many times it is said and where it is
reported. They come with the app
(`app/src/main/assets/adhkar_morning.json`, written by `tools/make_adhkar.py`), so they
are read with no connection.

**The text is respelt so that its sounds can be read off it, sounds unchanged.** It is in everyday spelling
with its vowels, which leaves to the reader what the Quran's script writes out, and
`core/Phonemizer.kt` follows what is written. So the tool puts the marks of لا on the
lam and a tanween on the letter before its alif, writes a joining alif as ٱ, gives a
bare consonant the sukun it is read with, writes the small alif of إله، هذا، السموات,
writes ﷺ out (it is said), and puts right nine slips of the source's vowelling
(«الْملْكُ» for «الْمُلْكُ»). A comma is a place the reciter may pause at. The three
surahs among them are in the Quran's script already.

**The adhkar are not verses, and the page does not treat them as verses.** They have no
numbers and no fixed order: a reader says them in whatever order, and so does a reciter.
Each stands under how many times it is said («ثَلَاثُ مَرَّاتٍ», "3 times"), where a verse
has its number, with what can be done with it beside that: pin or keep it, and a menu
to play from it, play it by itself, show where it is reported, copy or share it.

There is no choosing a stretch "from verse to verse" in them.

**No recording goes with them.** Until 1.107 a YouTube video of the adhkar
could be added and the page followed it: each dhikr was found wherever the reciter said
it, the page took his order, what he said again was counted with its dhikr and jumped
over as it played, and a dhikr said in other words was found by its words. On the three
full recordings tried on this project's Mac that found 19 to 24 of the 26 adhkar. It did not
make a recording something to listen along with: a reciter says the adhkar in an order
of his own, some of them again and some not at all, with a programme's jingle, what each
dhikr is worth, and prayers that are not among them said between, and the page could not
be put in his order nor the sound be cut down to the adhkar well enough. Rabih's
judgement on using it was that it was a bad idea, and it was taken out: the finding
(`core/Passages.kt`), the jumping in the player, the page's order by recording, **Add a
video**, and choosing the adhkar as what a recording is. A recording an earlier version
had lined up with the adhkar becomes a recording the app can't name, like any that isn't
a surah, and what was kept of it (its sound, its timings) is deleted. A recording whose
title says it is the morning adhkar is still not taken for a surah it names.

What they are not: checked as the reader recites them (the rules are worked out for the
Quran's script), coloured by rule, or given word meanings and exegesis. Only the
morning adhkar are there.

### Readings other than Hafs

The Quran is recited in ten readings, each handed down by two transmitters: twenty in
all (`core/Riwaya.kt`). Everything in the app that goes by the text is for one of them,
Hafs from ʿAsim: the words on the page, the meanings under them, the rules of tajweed and
their colours, the lessons, and every correction. A recording in another reading is not
turned away: it shares most of its words with Hafs, so it is listened to and its words
are lit like any other, with the light off where the two differ. What the app does about
it is say so, and not teach from it.

**How a recording's reading is known**, the first of these that says anything
(`data/Readings.kt`):

1. **The listener says.** "Its reading", in a recording's menu, offers the twenty and
   "not stated".
2. **A title names it**: the recording's own, or its playlist's ("سورة يوسف برواية ورش عن
   نافع", "Surah Maryam - Warsh"). A transmitter whose name is also an everyday name
   (هشام، خلف، روح، إسحاق، إدريس) counts only where the title says it is a reading
   ("برواية هشام", "خلف عن حمزة"): a reciter may be called so.
3. **It sounds like another reading.** Hafs says every hamza. Warsh moves a hamza's vowel
   on to the letter before it, or turns it into a long vowel, in about one place in
   five. When a recording's words are placed, the hamzas the surah's text has are
   counted, and how many of them were heard as hamzas (`Recital.place`); under nine in
   ten, in a surah with thirty or more, the recording is said to sound unlike Hafs. The
   sound does not say which reading it is: others ease the hamza too.
4. Otherwise nothing says, and it is taken for Hafs, as nearly every recording is.

| Placed by the app's own aligner | Hamzas heard as hamzas |
|---|---|
| Five expert reciters of Hafs, surahs 1, 67 and 78 (14 recordings) | 96% to 100% |
| Abdul Basit, Hafs, surahs 25 and 76 | 99% (248 of 250) |
| al-Husary, Hafs, surahs 25 and 76 | 100% (180 of 180) |
| Abdul Basit, Warsh, surahs 25 and 76 | 79% (168 of 213) |
| Ibrahim al-Dosary, Warsh, surahs 25 and 76 | 78% (169 of 216) |

**What is done with one that isn't Hafs's.** Its row says so ("Warsh", or "Not Hafs?"
where only the sound says), and under it, when it is played, the page says which reading
it is in and that the page's words are Hafs's. It is left out of everything a learner is
taught from: the words heard in a lesson, Spot the rule, Echo the reciter, and the
reciter heard before and beside the reader's own recitation. A Warsh reciter says a ر
light and eases a hamza where Hafs does not: right for Warsh, and a wrong pattern for a
learner of Hafs.

**What it does not do.** It shows no other reading's text, has no rules or lessons for
one, and cannot check a reader reciting in one: such a reader would be corrected at
every place the reading differs from Hafs. The model has a setting for Warsh, which the
app does not use: told that a Warsh recording is Warsh, it wrote the same as when told
it was Hafs on one recording, and all but the same on the other. Only Warsh has been tried; a reading that keeps its
hamzas (Qalun mostly does) will not be told by its sound. A recording placed before this
was added has no count of hamzas until it is listened to again.

### Tajweed

The letters are coloured by the rule of recitation they fall under, and the light that
follows the recitation takes the rule's colour and moves as the rule sounds. **Tajweed
colours** in a surah's menu turns the colours on or off and names each colour's family in
Arabic; **All the rules** under it opens a page that sets out every rule: its Arabic
name (with the same in Latin letters where the app is in English), what it is, and words
from the Quran that show it.

Eight colours, as in the mushafs printed with the rules in colour:

| Colour | Family | Rules | The light, while it is recited |
|---|---|---|---|
| Green | الغُنَّة, 2 counts | النون والميم المشدَّدتان, الإخفاء الحقيقي, الإخفاء الشفوي, الإقلاب, الإدغام بغُنَّة, الإدغام الشفوي | Hums: a small green wave trembles under the letter for as long as the sound is held; where the n or m is merged into the next letter, the wave is hung from it to that letter |
| Deep red | المدّ اللازم, 6 counts | A long vowel before a doubled or stopped letter; the letters some surahs open with | Spreads sideways for as long as the vowel is held; held past two counts, a crest rises under it for each count |
| Orange-red | المدّ الواجب, 4 or 5 counts | المدّ الواجب المتّصل | The same |
| Purple | المدّ الجائز, 2, 4 or 6 counts | المدّ الجائز المنفصل, مدّ الصِّلة الكبرى, المدّ العارض للسكون, مدّ اللِّين | The same |
| Brown | المدّ الطبيعي, 2 counts | المدّ الطبيعي where it is written with a small letter, مدّ الصِّلة الصغرى, مدّ العِوَض | The same |
| Light blue | القلقلة | The echo on a stopped ق ط ب ج د | Lets a ring go as the letter ends, and a fainter one just after it |
| Dark blue | التفخيم | تفخيم الراء, تفخيم لام لفظ الجلالة | A fuller, rounder light |
| Grey | الإدغام وما لا يُلفَظ | الإدغام بغير غُنَّة, إدغام المتماثلَين, المتجانسَين and المتقاربَين, اللام الشمسية, همزة الوصل, ما لا يُلفَظ | No pool of light: the light goes over it without stopping; a letter merged into the next has a grey wave hung from it to that letter |

**A merged letter is grey, and green is where the nose sounds** (`Tajweed.inked` in
`core/Tajweed.kt`), as Quran.com's tajweed mushaf writes them, read off its pages on
2026-12-29:

| Rule | On the page |
|---|---|
| الإدغام بغُنَّة | The merged n or tanween is grey; the letter it is merged into is green |
| الإقلاب | The n or tanween is grey; the small م over it, which is what is said, is green |
| الإدغام الشفوي | The first m is left in the page's ink; the doubled m after it is green |
| الإخفاء, الإخفاء الشفوي | Green on the hidden n, tanween or m itself, which is still said |

Only what the letters are written in changes by this: which rule a letter is under, what
the rules page lists under green, the light while it is recited and what a reader is
corrected on are as they were. Up to 1.173 the merged n and tanween, the turned n and the
first of two m's were green too, so that green said only "the nose, somewhere here".

A letter under no rule is lit in amber. Letters read plainly (الإظهار), a light
r, and ordinary long vowels written as full letters keep the text's colour. Not marked:
the heavy letters that are always heavy (خ ص ض غ ط ق ظ), and the few one-off readings
(saktah, imalah, ishmam, tashil).

How the light moves, since 1.171 (`core/Light.kt`, `ui/LetterLight.kt`):

- **One light, walking.** The light stands only on a letter that is said. It walks from
  one said letter to the next, over the letters between that aren't said and over the gap
  between two words, lifting a little on a far step and leaving a short wake of fading
  spots behind it; its colour changes in the middle of the step. The letter itself never
  changes size. (Until 1.170 the light faded out on one word and in on the next.)
- **A wave between two letters.** Where a letter is merged into the next one (an n, a
  tanween or an m merged, a letter merged into its like or its near neighbour), a wave of a
  few strands in a ribbon is hung in a curve from that letter to the letter it is merged
  into, placed by where the two letters are drawn. An n, a tanween or an m that is hidden
  or turned before the next letter (الإخفاء, الإقلاب) is not merged into it and is linked
  to nothing: it hums under itself, as a doubled n does. (Up to 1.173 it was linked like a
  merged one, in its word or into the next: «وَفَـٰكِهَةٍ كَثِيرَةٍ», «ٱلْحِنثِ».) It is green and trembles while the nose sounds, and
  grey, flat and quick where nothing is sounded. Where the two letters are on different
  rows, half a curve dies away toward the margin and half a curve comes in on the next row.
- **A hum, crests and rings.** A doubled n or m, and one hidden or turned, hums in a small curve under itself; a long
  vowel held past two counts has one crest a count under it, a single line so they can be
  counted; a stopped q, t, b, j or d lets two rings go. Waves and rings are left to finish
  after the recitation has gone on.
- **Where they show.** With **Tajweed colours** on. With the colours off only the walking
  light shows. With the words' meanings shown the waves are drawn closer to the letters so
  they stay clear of the meanings.
- **Not yet.** Not seen on a phone. Only the grey wave has been pictured across the end of
  a row. In a passage said again, a wave from the word before starts at a moment that is
  estimated.

- **Where the rules come from.** There is no list of every place a rule applies behind
  the colours: `core/Tajweed.kt` works them out from the Uthmani script, which writes the
  rules into its signs: an n with no sukun is merged or hidden, a wavy line over a long
  vowel means it is drawn out, and which letter follows decides the rest. It follows the
  reading of Hafs from 'Asim as the Madinah mushaf writes it.
- **Checked against Quran.com.** Quran.com publishes the same text with the rules tagged
  (`text_uthmani_tajweed`). On 337 verses (surahs 1, 2:1-30, 3:1-50, 4:1-50, 18:1-50,
  19:1-30, 36:1-30, 67, 78, 97, 112 to 114; 3,382 tagged places) every tagged place of
  every kind is found here too. The differences are of naming and extent: Quran.com
  calls both the muttasil and the munfasil "obligatory"; it greys the silent و of
  "الصلوٰة" where the long a is coloured here; it tags the l of the name of Allah as a sun
  letter. Coloured here and not tagged there: the heavy r and l, مدّ العِوَض, the letter
  an n is merged into, a doubled m or n that opens a word, and rules that depend on a
  stop inside a verse.
  Checked again, wider, on 2026-12-04: 42 surahs (1, 2, 18, 36, 67 and 78 to 114; 11,090
  words) against the rule classes Quran.com now sends with each word. Once the two ways
  of marking are allowed for (Quran.com colours both letters of a rule that joins two
  words; it has no class for a letter merged into its like, nor for the heavy letters),
  what is left is Quran.com's own: 86 long vowels before a hamza in the next word tagged
  as the joined madd («قَالُوٓا۟ إِنَّا», «يَـٰٓأَيُّهَا»), which are the separated one here. No
  place was found where the colour here is the wrong rule. So the rules are still worked
  out here and not fetched: the fetched ones would bring those slips with them, and
  would leave out the heavy r and l.
- **Stopping and running on.** Several rules depend on whether the reciter stops after a
  word: an n at a word's end merges into the next word only if he runs on; the long vowel
  before a word's last letter is drawn out, and a final q, t, b, j or d echoes, only if he
  stops there; a joining alif is silent only when run into. The page colours the rules as
  a mushaf that colours them does: for a reciter who stops at the end of every verse and
  runs on inside it, with or without a recording. (Until 1.107 a recording's page went by
  where its reciter was taken to have stopped, told from the waits between words: 0.7 s
  after a short sound, 1.8 s after a long vowel. A reciter who holds a nasal sound long,
  or takes a quick breath between two verses, then had a rule coloured in where it isn't
  and left out where it is, across many words. The estimate is still used for how the
  light moves, and, together with the page's own marks, for choosing the words a lesson
  plays.)
- **The mushaf's signs for stopping.** The Madinah text carries them on the word they
  follow: مـ (must stop), لا (don't), ج (either), صلى (going on is better), قلى (stopping
  is better), the three dots of two places of which one is stopped at, and the س of a
  silence. In the text they are no larger than a vowel sign and were easily missed, so
  the page takes them off the word and writes them after it in the app's colour, at
  about the size the mushaf writes them (a touch over the font's own, `PAUSE_SIGN_SCALE`;
  until 1.158 they were 1.7 times the letters' size, out of proportion with the words
  and reaching into the row above) (`ui/MushafSigns.kt`; not in the IndoPak script, whose
  font has signs of its own). **All the rules** ends with what each of them says, and with the other signs a
  reader meets: the sajdah, the quarter of a hizb, the small م of iqlab, the madd sign,
  the small ا و ي, the two small circles of letters not said, tanween stacked or
  offset, a ن with or without its sukun, and the dots of imalah, ishmam and tashil.
- **No letter is skipped.** A letter merged into the next one has no sound of its own, so
  the light used to jump over it. It now gets the opening part of the sound it is merged
  into: the n of "min rabbihim" is lit as the doubled r begins. Silent letters before a
  sounded one are passed over quickly rather than left out.
- **Vowel signs.** The light falls on a letter and then on its vowel sign: the sign is
  lit by itself, with a small light of its own, while the letter stays half lit under
  it. Recordings prepared from this version on time the letter and its vowel apart; for
  ones prepared earlier the time they shared is split between them.
- **The heavy r.** An r is heavy with a fatha or damma and light with a kasra. Without a
  vowel, or stopped on, it follows what comes before it: heavy after a, u, a long a or a
  long u, and after a joining alif ("irji'u"); light after an i or a y, unless a raised
  letter follows it in the word ("qirtas"). After a vowelless letter it follows the vowel
  before that one. The l of the name of Allah is heavy after a or u and light after i,
  looking back into the word before when the name opens a word.
- **How it is painted.** Letters and signs are painted over the word in colour without
  the word being laid out again (`ui/WordPaint.kt`), so nothing shifts. A letter's shape
  depends on the whole word (a kaf before a lam, a ya after a fa, and about half of all
  words have some such letter), so the word is shaped once, whole, and the very glyphs
  that came out are painted again one by one. Asking Android to draw a few characters of
  a word gets them in their plain joined form instead, which showed as a second letter on
  top of the first; that is how it was done before version 1.45. Android gives a word's
  glyphs out from version 12. On Android 8 to 11 the whole word is painted across the
  room the wanted letters take in it, which is exact for letters but can't tell a sign
  from its letter: there a sign has no colour or light of its own.
  Painting needs the shown spelling to have the Uthmani spelling's letters, which the two
  Uthmani scripts do. In the IndoPak and everyday spellings, words spelt with other
  letters show no colours, and the light falls on the letter's width as it did before.

### Reciting to the phone

**On the page of a surah**, **Recite to the phone** in the surah's menu opens the
microphone. Nothing more is asked: the phone finds by itself which verse is being recited,
wherever in the surah the reader begins, and follows them from verse to verse to the
surah's end or until they stop. A recording that is playing is paused first. In the
player's place there is a bar for it: the microphone in its turning ring, the number of
the verse the reader is heard to be at, how many of the words gone over so far were
sound, and the button that ends it.

- **The page follows the reader**: the verse they are at is brought into view and the
  word they have reached is lit on its block, as when a recording plays.
- **Each verse is gone over as the reader goes on to the next**, and what there is to go
  over is marked on it right away; the last one when they stop.
- **The reader may go back or skip ahead**: they are found again, and a verse recited a
  second time is gone over afresh. A verse taken up in its middle is followed but not
  gone over, as its beginning wasn't heard. The basmala said before a surah's first
  verse is followed and not taken for that verse's words.
- **Short verses run together in one breath are all gone over.** A reader goes from
  Al-Fatihah's first verse (its basmala) into the second with no pause to speak of, so
  the first that is heard of them they are already in the second. The verses said whole
  just before the one the reader is first found in, up to three of them, are gone over
  too, and so count as recited. (Until 1.127 only the verse the reader was found in and
  those after it were: the first verse of Al-Fatihah, said this way, was never marked.)
  Seeking refuge before it (أعوذ بالله من الشيطان الرجيم) is not taken for a verse.

How it is done is in `core/Follower.kt`. The sound is heard a stretch at a time, each
ending where the reader falls silent, so no word is cut in two and a verse of any length
can be recited: the model takes half a minute at once, a stretch is never that long.
What was heard is kept in one run. Its last forty sounds (four or five words) say where
the reader is: they are looked for near where the reader was first, where the words of a
refrain are the ones meant, and then anywhere in the surah. Where they are found anew
(at the start, or after going elsewhere), the run before that verse's beginning is looked
at for the verse before it said whole, and the one before that, as far back as three
verses and no further than what has been gone over already. When the reader is heard to
be five sounds into the next verse, the one before is cut out of the run where its
sounds end, at the silence if there is one within a few sounds, and gone over the way a
verse recited by itself is: with everything the model said of its sounds (how sure it
was, how near it came to a twin letter, and to a clear nun), and, if anything is
remarked about its wording, with a second hearing of that verse's sound, which is kept
for two minutes for this. (A verse whose sound is no longer kept, or is longer than the
model takes at once, keeps what the first hearing said.)

**A verse recited without fault leads on to the next**, where a verse is recited from
the Practise tab. When nothing at all is marked in it (and it wasn't recited too fast
for its lengths to be judged) the screen says so, and after a moment the next verse
comes with the microphone already open, so the reader carries straight on; the
microphone closes by itself if no voice comes. A verse with anything to go over stays,
as does a surah's last verse. The exercises, which have their own order, don't do this.

**A heavy ر said light is told.** A ر with a fatha or a damma is heavy in Hafs, and
saying it light (flat-tongued, as in the ر of «رِزق») is among the commonest slips. The
script the model writes has one sign for ر, heavy or light, so the checker could not tell.
The model's full weights have another output for exactly this, which the published file
leaves out; the app now fetches a file that has it (see
[models/tajweed-v2](models/tajweed-v2)), and where that output says a ر was light the
word is marked in the colour of the heavy letters with what to do about it. It is told
as a fine point, and only:

- for a ر with a fatha or a damma, heard as a ر, its vowel heard too, and the model sure
  of the sound;
- not in a word a breath ends on (the last word of a verse, or one stopped on). There
  the model calls a ر light whatever it was: on a ر a verse ends on, at 32 of the
  experts' 34 heavy ones, and in the last word of a verse a third of Abdul Basit's.

How it was tried, since no recording of a learner here has a ر known to be said light:
Warsh says many a ر light that Hafs says heavy (after a kasra or a ya in the same word:
شَاكِرًا، خَيْرٌ، تَذْكِرَةٌ), so two Warsh reciters stand in for the mistake, and two Hafs
ones for reciting it right, over surahs 25 and 76; one man, Abdul Basit, is in both.

| Run through the app's own checker | Verses | Heavy ر told as light |
|---|---|---|
| Five expert reciters, Hafs (surahs 1, 67, 78) | 361 | 0 |
| Abdul Basit, Hafs (25, 76) | 108 | 0 |
| al-Husary, Hafs (25, 76) | 90 | 0 |
| Abdul Basit, Warsh (25, 76) | 100 | 11 |
| Ibrahim al-Dosary, Warsh (25, 76) | 100 | 12 |

Every one of the 23 is a ر that Warsh does say light (ٱلسِّرَّ، خَيْرٌ، أُمْطِرَتْ، ٱلْكَافِرُ،
مُبَشِّرًا، سِرَاجًا، شَاكِرًا، أَسَاوِرَ، تَذْكِرَةٌ, and يُقْتِرُوا and بُشْرَىٰ as Warsh reads them).
Set against the places where Warsh's rule makes the ر light, inside a verse, the model's
output caught 16 of 24: two in three.

What this does not show: how it does on a learner, whose light ر may not sound like a
Warsh reciter's; a ر said heavy that should be light, a ر at rest, and the ل of the name
of Allah, none of which is judged. On the learners' reviewed clips the output went
against the rule at 5 of 113 places, two of them in words a reviewer had marked for
their letters. It has no exercise of its own yet, and is not kept among the weak spots.
A phone that has the published file goes on using it, with nothing said of a ر's weight,
until the new one (23 MB again) has been fetched; then the older file is deleted.

**The reader is set beside a reciter** (`core/Beside.kt`, `ui/BesideUi.kt`). Where a
recording of the surah is on the phone with the verse's words placed, the reciter can be
heard before the verse is recited, and once it has been recited:

- **A corrected word is heard from both.** Its card has "Play back how you said it", as
  before, and now "Hear the reciter say it": that word of the recording. A difference
  that is hard to take from words is plain when the two are heard one after the other.
- **The whole verse is heard from both**: "Reciter, then you" plays the reciter's verse
  and then the reader's, as the microphone took it. The reader's sound is still only in
  memory, and goes when the screen does.
- **Their pace.** How long each took over the verse, from the first sound of voice to
  the last (a breath before it and the reciter's pause after it aren't counted), and
  whether the reader was faster, slower, or within a fifth of the reciter's pace.
- **How far each voice moved**, in semitones, leaving out the stray twentieth at each end.
- **Each voice's line.** The pitch of each (YIN, every 32 ms) is cut at its own words,
  the reciter's from the recording's timings and the reader's from where the model
  heard each word, and every word gets the same width in both: what stands over a word
  in one line was sung on that word in the other, whatever the pace of each. Each line
  is drawn about that voice's own middle note, so a low voice and a high one are
  compared by shape, not height. The reader's is thin and in the app's colour, over the
  reciter's, broad and pale; both read from the right, as the verse does.

The same card stands under a verse in **Echo the reciter**. It is for learning by ear,
by imitation: nothing in it says a line is right or wrong, and it names no maqam. In
small studies learners who saw their pitch beside a model's improved, where imitating
by ear alone improved their hearing but not their saying (a study of Japanese learners
of English with interactive visual feedback, and a LabPhon 17 abstract on mirroring
against shadowing; both small, and read for this only in summary). It is not shown where
the recording and the page count the verse's words differently, and a verse longer than
a minute is compared over its first minute. A verse recited without fault still goes on
to the next after a moment, so the card is seen mostly where there was something to go
over. None of this has been tried with a real voice: the tests sing made-up notes.

**A verse can be gone to by saying it** (`core/VerseFinder.kt`). Where the Practise tab
asks which surah to recite from, **Recite a verse to go to it** opens the microphone
instead: the reader recites any verse, or its first words, and is taken to that verse
to recite it. Every verse of the Quran, as it sounds said in one breath, is laid end to
end in one run of sounds (6,236 verses, read once from the reference that comes with
the app); the last sounds the model heard are looked for in it wherever they fit with
the fewest changes, and the verse they end in is the one. The last sounds and not the
first, so that «أعوذ بالله» and the basmala said before a verse don't send the reader
to Al-Fatihah; a long tail first (64 sounds), then shorter ones (down to 14) for a
short verse said after the basmala. More than a sound in four out, and it says it
couldn't tell. A verse that stands in several places is found where it first stands.
Tried on 35 real verses as the model heard them (Al-Fatihah, An-Naba, Al-Mulk, three
reciters): all found, each look taking a few hundredths of a second on a laptop.

**A word that wasn't said is not judged.** It is told as not heard and nothing else:
no madd, ghunnah or qalqalah in it is called short or missing, since those are ways of
saying a word wrongly and it wasn't said. Which words weren't said is settled before
anything is judged (`Corrections.unsaid`): a word nearly all of whose sounds are missing,
or one that what was heard fits better without, by two thirds of the word's sounds or
more. The second is there because, lined up sound by sound, a word passed over borrows a
vowel or a ل from its neighbours and then looks said, and said badly. The words that
were said are then lined up again without the others, so none of them is corrected for
sounds that were the unsaid word's, and nothing that rests on an unsaid word (a nun
merged into it) is judged either. A reader who recites half a verse and stops is held to
how the word they stopped on sounds at a stop, if that is nearer to what was heard. This
departs from the rule engine the corrections follow, which judges such a word's rules
before it finds the word missing. Checked on the 35 expert verses of the tests, each
with every word dropped in turn and cut short after every word (383 cases: before, 17
had a rule judged in a word not said; now none), and on the 159 learner clips, where one
word in 1,272 changes, from "said badly" to "not heard".

What there is to go over is marked right there on the page:

- **A word with something to go over has its block filled**: red for a mistake in the
  wording itself (لحن جلي: another letter, another vowel, a sound left out or added, a
  word passed over), and for a point of tajweed **the colour its rule has on the page and
  in the legend of the colours**: green for a ghunnah cut short, a hidden nun said clearly
  or an iqlab or idgham missed, the madd's own colour for a madd held too short, too long
  or unevenly, light blue for a qalqalah with no echo. The letters the rule is on are
  underlined in that colour, so the mark, the coloured letters and the legend read as one.
  This holds with the colours of the page switched off, too.
- **Under the verse, what to go over in the word picked** (the first marked one, until
  another is tapped): what was heard and how to put it right; for a letter, where in the
  mouth it is made, in the words of the classical books of tajweed. A point of tajweed is
  headed by its family of rules with the dot of its colour; a tap on that opens the page
  that sets the rules out.
- **Beside the verse's number, how it went**: how many of its words were sound. A tap on
  that takes the corrections off the page. They stay otherwise until the verse is recited
  again or the surah is left.

The same can be done a verse at a time from the **Practise** tab, on a page of its own
with the verse in large letters: there the words still to come are faint, and at a
surah's first verse the button for the verse before is plainly faint, and at its last
the button for the verse after.

**A word marked there can be played back as the reader said it.** Under what there is to
go over in a word stands **Play back how you said it**: the word as the microphone took
it, with a moment either side, so the reader hears what the phone heard. What was
recited is kept in memory only, until the next verse is recited or the page is left, and
each word is found in it by when its first sound and the next word's began
(`WordRecited.heardFrom`). A word that wasn't said has nothing to play. On the page of a
surah, where the reader is followed through many verses, there is no such button yet.

**While a verse is recited, the letter being said is lit, and the phone shows that it
hears.** The word being recited stands on a block of the app's colour, as before, and now
the letter being said is in the light, the letters after it faint (`core/Trail.kt`,
`core/Spoken.kt`). A bar under the verse moves with the loudness of the voice. The
model listens to the last three and a half seconds of what is being recited, over and
over, as fast as it answers, and the place reached is found from those sounds alone
(`Expected.place`): only the tail, so that the work is the same at the end of a long
verse as at its start (before, everything recited so far was heard again about once a
second, which took longer and longer). Followed that way through the 361 expert verses
of the measurements, a look every 0.4 s, the word found was the word that hearing
everything finds in 98.4 looks in 100, and in 0.7 the place couldn't be told and stayed
where it was (7,930 looks; the tail's sounds were cut from the hearing of the whole
verse, so a real tail, which begins in the middle of a word, will do a little worse).
Which letter of the word is lit is an estimate, from how far through the word's sounds
the reader is, and it trails the voice by as long as the model takes to answer: about
half a second to a second on a phone that hears five times faster than recitation.

**A verse recited there, or in an exercise, is gone over without a second press**
(`core/Ending.kt`). The microphone closes by itself once the reader falls silent: after
0.6 s of quiet if the verse's last sounds have been heard, after one second if its last
word has been reached, and after two and a half otherwise, which leaves room for a
breath and for a stop made on purpose in the middle of a verse. And it closes by itself
after eight seconds in which nothing that could be a voice has come (a microphone that
gives nothing, a room with no one reciting): what was taken is gone over, and the page
says nothing was heard. **The going over begins before the microphone closes**: a third
of a second into a quiet, what was recited is handed to the model, and if the reader
stays quiet that answer is the one used, so the wait for it is shorter by as long as the
quiet lasted; if they go on, it is dropped. Quiet is judged by loudness against the take
itself: a moment is quiet when it is under three tenths of the take's loud level, and a
voice has been heard once the loud level stands about ten decibels clear of the quiet
one. In a room so noisy that the voice doesn't stand clear, the microphone stays open,
as long as the model makes out the verse's words, and the reader ends it with the button
as before; the button ends it sooner at any time. Reciting a whole surah on its page is
not ended this way: there a silence is a breath between verses. Checked on sounds made up
for the tests, not on a voice in a room.

**It is slower to say that one letter was said for another** (`Corrections.Care`), which
is where the model is least to be trusted. Measured on the 361 expert verses (2,333
words, every one said right) and the 159 learner clips (1,272 words, in which the human
experts' transcript has three letters said for others), without the silences that tell
the stops, so the counts are higher than in the app: the model said so 73 times of the
experts, all wrongly, and 53 times of the learners, once rightly. Nearly all were letters
nothing alike (a م heard as a ج), a sign of length or an echo heard where a letter
stands, or several sounds garbled at once. So now:
- two letters a reciter does mix up (the twins ص س, ض د, ط ت, ظ ذ, ق ك, ح ه, ع ء, and
  others made close together, such as ث and س) are told at the usual sureness;
- two letters nothing alike are told only if the model is very sure (0.95 of 1, not
  0.7): a reciter may well say ي for ت from memory, but then the model hears it plainly;
- several sounds changed at once need more sureness too (0.8);
- an echo or a sign of length heard for a letter, or the other way about, is not told
  as a letter said for another;
- a twin is passed over where the model gave the right letter a real chance at that
  moment (one in twenty or more): it was torn between the two.

With these the same count is 51 of the experts and 27 of the learners, the one right
remark still among them: three in ten fewer false ones on experts, half fewer on
learners. **What this does not show is ت and ط, or ك and ق**: in all that data the model
never once said one of those twins for the other (nor any twin, of the experts), so
there was nothing to measure the last rule on, and the model itself hears no better than
it did. Making it hear better means training it, on recordings marked letter by letter,
which this app has none of.

**And it allows for what the model hears badly** (`Corrections.Care.allows`). Taken kind
by kind on the learners' clips, the remarks about a rule of tajweed were nearly always
right (a ghunnah cut short, an echo left off, a hidden nun said clearly: 92 right and 1
wrong), and the remarks about the wording itself nearly always wrong (a long vowel "not
lengthened", a letter "said once", a sound "left out", another vowel, another letter: 16
right and 147 wrong), most of them in clips recited fast or heard badly at their two ends. A second,
much larger model (Quran Muaalem) agreed with almost none of those: of 13 hamzas the
small model had "left out", it heard 12. So, where the app used to correct:
- **a long vowel the model wrote short** is not called "not lengthened" if by the clock
  it lasted a quarter longer than the reciter's own short vowels (the middle one of the
  recitation, of three or more), or was written as its letter (a و after a damma, a ي
  after a kasra);
- **recited fast**, at ten sounds a second or more over two seconds, long vowels and
  doubled letters are not judged at all, and the result says so ("You recited fast, so
  the long vowels and doubled letters weren't checked"), so that none is taken as
  passed. Five expert reciters reach that pace in one verse in a hundred; of the long
  vowels called missing in the learners' clips at that pace, four in five had been held;
- **a doubled letter written once** is not judged where the sounds right beside it were
  heard differently too;
- **an opening heard as something else altogether** (two sounds or more changed at once)
  is not judged as far as that goes, and **a last vowel the recording was cut on** is not
  called short;
- **a hamza alone left out** between two words is not told;
- **another vowel** is told only if the model is as sure as for a letter nothing like it
  (0.95): on the experts it never once wrote another vowel, on the learners 31 times,
  after ع and before ي, where their teachers heard the right one;
- **a letter of qalqalah a breath ends on**, heard as another letter with no echo, is
  told as the echo left off and not as a sound left out as well; and a clear nun with
  only a touch of the hidden one beside it is told as said clearly, not as cut short.

Measured as before (322 expert verses, 2,175 words; 159 learner clips, 1,272 words, 203
of them wrong; a long wait between two sounds standing in for the silences): words the
learners' teachers passed that the app remarked on, 88 before and 29 now (8.2% to 2.7%);
its remarks that were right, 39 in 100 before and 63 now; expert words remarked on, 25
before and 20 now (1.15% to 0.92%). The cost: of the 214 mistakes in the teachers'
transcripts it names 105 where it named 109, the four being long vowels left short in
clips recited fast, which it now passes over with the note above. Of its 61 remarks that
are still wrong, most are a letter the model is sure it heard (17) and a sound it is
sure it didn't (17); no rule tells those from real ones.

**So a remark about the wording has to be heard twice** (`core/…/SecondHearing.kt`,
`Corrections.confirmed`). What the model writes is not steady. Given the same learner's
clip shifted by a hundredth of a second, played a few parts in a hundred faster or
slower, quieter, or with a breath of noise, it remarks on anything from 29 to 57 of the
words their teachers passed, and it is the remarks about the wording that come and go:
the ones about a rule of tajweed hardly move. So when a recitation has a remark about the wording in it (a sound left
out or added, a letter or a vowel said for another, a long vowel not lengthened, a
doubled letter said once, a word not said), the model is given the sound again, played
a tenth faster, and the remark is told only if it makes it of the same word that time
too. Remarks about a rule are the first hearing's alone, lengths and all, since the
second is played faster; a word the first hearing took for not said and the second
heard is told as said. A recitation with no such remark is heard once, as before; of
the learners' clips one in three was heard twice.

Measured on the learners' clips with the sound itself (159 clips, fetched again for
this), over four first hearings that differ by no more than the model's own
unsteadiness (as the app hears it; shifted by 5 ms; quieter; with faint noise), so that
no figure rests on one lucky hearing:

| | words the teachers passed, remarked on | of the 214 mistakes, named |
|---|---|---|
| before any of this | 98 of 1,069 (9.1%) | 110 |
| with the care above | 41 (3.8%) | 106 |
| and the second hearing | 13 (1.2%) | 102 |

On the hearing the app itself makes, the three rows are 88, 29 and 9 words (8.2%, 2.7%,
0.8%), and of the remarks it still makes, 79 in 100 are right where 39 were. The care
above was worked out on that one hearing, which is why it does better there than on the
other three; the table is the fairer figure. Of second hearings tried (shifted, with
more silence before it, a twelfth slower to a seventh faster), a tenth faster left the
fewest false remarks. On the experts' recordings, fetched again for it, the second
hearing takes away 4 of the 20 words remarked on (16 of 2,175 left, 0.74%) and adds none.

**And a hidden nun said clearly is told by how near the model came to a clear one**
(`HeardScript.clearNun`, `Corrections.CLEAR_NUN`). The mistake the learners made most, a
nun that should be hidden held clearly instead (94 of the 214), the model writes as a
nun well hidden three times in four. Where it does, the chance it gives a clear nun is
next to nothing either way, but not equally so: averaged over the length of the nun, in
logs, it sits about three higher when the teachers heard a clear one. So where the model
wrote a hidden nun and that average is above a cut (-24), the nun is told as said
clearly. It is one number the model already gives, with one cut; nothing was fitted to
the verse.

Measured on 1,152 recitations of «أَنتَ» by 138 learners that the model wrote as hidden
(obadx/qdat, each marked by its teachers): above the cut lie 124 of the 350 marked clear
and 12 of the 802 marked hidden. On the 159 clips with the app's own checker: 31 of the
94 clear nuns told where 15 were, 117 of the 214 mistakes named where 101 were, and one
word more remarked on of those the teachers passed (10 of 1,069). On the experts, 2 of
140 hidden nuns before fourteen different letters are told as clear, both by the fastest
reciter, which takes the words remarked on from 16 to 18 of 2,175 (0.83%).

**What was tried and left out.**
- *The model's ten other outputs, taken together* (heavy or light, echo, nasal and
  seven more qualities of a letter, in its full weights only; the one for heavy or light
  is now used by itself for the ر, see above). They work, each disagreeing with the teachers'
  table on 3 to 7 sounds in 100, but they read the same inner layer as the letters do
  and repeat their mistakes: where the letters were wrong in a way that changes a
  quality, the quality sided with the wrong letter 102 times and with the teachers 24.
  And a clear nun and a hidden one have the same ten qualities.
- *A formula fitted on the model's inner layer* for the clear nun: with whole reciters
  held out it finds a little more (4 to 5 in 10) but knows only a nun before ت: on the
  experts it called hidden nuns before ك ق د ش clear. The one number above does not.
- *Three or four hearings a few milliseconds apart, averaged into one*: more remarks on
  the experts (20 to 24 words), not fewer.
- *The second hearing confirming remarks about a rule too*: 2 fewer words on the experts
  and 7 real mistakes lost.
- *A ghunnah's length by the clock*: it would catch more of the learners' short ones and
  call one in five of the experts' full ones short.

How it listens:

- **The model.** The model that follows a reciter's recording was trained on ordinary
  speech in many languages, and cannot judge the letters learners get wrong: measured on
  expert reciters, it writes something else for ث ذ ظ ض ص ط ع غ even when they are said
  perfectly. So checking uses another, made for this: **HisnLabs Tajweed v2**, a small
  model (23 MB) that writes a recitation in the Quran phonetic script, a long vowel once
  for every count it is held, with signs of their own for a hidden nun, a nun turned to a
  mim and the echo of a qalqalah. It is fetched once from [models/tajweed-v2](models/tajweed-v2)
  by the same background work that fetches recordings, as soon as a surah or the Practise
  tab is opened (a microphone tapped before it is here shows it on its way, in a filling ring): it carries on with the app closed, waits for a connection,
  takes a download up where it was cut off, and shows in the top bar as a microphone in
  a filling ring. It runs on the phone, on the engine the app already has. Nothing
  recited leaves the phone.
- **What the verse should sound like** is worked out beforehand for every word of the
  Quran with the phonetizer the model was trained with (quran-transcript), in the four
  forms a word can take: inside a breath, first in one, last in one (as at a stop), or a
  breath of its own. That is `app/src/main/assets/tajweed_reference.bin`, written by
  `tools/make_tajweed_reference.py`. Any stretch of a verse stitched from these forms is
  exactly what the phonetizer gives for it (4,432 random stretches checked).
- **Comparing.** Where the reciter stopped and began again is found first, so a word
  stopped on is judged in the form it takes at a stop, and words gone back over are not
  taken for mistakes. A stop that changes three sounds or more shows in what was heard;
  many change fewer (a tanween read as an alif, the echo of a qalqalah, a last vowel left
  off), and those are taken for stops only where the reciter fell silent
  (`core/…/Silences.kt`: the sound stays under three tenths of its loud level for 0.3 s,
  which holds in a room that echoes too). Without a silence they are not: a nun left
  unmerged before the next word is a mistake. Then the two scripts are lined up sound by sound and each difference
  is named. Lengths are allowed one count either way; a long madd is also measured by the
  clock against the reciter's own natural madd; and a remark about a sound the model was
  not sure of is left out. This is the method of the rule engine published with the model
  (`imam.py`), written again in Kotlin (`core/…/Recited.kt`, `Corrections.kt`). On 291
  cases (54 real verses by four expert reciters, and the same with mistakes written into
  what was heard) it gives the rule engine's own verdict on every one.

What to expect of it, and what not:

- It can be wrong, and says so on its screen. Its makers measured a remark on 4 to 9 in
  every 100 words that were recited correctly. Measured here on 322 verses by five expert
  reciters (2,175 words, all correct): 41 words remarked on before stops were told by
  the silences, 29 with them (1.3%); most of the rest are the recording cut off at a
  verse's end, a few the model mishearing. On 159 clips of learners marked by human
  experts (obadx/qdat_bench, the end of 5:109: 1,272 words, 203 of them wrong) it marked
  65 in 100 of the wrong words and 10 in 100 of the words the experts marked right; with
  the care, the second hearing and the measure of a clear nun described above it marks
  61 in 100 of the wrong words and about 1 in 100 of the right ones, and where it marks
  a word, what it says of it is right five times in six, not twice in five. The wrong
  words it passes over are still mostly a nun that was not hidden: it hears one in three
  of those. It is an aid for going over a recitation, not a teacher.
- All of that is one verse and its reciters. On other verses it is less sure. Tried on
  clips of surahs 1 and 90 to 114 by other learners, each word marked or passed by one
  reviewer (sobolev210/quran-recitation-errors; the 99 clips of it that are cut at the
  verse, 412 words): it remarked on 8 of the 27 words the reviewer marked, 4 of the 19
  marked for a letter, and on one in eight of the words the reviewer passed. The
  reviewer seldom marked tajweed (the same short ghunnah recurs unmarked from reciter to
  reciter) and many clips end clipped, so how many of those remarks are right is not
  known. What it does show: a letter said badly it mostly misses. In 11 of the 19 the
  model wrote the right letter (a ض or a ر said poorly is not another letter in its
  script). In 8 it wrote another, and the app tells 2 of those. The other six its care
  passes over, each for a reason of its own: of two the model was not sure enough (under
  0.7), one was a letter nothing like the right one of which it was not very sure (under
  0.95), two the second hearing did not bear out, and one was a last ه written as a long
  vowel, which is not told as a letter. Each care was tried looser, on both hearings,
  over the experts and both sets of learners. Far letters told from 0.7 give back one of
  the six for 17 wrong remarks more; the letters reciters mix up told without the second
  hearing, two for 9; a lower floor for those letters, two for 2, too few to go by. So
  they stay as they are: of the 117 letters the model wrote differently and the app
  kept quiet about, on experts and learners together, 6 were marked as a letter said
  wrongly and 4 as some other mistake.
- Whether the model writes the verse's own word where another was said, from knowing the
  verse, was looked into on recitations from memory by two reciters whose wrong words
  are marked from a speech recognizer's transcript, not by ear
  (nurlingo/quran-recitation-events). Of 144 words marked as another word, the app's
  model wrote the verse's word in 64. A second model made for letters (the IqraEval
  wav2vec2 model) was given the same stretches: in 37 the two words differ only by a
  long vowel's letter or a hamza, which can't be told this way (many are the
  recognizer's spelling: «فولي» for «فول»); of the other 27 it heard the verse's word
  in 15, neither in 7, and the transcript's in 5, of which 3 are the comparison's own
  doing (the app's reading, which is the verse's word, scores the same). That leaves 2
  of 27 where the app's model may have written the verse's word over another («أم» for
  «أن», «نزلنا» for «ننزل»). Where the app did tell a wrong word, the second model heard
  the transcript's word in 18 of 19. So the model mostly writes what was said, and most
  of those marks are the recognizer's.
- A model forty times the size (Quran Muaalem, 876 MB) was measured beside it: it finds
  no more of the mistakes (63 in 100), and marks fewer right words wrong on the learners
  (4 in 100) but as many on the experts. It was left out.
- It hears a verse at a time, up to half a minute. A verse longer than that can't be
  recited whole yet.
- It is for the reading of Hafs from ʿAsim. Of heavy and light it tells one thing only:
  a ر with a fatha or a damma said light, away from where a breath ends (see below). It
  does not judge a ر said heavy that should be light, a ر at rest, the ل of the name of
  Allah, nor stopping and starting in the wrong places.
- No tool does catch every mistake: the best published systems still pass about three in
  ten mispronunciations, and the best-known recitation app checks words and vowels but
  not tajweed.

### Tajweed lessons and exercises

**The app teaches before it tests.** The Practise tab opens on the day's reciting and then
the lessons: the ten rules in the order a learner meets them, two to a row, each by its
own name with the dot of its colour, and a tick on the ones learned. Over the lessons,
first under the day's reciting and larger than anything else on the tab, is **Recite and be corrected**:
reciting any verse is what the tab is for. Beside the count of rules learned is a bar of ten steps, one
for each rule, gold once it is learned. Under the lessons the other exercises stand one under another on
one card, each with its picture, its name and a line on what it is, and a press starts it: the weak
spots, stopping on a word, counting a madd, spotting a rule, echoing the reciter. One that can't be
started yet is faint and comes last, and its line says what it waits for. Then the pairs of letters, and
the three voice exercises on a card of their own. (Until 1.169 every exercise was a tile, two to a row,
reciting among them.)
How a rule comes to count as learned is said when asked for, under the rules, where it
used to stand in full on the tab. (Until 1.109 each of these was a card with a paragraph
and a button, nine in a column.) A lesson (`ui/Lessons.kt`) opens with **What it is**, the
rule in two or three plain sentences, and **How to spot it without colours**: what in the
mushaf's own writing tells that the rule applies (a ن with no sukun sign, a tanween whose
marks are offset, the small م, a shadda on the next word's first letter, the madd sign and
what follows it), so that it can be found in any mushaf. Then it shows the rule in pictures; plays
words from the reader's own recordings that have it, at a tap, so it is heard as a
reciter does it; says when the rule comes (the letters that bring it about), how it is
said (where the tongue and lips are, what goes through the nose, how many counts), and
the slip most often made with it; and shows words of the Quran that have it, the letters
it falls on in its colour. Only then comes **Practise it**, which opens the rule's
exercise. Since 1.116 a lesson is taken a step at a time, where it was one long page: the
steps are named across its top (**What it is**, with when it comes; **Spot it**, with the
words that show it; **See and hear it**, with the pictures, the reciter's voice, how it is
said and the common slip; and **Say it**, which is the exercise), the ones gone through
gilded, and are gone between by a press on one or by **Next** and **Back**. A pair of letters has a lesson too (the two mouths side by side, where each
letter is made, and how they differ), and so has stopping on a word.

**What the count of rules learned counts.** "2 of 10 learned" counts exercises that went
well, not lessons that were opened. A rule's exercise is eight verses that have the rule
(fewer where the short surahs have fewer), recited one after another and judged for that
rule alone. The rule is ticked once three goes in four are sound in one sitting: six of
eight (`Drills.needed`). A go whose rule wasn't heard, and a verse passed over, are not
sound. A verse may be recited again and counts as it last went. The tick comes the moment
the sixth is sound and is kept from then on; until then the list shows the best the
exercise has gone ("5/8"), and the exercise shows its goes as a row of dots with how many
are sound of the number needed. The rule is said in a line under the count.

**Each verse is taken twice: said wrong, then said right.** The first go asks for the
slip the rule is there to keep from, on purpose (the ن said plainly, the madd cut to one
count, no bounce on the ق), so that the difference is felt and heard; the phone says
whether it heard the mistake. That go leaves no trace: it isn't a result, it isn't kept
among the weak spots, and it isn't counted among the day's verses. The second go is the
one that counts. Going over weak spots takes each verse once. The rule's example laid
out in time (written, said, nose, counts) is the lesson's picture; in an exercise it
is folded away under **Remind me of the rule**, since there it only repeated the lesson.

**The verses were gone through for every rule** (`DrillVersesTest`, over Al-Fatihah and
surahs 78 to 114). Eight of the eighteen verses offered for iqlab had none: a م before ب
(«فَإِذَا هُم بِٱلسَّاهِرَةِ») sounds as a turned ن does, and the reference file wrote both
alike. That is ikhfa shafawi, a rule of the mim: it is now told apart (the reference file
marks a ن or tanween turned before ب; 496 words in the Quran end in a mim of their own
before ب), practised under ikhfa, and corrected in its own words instead of as "iqlab
missed". The same words are offered once («مَتَـٰعًا لَّكُمْ وَلِأَنْعَـٰمِكُمْ» is 79:33 and
80:32), and so is a verse that only opens with one word more.

**The pictures** (`ui/RulePictures.kt`) are drawn by the app, not stored:

- **The mouth, from the side, for every rule**, and beside each mouth what every part of
  it does while the rule is said, a line to a part: the tip of the tongue, its back, the
  lips, the jaw, the nose, and for how long. A doubled nun and a doubled mim (the tip on
  the gum, or the lips shut, the soft palate down, the way the sound takes out of the
  nose); the hidden nun beside a clear one to compare (the tip just off the gum); the
  nun turned to a mim; the nun merged, once into a ي with the sound in the nose and once
  into a ل with all of it out of the mouth; the five places the letters of qalqalah shut
  the sound off; and for every madd the three mouths it is held in, an alif (the jaw
  dropped), a و (the lips rounded and forward) and a ي (the middle of the tongue raised).
  Two letters to tell apart have their two mouths side by side, with the place each is
  made and the back of the tongue raised for the heavy one.
- **An example laid out in time**, for every rule: what is said, each sound as wide as it
  is long, read from the right; under it what of that goes through the nose; under the
  sound the rule is about, its counts; and over it, where the mushaf writes something
  else than is said (a nun turned or merged), what it writes. A madd of four or five, or
  of two, four or six, has the counts it may also be held for left open. Its button
  plays the time through, not a recitation: a line crosses at a measured pace (0.45 s a
  count) with a soft tick as each count of the rule's sound begins, so the counts are
  seen and heard for how long they are and can be recited along with. The echo of a
  qalqalah, which has no counts, ticks once where the letter springs open. The tick is
  made by the app (a 45 ms note), at the loudness of the recitations.
- A lesson on a madd has **Count it with your voice**, which opens the counting of a madd
  set to that madd's counts; Back returns to the lesson.

These are schematic: they show where and how long, drawn from what the lessons say, and
have not been looked over by a teacher of tajweed any more than the lessons' words have.

**In Arabic or in English, whichever the phone is in** (`ui/Teaching.kt`). The lessons,
the exercises and every correction can be turned to Arabic on a phone set to English,
and to English on one set to Arabic: a switch in the top bar of a lesson, of an exercise
and of reciting a verse, on the lessons' card on the Practise tab (which turns with it,
as does the card of weak spots next to it: their words, and the rules by their Arabic
names), and on the card of corrections on the page of a surah. It is one choice for all of them, kept from then on;
the rest of the app stays in the phone's language. Inside what is taught the app's own
strings of that language are used and the page is laid out from the side that language
reads from.

**It is taught in the voice of the reciter on the phone.** Wherever a recording that has
been listened to has the words, they are played from it, a stretch at a time, apart from
the player the recitations go through (which is paused meanwhile):

- A lesson has up to five stretches of the reader's recordings that show the rule (the
  word it is in, and the one after where the rule lies between the two), from more than
  one surah, the short surahs first. Each is played at a tap, and nothing is played until
  one is tapped.
- **They are cut by the app from whatever recordings are on the phone, so they are taken
  only where that reciter really does the thing** (`core/Cases.kt`). A nun at the end of
  a word is hidden, turned or merged only if the reciter runs on into the next word; a
  long vowel before a word's last letter is drawn out, and a ق ط ب ج د at a word's end
  bounces, only if the reciter stops there. So the examples go by where this reciter
  stopped, as the page of a surah does for its colours (`Pointer.refine`: the wait after
  a word's last sound), not by where a verse ends on paper: a reciter who takes a breath
  between two words gives no example of the rule that would have joined them, and one
  who runs two verses together gives no madd of a stop at the first one's end. Where the
  reciter stopped is an estimate from the timing, so now and then an example can still be
  taken where the rule wasn't done; it was right on the made-up cases of the tests and
  has not been checked against recordings by ear.
- **A tap on one also says, under it, what makes those very words an example**: which
  letter the rule falls on, the letter after it that brings the rule about, and what
  that asks ("«مِن»: its nun comes before ق, one of the fifteen letters of ikhfa … ق is
  a heavy letter, so the nasal sound before it is heavy too"), or that the reciter stops
  on the word and what that does to it.
- In an exercise and when reciting a surah verse by verse, **Hear the reciter** stands
  over the verse and stays there: the verse can be heard before it is recited and again
  afterwards, sound or not (asking for it after a faultless verse keeps the page from
  moving on by itself). After a go, **Hear how the reciter says it** plays the words the
  rule is in. The verses of an exercise are chosen from surahs that have a recording
  first, so there is a voice for as many of them as can be.
- Over the counting of a madd, each kind of madd in the table can be heard held by the reciter.

Where no recording has the words (none has been listened to yet, or not that surah), the
lesson and the exercise are as they are without the voice.

The teaching goes on inside the exercises. Under the verse stands what to do, in a line,
and the rule's example in time. A verse that wasn't sound for its rule has how the rule
is said under its verdict, there and then. Spotting the rule names the rule at
work in the word once it is answered and says what that rule is. Counting a madd has the
length of every madd set out above the counting.

What is taught is the ordinary teaching for the reading of Hafs from Asim, as the primers
set it out (Tuhfat al-Atfal for the nun, the mim and the madds; al-Muqaddimah
al-Jazariyyah for where the letters are made). The lessons' wording is the app's own, in
English and in Arabic, and has not been read over by a teacher of tajweed: it should be
before it is relied on.

The Practise tab has seven exercises on top of reciting a verse. Four of them are verses
to recite one after another, each judged for one thing alone, and the exercise ends with
how many of its verses were sound for it. The verses come from Al-Fatihah and the last
part of the Quran (surahs 78 to 114), three to ten words long, chosen afresh each time
(`core/Drills.kt`): they are the ones most widely known by heart, and a breath or two each.

**Only the exercise's own thing is judged, shown and kept** (`Drills.only`). The whole
verse is heard, since the rule can't be found in it otherwise, but of what was heard only
what the exercise is about is left:

- Before the verse is recited, the letters the rule falls on are in the rule's colour
  (`Drills.letters`: the rules as the page marks them, in the words where the checker
  listens for the rule; for the natural madd, the ordinary long vowels too, which the
  page gives no colour).
- Afterwards, no other word is marked, no count of sound words is given, and nothing is
  said of a madd in an exercise on the ghunnah. In place of that, each place of the rule
  is told as it was heard (`Measure`, `ui/RuleResults`): a madd as beads, one a count,
  filled as far as it was held ("1 of 4 counts"); a nasal sound as a bar, filled as far
  as it was kept; an echo, a nun turned or merged, as heard or not. A place the model
  wasn't sure of is shown as sound, as it is judged.
- What is kept for **Your weak spots** is the exercise's thing alone: another mistake in
  the verse is not counted against the reader, and one noted there earlier is not taken
  as put right (`Mistakes.note(only)`).
- A pair of letters and a stop are told word by word, as for any verse, but only for the
  pair's letters, or for the word to stop on.

A rule is judged only where its words were said. If none of the words that carry the
exercise's rule were said (the verse was cut short before them, say), the verdict is
**Not heard** instead of sound or to go over, the go doesn't count as sound, and a
mistake noted in that verse earlier stays on the list of verses to go over.

- **A rule's exercise**, reached from its lesson. One rule: the ghunnah of a doubled nun or mim, ikhfa, iqlab,
  idgham, qalqalah, or a madd (natural, munfasil, muttasil, lazim, or the one that comes
  of stopping). A verse is offered for a rule only if the rule is listened for in it.
- **What was put right, and what was learned, comes back.** Practice spread over days
  is kept better than practice done in one sitting (Carpenter and Pan's review; a 2021
  meta-analysis puts it near half a standard deviation), so being sound once is not
  taken as the end of it (`data/Mistakes.kt`). A verse of the weak spots that is recited
  soundly leaves the list, and comes back after a day; sound again on or after that
  day, after three days, then a week, then three weeks; sound at the last, it is let
  go. Missed when it comes back, it is to go over again from the start. Recited before
  its day, it waits as it was. A rule that is ticked stays ticked, and its exercise is
  to be done again after three days, then a week, three weeks, and every two months
  from then on: the list says **Do again** beside its tick until an exercise on it goes
  well once more. The gaps are a choice, not a finding: the studies say that spacing
  helps, not which days.
- **Your weak spots.** Whatever is corrected when the reader recites, anywhere in the
  app, is kept by topic (`data/Mistakes.kt`): how often each came up, and the verses it
  came up in. This exercise is those verses again, the latest first, and after them the
  ones put right earlier that are back today, each judged for what was corrected in it.
  A verse recited again with that sound is taken off the list, to come back later.
- **Letter pairs.** Verses with one of two letters made close to each other (ص س, ض د,
  ط ت, ظ ذ, ق ك, ح ه, ع ء), judged for one of the pair said for the other.
- **Stopping on a word.** A longer verse with a word marked to stop on, one that sounds
  different at a stop than recited on. It is sound if a stop is heard there and the word
  is said as it sounds at a stop.

The other three:

- **Madd counting.** The reader holds a long vowel and its counts fill, bead by bead,
  as they hold it; when they let go it says how many counts that was and whether it was
  on the mark, short or past the counts aimed for (2, 4, 5 or 6). A count is as long as
  the reader sets it, as their own pace has it. The holds so far stand as bars against
  the line aimed for, so their evenness shows. Voice is told from silence by loudness
  (`core/Holding.kt`); the speech model isn't used.
- **Spot the rule.** A word is shown without its colours, and played where a recording of
  its surah has been listened to; the reader says which family of rules is at work in
  it, out of four, and is shown the right one and what it is. No microphone.
- **Echo the reciter.** A short verse from one of the reader's recordings is played, the
  reader recites it and is corrected as ever; and for every madd longer than the natural
  one, the counts the reciter held it for stand beside the reader's own. The reciter's
  counts are had by having the same model listen to that stretch of the recording. Under
  it, the reader is set beside the reciter as after any verse: both heard one after the
  other, their pace, and each voice's line (see [Reciting to the phone](#reciting-to-the-phone)).

What these can't judge is what the checker can't: whether a ل is heavy or light, a ر
said heavy that should be light, and a nun held but not hidden.

### Training the voice

"Adorn the Quran with your voices" (Abu Dawud, al-Nasaʾi). The scholars' condition is
that a melody never changes a letter, a vowel or the length of a madd, so tajweed comes
first; and since scholars differ on deliberately learning the musical modes (maqamat),
the app teaches none. What it trains is what every voice needs:

- **Breath**, an exercise recitation teachers give: breathe in to a slow count of four,
  then let the air out on one steady sound. The app times the longest unbroken sound and
  says whether its loudness stayed even.
- **A steady note**: hold one easy note. The app shows how far it strayed, in cents
  (hundredths of a semitone).
- **Range**: slide from the lowest easy note to the highest. The app shows the reach in
  semitones, the low end named qarar and the high end jawab, as reciters name them.

While the microphone listens, the voice draws its own line on the screen, high notes
high. The pitch is found by the YIN method (de Cheveigné and Kawahara, 2002), on the
phone. The best result of each exercise is kept. The last two are general voice
exercises, and are said to be.

### Pins and collections

Hold a verse, or tap its number, to open its pins and collections.

Beside each verse's number, on its rule, are three small buttons, and a fourth, the graduation cap,
once an explanation can be opened. Each is a 36 dp circle with 48 dp of the rule to itself, so two are
never under one fingertip; a pin's name is cut short with dots where that leaves it too little room.
(Until 1.169 the circles touched.) A verse has no play
button of its own: the one play button is the player's, at the foot of the page. (Until
1.131 a triangle beside each number recited from that verse.) The flag saves the verse for later at one press, and is gold once it is saved; pressed
again it takes the verse off. The bookmark opens all three ways a verse is kept (below),
and is filled once the verse is in a collection. The three dots open the rest: recite from this verse (the recitation goes to its start and
plays; it is there only when the surah has a recording and the verse's start is known,
exactly or by the quick look; if the verse lies outside the verses chosen to be played,
the whole surah is chosen again), recite this verse only, show or hide its
translation, copy the verse, and share it. Holding a verse's first word recites from it too. Copied or shared, a verse is its Arabic text,
its translation under it, and where it is from.

- **A pin** marks a place reached. It has a name ("Reading", "Memorising"; left empty it
  is called "Pin 1", "Pin 2", …) and sits on exactly one verse: putting it on another
  verse moves it there. Make as many pins as there are places to keep. A pinned verse
  shows the pin's name on the rule above it.
- **For later** is a verse to come back to: one there is a question about, or that is to
  be studied. It is one press on the verse's flag, and stays until it is taken off.
  (Until 1.109 this was a collection called "To look into", reached through the list of
  collections like any other; it is the same set of verses, told apart now by a mark and a
  colour of its own, since saving for later is what is done most and in passing.)
- **A collection** is a set of verses the reader names; a verse can be in several, and
  shows a bookmark on its rule.
- **Saved**, on its own tab, has the three apart, each under its mark:
  every pin with the verse it is on, every verse saved for later by itself, and every
  collection. Tapping a pin, a verse saved for later, or a verse inside a collection opens
  its surah at that verse; if a recitation of the surah is loaded, it is moved to that
  verse and waits for play.
- They are kept in a file on the phone and nowhere else.

### The bar over a surah

The bar over an open surah has the way back; the surah's name in its calligraphy, which is
also the way to another surah (a tap opens the list of them); and under the name which
verse of how many the page is at ("Al-Baqarah, verse 255 of 286"), which is also the way
to another verse: a tap opens the **verse navigator**, a number stepped one at a time or
dragged along a line as long as the surah, with the pins and the verses saved for later
in that surah a tap away. The page goes to the verse chosen, and the recitation with it
where that verse has been heard (`ui/VerseNavigator.kt`). Until 1.109 a verse was gone to
only by searching for its numbers or by saying it. Saying it is still a way: **Say the
verse instead**, at the foot of the navigator, listens for a verse recited to the phone
and goes to it, in this surah or another. The bar's far end is empty, so the name stands
in the middle: light or dark, and what belongs to reading, are in the panel at the page's
side (`SidePanel` in `ui/SidePanel.kt`, with `onOpen`). (Until 1.171 a moon, or a sun by
night, and a pair of sliders stood there; the sliders were three lines until 1.109, and in
1.116 the letters "Aa".)

#### Brightness

How bright the screen is while the app is on it can be set in the app, apart from the
phone's own setting (`ui/ScreenLight.kt`). In a surah's panel, under light or dark, is a
line to set it along, from 1% to 100%; until it is set there the screen is as the phone
has it, and **As the phone** gives it back to the phone. It is kept from one opening of
the app to the next, and holds on every screen of the app, not only a surah's.

On a surah's page a finger drawn up or down one edge changes it without opening
anything: up for brighter, down for dimmer, most of the page's height being the whole of
the way, with a gauge beside the edge while it is drawn. The edge is the left one until
**Left edge**, **Off** or **Right edge** is chosen under the line in the panel. Only a
finger that goes up or down the edge's 40 dp is taken: a tap there is still the word's,
a finger that goes across is the panel's, and the rest of the page scrolls as ever. The
app only asks the screen to be so bright while its window is in front
(`screenBrightness`): it changes nothing of the phone's settings and needs no permission.
The first change begins from the phone's own setting as nearly as that can be read, which
on some phones is not how bright the screen looks, so the first step may jump.

### Sheets, corners and motion

What is chosen or set over a page comes up as a sheet from the foot of the screen (`SheetDialog`
in `ui/Sheets.kt`), where until 1.116 it was a dialog in the middle of it: what to play, going to a verse, keeping a verse, choosing a surah, the
day's target, adding a playlist, a script or translation, the tafsir of a verse, and finding
a verse by saying it. What only asks for a yes or a no (removing a playlist, deleting a
collection, installing an update) is still a small dialog, and so is the run of days.
However much a sheet holds, it comes up no further than leaves the top fifth of the screen
to the page, and what doesn't fit is scrolled inside it: in 1.117 a long sheet (a surah's
reading settings) went all the way up, so its handle sat under the phone's camera where it
was hard to take hold of to close it.

The app has three roundings and no others (`Corner` in `ui/Theme.kt`: 8, 16 and 28 dp; it
had eleven), and its own motion has three lengths (`Motion`: 120, 240 and 420 ms; it had
nine). What moves with the recitation (the light on a letter, the wave) goes by the
recitation's clock and is untouched by either. A screen gone to comes in over a quarter of
a second from a little to the side reading goes to (`ScreenEntering` in `ui/App.kt`); only
it is drawn while it does, the screen left being gone at once, so nothing of a screen runs
beside its successor. With the phone's animations turned off, a screen is simply there.

The launcher icon was touched up in 1.117 (the arch four deep where it was six, and the
calligrapher's dot at the heart of the star on the mushaf's cover), and retouched in 1.122.
Until then the arch was drawn so large that a launcher showed only pieces of it, a pillar
at one side and a curve at the other, with the floor's edge cutting across behind the
book: at the size of an icon they read as odd teal shapes round a small book. Now the
whole of it is inside what a launcher shows: the arch stands behind the mushaf as a niche
does, so the book and its stand are seen whole in front of it, on a small round floor of
their own with the dark all round. The one-colour icon for Android's themed icons is the
same drawing (`retouch.py` beside `launcher_icon.py`, which draws both).

The icon in the status bar and on the app's notices (a recitation playing, the listening,
the daily reminder) was still the arch with three bars of sound, from the icon the app had
before its mushaf. It is now the mushaf alone, seen from the front: its cover, with the
flower the run of days is drawn with left open on it (the eight-pointed star with its round
window and the dot at its heart, and the petals between its points), and its spine beside
the cover, at the side an Arabic book has it, so that it reads as a book and not a card
(`drawable/ic_notification.xml`).

The screen the phone shows while the app starts (from Android 12: the app's icon on a
screen of its own) is the colour the icon stands on, by day and by night, so the icon is
seen to grow out of the one that was pressed; until 1.116 it was the app's page colour,
and the icon sat on it as a dark disc on white (`values-v31/themes.xml`). Before Android
12 the phone shows no such screen.

After it comes the app's own opening, the sky of surahs (`OpeningScene` in
`ui/Opening.kt`), over the whole screen on the same dark. The icon is in the middle, and
around it the 114 surahs are stars: the app's eight-pointed star, each as large as the
surah is long (Al-Baqarah the largest, Al-Kawthar the smallest), on a spiral going out from
the icon in the Quran's order, each turned 137.5 degrees from the one before so that they
fill the ring evenly. The surahs heard to their end are lit in gold and the rest are dim;
under them is the app's name, and under that how many are lit ("40 of 114 surahs heard in
full", the count the Progress tab gives; nothing is said until one has been).

It begins with the icon exactly as large, and where, the phone's starting screen has it
(288 dp across, cut to a circle of 192), so that screen can fade away over it with nothing
seen to move, where it used to cut to the app. The icon then draws back a little over 0.6 s
and is seen whole, the stars come out around it one after another over 0.8 s, the nearest
first, and the name comes up. After 1.6 s the whole fades away over the first page, which
has been drawing itself underneath; a touch sends it away at once. It is shown once each
time the app is started afresh, however it was reached (its icon, its widget, the phone
bringing it back after putting it away): not when the phone is only turned, nor when the
app is opened by a playlist shared to it or by a notice pressed. (In 1.117 and 1.118 it
was shown only where the app's window was made new from its icon; but the icon brings back
the window the app already has, and a window the phone makes again after putting the app
away is not a new one, so after the first time it was hardly ever seen. `opensWith` in
`MainActivity.kt`.) On a screen with little height (a phone
on its side) the sky is smaller, so the name still stands under it. With the phone's
animations turned off, everything is simply there for that time.

### What the page is made of: script, word meanings, translation, exegesis

Four things about a surah's page are the reader's to choose, each from its own list: in
the first screen's menu under **The page**, and in a surah's own settings (the panel at its page's side) without leaving it.
A row for each says what is chosen now; a tap opens the list.

| | What there is to choose | What comes without a download |
|---|---|---|
| **Script** | The four below | All but IndoPak |
| **Word meanings in** | English, Urdu, Persian, Turkish, Indonesian, Bengali, Hindi, Tamil: the languages Quran.com has every word's meaning in. And Arabic, from QuranEnc.com (below) | English |
| **Translation** | Every translation Quran.com lists (126 in 69 languages when this was written), under their languages, the phone's own first; the list can be searched | Saheeh International |
| **Explanation (tafsir)** | Every exegesis Quran.com lists (20: Arabic, English, Urdu, Bengali, Russian, Kurdish) | None: none is chosen until the reader chooses one |

- **Word meanings in Arabic are of another kind, and from another place.** Quran.com has
  no word meanings in Arabic, so these are QuranEnc.com's «معاني الكلمات» (its
  `arabic_seraj`). They are what an Arabic mushaf prints in its margin: a meaning for
  the words and phrases a reader of Arabic may not know, and nothing for the rest. In the
  42 surahs looked at (1, 2, 18, 36, 67 and 78 to 114), 62 verses in 100 have at least
  one, and about one word in nine stands under one. They come a verse at a time, as lines
  of "the words: what they mean", and the app finds each line its word
  (`core/Glosses.kt`): by the word's letters alone, in everyday spelling, allowing one
  letter in four to differ, and looking in the verse before and after for a line the
  source has a verse off. Of 973 lines in those surahs, 968 found their word in their own
  verse and the other five in the verse beside it. A meaning of several words stands
  under the first of them and the rest have "…"; a line found nowhere would be shown
  whole under its verse's last word, so nothing of the source is left out. The text is
  shown as it comes, vowels and all; a word with no meaning has none, not the English
  one. QuranEnc.com gives no version number for it through its API.
- **English has one word-by-word translation, and no second one was found to offer.**
  Quran.com has a single English one (its no. 59). The two word-by-word editions of
  alquran.cloud, one of them named as Dr. Shehnaz Shaikh's, turned out to be the same
  work: of 1,102 words in surahs 1, 36, 67 and 112, 23 are worded differently. The
  Quranic Arabic Corpus's reads the same, and the Quranic Universal Library lists the
  same one, plain and in colour. So there is nothing better to add yet; a word-by-word
  translation that exists as a book or inside another app could be added if its words
  can be had in a form that may be used.
- **Each one in a list says where it stands:** a tick on the one chosen; "With the app"
  on what needs no download; its size and a bin on one that is on the phone (the bin
  takes it off again; the one in use has none); a ring filling on the one being
  downloaded; an hourglass on one waiting its turn; an arrow on one a tap will download.
- **Choosing one that isn't on the phone downloads it, in the background, like every
  other download** (`data/Extras.kt`, and a lane of its own in the background work beside
  the sounds and the listening): a surah at a time from Quran.com, the surah being read
  first, with its own line in the notification. It goes on with the app closed, carries
  on where it stopped, waits for a connection when there is none, and is tried again
  later if Quran.com won't answer. It goes on while the recordings' work is paused, too.
- **The choice holds at once.** Until the surah being read has arrived (a moment: it is
  first in line) the page shows what it has, and changes by itself when it comes: the
  meanings and the translation that come with the surah's words, and for a script the
  Madinah mushaf's, so no word is ever shown in a font that isn't for its spelling.
- **A verse's explanation** opens from the graduation-cap button beside the verse's number (a cap with its tassel hanging at the side: the verse as one who taught it explains it; until 1.150 an open book with the star that marks a verse on one page and writing on the other).
  It opens **the page of explanations** (`ui/ExplanationPage.kt`), a page of its own over
  the surah, at that verse: every verse of the surah in order, each on a card with its
  number, its Arabic and its translation, and under each card what every chosen explainer
  says of it, one under the other, each under its name. Scrolling goes to the verses
  before and after; the place in the bar (surah and verse) opens the verse list to jump
  to one. Back returns to the surah where it was left.
  - What an explainer says is tied to its verse by a thin rule down the side its lines begin at,
    and set in from it. The explainer's name is in the app's colour; the headings inside its text are
    its own words, in ink and heavier. (Until 1.169 those headings were in the app's colour too, and
    nothing but the order tied a text to its verse.)
  - **Several explainers can be chosen at once.** The plus in the bar, and the chip the
    page shows while none is chosen, open the list of explanations, where a tap adds one or
    takes it off, and "None" takes them all off. One just added is fetched for this
    surah there and then, and the whole of it is queued to come in the background like
    any other choice. Their order is the order they were chosen in, and the first is the
    one the menus name ("Ibn Kathir and 2 more").
  - **A long explanation is folded** to its first five lines with a "Read all" button under it,
    which opens it in place in headings and paragraphs, read from the side its language
    is written from; "Show less" at its end folds it again. While the reader is deep
    inside one, the bar's title is that explainer's name.
  - **One explainer can be read alone.** With two or more chosen, a row of chips stands
    under the bar: "All 3", then each explainer by its name (without what follows it in
    brackets). A tap on one leaves only its words under every verse, so the next verse is
    a short scroll away and not three explanations off; "All" brings the others back.
    The choice lasts while the page is open. With one explainer the row is its name, and
    with none there is no row.
  - **The explanations have their own text size**: the letters at the end of that row
    open smaller, the size and larger, from 70% to 200% in tenths. It changes what the
    explainers say, folded or opened out, and not the verses' cards; it is kept from one
    opening of the page to the next, apart from the size of the surah's own page.
  - The app has one word for all of this on the screen, "explanation": in the settings
    ("Explanation (tafsir)"), on a verse's button, on the page and in what it says while fetching.
    (Until 1.169 the settings said "exegesis" and the page "explainer".)
  - **A verse explained together with an earlier one** doesn't repeat the text: it says
    "Explained together with verse N", and a tap goes there.
  - **What couldn't be fetched** says so, and a tap asks for it again.
  - On a verse's card, the book goes to that verse in the surah (and, as everywhere in
    the reader, moves the recitation there when it is timed), and, when this surah's
    recitation is in the player, a play button recites from that verse. With a
    recitation loaded, the player's bar stays at the foot of the page.
  - Until 1.150 this was a sheet over the page with the one chosen exegesis of the one
    verse, and another verse's meant closing it and tapping that verse's button.
- Choosing a language for the words' meanings also turns the meanings on.
- Searching the Quran still goes by the everyday spelling and the Saheeh International
  translation, whatever is chosen for the page.

The lists of translations and exegeses are asked of Quran.com the first time they are
opened and kept, so they are there without a connection afterwards. Translations are
kept without their footnote marks; an exegesis is kept as Quran.com gives it.

#### Scripts

The recitation is always lined up with the Uthmani spelling, whichever script is shown.

| Script | What it is | Font | On the phone |
|---|---|---|---|
| **Uthmani · Madinah mushaf** (the default) | The Uthmani spelling as the King Fahd Complex typesets it for the Madinah mushaf | KFGQPC Uthmanic Script HAFS, shipped in the app | With the app |
| **Uthmani · Amiri hand** | The same spelling in a rounder hand | Amiri Quran, which the app's own screens are set in | With the app |
| **Everyday spelling** | Modern Arabic spelling (*imla'i*), fully vowelled | Amiri Quran | With the app: it is the spelling a search goes by, so every surah has it |
| **IndoPak** | The spelling and pause marks of the mushafs of the Indian subcontinent | "AlQuran IndoPak by QuranWBW", from Quran.com | Downloaded when chosen: its spelling of every word, and its font |

Up to version 1.68 every surah was fetched in all four spellings and the IndoPak font was
fetched when the app first ran, whether or not that script was ever used. Now only what
the default needs comes with a surah. Surahs fetched by those versions keep the IndoPak
spelling they came with; the rest is downloaded if the script is chosen.

**Not offered:** the Madinah mushaf exactly as printed, page by page (Quran.com's "V1",
"V2" and tajweed "V4" fonts). Each is a font for every one of the 604 pages, 95 to 208 MB
in the form a phone can read, and a word in them is one drawn shape, so the letter-by-
letter light and the app's own tajweed colours could not be shown on it. Nor other
readings than Hafs: Quran.com has no text of them, and the recordings are lined up with
Hafs (see [Readings other than Hafs](#readings-other-than-hafs)).

### Lining words up with the sound

- **The words as sounds:** `core/Phonemizer.kt` turns each word, written in the Uthmani
  script with all its marks, into the sounds a reciter makes. That script spells recitation
  out closely (a letter with no mark is silent or merged into the next, long vowels and
  stops are marked), so following the marks gets close enough.
- **The model:** HisnLabs Tajweed v2 (Apache-2.0), the small model that also checks the
  reader's own recitation (see below). It writes down the sounds it hears in the Quran
  phonetic script, every 20 ms, rather than guessing words. `core/Sounds.kt` boils each
  20 ms down to the chance of a pause and of each sound a word can be made of: a long
  vowel takes its short vowel's sign too (the model writes قَالَ as قَ ا ا لَ, a long
  vowel once per count), a hidden nun or mim counts as the nun or mim, and the echo of a
  qalqalah counts with the pause.
- **A held sound at a word's start:** the model writes a held sound once for every count.
  A nun or tanween merged into the next word («لَهُم مَّغْفِرَةٌ», «مَن يَقُولُ») is that
  word's first letter held through the nose, and a doubled ل or sun letter is held too.
  The word is taken to begin where the hold is let go, not where it starts
  (`Recital.released`): that is where the published timings put it. Until then the hold
  is the word before's, and where that word ends in a letter written and not said, merged
  into the letter held (the ن of «فَلَن نَّزِيدَكُمْ», of «مِّن رَّبِّكَ», of «مَن يَقُولُ»), the light
  goes to that letter when the hold begins and stays on it until the next word does
  (`Phonemizer.mergedInto`). Until 1.141 the merged letter had no time of its own, so for
  the whole hold, 0.4 to 0.95 s in five reciters' recordings of surahs 67 and 78, the
  light stood on the letter before it. A recording prepared before is listened to again
  by itself when it is opened, to get this. Within a word (a doubled ن or م, a hidden ن)
  the letter held was lit through its hold already: in 117 of 119 such holds in five
  recordings of An-Naba its light began at the first of the model's writings of it.
- **Alignment:** `core/Aligner.kt` finds the best way to place the surah's sounds, in
  order, on what the model heard across the whole recording. Sounds a reciter may leave
  out (a vowel dropped at a stop, the opening *a'udhu* and *basmala*) are optional, and
  anything said before or after the surah is skipped.
- **While listening:** `core/LiveAlignment.kt` places the words as the listening goes,
  a stretch at a time, each stretch starting where the one before ended. It stays 13 to 22
  seconds of recitation behind the listening, so that a word's place is settled
  before it is shown. On a clear recording this gives the same places as the whole
  recording does. On a muffled one it can drift, so it checks how clearly the sounds it
  placed were heard and, when that is low, lights nothing until the listening is done.
  Either way, once the whole recording has been heard every word is placed again against
  all of it, and that is what is kept.
- **Wrong surah:** the alignment also says how much of the surah the model heard clearly.
  When that is low (the wrong surah was chosen, or the recording stops half way), the app
  says so instead of lighting words up at random.

### A passage the reciter says again

A reciter who runs out of breath, or wants a passage heard again, goes back some words and
carries on from there. The placing above puts every sound of the surah once, in order, so
it had nowhere to put the second time through: the words stood still, or ran ahead, for as
long as the passage lasted.

Once the whole recording has been placed, `core/Repeats.kt` goes through it again a stretch
at a time, between places where a long run of sounds was each heard clearly where it was
put. Each stretch is placed afresh, this time letting the reciter go back from the end of
any word to the start of that word or an earlier one (up to 60 words). Going back costs
enough that it is only chosen where it explains a good deal, and a passage said again is
kept only if it has at least six sounds and three in five of them were heard clearly, or
has three to five sounds and every one of them was heard clearly both times it was said.
(Until 1.141 none under six sounds was kept, so a short word said twice, «كَلَّا», «إِنَّ»,
was never found. The lower limit was tried on fifteen whole recordings, five reciters'
of surahs 1, 67 and 78: it found the same passages as the higher and no other. Of 42
passages put in a second time by hand in two of them, 23 a single word, it found 33,
17 of the single words, where the higher limit found 28 and 12; the five more are
«إِنَّ» and «كَلَّا» in both recordings and «أَذِنَ» in one. A word of two sounds, «لَا»,
«مَا», is still not found: it is too little to tell from the word carried on with. Both
sayings have to be clear because other speech before a word fits a few of that word's
sounds often enough to pass for its first saying.) The
timings file then holds every word once, plus each passage said again with its own
timings, and the light passes over those words a second time. Holding a word, or a verse
button, still goes to where it was first said.

Tried on what the model heard of four real recordings: it found the passages their
reciters really did say again (78:38 and 78:40 in one, 67:28 in another), which are the
same ones the published word-by-word timings of those recordings show, and none in the
recording that has none. With a passage spliced in a second time at five places in each,
all five were found in two clear recordings and three exactly in the third (the other two
began a word late). On a muffled recording (clarity 0.74) the spliced ones were mostly
missed: there the words stand still as before.

The stretches overlap by a third. They used to follow one another end to end, and an end
could fall in the middle of a passage said again, since the places trusted as ends come
from the first placing, which has no idea a passage was said twice. Cut in two like that,
the passage was seen in neither stretch. That is how a real one was missed: in a
recording of Ya-Sin its reciter says three words of 36:47 again, the published timings
show it, and it was found only when a passage spliced in earlier happened to move the
stretch's end. With the overlap it is found in the recording as it is.

Passages said again are also looked for while a recording is still being listened to, in
the part heard in order: every half minute of recitation, what has been placed since the
last look is gone through the same way. A stretch some twenty seconds behind the listening
is gone through once and what was found in it stands; nearer the end the reciter may be
in the middle of going back, so those stretches are gone through again next time. It is
only done while the placing is holding well (clarity of 0.8 or more): a placing that is
drifting sees him go back where he didn't. On six real recordings fed in ten-second
pieces, every passage the whole recording gives was found on the way, the same words at
the same times, 16 to 25 seconds after it was said, with none shown and then taken back;
one that falls in a recording's last half minute was left to the final placing, and the
muffled recording, whose placing drifts, was shown none. Where the recording is heard
out of turn, because it is being played there, the words are still placed once through,
so over a passage said again they stand still until it has passed.

While the reciter is saying a passage again, all the words he went back over are marked,
in a way of their own: their blocks are faintly tinted and a wave flows back along
their foot, the way he went, in two swells that run on unbroken from block to block. It
is there from the moment he goes back until he has said the passage again and goes on
past it, and the word being uttered is lit on top of it as ever. Since 1.116 the wave
also says which way he went and how far he has got: as he goes back it sweeps back over
the words from the passage's end, with a crest at its head, where before it came up under
all of them at once; and under each word he has said the second time the water settles,
lower and fainter, so the wave is seen to be used up as he goes (`wave` in
`ui/ReaderScreen.kt`). (A gold thread with the words "said again" on the verse's rule was
tried in its place and taken out again the same day: Rabih wanted the wave.) Since 1.141
the water is under every word of the passage from the moment he goes back, the word he
went back to included, and only the crest sweeps: before, the water came with the crest,
which reaches the word gone back to last, 0.4 s on, so the very word he was saying again
had none while he said it; and the tint comes up in 0.16 s, not 0.3. A single word said
twice is a passage of one word and has the wave too: until 1.141 the wave was only drawn
where he went back to an earlier word, so a word said twice had none even where it had
been found. (A word broken off and carried on with is also held as two sayings of it; the
second begins further into the word than its first letter, and has no wave.) It goes by where the
recitation is, not by the phone's clock, so it shows whatever the phone does with
animations, stands still when the recitation is paused, and is there again when that
place is gone back to.

A short word at the start of the passage gone back to could be missed: said faintly
straight after a breath (the «إِذْ» of «إِذْ بَعَثَ» in 3:164), it can sound no more like itself
than like more of the sound the reciter stopped on, and he was then taken to have gone
back to the word after it. The model's rows are all speech (pauses aren't among them),
so rows right before the going back that were clear neither as the sound stopped on nor
as a pause are him saying something, and they are now given to the words before the one
gone back to, as many as they have room for (`Repeats.saidBefore`).

None of this has to be asked for, recording by recording. A recording's timings say
which way of placing the words they were made by (`Timings.method`). One that is ready
but was placed an earlier way is listened to once more when it is opened, as it is
played, and keeps the timings it has, whole, until the new ones are whole too; closed
before that, it is as it was. **Listen again**, in a recording's menu, does it for one
right away, open or not.

**Listen again to some verses…**, in the same menu, does that for a part of the recording
only: choose the first and last verse, and just that stretch of the sound is heard again
(from three seconds before the first verse's first word to three seconds after the last
verse ends, by the timings the recording has), its words are placed afresh, passages said
again in it are looked for, and the result is put in place of those verses' timings. It
takes about as long as the stretch itself, not the whole recording. The stretch is found
from the timings there are, so if those were off right at a verse's start or end, take in
the verse next to it too.

### A quick look over the recording, for where the verses begin

Placing the words needs the recording to be listened to, which takes as long as it
takes. Going to a verse shouldn't have to wait for that. So `core/Sketch.kt` takes a
quick look over the recording that needs no model: how loud the recording is every 20 ms
shows where the reciter pauses, and each verse is taken to end on the pause that leaves
every verse closest to its share of the surah's sounds, longer pauses being the likelier
ends. That gives a rough start for every verse (the "sketch"), kept with the timings
until the real ones replace it.

The look begins with the download, reading the sound as it arrives
(`speech/Arriving.kt`), so it is done about when the download is, and the recording has
its rough verse starts from the moment it can be played. What was read as it arrived is
only used if it comes to the whole recording's length; otherwise the finished file is
looked over again. The pauses found are kept, so the listening, when the recording's
turn comes, doesn't look for them a second time.

The sketch is a guess and is treated as one. It is gone by only where no word has been
placed yet: for where "go to this verse" lands, and for which verse shows as playing. No
word is lit from it. Where it is wrong the reader lands off the mark; the listening is
sent to where they are, and what the model hears there takes the guess's place.

With it, before a verse has been heard: the next and previous verse buttons and the
"what to play" sheet go to it; the page follows the verse being played,
lights all of it (softly: every block of the verse, not its number alone) and brings
all of it into view, in the middle of the page if it fits there; and the listening, which goes to where the recording is being played,
gets there straight away. Going to such a verse (by those buttons, the chooser, or the
play bar) puts everything else aside: the listening is sent there at once and stays with
the reader, up to five minutes ahead, before it goes back to the pieces in order; and the
recitation waits ("Listening to this verse first…") until the listening has been there,
so the words light up from the verse's first. Pressing play doesn't wait, and after a
minute and a half the recitation plays regardless. A recording whose listening had been
left off is taken up again, unless everything was paused.

The play bar's line is cut where each verse begins, so it reads verse by verse; verses
too short to tell apart on the line share a piece of it. It is grey where the recording
hasn't been heard yet and takes the bar's colour where it has: as far as it has been
heard in order, and every stretch heard out of turn, wherever the reader has been. Those
stretches are kept with the timings, so they show again when the app is reopened.

Against the published verse timings of four real recordings: within 2 seconds for all 30
verses of one, 29 of 30 of another, and 71 of 83 of a muffled one (worst 13 s). In a
recording made in a mosque, with the hall never silent and verses run together, there
are few pauses to find and the starts were about 10 seconds off: there the sketch only
gets one near the verse.

### Listening where the recording is being played

A recording is heard in ten-second pieces, in order from its start, and the words are
placed as far as that has got. If the reader plays the recording further on than that,
the listening used to carry on from where it was, and nothing lit up until it arrived.

Now it goes to where the recording is being played: the piece the reader is in, then on
from there, keeping up to five minutes ahead of them; with that in hand it goes back to the
pieces in order. What was heard out of turn has nothing placed before it to say where in
the surah it is, so `core/Locator.kt` finds it by its sounds: how far through the
recording it begins gives the neighbourhood (a fifth of the surah either way), and the
run of words its sounds fit best there, beginning at the start of a word, is taken. If
that fits poorly (under three sounds in five heard clearly) nothing is shown. Its words
light up where they are played until the pieces in order reach them; every piece is
heard once only, whatever the order, and the final placing of the whole recording is as
before.

Tried on stretches of 10, 20 and 60 seconds cut at nine places from each of four real
recordings: in the three clear ones every stretch but three was found, in the right
place each time; in the muffled one (clarity 0.74) 19 of 27 were left unshown and none
was put in the wrong place.

A stretch can grow to many minutes, when the recitation is paused and the listening
carries on ahead of it. So it is found in chunks of eighty seconds (`core/Stretch.kt`): a
chunk heard whole is found once and kept, and only the unfinished one is gone over again
as each piece arrives. Before, the whole stretch was found afresh on every piece, which
took longer the longer it grew, and past five or six minutes only its first half minute
was found. In chunks, on the three clear recordings, a stretch begun at any of four
places was found to the recording's end, with at most 17 ms of work a piece on a laptop.
About one word in fourteen of a stretch found this way lights up half a second to a
second off, mostly early, until the pieces in order reach it and place it properly.

A phone's sound decoder can stop in the middle of a recording: the phone takes it back
for something else, it chokes on a damaged spot in the file, or it won't carry on after a
jump. Before, any of these ended the recording with "Something went wrong" and the
decoder's name. Now the recording is read through it (`core/Steady.kt`): the sound is
opened afresh at the very sample the reading had got to, so nothing is lost or heard
twice. If the same spot fails again it is passed over, half a second at first and twice
as much each time, and heard as silence, so everything after it stays where it is in the
recording. After four failures running (or forty in all) the recording says that its
sound couldn't be read, at which minute, and what to do: try again, then remove the
download and get it once more. The decoder is also started anew, not emptied, when the
listening jumps after having reached the recording's end, and if the decoder Android
picks first can't be started the phone's others are tried. Any other failure now names
the line of the app it came from, and the way it came is written in the journal, so the
report shows it. The reading-through is tested with a made-up recording that fails on
purpose; a decoder failing on a phone has not been seen here, so which of these causes
it was is not known.

That was not enough on Rabih's phone: some surahs still ended with the decoder's failure
(reported 2026-12-04, after 1.99). One thing the reading-through did not do: opened
afresh, the recording was given to the same decoder, which breaks off at the same place,
four times running. A decoder that breaks off in the middle of a recording is now not
gone back to while the phone has another (`speech/AudioDecoder.kt`, `decoderOrder`): the
recording is opened again with Android's own software decoder, which every phone has and
which reads whatever the format allows, then with the phone maker's others, for as long
as the app runs. Playback is given the same way out (`setEnableDecoderFallback`). Which
decoder comes next is tested; that this is what was failing on that phone is a reading of
the report's one word, not something seen: if a recording still fails, the line in
brackets under it (or **Copy a report**) says which decoder, with what code, and where.

Rabih's phone then showed what kept those surahs failed: 34 of a playlist's 114 said
"Something went wrong: CodecException" with nothing after it, which is how versions before
the decoder's code was written down said it. They had failed long ago and had never been
tried since. A recording whose sound is on the phone can be played, so the button at its
row's end is Play, and the round Try again was only ever shown for one with no sound; in
its menu there was no way to ask either. (Playing one does take the listening up again,
which nothing on the screen said.) Now such a row has **Try again** in words under what
went wrong, and the card at the top of the playlist has **Try all N failed again**, which
puts them all in line in one press (`stuck` in `ui/LibraryScreens.kt`). Whether they come
through with the other decoder is not known until that phone has tried.

### The speech model

One model does all the listening: **HisnLabs Tajweed v2**, 23 MB. It listens to the
recordings, to say when each word is recited, and to the reader reciting, to go over how
they said it. It is fetched once from this repo ([models/tajweed-v2](models/tajweed-v2)),
checked against its SHA-256, and kept on the phone. Everything after that runs on the
phone with ONNX Runtime.

Up to version 1.63 the recordings were listened to with another model
(`wav2vec2-lv-60-espeak-cv-ft`, 318 MB, written in IPA and trained on ordinary speech in
many languages), read out of Accent Coach's storage where that app was installed. It is
gone:

- **Measured before the change**, on recordings whose word times Quran.com publishes
  (`recitation-scratch/make_lp.py` in the notes, and the app's own placing run over the
  model's output). On the four recordings both models could be scored on (938 words):

  | recording | 23 MB model: typical error, within 0.1 s, within 0.3 s | 318 MB model |
  |---|---|---|
  | An-Naba, as-Sudais | 40 ms, 74%, 98% | 40 ms, 76%, 98% |
  | Al-Mulk, al-Husary | 41 ms, 72%, 85% | 60 ms, 67%, 85% |
  | Ya-Sin, al-`Afasy | 55 ms, 73%, 90% | 45 ms, 76%, 90% |
  | Al-Mulk, al-`Afasy | 55 ms, 74%, 92% | 45 ms, 73%, 91% |

  The same passages said again were found in each (among them the two spliced into Ya-Sin
  for the tests), and a recording set against another surah's words scored 0.38 to 0.57
  for clarity against 0.98 to 1.0 for its own, so the wrong surah is still told.
- **Speed:** on the Mac the model alone gets through a recording about 450 times as fast
  as it plays, against 25 times for the old one. On a phone it has not been measured.
- **Download:** 23 MB instead of 318 MB.
- **On a phone that had the old model:** the app's own copy of it, if it had one, is
  deleted the next time the app opens, with what that model had heard of recordings it
  hadn't finished (those are listened to again from their start). Recordings already
  listened to keep their timings. The fastest way to run the engine is tried afresh, since
  it was found for the other model.
- **Not known:** how the small model does on poor recordings (old, echoing, a phone held
  up in a mosque). The old model's clarity on a muffled recording was measured; this
  one's was not, as that recording is no longer on the Mac.

ONNX Runtime's Android library comes with a part that reports on its use. The app leaves
that part out (`tools:node="remove"` in the manifest); it could not start in this app in
any case, since it looks for the engine inside the package, where it no longer is.

### The speech engine

ONNX Runtime's native library, which runs the model, is 34 MB: nine tenths of what the
app's package used to weigh, and the same in every build. It is no longer inside the
package, which is about 4 MB instead of 38 MB, so every update is that much smaller. The
engine is put on the phone once, the first time a recording is prepared:

- **Accent Coach installed:** the library is copied out of [Accent Coach](../accent-coach/)'s
  installed package, which carries the very same file. Nothing is downloaded.
- **Otherwise:** it is downloaded from this repo ([engine/](engine/)), compressed (13 MB).

The file must match its fixed SHA-256 before it is kept, and is kept read-only in the
app's private storage. The small library that joins the engine to the app's Java side
(120 KB) stays inside the package: on Android, ONNX Runtime will load that one only from
the package. The app loads the engine first, by its full path, and the small library then
finds it already loaded. Versions 1.43 to 1.46 kept both files outside the package and
could not start the engine on a phone ("The speech engine couldn't be started"), so no
recording could be prepared with them. Reading and searching the Quran, and playing recordings that are
already prepared, don't need the engine.

How fast the engine listens depends on how many threads it is run on and on whether
those spin while they wait for work, and which is fastest differs from phone to phone.
So before the first recording is listened to, the app tries: eleven seconds of sound on 2
threads spinning and not, then on 4 threads if the phone has eight cores or more, and on
6 if it has twelve ("Finding the fastest way to listen on this phone…", once). Not
spinning is taken unless it is more than a tenth slower, since it keeps the phone cooler
and a hot phone slows itself down. Then the fewest threads that are within a quarter of
the fastest: the listening shares the phone with everything else, and is never run on
more than half its cores. What was found is kept for that version of the engine and of
the model and written in the journal, so the report shows it. Where the engine can't be
tried, it is run on 2 threads.

## How accurate it is

Measured on this project's Mac, with the same model file and the same code as the app,
against the word timings Quran.com publishes for the same recordings:

| Recording | Half the words within | Within 0.3 s |
|---|---|---|
| Mishari al-`Afasy, Al-Mulk | 35 ms | 92% |
| As-Sudais, An-Naba | 40 ms | 97% |
| Al-Husary, Al-Mulk | 60 ms | 92% |
| Abdul Basit (mujawwad, slow and melodic), Al-Fatihah | 140 ms | 85% |

Published timings start a word where the one before ended, even across a breath; for this
table such a start was moved to where the sound resumes.

`core`'s tests line up a real recitation of Al-Fatihah (as the model heard it) and check
it against its published timings.

The model is given each ten-second piece with half a second of the sound either side of
it, for context. It used to be a second. On five real recordings heard both ways, the
words came out as near the published timings with half a second: the same median in
each, and 517 of 1,943 words more than 0.3 s off against 516. That is 11 seconds for the
model to get through for every ten, instead of 12.

Once all of a recording has been heard, every word is placed again against the whole of
it. For a long surah that is a large search; its two halves, and the two passes that find
where to halve it, don't depend on each other, so they are worked on side by side, on up
to four threads, with the same result.

## Limits

- **Not yet run on a phone.** The app was built and its logic tested on a Mac. Decoding
  the sound, running the model, playback, background work and installing updates use
  Android itself and have only been compiled. That includes starting the engine from the
  app's storage rather than from inside its package. If the engine won't start on a phone,
  the recording being prepared says so, with Android's own wording.
  Two things about the listening rest on how Android behaves and could only be checked
  on a phone: that the engine's own threads take the low priority of the thread that
  makes them, and that a sound still being downloaded can be read from its start by
  Android's decoder (if it can't, the listening waits for the whole of it, as before).
- **One surah per video.** A video with several surahs, part of a surah, or verses
  repeated (as in prayer) won't line up; the app will usually say it doesn't match.
- **Old or echoing recordings** are heard less clearly and line up less tightly.
- **Speed on a phone is unknown.** On the Mac the model runs about 450 times faster than
  the recording plays (the model it replaced ran 25 times faster). A phone is much slower;
  how much is not known.
  While a recording is being listened to, the card on the first screen shows how the
  listening compares with playing it as a figure ("1.3×"), so it can be
  read off a phone. Under 1×, the listening can't keep up with someone playing the
  recording, wherever it starts.
  If a phone listens slower than the recitation plays, playing from the start will
  overtake the listening, and the words stop lighting up until it catches up.
- **YouTube changes.** Reading YouTube without its app depends on NewPipe Extractor
  keeping up with YouTube. When downloads stop working, the fix is a newer version of that
  library in `yt/build.gradle.kts` and a new build, which the app's updater delivers.
- **YouTube's terms and the reciter's rights.** Downloading from YouTube is against its
  terms of service, and a recording belongs to its reciter or publisher. Use this for
  recordings you may keep a copy of.
- **Meanings are in English only**, so they start hidden when the phone is in Arabic.

## Sources

| What | From | Licence |
|---|---|---|
| Quran text (Uthmani, IndoPak and everyday spellings), word meanings, and whichever translations and exegeses the reader chooses | [Quran.com](https://quran.com) API, fetched by the app and kept on the phone; not stored in this repo | Their own terms, and each translation's and exegesis's own |
| Word meanings in Arabic, if the reader chooses them | [QuranEnc.com](https://quranenc.com)'s «اللغة العربية - معاني الكلمات» (`arabic_seraj`), fetched by the app from its API and kept on the phone; not stored in this repo. Shown unaltered, with its source named where it is chosen | QuranEnc.com's terms: may be republished unmodified, with the source named |
| Speech model, for the recordings and for the reader reciting | [HisnLabs Tajweed v2](https://huggingface.co/Hisnlabs/tajweed-v2), int8 ONNX, in [models/tajweed-v2](models/tajweed-v2) and fetched by the app. Its base is the encoder of tarteel-ai/whisper-base-ar-quran; its teacher was Quran Muaalem | Apache-2.0 ([text](licenses/Apache-2.0.txt)) |
| How a recitation is compared with the verse | The rule engine published with that model (`imam.py`), written again in Kotlin | Apache-2.0 ([text](licenses/Apache-2.0.txt)) |
| What each word should sound like (`tajweed_reference.bin`) | Written with [quran-transcript](https://github.com/obadx/quran-transcript), from the Tanzil Uthmani text it carries (Tanzil Project, tanzil.net) | MIT for quran-transcript; Creative Commons Attribution 3.0 for the Tanzil text ([both](licenses/QuranTranscript-MIT-Tanzil.txt)) |
| The morning adhkar (`adhkar_morning.json`) | [Morning and Evening Adhkar Database](https://github.com/Seen-Arabic/Morning-And-Evening-Adhkar-DB) (Seen Arabic), the morning chapter of Hisn al-Muslim, respelt by `tools/make_adhkar.py` | MIT ([text](licenses/AdhkarDB-MIT.txt)) |
| Speech engine | [ONNX Runtime](https://github.com/microsoft/onnxruntime) 1.31.1: its Java classes in the app, its native library in [engine/](engine/) and fetched by the app | MIT ([text](licenses/ONNXRuntime-MIT.txt)) |
| Reading YouTube | [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) | GPL-3.0 |
| Font for the Madinah mushaf script, and for the surahs' names until their calligraphy is fetched (and the adhkar's name) | KFGQPC Uthmanic Script HAFS, King Fahd Glorious Quran Printing Complex | Free to use, copy and distribute; may not be sold or modified ([text](licenses/UthmanicHafs-KFGQPC.txt)) |
| Font for the Amiri and everyday scripts, and the basmala | [Amiri Quran](https://github.com/aliftype/amiri) | SIL Open Font License ([text](licenses/AmiriQuran-OFL.txt)) |
| Font for the IndoPak script | "AlQuran IndoPak by QuranWBW", fetched by the app from Quran.com when that script is chosen and kept on the phone; not stored in this repo. Used only if it is byte for byte the file the app was written against | None stated: their own terms |
| Calligraphy of the surahs' names | Quran.com's surah-name font, fetched by the app on first run and kept on the phone; not stored in this repo. It is used only if it is byte for byte the file the app was written against | None stated: their own terms |

Because it includes NewPipe Extractor, this app's own code is under the
[GPL-3.0](LICENSE).

## Project layout

```
recitation/
├── core/    Pure Kotlin/JVM, unit-tested: words to sounds, listening in pieces, alignment,
│            word timings, surah names and reading them from titles; and for the reader's
│            own voice: the spectrogram, the heard script, breaths and corrections, pitch
├── yt/      Pure Kotlin/JVM: playlists and sound from YouTube (NewPipe Extractor)
├── app/     Android app (Jetpack Compose)
│   ├── data/     The playlists added, the verses from Quran.com, pins and collections, fetched fonts
│   ├── speech/   Where the models and the engine come from, sound decoding, the microphone, ONNX models
│   ├── prepare/  The background work that gets a recording ready
│   ├── player/   Playback service
│   └── ui/       The surah list, playlists, recordings, reading, reciting and voice screens
├── engine/  ONNX Runtime's native library, compressed, for the app to fetch once
├── models/  The tajweed model, for the app to fetch once
├── tools/
│   ├── make_surahs.py            Writes core's list of surah names from Quran.com
│   ├── make_test_recitation.py   Writes the real recitation core's tests align
│   ├── make_tajweed_reference.py Writes what every word of the Quran should sound like
│   ├── make_adhkar.py            Writes the morning adhkar, word by word, from the adhkar database
│   └── make_weight_model.py      Makes the model file with the heavy-or-light output from the published one
└── apk/     Ready-to-install builds
```

## Build

Needs JDK 17 and the Android SDK (platform 35).

```bash
cd apps/recitation
./gradlew :core:test              # unit tests for the logic
./gradlew :yt:test                # downloading, from a stand-in server on this machine
./gradlew :app:testDebugUnitTest  # draws each screen, in both languages and themes, to app/build/screens; also the files kept on the phone, fetching a surah, the player's stop at a verse, and the update's background service
./gradlew :app:assembleRelease    # → app/build/outputs/apk/release/app-release.apk
```

To check that YouTube can still be read (this talks to YouTube, so it isn't part of the
normal tests):

```bash
YT_LIVE=1 YT_URL="https://www.youtube.com/playlist?list=..." ./gradlew :yt:test
```

Builds are for 64-bit ARM phones only (`arm64-v8a`). Minimum Android version: 8.0 (API 26).

## Updates

The app updates itself from this repo. Each time it opens it looks for a newer build, and
a pop-up offers it with an **Update** button when there is one. **Later** closes the pop-up
for now. The version and a **Check for updates** button, which brings the pop-up back, are
at the bottom of the menu on the first screen.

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
- Publishing a build: see [Updates](../../README.md#updates) in the repo's README.

## Permissions

| Permission | Why |
|---|---|
| `INTERNET` | Reading playlists, downloading sound, the verses, the speech model, and the app's own updates. |
| `ACCESS_NETWORK_STATE` | Knowing whether there is a connection: without one, only recordings with everything on the phone are worked on. |
| `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION` | Installing those updates. |
| `POST_NOTIFICATIONS` | Showing progress while recordings are prepared and while an update downloads, and the daily reminder to recite if that is turned on. The work runs without it too; the reminder doesn't. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `WAKE_LOCK` | Keeping that work going in the background. |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Reciting with the screen off. |
| `RECORD_AUDIO` | Hearing the reader recite, to check the recitation and for the voice exercises. Asked for the first time the microphone button is pressed. What is heard is worked on in the phone's memory and is neither kept nor sent anywhere. |
