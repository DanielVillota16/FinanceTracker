#!/usr/bin/env bash
set -euo pipefail
if [[ $# -ne 0 ]]; then echo "Usage: $0" >&2; exit 2; fi
exec python3 "$(dirname "$0")/index.py" --coverage
