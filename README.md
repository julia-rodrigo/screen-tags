# Screen Tags

An Android app that keeps your own quotes on your home screen (a widget) and lock screen (black ink, drawn on the wallpaper).

- **Table of quotes:** add, edit, delete, find, and see which have been shown.
- **Random, but nothing is missed:** every quote shows once, in shuffled order, before any repeats.
- **Changes by itself:** every 15 minutes to once a day, or only when you tap ✦.

## Build

`gradle assembleRelease testReleaseUnitTest` (JDK 17+, Android SDK 35). The app lands in `app/build/outputs/apk/release/`.

`private/` is left out of git because it is personal:

- `private/assets/quotes.json`: the starting quotes, a JSON list of strings. Without it the app starts empty.
- `private/screentags.keystore`: the signing key. An update must be signed with the same key, or the phone
  makes you uninstall first, which erases the quotes.
