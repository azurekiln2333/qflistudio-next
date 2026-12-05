#!/usr/bin/env bash
# Run a Gradle-backed command and repeat it only when Gradle died while
# fetching dependencies. Gradle aborts the whole build on the first unresolved
# artifact, so the retry wraps the command, not the download.
#
# Usage, either form:
#   bash tool/ci/gradle_retry.sh <attempts> -- <command> [argument...]
#   bash tool/ci/gradle_retry.sh <label> <command> [argument...]
#
# Environment:
#   GRADLE_RETRY_ATTEMPTS  Total attempts. Default 3; 1 disables the retry.
#   GRADLE_RETRY_DELAY     Base delay in seconds. Default 30. Attempt n waits
#                          delay * 2^(n-1), capped at four times the base delay.
#
# When tool/ci/run_gradle_with_retry.sh sits beside this file, the call is
# delegated to it after both forms are normalised, so the retry logic has one
# implementation. This file stays self-contained so a caller can use the short
# name on a branch that does not carry the other file yet.
#
# Exit status: 0 on success, 2 on a usage error, otherwise the failing
# command's own status. A compile, unit-test or packaging failure exits at
# once; only transport and dependency-resolution failures are retried.

set -uo pipefail

usage() {
  echo "::error::usage: gradle_retry.sh <attempts> -- <command> [argument...]" >&2
  echo "::error::   or: gradle_retry.sh <label> <command> [argument...]" >&2
  exit 2
}

if [ "$#" -lt 2 ]; then
  usage
fi

if [ "$2" = "--" ]; then
  attempts="$1"
  shift 2
  if [ "$#" -lt 1 ]; then
    usage
  fi
  label="${GRADLE_RETRY_LABEL:-gradle command}"
else
  label="$1"
  shift
  attempts="${GRADLE_RETRY_ATTEMPTS:-3}"
fi

delay="${GRADLE_RETRY_DELAY:-30}"

case "$attempts" in
  '' | *[!0-9]*) usage ;;
esac
case "$delay" in
  '' | *[!0-9]*) usage ;;
esac
if [ "$attempts" -lt 1 ]; then
  usage
fi

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
delegate="$here/run_gradle_with_retry.sh"
if [ -f "$delegate" ]; then
  echo "Delegating to tool/ci/run_gradle_with_retry.sh for '$label'"
  GRADLE_RETRY_ATTEMPTS="$attempts" GRADLE_RETRY_DELAY="$delay" \
    exec bash "$delegate" "$label" "$@"
fi

# Transport failures. A repository mirror answers 429 when many runners pull
# the same artifact at once, and Gradle surfaces that as a plain status code.
transport='Received status code (429|500|502|503|504)'
transport="$transport"'|Too Many Requests|Read timed out|Connection (reset|timed out)'
transport="$transport"'|Temporary failure in name resolution|UnknownHostException'
transport="$transport"'|ConnectException|Remote host terminated the handshake'
transport="$transport"'|Could not GET[^%]*(429|500|502|503|504|timed out|reset)'

# Dependency resolution that failed because a metadata file or artifact was
# missing at this instant. Gradle reports this shape after an earlier 429 has
# disabled the repository, which hides the status code from the summary.
resolution='Could not resolve all (files|artifacts|dependencies)'
resolution="$resolution"'|Could not parse POM|Could not find [A-Za-z0-9_.-]+:[A-Za-z0-9_.-]+'
resolution="$resolution"'|Could not HEAD|Could not download'
resolution="$resolution"'|Repository .* is disabled due to earlier error'
resolution="$resolution"'|There are [0-9]+ more failures with identical causes'

retryable="$transport|$resolution"

# Keep every attempt log so a failed run can be inspected after the job ends.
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

  if ! grep -Eq "$retryable" "$log"; then
    echo "::error::$label failed with exit $status and no retryable dependency-download error; log: $log"
    exit "$status"
  fi

  if [ "$attempt" -ge "$attempts" ]; then
    echo "::error::$label failed on all $attempts attempts with exit $status; log: $log"
    exit "$status"
  fi

  # Show the matching reasons in the annotation so the cause survives without
  # downloading the job log. Workflow commands need % escaped per line.
  reason=""
  while IFS= read -r line; do
    reason+="${line//%/%%}%0A"
  done < <(grep -Eo "$retryable" "$log" | sort -u | head -n 5 || true)
  echo "::warning title=$label dependency download failed::$reason"

  exponent=$((attempt - 1))
  if [ "$exponent" -gt 2 ]; then
    exponent=2
  fi
  wait_for=$((delay * (1 << exponent)))
  echo "Retrying '$label' in ${wait_for}s after a retryable dependency failure"
  sleep "$wait_for"
  attempt=$((attempt + 1))
done

echo "::error::$label exhausted the retry loop unexpectedly"
exit 1
