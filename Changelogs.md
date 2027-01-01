# Changelogs

Workspace changelog, newest first. One dated entry per repo touched in a task:
what changed and why, with commit hashes. (The big Dec 1–19 history dump lives
in `CHANGES-SINCE-2026-12-01.md`; entries from there are summarised below.)

## 2027-01-01

### Ryause-Versions (`main`, pushed `964c1ff` + `525292f`)
- Built release + beta `010127+1` and published both GitHub releases +
  manifests, then caught a year-boundary sort bug: the Rust launcher sorts
  ids numerically, so `010127` ranked below Dec 2026 builds. Republished as
  **`20270101+1`** (YYYYMMDD ids, same jars/SHA-256s; wrong-id releases
  deleted) and updated manifests. Rust `versions.rs` sort patched in the
  launcher working tree (uncommitted, launcher restructure in flight) to
  expand MMddyy years. Verified: releases-API path newest+digest match;
  raw manifests propagating via CDN.

## 2026-12-28

### Ryause Docs (`main`, pushed `bfb5abf`)
- Regenerated modules page from current client for the Animations rename
  (Animations Test → Animations; 31 modes incl. Syuto-minus-VANILLA and
  Miau Stella/Shred/1.7B) and updated its Purpose/How-to/Recommended text.
  Generators now use repo-local paths (`tools/docs_modules.json`, gitignored)
  instead of Temp. Verified live on Pages (116 cards, no "Animations Test").

### Ryause-Versions (`main`, pushed `296b39b`)
- Synced to current builds: published GitHub releases `release-122826+1` and
  `beta-122826+1` (fresh beta build via `Buildbeta.bat`) and pointed both
  manifests' `latest` at them (`versions[]` keeps the Dec 20 entries).
  Java launcher (manifest `latest`) and Rust GPUI launcher (releases API by
  tag) now see the same newest build; verified live — manifest SHA-256s match
  the release asset digests and URLs. README documents the dual sync.
  (Launcher read: Java `Manifest`/`Config`/`Launch` + Rust `versions.rs`/
  `config.rs`/`launch.rs` payload paths.)

### Ryause client (`Apple`, local)
- Animations: added Miau's Stella, Shred and 1.7B modes (their own transform/
  block-pose sequences in `MixinItemRenderer`), removed the Syuto VANILLA mode
  (saved mode indices after it shift down by one), and renamed the module
  **Animations Test → Animations** (factory alias kept for old profiles).
  Rebuilt + installed `Ryause-122826+1.jar`.

## 2026-12-27

### Ryause client (`Apple`, local)
- Ported Syuto's Animations mod (github.com/SyutoBestCoder/animations v1.6) as
  **Animations Test 2** (`module/render/AnimationsTest2Module`, lite): 20 modes
  (VANILLA…SLIDE, ROTATE kept mode-less like the source), Scale % (1–100,
  default 100) and Swing speed % (1–100, default 1, source formula end 6..20).
  Wired into the existing BLOCK redirect in `MixinItemRenderer` (Test 2 owns
  block transform + pre-render scale when enabled, vanilla block pose still
  follows) and the swing-end inject in `MixinEntityLivingBase`; Animations
  Test globals/second-scale yield to Test 2. Factory case + `modules.json`
  entry added. Build green (`Build.bat`, 5m58s).
- Fixed frozen block animations (Animations Test + Test 2): the vanilla BLOCK
  branch passes `0.0f` as transformFirstPersonItem's second arg, which both
  ports used as swing progress, so every swing-driven mode evaluated sin(0)
  and stayed static during real block and KillAura/AutoBlock fake-block. The
  BLOCK redirect now fetches the real swing progress from the player
  (`clickgui$animSwing()`), matching Syuto's source inject. Rebuilt
  (`Ryause-122726+3.jar`); fake-block reaches the branch via
  `Hooks.getItemInUseCount`.
- Animations Test gained all 16 Syuto-only modes from Animations Test 2
  (VANILLA, ETB, DORTWARE, PLAIN, AVATAR, SWANG, SWANK, STYLES, NUDGE, PUNCH,
  JIGSAW, ROTATE, LUCKY, WIZZARD, LENNOX, SLIDE), appended after the Expo modes
  so saved indices don't remap. The Syuto GL sequence is now a shared
  `clickgui$syutoSequence(Mode, ...)` helper used by both modules (spin state
  moved to the mixin). Rebuilt (`Ryause-122726+4.jar`).
- Removed **Animations Test 2** (module, factory case, `modules.json` entry):
  its Syuto modes already live in Animations Test via the shared sequence
  helper, now keyed on `AnimationsTestModule.Mode` (overlap cases
  EXHIBITION/SIGMA/SPIN/SWONG dropped from the helper; Test 1 globals/scale/
  swing precedence branches removed). Rebuilt after removal.

### Workspace
- Added `tools/` (workspace root): `check-safe.bat`/`check-safe.ps1` +
  `SafeCheck.java` + `stubs/.../ScriptManager.java` (BLOCKED stub). Compiles
  the real `ScriptText.java` from the client sources against the stub and
  runs `ScriptText.isSafe()` offline on script files (exit 1 if any blocked).
  Verified: BowAimbot original + decrypted both `isSafe=true` (exit 0);
  a `System.` test script correctly `false` (exit 1).

## 2026-12-26

### Workspace
- Added `serve.py` (workspace root): serves the Official Site on
  http://127.0.0.1:3000 by default (`python serve.py`), `docs` shortcut for
  Ryause Docs, `--dir`/`--host`/port overrides, stdlib-only threaded server
  with clean logging. Verified 200s for index/login/auth.js/style.css.

### Ryause Docs (`main`)
- Sidebar fixed: each category is now a single clickable heading (removed
  the plain-heading + duplicate-link pair), and page/sidebar scrollbars are
  slim dark themed instead of the chunky native bar (`f03e675`, live).
- Every module card now includes **Purpose**, **How to use** and
  **Recommended settings** (category templates + hand-written specifics for
  Scaffold Classic/Modern, Backtrack modes, Clutch, KillAura, Animations
  Test, lag/freeze/blink family, profiles Manager, etc.). Content lives in
  `tools/docs_content.py` so regeneration preserves it (`7c7a0f2`, live).

### Ryause Launcher (`main`, new local reference `68360ad`)
- Rewrote the launcher in Java 8 (Swing, zero external dependencies) in
  `Ryause Launcher/src/main/java/dev/ryause/launcher/`; build with
  `build.bat`/`build.sh` → `build/RyauseLauncher.jar`. Replaces the Rust/egui
  launcher at the owner's request.
- Features: Release/Beta payload from Ryause-Versions (SHA-256 verified),
  Forge 1.8.9-11.15.1.2318 + vanilla setup, bundled OptiFine 1.8.9 HD U I7,
  automatic Temurin **JDK 8** install (Adoptium API) when no Java 8 is found,
  RAM min/max, Java/game args, mod list (enable/disable/delete/add), Modrinth
  search + install (1.8.9 Forge), skin changer (PNG upload / reset via Mojang
  API for Microsoft accounts), Microsoft + offline accounts, and a Logs view
  with Info/Warn/Error filters, search, auto-scroll and a command console
  (incl. `! <text>` → game stdin).
- Verified on the installed JRE 8: manifest fetch, Modrinth search/files,
  payload download hash, OptiFine sync, JDK 8 install, Forge/libraries/assets
  download, full game launch (Forge + OptiFine + Ryause.jar loaded) and the
  `stop` console command. Not verified: Microsoft login and skin upload (need
  an Azure Client ID / account), Modrinth install write to the real mods dir.

### Ryause Docs (`main`)
- Created the documentation site (new sub-repo, `80853b2`): minimal dark
  static site with Home, Modules (all 116 modules / 935 settings generated
  from `modules.json`, live search), Script API (19 events, packets,
  `ScriptDefaults` helpers, safety), How-to (install/launcher/profiles/
  accounts/scripts/console/building/publishing) and FAQ pages. Generator
  scripts kept in `tools/` for regeneration.

### Workspace
- `Ryause Launcher/` deleted locally by the owner (compile too slow).
  Source remains on GitHub (`main` @ `9a4a73c`); `AGENTS.md` §1/§2.6 updated.
  Root commit `afb91ac` also removed the tracked archives
  (`Ryause Discord Bot.zip`, `Ryause.7z`, `me.7z`) and the Ticket Bot
  submodule (`Ryause/Ticket/Bot`).

### OpenB4 (client, `Apple`)
- Source audit improvements (batches A + B + item 13): HUD fade ramp deduped
  in `Module`; missing-setting lookup logs once instead of throwing;
  `printStackTrace` removed from emoji/simulation paths; ProfileRepo downloads
  use the shared `Executor.POOL`; DuelsStats cache-hit sleep removed; BedWars
  bed-retry uses a deadline loop with interrupt restore; pre-update dispatch
  centralized into `PRE_UPDATE_ORDER` in `Hooks`; typed `instance` accessors
  for Scaffold/KillAura hot paths in Hooks/RotationManager. Builds green;
  committed locally (see git log).

## 2026-12-23

### OpenB4 (client, `Apple`)
- Fixed Animations Test in-game crash: swing-speed inject ran at HEAD of
  `getArmSwingAnimationEnd`, where the return value is still null — unboxing
  it NPE'd every tick once the world loaded. Moved to RETURN (value computed
  by vanilla, then scaled by Expo's formula). Build verified; committed
  locally (see git log).

### Workspace
- Added `Compress-Builds.ps1` (workspace root) + daily Scheduled Task
  "Ryause Compress Builds" (00:05): zips yesterday's `Ryause-Build`/
  `Beta-builds` folders into `<channel>/archive/<MMddyy>.zip` and removes the
  originals; on the 1st it rolls last month's daily zips into
  `<yyyy-MM>-release|beta.zip`. Verified in a sandbox (daily + monthly +
  idempotent rerun) and dry-run against the real workspace; committed
  locally (see git log).

### OpenB4 (client, `Apple`)
- Fixed Animations Test startup crash: the no-equip-reset `@ModifyVariable`
  on `ItemRenderer.transformFirstPersonItem` used `index = 0`, which is
  `this` on an instance method — mixin apply failed with
  `Invalid index 0 in non-static variable modifier`, taking down
  `ItemRenderer` loading. Now `index = 1` (first argument). Build verified;
  committed locally (see git log).

## 2026-12-22

### OpenB4 (client, `Apple`)
- Animations Test re-ported from OpenExpo (`Expo.module.impl.visual.Animations`)
  after the Astolfo version was removed: global rotation/scale/offset at render
  start (covers digging/item-use too), BLOCK modes (1.7/Smooth/Spin/Stab/Swong/
  Wood/Sigma/Rhys/Chill/Exhibition/Komorebi/Allah), Expo EAT/BOW transforms,
  no-rotations-effect, no-equip-reset, and the Expo swing-speed formula.
  Committed locally (see git log).

### OpenB4 (client, `Apple`)
- Removed the Animations Test module entirely (module class, `RAN`
  modules.json entry, factory case) and reverted its mixin hooks:
  `MixinItemRenderer` block/swing redirects and transform helpers are gone
  (Scaffold spoof-cancel injects kept), `MixinEntityLivingBase` swing-speed
  inject removed. Build verified; committed locally (see git log).

### OpenB4 (client, `Apple`)
- Fixed Backtrack Normal-mode range display showing FP residue like
  `9.0000000004`: `RangeSetting.snap()` now rounds the snapped value and
  `format()` rounds to 3 decimals (like `SliderSetting`), so integral
  values print cleanly. Build successful; committed locally (see git log).

## 2026-12-21

### Workspace
- Folder renamed `OpenB4` → `Ryause`
  (`C:\Users\dinhv\IdeaProjects\Ryause`); OpenCode session moved along with it,
  context preserved. Absolute paths fixed in `Git_AIO.bat` and the Discord
  Bot `HOSTING.md` example; tracked archives (`*.7z`, bot zip) restored from
  git after the move. Client build, bot tests (28) and launcher build all
  re-verified green at the new path.

### OpenB4 (client, `Apple`)
- Added `AGENTS.md` (workspace context window + per-project source guide +
  working rules) and this `Changelogs.md`. Docs only, no code change.
- Earlier today: Animations Test ported from OpenAstolfo (`d8c6b31`);
  Modern scaffold fake rotations copied from Classic (`54b1d99`);
  unified Clutch (Classic/Modern switcher) merged and pushed (`71da201`);
  unified Scaffold committed (`e65504b`) + Modern rotation fix (`5225105`).
- Still uncommitted: watermark/title tag `b1` → `b2`
  (`gui/Watermark.java`, `gui/ClickGui.java`).

### Ryause Launcher (`main`)
- Fixed Forge library downloads: `-universal` jar + per-group maven bases +
  multi-mirror fallbacks (`e61c874`, history rewritten clean).
- Fixed Mojang library `rules` semantics (present ⇒ start disallowed);
  macOS-only lwjgl entries no longer included on Windows (`4e29584`).
- Put the vanilla client jar on the Forge classpath (FML deobfuscator fix)
  (`49e4e6e`).
- OptiFine is now bundled by default (not optional): BMCLAPI mirror,
  SHA-256 verified, toggle removed (`e7d44c3`, README fix `9a4a73c`).
- Fixed download hash verification by length (SHA-1 Mojang / SHA-256 payloads)
  (`17e5584`).

## 2026-12-20

### OpenB4 (client, `Apple`)
- Unified Scaffold: removed standalone Scaffold + Scaffold Test, Scaffold2
  renamed to Scaffold with Classic/Modern Mode slider (`e65504b`).
- Classic scaffold gained Modern's editable block-count position
  (Edit position screen; included in `e65504b`).
- Unified Clutch merged and pushed to `github/Apple` (`71da201`).

### Ryause Launcher (`main`)
- Created. egui launcher: Release/Beta channels, Forge manual install
  (1.8.9 installer has no headless client mode), OptiFine, custom mods,
  live log with search + Info/Warn/Error filters, RAM/Java settings,
  Microsoft account manager (`ff3a89c`), initial Forge URL/install fix
  (`6295b31`).

### Ryause Versions (`main`)
- Created with `release.json`/`beta.json` manifests and payload releases
  (`release-122026+11`, `beta-122026+1`) (`f5995a5`, license `8260c78`).

## 2026-12-19

### OpenB4 (client, `Apple`)
- Backtrack: original deleted, BacktrackTest renamed to Backtrack
  (incl. `MiauMath` → `BacktrackMath`) (`11a3fa3`).
- Ticket Bot submodule pointer bumped to its AGPL license commit (`dee6460`).
- `Build.bat` / `Buildbeta.bat` / `Git_AIO.bat` helpers added (`9ef72b2`).
- Changelog report generated (`a945bf6`, updated `7399d0b`).
- All local commits pushed to `github/Apple` (`7399d0b..71da201` on Dec 20
  push for the clutch merge).

## 2026-12-01 – 2026-12-14 (summary; details in CHANGES-SINCE-2026-12-01.md)

- **OpenB4**: Discord badge, account-manager fix, Clutch Test port,
  Miau tri-mode Backtrack port, community profile browser, License (`fa8ad47`–`3e70489`).
- **Official Site**: download button, Discord login (PKCE → Supabase Auth),
  AGPL license (`d86514b`, `d90056e`, `d6f7cd1`, `82f409a`).
- **Community Profiles**: repo created with starter catalogue (`2015fb9`), license (`7dbe57d`).
- **Official Profile**: LuckyViEn profile (`ac4b065`), license (`29367c3`).
- **Discord Bot**: bot created (catalogues/uploads/review + Supabase schema),
  hosting guide, Docker CI, emoji fix, `query:all`, license (`cc83a85`–`13d2148` after rebase).
- **Ticket Bot submodule**: added (`6564f07`), AGPL license commit locally (`93360d6`).
