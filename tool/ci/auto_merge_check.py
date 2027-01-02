#!/usr/bin/env python3
"""Validate PR state, mergeability, and CI health before auto-merging.

Used by `.github/workflows/auto-merge-and-package.yml` to resolve a pull
request (by PR number or head branch targeting `main`), assert that it is open,
non-draft, conflict-free, and has passing check runs and legacy commit statuses
on its head commit SHA.
"""
from __future__ import annotations

import argparse
from dataclasses import dataclass
import json
import os
from pathlib import Path
import subprocess
import sys
import time
from typing import Any, Callable

ALLOWED_MERGE_STATE_STATUSES = frozenset({"CLEAN", "HAS_HOOKS", "UNSTABLE"})
ALLOWED_CHECK_CONCLUSIONS = frozenset({"success", "skipped", "neutral"})
DEFAULT_BASE_BRANCH = "main"
PR_VIEW_FIELDS = (
    "number,url,title,state,isDraft,baseRefName,headRefName,"
    "headRefOid,mergeable,mergeStateStatus"
)


class CheckError(RuntimeError):
    """Raised when a PR fails validation or cannot be resolved."""


@dataclass(frozen=True)
class EvaluationResult:
    pr_number: int
    pr_url: str
    pr_title: str
    head_ref: str
    head_sha: str
    base_ref: str
    mergeable: str
    merge_state_status: str
    check_runs_total: int
    check_runs_excluded: int
    statuses_total: int
    errors: tuple[str, ...]
    check_run_rows: tuple[dict[str, str], ...]
    status_rows: tuple[dict[str, str], ...]

    @property
    def ok(self) -> bool:
        return not self.errors


def run_gh_json(args: list[str], *, runner: Callable[..., subprocess.CompletedProcess[str]] = subprocess.run) -> Any:
    """Invoke `gh` with the given arguments and parse JSON output."""
    proc = runner(
        ["gh", *args],
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    if proc.returncode != 0:
        detail = (proc.stderr or proc.stdout or "").strip()
        raise CheckError(f"gh {' '.join(args)} failed (exit {proc.returncode}): {detail}")
    raw = proc.stdout.strip()
    if not raw:
        return None
    try:
        return json.loads(raw)
    except json.JSONDecodeError as exc:
        raise CheckError(f"gh {' '.join(args)} returned invalid JSON: {exc}") from exc


def parse_pr_number(raw: str) -> int | None:
    """Parse an optional positive integer PR number."""
    cleaned = raw.strip()
    if not cleaned:
        return None
    if cleaned.startswith("#"):
        cleaned = cleaned[1:].strip()
    if not cleaned.isdigit() or int(cleaned) <= 0:
        raise CheckError(f"Invalid pr_number '{raw}': expected a positive integer.")
    return int(cleaned)


def resolve_pr_number(
    *,
    pr_number_raw: str,
    branch_raw: str,
    repo: str,
    base_branch: str = DEFAULT_BASE_BRANCH,
    gh_json: Callable[[list[str]], Any] = run_gh_json,
) -> int:
    """Resolve a PR number from `pr_number` or an open PR for `branch`."""
    pr_num = parse_pr_number(pr_number_raw)
    branch = branch_raw.strip()

    if pr_num is None and not branch:
        raise CheckError("At least one of 'pr_number' or 'branch' must be provided.")

    if pr_num is not None:
        return pr_num

    prs = gh_json(
        [
            "pr",
            "list",
            "--repo",
            repo,
            "--state",
            "open",
            "--base",
            base_branch,
            "--head",
            branch,
            "--json",
            "number,url,headRefName,baseRefName",
        ]
    )
    if not isinstance(prs, list) or not prs:
        raise CheckError(
            f"No open pull request found for branch '{branch}' targeting '{base_branch}'."
        )
    if len(prs) > 1:
        numbers = ", ".join(f"#{item.get('number')}" for item in prs)
        raise CheckError(
            f"Multiple open pull requests found for branch '{branch}' targeting '{base_branch}': {numbers}. "
            "Specify 'pr_number' explicitly."
        )
    return int(prs[0]["number"])


def fetch_pr_details(
    *,
    repo: str,
    pr_number: int,
    gh_json: Callable[[list[str]], Any] = run_gh_json,
    max_attempts: int = 5,
    retry_delay_seconds: float = 3.0,
    sleep_fn: Callable[[float], None] = time.sleep,
) -> dict[str, Any]:
    """Fetch PR metadata, retrying briefly while GitHub computes mergeability."""
    last: dict[str, Any] = {}
    for attempt in range(1, max_attempts + 1):
        data = gh_json(
            [
                "pr",
                "view",
                str(pr_number),
                "--repo",
                repo,
                "--json",
                PR_VIEW_FIELDS,
            ]
        )
        if not isinstance(data, dict):
            raise CheckError(f"Unexpected response when viewing PR #{pr_number}.")
        last = data
        state = str(data.get("state") or "").upper()
        mergeable = str(data.get("mergeable") or "").upper()
        merge_state = str(data.get("mergeStateStatus") or "").upper()
        if state != "OPEN" or (mergeable != "UNKNOWN" and merge_state != "UNKNOWN"):
            return data
        if attempt < max_attempts:
            sleep_fn(retry_delay_seconds)
    return last


def fetch_check_runs(
    *,
    repo: str,
    head_sha: str,
    gh_json: Callable[[list[str]], Any] = run_gh_json,
) -> list[dict[str, Any]]:
    """Fetch all latest check runs for `head_sha` with pagination."""
    all_runs: list[dict[str, Any]] = []
    page = 1
    while True:
        payload = gh_json(
            [
                "api",
                f"repos/{repo}/commits/{head_sha}/check-runs?filter=latest&per_page=100&page={page}",
            ]
        )
        if not isinstance(payload, dict):
            raise CheckError(f"Unexpected check-runs API payload for {head_sha}.")
        batch = payload.get("check_runs") or []
        if not isinstance(batch, list):
            raise CheckError(f"Invalid check_runs field in API payload for {head_sha}.")
        all_runs.extend(item for item in batch if isinstance(item, dict))
        total_count = int(payload.get("total_count") or 0)
        if len(batch) < 100 or (total_count and len(all_runs) >= total_count):
            break
        page += 1
    return all_runs


def fetch_commit_statuses(
    *,
    repo: str,
    head_sha: str,
    gh_json: Callable[[list[str]], Any] = run_gh_json,
) -> list[dict[str, Any]]:
    """Fetch all combined legacy commit statuses for `head_sha` with pagination."""
    all_statuses: list[dict[str, Any]] = []
    page = 1
    while True:
        payload = gh_json(
            [
                "api",
                f"repos/{repo}/commits/{head_sha}/status?per_page=100&page={page}",
            ]
        )
        if not isinstance(payload, dict):
            raise CheckError(f"Unexpected commit status API payload for {head_sha}.")
        batch = payload.get("statuses") or []
        if not isinstance(batch, list):
            raise CheckError(f"Invalid statuses field in API payload for {head_sha}.")
        all_statuses.extend(item for item in batch if isinstance(item, dict))
        total_count = int(payload.get("total_count") or 0)
        if len(batch) < 100 or (total_count and len(all_statuses) >= total_count):
            break
        page += 1
    return all_statuses


def is_self_check_run(run: dict[str, Any], current_run_id: str | None) -> bool:
    """Return True if a check run belongs to the currently executing workflow run."""
    if not current_run_id:
        return False
    marker = f"/actions/runs/{current_run_id}"
    for key in ("details_url", "html_url"):
        url = str(run.get(key) or "")
        if marker in url and (url.endswith(marker) or f"{marker}/" in url or f"{marker}?" in url):
            return True
    return False


def deduplicate_check_runs(runs: list[dict[str, Any]]) -> list[dict[str, Any]]:
    """Keep the highest-ID check run per (app_id, name) to avoid stale retries."""
    latest_by_key: dict[tuple[Any, str], dict[str, Any]] = {}
    for run in runs:
        app = run.get("app") or {}
        app_id = app.get("id") if isinstance(app, dict) else None
        name = str(run.get("name") or "")
        key = (app_id, name)
        existing = latest_by_key.get(key)
        if existing is None or int(run.get("id") or 0) >= int(existing.get("id") or 0):
            latest_by_key[key] = run
    return sorted(latest_by_key.values(), key=lambda item: str(item.get("name") or "").lower())


def evaluate_pr_health(
    *,
    pr: dict[str, Any],
    check_runs: list[dict[str, Any]],
    statuses: list[dict[str, Any]],
    expected_branch: str = "",
    base_branch: str = DEFAULT_BASE_BRANCH,
    current_run_id: str | None = None,
) -> EvaluationResult:
    """Evaluate PR metadata, mergeability, check runs, and commit statuses."""
    errors: list[str] = []

    pr_number = int(pr.get("number") or 0)
    pr_url = str(pr.get("url") or "")
    pr_title = str(pr.get("title") or "")
    state = str(pr.get("state") or "").upper()
    is_draft = bool(pr.get("isDraft"))
    actual_base = str(pr.get("baseRefName") or "")
    head_ref = str(pr.get("headRefName") or "")
    head_sha = str(pr.get("headRefOid") or "")
    mergeable = str(pr.get("mergeable") or "").upper()
    merge_state = str(pr.get("mergeStateStatus") or "").upper()

    if expected_branch and head_ref != expected_branch:
        errors.append(
            f"PR #{pr_number} head branch is '{head_ref}', which does not match requested branch '{expected_branch}'."
        )
    if state != "OPEN":
        errors.append(f"PR #{pr_number} is not OPEN (state={state or 'UNKNOWN'}).")
    if is_draft:
        errors.append(f"PR #{pr_number} is a draft pull request.")
    if actual_base != base_branch:
        errors.append(
            f"PR #{pr_number} targets '{actual_base}', expected '{base_branch}'."
        )
    if not head_sha:
        errors.append(f"PR #{pr_number} has an empty headRefOid.")
    if mergeable != "MERGEABLE":
        errors.append(
            f"PR #{pr_number} is not mergeable (mergeable={mergeable or 'UNKNOWN'})."
        )
    if merge_state not in ALLOWED_MERGE_STATE_STATUSES:
        errors.append(
            f"PR #{pr_number} mergeStateStatus is '{merge_state or 'UNKNOWN'}' "
            f"(allowed: {', '.join(sorted(ALLOWED_MERGE_STATE_STATUSES))})."
        )

    filtered_runs: list[dict[str, Any]] = []
    excluded_count = 0
    for run in check_runs:
        if is_self_check_run(run, current_run_id):
            excluded_count += 1
            continue
        filtered_runs.append(run)

    deduped_runs = deduplicate_check_runs(filtered_runs)
    completed_runs = 0
    check_run_rows: list[dict[str, str]] = []

    for run in deduped_runs:
        name = str(run.get("name") or "(unnamed check)")
        status = str(run.get("status") or "unknown").lower()
        conclusion = str(run.get("conclusion") or "").lower()
        url = str(run.get("html_url") or run.get("details_url") or "")
        check_run_rows.append(
            {
                "name": name,
                "status": status,
                "conclusion": conclusion or "-",
                "url": url,
            }
        )
        if status != "completed":
            errors.append(f"Check run '{name}' is not completed (status={status}).")
        else:
            completed_runs += 1
            if conclusion not in ALLOWED_CHECK_CONCLUSIONS:
                errors.append(
                    f"Check run '{name}' concluded with '{conclusion or 'none'}' "
                    f"(allowed: {', '.join(sorted(ALLOWED_CHECK_CONCLUSIONS))})."
                )

    if completed_runs == 0:
        errors.append(
            f"No completed check runs found on head commit {head_sha[:12] or '(unknown)'}; "
            "refusing to merge an unverified PR."
        )

    status_rows: list[dict[str, str]] = []
    for item in sorted(statuses, key=lambda entry: str(entry.get("context") or "").lower()):
        context = str(item.get("context") or "(unnamed status)")
        st = str(item.get("state") or "unknown").lower()
        url = str(item.get("target_url") or "")
        status_rows.append({"context": context, "state": st, "url": url})
        if st != "success":
            errors.append(f"Commit status '{context}' is '{st}' (expected 'success').")

    return EvaluationResult(
        pr_number=pr_number,
        pr_url=pr_url,
        pr_title=pr_title,
        head_ref=head_ref,
        head_sha=head_sha,
        base_ref=actual_base,
        mergeable=mergeable,
        merge_state_status=merge_state,
        check_runs_total=len(deduped_runs),
        check_runs_excluded=excluded_count,
        statuses_total=len(status_rows),
        errors=tuple(errors),
        check_run_rows=tuple(check_run_rows),
        status_rows=tuple(status_rows),
    )


def format_summary_markdown(result: EvaluationResult) -> str:
    """Format a concise Markdown summary of the PR and CI health check."""
    verdict = "PASS" if result.ok else "FAIL"
    pr_link = f"[#{result.pr_number}]({result.pr_url})" if result.pr_url else f"#{result.pr_number}"
    lines = [
        f"### PR & CI Health Check: {verdict}",
        "",
        f"- **PR**: {pr_link} — {result.pr_title}",
        f"- **Branch**: `{result.head_ref}` -> `{result.base_ref}`",
        f"- **Head SHA**: `{result.head_sha}`",
        f"- **Mergeability**: `mergeable={result.mergeable}`, `mergeStateStatus={result.merge_state_status}`",
        f"- **Check runs**: {result.check_runs_total} evaluated ({result.check_runs_excluded} self-excluded)",
        f"- **Commit statuses**: {result.statuses_total} evaluated",
    ]
    if result.errors:
        lines.extend(["", "#### Blocking issues", ""])
        for err in result.errors:
            lines.append(f"- {err}")
    if result.check_run_rows:
        lines.extend(
            [
                "",
                "| Check run | Status | Conclusion |",
                "| --- | --- | --- |",
            ]
        )
        for row in result.check_run_rows:
            name = row["name"].replace("|", "\\|")
            label = f"[{name}]({row['url']})" if row["url"] else name
            lines.append(f"| {label} | `{row['status']}` | `{row['conclusion']}` |")
    if result.status_rows:
        lines.extend(
            [
                "",
                "| Commit status | State |",
                "| --- | --- |",
            ]
        )
        for row in result.status_rows:
            ctx = row["context"].replace("|", "\\|")
            label = f"[{ctx}]({row['url']})" if row["url"] else ctx
            lines.append(f"| {label} | `{row['state']}` |")
    lines.append("")
    return "\n".join(lines)


def write_github_outputs(path: Path, result: EvaluationResult) -> None:
    """Append step outputs to `$GITHUB_OUTPUT` safely."""
    clean_title = result.pr_title.replace("\r", " ").replace("\n", " ")
    pairs = [
        ("pr_number", str(result.pr_number)),
        ("pr_url", result.pr_url),
        ("pr_title", clean_title),
        ("head_ref", result.head_ref),
        ("head_sha", result.head_sha),
        ("check_runs_count", str(result.check_runs_total)),
        ("statuses_count", str(result.statuses_total)),
    ]
    with path.open("a", encoding="utf-8") as handle:
        for key, value in pairs:
            handle.write(f"{key}={value}\n")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Validate PR mergeability and CI health.")
    parser.add_argument("--repo", required=True, help="Repository in owner/name format.")
    parser.add_argument("--pr-number", default="", help="Optional PR number.")
    parser.add_argument("--branch", default="", help="Optional head branch name.")
    parser.add_argument("--base-branch", default=DEFAULT_BASE_BRANCH, help="Expected base branch (default: main).")
    parser.add_argument("--current-run-id", default="", help="Current GITHUB_RUN_ID to exclude self check run.")
    parser.add_argument("--github-output", default="", help="Path to $GITHUB_OUTPUT file.")
    parser.add_argument("--summary-file", default="", help="Path to $GITHUB_STEP_SUMMARY file.")
    args = parser.parse_args(argv)

    try:
        pr_number = resolve_pr_number(
            pr_number_raw=args.pr_number,
            branch_raw=args.branch,
            repo=args.repo,
            base_branch=args.base_branch,
        )
        pr = fetch_pr_details(repo=args.repo, pr_number=pr_number)
        head_sha = str(pr.get("headRefOid") or "")
        check_runs = fetch_check_runs(repo=args.repo, head_sha=head_sha) if head_sha else []
        statuses = fetch_commit_statuses(repo=args.repo, head_sha=head_sha) if head_sha else []
        result = evaluate_pr_health(
            pr=pr,
            check_runs=check_runs,
            statuses=statuses,
            expected_branch=args.branch.strip(),
            base_branch=args.base_branch,
            current_run_id=args.current_run_id.strip() or os.environ.get("GITHUB_RUN_ID"),
        )
    except CheckError as exc:
        print(f"::error::{exc}", file=sys.stderr)
        if args.summary_file:
            with Path(args.summary_file).open("a", encoding="utf-8") as handle:
                handle.write(f"### PR & CI Health Check: FAIL\n\n- {exc}\n\n")
        return 1

    summary_md = format_summary_markdown(result)
    print(summary_md)
    if args.summary_file:
        with Path(args.summary_file).open("a", encoding="utf-8") as handle:
            handle.write(summary_md + "\n")

    if not result.ok:
        for err in result.errors:
            print(f"::error::{err}", file=sys.stderr)
        return 1

    if args.github_output:
        write_github_outputs(Path(args.github_output), result)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
