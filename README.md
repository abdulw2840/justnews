<p align="center"><img src="docs/icon.png" width="128" alt="Just News icon"></p>

<h1 align="center">Just News</h1>
<p align="center">A private, fast news reader for Android, built entirely with Material 3 Expressive.</p>

## What it is

Just News follows the sources you pick over plain RSS and Atom. It ships with about 80 respected sources already switched on, spread over 13 categories, and about 80 more one tap away under **Discover**. Stories whose feed has no picture get the one their page declares. No account, no tracking, no ads.

## Features

- **Four layouts**: Magazine (a rhythm of hero, pair, wide and list blocks plus a top-stories carousel), Cards, Mosaic and List.
- **13 categories**, including Geopolitics.
- **Categories and filters**: category buttons, time range, unread only, pictures only, per-source selection, sort order and hidden words.
- **Fast**: every source is fetched in parallel with conditional requests, and stories appear source by source while it runs. Refresh by pulling down, on open, or on a schedule you choose (15 minutes to once a day, or manual only).
- **Your own sources**: paste a website or a feed address and the feed is discovered for you. Import and export OPML. Share a link to the app to add it.
- **Reader**: stories are drawn natively with a wavy reading-progress bar, adjustable typeface and size, and are stored for offline reading.
- **Saved**, search, long-press actions, read and unread tracking.
- **Material 3 Expressive throughout**: loading indicators and pull-to-refresh, floating toolbar, connected button groups, segmented lists, carousel, wavy progress, shape-morphing buttons, expressive motion and the Google Sans Flex typeface. Dynamic colour or a chosen accent, pure-black dark theme.

## Privacy

- No accounts, analytics, ads or crash reporters. It has no server of its own.
- Talks only to the sources you subscribe to, over HTTPS. No cookies, no referrer, an ordinary browser user agent.
- Tracking parameters (`utm_*`, `fbclid`, `gclid` and friends) are removed from every link.
- Pages are never run: no scripts, frames or trackers while reading.
- Everything stays in the app's private storage. Cloud backup is off. Permissions: network access and the small scheduling ones Android needs for background refresh. Nothing sensitive.
- Pictures can be loaded always, on Wi-Fi only, or never.

## Build

Builds run in GitHub Actions on every push (`./gradlew testDebugUnitTest assembleRelease`). Locally you need JDK 21 and the Android SDK 37.

## Licence

GPL-3.0. The Google Sans Flex typeface is under the SIL Open Font License 1.1.
