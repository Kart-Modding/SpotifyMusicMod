![Spoty Widget](Promotional_art/infographics/banner.png)

**See what's playing without leaving the game.** Spoty Widget puts your song in a corner of the screen: album art,
title, artist and time, in one of eight designs.

> [!NOTE]
> **You do not need a Spotify account, API key or login.** The mod reads the "now playing" information that
> the operating system already gets from the Spotify desktop app.

**Download:** [Modrinth](https://modrinth.com/mod/pjhN6TWN) | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/spoty-widget) | [GitHub Actions](https://github.com/Kart-Modding/SpotifyMusicMod/actions/workflows/build.yml)

![How it works](Promotional_art/infographics/how-it-works.png)

![Features](Promotional_art/infographics/features.png)

![Designs](Promotional_art/infographics/designs.png)

![Colours](Promotional_art/infographics/colours.png)

![Settings](Promotional_art/infographics/settings.png)

![Compatibility](Promotional_art/infographics/compatibility.png)

## Install

1. Download the jar for your loader and game version from [Modrinth](https://modrinth.com/mod/pjhN6TWN),
   [CurseForge](https://www.curseforge.com/minecraft/mc-mods/spoty-widget) or
   [GitHub Actions](https://github.com/Kart-Modding/SpotifyMusicMod/actions/workflows/build.yml).
2. Put it in your `mods/` folder.
3. Start Spotify and play something.
4. Launch the game. The widget appears in the top left corner.

That is all the setup.

### Requirements

| Loader | Needs |
|---|---|
| **Fabric** | Fabric Loader 0.17+ and Fabric API. Mod Menu is optional (it gives you the settings screen), and so is [OneConfig](https://modrinth.com/mod/oneconfig) |
| **Quilt** | Quilt Loader with Fabric API (or QFAPI). Use the `-fabric` jar |
| **NeoForge** | NeoForge for that version. Settings: Mods → Spoty Widget → Config |
| **Forge** | Forge for that version. Settings: Mods → Spoty Widget → Config |

| OS | Status | Source |
|---|---|---|
| **Windows** | ✅ Supported | Media session behind the volume flyout (SMTC), read by a bundled PowerShell helper, or directly through WinRT if PowerShell is blocked |
| **Linux** | ✅ Supported | MPRIS player on D-Bus (`org.mpris.MediaPlayer2.spotify`), read by `gdbus`, with `playerctl` as a fallback |
| **macOS** | ✅ Supported | Spotify (or Apple Music) asked through AppleScript via `osascript`. Allow Minecraft under System Settings → Privacy & Security → Automation the first time |

### Which jar do I need?

Each row ships as `-fabric`, `-neoforge` and `-forge` jars, named
`spotifywidget-<loader>-<mod version>+<version>.jar`. Quilt uses the Fabric jar.

| Jar suffix | Minecraft versions |
|---|---|
| `+1.21.1` | 1.21, 1.21.1 |
| `+1.21.3` | 1.21.2, 1.21.3 |
| `+1.21.4` | 1.21.4 |
| `+1.21.5` | 1.21.5 |
| `+1.21.8` | 1.21.6, 1.21.7, 1.21.8 |
| `+1.21.10` | 1.21.9, 1.21.10 |
| `+1.21.11` | 1.21.11 |
| `+26.1.2` | 26.1, 26.1.1, 26.1.2 |
| `+26.2` | 26.2 |
| `+26.3` | 26.3 |
| `+26.4.1` | 26.4, 26.4.1 |

## When the widget shows

With **Always on**, the widget is visible whenever something is playing. With **15 seconds** or **5 seconds**,
it shows for that long when a track starts and again before it ends. The two "Show at" toggles control each part.

```mermaid
gantt
    dateFormat ss
    axisFormat %S s
    title Timed mode (15 seconds) for one track
    section Track
    Playing               :a1, 00, 60s
    section Widget
    Show at song start    :active, 00, 15s
    Hidden                :15, 30s
    Show at song end      :active, 45, 15s
```

## Settings

Open the settings from Mod Menu (Fabric/Quilt) or from the config button on the Mods screen (NeoForge/Forge),
then choose Spoty Widget. You can also edit `config/spotifywidget.json`.

With OneConfig installed (Fabric jars for 1.21.1, 1.21.11 and 26.1 or newer), the same settings are in its menu, and its
HUD editor can move and resize the widget and the lyrics separately. Turning the lyrics on there moves them out of
the card. Lyrics inside the card move with the widget.

The screen shows a live preview on the left and a searchable list on the right. **Move on screen** opens a
visual editor: drag the widget, scroll to resize, arrow keys nudge, and it snaps to the guide lines unless you
hold Shift.

<details>
<summary><b>All options</b> (click to expand)</summary>

| Setting | Default | Notes |
|---|---|---|
| Widget | ON | Master switch |
| Design | Classic | `Classic`, `Progress bar`, `Compact`, `Above hotbar`, `Vanilla tooltip`, `Card large`, `Card compact`, `Card thin` |
| Round corners | ON | Smooth corners. Off gives Minecraft pixel steps |
| Max width | 240 px | Longer names are cut or scrolled |
| Theme | From album | `Default`, `From album`, `Custom`. Not for Above hotbar and Vanilla tooltip |
| Start from | Lilac | Fills the custom colours from a preset |
| Colours | Lilac preset | Background, song, artist, progress start and end, details |
| Display | Always on | `Always on`, `15 seconds`, `5 seconds` |
| Show at song start | ON | Timed modes, widget and lyrics: show when a track starts |
| Show at song end | ON | Timed modes, widget and lyrics: show for the last seconds of a track |
| Corner | Top left | Any of the four corners |
| Scale | 1.00x | 0.5x to 2x |
| Offset X / Y | 6 / 6 | Distance from the corner |
| Background | 88% | Panel opacity |
| Album art | ON | |
| Timestamps | ON | `00:15 / 03:45` line |
| Equaliser bars | ON | Animates while playing |
| Hide while a menu is open | OFF | |
| Hide when paused | OFF | Hides the widget while playback is paused |
| Dim when paused | ON | Fades the widget while paused |
| Hide when idle | ON | Hides it after 3 minutes paused, adjustable |
| Animations | ON | Pop-up style `Slide`, `Rise`, `Scale`, `Fade`, and its duration. Also the sliding and fading of lyrics |
| Case | As released | `UPPERCASE`, `lowercase`, `Capitalise` |
| Long text | Scroll | Compact and cards: scroll or cut. Scroll speed and wait are adjustable |
| Show lyrics | OFF | Lyrics in time with the song, from [LRCLIB](https://lrclib.net). Songs without synced lyrics show nothing |
| Lyrics place | In the card | `In the card` or `Above hotbar`. The Above hotbar design always uses the second. While lyrics show there, the held item name moves up above them |
| Lyrics display | Always on | `Always on`, `15 seconds`, `5 seconds`. Separate from the widget: if the song info hides first, the lyrics take its place. Hidden while paused |
| Lyrics appear | Ahead of time | `Ahead of time` shows the next lines early. `Per line` and `Per word` show each line or word only once it is sung. Songs without word timing go line by line |
| Word by word | ON | Lights up each word as it is sung. Songs without word timing on LRCLIB light up line by line |
| Estimate words | OFF | Guesses when each word is sung on songs or lines without word timing, from the length of the words. Some words will be early or late |
| Transliterate | Off | Spells lyrics in other alphabets with Latin letters: `Latin only`, `Original (Latin)` or `Latin (Original)`, like `사랑해 (saranghae)`. Japanese readings come from the [IPADIC](https://github.com/taku910/mecab/tree/master/mecab-ipadic) dictionary and can be wrong for unusual ones |
| Lines | 3 | 1 to 5 lines at once |
| Lyrics size / width | 1.00x / 200 px | A line that does not fit scrolls while it is sung. Card large keeps its own width |
| Lyrics panel | ON | Above hotbar: background behind the lyrics |
| Lyrics height | 0 | Above hotbar: moves the lyrics up, or down below zero |
| Lyrics shift | 0 | Above hotbar: moves the lyrics left or right |
| Lyrics timing | 0 s | Shifts lyrics that come early or late by up to 3 seconds |
| Jukebox in widget | ON | Show a playing record instead of the desktop player |
| Pause for jukebox | ON | Pause Spotify while a record plays and resume when it ends |
| Player | Spotify only | Set to "Any player" to also read browsers, VLC, etc. |
| Refresh | 1000 ms | How often the player is polled |

**Reset to defaults** sets every option back to its default. It asks you to confirm first.

</details>

## Playback controls

Set the keys in **Options → Controls → Spoty Widget**. The keys control whatever the system media session
is playing. You do not need an account.

| Action | Default key |
|---|---|
| Next track | <kbd>→</kbd> |
| Previous track | <kbd>←</kbd> |
| Volume up | <kbd>↑</kbd> (repeats while held) |
| Volume down | <kbd>↓</kbd> (repeats while held) |
| Play / pause | not bound |

- **Windows**: track commands go through the media session, so they reach Spotify while the game has focus.
  Volume uses the media volume keys.
- **Linux**: the mod uses `playerctl` if it is installed. If not, it uses MPRIS over `gdbus`, with
  `wpctl`/`pactl` for volume.
- **macOS**: commands are sent to Spotify (or Apple Music) through AppleScript. Volume changes the
  player's own volume.

## Jukebox

```mermaid
flowchart LR
    A["Record starts in a jukebox<br/>within 64 blocks"] --> B{"Jukebox/Records<br/>slider muted?"}
    B -- yes --> X["Nothing changes"]
    B -- no --> C["Widget shows the disc:<br/>song name, 'Jukebox',<br/>spinning record, time left"]
    C --> D["Spotify pauses"]
    D --> E{"Record ends or<br/>you walk out of range"}
    E --> F["Spotify resumes"]
```

You can turn off the widget part and the pause part separately in the settings.

## How it works

<img src="docs/images/how-it-works.svg" alt="Data flow: Spotify desktop app to OS media session to helper process to the mod, with album art lookup" width="100%">

- `media/WindowsMediaSource` starts `powershell.exe -EncodedCommand` with the bundled
  `assets/spotifywidget/nowplaying.ps1`. The script prints one JSON line per poll. If the script stops,
  the mod restarts it with backoff. The encoded script is not affected by the execution policy, and
  nothing is written to disk.
- If PowerShell cannot be started (some antiviruses block it), `media/WindowsNativeMedia` reads the same
  media session directly through WinRT, using the JNA library Minecraft already ships. No process is
  started on this path. Playback controls switch over too.
- `media/LinuxMediaSource` calls `gdbus`/`playerctl` at the same interval.
- `media/MacMediaSource` runs a short AppleScript through `/usr/bin/osascript` at the same interval.
  It checks that the player is running first, so polling never launches Spotify.
- The mod interpolates the playback position between reports. The timer stays smooth, although Windows
  only updates the timeline every few seconds.
- **Album art**: Windows does not give usable cover art. The mod finds the cover by artist and title on
  Deezer, then on the iTunes search endpoint if Deezer has no match. Both are public and need no key.
  On Linux and macOS, Spotify publishes the real cover URL, and the mod uses it directly.
- **Lyrics** (off by default): the mod searches [LRCLIB](https://lrclib.net) by artist and title, and picks
  the version whose length matches the song, preferring one with word timing. It is public and needs
  no key. Other versions of the song are used to correct word timing that is early or late.
- The mod downloads, scales and rounds the album art on a background thread. It uploads the texture on the
  client tick, never during HUD rendering.
- Everything that Mojang renamed between 1.21.1 and 26.4.1 is in `compat/`. Loader entrypoints (HUD layer,
  key mappings, tick/shutdown events, config screen hook) are in `loader/`.
- The mod is client only and never talks to the server you play on.

## Building

GitHub Actions builds every push and pull request (`.github/workflows/build.yml`). Each run attaches
the jars for all versions and loaders as one artifact.

```bash
./gradlew buildAndCollect
```

This builds every version for every loader. The jars go to `build/libs/<mod version>/`.

To build one node, run `./gradlew ":1.21.8-neoforge:build"`. Node names are `<version>-fabric|neoforge|forge`.
To work on the code in an IDE, set the active node with the `stonecutter` Gradle tasks
("Set active version to ...").

<details>
<summary><b>Project layout and toolchains</b></summary>

The project uses [Stonecutter](https://stonecutter.kikugie.dev/) to build every version and loader from one codebase.

| Loader | Toolchain | Buildscript |
|---|---|---|
| Fabric / Quilt | Fabric Loom (via loom-back-compat) | `build.fabric.gradle.kts` |
| NeoForge | NeoForge ModDevGradle | `build.neoforge.gradle.kts` |
| Forge | ForgeGradle 7 | `build.forge.gradle.kts` |

Loader-specific code is only in `loader/<loader>/` and in `//? if fabric`-style Stonecutter conditions.
All other code is shared.

```
src/main/java/dev/karton/spotifywidget/
├── compat/   Mojang renames between 1.21.1 and 26.4.1
├── config/   HudConfig, ConfigScreen, designs and corners
├── game/     JukeboxWatcher
├── hud/      WidgetRenderer, CoverArt
├── input/    MediaKeys
├── loader/   fabric/, forge/, neoforge/ entrypoints
├── media/    Windows, Linux and macOS sources, cover lookup, controls
└── mixin/    HUD text and level event hooks
```

</details>

> [!WARNING]
> ForgeGradle sets up every Forge node when Gradle configures, so the first build is slow.
> Its mapping step needs a 64-bit Java 8. If an old 32-bit JDK 8 is installed, the step runs out of
> memory. Set `JAVA_HOME_8_X64` to a 64-bit JDK 8, or remove the 32-bit one.

## Art

The infographics, their layered PSD files and the screenshots they use are in
[`Promotional_art/`](Promotional_art/README.md). `MODRINTH.md` and `CURSEFORGE.md` are the mod page descriptions.

## License

See [LICENSE](LICENSE). Suggestions or problems? Open an issue or go to [link.karton.dev](https://link.karton.dev/).

## Creator

[![Kartonekk: lifetime downloads on Modrinth and CurseForge](https://github-mc-widget.vercel.app/api/badge/creator)](https://github.com/kartonekk)
