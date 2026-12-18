# Parlour - Solitaire

A classic solitaire collection for Android, inspired by vintage Hoyle PC game packs: Klondike (Draw 1 / Draw 3), FreeCell, Yukon, Pyramid, TriPeaks and Aces Up, with hints and illustrated parlour mentors.

## Download

Get the latest APK from the [`apk`](apk) folder: [Parlour-Solitaire-v9.0.apk](apk/Parlour-Solitaire-v9.0.apk).

## Building

Built with Kotlin and Jetpack Compose (min SDK 24, target SDK 36).

```sh
./gradlew assembleDebug
```

The debug build is signed with `debug.keystore` in the project root, which isn't stored in this repository; put your own there (or create one with `keytool`) before building.
