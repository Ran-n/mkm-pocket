#!/usr/bin/env bash
# ------------------------------------------------------------------------------
#+ Authors: 	Ran# <ran.hash@proton.me>
#+ Created: 	2026/12/22 12:36:44.778056
#+ Revised: 	2026/12/23 23:20:31.786515
# ------------------------------------------------------------------------------

# The checks before every push to main, run on the dev PC (`bash packaging/ci/ci.sh`). GitHub's check
# workflow (.github/workflows/check.yml, pull requests) and the release build run this script too: ktlint, detekt, source sizes,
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
