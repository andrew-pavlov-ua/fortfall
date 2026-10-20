# FORTFALL SMP

*Build it. Defend it. Or watch it fall.* Raid SMP on Paper 26.2. Java and Bedrock (Geyser) players can both join, and cracked accounts are allowed (AuthMe).

## Layout
```
plugins.lock / plugins.sha256   pinned plugin jars (downloaded + hash-checked by deploy.sh)
server/                         overlay copied over the Paper dir (server.properties + plugin configs)
server/first-boot-commands.txt  console commands run once by --fresh
luckperms/roles.json            ranks, imported with `lp import` on first boot
fortfall-core/                  our plugin: raid rules, custom items, /shop, /ranks
deploy.sh                       build + backup + install
host-setup.sh / HOSTING.md      one-time VPS setup and moving to a real host
e2e/run.sh                      fresh throwaway server on ports 25566/19133 + bot tests (safe while the real server runs)
```

## Run it as a service (optional)
`deploy.sh` also installs `fortfall.service`, `run-service.sh` and `console.sh` into `~/papermc`. As a systemd user service the server starts at boot and restarts after a crash:
```
cp ~/papermc/fortfall.service ~/.config/systemd/user/ && systemctl --user daemon-reload
systemctl --user enable --now fortfall     # start now and at login
sudo loginctl enable-linger $USER         # also at boot, before you log in
~/papermc/console.sh say hello            # send a console command
journalctl --user -u fortfall -f          # watch the log
```
Stop it with `systemctl --user stop fortfall` before running `deploy.sh`. Starting it the old way with `~/papermc/start.sh` still works.

## Deploy
```
./deploy.sh --fresh   # first time: backs up and resets worlds + plugin data, runs first boot setup
./deploy.sh           # later updates: replaces jars + overlay configs, keeps world and data
~/papermc/start.sh    # run (MEM=8G ~/papermc/start.sh to change RAM, default 6G)
```
- Target dir: `PAPER_DIR=/path ./deploy.sh`, default `~/papermc`.
- Backups go to `~/papermc/backups/<timestamp>/`.
- The server must be stopped before deploying.

**Note:** a plain redeploy overwrites every config file that exists in `server/`. Make config changes in `server/`, not in `~/papermc`.

Ports: Java `25565/tcp`, Bedrock `19132/udp`, Votifier `8192/tcp` (only for vote sites). Moving to a VPS or panel host: see [HOSTING.md](HOSTING.md) (`host-setup.sh` prepares a fresh Ubuntu VPS).

## After the first boot (in-game)
1. Join and `/register <pw> <pw>` with your name **first**, before anyone else can claim that name. Then in the console: `lp user <name> parent set owner`.
2. Nothing else: on its first start `fortfall-core` builds the **capital** in its own world and makes it `/spawn` plus an admin claim (see below).

## Ranks (LuckPerms)
Ladders: `default → vip → vipplus → elite → legend → titan → overlord → emperor` (donor) and `helper → mod → admin → owner` (staff; helper inherits vipplus).

| | store price | claim blocks | homes | AH listings | active orders | /rtp cooldown | extras |
|---|---|---|---|---|---|---|---|
| default | | 2,500 | 2 | 9 | 3 | 30s | |
| vip | 3 USD | 3,500 | 4 | 18 | 6 | 20s | /craft /hat /ec |
| vip+ | 6 USD | 5,000 | 6 | 30 | 10 | 10s | + /feed (5 min cd), /nick, colored chat |
| elite | 10 USD | 7,500 | 8 | 40 | 15 | 5s | + /anvil /grindstone /stonecutter /smithingtable /loom /cartographytable /condense /ptime /pweather |
| legend | 18 USD | 11,500 | 10 | 50 | 20 | 3s | + /repair ($250, 10 min cd) /ext /disposal, chat formatting |
| titan | 25 USD | 17,500 | 15 | 64 | 30 | none | + /repair all ($1,000) |
| overlord | 35 USD | 23,500 | 20 | 80 | 40 | none | + weekly kit with Treasure + Raider keys |
| emperor | 50 USD | 31,500 | 25 | 100 | 50 | none | + gold prefix, weekly kit with Treasure, Raider + Cosmetic keys |
| staff | | | 10 | 30 | 10 | none | moderation per tier |

Claim blocks are the start (200 + the rank bonuses in `claim-blocks:`, which stack up the ladder); everyone also earns 100 an hour.

- Give a rank: `lp user <name> parent add vip`.
- Ranks are sold in the store (real money) or won from rank cases; see **Ranks** below. Perks: `ranks:` in the FortfallCore config. Perks are conveniences, not combat power.
- Per-rank /rtp cooldowns are enforced by fortfall-core (`rtp-cooldown:`); EzRTP's own group cooldowns don't work.
- Combat: GriefPrevention's PvP timer (15s) blocks /home, /rtp, /tpa, /ec, /feed, /repair... (`BlockedSlashCommands`) and kills players who log out mid-fight.
- Give money: `/eco give <player> <amount>` (admins).
- No `/back` to your death point (`essentials.back.ondeath` is not granted): a raider killed inside a base must not be able to teleport back in. On a running server: `lp group default permission unset essentials.back.ondeath`.

## The capital (spawn)
A floating-island city built by `fortfall-core` from code, in its own void world `fortfall_spawn`. The survival world can be wiped and regenerated without touching it.
- **Layout (~240 blocks across):** a 31×31 keep, 54 blocks tall, with four turrets and a crowned spire with a red beacon. Around it: a plaza with 8 kiosk shrines and a lava ring under glass, an inner wall with 4 towers, two rings of houses, a garden district (fountain squares, market stalls with striped awnings, green trees, giant knight statues at the gates), and an outer wall with 8 towers and 4 gatehouses. Avenues lead to overlooks at the island's edge, with small floating islets around.
- **Case vaults:** six vault blocks either side of the portal in the keep's hall: Cosmetic, Treasure and Raider on the west, the Bronze, Silver and Gold rank cases (ominous vaults) on the east. Right-click: opens a case if you hold that key, otherwise shows its prizes.
- **Portal:** in the middle of the keep's hall. Walking in sends you on /rtp into the survival world (never to the Nether).
- **Kiosk shrines:** 8 carved pedestals with coloured candles, a big spinning icon and one title. Clicking anywhere on a shrine (the icon included, either mouse button) opens MENU, HOW TO PLAY, SHOP, AUCTION HOUSE, BUY ORDERS, RANKS, RECIPES or SELL. Bedrock players click the shrine's blocks.
- **Live boards:** 👑 Crown (south-west of the keep), 💰 RICHEST (south-east), ⚔ TOP PVP (north-east; both count players seen in the last 30 days), ⚔ TOP CLANS (north-west), 🏆 SEASON above the welcome board, ☄ STARFALL above the portal.
- **Rules there:** an admin claim (no building, raiding or homes), no PvP, no mobs, frozen weather. New players and deaths without a bed land here. Falling off the island brings you back to spawn.

Commands (admin):
- `/fortfall spawn build` rebuilds it from scratch (a few seconds of lag). It's also in /menu → Admin, with a confirm step. It rebuilds by itself on start when `Citadel.VERSION` is bumped.
- `/fortfall spawn preview` saves isometric and top-down PNGs to `plugins/FortfallCore/`.

GriefPrevention loads claims before the spawn world exists, so it skips the capital's claim on every start; fortfall-core recreates the claim a tick later. State lives in `plugins/FortfallCore/spawn.yml`.

**Resetting the survival world:** stop the server, back it up, then delete everything in `world/` except `players/stats` and `players/advancements`. That removes the overworld, Nether and End; the capital is rebuilt automatically. Also clear `GriefPreventionData/ClaimData`, `FortfallCore/hearts.yml`, `SmartSpawner/spawners.db` and the `homes`/`logoutlocation` entries in Essentials userdata. Move `world/` aside entirely during the first boot (an existing `world/` without level data breaks generation), then put `players/` back and run `worldborder center 0 0` and `worldborder set 10000`.

## The Crown
- **Who wears it:** the strongest Fortress Heart (power = level × 1,000 + Treasury ÷ $100). The holder gets a 👑 in chat and tab, plus the *Crowned* title. It is rechecked every minute; a tie keeps the current holder.
- **The hunt:** every 30 min (`crown.hint-minutes`) everyone is told the area of the Crown's Heart (X/Z rounded to 250 blocks) and how much its Treasury holds. That's the only clue: no compass, no coordinates. /menu → 👑 repeats the last announced area.
- **Income:** the Crown pays `crown.treasury-per-hour` ($2,500) into its Heart's Treasury, so the prize keeps growing until someone cracks it.
- **Where to see it:** /menu → 👑 The Crown, the spawn board, and the sidebar (`%fortfall_crown%`, `%fortfall_power%`, `%fortfall_crowned%`).

## Seasons
- Every calendar month is a Season (Season 1 = October 2026).
- **What counts:** the longest Crown reign (minutes wearing 👑), the most Hearts cracked, and the most Stars claimed.
- **Winners:** when the month changes, the server announces them, and they get permanent titles: **Monarch**, **Warlord** and **Star Lord**. Winners are also kept in the history in `plugins/FortfallCore/seasons.yml`.
- **What resets:** only the season scores. There is no map or economy reset.
- **Where to see it:** /menu → 🏆 Season shows the current leaders, the days left and the last winners.
- **Admin:** `/fortfall season end` ends the current Season early.

## Daily reward, bounties, kits and the sell GUI
- **/sellgui** (alias /sellall; /menu → Sell items, the SELL shrine): put items in; the SELL button shows each item's price and the total. Click it (or close) to sell; custom or unpriced items come back, named. `/sell hand` still works.
- **/kits** (/menu → Kits): the one-time starter kit plus a weekly kit for every rank from VIP up. Higher ranks also get the lower kits. Contents are in `server/plugins/Essentials/kits.yml`, and the `essentials.kits.<rank>` permissions are in `luckperms/roles.json`.
- **/daily** (also /menu, with a clickable reminder on login): pays $500, plus $250 for each day in a row, up to $2,000 on day 7, untaxed (a gift: none of it goes to the Heart's Treasury). It can be claimed again 20 h after the last claim; missing more than 48 h resets the streak (`daily.*` in config).
- **/bounty** (/menu → ☠ Bounties): pay at least $500 (`bounty.min`) to put money on someone's head, and whoever kills them collects all of it. You can also type `/bounty <player> 5k`. Bounties can't be put on yourself or on friends (friends can't hurt each other anyway).

## Player warps, stats, raid reports, chat
- **/pwarp** (/menu → Player warps): browse everyone's published warps, most visited first, and click to teleport. Teleports use the Essentials warmup and are blocked in PvP combat.
  - Set one with the menu button or `/pwarp set <name>`. It only works where you can build (your claim or the wild).
  - Limits: 2 warps per player, 5 for VIP+ and up (`pwarps.*`).
  - Shift-right-click your own warp to delete it.
  - A warp whose spot is later claimed by someone else (or whose owner loses build access there) stops working, so warps never lead past someone's walls.
- **/stats [player]** (/menu → My stats): balance, kills/deaths/K/D, playtime, Hearts cracked, Stars, titles, Heart power and bounty. The bottom button looks up anyone.
- **Raid report:** while you're offline, the server records Heart cracks (who, how much stolen), spawners stolen from your claim, and how many explosions hit your claims. You see it when you log in (`plugins/FortfallCore/raid-reports.yml`).
- **`[item]` in chat** (or `[i]`) shows the item you're holding, with the full tooltip on hover.
- **Kill streaks** are announced at 3, 5, 10 and every 5 after that, and so is ending someone's streak of 3 or more. There is no money reward, because alts could farm it.
- **Tips:** every 10 minutes a rotating 💡 tip explains a feature (`tips.messages` / `tips.interval-minutes` in the FortfallCore config).

## Economy
The currency is in-game dollars **$** (`currency-symbol` in `server/plugins/Essentials/config.yml`).
- Everyone starts at `$0`.
- Money enters the server through **/sell** (prices in `server/plugins/Essentials/worth.yml`), spawners, **/daily**, Starfall and the Crown's Treasury income.
- **Price rule (whole dollars only):** the server buys manual work. Mined by hand: diamond $80, netherite scrap/debris $150, coal and lapis $2, quartz $1 (blocks = 9×), ~$2–4k per active hour. Crafted: diamond/netherite tools and armor at their materials +10% (diamond sword $176, netherite chestplate $1,364), iron/gold goods a few dollars (anvil $12), enchanting table, jukebox, bookshelf. Unlimited, no quota. Enchanted or damaged gear never sells, and no diamond hoe (villagers trade those for farmed emeralds). Also bought, because only hand work makes them: raw ores and silk-touched ore blocks (raw iron $3, raw gold $5, raw copper $1, ore blocks pay the same, emerald ore $20, diamond ore $80), logs and nether stems $1, echo shard $40, heart of the sea $100, sponge $20. **Almost everything else sells too (about 400 prices), cheaper the easier it is to farm:**
  - **Bulk blocks:** stone, dirt, sand and netherrack pay $0.05 each (about $3 a stack). Processed blocks $0.10–0.30, planks $0.25, wool $0.20.
  - **Farm goods:** crops $0.02–0.10; cooked or crafted food never pays more than its ingredients (cooked meat $0.10, bread $0.30).
  - **Metals:** iron ingot $0.50, gold ingot $0.20, copper $0.50, emerald $0.50 (iron, gold and raid farms make them). Raw ore pays far more (raw iron $3, raw gold $5), as the mining reward.
  - **Mob drops:** what big AFK farms make pays crop money (ender pearl $0.20, gunpowder $0.20, string $0.20, bone $0.10, rotten flesh $0.05, slime ball $0.10, totem $2, shulker shell $2, wither skeleton skull $20), so no vanilla farm out-earns a spawner. Never more than SmartSpawner's `sell_integration.yml` pays for the same loot, so taking loot out of a spawner to /sell it never earns extra.
  - **No craft-and-sell loops:** arrows, TNT, bone meal, cookies, golden apples/carrots, books and iron/gold goods sell for at most what their inputs sell for.
  - **Cents:** prices can have cents, and a sale pays its total rounded down to whole dollars, so balances stay whole.
- **/sell** is fortfall-core's (Essentials' is disabled): `/sell hand`, `/sell all`, or `/sell` for the window; the same rules apply everywhere.
  - **Player buy orders come first.** Each item fills the `/orders` that pay more than the server, best price first, never your own. DonutOrders delivers the items and pays you. Whatever's left sells at the server price.
  - Items the server doesn't buy still sell if someone has an order for them.
  - The SELL button shows the order part (*buy order*) and the server part before you click.
- **The only AFK income is spawners:** $7.5k–17k each in /shop, earning $240–540 an hour through their own sell menu (needs a player within 64 blocks), about 30 hours to pay back. Spawner loot prices live in SmartSpawner's `sell_integration.yml`; /sell never pays more for the same items.
- **/shop** is a hub.
  - **Pinned on top, always there:** ★ FORTFALL items (custom raid gear, weapons and armor; `shop:` in the config), ★ Spawners and ★ Kill effects.
  - **Below them, the Starter Market:** five categories of vanilla basics (building blocks, nature and farming, food, light and decoration, redstone and utility), sold in bundles. Shift-click buys 4 bundles.
  - **It's only there while the server is small:** it closes for good once the 7-day average of the daily peak online reaches `starter-market.close-at-players` (15), after `warning-days` (3) of notice in chat. Daily peaks are kept in `plugins/FortfallCore/starter-market.yml`.
  - **No raid materials** (obsidian, TNT, iron) and nothing that would make a buy-and-resell loop. Any price below 3× the `/sell` price is raised to it automatically.
  - Prices and items are under `starter-market.categories` (`MATERIAL: [amount, price]`).
- **Text input never goes through chat or an anvil.** AuctionHouse search, prices and amounts open a pop-up window with a text box (`market/AhInput` swaps AH's input manager).
  - **Buy orders follow DonutSMP's flow** (`orders/OrderWindows` stands in for DonutOrders' chat-input handler):
    1. **New order** opens a *Choose Item* window: a search box and one button per item, with its icon.
    2. *How many?* asks the amount.
    3. *Price per item?* shows the item and amount.
    4. *Review order* shows the total before the order is created.
  - Order search opens a *Search Orders* window.
  - Bedrock players get forms and keep the chest picker. Typing in chat still answers too.
  - `fortfall.orders.classic` keeps the chest picker; the test bots use it.
- **/ah** and buy orders move money between players: **/order** creates and manages your orders (paid up front), **/orders** browses everyone's. DonutOrders always prints prices with `$`; that is hardcoded in the plugin. **/shop** and taxes remove it.

## Progression: Starter Journey, live market, kill effects
Built on a Donut-style economy (/sell, spawners, AH, orders). FORTFALL's store sells ranks and keys, never money, so the Journey seeds early money instead.
- **Starter Journey** (`/journey`, /menu 🧭, sidebar shows the next step): 11 first steps, each paid once, in any order, $5,850 in total, most of a first spawner ($7,500). Open the menu $100, leave the capital $250, claim land $750, mine 64 stone $250, find a diamond $500, craft diamond gear $500, sell to the server $250, claim /daily $250, list on /ah $500, place a spawner $1,500, place a Fortress Heart $1,000. Rewards are gifts: they never go into the Heart's Treasury. Data: `plugins/FortfallCore/journey.yml`.
- **Live market** (`/market`, /menu 📈): selling pushes that item's server price down and it recovers over hours (`market:` in the config: $150k sold halves it, recovery halves the push every 6h, floor 40%). The sell window shows the % change. Payouts stay whole dollars (a sale's total is rounded down).
- **Kill effects**: cosmetic money sinks played where your victim falls: Blood Burst $5k, Soul Flames $15k, Lightning $40k, Victory Firework $75k, Dragon's Roar $150k. Looks only. **Bought in /shop by VIP and up** (goes straight into your collection, equipped). **Tradeable:** in `/killeffects` (/menu ✨) shift + right-click an owned effect to turn it into an item (a glowing firework star) to trade or sell on /ah; whoever right-clicks it gets the effect. Non-ranked players get them from other players.

## Cases and keys
`/cases` (or /menu 🗝 Cases): see each case's prizes and chances (left-click), open one with a key (right-click), or right-click a key in your hand. Opening shows a spinning row that slows down onto the prize; closing it early still pays (the prize is rolled when the key is used). Rare prizes (≤5%) are announced.
| Case | Prizes (chance) | Keys from |
|---|---|---|
| **Cosmetic** | Kill effects as tradeable items: Blood 38%, Souls 27%, Lightning 18%, Firework 11%, Dragon 5%, 2 Cosmetic keys 1% | Finishing the Starter Journey, Heart level 4+, Emperor kit, /ah |
| **Treasure** | 16 diamonds 22%, $5k 18%, 4 netherite scrap 14%, $10k 12%, zombie spawner 10%, 2 diamond blocks 9%, $25k 7%, 2 netherite ingots 5%, Raider key 2%, blaze spawner 1% (~$5.4k average) | Heart upgrades, every Starfall win, Overlord/Emperor kits, /ah |
| **Raider** | 3 Breach Charges 26%, 16 Reinforced Obsidian 20%, 2 Claim Alarms 14%, a Raider armor piece 14%, a custom weapon 10%, a Guardian piece 8%, 2 Star Charges 5%, 3 Star Shards 3% | Heart level 3+, Overlord/Emperor kits, /ah |
| **Bronze Rank** (store 5 USD) | VIP 70%, VIP+ 22%, Elite 6%, Legend 2%; an owned rank pays 1 Treasure key | **Store only**, bound to the buyer |
| **Silver Rank** (store 12 USD) | VIP+ 45%, Elite 30%, Legend 15%, Titan 8%, Overlord 2%; an owned rank pays 2 Treasure keys | **Store only**, bound to the buyer |
| **Gold Rank** (store 25 USD) | Elite 35%, Legend 30%, Titan 20%, Overlord 11%, Emperor 4%; an owned rank pays 3 Treasure keys | **Store only**, bound to the buyer |
- Keys are items, so they trade and sell on /ah (except bound Rank keys). Heart upgrades pay keys only the first time a player reaches each level (L2: 1 Treasure; L3: +1 Treasure, 1 Raider; L4: 2 Treasure, 1 Raider, 1 Cosmetic; L5: 3 Treasure, 2 Raider, 1 Cosmetic).
- **Store hook** (console, for a webstore): `cases give <player> <cosmetic|treasure|raider|bronze_rank|silver_rank|gold_rank> [amount]`; the store prices shown in /cases and /store are `store.prices.<package>` in the config. Offline players get their keys when they next join.
- ⚠ Mojang's EULA/commercial guidelines forbid selling ranks with perks or crates that can contain gameplay items for real money, and paid loot boxes are gambling-regulated in some countries; stores like Tebex refuse them. The hook is there; what you sell is the server owner's decision.

## Ranks
Sold **only in the store** (real money, `/store`) or won from the rank cases; `/ranks` shows every rank, its perks and its store price (`ranks.<group>.store-price`), and clicking one opens the store. VIP 3 USD, VIP+ 6, Elite 10, Legend 18, Titan 25, **Overlord 35**, **Emperor 50** (CraftingStore's Ranks category is cumulative: upgrades pay the difference). Overlord: 22,000 claim blocks, 20 homes, 80 AH listings, 40 orders, a weekly kit with Treasure + Raider keys. Emperor: gold prefix, 30,000 claim blocks, 25 homes, 100 AH listings, 50 orders, a weekly kit with Treasure, Raider and Cosmetic keys. New groups on a running server: `lp import roles.json.gz` (deploy.sh writes that file).
- **`/store`** (and /menu 🛒, and clicks in /ranks) opens CraftingStore's in-game shop (`/csbuy`): every package with the icons, names and descriptions set in each package's In-Game tab. It needs Settings → Plugin Menu enabled in CraftingStore; without the plugin, /store prints the link (`store.url`).

## Vote rewards
Players vote on server lists; NuVotifier (azuvotifier 3.3.6, port 8192 TCP, must be reachable from the internet) tells fortfall-core, which pays. `/vote` (or /menu 🗳 Vote) shows each site with a clickable link, what you voted on today, your streak, your monthly votes and the vote party.
| Trigger | Reward |
|---|---|
| Each vote (one per site per 20 h) | $250 (untaxed, like /daily) |
| Every listed site voted today | +$500 |
| Streak day (2+ sites that day): every 7 days | 1 Treasure Key |
| Every 30 streak days | Raider + Cosmetic keys, title *Loyal* |
| Vote party: every 100 votes server-wide | a Cosmetic Key to everyone online (cosmetics only, no inflation) |
| Top 3 voters of the month | 3 / 2 / 1 Treasure keys, title *Top Voter* |
Votes for names that never joined are ignored; votes while offline still count (keys wait until they join). Setup per list: create the listing, put its vote page in `vote.sites` (`url`, replacing XXXX), and its Votifier settings (public key from `plugins/Votifier/rsa/public.key` or the token in `plugins/Votifier/config.yml`, port 8192). The exact `service` name each site sends shows in the log as "Vote from <service> for <player>". Test: `testvote username=<name> serviceName=<service>`.

## Store, supporters and the community goal
Full CraftingStore setup (settings, every package and its commands, test steps): **[STORE.md](STORE.md)**.
- `/store` (aliases /donate; /menu 🛒) opens CraftingStore's in-game shop. Every store purchase also runs `storethanks <player> <usd> <package>`: a public thank-you with sound and particles, the *Supporter* title, and progress on the **monthly community goal** (`store.monthly-goal`, 100 USD). Progress is announced at 25/50/75%; at 100% everyone online gets a Cosmetic Key. The 💎 SUPPORTERS board in the keep's hall shows the goal bar and the month's top 3 supporters (names only). Data: `plugins/FortfallCore/supporters.yml`.
- Every key delivery is logged (`[FortfallCore] Keys: 5x Cosmetic for <name>`), every purchase too (`Store purchase: ...`).
- Everyone carries the **menu star** (last hotbar slot, selected on join/respawn after the AuthMe login): right-click in the air or on plain blocks opens /menu; doors, chests, kiosks and case vaults still work with it in hand. It can't be dropped and isn't lost on death.

## Clans
`/clan` (or /menu ⚔ Clans) opens everything: found, invite, members, clan chat, leave/disband, top clans.
- **Found one:** pick a [TAG] (2-5 letters/numbers) and a name; costs $10,000 (`clans.create-cost`, a money sink). Up to 8 members (`clans.max-members`).
- **Clanmates are allies**, exactly like friends: no friendly fire, trusted in each other's claims (removed again on leaving unless they're also friends), their Fortress Hearts resonate, alerts reach them, no bounties on each other.
- **Clan chat:** `/cc <message>`, or toggle it in the menu (`/clan chat`) so everything you type goes to the clan.
- **Tag in chat and tab:** `[WAR] [VIP] Name`, via a LuckPerms prefix on the player stacked before the rank's (`meta-formatting` in `server/plugins/LuckPerms/config.yml`: highest_own + highest_inherited).
- **Ranking:** clan power = sum of the members' Heart power. `/clan top`, the ⚔ TOP CLANS board at spawn (north-west of the keep), and `%fortfall_clan%`.
- Commands: `/clan create <tag> <name>`, `invite <player>`, `accept [tag]`, `leave`, `kick <player>` (leader), `disband` (leader), `chat [message]`, `top`. Invites last 5 minutes; a leader who leaves passes the lead to the longest-standing member. Data: `plugins/FortfallCore/clans.yml`.
- **Staff moderation:** /menu → Admin → Moderate clans (needs `fortfall.admin`): rename a clan, change its tag, or delete it. Deleting removes every member and gives the founder back what they paid to found it.

## Anti-cheat and rollback
- **GrimAC** (movement/combat simulation anti-cheat; Bedrock players are handled through Geyser). Helpers and up get alerts on join (`grim.alerts`), mods can `/grim profile`. Owner's `*` would also exempt it from Grim, so roles.json turns `grim.exempt`/`disabled`/`nosetback` off: the owner plays by the same rules. Grim never kicks or bans on its own (setbacks + staff alerts only). In ngrok mode `deploy.sh` raises the timer tolerance, because the tunnel bunches packets. Its own PacketEvents copy coexists with the one RayTraceAntiXray uses.
- **CoreProtect** logs every block, container and kill. Staff: `/co inspect` (click blocks), `/co lookup user:<name> time:2h`, `/co rollback user:<name> time:1h radius:20`, `/co restore`. Raids are legal here, so use it for real griefing/duping or to settle disputes, not to undo raids.

## Raids (fortfall-core + GriefPrevention)
- Claims (golden shovel) block building, breaking and containers as usual, but only within the **height range the owner sets**. Above and below it, anyone can build and break. Admin claims are protected to the sky.
  - **With the shovel:** the two opposite corners you click set the range. Click one corner low (the bottom of your base) and the other high (the top of your tallest wall). A flat claim still covers 8 blocks above its corners. The bottom is GriefPrevention's usual few blocks below the lower corner.
  - **With commands:** stand in your claim. `/claim height <blocks>` sets the top to that many blocks above the ground at the claim's centre (8–128). `/claim deep <blocks>` sets the bottom that many blocks below it (0–128). `/claim height` or `/claim deep` with no number shows the current range. Limits: `claim-height.max` and `claim-height.max-depth`; data in `plugins/FortfallCore/claim-heights.yml`.
- **TNT** works inside other players' claims. If you place it where you can't build, it is primed on the spot. **Creepers, beds, crystals and withers do not damage claims.**
- **Breach Charge** primes when placed and breaks obsidian, crying obsidian, anchors, ender chests and anvils.
- **Reinforced Obsidian** has tiers I–V, taking 3 / 5 / 7 / 10 / 14 Breach Charge hits (a Star Charge is 2 hits). Charges are the only way through someone's walls. Its owner mines it in one go.
  - **Heart cap:** a tier counts only up to the level of the Fortress Heart guarding the claim, and tier I if there's no Heart. A crack that drops the Heart a level weakens every wall in the claim.
  - **Cost:** tier I makes 4 per craft (4 obsidian, 4 iron blocks, 1 crying obsidian). Each higher tier takes 7 blocks of the tier below and 2 catalysts, and makes 7: gold blocks for II, diamond blocks for III, netherite ingots for IV, Star Shards for V (`/recipes`, ▶ arrow).
  - **No repairs mid-raid:** a block hit by a charge can't be picked up by its owner for 10 minutes (`reinforced-obsidian.repair-lock-minutes`).
  - **Upkeep:** with no Heart guarding it, a block above tier I loses a tier every 24 h (`reinforced-obsidian.upkeep-hours`). Unloaded chunks catch up when they load.
- The **Mason's Pickaxe** (tiers I–V, each crafted from the tier below) is a building tool. It mines obsidian and your own Reinforced Obsidian fast, with Haste that grows with its tier. It can't break anything in someone else's claim.
- **Claim Alarm** is a bell that warns its owner when explosives go off within 24 blocks, +8 per level of the Heart of the bell's claim (64 at V; outside claims, the owner's main Heart). It is blast-proof.
- PvP is on everywhere except admin claims.

Custom items come from crafting recipes (weapons need a netherite ingot, armor a netherite scrap, plus rare materials; see `/recipes`), from `/shop`, and from rare mob drops. Admins can use `/fortfall give <player> <item> [n]`.

| Item | Ability |
|---|---|
| Bloodfang (diamond sword) | 15% lifesteal |
| Stormcaller (diamond sword) | lightning + 4 dmg every 3rd hit, 10s cd |
| Windblade (diamond sword) | right-click dash, 8s cd |
| Frostbite (diamond axe) | Slowness II 3s |
| Raider set (iron) | full set: Speed I + Haste I |
| Guardian set (diamond) | full set: Resistance I |

Every number lives in `fortfall-core/src/main/resources/config.yml`, which becomes `plugins/FortfallCore/config.yml` on the server. Run `/fortfall reload` after editing it.

## Anti-xray
- **Paper anti-xray, engine-mode 1**, up to y 256: ores, obsidian and storage blocks not touching air are sent as stone.
- **RayTraceAntiXray** (needs PacketEvents): exposed valuables and storage (diamond/emerald/gold/lapis ore, ancient debris, chests, barrels, shulkers, ender chests, spawners) stay hidden until the player has line of sight, so x-ray can't see into caves or base rooms. Settings: `server/config/paper-world-defaults.yml`, `server/plugins/RayTraceAntiXray/config.yml`.
- **X-ray alerts** (fortfall-core): 6 diamond / 4 emerald / 5 ancient debris veins in 15 minutes → staff with `fortfall.xray.alerts` get a chat alert with [TP]. Tune under `xray:`.

## /menu and claims
- **`/menu`** opens everything: shop, AH, orders, ranks, recipes, sell hand, spawn, RTP, balance, and point-and-click **Homes** (click = teleport, shift+right-click = delete, "Set home here" asks for a name), **Claims** (blocks left, claim, trust/untrust by name, delete with confirmation) and **Friends** (accept requests, add by clicking an online player). Name prompts are dialogs on Java and forms on Bedrock.
- **`/claim <action>`** for every claim command: `height, deep, list, delete, deleteall, trust, untrust, trustlist, access, container, manager, extend, subdivide, basic, transfer` (staff: `admin, remove, removeall, blocks, ignore`). `/claim help` lists them; plain `/claim` claims around you.
- **Staff access to every claim:** Mods and up (`griefprevention.ignoreclaims`) can always build, open and use things in any player claim, with no `/ignoreclaims` toggle (GP's own toggle is off after every relog). Admin claims (the capital) stay closed; building there needs `fortfall.spawn.build`.
- **Claim blocks by rank** (`claim-blocks:`, stacking up the ladder): default 2,500 (about 50×50) · VIP 3,500 · VIP+ 5,000 · Elite 7,500 · Legend 11,500 · Titan 17,500 · Overlord 23,500 · Emperor 31,500, plus ~100 per active hour. Staff (admin+) +50,000.
- The vanilla **locator bar** (player dots above the hotbar) is off (`locator-bar:`).

## Homes, orders, recipes
- `/sethome 2` works: numeric names are stored as `home2` (Essentials rejects pure numbers). Bed homes (`/home bed`) are disabled. Typing `/sethome ` suggests example names.
- Owner only: `/home NAME PLAYER` teleports to another player's home (it becomes Essentials' `/home PLAYER:NAME`). Permission `fortfall.home.others`, which only the Owner gets (through `*`). Anyone else sees the vanilla "Unknown or incomplete command" error.
- `/order` → NEW ORDER → pick an item → a dialog asks for amount and price (Bedrock players get a native form via Floodgate; typing in chat still works).
- `/recipes` lists every custom item; click one for its 3x3 recipe, mob drops and shop price. All custom recipes are also unlocked in the vanilla recipe book.

## Starfall
- Every 2 h (only with 3+ players online) a Star crashes at a random wild spot 500–3000 blocks from spawn, never in claims. 5-minute warning in chat, title and a countdown boss bar with coordinates.
- It lands as a crater with a beacon (purple beam, visible from afar) and 8 Star Guardians (wither skeletons, blazes, vindicators) in diamond armor, with 3× health, 1.5× damage and a bit more speed. Their armor never drops.
- Kill every guardian, then right-click the beacon and survive 45 s: 2 more guardians join every 15 s of claiming. Taking damage or walking off resets it, and nearby players see who is claiming it. Winner: 3–6 **Star Shards** + $5k–15k. Unclaimed Stars fade after 20 min.
- Star Shards come from Starfalls and Star Shard Spawners (see Spawners). They craft the Star tier: **Star Charge** (a Breach Charge that hits Reinforced Obsidian twice), **Stellar Pickaxe** (3x3 mining, sneak for 1 block, smelted ore drops), **Astral Blade** (hits make the target glow and take +10% damage from everyone for 5 s).
- Status in /menu. Admin: `/fortfall starfall [warning seconds]`, `/fortfall starfall stop`. Settings under `starfall:`.

## Fortress Heart
- **One per claim**, placed inside your own claim: a player with several claims can have a Heart in each. Your **main Heart** (highest level, then richest) is the one the Crown, /stats, the 10% income, interest, claim blocks and respawning use, so extra Hearts don't stack those; `/heart` opens the Heart of the claim you stand in (else your main one), and everything tied to a place (wall tiers, alarms, spawners, mob-free claims, intruder alerts) uses the Heart of that claim. Get it by crafting (4 diamonds + 2 obsidian + 2 gold blocks around a lodestone) or on /ah. A picked-up Heart keeps its level (shown in its name), so levelled Hearts can be sold on /ah. Not in /shop.
- **Treasury**: 10% of everything you earn (/sell, AH, orders, spawners, Starfall) flows in automatically; deposit/withdraw from its menu (no withdrawing in combat or while it's being cracked). 1% interest a day (max $5k/day, main Heart only), paid in whole dollars.
- **Levels I–V** (right-click the Heart → Upgrade): II $25k + 8 diamond blocks · III $75k + 4 netherite ingots + 2 Star Shards · IV $200k + 2 netherite blocks + 4 Shards · V $500k + 2 nether stars + 8 Shards.
- **Bonuses** by bonus level (= level + up to +2 resonance from friends' Hearts within 48 blocks): +1,000 claim blocks per level (main Heart only), spawners in your claim 5% faster per level, Regeneration I (Haste I from bonus level 3) for you and friends in your claim, even mid-fight, respawn at your Heart (unless you have a bed), no hostile mob spawns in your claim (switchable in the Heart menu), alerts when strangers enter your claim.
- **Cracking**: anyone else (except players in spectator mode, who just see the view-only menu with its Treasury and Star Shards) right-clicks it and survives a channel (60 s at level I, +15 s per level, 3x while the owner is offline; damage or walking off cancels). Owner and friends get a ⚠ alert. Success steals 25% of the Treasury (15% at level V), drops the Heart one level, then it's shielded for 6 h.
- **Heart menu** (right-click it): top row Treasury · level/bonus level · defense · squad bonus; middle the **level path** of 5 hearts (❤ reached, 💔 locked) with each level's bonuses and cost, click the next one to upgrade; bottom deposit · withdraw · mob switch · pick up. `/guide` → ❤ Heart levels explains the costs.
- It can't be broken, blown up or pushed. The owner can pick it up from its menu (the Treasury and stored Star Shards are paid out, and the item keeps its level).
- **Also tied to its level:** the strongest Reinforced Obsidian tier that counts in the claim (see Raids), and +8 blocks of Claim Alarm range per level. It also stores the Star Shards your Star Shard Spawners find.
- Settings under `heart:` in the FortfallCore config. Data in `plugins/FortfallCore/hearts.yml`.

## Titles and /guide
- **Titles** are earned by doing things; unlocking one shows a 🏆 title on screen and is announced to everyone. Wear one from `/titles` (or /menu → Titles): it shows next to your name in chat, tab and above your head (a LuckPerms suffix).
  Heartbreaker (crack a Heart) · Serial Heartbreaker (5) · Stargazer (claim a Star) · Star Hoarder (5) · Yoinker (mine a spawner from someone's claim) · Demolitionist (destroy Reinforced Obsidian) · Landlord (place your Heart) · Fortress Lord (Heart level V) · Unbreakable (survive a crack attempt) · Squad Leader (3 friends) · Tycoon ($1,000,000) · First Blood (kill a player). Stored in `plugins/FortfallCore/titles.yml`.
- **`/guide`** (or /menu → 📖 How FORTFALL works): 12 topics explaining every mechanic: getting started, raids, Fortress Heart, Starfall, money, spawners, ranks, friends, custom items, titles, rules, commands. Hover to read, click to get it in chat.

## Spawners (SmartSpawner)
- DonutSMP-style: no mobs spawn; loot and XP collect in the spawner's GUI, where they can be sold. Sneak-place to stack.
- The AFK income: **/shop** sells them from $7.5k (chicken, cow, zombie) to $17k (blaze), about 30 hours of loot to pay back (`spawners:` in the FortfallCore config). Or silk-touch a dungeon spawner. Mined spawners go straight into your inventory.
- Loot sells only from the spawner's menu, at whole-dollar prices in `server/plugins/SmartSpawner/sell_integration.yml` (junk like sticks, sugar and bows: $0).
- **Star Shard Spawner** (16 Star Shards, 2 in each slot around a Blaze spawner; shift-click crafts as many as the grid allows):
  - **It's SmartSpawner's own nether-star item spawner.** `server/plugins/SmartSpawner/spawner_items.yml` sets it to drop 1-3 blaze rods per spawn (8x a Blaze spawner), never nether stars, with `display_name: "Star Shard"` for its menu title, and `language/en_US/items.yml` names it "Star Shard Spawner". So placing, stacking (only with other Star Shard Spawners), mining a stack, hoppers and its menu all work like any spawner.
  - **Shards:** every 25 s cycle it runs (a player within 64 blocks), each stacked Star Shard Spawner has a 0.1% chance to find a Star Shard (`star-spawner.chance-per-spawner`). That's about 1 shard per 7 h for one spawner, or 1 per 8 min for a stack of 50.
  - **Where the shard goes:** into the Fortress Heart of the claim the spawner stands in. Take shards from the Heart menu; they're also paid out when you pick the Heart up. Outside a claim, or in a claim without a Heart, nothing is found.
  - **Old items:** Star Shard Spawner items from before this change (Blaze-based) turn into the new kind when their owner joins.
- **Spawners are raid loot**: anyone can silk-touch them out of other players' claims (not admin claims), and the owner gets a ⚠ RAID warning. Opening, selling from and stacking someone else's spawner stay claim-protected.

## Friends
`/friend add|accept|deny|remove <player>`, `/friend list`. Friends are trusted (build, containers) on each other's claims, including new ones, can't hurt each other, and get a note when the other joins. Max 10 (`friends.max`). Unfriending a clanmate keeps their claim access until one of you leaves the clan.

## Backups
Every 6 hours (`backups.every-hours`, counted from the newest zip, so restarts don't reset the clock; the first one an hour after start-up) fortfall-core pauses saving, zips the world + plugin data (balances, ranks, claims, orders, spawners, friends) to `~/papermc/backups/auto/`, and keeps the newest 8 (`backups.keep`). `/fortfall backup` runs one now. Restore: stop the server, unzip over `~/papermc`.

## Bedrock
- Geyser and Floodgate are installed. Bedrock names get a `.` prefix (e.g. `.Steve`).
- Bedrock players register through AuthMe like everyone else.
- Custom items appear as vanilla items with their names, and chest menus work.
