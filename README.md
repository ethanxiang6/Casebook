# Casebook

An unofficial companion app for **Silver Palace** (Elementa Games), for personal use. Not affiliated with
or endorsed by Elementa Games.

- **Casebook (home):** the live limited banner with a countdown and your counter, every pool's pity, Vitality
  and Free Time, daily progress, what's ending soon, and codes left to redeem.
- **Banners:** live, upcoming and permanent pools, each with rates, guarantees and carry-over rules.
- **Pulls:** record each Revelation (tap the slots where 4★ and 5★ landed). Counters follow the game's rules:
  limited counters carry between banners and only the featured 5★ resets them. Stats: your 5★ rate against
  the published average, average pity, featured vs off-banner, a pity chart, Opening Act Curation progress.
- **Odds:** chance of the featured 5★ (or copies) with the Reactor Crystals and Shots you hold, pulls needed
  for 50%, 90% and the guarantee, and what you'll have by the banner's end.
- **Events:** live, upcoming, permanent and ended, with countdowns and a tick when you've finished one.
- **Dailies:** Vitality (240, 1 per 6 min) and Free Time (300, 1 per 24 min) timers with reminders, and a daily
  and weekly checklist that clears at 04:00 server time.
- **Redeem codes**, a **home screen widget**, **backup and restore**, and update alerts.

## Data
Banners, events and codes come from `casebook/casebook.json` in the public `tide-tracker-data` repo, so they
update without an app release. `app/src/main/assets/casebook.json` is the bundled copy. Times are UTC+8.
Gacha rules live in `domain/Rules.kt` (the `BannerKind` table).

## Building
GitHub Actions builds every push (workflow **Casebook**). To publish a release, put the version in
`release-version.txt` and push to `main`; it's tagged `v<version>` and signed with the same key as Tide Tracker
(secrets `CASEBOOK_KEYSTORE_BASE64`, `CASEBOOK_KEYSTORE_PASSWORD`, `CASEBOOK_KEY_ALIAS`, `CASEBOOK_KEY_PASSWORD`). Then update `casebook/app-version.json` in the data repo so installed copies offer it.
