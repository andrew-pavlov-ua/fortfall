// End-to-end FORTFALL test: two bots + console via FIFO. Prints PASS/FAIL lines.
const path = process.env.DEPS + '/node_modules/'
const mineflayer = require(path + 'mineflayer')
const { Vec3 } = require(path + 'vec3')
const fs = require('fs')

const FIFO = process.env.FIFO
const console_ = (cmd) => fs.appendFileSync(FIFO, cmd + '\n')
// Bots spawn in the capital's own world; Essentials `tp x y z` keeps the player's world, so the first hop out names the world.
const toSurvival = (name, xyz) => console_(`execute in minecraft:overworld run minecraft:tp ${name} ${xyz}`)
const wait = (ms) => new Promise(r => setTimeout(r, ms))
const results = []
const check = (name, ok, extra = '') => { results.push(ok); console.log(`${ok ? 'PASS' : 'FAIL'} ${name} ${extra}`) }

function join (username) {
  return new Promise((resolve, reject) => {
    const bot = mineflayer.createBot({ host: 'localhost', port: +(process.env.SERVER_PORT || 25565), username, version: '26.1', auth: 'offline' })
    bot.chatLog = []
    bot.on('messagestr', m => bot.chatLog.push(m))
    bot._client.on('action_bar', d => bot.chatLog.push(JSON.stringify(d.text))) // Paper's own action bar packet; mineflayer ignores it
    bot.once('spawn', () => resolve(bot))
    bot.once('kicked', r => reject(new Error(username + ' kicked: ' + JSON.stringify(r))))
    bot.once('error', reject)
  })
}
const saw = (bot, re, since = 0) => bot.chatLog.slice(since).some(m => re.test(m))
const openWindow = (bot, cmd) => new Promise(resolve => {
  const t = setTimeout(() => resolve(null), 5000)
  bot.once('windowOpen', w => { clearTimeout(t); resolve(w) })
  bot.chat(cmd)
})
const named = (item) => item ? JSON.stringify(item.customName || '') : ''
const vipSlot = (w) => w.slots.findIndex((it, i) => i < 9 && /"VIP"/.test(named(it))) // ranks sit centred, so find VIP by name
const count = (bot, x0, z0, x1, z1, y, type) => {
  let n = 0
  for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) if (bot.blockAt(new Vec3(x, y, z))?.name === type) n++
  return n
}

;(async () => {
  for (const c of ['gamerule spawn_monsters false', 'gamerule doMobSpawning false', 'kill @e[type=!player,type=!text_display,type=!item_display]', 'time set day', 'eco reset Owner']) console_(c)
  console_('forceload add 280 280 320 320')
  await wait(2000)
  console_('fill 280 90 280 320 99 320 stone') // a thick base: TNT holes must never drop a bot into the random world below
  console_('fill 280 100 280 320 100 320 stone')
  console_('fill 280 101 280 320 115 320 air')
  console_('authme register Raider raidpass1')
  console_('lp group default permission set grim.exempt true') // test-only: bots' scripted movement isn't a real client
  console_('lp group owner permission set grim.exempt true') // owner's roles.json turns its '*' exemption off; the bot needs it back
  console_('lp group default permission set fortfall.orders.classic true') // bots can't click dialog windows: keep the chest picker

  const owner = await join('Owner')
  await wait(1500)
  owner.chat('/register ownerpass1 ownerpass1')
  await wait(2000)
  check('authme register', saw(owner, /regist|logged|success/i), owner.chatLog.slice(-3).join(' | '))

  // Capital (own void world, built on first start): you spawn there, holograms float above, kiosk shrines open menus
  await wait(1500)
  const keepPortal = owner.findBlock({ matching: owner.registry.blocksByName.nether_portal.id, maxDistance: 64 })
  let mark = 0
  check('players spawn at the capital (keep portal nearby)', !!keepPortal, keepPortal && keepPortal.position.toString())
  console.log('capital time of day:', owner.time.timeOfDay)
  const displays = Object.values(owner.entities).filter(e => /display/.test(e.name || '')).length
  check('capital holograms + spinning kiosk icons', displays >= 20, displays)
  // SHOP shrine sits at angle 242 on the ring of 28 around the keep: (-25, 101, 13)
  console_('execute at Owner run minecraft:tp Owner -21.5 101 13.5 90 20'); await wait(1500)
  const shopWindow = (open) => new Promise(resolve => {
    const t = setTimeout(() => resolve(null), 5000)
    owner.once('windowOpen', win => { clearTimeout(t); resolve(win) })
    open()
  })
  const isShop = (w) => !!w && /Shop/i.test(JSON.stringify(w.title))
  let kioskWin = await shopWindow(() => owner.activateBlock(owner.blockAt(new Vec3(-24, 101, 13))).catch(() => {}))
  check('clicking the SHOP shrine blocks opens the shop (Bedrock way)', isShop(kioskWin), kioskWin && JSON.stringify(kioskWin.title).slice(0, 60))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
  await wait(800)
  const hitbox = Object.values(owner.entities).filter(e => e.name === 'interaction')
    .sort((a, b) => a.position.distanceTo(new Vec3(-24.5, 101, 13.5)) - b.position.distanceTo(new Vec3(-24.5, 101, 13.5)))[0]
  kioskWin = hitbox ? await shopWindow(() => owner.activateEntity(hitbox)) : null
  check('clicking the SHOP shrine hitbox / floating icon opens the shop', isShop(kioskWin), hitbox ? hitbox.position.toString() : 'no interaction entity')
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
  // Everyone gets the menu star; right-clicking it opens /menu
  const star = owner.inventory.items().find(i => i.name === 'nether_star' && /right-click/.test(named(i))) // the gradient splits 'FORTFALL Menu' per letter
  let starMenu = null
  if (star) {
    await owner.equip(star, 'hand')
    await owner.look(owner.entity.yaw, 1.4, true) // at the sky: the server only counts an "air" click if no block is in reach
    starMenu = await new Promise(resolve => { const t = setTimeout(() => resolve(null), 4000); owner.once('windowOpen', v => { clearTimeout(t); resolve(v) }); owner.activateItem() })
    owner.deactivateItem()
  }
  check('new players get a menu star that opens /menu', !!starMenu && /FORTFALL Menu/.test(JSON.stringify(starMenu.title)), star ? 'star found' : 'no star')
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
  mark = owner.chatLog.length; owner.chat('/sethome atspawn'); await wait(800)
  check('spawn is an admin claim (no homes there)', saw(owner, /administrator/i, mark), owner.chatLog.slice(mark).join(' | '))
  toSurvival('Owner', '285 101 285'); await wait(1500) // the rest runs out in the test area

  // Economy / homes as default rank
  owner.chat('/bal'); await wait(800)
  check('starting balance $0 (+$250 Journey step for leaving the capital)', saw(owner, /\$250\b/), owner.chatLog.slice(-1)[0])
  mark = owner.chatLog.length
  for (const h of ['a', 'b', 'c']) { owner.chat('/sethome ' + h); await wait(700) }
  check('default home limit 2', saw(owner, /cannot set more than|limit|maximum/i, mark), owner.chatLog.slice(-1)[0])

  // /ranks only shows ranks: they're sold in the store (real money), never for in-game $
  let w = await openWindow(owner, '/ranks')
  check('/ranks opens', !!w, w && w.title)
  const vipLore = w ? JSON.stringify(w.slots[vipSlot(w)] || '') : ''
  check('/ranks shows the store price, not an in-game $ price', /Store price/.test(vipLore) && /3 USD/.test(vipLore), vipLore.slice(0, 120))
  mark = owner.chatLog.length
  if (w) { await owner.clickWindow(vipSlot(w), 0, 0); await wait(1500) }
  check('clicking a rank never takes in-game money', !saw(owner, /You are now|Paid \$/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 120))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)

  // Shop: no money → refused, then with money → breach charge
  // /shop is a hub: pinned FORTFALL rows (slot 11 = custom items), then the Starter Market categories
  const shopPage = async (slot) => {
    const hub = await openWindow(owner, '/shop'); if (!hub) return null
    const next = new Promise(resolve => { const t = setTimeout(() => resolve(null), 4000); owner.once('windowOpen', x => { clearTimeout(t); resolve(x) }) })
    await owner.clickWindow(slot, 0, 0); return next
  }
  w = await shopPage(11)
  check('/shop opens the FORTFALL items page', !!w && /FORTFALL items/.test(JSON.stringify(w.title)), w && JSON.stringify(w.title).slice(0, 80))
  if (w) { mark = owner.chatLog.length; await owner.clickWindow(0, 0, 0); await wait(800) }
  check('/shop refuses without money', saw(owner, /You need/, mark))
  owner.closeWindow(owner.currentWindow || owner.inventory)
  console_('eco give Owner 100000'); await wait(1000)
  w = await shopPage(11)
  if (w) { await owner.clickWindow(0, 0, 0); await wait(800); owner.closeWindow(w) }
  check('/shop sells Breach Charge', owner.inventory.items().some(i => i.name === 'tnt' && /Breach/.test(named(i))))
  w = await shopPage(29) // first Starter Market category: building blocks
  if (w) { mark = owner.chatLog.length; await owner.clickWindow(0, 0, 0); await wait(800); owner.closeWindow(w) }
  check('Starter Market sells a stack of oak logs', saw(owner, /Bought 64x oak log/, mark) && owner.inventory.items().some(i => i.name === 'oak_log'), owner.chatLog.slice(mark).join(' | ').slice(0, 120))
  console_('minecraft:clear Owner minecraft:oak_log'); await wait(500)

  // A store purchase of VIP runs this command; then a 3rd home works
  await wait(1000) // let the shop window finish closing
  console_('lp user Owner parent add vip'); await wait(1500)
  mark = owner.chatLog.length
  owner.chat('/sethome c'); await wait(800)
  check('vip → 3rd home', !saw(owner, /cannot set more than|limit|maximum/i, mark), owner.chatLog.slice(-1)[0])

  // Claims: one /claim command for everything, rank bonus blocks (default 2300 + VIP 1000)
  mark = owner.chatLog.length
  owner.chat('/claim list'); await wait(1000)
  check('/claim list shows rank bonus blocks', saw(owner, /\+ 3300 bonus/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 160))
  mark = owner.chatLog.length
  owner.chat('/claim help'); await wait(800)
  check('/claim help', saw(owner, /\/claim delete/, mark))
  console_('gamerule locator_bar'); await wait(800)
  const runLog = fs.readFileSync(require('path').dirname(FIFO) + '/run.log', 'utf8')
  check('locator bar is off', /locator_bar.*false/i.test(runLog.slice(-3000)), (runLog.match(/.*locator_bar.*/gi) || []).pop())

  // Homes: numbers work as names, bed homes are off
  owner.chat('/delhome c'); await wait(600)
  mark = owner.chatLog.length
  owner.chat('/sethome 2'); await wait(800)
  check('/sethome with a number', saw(owner, /Home set/i, mark), owner.chatLog.slice(mark).join(' | '))
  mark = owner.chatLog.length
  owner.chat('/home 2'); await wait(1500)
  check('/home with a number', !saw(owner, /invalid|does not exist|error/i, mark), owner.chatLog.slice(mark).join(' | '))
  mark = owner.chatLog.length
  owner.chat('/home bed'); await wait(800)
  check('bed homes disabled', saw(owner, /Bed homes are disabled/, mark), owner.chatLog.slice(mark).join(' | '))

  // /recipes lists every custom item; clicking one shows its grid
  w = await openWindow(owner, '/recipes')
  check('/recipes lists 22 items + Back', !!w && w.slots.slice(0, w.inventoryStart).filter(Boolean).length === 23)
  if (w) {
    const view = new Promise(resolve => { const t = setTimeout(() => resolve(null), 5000); owner.once('windowOpen', x => { clearTimeout(t); resolve(x) }) })
    await owner.clickWindow(0, 0, 0)
    const r = await view
    check('/recipes shows a recipe grid', !!r && r.slots[2]?.name === 'iron_block' && r.slots[15]?.name === 'tnt', r && JSON.stringify(r.title).slice(0, 80))
    if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
  }

  // Other plugin GUIs
  w = await openWindow(owner, '/ah'); check('/ah opens', !!w, w && w.title); if (w) owner.closeWindow(w)
  w = await openWindow(owner, '/orders'); check('/orders opens', !!w, w && w.title); if (w) owner.closeWindow(w)

  // Buy orders: /order → NEW ORDER → first material → amount and price typed in chat (players get windows; typing still answers)
  mark = owner.chatLog.length
  w = await openWindow(owner, '/order')
  const newBtn = w ? w.slots.findIndex((it, i) => i < w.inventoryStart && it && /ɴᴇᴡ ᴏʀᴅᴇʀ/.test(named(it))) : -1
  if (newBtn >= 0) {
    const picker = new Promise(resolve => { const t = setTimeout(() => resolve(null), 5000); owner.once('windowOpen', x => { clearTimeout(t); resolve(x) }) })
    await owner.clickWindow(newBtn, 0, 0)
    const p = await picker
    console.log('order picker:', p && p.title, p && p.slots.slice(0, 3).map(it => it && it.name).join(','))
    if (p) { await owner.clickWindow(0, 0, 0); await wait(1200); owner.chat('64'); await wait(1200); owner.chat('10'); await wait(1500) }
  }
  console.log('order chat:', owner.chatLog.slice(mark).join(' | '))
  check('/order creates a buy order', saw(owner, /ᴏʀᴅᴇʀ ᴄʀᴇᴀᴛᴇᴅ/, mark), `new-order slot ${newBtn}`)
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)

  // Sidebar
  const sidebar = owner.scoreboard?.sidebar || Object.values(owner.scoreboards || {}).find(s => s.position === 1)
  check('TAB sidebar shown', !!sidebar, sidebar && JSON.stringify(sidebar.title).slice(0, 80))

  // Claim a 10x10 box 295..304 with the golden shovel (GP ray-traces right-click air)
  console_('tp Owner 300 101 300'); console_('give Owner golden_shovel 1'); console_('give Owner obsidian 4')
  console_('fortfall give Owner reinforced_obsidian 1'); console_('fortfall give Owner claim_alarm 1')
  await wait(2500)
  await owner.equip(owner.inventory.items().find(i => i.name === 'golden_shovel'), 'hand')
  for (const c of [new Vec3(295, 100, 295), new Vec3(304, 100, 304)]) {
    await owner.lookAt(c.offset(0.5, 1, 0.5), true); owner.activateItem(); await wait(400); owner.deactivateItem(); await wait(800)
  }
  check('GP claim created', saw(owner, /claim/i), owner.chatLog.slice(-2).join(' | '))

  // Owner places obsidian (301,101,300), reinforced (301,101,302), alarm (297,101,297)
  const place = async (bot, itemPred, x, y, z) => {
    const item = bot.inventory.items().find(itemPred); if (!item) return 'no item'
    await bot.equip(item, 'hand')
    try { await bot.placeBlock(bot.blockAt(new Vec3(x, y - 1, z)), new Vec3(0, 1, 0)); return 'placed' } catch (e) { return 'err:' + e.message.slice(0, 40) }
  }
  const placed = [await place(owner, i => i.name === 'obsidian' && !/Reinforced/.test(named(i)), 301, 101, 300),
    await place(owner, i => /Reinforced/.test(named(i)), 301, 101, 302),
    await place(owner, i => i.name === 'bell', 297, 101, 297)]
  console.log('owner placements:', placed.join(', '), owner.inventory.items().map(i => i.name).join(','))
  await wait(500)
  check('owner builds in claim', owner.blockAt(new Vec3(301, 101, 300))?.name === 'obsidian' && owner.blockAt(new Vec3(301, 101, 302))?.name === 'obsidian')

  // Raider: can't build/break inside, TNT inside gets primed, Breach Charges break obsidian
  const raider = await join('Raider')
  await wait(1500); raider.chat('/login raidpass1'); await wait(1500)
  toSurvival('Raider', '308 101 300'); console_('give Raider tnt 2'); console_('fortfall give Raider breach_charge 4'); console_('give Raider stone 4')
  await wait(2500)
  const r1 = await place(raider, i => i.name === 'stone', 303, 101, 299)
  check('raider cannot build in claim', raider.blockAt(new Vec3(303, 101, 299))?.name !== 'stone', r1)

  // Claims protect only the range set by the shovel corners (both clicked at Y 100 here, so up to Y 108): above it anyone can build
  console_('fill 301 159 296 303 159 298 stone'); console_('tp Raider 302.5 160 296.5'); await wait(2500)
  const rSky = await place(raider, i => i.name === 'stone', 302, 160, 298)
  await wait(500)
  check('raider can build above a claim\'s ceiling', raider.blockAt(new Vec3(302, 160, 298))?.name === 'stone', rSky)
  console_('fill 301 159 296 303 160 298 air'); toSurvival('Raider', '308 101 300'); await wait(1500)
  mark = owner.chatLog.length; owner.chat('/claim height'); await wait(800)
  check('/claim height shows the range', saw(owner, /protects from Y -?\d+ .*up to Y \d+/, mark), owner.chatLog.slice(mark).join(' | '))
  mark = owner.chatLog.length; owner.chat('/claim height 500'); await wait(800)
  check('/claim height rejects too high', saw(owner, /from 8 to 128/, mark), owner.chatLog.slice(mark).join(' | '))
  mark = owner.chatLog.length; owner.chat('/claim deep 20'); await wait(800)
  check('/claim deep sets the bottom', saw(owner, /Claim range set: protected from Y \d+/, mark), owner.chatLog.slice(mark).join(' | '))

  const floorBefore = count(owner, 295, 295, 304, 304, 100, 'stone')
  await place(raider, i => i.name === 'tnt' && !/Breach/.test(named(i)), 304, 101, 297)
  await wait(500)
  check('TNT in foreign claim auto-primes', Object.values(raider.entities).some(e => e.name === 'tnt'))
  await wait(5000)
  const floorAfterTnt = count(owner, 295, 295, 304, 304, 100, 'stone')
  check('TNT damages claim', floorAfterTnt < floorBefore, `${floorBefore}→${floorAfterTnt}`)
  check('claim alarm warned owner', saw(owner, /RAID/))

  // Creeper inside the claim must not break blocks
  const beforeCreeper = count(raider, 295, 295, 300, 300, 100, 'stone')
  console_('tp Owner 300 101 318'); await wait(1500)
  console_('summon creeper 296 101 299 {Fuse:1s,ignited:1b}'); await wait(3000)
  check('creeper does not damage claim', count(raider, 295, 295, 300, 300, 100, 'stone') === beforeCreeper, `${beforeCreeper}→${count(raider, 295, 295, 300, 300, 100, 'stone')}`)
  console_('tp Owner 300 101 300'); await wait(1000)

  // Breach charges: 1st breaks plain obsidian, reinforced survives until 3rd
  console_('tp Owner 300 101 318') // out of the blast so it keeps its items (and no fresh-spawn PvP protection)
  await wait(1000)
  const obsidianAt = (x, z) => owner.blockAt(new Vec3(x, 101, z))?.name === 'obsidian'
  for (let n = 1; n <= 3; n++) {
    console_('fill 303 100 300 307 100 302 stone'); console_('tp Raider 306 101 301'); await wait(1000)
    console.log('breach', n, await place(raider, i => /Breach/.test(named(i)), 303, 101, 301)); console_('tp Raider 314 101 301')
    await wait(4500)
    if (n === 1) check('breach breaks obsidian', !obsidianAt(301, 300))
    if (n === 1 || n === 2) check(`reinforced survives breach #${n}`, obsidianAt(301, 302))
    if (n === 1) {
      console_('minecraft:clear Owner minecraft:stone_shovel'); console_('minecraft:clear Owner minecraft:stone_axe'); console_('minecraft:clear Owner minecraft:torch') // a full inventory would drop the pickaxe
      console_('fortfall give Owner siege_pickaxe 1 5'); console_('tp Owner 301 101 304'); await wait(2000)
      const lockMark = owner.chatLog.length // action bar text lands in chatLog: this protocol has no positionId for 'actionBar'
      await owner.equip(owner.inventory.items().find(i => /Mason/.test(named(i))), 'hand')
      const ownerDig = owner.digTime; owner.digTime = () => 3500
      const own = owner.blockAt(new Vec3(301, 101, 302))
      if (own?.name === 'obsidian') { await owner.lookAt(own.position.offset(0.5, 0.5, 0.5), true); try { await Promise.race([owner.dig(own, true), wait(8000)]) } catch (e) {} }
      owner.digTime = ownerDig; await wait(800)
      check('owner can\'t pick up a wall block hit in the raid', saw(owner, /Hit by a charge recently: you can pick it up in (10|9) min/, lockMark) && raider.blockAt(new Vec3(301, 101, 302))?.name === 'obsidian', owner.chatLog.slice(lockMark).join(' | ').slice(0, 160))
      console_('minecraft:clear Owner minecraft:diamond_pickaxe'); console_('tp Owner 300 101 318'); await wait(1000)
    }
    if (n === 3) check('reinforced breaks on 3rd breach', !obsidianAt(301, 302))
  }

  // Mason's Pickaxe is a building tool: it can't dig through someone's claim, but its owner gets Haste on obsidian
  console_('fill 296 100 301 304 100 305 stone'); console_('setblock 302 101 304 obsidian')
  console_('fortfall give Owner reinforced_obsidian 1 3'); console_('tp Owner 299 101 300'); await wait(2000)
  check('tier III item is named', owner.inventory.items().some(i => /Reinforced Obsidian III/.test(named(i))))
  await place(owner, i => /Reinforced Obsidian III/.test(named(i)), 299, 101, 302); await wait(500)
  console_('tp Owner 300 101 318'); console_('tp Raider 300 101 304'); console_('fortfall give Raider siege_pickaxe 1 5'); await wait(2500)
  await raider.equip(raider.inventory.items().find(i => /Mason/.test(named(i))), 'hand')
  const raiderDigTime = raider.digTime; raider.digTime = () => 3500
  // A cancelled break leaves air in the digger's own view, so the Owner (16 blocks away) is the source of truth.
  for (const [x, z] of [[302, 304], [299, 302]]) {
    const b = raider.blockAt(new Vec3(x, 101, z))
    if (b?.name === 'obsidian') { await raider.lookAt(b.position.offset(0.5, 0.5, 0.5), true); try { await Promise.race([raider.dig(b, true), wait(8000)]) } catch (e) {} }
    await wait(800)
  }
  check('Mason\'s Pickaxe can\'t dig obsidian in someone\'s claim', owner.blockAt(new Vec3(302, 101, 304))?.name === 'obsidian' && owner.blockAt(new Vec3(299, 101, 302))?.name === 'obsidian')
  const hasteId = raider.registry.effectsByName.haste?.id ?? raider.registry.effectsByName.Haste?.id
  check('Mason\'s Pickaxe gives Haste while digging obsidian', !!raider.entity.effects[hasteId], Object.keys(raider.entity.effects).join(','))
  raider.digTime = raiderDigTime
  console_('minecraft:clear Raider minecraft:diamond_pickaxe'); toSurvival('Raider', '314 101 301'); await wait(1000)

  // Weapons + armor (Owner, inside its claim area)
  console_('tp Owner 290 101 290'); console_('fortfall give Owner bloodfang'); console_('fortfall give Owner windblade')
  for (const piece of ['helmet', 'chestplate', 'leggings', 'boots']) console_('fortfall give Owner guardian_' + piece)
  console_('summon zombie 291 101 290 {NoAI:1b,Health:100f,Attributes:[{id:"minecraft:max_health",base:100}]}')
  console_('damage Owner 8'); await wait(2500)
  const zombie = Object.values(owner.entities).find(e => e.name === 'zombie')
  await owner.equip(owner.inventory.items().find(i => /Bloodfang/.test(named(i))), 'hand')
  const hp0 = owner.health
  for (let k = 0; k < 3 && zombie; k++) { await owner.lookAt(zombie.position.offset(0, 1, 0), true); owner.attack(zombie); await wait(700) }
  check('Bloodfang lifesteal heals', owner.health > hp0, `${hp0}→${owner.health}`)
  for (const slot of ['head', 'torso', 'legs', 'feet']) {
    const piece = owner.inventory.items().find(i => /Guardian/.test(named(i)) && i.name.includes({ head: 'helmet', torso: 'chestplate', legs: 'leggings', feet: 'boots' }[slot]))
    if (piece) await owner.equip(piece, slot)
  }
  await wait(3000)
  const resId = owner.registry.effectsByName.resistance?.id ?? owner.registry.effectsByName.Resistance?.id
  check('Guardian set gives Resistance', !!owner.entity.effects[resId], Object.keys(owner.entity.effects).join(','))
  await owner.equip(owner.inventory.items().find(i => /Windblade/.test(named(i))), 'hand')
  // The 26.1 bot (via ViaBackwards) ignores self-velocity, so check the server's velocity packet instead.
  let dash = null
  owner._client.on('entity_velocity', p => { if (p.entityId === owner.entity.id && Math.hypot(p.velocity.x, p.velocity.z) > 1) dash = p.velocity })
  await owner.look(0, 0, true); owner.activateItem(); await wait(800); owner.deactivateItem()
  check('Windblade dashes', !!dash, JSON.stringify(dash))

  // Combat tag: after PvP, /home and /rtp are blocked
  console_('tp Owner 290 101 286'); console_('tp Raider 291 101 286'); await wait(6000) // Essentials teleport invulnerability
  console_('damage Raider 1 minecraft:player_attack by Owner'); await wait(800)
  mark = raider.chatLog.length
  raider.chat('/home'); await wait(800)
  check('combat tag blocks /home', saw(raider, /in combat|can't use that command|while in combat/i, mark), raider.chatLog.slice(-6).join(' | ') + ' || owner: ' + owner.chatLog.slice(-4).join(' | '))
  await wait(15000)

  // X-ray alerts: Raider mines 6 separate diamond veins, Owner (given the alert permission) is told
  console_('lp user Owner permission set fortfall.xray.alerts true'); console_('give Raider diamond_pickaxe 1')
  for (let k = 0; k < 6; k++) console_(`setblock ${282 + k * 6} 101 282 diamond_ore`)
  await wait(2000)
  await raider.equip(raider.inventory.items().find(i => i.name === 'diamond_pickaxe'), 'hand')
  mark = owner.chatLog.length
  for (let k = 0; k < 6; k++) {
    console_(`tp Raider ${282 + k * 6} 101 284`); await wait(1200)
    const ore = raider.blockAt(new Vec3(282 + k * 6, 101, 282))
    if (ore?.name === 'diamond_ore') { try { await raider.dig(ore, true) } catch (e) { console.log('dig', e.message) } }
  }
  await wait(1000)
  check('x-ray alert after 6 diamond veins', saw(owner, /X-RAY/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 160))

  // /rtp
  const p0 = raider.entity.position.clone()
  raider.chat('/rtp'); await wait(15000)
  check('/rtp teleports', raider.entity.position.distanceTo(p0) > 100, raider.chatLog.slice(-2).join(' | '))
  check('/rtp messages have no [EzRTP] tag', !raider.chatLog.slice(-3).some(m => m.includes('[EzRTP]')), raider.chatLog.slice(-2).join(' | '))
  mark = raider.chatLog.length; raider.chat('/rtp'); await wait(2500)
  check('/rtp cooldown for default', saw(raider, /cooldown|wait|again in|seconds/i, mark), raider.chatLog.slice(mark).join(' | '))


  // Anti-xray: a chest inside a closed stone room is hidden from outside (no line of sight), shown from inside.
  console_('forceload add 976 976 1023 1023'); await wait(1500)
  console_('fill 1000 200 1000 1004 204 1004 stone hollow'); console_('setblock 1002 201 1002 chest')
  console_('fill 1009 199 1001 1011 199 1003 stone'); await wait(1500)
  console_('tp Owner 1010 200 1002'); await wait(4000)
  for (let t = 0; t < 15 && owner.blockAt(new Vec3(1002, 201, 1002)) == null; t++) await wait(1000) // far chunk loading
  const chestOutside = owner.blockAt(new Vec3(1002, 201, 1002))?.name
  check('anti-xray hides a walled-in chest', chestOutside !== undefined && chestOutside !== 'chest', `seen as ${chestOutside}`)
  console_('tp Owner 1001 201 1001'); await wait(1500)
  await owner.lookAt(new Vec3(1002.5, 201.5, 1002.5), true); await wait(2500)
  check('anti-xray shows it once visible', owner.blockAt(new Vec3(1002, 201, 1002))?.name === 'chest', owner.blockAt(new Vec3(1002, 201, 1002))?.name)
  console_('tp Owner 300 101 318'); await wait(1500)

  // Titan rank: no /rtp cooldown, /near works
  // EzRTP stores the cooldown when /rtp is used, so let the default one run out, then /rtp twice in a row.
  console_('lp user Raider parent add titan'); await wait(30000)
  raider.chat('/rtp'); await wait(15000)
  const p1 = raider.entity.position.clone(); mark = raider.chatLog.length
  raider.chat('/rtp'); await wait(15000)
  check('titan /rtp has no cooldown', raider.entity.position.distanceTo(p1) > 100, raider.chatLog.slice(mark).join(' | '))
  // VIP (given like a store purchase): 20s instead of the default 30s
  owner.chat('/rtp'); await wait(12000); mark = owner.chatLog.length
  owner.chat('/rtp'); await wait(1500)
  const left = +(owner.chatLog.slice(mark).join(' ').match(/again in (\d+)s/) || [])[1]
  check('vip /rtp cooldown is 20s', left > 0 && left <= 10, owner.chatLog.slice(mark).join(' | '))
  w = await openWindow(owner, '/ranks')
  check('/ranks lists 7 ranks', !!w && w.slots.slice(0, 9).filter(Boolean).length === 7)
  if (w) owner.closeWindow(w)

  // Spawners in /shop (SmartSpawner gives the real item)
  console_('eco give Owner 10000'); await wait(800)
  w = await shopPage(13) // ★ Spawners
  const spawnerSlot = w ? w.slots.findIndex((it, i) => i < w.inventoryStart && it?.name === 'spawner') : -1
  if (spawnerSlot >= 0) { await owner.clickWindow(spawnerSlot, 0, 0); await wait(1500) }
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
  check('/shop sells a spawner', owner.inventory.items().some(i => i.name === 'spawner'), `slot ${spawnerSlot}`)

  // Spawners are raid loot: Raider can silk-touch one out of Owner's claim, and Owner is warned
  console_('tp Owner 297 101 302'); console_('tp Raider 299 101 302'); console_('minecraft:clear Raider minecraft:diamond_pickaxe'); console_('minecraft:give Raider diamond_pickaxe[enchantments={silk_touch:1}]'); await wait(6000)
  console.log('spawner place:', await place(owner, i => i.name === 'spawner', 298, 101, 302), owner.blockAt(new Vec3(298, 101, 302))?.name)
  await wait(1000)
  await raider.equip(raider.inventory.items().find(i => i.name === 'diamond_pickaxe'), 'hand')
  mark = owner.chatLog.length
  const sp = raider.blockAt(new Vec3(298, 101, 302))
  // mineflayer can't read 26.x enchantments to time the dig, so use a safe fixed time (a spawner takes ~1s).
  const digTime = raider.digTime; raider.digTime = () => 2000
  if (sp?.name === 'spawner') { try { await raider.dig(sp, true) } catch (e) { console.log('dig', e.message) } }
  raider.digTime = digTime
  await wait(2000)
  check('spawner in a claim can be raided', owner.blockAt(new Vec3(298, 101, 302))?.name !== 'spawner' && raider.inventory.items().some(i => i.name === 'spawner'),
    `block ${owner.blockAt(new Vec3(298, 101, 302))?.name}; raider: ${raider.chatLog.slice(-2).join(' | ')}`)
  check('owner warned about spawner raid', saw(owner, /mined a spawner/, mark), owner.chatLog.slice(mark).join(' | '))

  // The thief owns it now: placed in Raider's own claim, Raider can open it and Owner can't
  console_('fill 280 100 308 290 100 318 stone'); console_('tp Raider 285 101 313'); console_('give Raider golden_shovel 1'); await wait(6000)
  await raider.equip(raider.inventory.items().find(i => i.name === 'golden_shovel'), 'hand')
  const claimMark = raider.chatLog.length
  for (let attempt = 0; attempt < 3 && !saw(raider, /Claim created/, claimMark); attempt++) { // a dropped click leaves only one corner set
    for (const c of [new Vec3(280, 100, 308), new Vec3(290, 100, 318)]) {
      await raider.lookAt(c.offset(0.5, 1, 0.5), true); raider.activateItem(); await wait(400); raider.deactivateItem(); await wait(800)
    }
  }
  console.log('raider claim:', raider.chatLog.filter(l => /Claim/.test(l)).slice(-1)[0])
  console.log('stolen spawner place:', await place(raider, i => i.name === 'spawner', 285, 101, 311))
  const openSpawner = async (bot) => {
    const block = bot.blockAt(new Vec3(285, 101, 311)); if (block?.name !== 'spawner') return null
    const opened = new Promise(resolve => { const t = setTimeout(() => resolve(null), 4000); bot.once('windowOpen', w => { clearTimeout(t); resolve(w) }) })
    await bot.lookAt(block.position.offset(0.5, 0.5, 0.5), true); await bot.activateBlock(block).catch(() => {})
    const w = await opened; if (w) bot.closeWindow(w); return w
  }
  await wait(1000)
  check('thief can open the stolen spawner in their claim', !!(await openSpawner(raider)))
  console_('tp Owner 285 101 314'); await wait(6000)
  check('victim cannot open it anymore', !(await openSpawner(owner)), owner.chatLog.slice(-1)[0])

  // Fortress Heart (crack time shortened to 5s for the test)
  const coreCfg = require('path').dirname(FIFO) + '/plugins/FortfallCore/config.yml'
  fs.writeFileSync(coreCfg, fs.readFileSync(coreCfg, 'utf8').replace(/crack-seconds: \d+/, 'crack-seconds: 5').replace(/crack-seconds-per-level: \d+/, 'crack-seconds-per-level: 0'))
  console_('fortfall reload'); console_('fortfall give Owner fortress_heart'); console_('tp Owner 297 101 303'); console_('tp Raider 300 101 318'); await wait(6000)
  mark = owner.chatLog.length
  console.log('heart place:', await place(owner, i => i.name === 'lodestone', 299, 101, 303))
  await wait(1000)
  check('Fortress Heart placed in own claim', saw(owner, /Fortress Heart placed/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 120))
  // One Heart per claim: its owner can't place a second, and nobody else can place one in it
  console_('fortfall give Owner fortress_heart'); console_('fortfall give Raider fortress_heart'); console_('fill 296 100 299 299 100 301 stone'); await wait(1500)
  mark = owner.chatLog.length
  await place(owner, i => i.name === 'lodestone', 297, 101, 300); await wait(800)
  check('owner can\'t place a second Heart', saw(owner, /already has a Fortress Heart/, mark) && owner.blockAt(new Vec3(297, 101, 300))?.name !== 'lodestone', owner.chatLog.slice(mark).join(' | ').slice(0, 120))
  console_('fill 297 100 293 299 100 295 stone'); console_('tp Raider 298 101 293'); await wait(2000) // outside the claim: walking in would use up the intruder alert
  const rMark = raider.chatLog.length
  await place(raider, i => i.name === 'lodestone', 298, 101, 295); await wait(800)
  check('nobody else can place a Heart in a claim', owner.blockAt(new Vec3(298, 101, 295))?.name !== 'lodestone' && !saw(raider, /Fortress Heart placed/, rMark), raider.chatLog.slice(rMark).join(' | ').slice(0, 120))
  console_('minecraft:clear Owner minecraft:lodestone'); console_('minecraft:clear Raider minecraft:lodestone'); console_('tp Raider 300 101 318'); await wait(1000)
  mark = owner.chatLog.length; owner.chat('/claim list'); await wait(1000)
  check('Heart adds claim blocks', saw(owner, /\+ 4300 bonus/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 120))
  console_('give Owner diamond 10'); await wait(1000)
  await owner.equip(owner.inventory.items().find(i => i.name === 'diamond'), 'hand')
  owner.chat('/sell hand'); await wait(1500)
  const heartBlock = owner.blockAt(new Vec3(299, 101, 303))
  const heartMenu = await (async () => {
    const opened = new Promise(resolve => { const t = setTimeout(() => resolve(null), 4000); owner.once('windowOpen', x => { clearTimeout(t); resolve(x) }) })
    await owner.lookAt(heartBlock.position.offset(0.5, 0.5, 0.5), true); await owner.activateBlock(heartBlock).catch(() => {})
    return opened
  })()
  check('10% of a sale goes into the Treasury', !!heartMenu && JSON.stringify(heartMenu.slots[1] || '').includes('$80'), heartMenu && JSON.stringify(heartMenu.slots[1] || '').slice(0, 120))
  check('Heart menu shows the level path I-V', !!heartMenu && [20, 21, 22, 23, 24].every(i => /pottery_sherd/.test(heartMenu.slots[i]?.name || '')), heartMenu && [20, 21, 22, 23, 24].map(i => heartMenu.slots[i]?.name).join(','))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
  await wait(2500)
  const regenId = owner.registry.effectsByName.regeneration?.id ?? owner.registry.effectsByName.Regeneration?.id
  check('Hearth aura gives Regeneration in your claim', !!owner.entity.effects[regenId], Object.keys(owner.entity.effects).join(','))
  // Raider walks in (alert), cracks the Heart, steals 25% of $80
  mark = owner.chatLog.length
  console_('tp Raider 300 101 304'); await wait(6000)
  check("Warden's eye: owner told an intruder entered", saw(owner, /Raider entered/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 160))
  const raiderHeart = raider.blockAt(new Vec3(299, 101, 303))
  if (raiderHeart) { await raider.lookAt(raiderHeart.position.offset(0.5, 0.5, 0.5), true); await raider.activateBlock(raiderHeart).catch(() => {}) }
  await wait(9000)
  check('owner alerted that the Heart is under attack', saw(owner, /HEART UNDER ATTACK/, mark))
  check('Raider cracks the Heart and steals 25%', saw(owner, /Raider cracked Owner's Fortress Heart.*Stole \$20/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 220))
  mark = raider.chatLog.length
  if (raiderHeart) { await raider.activateBlock(raiderHeart).catch(() => {}) } await wait(1000)
  check('cracked Heart is shielded', saw(raider, /Shielded/, mark), raider.chatLog.slice(mark).join(' | '))

  // Friends: request + accept, then no damage between them
  mark = raider.chatLog.length
  owner.chat('/friend add Raider'); await wait(1000)
  raider.chat('/friend accept Owner'); await wait(1000)
  check('/friend add + accept', saw(raider, /now friends/i, mark), raider.chatLog.slice(mark).join(' | '))
  console_('tp Owner 290 101 286'); console_('tp Raider 291 101 286'); await wait(6000)
  const hp = raider.health
  console_('damage Raider 2 minecraft:player_attack by Owner'); await wait(1000)
  check('friends cannot hurt each other', raider.health >= hp, `${hp}→${raider.health}`)

  // /menu reaches everything: Homes lists home2 and teleports on click, Friends shows Raider
  const clickInto = async (bot, slot) => {
    const next = new Promise(resolve => { const t = setTimeout(() => resolve(null), 4000); bot.once('windowOpen', x => { clearTimeout(t); resolve(x) }) })
    await bot.clickWindow(slot, 0, 0); return next
  }
  w = await openWindow(owner, '/menu')
  check('/menu opens', !!w && w.slots.slice(0, w.inventoryStart).filter(Boolean).length >= 12, w && JSON.stringify(w.title).slice(0, 60))
  const homesWin = w && await clickInto(owner, 20)
  const homeSlot = homesWin ? homesWin.slots.findIndex((it, i) => i < homesWin.inventoryStart && it?.name === 'red_bed' && /home2/.test(named(it))) : -1
  check('/menu → Homes lists home2', homeSlot >= 0, homesWin && JSON.stringify(homesWin.title).slice(0, 60))
  mark = owner.chatLog.length
  if (homeSlot >= 0) { await owner.clickWindow(homeSlot, 0, 0); await wait(1500) }
  check('/menu → Homes click teleports', saw(owner, /Teleport/i, mark), owner.chatLog.slice(mark).join(' | '))
  w = await openWindow(owner, '/menu')
  const friendsWin = w && await clickInto(owner, 29)
  check('/menu → Friends shows Raider', !!friendsWin && friendsWin.slots.some((it, i) => i < friendsWin.inventoryStart && it?.name === 'player_head' && /Raider/.test(named(it))))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)

  // Starfall: a Star lands guarded; it can't be claimed until every guardian is dead, then Owner holds it for 45s
  // while reinforcements keep arriving (killed here every second so the test isn't decided by mob AI)
  mark = owner.chatLog.length
  console_('fortfall starfall 5'); await wait(15000)
  const landed = owner.chatLog.slice(mark).join(' ').match(/Star has landed at (-?\d+) (-?\d+) (-?\d+)/)
  check('Starfall announces and lands', !!landed, owner.chatLog.slice(mark).join(' | ').slice(0, 200))
  if (landed) {
    const [sx, sy, sz] = landed.slice(1).map(Number)
    console_(`effect give Owner resistance 120 4 true`); console_(`tp Owner ${sx + 1}.5 ${sy} ${sz}.5`); await wait(4000)
    for (let t = 0; t < 20 && owner.blockAt(new Vec3(sx, sy, sz))?.name !== 'beacon'; t++) await wait(1000) // far chunk loading
    const beacon = owner.blockAt(new Vec3(sx, sy, sz))
    mark = owner.chatLog.length
    if (beacon?.name === 'beacon') { await owner.lookAt(beacon.position.offset(0.5, 0.5, 0.5), true); await owner.activateBlock(beacon).catch(() => {}) }
    await wait(1000)
    check('the Star can\'t be claimed while guarded', saw(owner, /still guarded/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 160))
    console_('minecraft:kill @e[tag=fortfall_star_guard]'); await wait(1500); console_('minecraft:kill @e[tag=fortfall_star_guard]'); await wait(1000)
    mark = owner.chatLog.length
    if (beacon?.name === 'beacon') await owner.activateBlock(beacon).catch(() => {})
    let reinforced = false
    const onSpawn = e => { if (/wither_skeleton|blaze|vindicator/.test(e.name ?? '')) reinforced = true }
    owner.on('entitySpawn', onSpawn)
    for (let s = 0; s < 49; s++) { await wait(1000); console_('minecraft:kill @e[tag=fortfall_star_guard]') }
    owner.off('entitySpawn', onSpawn)
    check('reinforcements arrive while claiming the Star', reinforced)
    check('holding the Star for 45s wins Star Shards', saw(owner, /claimed the Star/, mark) && owner.inventory.items().some(i => i.name === 'nether_star' && /Star Shard/.test(named(i))),
      `beacon=${beacon?.name}; ` + owner.chatLog.slice(mark).join(' | ').slice(0, 200))
    check('the Star structure is removed', owner.blockAt(new Vec3(sx, sy, sz))?.name !== 'beacon')
  }

  // Admin event menu: "Starfall near me" starts a Star close by
  console_('lp user Owner permission set fortfall.admin true'); await wait(1500)
  w = await openWindow(owner, '/fortfall events')
  check('/fortfall events opens the admin menu', !!w, w && JSON.stringify(w.title).slice(0, 60))
  mark = owner.chatLog.length
  if (w) { await owner.clickWindow(10, 0, 0); await wait(1500) }
  check('admin menu starts a Starfall near you', saw(owner, /Star falling at/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 160))
  console_('fortfall starfall stop'); await wait(1000)

  // Showcase base: a sealed tier V fortress built under the admin, who ends up inside it
  console_('spreadplayers 700 700 0 1 false Owner'); await wait(4000)
  const surfaceY = owner.entity.position.y
  mark = owner.chatLog.length; owner.chat('/fortfall showcase'); await wait(4000)
  check('showcase base builds under the admin', saw(owner, /Showcase base built/, mark) && owner.entity.position.y < surfaceY - 15,
    `${surfaceY}→${owner.entity.position.y} ` + owner.chatLog.slice(mark).join(' | ').slice(0, 160))
  await wait(3000) // the freshly built chunk reaches the bot a moment after the teleport
  // The builder puts you at centre + (3, floor, 3): walls 7 out, Claim Alarms at (+-5, +-5)
  const at = owner.entity.position.floored(), centre = at.offset(-3, 0, -3)
  const shellAt = owner.blockAt(centre.offset(-7, 0, 0))?.name, bellAt = owner.blockAt(centre.offset(5, 0, 5))?.name
  check('showcase is walled with obsidian and has Claim Alarms', shellAt === 'obsidian' && bellAt === 'bell', `wall=${shellAt} bell=${bellAt}`)
  console_('lp user Owner permission unset fortfall.admin'); await wait(1000)

  // Stellar Pickaxe mines 3x3
  console_('fortfall give Owner stellar_pickaxe'); console_('fill 283 101 299 283 103 301 stone'); console_('tp Owner 286 101 300'); await wait(6000)
  await owner.equip(owner.inventory.items().find(i => /Stellar/.test(named(i))), 'hand')
  const wallCenter = owner.blockAt(new Vec3(283, 102, 300))
  const ownerDigTime = owner.digTime; owner.digTime = () => 1500
  if (wallCenter?.name === 'stone') { await owner.lookAt(wallCenter.position.offset(0.5, 0.5, 0.5), true); try { await owner.dig(wallCenter, true) } catch (e) { console.log('dig', e.message) } }
  owner.digTime = ownerDigTime
  await wait(1500)
  check('Stellar Pickaxe mines 3x3', count(owner, 283, 299, 283, 301, 101, 'stone') + count(owner, 283, 299, 283, 301, 102, 'stone') + count(owner, 283, 299, 283, 301, 103, 'stone') === 0, `${wallCenter?.name} at ${owner.entity.position} ${owner.game.dimension}`)

  // Titles: earned by actions, announced to everyone, worn as a suffix
  const allChat = owner.chatLog.join(' | ')
  check('title for claiming a Star (Stargazer)', /Owner earned the title Stargazer/.test(allChat))
  check('title for placing a Heart (Landlord)', /Owner earned the title Landlord/.test(allChat))
  check('title for cracking a Heart (Heartbreaker)', /Raider earned the title Heartbreaker/.test(allChat))
  w = await openWindow(owner, '/titles')
  const landlordSlot = w ? w.slots.findIndex((it, i) => i < w.inventoryStart && it?.name === 'name_tag' && /Landlord/.test(named(it))) : -1
  if (landlordSlot >= 0) { await owner.clickWindow(landlordSlot, 0, 0); await wait(1500) }
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
  mark = raider.chatLog.length; owner.chat('wearing my title'); await wait(1000)
  // The bot only gets the message body of player chat, so read the formatted line from the server log.
  const chatLine = (fs.readFileSync(require('path').dirname(FIFO) + '/run.log', 'utf8').match(/.*wearing my title.*/g) || []).pop() || ''
  check('worn title shows next to the name in chat', /Owner.*\[Landlord\].*wearing my title/.test(chatLine.replace(/\x1b\[[0-9;]*m/g, '')), chatLine.replace(/\x1b\[[0-9;]*m/g, '').slice(-60))
  w = await openWindow(owner, '/guide')
  check('/guide explains 13 topics', !!w && w.slots.slice(0, w.inventoryStart).filter(Boolean).length === 14, w && w.slots.slice(0, w.inventoryStart).filter(Boolean).length)
  const heartTopic = w ? w.slots.findIndex((it, i) => i < w.inventoryStart && it?.name === 'lodestone') : -1
  const heartGuide = heartTopic >= 0 ? await clickInto(owner, heartTopic) : null
  check('/guide → Fortress Heart opens the Heart guide with 5 levels', !!heartGuide && heartGuide.slots[13]?.name === 'lodestone'
    && [29, 30, 31, 32, 33].every((i, k) => heartGuide.slots[i]?.name === 'lodestone' && heartGuide.slots[i].count === k + 1),
    heartGuide && [29, 30, 31, 32, 33].map(i => heartGuide.slots[i]?.count).join(','))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)

  // The portal in the keep starts /rtp into the survival world instead of going to the Nether
  console_('spawn Owner'); await wait(2000)
  const portal = owner.findBlock({ matching: owner.registry.blocksByName.nether_portal.id, maxDistance: 64 })
  check('capital keep has the RTP portal', !!portal, portal && portal.position.toString())
  if (portal) {
    mark = owner.chatLog.length; const p0 = owner.entity.position.clone()
    console_(`execute at Owner run minecraft:tp Owner ${portal.position.x + 0.5} ${portal.position.y} ${portal.position.z + 0.5}`) // Essentials tp would "rescue" the bot out of the portal
    await wait(12000)
    check('walking into the portal = /rtp (not the Nether)', owner.entity.position.distanceTo(p0) > 100 && saw(owner, / in world\b/, mark),
      `${owner.game.dimension} ${owner.chatLog.slice(mark).join(' | ').slice(0, 120)}`)
  }

  // /daily: money once a day, then it tells you when the next one is ready
  mark = owner.chatLog.length; owner.chat('/daily'); await wait(1000)
  check('/daily pays a reward', saw(owner, /Daily reward/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 120))
  mark = owner.chatLog.length; owner.chat('/daily'); await wait(800)
  check('/daily twice: says when the next is ready', saw(owner, /next daily reward is ready in/i, mark), owner.chatLog.slice(mark).join(' | '))

  // /kits: Owner is VIP (store purchase), so the weekly VIP kit is ready
  w = await openWindow(owner, '/kits')
  const kitSlots = w ? w.slots.slice(0, w.inventoryStart).filter(Boolean) : []
  check('/kits lists the starter + 5 rank kits', kitSlots.length >= 7, kitSlots.length)
  if (w) { await owner.clickWindow(1, 0, 0); await wait(1500) }
  check('claiming the VIP kit from /kits gives its items', owner.inventory.items().some(i => i.name === 'iron_chestplate'))

  // Bounties: not on friends; placed on Raider, collected when Owner kills Raider
  mark = owner.chatLog.length; owner.chat('/bounty Raider 1000'); await wait(800)
  check('no bounties on friends', saw(owner, /your friend/i, mark), owner.chatLog.slice(mark).join(' | '))
  owner.chat('/friend remove Raider'); await wait(800)
  console_('eco give Owner 5000'); await wait(500)
  mark = owner.chatLog.length; owner.chat('/bounty Raider 1000'); await wait(1000)
  check('bounty placed and announced', saw(owner, /put .*1,000.* on .*Raider/i, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 140))
  console_('tp Raider 290 101 290'); console_('tp Owner 292 101 290'); await wait(5500) // teleport invulnerability is 4s
  mark = owner.chatLog.length
  console_('damage Raider 1000 minecraft:player_attack by Owner'); await wait(2000)
  check('killer collects the bounty', saw(owner, /collected the .*bounty on .*Raider/i, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 160))

  // The Crown: Owner has the only Fortress Heart, so Owner wears it; PAPI shows it
  check('the Crown goes to the strongest Heart (announced)', saw(owner, /Owner now wears the Crown/), '')
  console_('papi parse Owner crown=%fortfall_crown% power=%fortfall_power%'); await wait(1500)
  const papiLine = fs.readFileSync(require('path').dirname(FIFO) + '/logs/latest.log', 'utf8').split('\n').filter(l => l.includes('crown=')).pop() || ''
  check('%fortfall_crown% and %fortfall_power% placeholders', /crown=Owner power=[\d,]+/.test(papiLine), papiLine.slice(-60))

  // Player warps: Owner publishes one in its claim; Raider can't set one in Owner's claim, but can visit Owner's
  console_('fill 296 100 296 304 100 304 stone'); console_('fill 296 101 296 304 103 304 air') // earlier TNT tests leave holes here
  console_('tp Owner 300 101 300'); console_('tp Raider 301 101 300'); await wait(2000)
  mark = owner.chatLog.length; owner.chat('/pwarp set ownershop'); await wait(1000)
  check('/pwarp set in your own claim', saw(owner, /Warp ownershop set here/, mark), owner.chatLog.slice(mark).join(' | '))
  mark = raider.chatLog.length; raider.chat('/pwarp set stolen'); await wait(1000)
  check("/pwarp set refused in someone else's claim", saw(raider, /only set a warp where you can build/, mark), raider.chatLog.slice(mark).join(' | '))
  console_('tp Raider 285 101 285'); await wait(2500)
  raider.chat('/pwarp ownershop'); await wait(6000) // Essentials teleport warmup
  check('/pwarp teleports visitors to the warp', raider.entity.position.distanceTo(new Vec3(300.5, 101, 300.5)) < 3, raider.entity.position.toString())
  w = await openWindow(owner, '/pwarp')
  check('/pwarp menu lists the warp', !!w && w.slots.slice(0, w.inventoryStart).some(i => /ownershop/.test(named(i))))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)

  // /stats: your own, and anyone else's
  w = await openWindow(owner, '/stats')
  check('/stats opens your profile', !!w && /Stats: Owner/.test(JSON.stringify(w.title)), w && JSON.stringify(w.title).slice(0, 80))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
  w = await openWindow(owner, '/stats Raider')
  check("/stats <player> opens theirs", !!w && /Stats: Raider/.test(JSON.stringify(w.title)))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)

  // Sell GUI: coal goes in and is sold at its /worth price; a custom item comes back unsold
  console_('clear Owner coal'); console_('give Owner coal 10'); console_('fortfall give Owner breach_charge 1'); await wait(1500)
  w = await openWindow(owner, '/sellgui')
  if (w) {
    for (const it of owner.inventory.items().filter(i => i.name === 'coal' || /Breach/.test(named(i)))) {
      await owner.clickWindow(it.slot - 9 + w.inventoryStart, 0, 1); await wait(300)
    }
    await wait(500)
    const button = JSON.stringify(w.slots[49]?.customName || w.slots[49]?.nbt || '')
    check('/sellgui shows the price before selling', /SELL for \$20\b/.test(button), button.slice(0, 120))
    mark = owner.chatLog.length; await owner.clickWindow(49, 0, 0); await wait(1500)
    if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
    await wait(500)
  }
  check('/sellgui SELL button sells everything with a price', !!w && saw(owner, /Sold 10 items for/, mark), owner.chatLog.slice(mark).join(' | '))
  check('/sellgui returns custom items', owner.inventory.items().some(i => /Breach/.test(named(i))))

  // Economy & progression: the Starter Journey paid for steps done so far, /market lists today's prices, kill effects can be bought
  const allLog = owner.chatLog.join(' | ')
  check('Starter Journey pays for first steps (menu, claim...)', /Journey:.*Open the menu/.test(allLog) && /Journey:.*Claim your land/.test(allLog),
    owner.chatLog.filter(l => /Journey/.test(l)).join(' | ').slice(0, 200))
  w = await openWindow(owner, '/journey')
  check('/journey shows the steps', !!w && /Starter Journey \(\d+\/11\)/.test(JSON.stringify(w.title)), w && JSON.stringify(w.title).slice(0, 80))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
  w = await openWindow(owner, '/market')
  let marketText = w ? JSON.stringify(w.slots.slice(0, w.inventoryStart)) : ''
  for (let page = 0; w && !/"coal"/.test(marketText) && /Next page/.test(JSON.stringify(w.slots[50] || '')) && page < 10; page++) {
    await owner.clickWindow(50, 0, 0); await wait(800); w = owner.currentWindow
    marketText += w ? JSON.stringify(w.slots.slice(0, w.inventoryStart)) : ''
  }
  check('/market lists server prices (diamond, coal, crafted gear)', !!w && /diamond_sword/.test(marketText) && /"coal"/.test(marketText) && /each/.test(marketText), marketText.slice(0, 80))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
  // Kill effects: VIP buys one in /shop (shown in /killeffects), turns it into a tradeable item, and redeems it again
  console_('eco give Owner 6000'); await wait(800)
  w = await shopPage(15) // ★ Kill effects
  const fxSlot = w ? w.slots.findIndex((it, i) => i < w.inventoryStart && /Blood Burst/.test(named(it))) : -1
  mark = owner.chatLog.length
  if (fxSlot >= 0) { await owner.clickWindow(fxSlot, 0, 0); await wait(1200) }
  check('VIP buys a kill effect in /shop, it is equipped', saw(owner, /Blood Burst.*is yours and equipped/, mark), `slot ${fxSlot}: ` + owner.chatLog.slice(mark).join(' | ').slice(0, 120))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
  w = await openWindow(owner, '/killeffects')
  check('/killeffects shows the bought effect', !!w && /Equipped/.test(JSON.stringify(w.slots[11] || '')), w && JSON.stringify(w.slots[11] || '').slice(0, 80))
  if (w) { await owner.clickWindow(11, 1, 1); await wait(1200) } // shift + right-click
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
  const fxItem = owner.inventory.items().find(i => i.name === 'firework_star' && /Kill effect/.test(named(i)))
  check('a kill effect can be turned into a tradeable item', !!fxItem, owner.inventory.items().map(i => i.name).join(','))
  if (fxItem) {
    await owner.equip(fxItem, 'hand'); mark = owner.chatLog.length; owner.activateItem(); await wait(1200); owner.deactivateItem()
    check('right-clicking the item unlocks the effect again', saw(owner, /is yours and equipped/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 120))
  }

  // Cases: keys come as items; open one from /cases (closing the roll early still pays); the rank case only via the store hook
  console_('cases give Owner treasure 1'); console_('cases give Owner bronze_rank 1'); await wait(1500)
  check('store hook gives case keys as items', owner.inventory.items().some(i => /Treasure Key/.test(named(i))) && owner.inventory.items().some(i => /Rank Key/.test(named(i))),
    owner.inventory.items().map(i => named(i)).filter(n => /Key/.test(n)).join(','))
  w = await openWindow(owner, '/cases')
  const rollWin = w ? await new Promise(resolve => { const t = setTimeout(() => resolve(null), 4000); owner.once('windowOpen', r => { clearTimeout(t); resolve(r) }); owner.clickWindow(11, 1, 0) }) : null
  check('right-click a case opens the spinning roll', !!rollWin && /Opening Treasure Case/.test(JSON.stringify(rollWin.title)), rollWin && JSON.stringify(rollWin.title).slice(0, 60))
  await wait(1500); mark = owner.chatLog.length; if (owner.currentWindow) owner.closeWindow(owner.currentWindow); await wait(1500)
  check('closing the roll early still pays the prize', saw(owner, /Treasure Case.*you won/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 140))
  const rankKey = owner.inventory.items().find(i => /Rank Key/.test(named(i)))
  if (rankKey) { await owner.equip(rankKey, 'hand'); mark = owner.chatLog.length; owner.activateItem(); await wait(1000); owner.deactivateItem(); await wait(800)
    if (owner.currentWindow) owner.closeWindow(owner.currentWindow); await wait(1500) }
  check('rank case gives a rank (or keys if already owned)', saw(owner, /Rank Case.*you won/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 140))

  // The capital is protected: a Titan (not Admin) can't place blocks at spawn
  console_('spawn Raider'); console_('give Raider stone 4'); await wait(2500)
  const spawnPlace = await place(raider, i => i.name === 'stone', 3, 101, 33)
  await wait(800)
  check('non-admins cannot build at spawn', raider.blockAt(new Vec3(3, 101, 33))?.name !== 'stone', `${spawnPlace} -> ${raider.blockAt(new Vec3(3, 101, 33))?.name}`)
  toSurvival('Raider', '290 101 290'); await wait(1500)

  // Case vaults stand in the keep's hall: clicking one without a key shows what's inside
  console_('spawn Owner'); await wait(2000)
  console_('execute at Owner run minecraft:tp Owner -9.5 101 0.5 90 30'); await wait(1500)
  const vaultWin = await new Promise(resolve => { const t = setTimeout(() => resolve(null), 4000); owner.once('windowOpen', v => { clearTimeout(t); resolve(v) })
    const vb = owner.blockAt(new Vec3(-11, 102, 0)); if (vb) owner.activateBlock(vb).catch(() => {}) })
  // Owner still holds Treasure keys (a duplicate rank paid 2), so the vault opens one; without keys it shows the prizes
  check('a case vault at spawn opens its case (or shows its prizes)', !!vaultWin && /Treasure Case/.test(JSON.stringify(vaultWin.title)), vaultWin && JSON.stringify(vaultWin.title).slice(0, 160))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)
  await wait(1000)
  // Townsfolk: villagers wander the capital; clicking one gets a line of talk, never a trade window
  console_('spawn Owner'); await wait(2500)
  const folk = Object.values(owner.entities).filter(e => e.name === 'villager').sort((a, b) => a.position.distanceTo(owner.entity.position) - b.position.distanceTo(owner.entity.position))[0]
  if (folk) { console_(`execute at Owner run minecraft:tp Owner ${folk.position.x} ${folk.position.y} ${folk.position.z + 1.5}`); await wait(1500) }
  mark = owner.chatLog.length
  const tradeWin = folk ? await new Promise(resolve => { const t = setTimeout(() => resolve(null), 2500); owner.once('windowOpen', v => { clearTimeout(t); resolve(v) }); owner.activateEntity(folk).catch(() => {}) }) : null
  await wait(800)
  check('capital villagers talk instead of trading', !!folk && !tradeWin && owner.chatLog.slice(mark).some(l => /^\w+: /.test(l)), folk ? owner.chatLog.slice(mark).join(' | ').slice(0, 120) : 'no villager in view')
  toSurvival('Owner', '285 101 285'); await wait(1500)

  // /store: FORTFALL's own store window with the real items (ranks, glowing keys) and their prices
  w = await openWindow(owner, '/store')
  const storeText = w ? JSON.stringify(w.slots.slice(0, w.inventoryStart)) : ''
  check('/store shows ranks and case keys with prices', !!w && /FORTFALL Store/.test(JSON.stringify(w.title)) && /trial_key/.test(storeText) && /Price/.test(storeText) && /USD/.test(storeText),
    w && JSON.stringify(w.title).slice(0, 60))
  if (w) { mark = owner.chatLog.length; await owner.clickWindow(32, 0, 0); await wait(1000) }
  check('clicking a package sends the store link and the checkout name', saw(owner, /craftingstore\.net/, mark) && saw(owner, /exact name: Owner/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 160))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)

  // Store purchases: the storethanks hook thanks the buyer in public, gives the Supporter title and fills the goal
  mark = owner.chatLog.length; console_('storethanks Owner 30 Gold Rank Key'); await wait(1500)
  check('store purchases are thanked in public', saw(owner, /Owner supported the server with Gold Rank Key/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 140))
  check('store purchases fill the community goal', saw(owner, /Community goal: .*%/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 160))
  mark = owner.chatLog.length; console_('storethanks Owner 80 Emperor'); await wait(1500)
  check('a full community goal gives everyone online a Cosmetic Key', saw(owner, /COMMUNITY GOAL REACHED/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 160))

  // Crafting is manual work: a plain crafted diamond sword sells, an enchanted one (villager loot) doesn't
  const sellHeld = async (item) => {
    console_('clear Owner'); console_(`minecraft:give Owner ${item}`); await wait(1200) // a full inventory would drop the sword
    const sword = owner.inventory.items().find(i => i.name === 'diamond_sword')
    if (sword) await owner.equip(sword, 'hand')
    const m = owner.chatLog.length; owner.chat('/sell hand'); await wait(1200)
    return owner.chatLog.slice(m).join(' | ')
  }
  let sold = await sellHeld('diamond_sword')
  check('/sell hand buys crafted gear (diamond sword $176)', /Sold 1 item for \$176/.test(sold), sold)
  sold = await sellHeld('diamond_sword[enchantments={sharpness:1}]')
  check('/sell hand refuses enchanted gear', /Can't sell/.test(sold) && !/Sold/.test(sold), sold)
  console_('clear Owner diamond_sword')

  // Spawn boards appear once the citadel's chunks are loaded (refreshed every 5 min, first after 15s)
  console_('spawn Owner'); await wait(3000)
  const boards = Object.values(owner.entities).filter(e => e.name === 'text_display').length
  check('spawn boards (Crown, richest, PvP, season, Starfall) are up', boards >= 17, boards)
  toSurvival('Owner', '285 101 285'); await wait(1000)

  // Seasons: an admin ends the season early; the winners are announced (Owner claimed a Star → Star Lord)
  mark = owner.chatLog.length; console_('fortfall season end'); await wait(2000)
  check('season end announces the winners', saw(owner, /Season \d+ is over/, mark) && saw(owner, /Star Lord.*Owner/, mark),
    owner.chatLog.slice(mark).join(' | ').slice(0, 220))

  // [item] in chat shows the held item
  console_('clear Owner'); console_('give Owner diamond 3'); await wait(1500) // a full inventory after 100+ checks made the hand unpredictable
  await owner.equip(owner.inventory.items().find(i => i.name === 'diamond'), 'hand')
  owner.chat('look at my [item]'); await wait(1500)
  const itemLine = fs.readFileSync(require('path').dirname(FIFO) + '/logs/latest.log', 'utf8').split('\n').filter(l => l.includes('look at my')).pop() || ''
  check('[item] in chat becomes the held item', /look at my \[.*diamond x3\]/i.test(itemLine), itemLine.slice(-80)) // the console prints the translation key; clients see "Diamond"

  // Kill streaks: Owner's streak is reset (killed), then Owner kills Raider 3 times in a row
  console_('kill Owner'); await wait(3000)
  mark = owner.chatLog.length
  for (let k = 0; k < 3; k++) {
    toSurvival('Owner', '292 101 290'); toSurvival('Raider', '290 101 290'); await wait(5500) // respawns land in the capital; teleport invulnerability is 4s
    console_('damage Raider 1000 minecraft:player_attack by Owner'); await wait(2500)
  }
  check('kill streaks are announced', saw(owner, /Owner is on a 3-kill streak/, mark), owner.chatLog.slice(mark).filter(l => /streak|slain|killed/.test(l)).join(' | ').slice(0, 200))

  // Clans: found one, invite, clan chat, tag in public chat; then the Raider leaves (later tests need enemies)
  console_('eco give Owner 10000'); await wait(800)
  mark = owner.chatLog.length; owner.chat('/clan create FF Fort Fall'); await wait(1500)
  check('/clan create founds a clan', saw(owner, /founded the clan.*\[FF\] Fort Fall/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 160))
  owner.chat('/clan invite Raider'); await wait(1000)
  mark = raider.chatLog.length; raider.chat('/clan accept FF'); await wait(1500)
  check('invited player joins the clan', saw(raider, /Raider joined the clan/, mark), raider.chatLog.slice(mark).join(' | ').slice(0, 160))
  mark = raider.chatLog.length; owner.chat('/cc hold the wall'); await wait(1000)
  check('clan chat reaches clanmates', saw(raider, /\[FF\].*Owner.*hold the wall/, mark), raider.chatLog.slice(mark).join(' | ').slice(0, 160))
  owner.chat('hello everyone'); await wait(1500)
  // mineflayer only reports the text of signed player chat, so check the line the server logged
  const tagLine = fs.readFileSync(require('path').dirname(FIFO) + '/run.log', 'utf8').split('\n').reverse().find(l => /hello everyone/.test(l)) || ''
  check('clan tag shows in public chat', /\[[^\]]*FF[^\]]*\].*Owner.*hello everyone/.test(tagLine.replace(/\x1b\[[0-9;]*m/g, '')), tagLine.replace(/\x1b\[[0-9;]*m/g, '').slice(0, 120))
  mark = owner.chatLog.length; raider.chat('/clan leave'); await wait(1500)
  check('leaving the clan is announced', saw(owner, /Raider left/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 160))

  // Security plugins are up: Grim anti-cheat and CoreProtect rollback
  const serverLog = fs.readFileSync(require('path').dirname(FIFO) + '/run.log', 'utf8')
  check('Grim anti-cheat is running', /Enabling GrimAC/.test(serverLog) && !/Error occurred while enabling GrimAC/.test(serverLog))
  check('CoreProtect is logging', /Enabling CoreProtect/.test(serverLog) && !/Error occurred while enabling CoreProtect/.test(serverLog))
  mark = owner.chatLog.length; owner.chat('/co lookup user:Raider time:1h action:block'); await wait(3000)
  check('CoreProtect lookup shows the raid', saw(owner, /CoreProtect|Raider/i, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 160))

  // Vote rewards (Votifier test votes): pays per vote, ignores the same site twice a day, 2 sites start a streak
  mark = owner.chatLog.length; console_('testvote username=Owner serviceName=Minecraft-MP.com'); await wait(1500)
  check('a vote pays $250', saw(owner, /Thanks for voting on Minecraft-MP.*\+\$250/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 140))
  mark = owner.chatLog.length; console_('testvote username=Owner serviceName=Minecraft-MP.com'); await wait(1200)
  check('the same site twice in a day pays nothing', !saw(owner, /Thanks for voting/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 140))
  mark = owner.chatLog.length; console_('testvote username=Owner serviceName=PlanetMinecraft.com'); await wait(1500)
  check('voting on 2 sites starts a vote streak', saw(owner, /Vote streak: 1 day/, mark), owner.chatLog.slice(mark).join(' | ').slice(0, 140))
  w = await openWindow(owner, '/vote')
  check('/vote shows the sites, streak and vote party', !!w && /Vote for FORTFALL/.test(JSON.stringify(w.title)) && w.slots.filter((it, i) => i < w.inventoryStart && it).length >= 8,
    w && JSON.stringify(w.title).slice(0, 60))
  if (owner.currentWindow) owner.closeWindow(owner.currentWindow)

  // Raid report: TNT goes off in Owner's claim while Owner is offline; Owner hears about it on the next login
  owner.quit(); await wait(2000)
  console_('fill 296 100 296 304 100 304 stone'); console_('summon tnt 300 101 300 {fuse:10}'); await wait(3000)
  const owner2 = await join('Owner'); await wait(1500); owner2.chat('/login ownerpass1'); await wait(9000)
  check('raid report on login after an offline raid', saw(owner2, /While you were away/) && saw(owner2, /explosions? hit your claims/),
    owner2.chatLog.filter(l => /away|explosion/.test(l)).join(' | '))
  owner2.quit()

  // Backups
  const backupDir = require('path').dirname(FIFO) + '/backups/auto'
  console_('fortfall backup'); await wait(15000)
  const zips = fs.existsSync(backupDir) ? fs.readdirSync(backupDir).filter(f => f.endsWith('.zip')) : []
  check('/fortfall backup writes a zip', zips.length > 0, zips.join(','))

  console.log(`\n${results.filter(Boolean).length}/${results.length} passed`)
  owner.quit(); raider.quit(); await wait(500); process.exit(0)
})().catch(e => { console.log('CRASH', e); process.exit(1) })
