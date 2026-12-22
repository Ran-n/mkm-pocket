#!/usr/bin/env bash
# ------------------------------------------------------------------------------
#+ Authors: 	Ran# <ran.hash@proton.me>
#+ Created: 	2026/12/22 12:36:44.778056
#+ Revised: 	2026/12/22 12:47:26.813081
# ------------------------------------------------------------------------------

# The checks every push runs. GitHub's check workflow (.github/workflows/check.yml) runs this script,
# and the dev PC runs it before pushing (`bash packaging/ci/ci.sh`): ktlint, detekt, source sizes,
# Android lint, every JVM test and the release build. The instrumented tests need an emulator and stay
# out of it (docs/development.md, "Checks and tests").
#
# CI runners start clean each time and set CI=true, so there Gradle runs without a daemon. On the dev PC
# the daemon stays warm; stop it afterwards with ./gradlew --stop.
#
# Extra arguments are more Gradle tasks run in the same build (the release workflow adds :tools:sign:installDist):
#
#   packaging/ci/ci.sh [gradle-task...]
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../.."

gradle_flags=()
if [[ -n "${CI:-}" ]]; then
    gradle_flags+=(--no-daemon)
fi
./gradlew "${gradle_flags[@]}" build "$@"
