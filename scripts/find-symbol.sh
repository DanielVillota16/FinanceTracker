#!/usr/bin/env bash
set -euo pipefail
if [[ $# -ne 1 || -z $1 ]]; then echo "Usage: $0 QUERY" >&2; exit 2; fi
exec python3 "$(dirname "$0")/index.py" --symbol="$1"
