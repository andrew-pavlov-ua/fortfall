#!/usr/bin/env bash
# Sends one command to a server started by fortfall.service (run-service.sh) and shows the log lines it caused.
cd "$(dirname "$0")"
[[ -p console.in ]] || { echo "No console.in: start the server with run-service.sh / fortfall.service first." >&2; exit 1; }
[[ $# -gt 0 ]] || { echo "Usage: $0 <server command>" >&2; exit 1; }
before=$(wc -l < logs/latest.log)
echo "$*" > console.in
sleep 1
tail -n +"$((before + 1))" logs/latest.log
