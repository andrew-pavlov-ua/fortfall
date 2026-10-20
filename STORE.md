# FORTFALL store (CraftingStore live, Tebex being set up) — setup sheet

Store: https://fortfall.craftingstore.net (USD). The server polls the store every few minutes and runs each
package's commands in the console. Every key delivery is logged as `[FortfallCore] Keys: ...`, every thank-you as
`[FortfallCore] Store purchase: ...`.

## Store settings (Settings → Webshop)
- Require premium accounts: **Off** (cracked + Bedrock players)
- Use usernames instead of UUID's: **On**
- Show discount & gift-card box: **On**
- Settings → Plugin Menu: **enabled** (so `/store` opens the in-game shop, `/csbuy`)
- Terms: "All purchases are digital and delivered automatically to the in-game name entered at checkout. Opened cases
  and used keys cannot be refunded. Chargebacks result in removal of purchased ranks and a ban. Odds are shown
  in-game (/cases) and on each package."

## Commands on every package
Each package gets its delivery command **plus** a thank-you line (Initial · Execute directly):

    storethanks {player} <price in USD> <package name>

It announces the purchase to everyone, gives the *Supporter* title, and fills the monthly community goal
(`store.monthly-goal`, default 100 USD). When the goal fills, everyone online gets a Cosmetic Key. The spawn board in
the keep's hall shows the goal and the month's top 3 supporters (names only, never amounts).

Chargeback / Refund lines (ranks): `lp user {player} parent remove <group>` and, if you want, `ban {player} Chargeback`.

## Ranks (cumulative category: upgrades pay the difference) · Per User Limit 1 · quantity off
| Package | Price | Commands |
|---|---|---|
| VIP | 3 | `lp user {player} parent add vip` · `storethanks {player} 3 VIP` |
| VIP+ | 6 | `lp user {player} parent add vipplus` · `storethanks {player} 6 VIP+` |
| Elite | 10 | `lp user {player} parent add elite` · `storethanks {player} 10 Elite` |
| Legend | 18 | `lp user {player} parent add legend` · `storethanks {player} 18 Legend` |
| Titan | 25 | `lp user {player} parent add titan` · `storethanks {player} 25 Titan` |
| Overlord | 35 | `lp user {player} parent add overlord` · `storethanks {player} 35 Overlord` |
| Emperor | 50 | `lp user {player} parent add emperor` · `storethanks {player} 50 Emperor` |

(For upgrades the cumulative price is lower; the `storethanks` price only feeds the goal, so being a little high
there is harmless.)

## Case keys
Singles: Advanced → "Run commands once for multiple package payments" **On**, quantity allowed, `{amount}` in the
command. Packs: run-once **Off**, fixed number.

| Package | Price | Commands |
|---|---|---|
| Cosmetic Key | 1 | `cases give {player} cosmetic {amount}` · `storethanks {player} 1 Cosmetic Key` |
| 5× Cosmetic Keys | 3.50 | `cases give {player} cosmetic 5` · `storethanks {player} 3.5 5x Cosmetic Keys` |
| 10× Cosmetic Keys | 6.50 | `cases give {player} cosmetic 10` · `storethanks {player} 6.5 10x Cosmetic Keys` |
| Treasure Key | 2 | `cases give {player} treasure {amount}` · `storethanks {player} 2 Treasure Key` |
| 5× Treasure Keys | 9 | `cases give {player} treasure 5` · `storethanks {player} 9 5x Treasure Keys` |
| 10× Treasure Keys | 16 | `cases give {player} treasure 10` · `storethanks {player} 16 10x Treasure Keys` |
| Raider Key | 3 | `cases give {player} raider {amount}` · `storethanks {player} 3 Raider Key` |
| 5× Raider Keys | 13 | `cases give {player} raider 5` · `storethanks {player} 13 5x Raider Keys` |
| 10× Raider Keys | 24 | `cases give {player} raider 10` · `storethanks {player} 24 10x Raider Keys` |
| Bronze Rank Key | 5 | `cases give {player} bronze_rank {amount}` · `storethanks {player} 5 Bronze Rank Key` |
| Silver Rank Key | 12 | `cases give {player} silver_rank {amount}` · `storethanks {player} 12 Silver Rank Key` |
| Gold Rank Key | 25 | `cases give {player} gold_rank {amount}` · `storethanks {player} 25 Gold Rank Key` |

With `{amount}` singles, the thank-you counts one key's price per purchase; fine for the goal.

## Bundles · Per User Limit 1 · quantity off
| Package | Price | Commands |
|---|---|---|
| Starter Pack (VIP + 3 Treasure + 3 Cosmetic) | 6 | `lp user {player} parent add vip` · `cases give {player} treasure 3` · `cases give {player} cosmetic 3` · `storethanks {player} 6 Starter Pack` |

## Test
1. 100% coupon → buy a Cosmetic Key for a test name that has joined once.
2. Within a few minutes the console shows `Keys: 1x Cosmetic for <name>` and `Store purchase: ...`, and the player
   gets the key and a public thank-you.
3. Remove test progress afterwards if you like: delete `plugins/FortfallCore/supporters.yml` while the server is
   stopped (it only holds goal/supporter totals).

## Tebex (being set up; CraftingStore stays live until the switch)
Both plugins are installed; Tebex does nothing until `tebex secret` is set. Same packages, same console commands,
only the variables change: `{player}` → `{username}`, `{amount}` → `{purchaseQuantity}`.
Docs: https://docs.tebex.io/creators/command-management/an-introduction-to-commands

**1. Configure product delivery** → Game Servers → add a server: type **Minecraft (Offline/Geyser)** (cracked names;
not "Online Mode"), name `FORTFALL`. Copy the **secret key**. After the next deploy, in the server console:
`tebex secret <key>`. The card turns green once the plugin checks in.

**2. Packages** (Packages → create category "Ranks", "Keys", "Bundles"). On every command: "Require player to be online"
**off** (FORTFALL delivers to offline players too). Every package also gets the thank-you as its last command:
`storethanks {username} {packagePrice} {packageName}`

Ranks (one-off, cumulative category if offered, limit 1 per user, quantity off). Initial command, plus the same
line with `parent remove` as **Chargeback** and **Refund** command:

| Package | USD | Initial command |
|---|---|---|
| VIP | 3 | `lp user {username} parent add vip` |
| VIP+ | 6 | `lp user {username} parent add vipplus` |
| Elite | 10 | `lp user {username} parent add elite` |
| Legend | 18 | `lp user {username} parent add legend` |
| Titan | 25 | `lp user {username} parent add titan` |
| Overlord | 35 | `lp user {username} parent add overlord` |
| Emperor | 50 | `lp user {username} parent add emperor` |

Keys (quantity allowed on singles):

| Package | USD | Initial command |
|---|---|---|
| Cosmetic Key | 1 | `cases give {username} cosmetic {purchaseQuantity}` |
| 5× Cosmetic Keys | 3.50 | `cases give {username} cosmetic 5` |
| Treasure Key | 2 | `cases give {username} treasure {purchaseQuantity}` |
| Raider Key | 3 | `cases give {username} raider {purchaseQuantity}` |
| Bronze Rank Key | 5 | `cases give {username} bronze_rank {purchaseQuantity}` |
| Silver Rank Key | 12 | `cases give {username} silver_rank {purchaseQuantity}` |
| Gold Rank Key | 25 | `cases give {username} gold_rank {purchaseQuantity}` |

Package descriptions: copy them from STORE-CATALOG.md.

**3. Customer support contact** → Checkout Settings: a support email you read (not a parent's private one if
you'd rather not show it; a new Gmail like fortfall.support@… works).

**4. Link Wallet**: the payout account. Tebex needs an adult for payouts (same as PayPal): the parent who opened
PayPal Business links it.

**5. Storefront**: pick a template, name FORTFALL, logo `store-assets/` (mark/logo PNGs). Then **Submit for Review**.

**After approval (the switch):**
1. Copy each package's page link into `plugins/FortfallCore/config.yml` → `store.tebex.links` (ranks by group
   name: vip, vipplus, …) and set `store.provider: tebex`. Update the website package links (`website/index.html`).
2. Test: Tebex → Payments → **Create manual payment** for a player who has joined once; the console shows
   `Keys: ...` / `Store purchase: ...` within a few minutes.
3. Remove CraftingStore: delete its lines from `plugins.lock` and `plugins.sha256` and `.cache/jars/CraftingStore-*.jar`
   (deploy installs every jar in that folder), then deploy.
