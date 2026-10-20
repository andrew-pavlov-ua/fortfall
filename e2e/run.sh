#!/usr/bin/env bash
# End-to-end test: fresh deploy into a throwaway server, two mineflayer bots play through the features.
# Needs node + npm. Uses ports 25566/tcp and 19133/udp (E2E_PORT / E2E_BEDROCK_PORT), so it runs beside the real server. Usage: e2e/run.sh
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
W="${E2E_DIR:-$ROOT/.e2e}"; E="$W/server"
mkdir -p "$W/deps" "$W/via" "$E"
export SERVER_PORT="${E2E_PORT:-25566}" BEDROCK_PORT="${E2E_BEDROCK_PORT:-19133}" BOOT_MEM=2G

SERVER_PID=""
stop_server() {
  if [[ -n "$SERVER_PID" ]] && kill -0 "$SERVER_PID" 2>/dev/null; then
    echo stop > "$E/console.fifo"
    for _ in $(seq 1 30); do kill -0 "$SERVER_PID" 2>/dev/null || break; sleep 1; done
    kill "$SERVER_PID" 2>/dev/null || true
  fi
  [[ -n "${HOLD_PID:-}" ]] && kill "$HOLD_PID" 2>/dev/null || true # only our own FIFO holder, never the live server's
}
trap stop_server EXIT

[[ -d "$W/deps/node_modules/mineflayer" ]] || (cd "$W/deps" && npm init -y >/dev/null && npm i mineflayer@4.39.0 --no-audit --no-fund >/dev/null)
# Test-only: the newest mineflayer speaks 26.1, ViaBackwards lets it join 26.2.
[[ -f "$W/via/viaversion.jar" ]] || curl -fsSL -o "$W/via/viaversion.jar" https://cdn.modrinth.com/data/P1OZGk5p/versions/PXa2LVmX/ViaVersion-5.12.2-SNAPSHOT.jar
[[ -f "$W/via/viabackwards.jar" ]] || curl -fsSL -o "$W/via/viabackwards.jar" https://cdn.modrinth.com/data/NpvuJQoq/versions/2H8cu0BR/ViaBackwards-5.12.2-SNAPSHOT.jar
ls "$E"/paper-*.jar >/dev/null 2>&1 || cp "$(ls "${PAPER_DIR:-$HOME/papermc}"/paper-*.jar | sort -V | tail -1)" "$E/"

PAPER_DIR="$E" "$ROOT/deploy.sh" --fresh > "$W/deploy.log" 2>&1 || { tail "$W/deploy.log"; exit 1; }
rm -rf "$E/backups" # deploy --fresh backs up the previous test world every run; /tmp is often RAM
cp "$W"/via/*.jar "$E/plugins/"
# Bots can't answer AuthMe's pre-join dialog, dodge GP's relog cooldown or shed GP's fresh-spawn PvP protection.
python3 - "$E/plugins/AuthMe/config.yml" <<'PY'
import sys,re;p=sys.argv[1];s=open(p).read()
i=s.index('preJoin:');j=s.index('enable: true',i);s=s[:j]+'enable: false'+s[j+12:]
s=re.sub(r'(loginTimeout|registerTimeout): 30\b',r'\1: 180',s);s=re.sub(r'(maxRegPerIp|maxLoginPerIp|maxJoinPerIp): \d+',r'\1: 0',s);s=s.replace('enableTempban: true','enableTempban: false')
open(p,'w').write(s)
PY
# Votifier's port must not clash with a live server on the same machine.
[[ -f "$E/plugins/Votifier/config.yml" ]] && sed -i 's/^port: 8192/port: 8193/' "$E/plugins/Votifier/config.yml"
sed -i -e 's/LoginCooldownSeconds: [0-9]*/LoginCooldownSeconds: 0/' -e 's/ProtectFreshSpawns: true/ProtectFreshSpawns: false/' "$E/plugins/GriefPreventionData/config.yml"

rm -f "$E/console.fifo"; mkfifo "$E/console.fifo"; sleep infinity > "$E/console.fifo" & HOLD_PID=$!
(cd "$E" && MEM=2G exec ./start.sh < console.fifo > run.log 2>&1) &
SERVER_PID=$! # start.sh execs java, so this is the server
for _ in $(seq 1 90); do grep -q 'Done (' "$E/run.log" && break; sleep 2; done
sleep 5
node "$ROOT/e2e/bedrock_ping.js"
DEPS="$W/deps" FIFO="$E/console.fifo" timeout 900 node "$ROOT/e2e/test.js" 2>&1 | grep -v -E '^\s*at '
