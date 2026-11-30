<div align="center">

<br/>

<img src="Logo.png" alt="Musiync app icon" width="160" />

# Musiync

### YouTube and YouTube Music in one Android player

<br/>

[![Latest release](https://img.shields.io/github/v/release/KongSengHero/3-Musiync?style=for-the-badge&labelColor=0d1117)](https://github.com/KongSengHero/3-Musiync/releases/latest)
[![License](https://img.shields.io/badge/license-GPLv3-blue?style=for-the-badge&labelColor=0d1117)](LICENSE)

[**Download**](#download) · [**Features**](#features) · [**Credits**](#credits) · [**Disclaimer**](#disclaimer)

</div>

> [!IMPORTANT]
> Musiync is not affiliated with, endorsed by, or connected to YouTube or Google in any way. Use it at your own discretion.

---

<h2><a id="features"></a>Features</h2>

#### YouTube
- **Home and Subscriptions** as youtube.com shows them: your feed, your subscribed channels with an "All subscriptions" page, and videos, posts and Shorts with All / Today / Videos / Shorts / Live / Posts filters.
- **Watch page** like YouTube's: full-screen video, chapters, playback speed (hold for 2x), More videos, and threaded comments with replies, Timed and Oldest sorting, and a Translate button on comments in another language.
- **Channel pages** with their tabs, Shorts, playlists and posts.
- **Watch history** with two sections: your YouTube history and what played on this phone.

#### Music
- **Search, browse and play** anything on YouTube Music, with music videos playing in sync with the audio.
- **Library** with your playlists from both YouTube Music and youtube.com, albums, and local folders; Show all as a list or a two-column grid.
- **Gapless playback with crossfade** and **Automix** (DJ-style transitions with beat-matching).
- **Offline downloads** with embedded tags, a **tag editor** for files on your phone, and a batch editor.
- **Word-synced lyrics** from many sources, with translation and your own pasted lyrics.
- **Monthly recap** behind your profile card: pull the card down to scratch it off.
- **Listen Together**, sleep timer, equalizer, scrobbling to Last.fm and ListenBrainz, Discord Rich Presence.

#### Look and feel
- Liquid-glass bars and menus, square or rounded corners, your own background picture with blur and dim, and several player designs.

---

<h2><a id="download"></a>Download</h2>

Get the APK from the [latest release](https://github.com/KongSengHero/3-Musiync/releases/latest). Most phones want `Musiync-<version>-arm64.apk`; if it won't install, use the `universal` one.

Installing an app from outside the Play Store always shows Android's own prompts. These are normal for any APK and can't be turned off by an app:

1. Your browser may say the file "can harm your device". Tap **Download anyway**.
2. Android asks to allow installs from your browser or file manager. Allow it once.
3. If Play Protect says the app is unrecognised, tap **More details** then **Install anyway**.

> [!NOTE]
> From release v2026.11.30, Musiync is signed with its own release key and installs as `io.musiync.app`. Earlier test builds ("Musiync Dev") were signed differently; uninstall them after installing this one.

---

<h2><a id="disclaimer"></a>Disclaimer</h2>

Musiync is an independent third-party client. It does not host, upload or store copyrighted media; it streams from public or user-authenticated APIs and plays files on your device. You are responsible for using it in line with your local laws and YouTube's Terms of Service.

<h2><a id="license"></a>License</h2>

Musiync is free software under the **GNU General Public License v3.0**, the same licence as the BitChord code it is built on. See [LICENSE](LICENSE).

---

<h2><a id="credits"></a>Credits</h2>

Musiync stands on other people's work. Thank you to:

- **[BitChord](https://github.com/kushagrasinghx/BitChord)** by Kushagra Singh, the GPLv3 YouTube Music client Musiync is forked from: playback engine, sources, lyrics, Automix and most of the music side.
- **[Mochy Music](https://github.com/realidkroo/mochy-music)** by realidkroo (GPLv3): the Explore home, hero carousel, profile ID card, monthly recap and scratch card, player designs and glass action sheets are ported from it.
- **Project-Musiync** and **Blossom**: the author's own earlier apps, source of the YouTube-style video cards and the settings sliders.
- **[NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor)** and **[InnerTubeX](https://github.com/MetrolistGroup/innertubex)** for YouTube stream extraction.
- **[binimum](https://github.com/binimum/am-lyrics)** for the Apple-style lyrics animation, and the lyrics providers [lrc.red](https://lrc.red), [BetterLyrics](https://github.com/better-lyrics/better-lyrics), [PaxSenix](https://lyrics.paxsenix.org), [LyricsPlus](https://github.com/ibratabian17/YouLyPlus), [SimpMusic](https://github.com/maxrave-dev/SimpMusic), [Unison](https://unison.boidu.dev), [Megalobiz](https://www.megalobiz.com), [KuGou](https://www.kugou.com), [LRCLIB](https://lrclib.net), [Musixmatch](https://www.musixmatch.com) and [Genius](https://genius.com).
- **[Mornye](https://github.com/mornyeapp/Mornye)** for the bit-perfect USB output reference.
- **[Grayjay](https://grayjay.app)** and **[Namida](https://github.com/namidaco/namida)**, whose ideas inspired parts of the layout (no code is taken from either).
- Everyone who contributed to BitChord: see [MAINTAINERS.md](MAINTAINERS.md).
