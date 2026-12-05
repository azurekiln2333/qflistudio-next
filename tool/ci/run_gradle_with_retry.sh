#!/usr/bin/env bash
# Run a Gradle command and retry when it fails only because a dependency
# download was rejected or dropped.
#
# Maven Central answers "429 Too Many Requests" on shared runner IPs, which
# aborts configuration before any local work starts. Re-running the same build
# succeeds once the throttle clears, so classify each attempt from its own log
# and retry only that class of failure.
#
# Usage: bash tool/ci/run_gradle_with_retry.sh <label> <command> [argument...]
#
# Environment:
#   GRADLE_RETRY_ATTEMPTS  Total attempts. Default 3; 1 disables the retry.
#   GRADLE_RETRY_DELAY     Seconds to wait after the first failing attempt.
#                          Later attempts multiply it by the attempt number.
#                          Default 45.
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
retryable='Received status code (429|500|502|503|504)|Read timed out|Connection (reset|timed out)|Temporary failure in name resolution|UnknownHostException|ConnectException'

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

  wait_for=$((delay * attempt))
  echo "Retrying '$label' in ${wait_for}s after a retryable download failure"
  sleep "$wait_for"
  attempt=$((attempt + 1))
done

echo "::error::$label exhausted the retry loop unexpectedly"
exit 1
