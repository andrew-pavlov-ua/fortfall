#!/usr/bin/env bash
# Publishes website/ to Netlify. First run: logs you in and asks which site to use.
# ./deploy-site.sh          -> production (your live URL)
# ./deploy-site.sh preview  -> a draft URL to check before going live
set -euo pipefail
cd "$(dirname "$0")"
command -v npx >/dev/null || { echo "Node.js is required (npx not found)."; exit 1; }
NETLIFY="npx --yes netlify-cli"

$NETLIFY status >/dev/null 2>&1 || $NETLIFY login
[ -f .netlify/state.json ] || $NETLIFY link || $NETLIFY sites:create

if [ "${1:-}" = "preview" ]; then
  $NETLIFY deploy --dir=website
else
  $NETLIFY deploy --dir=website --prod
fi
