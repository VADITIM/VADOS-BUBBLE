# 0.18.5

- **Samsung's call pill is hidden for real:** 0.18.4 flipped a QuickStar switch that turned out to cover a different chip; the call pill around the clock is now switched off through the status bar itself, while Shizuku is running.

# 0.18.4

- **No Samsung call pill or Do Not Disturb icon in the status bar:** the app hides SystemUI's call chip beside the clock and the DND icon every time it starts, so the bubble is the only thing showing them.

# 0.18.3

- **Softer edge on lock-screen notifications:** a card's blur no longer stops in a hard line where it starts fading; the blur thins in steps across the fade.
- **Shorter shade under the status bar:** the dark band at the top reaches 20 % less far down.

# 0.18.2

- **Text shortcuts:** Keyboard › Typing › Text shortcuts takes a shortcut and the text it stands for. Type the shortcut and press space and it is replaced (mfg → Mit freundlichen Grüßen); Backspace straight after brings the shortcut back.
- **Keyboard transparency:** Keyboard › Colours › Transparency sets how much of the blur shows through the keyboard's background, 0–100 %.
- **Cursor up and down:** sliding up or down on space moves the cursor a line at a time, with the same soft click; sideways still moves it by characters.
- **Vibration strength in 1 % steps** instead of 10 %.

# 0.18.1

- **− and + are back** under every slider, and repeat faster while held.
- **No more accidental changes:** a slider only moves when you drag its knob or tap its arc; a swipe across it scrolls the page instead.

# 0.18.0

- **Settings, reorganised:** the old Settings tab is now General (colour, Main, Clock and Status, behaviour) and Dashboard (everything the Dashboard draws); Keyboard and Motion have their own tabs. Fonts and status icon sizes sit with the bubble they style.
- **Navigation at the top:** icon tabs where the open one grows to show its name, with a row of the screen's groups under it that jumps to a group and follows as you scroll.
- **Grouped layout:** titled groups of cards, on/off settings as switches.
- **Half-circle sliders:** drag along the arc, or type a value into the field between the minimum on the left and the maximum on the right.
- **Calmer entrances:** the background slices are gone; a screen arrives row by row instead of as one block.

# 0.17.2

- **Cursor slide clicks per word:** sliding on space now gives one soft click each time the cursor reaches a word, not one per character, and nothing over spaces. It is off when the Space and cursor vibration is off.
- **Backspace, then space, corrects again:** Backspace after an autocorrection still brings your word back, but space corrects it again. To keep your word, tap it in quotes in the bar.
- **Suggestions follow your grammar:** after habe, ist or have the suggestions lean to participles (gelesen, finished), after kann, will, werde or zu to infinitives, after will, to or did away from -ed and -ing, and when your text is in the past tense, to past forms. After ich, du, er, wir or ihr the verb form that fits comes first, and a regular verb missing from the word list is built for it (du kochst).
- **German compounds are built:** when no listed word fits, a noun plus the start of another is completed into one word (Liebesbri → Liebesbrief).

# 0.17.1

- **Fingerprint unlocks like the swipe:** holding the sensor swiped Samsung's lock screen away behind the cover, so Samsung played its own exit and its lock wallpaper faded out after the slide. The hold now unlocks the same way the swipe does, and Samsung's lock screen disappears at once under the slide.

# 0.17.0

- **Autocorrect you can trust:** it only replaces a word when the fix clearly wins. It never touches a word you typed right, a name in the middle of a sentence, an address, a word after a digit, @, slash or dot, or anything in a web address, email or search field. A word you once took back is never corrected again. On the typing bench this halved the wrong corrections and cut the words left wrong from 11 % to 9 %.
- **You see what it will do:** while a correction is waiting, the bar shows it first and your own word in quotes last; tap the quoted word to keep it. A corrected word is underlined for a moment, and tapping it later offers your original first.
- **Missed spaces:** "thisis" → this is, and a c, v, b or n hit instead of space ("Ichvwollte") → Ich wollte. German compounds, separable verbs and verb forms the word list lacks (Fitnessstudio, nachschauen, nimmst) count as words.
- **The previous word stays open:** if the next word shows a correction was wrong, the correction is swapped once.
- **Keys you can always hit:** a tap in the inner 60 % of a key is that key, however much the likely next letter has grown. The engine learns how widely you tap each key, not just where, and trusts quick taps a little less.
- **You decide what it learns:** hold a suggestion and tap Forget to remove it. A new word is only suggested after you typed it twice, and nothing is learned from pasted text or address fields. Settings → Keyboard → Learned words → Clear wipes everything learned.
- **Faster:** the slowest guesses take a third as long (26 → 8–10 ms on the PC).

# 0.16.5

- **Fingerprint slides like the swipe:** a fingerprint unlock faded the lock wallpaper out instead of sliding it away, because home or the app showed up a moment before the phone reported itself unlocked and was taken for a call over the lock screen. Both now play the same slide.

# 0.16.4

- **Fingerprint unlock slides once, cleanly:** the home copy now rises slower when nothing was pulled, the lock wallpaper no longer comes back whole once the slide ends, and the cover waits until Samsung's own lock screen has gone, so its wallpaper no longer flashes up and fades a second time.
- **Unlocking into an app shows the app:** when an app was open behind the lock screen, it slides in under the lock wallpaper instead of the home wallpaper, from a screenshot taken every 2 s while the app is in front. On a locked phone that still asks for a fingerprint or PIN the pull keeps showing the home wallpaper, so the app's content is never shown before you unlock.

# 0.16.3

- **Lock screen notifications between the clock and the sensor:** the cards no longer wrap around the clock. They sit in the room from the clock down to the fingerprint sensor and fade out as soon as they pass either edge, drawn behind the clock and the Now pill.
- **No more faded cards after waking:** the cards at the top and bottom of the lock screen list sometimes stayed faded after the screen came on until it was turned off and on again; the fade now follows the list.

# 0.16.2

- **Bigger typos caught:** "wbats" → what's, "nixht" → nicht, "firl" → girl; ae, oe, ue and ss spell ä, ö, ü and ß ("schoen" → schön).
- **Autocorrect:** a word neither dictionary knows is replaced on space when one correction clearly wins; Backspace right after brings your word back and remembers it.
- **Fix a word by tapping it:** put the cursor in or after a word and the bar offers replacements; picking one jumps to the next misspelled word.
- **Dividers** between the suggestions.

# 0.16.1

- **Search asks the web, not the AI:** Enter in the search field opens the first found item, and with nothing found searches the web, even for a question ending in ?. The AI answers only in AI mode.

# 0.16.0

- **A real prediction engine, no AI model:** suggestions now weigh where your finger actually landed on each key, catch missed, extra, doubled and swapped letters ("teh" → the, "im" → I'm, "cafe" → café), and rank words by a proper language model that mixes the German and English sentence tables, your own words and word sequences, words already in the text, and words you tend to write together. It learns how you miss keys and adjusts to it. German nouns keep their capital.

# 0.15.11

- **Fingerprint unlock goes once:** after a fingerprint unlock the lock screen could come back for a moment and slide out again, showing the home wallpaper copy a second time; it now leaves once and stays away until the screen goes off.
- **Weather comes in sooner:** in the Dashboard the weather line appears after 80 ms instead of 160 ms.

# 0.15.10

- **Copy and paste icon centred:** the icon of the two-finger pull now lands in the middle of the keyboard instead of stopping below or above it.

# 0.15.9

- **Home waits for the lock screen:** after an unlock, home's enter animation used to start before the home wallpaper copy had gone, so the copy hid it; it now starts the moment the copy disappears, on a swipe and on the fingerprint alike.

# 0.15.8

- **Auto capitalisation switch:** Settings → Keyboard → Typing turns the automatic capital at the start of a sentence on or off.
- **Function key widths:** Settings → Keyboard → Keys sets the width of Shift, Backspace, Space, the symbols key and Enter, in letter keys.

# 0.15.7

- **Close pull follows the finger:** pulling the top edge down to close the keyboard trailed the finger by half; it now moves with it.
- **The keyboard gives under two fingers:** a two-finger pull up or down moves the whole keyboard a little with the fingers, as a bubble does under a swipe, and it springs back when let go.

# 0.15.6

- **Suggestions scale in:** each character of a new suggestion fades and grows in, one after another; letters a suggestion keeps from the one before stay still.

# 0.15.5

- **Smarter next words:** suggestions now know which words usually follow the last one or two you typed, learned from millions of German and English sentences (Tatoeba, Leipzig Corpora Collection). Suggestions appear at the start of a sentence too, and what you type teaches it the same way.

# 0.15.4

- **No more stuck pop-ups:** a key whose touch was taken over by a two-finger or close pull stayed pressed with its pop-up showing; it now lets go.
- **Snappier typing:** reading the text, auto shift, word search, learning and vibration no longer run on the thread that draws the keys.
- **Knows which language you write:** the last words before the cursor decide whether German or English suggestions come first, and learned words remember their language.

# 0.15.3

- **No number row:** the digits are the swipe down on q–p again; @ is on s and + on h.
- **Swipe down vibrates on typing:** a second character typed by swiping down vibrates when it is typed, as well as when the swipe reaches it.
- **Suggestions replace the whole word:** tapping a suggestion with the cursor inside a word replaces all of it, not just the part before the cursor.

# 0.15.2

- **Choose your second characters:** Settings → Keyboard → Keys → Second characters: tap a key, then pick from 140-odd characters or None. A dot marks Samsung's; Reset all goes back to them.
- **Key pop-up:** a pressed key shows a bigger copy of itself above it, with the second character once you have swiped down.

# 0.15.1

- **Samsung's alternate keys:** a number row above the letters, and the second characters on the letters are the ones Samsung's German keyboard puts there; the symbols page gets a row of % ^ ~ < > [ ] { } |.

# 0.15.0

- **A vibration for each kind of touch:** keys, space and the cursor, function keys, the swipe down and the two-finger gesture each have their own vibration and strength in Settings → Keyboard → Vibration. A held backspace vibrates for every character it deletes.
- **Keys your way:** key height, where the character and the second character sit (drag them on a live preview), and the colours of the keys, characters, second characters and the tap outline.
- **Editing gestures:** Shift + Backspace deletes whole words. Hold space and slide to move the cursor; hold shift as well, or tap it first, to select as you slide.
- **Pull down to close:** drag the keyboard's top edge down and let go to close it.
- **Copy and paste you can see:** the two-finger pull darkens the keyboard and shows a copy or paste icon moving with it.
- **Typos forgiven:** a letter hit on a neighbouring key keeps the word suggested ("hek" still suggests "hello").
- **The next key is easier to hit:** the letter you are most likely to type next gets a slightly larger touch area.
- **Tidier Settings:** the Keyboard group has sections, vibrations and colours fold into rows that open when tapped, and every slider ticks as it moves, stretches at its ends, repeats while − or + is held and shows Reset only once changed.

# 0.14.0

- **Word suggestions:** three German and English suggestions above the keys, for the word being typed or, after a space, the word likely to come next; tap one to put it in with a space. The keyboard learns the words and word pairs you type (never in password fields or incognito fields) and ranks them higher.
- **Fast typing no longer lost to two fingers:** two fingers down at once counted as the two-finger copy and paste gesture and swallowed both keys; the gesture now waits until both fingers move the same way, so overlapping taps type.

# 0.13.9

- **Two-finger copy and paste:** pull down on the keyboard with two fingers to select and copy the whole input; push up with two fingers to paste.

# 0.13.8

- **Keyboard clipboard:** a button above the keys opens everything copied (text and images) in place of the keys. Tap to paste, hold to pin or delete, Clear removes everything not pinned. Pinned clips stay on top; passwords are never kept.

# 0.13.7

- **More typing vibrations, felt on tap:** eleven to choose from (Off, Tick, Soft tick, Click, Double, Triple, Bubble, Rise, Fall, Spin, Thud); tapping one in Settings plays it, and moving the strength plays the chosen one.
- **Keyboard on and off:** Settings → Keyboard → VAD/OS Keyboard switches it on as the phone's keyboard, or off back to the keyboard used before.

# 0.13.6

- **German keyboard layout:** 11 keys a row with ü after p and ö ä after l; swipe down for digits on the top row, ß on s and punctuation elsewhere.
- **Typing vibration in Settings:** a Keyboard group chooses the vibration (Off, Tick, Soft tick, Click, Double) and its strength.

# 0.13.5

- **Swipe down for a second character:** every letter key shows a small second character in its corner: digits on the top row (ü on u, ö on o), ä ß and punctuation below, ? on the comma and ! on the period. Pull down on the key and it slides into the middle with a tick; let go there to type it.

# 0.13.5

- **Notifications turn into the pill on unlock:** under the unlock pull each card faded out while a separate dark pill grew inside it on another path; the card itself now becomes that pill, in its own outline, and only its text fades.

# 0.13.4

- **Search back above the keyboard:** search remembered the tallest keyboard it had ever seen, so the full-screen keyboard of 0.13.0–0.13.2 left the search pill under the status bar; the remembered height now follows the keyboard once it has stood still.

# 0.13.3

- **Keyboard at the bottom, really:** the panel's blur layer stretched it to the whole screen height, so the keys still stood at the top and the whole screen took the keyboard's touches; the panel is only as tall as its keys now and sits at the bottom.

# 0.13.2

- **Home's wallpaper keeps rising on release:** letting go of the unlock pull past the threshold no longer slides the lock wallpaper up; home's wallpaper carries on rising over it to the top, as it did while held. A fingerprint unlock plays the same rise from the bottom.
- **Softer unlock blur:** the lock wallpaper and home's wallpaper blur less (10 px instead of 24 px by default), and the blurred copy of home's wallpaper clears as the unlock finishes, so nothing snaps from blurred to sharp when it goes.
- **Home enters after the copy:** home's unlock (zoom and icons settling) waits until the copy is gone, instead of playing unseen under it.

# 0.13.1

- **Keyboard at the bottom:** the keyboard stood at the top of the screen; it sits at the bottom now.

# 0.13.0

- **Own keyboard:** VAD/OS Keyboard is a system keyboard of its own: a floating panel with a border and a blur behind the panel only, QWERTZ letters and a symbols layer, shift, caps lock on a double tap, capitals at a sentence start and a repeating backspace. Swipe-down keys, clipboard and prediction follow.

# 0.12.24

- **Interpolator under the preview:** in the Animations tab a section's curve choice now sits below its preview.

# 0.12.23

- **Previews at the bottom:** in the Animations tab each preview now stands under its section's numbers and scrolls with the page, no longer pinned to the top (the change itself went out inside 0.12.22's commit).

# 0.12.22

- **Home's wallpaper copy leaves with the lock wallpaper:** the blurred copy of home's wallpaper under the unlock slide stayed a second or two after the lock wallpaper had slid off, covering home's unlock; it now goes the frame the lock wallpaper's edge passes the top of the screen.

# 0.12.21

- **Previews halve as they pin:** in the Animations tab a preview no longer pins at its full height; from the moment it reaches the top it shrinks to half over the next stretch of scrolling, so more of its numbers fit under it.
- **Full-width containers:** every settings container now reaches both edges of the screen, with less padding inside.

# 0.12.20

- **Home's unlock no longer hidden:** the lock screen's blurred copy of home's wallpaper stayed over home until the lock wallpaper had slid away, hiding home's own unlock; it goes the moment home's unlock plays, on a released pull and on a fingerprint alike, and the lock wallpaper slides off over the real home.

# 0.12.19

- **Animations tab tidied:** a preview stops just below the status bar instead of sliding under it; each section's numbers are a three-wide grid of tiles, each with its name, value, Reset, − and + and a vertical slider down its side; the interpolator's curves sit in one box below.

# 0.12.18

- **Home's wallpaper at one scale:** the lock screen's stand-in for home's wallpaper now follows home's own unlock zoom and blur, so the two draw at the same scale and hand over without a jump; it no longer fades out, it is simply taken away.
- **No lock wallpaper flash on fingerprint unlock:** the cover stays until home's unlock is actually playing, so the keyguard's wallpaper no longer shows through for a moment.
- **Smoother unlock pull with notifications:** the cards drop their blur while the unlock is being pulled.
- **No "Nothing waiting":** an empty notification list shows nothing.

# 0.12.17

- **Held unlock pull merges like the release:** while the unlock is held, the cards no longer stay scaled glass cards; each turns into the same liquid pill that pours into Main on release, narrowing and squashing by how far its spring has come, and the release carries on from exactly that shape.

# 0.12.16

- **No black flash after the unlock:** the lock wallpaper's slide-out ended on a black frame, since home's wallpaper faded out over the cover's black background; the black is cleared as the slide starts, so the real home shows through.

# 0.12.15

- **Unlock slice follows the pull:** the lock wallpaper's rounded bottom edge is a spring chasing the whole pull plus a lead by its speed, with no limit to how far it goes.
- **Blur crosses over:** home's wallpaper starts blurred and clears as the slice rises, while the lock wallpaper blurs out (Lock blur in the Unlock animations).
- **Slide out, not fade:** once unlocked, by fingerprint or a released pull, the lock wallpaper slides out past the top on its rounded edge over Lock exit and Lock interpolator, which the preview now shows; Lock travel is gone.

# 0.12.14

- **Main stays a pill on Now → Main:** Main no longer shrinks to the punch-hole circle while the Now pill flies home; it stands as its own pill and catches the drop.

# 0.12.13

- **Fingerprint unlock animation:** lighting the screen resumed home for a moment before the keyguard was back, which used up the unlock, so a fingerprint unlock afterwards played nothing; the unlock now plays on the unlock broadcast itself, fingerprint or swipe.
- **Lock wallpaper clips up:** while the unlock is pulled, the lock wallpaper's bottom edge rises with the finger on slightly rounded corners, revealing home's wallpaper behind it, blurred and zoomed as home starts its unlock.

# 0.12.12

- **Procedural unlock pull:** the lock screen's cards no longer rise and shrink as one block by a fixed amount. Each card is its own spring drawn toward Main by the pull: it keeps closing in and shrinking for as long as the finger moves, the far cards trail the near ones, a fast pull stretches them, and the snap's kick bounces each one on its own.
- **Motion principle:** motion is simulated from state, gesture and physics rather than played; recorded in the motion rules for every animation that follows.

# 0.12.11

- **Unlock animation plays:** home resumed a moment before the keyguard reported itself gone, so the unlock was dropped whenever the unlock broadcast came first; it now plays on every unlock onto home.
- **Preview lock screen:** the clock stands top left as on the phone, in its own font, hours over minutes with the seconds beside them, and leaves the way the real one does, each figure rolling up past the top edge from the hours to the seconds.
- **Previews:** no grid behind the phone; each section's phone sticks to the top while its sliders scroll under it, and a tap restarts it at once from the motion itself.

# 0.12.10

- **Animations tab:** the tuning moved out of the launcher into its own tab in the app, beside System, Settings and Debug. Every section has a 9:16 preview that draws this phone's real boxes to scale (Main, the Now pill, the field, the dock), replays on a tap and restarts when a slider is let go, a chip changes or a section is reset; sliders take decimals and have − / + steps.
- **Now pill apart from the launcher:** the pill becoming the search field and its open/close on home have their own springs and duration, so tuning the launcher no longer moves the pill.
- **Unlock animation:** unlocking onto home lifts the lock screen up as it fades, while home zooms down into place from a larger size, the wallpaper comes out of a blur and zoom, and the icons settle into the grid from the middle out on a crisp spring. Every part is tunable under Launcher → Unlock.

# 0.12.9

- **Animation tuning:** Launcher → Animations opens a tuning page in the style of One UI's Home Up: each motion has a live looping preview, sliders for damping, stiffness, durations, draw-back and arc, interpolator choices, and a Reset. It covers Main → Now, Now → Main, Now → App, App → Now, the launcher's springs and home's recede with its wallpaper zoom; every change applies at once.

# 0.12.8

- **Now pill:** shows Media instead of the next alarm, and picks up a new song or a play/pause at once instead of 1–6 s late.

# 0.12.7

- **Launcher round 2:** the sweep runs row by row from the bottom right; a subtler shared landing lift; drawer icons scale out into search; page dots scale-pop from the lit dot and the drawer keeps its page; the drawer's menu dots stay still; the find highlight fades and wiggles.

# 0.12.6

- **Apps open out of the Now pill:** a hold on home grows the playing app out of the pill's box while the pill grows with it and fades, and the media goes back to Main without a flight. Coming home again, the pill takes the screen's box and retracts into its own shape.

# 0.12.5

- **Now pill, media only:** the Alarm, Uptime and Moon tabs are gone for now, so a sideways swipe skips tracks again with the player's own animation. Scrubbing the timeline grows the wave about its middle while the times stay put. A hold that opens the app on home slings the pill into Main with the haptic.

# 0.12.4

- **Recents from home:** the Now pill leaves the moment the system swipe pauses home, instead of a second later, and home recedes as it goes: its pages shrink slightly and the wallpaper zooms out, springing back on return.

# 0.12.3

- **First pull to search after a launch:** the keyboard's height is kept across launches, so the Now pill no longer bounces towards the middle before settling on the first pull down.

# 0.12.2

- **One Now pill height:** the lock screen's Now pill stands exactly where home's does, and the Dashboard drops as a whole by the same amount so its Now pill does too; only the weather line stays where it was.

# 0.12.1

- **AI chat fixes:** messages pop into place; + no longer crashes on a negative chat height; the orb stands 16 dp higher; the orb's leave reverses and follows the close.

# 0.12.0

The 2026-12-03 braindump (roadmap Phase Q), all six batches at once:

- **Dot Matrix:** the orb leaves over 1.1 s, dot by dot from the outermost ring, and its state label un-types as it goes.
- **AI chat:** replies fade in as a wave with no caret; messages in shaped containers at most 90% wide; long-press copies; an empty chat is only the input; both ends fade; a tap enlarges, + shrinks; the switch glyph centred; the send flies and drops the keyboard; a 10% blur behind the AI pill, search and drawer; checks run to their end with a Checking ring around the orb; inference on all cores with a speed log.
- **Lock screen:** a still hold keeps the Now pill put; the clock keeps rising with the pull; the media art travels as one piece; the Now pill pops in first; a tapped card floods from the tap; a background tap returns a focused card; AOD-only notices stay off the cover.
- **Launcher:** the pull-up sweep runs right to left; the drawer close no longer bounces home; the Now pill stays still on pull-up; pull-down dips the icons and zooms the wallpaper; page and menu dots pop in and out in turn; a pull down on the AI or search pill closes it; hold a found app to delete, find or place it.
- **Now pill:** a still lift turns the Remove face back; home pulls answer at once after leaving an app; Telegram media never reaches a pill; the last song persists and resumes.
- **General:** the debug build compiles ahead of time (no longer debuggable) and long-run leaks are stopped; the Dashboard volume slider steps by 1.
