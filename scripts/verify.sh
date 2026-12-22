#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ $# -gt 1 ]]; then echo 'Usage: scripts/verify.sh [--quick|--emulator]' >&2; exit 2; fi
case ${1:-} in
    ''|--quick|--emulator) ;;
    *) echo 'Usage: scripts/verify.sh [--quick|--emulator]' >&2; exit 2 ;;
esac
scripts/check-environment.sh "$@"
for script in scripts/*.sh; do bash -n "$script"; done
scripts/validate-docs.sh
python3 scripts/test_index.py
python3 .agent-evals/run.py --dry-run
python3 scripts/check_repo.py resources secrets
if [[ ${1:-} == --quick ]]; then exit 0; fi
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
git diff --exit-code -- app/schemas
if [[ -n $(git ls-files --others --exclude-standard -- app/schemas) ]]; then
    echo "New Room schema export. Review and stage it with the migration." >&2
    exit 1
fi
if [[ ${1:-} == --emulator ]]; then scripts/test-emulator.sh; fi
