#!/usr/bin/env bash
# One-time setup of a fresh Ubuntu 24.04+ / Debian 12+ VPS for FORTFALL (x86 or ARM). Run as root, once:
#   scp host-setup.sh root@<ip>: && ssh root@<ip> bash host-setup.sh
# Then follow HOSTING.md from "Move the server". Safe to run again.
set -euo pipefail
[[ $EUID -eq 0 ]] || { echo "Run as root: sudo bash host-setup.sh" >&2; exit 1; }
U="${1:-fortfall}" # the account the server runs as (never root)

apt-get update
apt-get install -y curl git python3 gzip iproute2 ufw fail2ban gnupg ca-certificates

# Java 25+ (Paper 26.2 and the plugin build need it), from Adoptium if the system has none.
if ! java -version 2>&1 | grep -qE 'version "(2[5-9]|[3-9][0-9])'; then
  install -d /etc/apt/keyrings
  curl -fsSL https://packages.adoptium.net/artifactory/api/gpg/key/public | gpg --dearmor --yes -o /etc/apt/keyrings/adoptium.gpg
  echo "deb [signed-by=/etc/apt/keyrings/adoptium.gpg] https://packages.adoptium.net/artifactory/deb $(. /etc/os-release && echo "$VERSION_CODENAME") main" \
    > /etc/apt/sources.list.d/adoptium.list
  apt-get update && apt-get install -y temurin-25-jdk
fi

id "$U" >/dev/null 2>&1 || adduser --disabled-password --gecos "" "$U"
loginctl enable-linger "$U" # its systemd user service (fortfall.service) starts at boot without a login
KEYS=/root/.ssh/authorized_keys # Azure/AWS/GCP log in as a sudo user (azureuser, ubuntu): take that user's keys
[[ -n "${SUDO_USER:-}" && -f "/home/$SUDO_USER/.ssh/authorized_keys" ]] && KEYS="/home/$SUDO_USER/.ssh/authorized_keys"
if [[ -f "$KEYS" ]]; then # let your SSH key log in as the server account too
  install -d -m 700 -o "$U" -g "$U" "/home/$U/.ssh"
  install -m 600 -o "$U" -g "$U" "$KEYS" "/home/$U/.ssh/authorized_keys"
fi

# Small VPSes often have no swap: a short memory spike would kill Java instead of slowing it down.
if ! swapon --show | grep -q .; then
  fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
  grep -q '^/swapfile ' /etc/fstab || echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

ufw allow OpenSSH
ufw allow 25565/tcp comment 'Minecraft Java'
ufw allow 19132/udp comment 'Minecraft Bedrock (Geyser)'
ufw allow 8192/tcp comment 'Votifier (vote sites)'
ufw --force enable
systemctl enable --now fail2ban # bans IPs that keep guessing SSH passwords

echo
echo "Done. Next, as $U (ssh $U@<ip>): copy the server over and deploy - see HOSTING.md."
