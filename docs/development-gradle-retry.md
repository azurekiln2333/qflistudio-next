# Gradle dependency-download retry

Two files carry this behaviour, and they must not drift apart:

| File | Owner | Runs |
| --- | --- | --- |
| `tool/ci/run_gradle_with_retry.sh` | the Android toolchain host tests and the app installer APK build | in GitHub Actions only |
| `tool/ci/gradle_retry.sh` | compatibility entry point | when a caller uses the shorter name |

## The path contract is `$GITHUB_WORKSPACE`, not a relative hop

Every job in this repository checks the app out into a subdirectory named
`qflistudio` and sets a workflow-level `defaults.run.working-directory`. Two
conventions then collide:

- `actions/checkout` with `path: qflistudio` puts the repository at
  `$GITHUB_WORKSPACE/qflistudio`.
- `defaults.run.working-directory: qflistudio` starts a step with the shell
  already inside that directory.

A script under `tool/ci/` in the repository is therefore reachable from a step
inside `qflistudio/android` as `../../tool/ci/<script>`, and as
`$GITHUB_WORKSPACE/qflistudio/tool/ci/<script>` from anywhere.

The `../../` form depends on the step's own `working-directory`, so a step that
adds `working-directory: qflistudio/android` needs `../../tool/ci/`, while a
step that inherits the default needs `tool/ci/`. Getting this wrong fails before
the script runs:

```
bash: ../../tool/ci/run_gradle_with_retry.sh: No such file or directory
exit 127
```

Prefer the absolute form. `$GITHUB_WORKSPACE` is set for every step and does not
change when a step adds a `working-directory`:

```
bash "$GITHUB_WORKSPACE/qflistudio/tool/ci/run_gradle_with_retry.sh" <label> <command> ...
```

## Retry contract

```
bash tool/ci/run_gradle_with_retry.sh <label> <command> [argument...]
bash tool/ci/gradle_retry.sh <attempts> -- <command> [argument...]
bash tool/ci/gradle_retry.sh <label> <command> [argument...]
```

| Variable | Meaning | Default |
| --- | --- | --- |
| `GRADLE_RETRY_ATTEMPTS` | total attempts; `1` disables the retry | 3 |
| `GRADLE_RETRY_DELAY` | base delay in seconds | 45 on the `run_gradle_with_retry.sh` path, 30 on the `gradle_retry.sh` path |

Attempt `n` waits `delay * 2^(n-1)`, capped at four times the base delay. Exit
status is 0 on success, 2 on a usage error, and otherwise the failing command's
own status from the last attempt.

## What is retried

Transport failures: `Received status code (429|500|502|503|504)`,
`Too Many Requests`, `Read timed out`, `Connection (reset|timed out)`,
`Temporary failure in name resolution`, `UnknownHostException`,
`ConnectException`, `Remote host terminated the handshake`, and a
`Could not GET` line carrying those codes.

Dependency resolution that failed on a missing artifact at that instant:
`Could not resolve all (files|artifacts|dependencies)`, `Could not parse POM`,
`Could not find <group>:<artifact>`, `Could not HEAD`, `Could not download`,
`Repository ... is disabled due to earlier error`, and
`There are N more failures with identical causes`.

The last two patterns matter because Gradle prints them instead of the status
code after the first 429. Run 47484700317 kept the word `429` only inside the
quoted regex on line 1 of the retry block, then failed with
`Could not find org.jetbrains.kotlin:kotlin-gradle-plugins-bom:2.3.20` and
`There are 3 more failures with identical causes`. Neither line matched the
inline pattern, so the retry loop gave up on attempt 1.

## What is not retried

Anything else exits on the first attempt with the command's status. Compile
errors, failing unit tests, packaging errors and assertion failures are genuine
results. Retrying them wastes two runner-minutes and buries the report behind an
unrelated retry.

## Logs

One file per attempt under `${RUNNER_TEMP:-/tmp}/gradle-retry/`, named from the
label plus the attempt number. Attempts are not deleted so a failed run stays
inspectable. The retry annotation lists up to five distinct matching reasons per
failure.
