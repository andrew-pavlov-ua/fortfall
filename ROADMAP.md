# FORTFALL roadmap (ideas approved for later)

Pitched 2026-10-11 as "THE CROWN". The Fortress Heart is being built first; these come after.

## The Crown: DONE 2026-10-12 (see README). Built: power ranking, 👑 suffix + Crowned title, 30-min hunt hints,
## hourly Treasury income, spawn leaderboard, PAPI placeholders. Compass hint: /menu → 👑 points your compass ~60-150 blocks off the Heart.
- The player with the highest Fortress Power wears the Crown: 👑 tag in tab/chat, a daily income bonus, a spawn leaderboard hologram.
- Every ~30 min the server announces a rough location of the Crown's Heart (distance ring + direction) and gives hunters a compass hint.
- Cracking the Crown holder's Heart takes the Crown. Purpose: the richest player is hunted, power keeps changing hands.

## Starfall: DONE 2026-10-11 (see README)
- Every 2–3 h a Fallen Star crashes at a random wild location: 5-minute warning with coordinates, beacon beam visible from far.
- The crater holds a Star Vault (Reinforced Obsidian, needs a Breach Charge) guarded by elite mobs.
- Loot: Star Shards (only source; used for Heart upgrades), money, chance of a spawner or custom weapon. A timed PvP hotspot like envoys/KOTH.

## Seasons: DONE 2026-10-12 (see README). Monthly; Monarch / Warlord / Star Lord titles; scores-only reset.
- Monthly seasons with a Crown leaderboard (longest reign, most Hearts cracked, most Stars claimed).
- Winners get permanent titles ("Season 1 Monarch") and cosmetics. No map/economy reset unless decided.

## Fortress Heart: DONE 2026-10-12 (see README). Decisions as built:
- One Heart per player; friends' Hearts near each other boost each other ("resonance").
- Obtained only by a very hard craft (needs Star Shards) or by trading on /ah. Not in /shop.
- Treasury: 10% of all earnings auto-deposited + manual deposit/withdraw (no withdraw in combat or while being cracked).
- Cracking: right-click + channel; offline owner = 3x slower. Steal a share of the Treasury, Heart drops a level, then a cooldown shield.
- Upgrades II–V: money + rare materials (+ Star Shards).
- Bonuses: claim blocks, spawner boost, treasury interest, harder crack at higher levels, no hostile mob spawns in claim,
  Hearth aura (Regen I + Haste I for owner and friends in claim, also in combat), no hostile mobs is switchable per Heart, Respawn at Heart, Warden's eye (enemy enters claim alert).
- Not chosen: Rebuild (blasted blocks regrow).

## Server name options (not decided)
- Current: **FORTFALL** — "Build it. Defend it. Or watch it fall."
- Saved option: **Yoink SMP** — "If it's not claimed, it's yoinked." (user liked it, 2026-10-12)
- Renaming touches: server-list MOTD (server.properties + Geyser), TAB header/scoreboard title, chat prefixes, AuthMe welcome, plugin strings.

## Status (2026-10-12, evening)
Live and tested (e2e 123/123): Starter Journey, live market, kill effects, clans, GrimAC + CoreProtect, whole-dollar economy (server buys hand-mined and crafted goods; spawners are the only AFK income, ~30h payback).
Next: pick a host (Hetzner declined the ID check, OVH Europe out of stock; candidates Hostinger KVM 4 Lithuania, Netcup, Oracle Free Tier, GodLike/Bloom panel hosts), then a VPS setup script or a panel upload package.
Not covered by bot tests: Bedrock (forms, shrine clicks), how the capital looks in a real client.

## Status (2026-10-12, afternoon)
The spawn is now the **capital**: a floating-island city in its own void world (`fortfall_spawn`), with the RTP portal in the keep and kiosk shrines.
The survival world was wiped and regenerated on a new seed; the old one is in ~/papermc/backups/before-capital-20261012-152948.
Also live: everything from the night before, The Crown, /daily, /bounty, /kits (weekly rank kits), Seasons, /sellgui, /pwarp, /stats, raid reports, [item] chat, kill streaks, tips, spawn leaderboards (Crown, richest, PvP,
Starfall) and the optional systemd service files. e2e: 108 checks.

Open / next:
- Every approved roadmap idea is built. Next ideas need the owner's input.
- Server name: FORTFALL vs "Yoink SMP" (undecided).
- Not covered by bot tests: Astral Blade mark, Star Charge double hit, Heart upgrades/spawner boost/respawn,
  dialogs and Bedrock forms in a real client, how the capital looks in a real client (incl. Bedrock: no hitbox entities there, block clicks only).
- The spawn world has no world clock in 26.2 (`time set` fails there), so its sky time can't be set yet.
- RAM: run e2e only with more than 3 GB free (the live server holds 6 GB).
