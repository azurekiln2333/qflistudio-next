#!/usr/bin/env bash
# Run a Gradle command and retry when it fails only because a dependency
# download was rejected or dropped.
#
# Maven Central answers "429 Too Many Requests" on shared runner IPs, which
# aborts configuration before any local work starts. Re-running the same build
# succeeds once the throttle clears, so classify each attempt from its own log
# and retry only that class of failure.
#
# Once a repository is throttled Gradle stops printing the 429 and reports a
# bare "Could not find <group>:<artifact>" or an unparsable POM instead. When
# such a line names org.jetbrains.kotlin or org.gradle.kotlin, the helper also
# removes that group's cache directories before the next attempt, so the retry
# downloads the artifact again instead of re-reading a partial copy. No other
# group is evicted, and no cache is touched on a pure transport failure.
#
# Usage: bash tool/ci/run_gradle_with_retry.sh <label> <command> [argument...]
#
# Environment:
#   GRADLE_RETRY_ATTEMPTS  Total attempts. Default 3; 1 disables the retry.
#   GRADLE_RETRY_DELAY     Seconds to wait after the first failing attempt.
#                          Later attempts multiply it by the attempt number.
#                          Default 45.
#   GRADLE_USER_HOME       Gradle cache root. Default ~/.gradle.
#
# Logs stay under $RUNNER_TEMP so a failed attempt can be inspected after the
# job ends. This script must not delete them.
set -uo pipefail

if [ "$#" -lt 2 ]; then
  echo "::error::usage: run_gradle_with_retry.sh <label> <command> [argument...]"
  exit 2
fi

label="$1"
shift

attempts="${GRADLE_RETRY_ATTEMPTS:-3}"
delay="${GRADLE_RETRY_DELAY:-45}"

if ! [[ "$attempts" =~ ^[0-9]+$ ]] || [ "$attempts" -lt 1 ]; then
  echo "::error::GRADLE_RETRY_ATTEMPTS must be a positive integer, got '$attempts'"
  exit 2
fi
if ! [[ "$delay" =~ ^[0-9]+$ ]]; then
  echo "::error::GRADLE_RETRY_DELAY must be a non-negative integer, got '$delay'"
  exit 2
fi

# An HTTP status code means a repository refused the request. The remaining
# patterns are transport failures, which are equally transient.
transport='Received status code (429|500|502|503|504)'
transport="$transport"'|Too Many Requests|Read timed out|Connection (reset|timed out)'
transport="$transport"'|Temporary failure in name resolution|UnknownHostException'
transport="$transport"'|ConnectException|Remote host terminated the handshake'

# Gradle hides the status code once the first 429 has disabled a repository. It
# then reports a missing artifact instead. The summary line
# "There are 3 more failures with identical causes" is not a download signal on
# its own: Gradle prints the same summary for compile and test failures. Only a
# line that names the failure itself is matched, never the bare summary.
resolution='Could not resolve all (files|artifacts|dependencies)'
resolution="$resolution"'|Could not resolve [A-Za-z0-9_.-]+:[A-Za-z0-9_.-]+'
resolution="$resolution"'|Could not parse POM|Could not find [A-Za-z0-9_.-]+:[A-Za-z0-9_.-]+'
resolution="$resolution"'|Could not GET[^%]*(429|500|502|503|504|timed out|reset)'
resolution="$resolution"'|Could not HEAD|Could not download'
resolution="$resolution"'|Repository .* is disabled due to earlier error'

retryable="$transport|$resolution"

# Groups whose throttled download can leave a partial entry in the module
# cache. Only these two groups are eligible for eviction; the value is used as
# a directory name, so it is matched against this closed set, never built from
# log text.
poisoned_group='org\.jetbrains\.kotlin'
poisoned_group="$poisoned_group"'|org\.gradle\.kotlin'

# An artifact coordinate on one line, e.g. org.jetbrains.kotlin:kotlin-stdlib.
coordinate='[A-Za-z0-9_.-]+:[A-Za-z0-9_.-]+'

# Print the poisoned groups that a resolution failure on THIS attempt actually
# names. Only lines that are themselves a resolution failure are read, and the
# group is taken from the coordinate on that same line:
#
#   > Could not resolve org.jetbrains.kotlin:kotlin-stdlib
#     -> org.jetbrains.kotlin
#
# A Kotlin file path elsewhere in the log therefore cannot pull a group into the
# eviction set, and an unrelated "Could not resolve com.example:thing" matches
# no group at all. Output is one group per line, sorted and unique.
implicated_groups() {
  local log="$1"
  [ -f "$log" ] || return 0
  grep -E 'Could not (find|resolve|parse POM|download|HEAD)' "$log" 2>/dev/null |
    grep -Eo "$coordinate" |
    cut -d: -f1 |
    grep -E "^($poisoned_group)$" |
    sort -u || true
}

# Remove the cached entries of one group. The two directories below are the
# only paths read or written, so nothing outside the named group is touched and
# no other artifact is scanned:
#   <root>/caches/modules-2/files-2.1/<group>
#   <root>/caches/modules-2/metadata-*/descriptors/<group>
# Prints how many directories were removed.
evict_group_cache() {
  local group="$1"
  local root="${GRADLE_USER_HOME:-$HOME/.gradle}"
  local removed=0
  local dir
  case "$group" in
    org.jetbrains.kotlin|org.gradle.kotlin) ;;
    *) return 0 ;;
  esac
  for dir in "$root/caches/modules-2/files-2.1/$group" "$root"/caches/modules-2/metadata-*/descriptors/"$group"; do
    [ -e "$dir" ] || continue
    if rm -rf -- "$dir" 2>/dev/null; then
      removed=$((removed + 1))
    fi
  done
  echo "$removed"
}

log_dir="${RUNNER_TEMP:-${TMPDIR:-/tmp}}/gradle-retry"
mkdir -p "$log_dir"
slug="$(printf '%s' "$label" | tr -cs 'A-Za-z0-9' '-')"

if [ "$attempts" -eq 1 ]; then
  echo "Gradle download retry disabled: one attempt runs for '$label'"
else
  echo "Gradle download retry: up to $attempts attempts for '$label', ${delay}s base delay"
fi

attempt=1
while [ "$attempt" -le "$attempts" ]; do
  log="$log_dir/$slug-attempt-$attempt.log"

  echo "::group::$label attempt $attempt of $attempts"
  "$@" 2>&1 | tee "$log"
  status="${PIPESTATUS[0]}"
  echo "::endgroup::"

  if [ "$status" -eq 0 ]; then
    exit 0
  fi

  if [ "$attempt" -ge "$attempts" ]; then
    echo "::error::$label failed on attempt $attempt of $attempts with exit $status"
    exit "$status"
  fi

  if ! grep -Eq "$retryable" "$log"; then
    echo "::error::$label failed with exit $status and no retryable download error; log: $log"
    exit "$status"
  fi

  # Show the matching reasons in the annotation so the cause survives without
  # downloading the job log. Workflow commands need % escaped per line.
  reason=""
  while IFS= read -r line; do
    reason+="${line//%/%%}%0A"
  done < <(grep -Eo "$retryable" "$log" | sort -u | head -n 5 || true)
  echo "::warning title=$label dependency download failed::$reason"

  # Evict only the group that this attempt's own resolution failure names. A
  # pure transport failure keeps the cache, and a group that only appears in
  # some other part of the log is not evicted.
  groups="$(implicated_groups "$log")"
  if [ -n "$groups" ]; then
    while IFS= read -r group; do
      [ -n "$group" ] || continue
      removed="$(evict_group_cache "$group")"
      echo "Removed $removed cache dir(s) for $group before attempt $((attempt + 1))"
    done <<<"$groups"
  fi

  wait_for=$((delay * attempt))
  echo "Retrying '$label' in ${wait_for}s after a retryable download failure"
  sleep "$wait_for"
  attempt=$((attempt + 1))
done

echo "::error::$label exhausted the retry loop unexpectedly"
exit 1
