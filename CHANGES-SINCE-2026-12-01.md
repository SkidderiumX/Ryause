# Changes since 2026-12-01

Generated 2026-12-19 from `git log --since=2026-12-01` in every repository. Each commit lists its date, short hash, subject and diff size (files changed, insertions, deletions).

> Note: `OpenB4` (the client) is **not pushed** — its commits are local on branch `Apple`, per standing instruction. The other repositories were pushed to GitHub when their commits were made, except the Ticket Bot submodule pointer (its license commit exists only inside the submodule).

## OpenB4 (client, branch Apple)

- Branch/HEAD: `Apple`
- Remote: https://codeberg.org/SkidderiumX/OpenB4.git

| Date | Commit | Subject | Changes |
| --- | --- | --- | --- |
| 2026-12-19 | `9ef72b2` | Add Build.bat, Buildbeta.bat and Git_AIO.bat helpers | 3 files changed, 375 insertions(+) |
| 2026-12-19 | `dee6460` | Bump Ryause Ticket Bot submodule to AGPL license commit | 1 file changed, 1 insertion(+), 1 deletion(-) |
| 2026-12-19 | `11a3fa3` | Replace Backtrack with tri-mode Backtrack | 50 files changed, 110 insertions(+), 696 deletions(-) |
| 2026-12-14 | `3e70489` | Add GNU Affero GPL v3.0 license | 1 file changed, 165 insertions(+) |
| 2026-12-12 | `6564f07` | Add Ryause Ticket Bot as submodule | 5 files changed, 6 insertions(+) |
| 2026-12-10 | `6f129f7` | Add community profile browser with starter catalogue | 5 files changed, 78 insertions(+), 10 deletions(-) |
| 2026-12-09 | `3c7d189` | Port Miau's tri-mode Backtrack into Backtrack Test | 93 files changed, 6340 insertions(+), 328 deletions(-) |
| 2026-12-06 | `5384623` | Port Breeze's Clutch into Clutch Test | 3 files changed, 372 insertions(+), 602 deletions(-) |
| 2026-12-03 | `7544626` | Port the Clutch script into Clutch Test | 3 files changed, 641 insertions(+), 185 deletions(-) |
| 2026-12-03 | `dfdf8c8` | Merge main into Apple (Discord badge) | 1 file changed, 1 insertion(+), 1 deletion(-) |
| 2026-12-03 | `59b87d1` | Fix account manager startup crash | 3 files changed, 1 insertion(+), 3 deletions(-) |
| 2026-12-03 | `4c12df4` | testing new account manager | 45 files changed, 4722 insertions(+), 4220 deletions(-) |
| 2026-12-01 | `fa8ad47` | Add Discord invite badge to Readme | 1 file changed, 1 insertion(+), 1 deletion(-) |

## Ryause Official Site

- Branch/HEAD: `main`
- Remote: https://github.com/SkidderiumX/Ryause-Official-Site.git

| Date | Commit | Subject | Changes |
| --- | --- | --- | --- |
| 2026-12-14 | `82f409a` | Add GNU Affero GPL v3.0 license | 1 file changed, 165 insertions(+) |
| 2026-12-10 | `d6f7cd1` | Switch site login to Supabase Auth | 7 files changed, 286 insertions(+), 299 deletions(-) |
| 2026-12-10 | `d90056e` | Add optional Discord login with OAuth2 PKCE | 6 files changed, 997 insertions(+), 6 deletions(-) |
| 2026-12-01 | `d86514b` | Add a download button for the latest build | 3 files changed, 67 insertions(+), 7 deletions(-) |

## Ryause Community Profiles

- Branch/HEAD: `main`
- Remote: https://github.com/SkidderiumX/Ryause-Community-Profiles.git

| Date | Commit | Subject | Changes |
| --- | --- | --- | --- |
| 2026-12-14 | `7dbe57d` | Add GNU Affero GPL v3.0 license | 1 file changed, 165 insertions(+) |
| 2026-12-10 | `2015fb9` | Add community profile catalogue with starter template | 4 files changed, 1577 insertions(+) |

## Ryause Official Profile

- Branch/HEAD: `main`
- Remote: https://github.com/SkidderiumX/Ryause-Official-Profiles.git

| Date | Commit | Subject | Changes |
| --- | --- | --- | --- |
| 2026-12-14 | `29367c3` | Add GNU Affero GPL v3.0 license | 1 file changed, 165 insertions(+) |
| 2026-12-07 | `ac4b065` | Add LuckyViEn profile | 2 files changed, 1541 insertions(+), 1 deletion(-) |

## Ryause Discord Bot

- Branch/HEAD: `main`
- Remote: https://github.com/SkidderiumX/Ryause-Discord-Bot.git

| Date | Commit | Subject | Changes |
| --- | --- | --- | --- |
| 2026-12-14 | `c22862e` | Add GNU Affero GPL v3.0 license | 1 file changed, 165 insertions(+) |
| 2026-12-11 | `a5a84d3` | Let query:all show the whole catalogue | 5 files changed, 81 insertions(+), 12 deletions(-) |
| 2026-12-11 | `c4a2c38` | Fix invalid refresh emoji rejecting every list view | 2 files changed, 43 insertions(+), 1 deletion(-) |
| 2026-12-11 | `a17ad3f` | Add Docker Image CI workflow | 1 file changed, 18 insertions(+) |
| 2026-12-10 | `85babe2` | Add hosting guide and deploy files | 5 files changed, 264 insertions(+), 4 deletions(-) |
| 2026-12-10 | `cc83a85` | Ryause community Discord bot: catalogues, uploads and review | 26 files changed, 3129 insertions(+) |

## Ryause Ticket Bot (submodule)

- Branch/HEAD: `HEAD`
- Remote: https://github.com/discord-tickets/bot.git

| Date | Commit | Subject | Changes |
| --- | --- | --- | --- |
| 2026-12-14 | `93360d6` | Add GNU Affero GPL v3.0 license | 1 file changed, 159 insertions(+), 668 deletions(-) |

## Summary by area

- **Client (OpenB4)**: Clutch Test port (Dec 3–6), account-manager merge/fix (Dec 3), Miau tri-mode Backtrack ported as BacktrackTest (Dec 9), community profile browser + `Browse user profiles` (Dec 10), Ryause Ticket Bot added as submodule (Dec 12), AGPL-3.0 LICENSE (Dec 14), original Backtrack deleted and BacktrackTest renamed to Backtrack incl. `MiauMath` → `BacktrackMath` (Dec 19), Build.bat/Buildbeta.bat/Git_AIO.bat helpers (Dec 19).
- **Official Site**: latest-build download button (Dec 1), Discord login — first hand-rolled PKCE (Dec 10), then Supabase Auth (Dec 10), AGPL-3.0 LICENSE (Dec 14).
- **Community Profiles**: new repository with starter catalogue (Dec 10), AGPL-3.0 LICENSE (Dec 14).
- **Official Profile**: LuckyViEn profile added (Dec 7), AGPL-3.0 LICENSE (Dec 14).
- **Discord Bot**: bot created — catalogues, uploads, review queue, Supabase schema (Dec 10); hosting guide + deploy files (Dec 10); Docker Image CI workflow (Dec 11); invalid-emoji fix (Dec 11); `query:all` shows whole catalogue (Dec 11); AGPL-3.0 LICENSE (Dec 14). Live on Railway.
- **Ticket Bot (submodule)**: pinned at upstream `f7bc6fa`, plus a local AGPL-3.0 LICENSE commit `93360d6` recorded by the submodule pointer bump in OpenB4 (Dec 19).

Total commits in period (all repos above): **28** (plus the commit that adds this file).

## Commits created while generating this report (2026-12-19, OpenB4 local only)

- `11a3fa3` Replace Backtrack with tri-mode Backtrack
- `dee6460` Bump Ryause Ticket Bot submodule to AGPL license commit
- `9ef72b2` Add Build.bat, Buildbeta.bat and Git_AIO.bat helpers
- this report's own commit (`Add changelog of changes since 2026-12-01`)
