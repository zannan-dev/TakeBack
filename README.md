# TakeBack

Minimalist text-only Android launcher — native Java, no WebView, no
icons on the home screen. Package `com.zannan.takeback`.

Take back your home screen: just the time, the date, your battery,
and the few apps you actually use, as plain text on black.

## Features

- **Home:** time, date, and battery percent top-left; favourite apps
  as plain text (default: Calls, Tasks). Tap the time for Clock,
  the date for Calendar. Long-press empty space for Settings.
- **Tasks:** built-in focus list — "What is your main focus for
  today?" Add, tick off, delete, clear all. Stored on-device.
- **Favourites:** long-press and drag to reorder; drag to the trash
  at the bottom to remove. Unlimited, everything is free.
- **App list:** swipe left from home with a continuous
  finger-following slide. Text-only A–Z list with an alphabet index
  on the right edge (scrub bubble while dragging), long-press for
  favourites / hide / rename / app info /
  uninstall. Swipe right or Back returns home.
- **Search:** one fixed floating bottom pill shared by home and
  the app list — it stays in place while swiping between them.
  Tapping it on home slides to the app list with search focused;
  type or tap the mic for voice search. Can be hidden in
  Launcher Preferences.
- **Gestures:** fling down for notifications, double-tap to lock
  (optional accessibility service, lock only — reads no content).
- **Home widgets (all optional, off by default):** day/year
  progress bars, screen time, weather, today's calendar events.
- **Settings:** launcher preferences, 11 themes, font choice, font
  size (Small / Medium / Large), hidden apps management.
- **Private Space:** last row of the app list; locked state shows
  no private app names, unlock via system auth, Lock when open.
  Needs Android 15+ and TakeBack set as the default home app.

Permissions for weather (coarse location + internet), calendar,
screen time (usage access), and double-tap lock (accessibility)
are only used when you turn those features on.

## Build

Requires JDK 17 and Android SDK 34 (build-tools 34.0.0).

```sh
./build.sh
```

The script uses `JAVA_HOME` and `ANDROID_HOME` if set, otherwise
looks under `~/workspace/tools/`. Output defaults to
`build/TakeBack.apk`; override with `OUT=/path/to.apk`. Signing uses
`KEYSTORE` if set, otherwise a local debug keystore is generated
(never committed).

Manual pipeline: aapt2 → javac → d8 → zipalign → apksigner.
Min SDK 26, target SDK 34.

## Version

v1.4.21
