# 0.10.4

- **Launcher crash fixed:** closing the app drawer no longer crashes the launcher.
- **The orb:** turns faster, always breathes and ripples a little, bubbles faster while Gemma thinks, and pops in and out quicker.

## 0.10.3

- **Now pill on home stays tappable:** a swipe started while search or the drawer was still springing shut could leave search resting a sliver open, which made the Now pill ignore taps until search was opened and closed again. A let-go swipe now always returns all the way.
- **Swiping up:** the Now pill is pressed as one piece, so its content no longer shifts inside it.
- **Page dots:** home and the app drawer share one row of dots; dots are added or removed as the page count changes and the lit dot moves across.

## 0.10.2

- **Chat:** messages start at the top of the chat and each sits in its own bubble, yours on the right in your accent, Gemma's on the left.
- **Model switch:** the ⇄ is bigger and has no button behind it.
- **New chat:** the messages fade out and the chat shrinks smoothly instead of snapping.
- **Leaving the chat:** the text no longer rewraps while the pill shrinks back home.
- **The orb:** sits a little lower, fades in with its dots popping from the middle outwards, swells out and then falls in when it leaves, and bubbles higher while Gemma thinks.

## 0.10.1

- **Switch models in the chat:** the chat's header now has a ⇄ button with the model's name. Tap it to swap between Gemma 4 E4B Uncensored (llama.cpp) and the original Gemma 4 E4B (LiteRT, on the GPU). Switching starts a new chat.

## 0.10.0

- **New AI model:** search's AI now runs the Gemma 4 E4B Uncensored model you downloaded (the `.gguf` in Downloads), through llama.cpp on the phone.
- **Chat:** kept for 1 minute after search closes instead of 3.
- **Pulling down:** always opens search, never the AI chat; the kept chat is one tap on the glyph away.
- **Leaving the chat:** it folds away with the closing pill, more slowly, instead of spilling out of it.
- **Unlocking onto home:** the Now pill drawn back by the unlock pull no longer jumps on its way to its place at the bottom.

## 0.9.24

- **Pulling down on home:** the Now pill always rises into the search field, also when the pull starts right after closing search, instead of sometimes staying at the bottom.

## 0.9.23

- **Unlocking onto home after a long pull:** the Now pill springs straight from where the pull left it to its place on home, its labels returning with it, instead of wandering between the lock and home positions.

## 0.9.22

- **Home and drawer:** swiping up, the icons rise, shrink and fade out in a quick sweep from the bottom up while the drawer's apps rise in from the bottom. Swiping up on the drawer does the same the other way round.
- **Remove:** lifting an icon on home turns the Now pill over to a red "Remove" with an X; drop the icon on it to remove it.
- **Unlocking onto home:** the Now pill springs back in place with a bounce instead of hanging drawn back.
- **Opening search:** the pill travels only as far as the keyboard will put it, with no shoot-up and drop back on the snap.

## 0.9.21

- **One pill:** search and the AI chat are the same pill as the Now pill all the way, with no invisible copy left behind.
- **Search docks:** search sits above the keyboard like the AI chat. Its red bar is gone; drag or tap just above it to see all results.
- **Closing:** the home gesture plays the full close, and the pill no longer seems to blur open from its centre as it returns.

## 0.9.20

- **Chat:** the expanded chat reaches a little higher, and the field no longer moves up for the note.
- **Note:** smaller and fainter, in the gap under the field.

## 0.9.19

- **Chat:** the orb sits higher and the expanded chat reaches further up.
- **Note:** now reads "AI can make mistakes." and sits at the very bottom, under the field.

## 0.9.18

- **AI mode stays:** closing search while in AI mode and opening it again within 3 minutes brings back the AI chat, even an empty one.

## 0.9.17

- **The orb:** it keeps the same size with the keyboard open and sits at the top, below the Now pill. The chat expands up to it, leaving a gap, and its messages fade out at its top edge.
- **Note:** "This is AI, do not fully trust." stands above the chat.

## 0.9.16

- **Chat dragging:** the chat's top follows your finger, with the keyboard open too, instead of jumping.
- **The orb:** it appears in AI mode only, its dots growing in one by one, and shrinks away when you leave. It stays where it is while you drag the chat over it, and the messages flow around it.
- **Placeholder:** each word types itself back out from the end before the next one types in. In AI mode it stays on Ask.

## 0.9.15

- **Closing search:** pulling it up with the keyboard or a chat open now carries the field back into the Now pill, which lands with a small bounce.
- **Search or AI:** tap the search glyph to switch between searching and chatting with Gemma. A question ending in "?" still switches by itself.
- **Chat:** the white line sits on the chat's top edge, with Gemma's name and + moved up beside it. Expanding the chat brings the orb inside it, above the messages. The orb above the field sits a little higher.
- **Pulling down:** icons and widgets move less towards the centre, fade a little and lean a random way each time, then spin away and fade out when search opens. This now works from the app drawer too.

## 0.9.14

- **The orb:** the lines around the search field are replaced by an orb of accent-coloured dots above it, turning slowly in place. While Gemma answers, its dots bubble outwards.

## 0.9.13

- **App names circle their icons:** in the system font, starting at nine o'clock.
- **Pulling down gathers the home screen:** icons and widgets draw towards the centre as they shrink, then pop away with a spin when search opens.
- **Search placeholder:** Search, Launch and Ask now type over each other in symbols, centred on the field.

## 0.9.12

- **Chat with Gemma:** asking now opens a chat that remembers what was said. Your messages stand on the right in your accent colour. The chat stays while search is open and for three minutes after it closes.
- **New chat:** the + at the top right of the chat starts over.
- **Full-height chat:** drag the white line at the top of the chat up to expand it to the whole screen, and down to shrink it again.

## 0.9.11

- **Ask with a question mark:** a search ending in "?" goes straight to Gemma on Enter. The field grows upwards into the answer and moves down to just above the keyboard, or to the bottom of the screen without one.
- **The Now pill slings less:** it is only thrown into Main and back when you open an app from home and leave it again. Unlocking onto home, closing the Dashboard onto home and swiping up on home only move it.

## 0.9.10

- **No freeze in search with Gemma on:** the model no longer loads every time search opens, which stalled the whole screen for a second or two. It loads when you first ask something, and stays ready for three minutes after search closes.

## 0.9.9

- **Dashboard:** the transfer strip no longer shows the download or upload's name.
- **Transfer panel:** opening it from Main leaves the Clock and Status where they are instead of animating them out.
