#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
python3 scripts/index.py
python3 scripts/check_repo.py docs
exec python3 scripts/walk_routes.py
