#!/usr/bin/env bash
# Run by fortfall.service: start.sh with a FIFO as its console, so it can run without a terminal.
# Send commands with ./console.sh <command> (e.g. ./console.sh say hi).
cd "$(dirname "$0")"
rm -f console.in && mkfifo console.in
exec 3<>console.in # opened read+write: the server never sees end-of-input
exec ./start.sh <&3
