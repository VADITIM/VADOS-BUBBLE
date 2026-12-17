# 0.49.0

- Keyboard: opening the clipboard history grows the keyboard to one and a half times its height, and a handle fades in at its top; pull it up to make the keyboard as tall as two and a half times its height.
- Launcher search: closing it after the back gesture has put the keyboard away no longer throws the Now pill up to where the keyboard was before it falls into place.
- Notifications menu: the Now pill stays exactly where it stands on home; the system notice icons sit under it with a gap that shrinks to what the screen leaves. The trash and the count stand at the far right of the system notice row, the count above. A system notice shown in the Now pill is 10% narrower.
- App drawer: holding an app no longer leaves the drawer at once; home takes over only once the app is dragged past the threshold, so a hold for the app's menu stays in the drawer.
- Lock screen: locking and quickly waking the phone shows the lock screen entering fresh instead of half reset.
- Editing home: Widgets, Wallpaper and Launcher are drawn like the Dashboard's connection buttons, each in its own colour (green, orange, blue). Home and the wallpaper get a light blur behind every menu, the edit buttons and the launcher sheets.

# 0.48.2

- The app is called VAD/OS: on the home screen, in the app list, in accessibility and keyboard settings, and in the release's APK name (`vados-v<version>.apk`).
- The README describes VAD/OS ANDROID, and the project now lives at VADITIM/VADOS-ANDROID on `main`.

# 0.48.1

- The launcher sheets are far less see-through: the blurred home icons no longer glow through them as coloured blots.
- One dark layer stands behind the edit buttons and every launcher sheet, and grows a little darker when a sheet opens, instead of fading out and back in so home looked redrawn. It no longer goes missing behind the Launcher sheet.
- The image app for wallpapers is chosen in the Settings app, under the new Launcher section, with each app's package under its name so two apps called Gallery can be told apart. The Launcher sheet no longer lists it.

# 0.48.0

- Choosing a wallpaper no longer goes through the system's crop screen, which showed the image shifted left and moved it again once set: the picked image is shown full screen exactly as it will stand, with Cancel and Set as pills at the bottom and no dark band.
- The Wallpaper sheet is as tall as the Widgets sheet and fills with the wallpaper itself. At its top, Home and Lock switch between the two wallpapers, sliding the view to that side, and Choose changes only the one shown. The link between them makes the lock screen use the home wallpaper, and Choose then sets both.
- Debug mode also fills the Notifications menu with six made-up notifications, each from a different made-up app, in place of your own.
- The Notifications menu darkens the screen behind it as the Dashboard does.

# 0.47.1

- Pushing the Dashboard up no longer waits for you to let go: past a short push it plays its whole leave by itself.

# 0.47.0

- Launcher settings has a Debug mode: home and the app drawer show made-up apps on a home of their own, so the launcher can be recorded without your apps or layout. Turning it off brings your home back untouched.
- Wallpaper → Choose searches for the image in an image app you pick in Launcher settings, VADOS Gallery by default, then lets you crop and set it.

# 0.46.1

- The Now pill keeps the place it has on home when the Notifications menu opens, with or without system notices; the notice icons sit in the room under it.

# 0.46.0

- Holding home to edit darkens it with a plain overlay instead of redrawing the wallpaper and home in lower quality; only the Widgets, Wallpaper and Launcher buttons stand over it.
- The Launcher, Wallpaper and Widgets sheets grow out of the Now pill: its face leaves first, its body expands into the sheet, then the sheet's parts come in.
- Closing a sheet shrinks it back into the Now pill where it stands, without overshooting, and the pill's face returns; it no longer reads as several pills stacked.
- Dragging the bar at the top of a sheet plays it back toward the Now pill under your finger instead of sliding the sheet down; let go far enough and it closes into the pill.

# 0.45.1

- The Notifications menu's system notice icons stand centred and a little lower, and no longer push the Now pill up.
- Tapping the Now pill while the Notifications menu is open no longer vibrates.
- Closing a system notice on the Now pill no longer throws the pill sideways as it shrinks.
- The menu's cards and clear button follow the Now pill as it opens and shuts, frame by frame.

# 0.45.0

- Settings rows that open show a down arrow at their far right, which turns over as the row opens and closes.
- The subtitles under each settings page's title (such as "Typing, keys and feel") are gone.
- The Dashboard's weather rows each sweep in on their own, slightly one after another, instead of under one bar.
- The Dashboard's Connections picker in settings lays its buttons two to a row, as the Dashboard does.
- Dashboard → Position adds X and Y for the toggle buttons and the Now pill while the Now pill is expanded, and lists weather, connection buttons, sliders, toggle buttons, Now and battery in that order.

# 0.44.0

- Keyboard → Colours has three more colours: function keys, the clipboard icon and the most probable word.
- Every Keyboard tab starts with its own Try keyboard card, a single button that opens and closes the keyboard without a text field.
