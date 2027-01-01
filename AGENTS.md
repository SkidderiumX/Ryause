# AGENTS.md — Ryause workspace

Instructions for any agent working in this workspace. Read the context window
first, then the per-project source guide, then the working rules at the end.

---

## 1. Project context window

**What this is:** the Ryause project — a Minecraft 1.8.9 Forge cheat client
("Ryause b2") plus its surrounding ecosystem: marketing/login website, profile
catalogues served from GitHub, a Discord bot, a Java Swing launcher with version
payloads, and a ticket-bot submodule. Everything lives under one workspace
folder as **separate git repositories** (nested repos are git-ignored by the
root repo). All repos are AGPL-3.0 (`LICENSE` in each).

**Snapshot (2026-12-21):**

| Repo (path) | Branch / HEAD | Remote | Role |
| --- | --- | --- | --- |
| `.` (Ryause, formerly OpenB4) | `Apple` @ latest commit (see `git log`) | Codeberg `origin` (u20+), GitHub `github` (SkidderiumX/Ryause) | Workspace root (`C:\Users\dinhv\IdeaProjects\Ryause`, renamed from `OpenB4` on 2026-12-21; session kept via session-move) + client source is in `Ryause/` (see below) |
| `Ryause Official Site` | `main` @ `82f409a` | github.com/SkidderiumX/Ryause-Official-Site | Static site + Supabase Discord login, deployed via GitHub Pages |
| `Ryause Official Profile` | `main` @ `29367c3` | github.com/SkidderiumX/Ryause-Official-Profiles | Official profile catalogue (`index.json` + `profiles/*.json`) |
| `Ryause Community Profiles` | `main` @ `7dbe57d` | github.com/SkidderiumX/Ryause-Community-Profiles | Community profile catalogue (PR submissions) |
| `Ryause Discord Bot` | `main` @ `13d2148` | github.com/SkidderiumX/Ryause-Discord-Bot | Python discord.py bot (catalogues, uploads, review), live on Railway |
| `Ryause Launcher` | `main` @ `1f95693` + uncommitted WT restructure (Java sources deleted in WT, Rust GPUI rewrite moved to `src/main/src/`) | none yet (old Rust repo: github.com/SkidderiumX/Ryause-Launcher) | Java 8 Swing launcher (HEAD) + Rust GPUI rewrite (WT); Release/Beta channels, Forge 1.8.9 + OptiFine, JDK 8 auto-install, Modrinth, skin changer, log console. Rust `versions.rs` sort patched in WT for MMddyy year-boundary (uncommitted) |
| `Ryause-Versions` | `main` @ `525292f` (pushed) | github.com/SkidderiumX/Ryause-Versions | Payload manifests (`release.json`, `beta.json`, latest `20270101+1` both channels, 2027-01-01; YYYYMMDD ids so the Rust numeric sort works across year boundaries) + GitHub release jars; Java launcher reads manifests, Rust GPUI launcher lists releases by tag — keep both in sync |
| `Ryause Docs` | `main` @ `bfb5abf` (pushed) | github.com/SkidderiumX/Ryause-Docs | Documentation site (modules with purpose/how-to/recommended settings, script API, how-to, FAQ), GitHub Pages; regenerate via `tools/` (repo-local paths now) |
| `Ryause/Ticket/Bot` | submodule @ `93360d6` | github.com/discord-tickets/bot (upstream) | Ticket bot; pointer bumped locally, upstream has no write access |

- **Uncommitted right now:** `Ryause/gui/Watermark.java` + `ClickGui.java`
  (watermark/title tag `b1` → `b2`). Everything else is committed.
- **Stray dirs:** `bot/` and `Ryause Ticket Bot/` at the root are stray clones
  (the real submodule is `Ryause/Ticket/Bot/`); `Ryause Discord Bot.zip`,
  `me.7z`, `Ryause.7z` are loose archives. Don't treat them as source.
- **External reference sources** (not part of the workspace repos, used for
  ports): `C:\Users\dinhv\IdeaProjects\raven-bS-beta-master` (Scaffold,
  Backtrack), `C:\Users\dinhv\IdeaProjects\OpenAstolfo` (Animations).

**Standing constraints (from the project owner)**

- Never push the main `OpenB4` repo unless explicitly asked in that task.
  (It was pushed to `github/Apple` once, on 2026-12-19, by explicit request.)
- Never modify the site's download link / `Ryause-120126+1.jar` reference.
- Never push build output (jars are gitignored; `Ryause-Build/`, `Beta-builds/`
  are local).
- Secrets (Supabase service key, GitHub tokens, Discord bot token) never go
  into any repo — publishable/anon keys only, and only in the site's `auth.js`.
- Timer refactors belong in the shared `omg.depchaivl.ryause.util.TimerUtils`.
- Ported modules keep the original module untouched and land as a `*Test`
  module (or a Mode delegate) next to it; see Scaffold/Clutch history below.
  Hardcoded dispatch lists (Hooks name lists, RotationManager providers) must
  be updated for any new module name or its hooks silently never fire.

---

## 2. Project sources, project by project

### 2.1 `Ryause/` — the client (in the OpenB4 repo)

Minecraft 1.8.9 + Forge 11.15.1.2318, Java 8, Gradle (Loom-style, `build.gradle.kts`).
327 Java files under `src/main/java/omg/depchaivl/ryause/`:

| Package | Contents |
| --- | --- |
| `module/` | All modules, by category (`combat`, `movement`, `player`, `world`, `render`, `network`, `minigames`, `other`, `dev`, `setting`). Ported modules live as `*TestModule` classes or dedicated packages (`module/backtrack`, `module/scaffold`, `module/clutch`, each with `classic`/`modern` delegates) |
| `gui/` | ClickGUI (`ClickGui`, `MiauClickGui`), editors, `Watermark`, `OnlineProfilesScreen`, `Console` (in-game command console) |
| `hook/` | `Hooks.java` — the central dispatch (pre-update/post-input/pre-motion/send/receive packet hooks are **hardcoded name lists**; add new module names there) |
| `mixin/` | Sponge mixins (`clickgui.mixins.json`); `IMinecraft`, `IEntityPlayerSP`, `IPlayerControllerMP` accessors; accessor interfaces for access-only fields must be registered in the json |
| `client/` | `Profile(s)`, `ProfileRepo` (reads the profile catalogues over HTTPS, SHA-1 verified), `ClientConfig`, account/chat helpers |
| `util/` | `BlockUtils`, `PlayerUtils`, `RotationUtils`, `RotationManager` (rotation provider registry — new rotation modules need a `Provider` entry), `PacketUtils`, `TimerUtils`, `RenderUtils`, … |
| `script/`, `event/` | Scripting API and `MotionEvent` |

Module plumbing essentials:

- Module factory: `module/ModuleManager.java` `create(name, key)` switch +
  `modules.json` entry (`src/main/resources/assets/clickgui/modules.json`).
  `lite: true` modules register their settings in code; others get settings
  from their JSON entry in `link()` via `ModuleManager.setting(this, name)`.
- Ryause setting types: `module/setting/{Setting,SliderSetting,ButtonSetting,
  DescriptionSetting}` plus `module/backtrack/{Color,Range,Group}Setting`
  (shared; GUI components live in `gui/`). `Setting.visibility` is a
  `BooleanSupplier` checked live by the GUI.
- Rotation modules: override `getRotations(yaw, pitch)` and register a
  `RotationManager.Provider` (name + `RotationSource`; `movementFix` sources
  get input remapping in `Hooks.postPlayerInput`). `RotationManager.scaffold()`
  special-cases the Scaffold module for fake-rotation head rendering
  (`Module.fakeRotation/fakeRotationStart/fakeRotationStartPitch` hooks).

Notable modules: **Backtrack** (tri-mode Miau port, `module/backtrack`, formerly
BacktrackTest), **Scaffold** (`module/scaffold` switcher: Classic = original
Scaffold+Snap, Modern = raven-bS port with fake rotations + editable block-count
position), **Clutch** (`module/clutch` switcher: Classic enables Scaffold on
falls, Modern = Breeze port), **Animations** (`module/render`, formerly
Animations Test; OpenExpo port: global offset/rotation/scale at render start,
BLOCK/EAT/BOW redirects in `MixinItemRenderer`, swing-speed formula in
`MixinEntityLivingBase`; later gained Syuto's modes (minus VANILLA) via the
shared `clickgui$syutoSequence` helper and Miau's Stella/Shred/1.7B. BLOCK
animations use the player's real swing progress, not the vanilla BLOCK
branch's constant `0.0f` second arg. Animations Test 2 (standalone Syuto
port) was removed once its modes merged in.)

Build: `Ryause\Build.bat` (= `gradlew build`), `Ryause\Buildbeta.bat`
(`gradlew buildBeta`). Outputs: `build/libs/clickgui-1.0.0-dev.jar` (dev),
`Ryause-Build/<MMddyy>/Ryause-<MMddyy>+<n>.jar` (release),
`Beta-builds/<MMddyy>/Ryause-Beta-<MMddyy>+<n>.jar` (beta).
Workspace-root `Compress-Builds.ps1` (daily Scheduled Task "Ryause Compress
Builds", 00:05) zips yesterday's build folders into `<channel>/archive/` and,
on the 1st, rolls last month's daily zips into `<yyyy-MM>-release|beta.zip`;
supports `-DryRun`, `-Date`, `-RootDir`, `-InstallTask`/`-UninstallTask`.

### 2.2 `Ryause Official Site/` — website

Plain static HTML/CSS/JS, no build step, GitHub Pages from `main`.
`index.html`, `clickgui.html`, `login.html` (+ `404.html`).

- `assets/js/auth.js` — Discord login via Supabase Auth (`@supabase/supabase-js`
  from jsDelivr, PKCE, storage key `ryause.auth`). Only the **publishable** key
  lives here. Login is optional; the client itself has no backend.
- `supabase/schema.sql` — `public.profiles` table + signup trigger (creates a
  profile row on first Discord login). Also applied to the shared Supabase
  project `lqkokegmgwtfilscrjay`.
- Discord OAuth redirect is Supabase's callback
  (`https://lqkokegmgwtfilscrjay.supabase.co/auth/v1/callback`), not the site.
- Download button points at the GitHub release jar — **do not change it**.

Verify: serve locally with the workspace-root helper
(`python serve.py` → Official Site on http://127.0.0.1:3000, `python serve.py docs`
for the docs site, `--dir PATH` arbitrary), check console; pushing to
`main` deploys immediately.

### 2.3 `Ryause Official Profile/` — official profiles

Static catalogue read by the client's `ProfileRepo` ("Browse online"):
`index.json` (schema 1: name/client/mc/updated + entries with
`file/title/author/description/mc/sha1`) and `profiles/<file>.json`
(client profile exports; `file` ≤ 14 chars, SHA-1 of exact file bytes).
Current entries: LuckyViEn, Closest, SemiBlatant, Blatant.
Keep LF line endings (`.gitattributes`); recompute `sha1` after any edit
(`Get-FileHash <file> -Algorithm SHA1`).

### 2.4 `Ryause Community Profiles/` — community profiles

Same format as 2.3, browsed in-game via Manager → "Browse user profiles".
Submissions arrive as pull requests (export in-game → `profiles/<name>.json`
+ `index.json` entry + SHA-1). Contains `profiles/Starter.json` template.
See its README for the submission rules.

### 2.5 `Ryause Discord Bot/` — Discord bot (Python)

`discord.py` bot, lives on Railway (`main` auto-deploys). Layout:
`ryause_bot/{bot,config,catalogue,store,supabase,github,profiles,embeds,ui}.py`,
cogs in `ryause_bot/cogs/` (`catalogue.py` = `/profiles official|community|refresh`,
`userconfigs.py` = `/usercontent upload|list|info|refresh|delete|approve|reject`).

- Uploads go to Supabase (`public.user_configs`, private `user-configs` bucket)
  as `pending`; staff approve → bot opens a PR on Ryause-Community-Profiles.
- Requires env: `DISCORD_TOKEN`, `SUPABASE_URL`, `SUPABASE_SERVICE_KEY`
  (never commit `.env`), optional `GITHUB_TOKEN`, `STAFF_ROLE_IDS`, `LOG_CHANNEL_ID`.
- `query:all` = no filter. Run locally: `.\run.ps1` (`-Check` validates config);
  tests: `python -m unittest discover -s tests -t .` (offline). Shared Supabase
  project with the site (`lqkokegmgwtfilscrjay`); schema in `schema.sql`
  (already applied; bot is the only writer, anon can read approved rows).

### 2.6 `Ryause Launcher/` — Java launcher (rewritten from Rust on 2026-12-26)

Pure Java 8 Swing app, **zero external dependencies** (no Gradle/Maven; hand-written
`Json.java` + `Http.java`). Package `dev.ryause.launcher`, sources under
`src/main/java/dev/ryause/launcher/`:

| Class | Role |
| --- | --- |
| `App` | Swing GUI: Play / Accounts / Mods / Skins / Logs / Settings tabs, background workers, launcher console commands (`help`, `launch`, `stop`, `channel`, `refresh`, `ram`, `java-args`, `game-args`, `jdk install`, `mods`, `clear`, `! <text>` → game stdin) |
| `Config` | `config.json` + `accounts.json` in `%APPDATA%\RyauseLauncher` (Linux/macOS `~/.config/ryause-launcher`), constants for manifests/Forge/OptiFine |
| `Manifest` | `release.json` / `beta.json` from Ryause-Versions; payload cached at `<config>/versions/<channel>/<id>/client.jar`, installed as `mods/Ryause.jar` |
| `Minecraft` | vanilla 1.8.9 + Forge 11.15.1.2318 (extracts `install_profile.json` `versionInfo` + universal jar; vanilla client jar on classpath; library rules/natives/assets; maven fallbacks) |
| `JavaManager` | Java 8 detect; **auto-installs Temurin JDK 8** (not JRE) from the Adoptium API into `<config>/jdk8/`; arg splitter |
| `Launch` | syncs payload + bundled OptiFine (BMCLAPI, SHA-256) into `mods/`, builds the java command (java args, RAM, game args), spawns and streams stdout/stderr, exposes stdin for console |
| `Auth` | MSA browser OAuth on `127.0.0.1:32145/callback` → XBL → XSTS → MC profile, offline UUIDs, skin upload/reset (`/minecraft/profile/skins`, Microsoft accounts only) |
| `Mods` | lists/toggles (`.jar.disabled`)/deletes/adds jars in `mods/` |
| `Modrinth` | searches Modrinth for `versions:1.8.9` + `categories:forge` mods and installs the newest file (SHA-1) |
| `Log`, `Json`, `Http` | level classification (Info/Warn/Error), JSON parse/write, HTTP + SHA-1/SHA-256 downloads |

- Build: `build.bat` / `build.sh` → `javac --release 8` (or `-source/-target 1.8` on JDK 8) → `build/RyauseLauncher.jar` (`Main-Class: dev.ryause.launcher.App`), run `java -jar build/RyauseLauncher.jar`.
- Same on-disk layout as the Rust launcher (`%APPDATA%\RyauseLauncher\...`), so old configs/accounts/game dir still load.
- MS login still needs a user-supplied Azure **Application (client) ID** in Settings; redirect URI `http://127.0.0.1:32145/callback`.
- OptiFine 1.8.9 HD U I7 is bundled by default (BMCLAPI mirror, SHA-256 verified) unless a jar starting with `optifine` is already in `mods/`.
- Verified on the installed JRE 8 (2026-12-26): full launch of Forge + OptiFine + Ryause.jar with an offline account, log filters, console commands (`help`, `stop`), JDK 8 auto-install.

### 2.7 `Ryause Versions/` — launcher payloads

`release.json` / `beta.json` manifests (schema in its README) pointing at
GitHub Release assets in the same repo (`release-<id>`, `beta-<id>` tags).
Publishing: build client → `gh release create` with the jar → update manifest
(URL-encode `+` as `%2B`, include SHA-256) → commit/push. The launcher reads
these via raw GitHub URLs (5-minute cache).

### 2.8 Other / reference material

- `Ryause/Ticket/Bot/` — git submodule of discord-tickets/bot (Node). Its
  pointer was bumped locally for an AGPL LICENSE commit that upstream doesn't
  have; a fresh clone can't fetch that commit until it's pushed to a fork.
- `Ryause-Build/`, `Beta-builds/` — dated client jars (`<MMddyy>+<n>`), local only.
- `ScriptDecrypting/` — utilities, not shipped.
- `tools/` (workspace root) — `check-safe.bat`/`check-safe.ps1` +
  `SafeCheck.java` + `stubs/`: offline `ScriptText.isSafe()` checker (compiles
  the real client `ScriptText.java` against the `BLOCKED` stub; keep the stub
  in sync with `ScriptManager.BLOCKED`).
- Reference trees for ports: `raven-bS-beta-master` (Scaffold/Backtrack source),
  `OpenAstolfo` (Animations). Ports go into Ryause as native modules with
  Ryause lifecycle/settings/mixins — never paste upstream classes wholesale
  where a Ryause equivalent exists (utils, settings, rotation manager).

---

## 3. Working rules (always)

1. **Always build after code changes** and keep it green:
   client `Ryause\Build.bat`, launcher `Ryause Launcher\build.bat` (or `build.sh`),
   bot `python -m unittest discover -s tests -t .`, site = local serve + console check.
2. **Always commit** the finished change locally (small, focused commits with
   a short body explaining *why*). Push only when the task says to push, and
   only to the remotes the task names. Never commit secrets or build output.
3. **Update `Changelogs.md`** (workspace root) on every task: one dated entry
   per repo touched, newest first — what changed and why, commit hashes.
4. **Update this context window** when a task finishes: refresh the snapshot
   table in §1 (branch/HEAD per repo, uncommitted items, notable new
   modules/files), and amend §2 if the source layout changed.
5. Keep changes minimal and consistent with surrounding code; verify with
   builds/tests/one-off commands instead of adding test scaffolding.
   Prefer dedicated file tools over shell for edits; when scripting
   transformations, write a script file instead of fighting shell quoting.
