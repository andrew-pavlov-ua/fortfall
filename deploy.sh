#!/usr/bin/env bash
# Builds FORTFALL and installs it into a Paper server dir.
#   ./deploy.sh           update plugins + configs, keep world and plugin data
#   ./deploy.sh --fresh   also back up and reset worlds + plugin data, then run first-boot setup
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SERVER="${PAPER_DIR:-$HOME/papermc}"
# SERVER_PORT / BEDROCK_PORT override the overlay's ports (e2e uses them to run beside the real server).
PORT="${SERVER_PORT:-$(grep -oP '^server-port=\K\d+' "$ROOT/server/server.properties" 2>/dev/null || echo 25565)}"
CACHE="$ROOT/.cache/jars"
FRESH=false
[[ "${1:-}" == "--fresh" ]] && FRESH=true

log() { printf '\e[1;33m==>\e[0m %s\n' "$*"; }

[[ -f "$(ls "$SERVER"/paper-*.jar 2>/dev/null | head -1)" ]] || { echo "No paper-*.jar in $SERVER" >&2; exit 1; }
if ss -ltn | grep -q ":$PORT\b"; then
  echo "Something is listening on port $PORT. Stop the server first." >&2; exit 1
fi

log "Fetching plugins"
mkdir -p "$CACHE"
grep -v '^#' "$ROOT/plugins.lock" | while IFS='|' read -r file url; do
  [[ -f "$CACHE/$file" ]] || curl -fsSL -o "$CACHE/$file" "$url"
done
(cd "$CACHE" && sha256sum --quiet -c "$ROOT/plugins.sha256")

log "Building fortfall-core"
rm -rf "$ROOT/fortfall-core/build/libs"
(cd "$ROOT/fortfall-core" && ./gradlew build -q --console=plain 2>&1 | grep -v '^WARNING' || true)
CORE="$(ls "$ROOT"/fortfall-core/build/libs/fortfall-core-*.jar | head -1)"
[[ -f "$CORE" ]] || { echo "fortfall-core build failed" >&2; exit 1; }

BACKUP="$SERVER/backups/$(date +%Y%m%d-%H%M%S)"
mkdir -p "$BACKUP/plugins"
log "Backing up to $BACKUP"
# Old jars always move out, so plugins removed from plugins.lock (e.g. welcomeKit) disappear.
find "$SERVER/plugins" -maxdepth 1 -name '*.jar' -exec mv -t "$BACKUP/plugins" {} + 2>/dev/null || true
if $FRESH; then
  for w in world world_nether world_the_end; do
    [[ -e "$SERVER/$w" ]] && mv "$SERVER/$w" "$BACKUP/"
  done
  find "$SERVER/plugins" -mindepth 1 -maxdepth 1 -type d -exec mv -t "$BACKUP/plugins" {} + 2>/dev/null || true
else
  cp -r "$SERVER"/plugins/. "$BACKUP/plugins/" 2>/dev/null || true
fi

log "Installing"
mkdir -p "$SERVER/plugins"
cp "$CACHE"/*.jar "$CORE" "$SERVER/plugins/"
cp -r "$ROOT"/server/. "$SERVER/"
rm -f "$SERVER/first-boot-commands.txt"
sed -i -E "s/^(server-port|query.port)=.*/\1=$PORT/" "$SERVER/server.properties"
[[ -n "${BEDROCK_PORT:-}" ]] && sed -i -E "0,/^  port: [0-9]+/s//  port: $BEDROCK_PORT/" "$SERVER/plugins/Geyser-Spigot/config.yml"
mkdir -p "$SERVER/plugins/LuckPerms"
gzip -c "$ROOT/luckperms/roles.json" > "$SERVER/plugins/LuckPerms/roles.json.gz" # lp import only reads gzip
echo eula=true > "$SERVER/eula.txt"
# Behind a plain TCP tunnel (ngrok) every player shares one IP: AuthMe's per-IP limit and IP sessions must loosen.
# `touch ~/papermc/.ngrok` to keep this on every deploy. A real host (HOSTING.md) must NOT have this file:
# it is off by default, and the strict public-IP settings in the overlay apply.
if [[ -f "$SERVER/.ngrok" ]]; then
  log "ngrok mode: AuthMe sessions, per-IP limits and IP tempban off, no alt-account list"
  python3 - "$SERVER/plugins/AuthMe/config.yml" <<'PY'
import sys,re;p=sys.argv[1];s=open(p).read()
i=s.index('    sessions:');j=s.index('enabled: true',i);s=s[:j]+'enabled: false'+s[j+13:]
s=re.sub(r'maxRegPerIp: \d+','maxRegPerIp: 10',s,count=1)
s=re.sub(r'(maxLoginPerIp|maxJoinPerIp): \d+',r'\1: 0',s)
s=s.replace('enableTempban: true','enableTempban: false') # one wrong password would ban everyone
s=s.replace('displayOtherAccounts: true','displayOtherAccounts: false') # everyone shares one IP: the alt list is noise
open(p,'w').write(s)
PY
  # The tunnel delivers movement packets in bursts, which Grim reads as Timer cheats and pulls players back.
  if [[ -f "$SERVER/plugins/GrimAC/config.yml" ]]; then
    log "ngrok mode: Grim timer tolerance 120 -> 400 ms"
    sed -i -E '/^TimerA:/,/^[A-Za-z]/ s/^(    drift:) 120$/\1 400/' "$SERVER/plugins/GrimAC/config.yml"
  fi
fi

cat > "$SERVER/start.sh" <<'EOF'
#!/usr/bin/env bash
# Aikar's flags minus the ones Java 27 removed.
# MEM = server memory. Leave ~1.5 GB for the system: 4 GB host -> MEM=2500M, 8 GB -> 6G, 16 GB -> 12G.
# Set it per run (MEM=4G ./start.sh) or in fortfall.service (Environment=MEM=...).
cd "$(dirname "$0")"
MEM="${MEM:-6G}"
exec java -Xms$MEM -Xmx$MEM -XX:+UseG1GC -XX:MaxGCPauseMillis=200 \
  -XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC -XX:+AlwaysPreTouch -XX:G1NewSizePercent=30 \
  -XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M -XX:G1ReservePercent=20 -XX:G1HeapWastePercent=5 \
  -XX:G1MixedGCCountTarget=4 -XX:G1MixedGCLiveThresholdPercent=90 \
  -XX:SurvivorRatio=32 -XX:+PerfDisableSharedMem \
  -XX:MaxTenuringThreshold=1 -Dusing.aikars.flags=https://mcflags.emc.gs -Daikars.new.flags=true \
  -jar "$(ls paper-*.jar | sort -V | tail -1)" --nogui
EOF
chmod +x "$SERVER/start.sh"

if $FRESH; then
  log "First boot: generating world and applying setup commands"
  FIFO="$(mktemp -u)"; mkfifo "$FIFO"
  BOOTLOG="$SERVER/logs/first-boot.log"; mkdir -p "$SERVER/logs"
  (cd "$SERVER" && MEM="${BOOT_MEM:-4G}" ./start.sh < "$FIFO" > "$BOOTLOG" 2>&1) &
  exec 3>"$FIFO"
  for _ in $(seq 1 180); do grep -q 'Done (' "$BOOTLOG" && break; sleep 2; done
  grep -q 'Done (' "$BOOTLOG" || { echo "Server did not start, see $BOOTLOG" >&2; exec 3>&-; rm -f "$FIFO"; exit 1; }
  grep -v -E '^\s*(#|$)' "$ROOT/server/first-boot-commands.txt" | while read -r cmd; do
    echo "$cmd" >&3; sleep 3
  done
  sleep 5; echo stop >&3; exec 3>&-; wait; rm -f "$FIFO"
  grep -E 'ERROR|Exception' "$BOOTLOG" | head -20 || true
fi

log "Done. Start the server with: $SERVER/start.sh"
