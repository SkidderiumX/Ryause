# Changelog

Complete history of **Ryause** (formerly Raven B4 u20+ / Open B4), generated from every
commit in the project's published history.

- **Client:** 49 commits on `main`, 2026-10-11 → 2026-11-26 (abusez: 12, SkidderiumX: 37)
- **Official site:** 10 commits on `main`, 2026-11-25 → 2026-11-28 (SkidderiumX)
- Every commit is listed in the [complete index](#complete-commit-index). Merge commits are
  integration points and are listed there without a separate changelog entry.

> Generated on 2026-12-01 from the complete `git log` of both repositories.

Existing tags: `Prebuilt`, `u20`, `u20+`, `u20+-1` … `u20+-4`. Several tags point at the same
early commits, so the history is grouped by development phase instead of by tag.

---

## Ryause b1 — 2026-11-04 → 2026-11-26

### Added

- Chat emoji module: shortcode rendering, autocomplete, and an emoji picker (`9e2f750`).
- Watermark and chat customization: Ryause window branding, classic/logo watermark styles and
  positioning, and adjustable chat sizing (`1a5c0f7`).
- Watermark logo selector: choose the classic logo or the "Ngọt" artwork in Logo mode
  (`eb205e0`).
- Clutch scaffold module (`6f4f0f2`), later moved to the Player category (`bd680dd`).
- Clutch Test knockback module (`2d79e7b`).
- Miau column ClickGUI: auto-flowing columns, time-based 320 ms category open/close with
  ease-in-out cubic, content slide-in, and a 280 ms settings expand (`d686595`).
- Smooth category reflow while dragging tabs, using a frame-time-corrected exponential ease
  (`9738f2d`).
- Online profile browser: fetches `index.json` from raw.githubusercontent with a jsDelivr
  fallback, caches it on disk, verifies SHA-1, and installs into `keystrokes/profiles`.
  Available as Manager → Browse online and as
  `profiles online [list|refresh|open|repo|get|apply]` (`d2ec682`).
- Silent online-profile auto-refresh every 5 seconds, with download state keyed by file so it
  survives list rebuilds (`4a15447`).
- Ryause Official Profile repository base: `index.json` plus Blatant, Closest and SemiBlatant
  profiles with SHA-1 integrity hashes (`ef2c80c`).
- Beta builds with an independent daily counter (`7e0c8a6`).
- Java CI workflow with Gradle setup and dependency-graph submission (`33df543`).
- Ryause Official Site sub-project (`0df09e9`).

### Changed

- Renamed the project and client to Ryause: moved to `Ryause/`, updated the package and
  branding, and added the Gradle wrapper (`cd369bb`); renamed the README title from Open B4 to
  Ryause (`ccc8415`).
- Replaced anime and legacy capes with Ryause colour variants (`704d771`); refreshed the aqua,
  glow and purple textures (`eb9c0fb`, `9fc06a7`).
- ClickGUI title watermark now reads "Ryause b1" (`d78efac`); the bottom watermark is labelled
  Ryause b1 (`5e8a8a0`).
- Renamed the GUI mode to `default`; drag reorder now requires more than 50% horizontal
  overlap and more than 50% vertical coverage (`9ec4085`).
- Moved the official profile folder to its own repository (`606f4be`) and pointed the browser
  at `Ryause-Official-Profiles` (plural), normalising stored config and migrating the old
  singular name (`d6068c8`).
- Updated the watermark logo (`b96abe3`); restored metric toggles and values for Classic style
  while hiding them in Logo style (`1c2e6ea`).

### Fixed

- Account manager startup: use the default TLS context and prevent duplicate account buttons
  and event registration (`d7aac7b`).
- Shader module initialisation and switching (`7e0c8a6`).
- Chat text-box scaling bounds (`4b4e552`).
- Clipped categories intercepting clicks on tabs below; hit tests now respect the same clip
  region as rendering (`fcc5447`).
- Profile-browser HTTP 404 caused by the singular repository name (`d6068c8`).
- Stale `index.json` causing SHA-1 mismatches; retry through the uncached GitHub contents API
  (`635891b`).

### Removed

- Unused account manager executor (`26c61a6`).
- Profile folder from the client repository (`606f4be`).

### Documentation

- Added a complete project changelog generated from all 59 commits across the client and
  official site.

---

## Raven B4 u20+ base — 2026-10-11 → 2026-10-21

### Added

- Scaffold Snap rotation: telly and Watchdog3 snap modes, right-click telly, place-ahead and
  ray-validated placement, Watchdog tower, and Grim AimModulo360/DuplicateRotPlace handling.
  Adds contextual settings and `compatMax` so older builds stay profile-compatible
  (`0422d60`).
- Scripts "Allow unsafe scripts" toggle, skipping the blocklist check; off by default and
  saved in `keystrokes/config.txt` (`f0cdff9`).
- AutoSwap standalone toggle and manual right-click swapping, staying idle while Scaffold or
  FastPlace handles the swap (`37569b2`).
- Jump Reset "Hard reset" (held-packet replay, max delay, distance) and "Aim jump" (yaw plus
  forced W); KillAura "Unblock on knockback" and LAG_NEW AutoBlock (`430e6a6`).

### Changed

- Replaced Stasis with the Simple Utils 2.3.1 implementation: flag mode, 1-tick velocity and
  pulse windows, 0.5 max fall, 3-tick input block, and only the Pulse slider exposed
  (`ba33ddb`).
- Stasis: 2-tick velocity windows, with S08/S12/S27 handled before any other module or script
  (`3ea1bb7`).
- Scripts now name modules from a declared `scriptName`; missing settings return 0.0 instead
  of throwing (`5098559`).
- Scripts compile with `-proc:none` to skip the embedded Mixin annotation processor
  (`43333a0`).
- SafeWalk "Only while sneaking" now passes the real sneak key unless its conditions hold
  (`cff0a31`).

### Fixed

- KillAura mining/autoblock-lag bugs: disable while mining, ignore its own fake block so
  AutoBlock lag no longer cancels hits, and draw Raven's cape under LunarForge (`1a86326`).
- KillAura Interact AutoBlock looping without hitting (`beedcac`).

### Foundation

- Initial commit (`3d63944`).

---

## Official site — 2026-11-25 → 2026-11-28

### Added

- Static landing page: hero, features, live profile cards from Ryause-Official-Profiles,
  install steps and FAQ; no build step or dependencies (`cf6b81c`).
- Scroll-to-fill client tour card (Lucian UX/UI Prompt #247), scoped to `.u247`, using the real
  ClickGUI screenshot with keyboard and reduced-motion support (`e4496db`).
- Interactive ClickGUI preview page: 115 modules, every setting, category drag/reorder, binds,
  the online config loader, the Monocraft pixel font, and Lighthouse 100/100/100 (`6cd6354`).

### Changed

- Accessibility and download copy: fixed the brand accessible-name mismatch, made the 404
  page self-contained, and described the source build flow instead of implying a published
  binary (`706b4d1`).
- Documented the live site URL (`fbb2e20`).
- Moved source links from Codeberg to GitHub across several iterations (`2f399da`, `bbff1db`,
  `48018f3`, `58fd0d8`).

### Fixed

- Brand accessible-name mismatch, 404 self-containment, and download wording (`706b4d1`).

### Reverted

- Scroll-to-fill tour card (`f1b2421`).

---

## Integrations

- PR #1 and #2: shader beta builds (`f8ec3ca`, `ef336df`).
- PR #3, #4, #5 and #6: Apple branch integrations (`a03be9a`, `e49429b`, `c89d8d3`,
  `8aa752a`).

---

## Complete commit index

### Client — `main` (49 commits)

| # | Date | Commit | Author | Summary |
| --- | --- | --- | --- | --- |
| 1 | 2026-10-11 | `3d63944` | abusez | Initial commit |
| 2 | 2026-10-12 | `1a86326` | abusez | u20+: fix KillAura mining/autoblock-lag bugs, LunarForge cape compat |
| 3 | 2026-10-14 | `0422d60` | abusez | Scaffold: add Snap rotation (telly / Watchdog3 snap scaffold) |
| 4 | 2026-10-14 | `ba33ddb` | abusez | Replace Stasis with the Simple Utils 2.3.1 implementation |
| 5 | 2026-10-14 | `3ea1bb7` | abusez | Stasis: 2-tick velocity windows, handle packets first |
| 6 | 2026-10-14 | `beedcac` | abusez | KillAura: fix Interact AutoBlock looping without hitting |
| 7 | 2026-10-14 | `f0cdff9` | abusez | Scripts: add "Allow unsafe scripts" toggle |
| 8 | 2026-10-14 | `5098559` | abusez | Scripts: name modules from a declared scriptName, no crash on missing settings |
| 9 | 2026-10-14 | `43333a0` | abusez | Scripts: don't run annotation processors when compiling |
| 10 | 2026-10-14 | `cff0a31` | abusez | SafeWalk: "Only while sneaking" no longer blocks normal sneaking |
| 11 | 2026-10-14 | `37569b2` | abusez | AutoSwap: make it toggleable and swap while placing by hand |
| 12 | 2026-10-21 | `430e6a6` | abusez | Jump Reset Hard reset and Aim jump, KillAura Unblock on knockback and LAG_NEW |
| 13 | 2026-11-04 | `cd369bb` | SkidderiumX | u20+: rename the project and client to Ryause |
| 14 | 2026-11-04 | `704d771` | SkidderiumX | u20+: replace anime capes with Ryause designs |
| 15 | 2026-11-04 | `eb9c0fb` | SkidderiumX | u20+: update Ryause cape textures |
| 16 | 2026-11-04 | `33df543` | SkidderiumX | Add Java CI workflow with Gradle setup |
| 17 | 2026-11-04 | `d7aac7b` | SkidderiumX | u20+: fix account manager startup |
| 18 | 2026-11-05 | `7e0c8a6` | SkidderiumX | u20+: fix shader module and add beta builds |
| 19 | 2026-11-05 | `f8ec3ca` | SkidderiumX | Merge pull request #1 from SkidderiumX/u20+-shader-beta-builds |
| 20 | 2026-11-05 | `9fc06a7` | SkidderiumX | u20+: update Ryause cape textures |
| 21 | 2026-11-07 | `9e2f750` | SkidderiumX | u20+: add chat emoji module |
| 22 | 2026-11-07 | `ef336df` | SkidderiumX | Merge pull request #2 from SkidderiumX/u20+-shader-beta-builds |
| 23 | 2026-11-11 | `1a5c0f7` | SkidderiumX | u20+: add watermark and chat customization |
| 24 | 2026-11-11 | `a03be9a` | SkidderiumX | Merge pull request #3 from SkidderiumX/Apple |
| 25 | 2026-11-12 | `1c2e6ea` | SkidderiumX | u20+: restore watermark stats for classic style |
| 26 | 2026-11-12 | `b96abe3` | SkidderiumX | Dev: update watermark logo |
| 27 | 2026-11-13 | `ccc8415` | SkidderiumX | Rename project from Open B4 to Ryause |
| 28 | 2026-11-15 | `4b4e552` | SkidderiumX | Dev: fix chat text-box scaling bounds |
| 29 | 2026-11-15 | `26c61a6` | SkidderiumX | Dev: remove unused account manager executor |
| 30 | 2026-11-16 | `e49429b` | SkidderiumX | Merge pull request #4 from SkidderiumX/Apple |
| 31 | 2026-11-17 | `6f4f0f2` | SkidderiumX | Dev: add Clutch scaffold module |
| 32 | 2026-11-18 | `c89d8d3` | SkidderiumX | Merge pull request #5 from SkidderiumX/Apple |
| 33 | 2026-11-18 | `bd680dd` | SkidderiumX | Dev: move Clutch to player category |
| 34 | 2026-11-18 | `2d79e7b` | SkidderiumX | Dev: add Clutch Test knockback module |
| 35 | 2026-11-19 | `eb205e0` | SkidderiumX | Dev: add watermark logo selector |
| 36 | 2026-11-22 | `d686595` | SkidderiumX | Dev: add Miau column ClickGUI and smooth category animations |
| 37 | 2026-11-23 | `fcc5447` | SkidderiumX | Fix clipped categories swallowing clicks on tabs stacked below |
| 38 | 2026-11-23 | `d78efac` | SkidderiumX | Dev: show 'Ryause b1' as ClickGUI title watermark |
| 39 | 2026-11-23 | `5e8a8a0` | SkidderiumX | Dev: label bottom watermark as Ryause b1 |
| 40 | 2026-11-23 | `9738f2d` | SkidderiumX | Dev: animate category reflow when dragging tabs |
| 41 | 2026-11-23 | `9ec4085` | SkidderiumX | Dev: rename GUI mode to 'default' and add 50% drag reorder threshold |
| 42 | 2026-11-23 | `ef2c80c` | SkidderiumX | Add Ryause Official Profile repo base |
| 43 | 2026-11-23 | `606f4be` | SkidderiumX | Move 'Ryause Official Profile' out into its own repository |
| 44 | 2026-11-23 | `d2ec682` | SkidderiumX | Dev: browse and install profiles from the official GitHub repo |
| 45 | 2026-11-24 | `d6068c8` | SkidderiumX | Dev: point profile browser at Ryause-Official-Profiles |
| 46 | 2026-11-24 | `635891b` | SkidderiumX | Dev: recover from stale profile index during install |
| 47 | 2026-11-24 | `4a15447` | SkidderiumX | Dev: auto-refresh the online profile list every 5 seconds |
| 48 | 2026-11-25 | `0df09e9` | SkidderiumX | Dev: add the Ryause Official Site sub-project |
| 49 | 2026-11-26 | `8aa752a` | SkidderiumX | Merge pull request #6 from SkidderiumX/Apple |

### Official site — `main` (10 commits)

| # | Date | Commit | Author | Summary |
| --- | --- | --- | --- | --- |
| 1 | 2026-11-25 | `cf6b81c` | SkidderiumX | Initial commit: Ryause official site |
| 2 | 2026-11-25 | `706b4d1` | SkidderiumX | Polish accessibility and download copy |
| 3 | 2026-11-25 | `fbb2e20` | SkidderiumX | Document the live site URL |
| 4 | 2026-11-25 | `2f399da` | SkidderiumX | update scr dir from codeberg to gitbug |
| 5 | 2026-11-25 | `bbff1db` | SkidderiumX | update scr dir from codeberg to github lol |
| 6 | 2026-11-26 | `48018f3` | SkidderiumX | change again :sob: |
| 7 | 2026-11-26 | `58fd0d8` | SkidderiumX | Point source links at GitHub |
| 8 | 2026-11-26 | `e4496db` | SkidderiumX | Add the scroll-to-fill client tour card |
| 9 | 2026-11-26 | `f1b2421` | SkidderiumX | Revert "Add the scroll-to-fill client tour card" |
| 10 | 2026-11-28 | `6cd6354` | SkidderiumX | Add interactive ClickGUI preview page |
