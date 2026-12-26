# Parlour - Solitaire

A classic solitaire collection for Android, inspired by vintage parlour card-game collections. Six games, one cosy parlour: green baize, brass lamps, a little chamber music, and a mentor at your elbow when you're stuck.

[**⬇ Download the latest APK**](https://github.com/sf49ers64/Parlour-Solitaire/releases/latest)

Requires Android 7.0 or later.

---

## The games

| Game | Style | Goal |
|------|-------|------|
| **Klondike** | 7-column classic patience | Stack alternating colours, uncover hidden cards and build each suit from Ace to King. Play Draw 1 or Draw 3. |
| **FreeCell** | Open-deck strategy | All 52 cards are face-up. Use four free cells to untangle the columns and move everything home. |
| **Yukon** | No-stock group moves | Lift any face-up card together with everything on top of it. There's no stock to fall back on. |
| **Pyramid** | Pairs that add up to 13 | Clear Kings on their own and match uncovered pairs summing to 13 until the pyramid is gone. |
| **TriPeaks** | High-streak cascade | Play cards one rank up or down from the waste to clear all three peaks. Longer streaks score more. |
| **Aces Up** | 4-pile discard patience | Discard lower cards of a matching suit until only the four Aces remain. |

Every game has its full rules built into the app.

## Features

- **Tap to play.** Tap a card to pick it up, then tap where it should go. Many cards move with a single tap when there's an obvious home for them.
- **Hints and undo.** Ask for a hint at any time, and undo up to your last 50 moves.
- **Auto-complete.** Once a game is won in all but name, finish it with one tap.
- **Knows when a deal is dead.** If no moves can still help, the game says so instead of letting you cycle the deck forever.
- **Parlour mentors.** Capt. Redbeard, Lady Evelyn or Prof. Barnaby cheer you on, react to your play and deliver the hints.
- **Original soundtrack.** The Grand Parlour Overture plays on the menus; during a game, ten gameplay songs play in random order with smooth fade transitions and no back-to-back repeats.
- **Make it yours.** Four table finishes (Emerald Baize, Crimson Velvet, Admiralty Navy, Walnut Study), a four-colour deck option, haptics, and separate music and sound-effect controls.
- **No ads, no account, no internet needed.**

## Installing

1. Download `Parlour-Solitaire-vX.Y.apk` from the [latest release](https://github.com/sf49ers64/Parlour-Solitaire/releases/latest).
2. Open it on your device. If Android asks, allow your browser or file manager to install unknown apps.

New releases install over the old one and keep your settings.

## Built with AI

Parlour - Solitaire was made with the help of AI, and I'd rather say so plainly:

- **Gemini** (Google AI Studio) generated the original app's code: the six game engines, the interface and the mentors' dialogue.
- **Claude** (Anthropic) reviewed the code, fixed the bugs listed under "What's new in 9.0", added tests and dead-game detection, and set up the automatic release workflow and this README.
- **sf49ers64** came up with the idea, directed the work, tested the app on real devices and decides what ships.

## Building from source

Built with Kotlin and Compose Multiplatform (`:composeApp` shared module targeting Android and Kotlin/Wasm, plus the `:app` Android shell). You'll need JDK 21 and the Android SDK (platform 37).

### Android

```sh
./gradlew :app:assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

The debug build is signed with `debug.keystore` in the project root, which isn't kept in this repository. Put your own there before building (Android Studio can create one, or use `keytool`).

### Web (Browser / WebAssembly)

```sh
./gradlew :composeApp:wasmJsBrowserDistribution
```

The static web app lands in `composeApp/build/dist/wasmJs/productionExecutable/` and can be served from any static host (including **GitHub Pages** via `.github/workflows/pages.yml` once **Settings → Pages → Source** is set to **GitHub Actions**).

## Publishing a release

Releases are built and published automatically by GitHub Actions:

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Push to `main`.

About five minutes later, a release called `v<versionName>` appears with the signed APK attached. Pushes that don't change the version are skipped. You can also start a build from the **Actions** tab with **Run workflow**.

The workflow signs the APK with the key stored in the `DEBUG_KEYSTORE_BASE64` repository secret, so releases install as updates over existing copies.

## What's new in 9.8

- Added four new gameplay tracks — *Conservatory Prelude*, *Mahogany Serenade*, *Teatime Gavotte*, and *Rainy Window Jazz* — expanding the gameplay soundtrack to ten songs.
- Smooth equal-power fade-out and fade-in transitions between gameplay songs, between the main menu and the card table, and when muting, pausing, or resuming.
- Simplified Table music settings to a toggle and volume slider; gameplay music now always randomizes continuously across all ten tracks without back-to-back repeats while keeping the Grand Parlour Overture on the main menu.

## What's new in 9.7

- Replaced the Solitaire Cabinet thumbnails with six custom lamp-lit parlour card-table illustrations (Klondike, FreeCell, Pyramid, TriPeaks, Yukon, and Aces Up) matching the main menu banner.

## What's new in 9.6

- Redesigned all six Solitaire Cabinet game thumbnails into larger, crisper zoomed-in parlour card vignettes with warm brass-lamp lighting and soft shadows that adapt to your chosen table felt.
- Added the GNU General Public License v3.0 (`LICENSE`).

## What's new in 9.5

- Changed the Mentors screen Play buttons to gold.
- Cleaned up the main menu banner: removed the hints & encouragement subtitle and moved the Parlour - Solitaire title down.
- Stacked mentor portraits above names in the mentor selector so Redbeard always shows in full.
- Removed the Evening Parlour Lighting toggle and kept the warm dark parlour theme on by default.
- Replaced remaining "Hoyle" references with "Parlour".

## What's new in 9.4

- Smoother, warmer card flip, draw, and shuffle sounds without scratchy high-frequency hiss, plus refined shuffle timing synced to the opening deal.
- Cleaner gameplay top bar: removed the redundant Hint button, centered the game title, and made the Rules icon white to match the other bar actions.
- Fixed Klondike Draw 3 flicker when drawing, playing from Waste, or recycling the Stock.
- Styled selection boxes in Table settings, Rulebook, and Quick Setup in warm gold (keeping the green volume track).

## What's new in 9.3

- Refined the app icon: removed the outer gold border so the large, bold cards sit cleanly on the green felt without clipping on circular launchers, with proportional adaptive scaling and a Material You monochrome themed icon.

## What's new in 9.2

- Klondike now sends Aces to the Foundations automatically, as FreeCell does.
- A new lamp-lit card table banner on the main menu.
- A new app icon: a brass-framed card table with the Stock, an Ace and a cascade.

## What's new in 9.1

- Cards are dealt from the deck one by one, glide between piles, and flip over when drawn or uncovered.
- Klondike hints look ahead for a real way forward instead of sending you round the Stock, and say plainly when a deal is lost.
- FreeCell sends free Aces to the Foundations automatically.
- Cards you can't play yet are shaded but solid instead of see-through.
- Using a hint no longer makes the table shift.
- A cleaner main menu, with detailed miniature tables on each game's thumbnail.

## What's new in 9.0

- Switching between Draw 1 and Draw 3 mid-game now re-deals with the mode you picked.
- Hints can no longer undo a move you made while the hint was being worked out.
- FreeCell hints no longer go round in circles, and shuffling cards in and out of free cells no longer inflates your score.
- Klondike, FreeCell and Yukon now tell you when a deal can't be won.
- Aces Up: one tap moves a card to the only open pile, and you can tap an open pile first to move any card into it.
- Sound effects stay snappy under rapid taps, and music picks up where it left off when you come back to the app.
- The app asks before you leave or re-deal a game in progress.
- The app drawer shows a clean "Solitaire".

## License

This project is licensed under the GNU General Public License v3.0 — see [LICENSE](LICENSE) for details.
