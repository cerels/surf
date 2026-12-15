# Surf

<p>
  <a href="https://github.com/cerels/surf/releases/latest"><img src="https://raw.githubusercontent.com/Kunzisoft/Github-badge/main/get-it-on-github.png" alt="Get it on GitHub" height="80" align="middle"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/cerels/surf"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="80" align="middle"></a>
  <a href="https://rookieenough.github.io/Orion-Data/app/?id=surf"><img src="https://raw.githubusercontent.com/RookieEnough/Orion-Store/main/assets/orion-badge.png" alt="Get it on Orion Store" height="54" align="middle"></a>
</p>

A free IPTV player for Android TV, built for channel surfing. It works entirely with the remote: no touch, no mouse.
On first launch it loads the free public channels from [iptv-org](https://github.com/iptv-org/iptv), so there is something to watch before anything is set up.

Kotlin, Jetpack Compose for TV (`androidx.tv:tv-material`), Hilt, Room, DataStore, Media3 ExoPlayer, Coil, Detekt with the Compose rules.

## Screenshots

Captured on a Google TV Streamer with live channels playing.

![Watching, with the info bar showing what's on now and next](docs/screenshots/watching.jpg)

<table>
  <tr>
    <td width="50%"><img src="docs/screenshots/channel-list.jpg" alt="Channel list with categories and programme details"><br><sub>Channel list: categories on the left, what's on to the right</sub></td>
    <td width="50%"><img src="docs/screenshots/tv-guide.jpg" alt="TV guide"><br><sub>TV guide: OK to watch now or set a reminder</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/screenshots/quick-menu.jpg" alt="Quick menu"><br><sub>Quick menu, one press of ▶ away</sub></td>
    <td width="50%"><img src="docs/screenshots/playlist-switcher.jpg" alt="Playlist switcher"><br><sub>Switch playlists with the yellow key or ⏮ ⏭</sub></td>
  </tr>
</table>

## Build and check

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew detekt :app:testDebugUnitTest :app:lintDebug
```

Install the release build on a TV. The debug build runs Compose without optimisation and is several times slower on TV boxes, so judge smoothness only on release:

```bash
./gradlew :app:assembleRelease
```

```bash
adb -s <device> install -r app/build/outputs/apk/release/app-release.apk
```

### Release key

Public releases are signed with Surf's own release key, which is kept outside the repo. To set it up on a new machine, run this once and pick a password when it asks:

```bash
scripts/create-release-key.sh
```

It creates `~/.android-keys/surf-release.jks` and writes the `SURF_RELEASE_*` settings to `~/.gradle/gradle.properties`. To build on another machine, copy that keystore and those four lines over instead of making a new key. Back up the keystore and its password: Android only installs an update signed with the same key, so losing either means no Surf update can be installed over an existing one. Without the settings, release builds fall back to the debug key and Gradle prints a warning.

The app is marked `profileable`, so `atrace`/Perfetto can record traces of release builds.

The build is strict on purpose:

- Kotlin `allWarningsAsErrors`, so any compiler warning fails the build.
- Compose compiler: strong skipping and `OptimizeNonSkippingGroups` (both default in Kotlin 2.2), an explicit stability file at `config/compose-stability.conf`, and stability reports and metrics in `app/build/compose_compiler/`.
- Detekt: `maxIssues: 0` and `warningsAsErrors`, plus [compose-rules](https://mrmans0n.github.io/compose-rules/). Config: `config/detekt/detekt.yml`.

## Remote

| Where | Key | Does |
| --- | --- | --- |
| Watching | ▲ ▼ / CH+ CH− | Change channel, inside the category you last picked a channel from (back to all channels after 5 quiet minutes) |
| | OK or ◀ | Channel list |
| | ▶ / MENU / hold OK | Quick menu (guide, switch playlist, favorite, last channel, playlists) |
| | 0–9 | Type a channel number |
| | GUIDE / green | TV guide |
| | INFO | Show or hide the info bar |
| | LAST / blue | Last channel |
| | red | Favorite on or off |
| | yellow | Switch playlist |
| | ⏮ ⏭ | Previous or next playlist |
| | BACK | Close what's open; press twice to exit |
| Channel list | ▲ ▼ / CH± | Move (CH± jumps 8) |
| | ◀ | Groups column (the top entry opens the playlist switcher) |
| Groups column | hold OK / MENU / red | Hide or show a category: hidden ones leave All channels, the guide and zapping, and sit dimmed at the bottom |
| | OK | Tune (OK on the playing channel closes the list) |
| | hold OK / MENU / red | Favorite |
| Guide | ▲ ▼ ◀ ▶ | Move by channel or programme |
| | OK | Watch what's on now, or set or remove a reminder for something later |
| Switcher | ▲ ▼ OK / 1–9 | Pick a playlist |

## Sources

- **Default on first run:** `https://iptv-org.github.io/iptv/index.category.m3u`, grouped by category. If you delete it, it is not added back. It is offered again as a preset on the Playlists screen.
- **Other presets:** iptv-org news only, and a small offline-safe demo list (`app/src/main/assets/demo.m3u`).
- **One country, language, region or category at a time:** the Playlists screen lists every iptv-org country, language (most channels first), the large regions (Africa, Americas, North, Central and South America, Caribbean, Latin America, Europe, Asia, Middle East, Oceania) and every category, each as its own playlist. The list is a bundled snapshot in `app/src/main/assets/iptv_catalog.tsv`; refresh it with `python3 scripts/update_iptv_catalog.py`.
- **Your own:** any M3U link, with an optional XMLTV guide link. A `url-tvg` in the playlist header is used automatically. Gzipped guides work.

## Audio

- HLS streams that declare only their video codec get that declaration dropped before ExoPlayer reads it, since ExoPlayer would otherwise skip their AAC audio.
- FFmpeg audio decoders (`org.jellyfin.media3:media3-ffmpeg-decoder`) cover what the TV lacks, such as the MP2 audio of broadcast feeds on the Google TV Streamer. The TV's own decoders are tried first.

## Languages

English, Spanish, Portuguese (Brazil), French and Russian. Surf follows the TV's language, and on Android 13 and later it can also be set per app in the system settings. Every piece of UI text lives in `app/src/main/res/values/strings.xml`, with one translated copy per language in `values-es`, `values-pt-rBR`, `values-fr` and `values-ru`. To add a language, copy `values/strings.xml` into a new `values-<code>` folder and translate it; lint fails on missing plural forms.

Country and language names in the Playlists screen come from the system's own locale data, so they need no translating. iptv-org's region and category names, which are also the groups of the default playlist, are translated in `strings.xml`.

## Known gaps

- iptv-org playlists come without guide data, so their channels show "No guide information" until you add an XMLTV link.
- Reminders last only while the app is running, with no system notifications.
- No catch-up or recording.
- Many public streams go offline over time. A dead channel shows a notice, and you keep surfing.

## License

MIT. See [LICENSE](LICENSE).
