# Moving FORTFALL to a real host

Behind ngrok everyone shares one IP, so `deploy.sh` loosens AuthMe when `~/papermc/.ngrok` exists. On a real host that file must **not** exist, and you get the strict settings: IP sessions, 2 accounts registered per IP, 3 online per IP, and an IP tempban for 1 hour after 8 wrong passwords.

ngrok mode also raises Grim's timer tolerance (`TimerA: drift` 120 → 400 in `plugins/GrimAC/config.yml`), because the tunnel delivers packets in bursts. That file moves with the server: **set it back to `drift: 120` on the new host**.

## 1. Pick a host
- **VPS (recommended):** you get root and run everything below. You need 4 vCPU, 8 GB RAM and 80 GB+ NVMe for about 30-50 players. 4 GB works for about 10-15 players with `MEM=2500M`. Use Ubuntu 24.04. Choose a location close to your players. Anti-DDoS protection is worth paying for.
- **Panel host (Pterodactyl, etc.):** there's no root, so skip steps 2 and 4. Build the server folder locally instead (see "Panel hosts" below).
- **Oracle Free Tier (ARM):** also open the ports in the cloud "Security List" in Oracle's web console, not only with ufw.

## 2. Prepare the VPS (once, as root)
```
scp host-setup.sh root@<ip>:
ssh root@<ip> bash host-setup.sh
```
This installs Java 25 and git, and creates the `fortfall` account. It adds 2 GB of swap if the VPS has none. It opens the firewall ports and turns on fail2ban against SSH guessing.

| Port | For | Must be open |
|---|---|---|
| 25565/tcp | Java players | yes |
| 19132/udp | Bedrock players (Geyser) | yes |
| 8192/tcp | Votifier: vote sites send votes here | only when you list on vote sites |
| 25575 (RCON) | | keep closed. RCON is off in `server.properties`; use `console.sh` |

## 3. Move the server (on your PC)
Stop the server (`stop`) and stop ngrok, then pack everything except backups, logs and caches:
```
cd ~ && tar --exclude=papermc/backups --exclude=papermc/logs --exclude=papermc/cache \
  --exclude=papermc/libraries --exclude=papermc/versions --exclude=papermc/.ngrok \
  --exclude=papermc/graphify-out --exclude=papermc/console.in -czf fortfall-move.tar.gz papermc
scp fortfall-move.tar.gz fortfall@<ip>:
```
This copies the worlds, all plugin data (balances, ranks, claims, Hearts, AuthMe passwords, CraftingStore link, Votifier keys), the paper jar, ops and bans. Player UUIDs come from their names in offline mode, so everyone keeps their stuff.

## 4. Install and start (on the VPS, as `fortfall`)
```
tar xzf fortfall-move.tar.gz && rm fortfall-move.tar.gz
git clone git@github.com:andrew-pavlov-ua/fortfall.git && cd fortfall  # private repo: first add ~/.ssh/id_ed25519.pub (ssh-keygen) as a GitHub deploy key
./deploy.sh                                   # builds the plugin, puts in jars + configs
mkdir -p ~/.config/systemd/user && cp ~/papermc/fortfall.service ~/.config/systemd/user/
nano ~/.config/systemd/user/fortfall.service  # set Environment=MEM= to your RAM minus 1.5 GB (8 GB VPS: 6G)
systemctl --user daemon-reload && systemctl --user enable --now fortfall
journalctl --user -u fortfall -f              # watch it start (Ctrl+C to leave)
```
- Console commands: `~/papermc/console.sh <command>`.
- Updates later: `git pull`, then `systemctl --user stop fortfall`, `./deploy.sh`, `systemctl --user start fortfall`.

## 5. Address (DNS)
At your domain registrar, add an **A record**: `play.yourdomain.com` → the VPS IP. Players then join with `play.yourdomain.com`.
- **Only if the port isn't 25565** (common on panel hosts): also add an **SRV record**: service `_minecraft`, protocol `_tcp`, name `play`, target `play.yourdomain.com`, port = the given port.
- **Bedrock** players type the address and port 19132 themselves, because Bedrock ignores SRV records.

## 6. After the move
- **Website:** set `SERVER_ADDRESS` in `website/index.html` (line ~454) and put the vote links into `SITES` (line ~719). Then run `./deploy-site.sh`.
- **Vote sites:** list the server with the new address. Put in the Votifier IP, port 8192 and the key from `plugins/Votifier/rsa/public.key`. That key moved with the data, so sites already set up only need the new IP.
- **CraftingStore:** works through its token, so nothing changes. Check one test purchase arrives.
- **Backups:** the server zips itself every 6 h into `~/papermc/backups/auto` (on the same disk). Also copy them off the VPS, for example once a week to your PC: `scp -r fortfall@<ip>:papermc/backups/auto ~/fortfall-backups/`. Paid hosts usually also sell a snapshot add-on.
- **Check:** join, log in with your old password, run `/menu`, and check your Heart and balance are there.

## Panel hosts
On your PC, put the paper jar in an empty folder and build into it:
```
mkdir ~/fortfall-upload && cp ~/papermc/paper-*.jar ~/fortfall-upload/
PAPER_DIR=~/fortfall-upload ./deploy.sh
```
1. Copy your world and plugin data folders from `~/papermc` over it.
2. Upload the folder with the panel's SFTP.
3. In the panel: set the jar to `paper-26.2-*.jar`, set RAM, and use Java 25 or newer.
4. Ask the host for one extra port for Votifier. Bedrock uses UDP on the same number as the Java port: set `clone-remote-port: true` in `plugins/Geyser-Spigot/config.yml`.

Every later update means uploading the new jars and the `server/` configs again.
