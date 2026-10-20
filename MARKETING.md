# Getting players to FORTFALL

The goal for the first 60 days: **30+ players online at peak and 20% of new players still playing a week later.**
Everything below serves one of two jobs: bring people in once, or give them a reason to come back.

## The one-line pitch
> **Your base is a bank. Crack everyone else's.**

FORTFALL's hook is the Fortress Heart. Every other SMP says "survival, economy, PvP". Lead with the thing only
FORTFALL has: a Heart you hide and upgrade, a crack timer, stolen Treasuries, the Crown hunt. Every video, listing
and post opens with that.

## Before any marketing: fix these, or players bounce
Advertising a server that's offline half the day burns players you can't get back.

1. **24/7 hosting with a fixed address.** ngrok's address changes on every restart, and server lists ping your
   address to rank you. Get a host, then point `play.andrewpavlov.org` at it (an SRV record lets players skip the port).
2. **Votes working.** Votifier's port must be open on the host. Votes decide your rank on server lists, and the
   vote rewards are already in the game.
3. **A Discord server.** Channels: announcements, rules, support, clips, suggestions, a raid-log feed.
   Players expect it, and it's where you get people back when the server is quiet.
4. **Rules page.** Add a short rules section to the website (no hacking, no exploiting, raiding is allowed and
   expected, no real-money trading outside the store).
5. **A launch date.** See "Launch" below. Don't open quietly.

## Launch: one big opening, not a slow drip
An empty server kills retention: people join, see 1 player, leave forever. So collect people first, then open the
gates to all of them at once.

- **Weeks −3 to −1: build the waiting list.** Website and Discord say "Season 1 opens on <date> at 18:00 CET".
  Post short videos (below) that end with the date. Give a free **Cosmetic Key to everyone in Discord by launch**.
- **Launch day:** everyone joins at once. Run a **Starfall at +30 minutes** and announce it in Discord. Be online
  yourself for the first 4 hours.
- **Week 1:** a Starfall every evening at a fixed time, so players know when to log in.

## Channels, in order of value for the effort

### 1. Short videos (TikTok, YouTube Shorts, Instagram Reels)
This is where new Minecraft players are. One clip a day for 30 days. Record with OBS while playing with friends.
Ideas that fit FORTFALL:
- "I hid my Fortress Heart 50 blocks underground. Day 3, someone found it."
- The crack countdown: a raider holding the Heart, the owner sprinting home. Cut on who wins.
- A Starfall fight from start to finish, sped up.
- "This server's spawn is a floating city", a flyover of the capital.
- "Richest player on the server gets their location leaked every 30 minutes", explaining the Crown.
First 2 seconds decide everything: start mid-action, not with a logo. End each with the address and "Java + Bedrock".

### 2. Server lists (free, steady traffic)
Register on every site in `vote.sites` in the plugin config, put each real vote link into the config and into the
website's `SITES` list. Use the copy and banner below. Ask players to vote daily: rewards are already there.
- English lists: Minecraft-MP, Planet Minecraft, MinecraftServers.org, TopG, Minecraft Server List.
- Cracked-friendly lists matter because FORTFALL allows non-premium accounts: that's a large audience most big
  servers ignore. Search "cracked minecraft server list" and list on the 2–3 biggest.

### 3. Small YouTubers and streamers
Creators with 1k–50k subscribers reply to DMs; big ones don't. Offer:
- a free Legend rank and their own Starfall at a time they choose,
- a **creator code**: their viewers type it at checkout for 10% off, the creator gets a share. CraftingStore
  supports coupons.
A "raid SMP" series is natural content for them, which is free advertising for you.

### 4. Discord advertising
List your Discord on Disboard and bump it every 2 hours (a bot can remind you). Find 5–10 Minecraft
community Discords with an ad channel and post there weekly.

### 5. Reddit
r/mcservers allows server posts (read the rules, usually once a week). Post a short clip, not a wall of text.

### What not to do
- **Don't buy votes or fake players.** Server lists detect it and delist you, and players notice fake activity fast.
- **Don't pay for ads in the first month.** Paid list slots only make sense once players actually stay (see metrics).

## Keeping players (retention)
Getting people in is wasted if they leave in 10 minutes. Already in the game: the Starter Journey, /daily, votes,
seasons, the Crown. Add next:
- **Referral reward:** invite a friend; when the friend has played 2 hours, both get a Treasure Key.
- **"How did you find us?"** as a Starter Journey step with clickable answers, so you know which channel works.
- **Weekly Discord recap:** top raider, richest Heart, best clip of the week. Feature players by name: people
  come back to be seen.
- **Season finale** at the end of each month: announce winners live, give titles, start the next season with an
  event.

## What to measure, every week
| Number | Where | Healthy |
|---|---|---|
| New players | count first joins in the server log | grows week over week |
| Still playing after 1 day / 7 days | first join vs. later joins | 40% / 20% |
| Peak players online | TAB list, or a daily note | grows |
| Where players came from | the Journey question above | tells you what to do more of |

If many people join but few return, fix the first hour of play before spending more on getting players.

---

## Ready-to-paste listing copy

**Banner (468×60):** `store-assets/listing/banner-468x60.png`

**Tags:** Survival, SMP, PvP, Raiding, Factions, Economy, Crossplay, Bedrock, Cracked

**Short description (≈150 characters):**
> Raid SMP for Java and Bedrock. Hide your Fortress Heart, guard its Treasury, crack everyone else's. Crown hunts, Starfalls, monthly seasons.

**Long description:**
> **Your base is a bank. Crack everyone else's.**
>
> On FORTFALL every player has a Fortress Heart: a block that stores a share of everything you earn. Hide it, wall
> it in with Reinforced Obsidian and upgrade it. Find someone else's, breach the walls, hold the Heart until the
> timer runs out, and steal part of their Treasury.
>
> - **The Crown:** the richest Heart on the server wears it, and everyone learns roughly where it is every 30 minutes.
> - **Starfall:** a guarded Star crashes into the world. Kill its guardians and hold it to win Star Shards.
> - **A real economy:** start at $0, sell what you mine and craft, trade on the auction house and buy orders.
> - **Clans, kill effects, cases and monthly seasons** with permanent titles for the winners.
> - **A floating capital city** with shops, case vaults and live leaderboards.
>
> Java and Bedrock, non-premium accounts welcome. No map resets.
