# FORTFALL Store Catalog

Everything sold at **https://fortfall.craftingstore.net** (USD), ready to copy into CraftingStore.
Setup of the store itself (settings, testing): see [STORE.md](STORE.md).

**Rules for every text field:** no emojis (CraftingStore shows them as `????`). Use `✦ ★ » ►` if you want symbols.
In-game descriptions: one line per row (press Enter between lines). Colours use `&` codes.

**Package pages** (used by /store clicks; `ranks.<group>.store-link` / `store.links.<key>`): VIP 1603600, VIP+ 1603603, Elite 1603606, Legend 1603612, Titan 1603615, Overlord 1603618, Emperor 1603621, Cosmetic 1603627, 5x Cosmetic 1603630, Treasure 1603633, Raider 1603636, Bronze 1603639, Silver 1603642, Gold 1603645 — all `https://fortfall.craftingstore.net/package/<id>`.

**Prices in-game:** `/store` and `/cases` read prices from `plugins/FortfallCore/config.yml` →
`store.prices` (keys) and `ranks.<group>.store-price` (ranks). Keep them equal to CraftingStore. An empty price
hides that package in `/store`.

**Commands:** all on **Initial** · **Execute directly** (runs even when the player is offline). `{player}` is the
name entered at checkout; `{amount}` is how many of that package were bought.

---

## Category 1 — Ranks

| Field | Value |
|---|---|
| Name | `Ranks` |
| Cumulative packages | **On** (upgrades pay the difference) · respects sales On · show bought packages On |
| In-Game name / material | `&a&lRanks` · Emerald · amount 1 |
| In-Game description | `&7Permanent ranks, VIP to Emperor` / `&7Upgrade and pay only the difference` |

Description (website, code view):
```html
<p><strong>Permanent ranks for FORTFALL.</strong> Bought once, kept forever. Every rank includes everything from the ranks below it.</p>
<ul>
  <li><strong>Upgrade anytime:</strong> you only pay the difference from your current rank.</li>
  <li><strong>Instant delivery:</strong> within a few minutes, even if you're offline.</li>
  <li>Use your <strong>exact in-game name</strong> at checkout (Bedrock players: with the dot, e.g. <code>.Steve</code>).</li>
</ul>
```

**Every rank package:** Enable On · Pay what they want Off · Advanced: **Per User Limits On → 1**, **Disable the
quantity option On**, everything else Off · Click message `&6[FORTFALL] &eBuy {name} here: &b{link}` · Custom Model
Data empty · Virtual currency empty · Gateways all.

Commands (replace `<group>` / price / name):
1. Initial: `lp user {player} parent add <group>`
2. Initial: `storethanks {player} <price> <Name>`
3. Chargeback (and Refund): `lp user {player} parent remove <group>` (optionally also `ban {player} Chargeback`)

### VIP — 3 USD — group `vip`
In-Game: `&a&lVIP` · **Emerald** · 1
```
&7[VIP] prefix, 3,500 claim blocks
&74 homes, 18 AH listings, /rtp 20s
&7/craft /hat /ec, weekly VIP kit
```
```html
<p><strong>[VIP]</strong> Your first step up.</p>
<ul><li>[VIP] prefix in chat and tab</li><li>3,500 claim blocks (free players: 2,500)</li><li>4 homes</li><li>18 auction listings, 6 buy orders</li><li>/rtp every 20s</li><li>/craft, /hat, /ec</li><li>Weekly VIP kit</li></ul>
```

### VIP+ — 6 USD — group `vipplus`
In-Game: `&b&lVIP+` · **Diamond** · 1
```
&75,000 claim blocks, 6 homes
&730 AH listings, /rtp 10s
&7/feed, /nick, colored chat
&7Everything from VIP
```
```html
<p><strong>[VIP+]</strong> More of everything.</p>
<ul><li>5,000 claim blocks (free players: 2,500)</li><li>6 homes</li><li>30 auction listings, 10 buy orders</li><li>/rtp every 10s</li><li>/feed, /nick, colored chat</li><li>Weekly VIP+ kit</li><li>Everything from VIP</li></ul>
```

### Elite — 10 USD — group `elite`
In-Game: `&d&lElite` · **Diamond Chestplate** · 1
```
&77,500 claim blocks, 8 homes
&740 AH listings, /rtp 5s
&7Portable anvil, smithing & more
&7Everything from VIP+
```
```html
<p><strong>[Elite]</strong> Serious builder.</p>
<ul><li>7,500 claim blocks (free players: 2,500)</li><li>8 homes</li><li>40 auction listings, 15 buy orders</li><li>/rtp every 5s</li><li>/anvil, /grindstone, /stonecutter, /smithingtable, /loom, /condense</li><li>/ptime, /pweather</li><li>Weekly Elite kit</li><li>Everything from VIP+</li></ul>
```

### Legend — 18 USD — group `legend`
In-Game: `&6&lLegend` · **Totem of Undying** · 1
```
&711,500 claim blocks, 10 homes
&750 AH listings, /rtp 3s
&7/repair, /ext, chat formatting
&7Everything from Elite
```
```html
<p><strong>[Legend]</strong> Known across the realm.</p>
<ul><li>11,500 claim blocks (free players: 2,500)</li><li>10 homes</li><li>50 auction listings, 20 buy orders</li><li>/rtp every 3s</li><li>/repair ($250, 10 min cooldown)</li><li>/ext, /disposal, chat formatting</li><li>Weekly Legend kit</li><li>Everything from Elite</li></ul>
```

### Titan — 25 USD — group `titan`
In-Game: `&5&lTitan` · **Nether Star** · 1
```
&717,500 claim blocks, 15 homes
&764 AH listings, no /rtp cooldown
&7/repair all
&7Everything from Legend
```
```html
<p><strong>[Titan]</strong> A force on the server.</p>
<ul><li>17,500 claim blocks (free players: 2,500)</li><li>15 homes</li><li>64 auction listings, 30 buy orders</li><li>/rtp with no cooldown</li><li>/repair all ($1,000)</li><li>Weekly Titan kit</li><li>Everything from Legend</li></ul>
```

### Overlord — 35 USD — group `overlord`
In-Game: `&3&lOverlord` · **Trident** · 1
```
&723,500 claim blocks, 20 homes
&780 AH listings, 40 orders
&7Weekly Treasure + Raider key
&7Everything from Titan
```
```html
<p><strong>[Overlord]</strong> Rules from the shadows.</p>
<ul><li>23,500 claim blocks (free players: 2,500)</li><li>20 homes</li><li>80 auction listings, 40 buy orders</li><li>Weekly kit with a <strong>Treasure</strong> and a <strong>Raider</strong> key</li><li>Everything from Titan</li></ul>
```

### Emperor — 50 USD — group `emperor`
In-Game: `&e&lEmperor` · **Dragon Head** · 1
```
&6Gold prefix &7- 31,500 claim blocks
&725 homes, 100 AH listings
&7Weekly 2 Treasure, Raider, Cosmetic keys
&7Everything from Overlord
```
```html
<p><strong>[Emperor]</strong> The highest rank of the empire.</p>
<ul><li>Gold [Emperor] prefix</li><li>31,500 claim blocks (free players: 2,500)</li><li>25 homes</li><li>100 auction listings, 50 buy orders</li><li>Weekly kit with 2 <strong>Treasure</strong>, a <strong>Raider</strong> and a <strong>Cosmetic</strong> key</li><li>Everything from Overlord</li></ul>
```

---

## Category 2 — Case Keys

| Field | Value |
|---|---|
| Name | `Case Keys` |
| Cumulative packages | Off (all three) |
| In-Game name / material | `&6&lCase Keys` · Tripwire Hook · amount 1 |
| In-Game description | `&7Keys for every FORTFALL case` / `&dCosmetic &7- &6Treasure &7- &cRaider` / `&6Bronze &7- &fSilver &7- &eGold &7Rank` / `&8Open them at spawn or with /cases` |

Description (website):
```html
<p><strong>Keys for every FORTFALL case.</strong> Open them at the vaults beside the portal in the keep, or with <code>/cases</code>. Every case's full odds are shown in-game.</p>
<ul>
  <li><strong>Cosmetic:</strong> kill effects</li>
  <li><strong>Treasure:</strong> money, diamonds, netherite, spawners</li>
  <li><strong>Raider:</strong> raid gear, custom weapons, Star items</li>
  <li><strong>Bronze / Silver / Gold Rank:</strong> a permanent rank</li>
</ul>
<p>Cosmetic, Treasure and Raider keys are items you can trade or sell on <code>/ah</code>. Rank keys are bound to you. Opened cases can't be refunded.</p>
```

**Key packages:** Enable On · Per User Limits **Off** · Disable quantity option **Off** · no Chargeback/Refund
command · Click message `&6[FORTFALL] &eBuy {name} here: &b{link}`.
- **Single keys** (`{amount}` in the command): Advanced → **Run commands once for multiple payments: On**.
- **Packs** (fixed number): Advanced → **Run commands once: Off**.

### Cosmetic Key — 1 USD — config `store.prices.cosmetic`
In-Game: `&d&lCosmetic Key` · **Tripwire Hook** · 1 · `&7A random kill effect, as a tradeable item`
Commands: `cases give {player} cosmetic {amount}` · `storethanks {player} 1 Cosmetic Key`
```html
<p><strong>Cosmetic Key</strong>: a random kill effect, played where your victim falls.</p>
<ul><li>Blood Burst 38%</li><li>Soul Flames 27%</li><li>Lightning Strike 18%</li><li>Victory Firework 11%</li><li>Dragon's Roar 5%</li><li>2 more Cosmetic Keys 1%</li></ul>
<p>Effects drop as items: equip, trade or sell them on <code>/ah</code>.</p>
```

### 5x Cosmetic Keys — 3.50 USD — config `store.prices.cosmetic-5`
In-Game: `&d&l5x Cosmetic Keys` · **Tripwire Hook** · **5** · `&75 random kill effects, cheaper`
Commands: `cases give {player} cosmetic 5` · `storethanks {player} 3.5 5x Cosmetic Keys`
Description: same as Cosmetic Key, plus `<p>5 keys for the price of 3.5.</p>`

### Treasure Key — 2 USD — config `store.prices.treasure`
In-Game: `&6&lTreasure Key` · **Gold Nugget** · 1 · `&7Money, diamonds, netherite, spawners`
Commands: `cases give {player} treasure {amount}` · `storethanks {player} 2 Treasure Key`
```html
<p><strong>Treasure Key</strong>: riches from the imperial vaults.</p>
<ul><li>16 diamonds 22%</li><li>$5,000 18%</li><li>4 netherite scrap 14%</li><li>$10,000 12%</li><li>Zombie spawner 10%</li><li>2 diamond blocks 9%</li><li>$25,000 7%</li><li>2 netherite ingots 5%</li><li>Raider Key 2%</li><li>Blaze spawner 1%</li></ul>
```

### Raider Key — 3 USD — config `store.prices.raider`
In-Game: `&c&lRaider Key` · **TNT** · 1 · `&7Breach charges, raid gear, weapons`
Commands: `cases give {player} raider {amount}` · `storethanks {player} 3 Raider Key`
```html
<p><strong>Raider Key</strong>: tools for war.</p>
<ul><li>3 Breach Charges 26%</li><li>16 Reinforced Obsidian 20%</li><li>2 Claim Alarms 14%</li><li>A Raider armor piece 14%</li><li>A custom weapon 10% (Bloodfang, Stormcaller, Windblade or Frostbite)</li><li>A Guardian armor piece 8%</li><li>2 Star Charges 5%</li><li>3 Star Shards 3%</li></ul>
```

### Bronze Rank Key — 5 USD — config `store.prices.bronze_rank`
In-Game: `&6&lBronze Rank Key` · **Brick** · 1 · `&7VIP 70% - VIP+ 22%` / `&7Elite 6% - Legend 2%`
Commands: `cases give {player} bronze_rank {amount}` · `storethanks {player} 5 Bronze Rank Key`
```html
<p><strong>Bronze Rank Key</strong>: one key, one permanent rank.</p>
<ul><li>VIP: 70%</li><li>VIP+: 22%</li><li>Elite: 6%</li><li>Legend: 2%</li></ul>
<p>Already have the rank you win (or better)? You get a <strong>Treasure Key</strong> instead.</p>
<p>Open it at the bronze vault beside the portal in the keep, or with <code>/cases</code>. The key is bound to you and can't be traded. Opened cases can't be refunded.</p>
```

### Silver Rank Key — 12 USD — config `store.prices.silver_rank`
In-Game: `&7&lSilver Rank Key` · **Iron Ingot** · 1 · `&7VIP+ 45% - Elite 30% - Legend 15%` / `&7Titan 8% - Overlord 2%`
Commands: `cases give {player} silver_rank {amount}` · `storethanks {player} 12 Silver Rank Key`
```html
<p><strong>Silver Rank Key</strong>: better odds, no VIP.</p>
<ul><li>VIP+: 45%</li><li>Elite: 30%</li><li>Legend: 15%</li><li>Titan: 8%</li><li>Overlord: 2%</li></ul>
<p>Already have the rank you win (or better)? You get <strong>2 Treasure Keys</strong> instead.</p>
<p>Open it at the silver vault beside the portal in the keep, or with <code>/cases</code>. The key is bound to you and can't be traded. Opened cases can't be refunded.</p>
```

### Gold Rank Key — 25 USD — config `store.prices.gold_rank`
In-Game: `&e&lGold Rank Key` · **Gold Ingot** · 1 · `&7Elite 35% - Legend 30% - Titan 20%` / `&7Overlord 11% - &6Emperor 4%`
Commands: `cases give {player} gold_rank {amount}` · `storethanks {player} 25 Gold Rank Key`
```html
<p><strong>Gold Rank Key</strong>: the top ranks within reach.</p>
<ul><li>Elite: 35%</li><li>Legend: 30%</li><li>Titan: 20%</li><li>Overlord: 11%</li><li><strong>Emperor: 4%</strong></li></ul>
<p>Already have the rank you win (or better)? You get <strong>3 Treasure Keys</strong> instead.</p>
<p>Open it at the gold vault beside the portal in the keep, or with <code>/cases</code>. The key is bound to you and can't be traded. Opened cases can't be refunded.</p>
```

---

## Optional extras (not created yet)
When you add one in CraftingStore, also put its price into `store.prices` so it shows in `/store`.

| Package | Price | Config key | In-Game material / amount | Commands |
|---|---|---|---|---|
| 10x Cosmetic Keys | 6.50 USD | `cosmetic-10` | Tripwire Hook / 10 | `cases give {player} cosmetic 10` · `storethanks {player} 6.5 10x Cosmetic Keys` |
| 5x Treasure Keys | 9 USD | `treasure-5` | Gold Ingot / 5 | `cases give {player} treasure 5` · `storethanks {player} 9 5x Treasure Keys` |
| 10x Treasure Keys | 16 USD | `treasure-10` | Gold Block / 10 | `cases give {player} treasure 10` · `storethanks {player} 16 10x Treasure Keys` |
| 5x Raider Keys | 13 USD | `raider-5` | TNT / 5 | `cases give {player} raider 5` · `storethanks {player} 13 5x Raider Keys` |
| 10x Raider Keys | 24 USD | `raider-10` | TNT / 10 | `cases give {player} raider 10` · `storethanks {player} 24 10x Raider Keys` |
| Starter Pack (Bundles category, limit 1) | 6 USD | `starter-pack` | Chest / 1 | `lp user {player} parent add vip` · `cases give {player} treasure 3` · `cases give {player} cosmetic 3` · `storethanks {player} 6 Starter Pack` · Chargeback: `lp user {player} parent remove vip` |

Packs: Advanced → **Run commands once: Off**; Starter Pack: Per User Limit 1, quantity off.
