#!/usr/bin/env bash
# Looks up our libraries in the public list of known vulnerabilities (osv.dev): the Java libraries we ship, in the versions
# Maven picks, and all npm packages. Everything found is listed. The scan fails for
# - a malicious package, and
# - a library we ship with a severe vulnerability (7.0 or more of 10, or not rated yet) that a newer version fixes.
# Exceptions are in osv-scanner.toml. Run this first, in backend/:
#   ./mvnw org.cyclonedx:cyclonedx-maven-plugin:makeBom -DoutputFormat=json
set -euo pipefail
cd "$(dirname "$0")/.."

osv() {
  docker run --rm --volume "$PWD:/repo:ro" --workdir /repo \
    ghcr.io/google/osv-scanner:v2.8.1@sha256:d643fe87a1690564aad3675d994a2b602b03ac8284f54ee832b2222d0c0c2612 "$@"
}

# 1 only means that something was found. Any other error, such as no connection, must not pass as "nothing found".
scan() { osv scan source --verbosity warn "$@" || [ $? -eq 1 ]; }

blocking='
  .results[].packages[] as $library | $library.groups[] as $found
  | [$library.vulnerabilities[] | select(.id | IN($found.ids[])) | .affected[]?
     | select(.package.name == $library.package.name) | .ranges[]?.events[]? | select(has("fixed"))] as $fixes
  | select(any($found.ids[]; startswith("MAL-"))
      or (($library.dependency_groups // [] | index("dev") | not) and ($fixes | length > 0)
          and ($found.max_severity | tonumber? // 10) >= 7))
  | "- \($library.package.name) \($library.package.version): \($found.aliases | join(", ")), severity \($found.max_severity | if . == "" then "not rated" else . end)"'

# A scan that finds nothing looks the same as one that no longer works, so it has to find Log4Shell first.
mkdir -p backend/target
echo '{"results":[{"packages":[{"package":{"name":"org.apache.logging.log4j:log4j-core","version":"2.14.1","ecosystem":"Maven"}}]}]}' \
  > backend/target/log4shell.json
scan --format json --lockfile osv-scanner:backend/target/log4shell.json | jq --raw-output "$blocking" | grep CVE-2021-44228 > /dev/null \
  || { echo "The scan doesn't find Log4Shell in an old Log4j, so its results can't be trusted."; exit 1; }

# Read as TOML, so that an exception can't slip through because it is written in another way.
python3 -c '
import datetime, tomllib
latest = str(datetime.date.today() + datetime.timedelta(days=92))
for exceptions in tomllib.load(open("osv-scanner.toml", "rb")).values():
    for exception in exceptions:
        if not exception.get("reason") or str(exception.get("effectiveUntil", "never")) > latest:
            raise SystemExit("Every exception in osv-scanner.toml needs a reason and an end date (effectiveUntil) within three months.")
'

set -- --config osv-scanner.toml --lockfile backend/target/bom.json --lockfile web/package-lock.json
scan --format markdown "$@" | tee -a "${GITHUB_STEP_SUMMARY:-/dev/null}"
problems=$(scan --format json "$@" | jq --raw-output "$blocking")
if [ -n "$problems" ]; then
  printf '\nTo fix now, or to add to osv-scanner.toml with a reason and an end date:\n\n%s\n' "$problems" | tee -a "${GITHUB_STEP_SUMMARY:-/dev/null}"
  exit 1
fi
