<div align="center">
  <img src="assets/banner%20dark.png" width="1000" alt="Convx poster with the words Just Listen and a phone displaying the music player">
  <h1>Convx</h1>
  <p><strong>An open-source Android music player with a calm, glass-inspired interface.</strong></p>
  <p>
    <a href="https://trendshift.io/repositories/98501?utm_source=trendshift-badge&amp;utm_medium=badge&amp;utm_campaign=badge-trendshift-98501" target="_blank" rel="noopener noreferrer">
      <img src="https://trendshift.io/api/badge/trendshift/repositories/98501/daily?language=Kotlin" alt="cosmictaserdev-creator/Convx | Trendshift" width="250" height="55">
    </a>
  </p>
  <p>
    <a href="https://github.com/cosmictaserdev-creator/Convx/releases/tag/2.0.4-nightly">
      <img src="https://img.shields.io/badge/Download-Nightly%202.0.4-5268D8?style=for-the-badge&logo=android&logoColor=white" alt="Download Convx Nightly 2.0.4">
    </a>
    <a href="https://github.com/cosmictaserdev-creator/Convx/stargazers">
      <img src="https://img.shields.io/github/stars/cosmictaserdev-creator/Convx?style=for-the-badge&logo=github&color=1e1e2e" alt="Convx stars on GitHub">
    </a>
    <a href="https://github.com/cosmictaserdev-creator/Convx/forks">
      <img src="https://img.shields.io/github/forks/cosmictaserdev-creator/Convx?style=for-the-badge&logo=github&color=1e1e2e" alt="Convx forks on GitHub">
    </a>
    <a href="https://github.com/cosmictaserdev-creator/Convx/releases">
      <img src="https://img.shields.io/github/downloads/cosmictaserdev-creator/Convx/total?style=for-the-badge&label=total%20downloads&logo=github" alt="Total Convx release downloads">
    </a>
  </p>
  <p>
    <a href="https://ko-fi.com/cosmictaser">
      <img src="https://img.shields.io/badge/Support-Ko--fi-FF5E5B?style=for-the-badge&logo=ko-fi&logoColor=white" alt="Support Convx on Ko-fi">
    </a>
    <a href="upi://pay?pa=cosmictaser%40okicici&pn=CosmicTaser&cu=INR">
      <img src="https://img.shields.io/badge/Donate-UPI-6B4EFF?style=for-the-badge" alt="Donate via UPI">
    </a>
  </p>
  <p><strong>UPI ID:</strong> <code>cosmictaser@okicici</code><br><strong>UPI payment link:</strong> <code>upi://pay?pa=cosmictaser%40okicici&amp;pn=CosmicTaser&amp;cu=INR</code></p>
  <p>
    <a href=".github/CONTRIBUTING.md">Contributing</a> ·
    <a href="https://discord.gg/Ejeb4cmzfd">Community</a>
  </p>
  <p>
    <img src="https://img.shields.io/github/license/cosmictaserdev-creator/Convx?style=flat" alt="GPL-3.0 license">
    <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat&logo=android&logoColor=white" alt="Android 8.0 and later">
  </p>
</div>

> [!CAUTION]
> **Nightly 2.0.4 is the build to use right now.** Download it from [GitHub Releases](https://github.com/cosmictaserdev-creator/Convx/releases/tag/2.0.4-nightly). Nightlies are pre-release builds, so expect the occasional rough edge. A refreshed Stable release will follow once the remaining issues are fixed.
>
> The project website is being reworked, so download from GitHub Releases for now.

Convx brings music discovery, playback, lyrics, and your library together in one Android app. It is built with Kotlin, Jetpack Compose, and Media3, with custom Cupertino-style controls and Liquid Glass surfaces.

## Features

### Playback

- Browse and stream music through Convx's InnerTube client.
- Keep listening in the background with notification, lock-screen, and Android Auto controls.
- Save music for offline listening and manage a local library.
- Build queues and playlists, set a sleep timer, change playback speed, and use the equalizer.
- Use crossfade, Automix, and DJ-style transitions.

### Lyrics and artwork

- Follow synchronized lyrics with word-level highlighting.
- Explore animated artwork and album-inspired colors.
- Browse lyrics from multiple providers.

### Library and integrations

- Browse local music and network shares, including SMB and WebDAV.
- Import playlists from Spotify.
- Connect Discord Rich Presence, Last.fm, music recognition, and Listen Together.

### Convx interface

- Frosted, refractive glass surfaces for menus, sheets, and floating controls.
- Cupertino-style controls built for Convx's HIG and Android interaction patterns.
- Adaptive themes and layouts for phones and wider screens.

## Download

- **Nightly 2.0.4:** [Download from GitHub Releases](https://github.com/cosmictaserdev-creator/Convx/releases/tag/2.0.4-nightly). Nightlies are pre-release builds and may be unstable. On a 32-bit-only phone (for example Galaxy A13) that says "app not compatible", download the `arm32` APK from the same release.

The project website is being reworked. Use GitHub Releases for downloads for now.

Convx supports Android 8.0 (API 26) and later. Install APKs only from sources you trust. Android may ask you to allow installation from the app you used to download the APK.

## Project structure

Convx is a Gradle multi-module Android project. Keep code in the module that owns the capability, and use its existing public APIs when another module needs it.

| Path | Responsibility |
| --- | --- |
| `app/` | Android application, screens, ViewModels, navigation, playback service, persistence, and app wiring. |
| `hig/` | Shared Cupertino-style controls, theme primitives, accessibility helpers, and glass utilities. |
| `innertube/` | InnerTube client and related models. |
| `lyrics/` | Lyrics providers, parsing, and lyrics support. |
| `canvas/` | Animated canvas and catalog features. |
| `artwork/` | Artwork loading, caching, and transitions. |
| `spotify/` | Spotify authentication and playlist import. |
| `integrations/` | Discord, Last.fm, music recognition, and related integrations. |
| `network-storage/` | SMB and WebDAV music sources. |
| `spine/` | Add-on module hosting and lifecycle. |
| `listen-together-server/` | Server component for Listen Together. |

The Android app uses Jetpack Compose for UI, Media3 for playback, Room for the local library, and DataStore for preferences. App modules are wired through Koin, the single dependency injection container.

## Build locally

### Requirements

- JDK 21
- Android Studio with Android SDK 37 installed
- Android NDK for native components

Clone the repository, open it in Android Studio, and let Gradle sync. To build a debug APK or run unit tests from a terminal:

```bash
./gradlew :app:assembleUniversalFossDebug
./gradlew :app:testUniversalFossDebugUnitTest
```

On Windows, use `gradlew.bat` with the same task names. The `Foss` build omits Google Play services; the `Gms` build includes Google Cast support.

## Credits

Convx would not look or work the way it does without these projects. If you like Convx, give them a star too.

- **Vivi Music** by [vivizzz007](https://github.com/vivizzz007) ([Repository](https://github.com/vivizzz007/vivi-music)) — the base app Convx was forked from.
- **Mochy Music** by [realidkroo](https://github.com/realidkroo) ([Repository](https://github.com/realidkroo/Mochy-Music)) — the player sheet handle, flow lyrics page, and player motion are adapted from Mochy, along with design inspiration for several features.
- **BitChord** by [kushagrasinghx](https://github.com/kushagrasinghx) ([Repository](https://github.com/kushagrasinghx/BitChord)) — the lyrics providers and parsers, and the lyrics panel, are adapted from BitChord.
- **Flamingo** by [Yos-X](https://github.com/shouryadixitisverycool) ([Repository](https://github.com/shouryadixitisverycool/Flamingo)) — the lyrics renderer and player chrome values.
- **MeloX-Android** by [lladlam](https://github.com/lladlam) ([Repository](https://github.com/lladlam/MeloX-Android)) — the artwork transition timing in `artwork/`.
- **Square** by [Lelonio](https://github.com/Lelonio) ([Repository](https://github.com/Lelonio/Square)) — official music video matching.
- **compose-hig** by [ienground](https://github.com/ienground) ([Repository](https://github.com/ienground/compose-hig)) — portions of the `hig/` module.
- **librespot** by [librespot-org](https://github.com/librespot-org) ([Repository](https://github.com/librespot-org/librespot)) — the Spotify Connect core vendored under `spotify/native/vendor/`.

The full license and attribution details live in [NOTICE](NOTICE).

## Contributing

Bug reports, fixes, and feature contributions are welcome. Start with the [Contributing Guide](.github/CONTRIBUTING.md), follow the [Code of Conduct](CODE_OF_CONDUCT.md), and read the [Security Policy](SECURITY.md) before reporting a vulnerability.

AI agents should also follow the [Agent Contribution Guide](AGENT_CONTRIBUTION_GUIDE.md). Its Android, animation, code review, and requirement discovery skills are bundled under [`contributor/skills/`](contributor/skills/) and work offline.

## Support

- [Discord community](https://discord.gg/Ejeb4cmzfd)
- [Support Convx on Ko-fi](https://ko-fi.com/cosmictaser)
- [Project website (being reworked)](https://cosmictaser.de5.net)

## Legal

Convx is an independent project and is not affiliated with, endorsed by, or connected to YouTube, Google, or their affiliates. Some features use unofficial third-party interfaces that may change or stop working. Users are responsible for following applicable laws and service terms.

Convx is licensed under the GNU General Public License v3.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE) for license and third-party attribution details.

## Star history

<a href="https://www.star-history.com/?repos=cosmictaserdev-creator%2FConvx&type=date&legend=top-left">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=cosmictaserdev-creator/Convx&type=date&theme=dark&legend=top-left" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=cosmictaserdev-creator/Convx&type=date&theme=light&legend=top-left" />
   <img alt="Convx star history chart" src="https://api.star-history.com/chart?repos=cosmictaserdev-creator/Convx&type=date&legend=top-left" />
 </picture>
</a>

---

Maintained by [Aryan (Cosmic Taser)](https://github.com/cosmictaserdev-creator).
