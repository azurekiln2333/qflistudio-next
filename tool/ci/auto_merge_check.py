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
ELIGIBLE_AUTHORS = frozenset({"google-labs-stitch[bot]", "app/google-labs-stitch"})
ELIGIBLE_BRANCH_PREFIX = "stitch/"
ELIGIBLE_LABEL = "auto-merge"
DEFAULT_BASE_BRANCH = "main"
PR_VIEW_FIELDS = (
    "number,url,title,state,isDraft,baseRefName,headRefName,"
    "headRefOid,mergeable,mergeStateStatus,author,labels"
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


def parse_workflow_run_prs_json(raw: str) -> list[dict[str, Any]]:
    """Parse `github.event.workflow_run.pull_requests` JSON into a list of dicts."""
    cleaned = raw.strip()
    if not cleaned or cleaned == "null":
        return []
    try:
        parsed = json.loads(cleaned)
    except json.JSONDecodeError as exc:
        raise CheckError(f"Invalid workflow_run pull_requests JSON: {exc}") from exc
    if not isinstance(parsed, list):
        return []
    return [item for item in parsed if isinstance(item, dict)]


def _select_pr_from_entries(
    entries: list[dict[str, Any]],
    *,
    base_branch: str,
    head_sha: str,
) -> int | None:
    """Select the best matching PR number from GitHub PR payload entries."""
    matching: list[dict[str, Any]] = []
    for entry in entries:
        num = entry.get("number")
        if not isinstance(num, int) or num <= 0:
            continue
        base = entry.get("base")
        if isinstance(base, dict):
            base_ref = str(base.get("ref") or "")
            if base_ref and base_ref != base_branch:
                continue
        elif "baseRefName" in entry:
            base_ref = str(entry.get("baseRefName") or "")
            if base_ref and base_ref != base_branch:
                continue
        matching.append(entry)

    if not matching:
        return None

    def entry_head_sha(item: dict[str, Any]) -> str:
        head = item.get("head")
        if isinstance(head, dict) and head.get("sha"):
            return str(head["sha"])
        return str(item.get("headRefOid") or "")

    def entry_is_open(item: dict[str, Any]) -> bool:
        state = str(item.get("state") or "open").lower()
        return state == "open"

    if head_sha:
        sha_matches = [item for item in matching if entry_head_sha(item) == head_sha]
        if sha_matches:
            matching = sha_matches

    open_matches = [item for item in matching if entry_is_open(item)]
    if open_matches:
        return int(open_matches[0]["number"])
    return int(matching[0]["number"])


def resolve_pr_for_workflow_run(
    *,
    workflow_run_prs: list[dict[str, Any]],
    head_sha: str,
    branch: str,
    repo: str,
    base_branch: str = DEFAULT_BASE_BRANCH,
    gh_json: Callable[[list[str]], Any] = run_gh_json,
) -> int | None:
    """Resolve an associated PR number for a `workflow_run` event.

    Checks `workflow_run.pull_requests` first, then falls back to querying
    PRs by `head_sha` via the commits/pulls API, and finally by open PRs
    matching `head_branch` targeting `base_branch`. Returns `None` if no
    matching PR is found.
    """
    sha = head_sha.strip()
    head_branch = branch.strip()

    from_event = _select_pr_from_entries(
        workflow_run_prs,
        base_branch=base_branch,
        head_sha=sha,
    )
    if from_event is not None:
        return from_event

    if sha:
        try:
            commit_prs = gh_json(
                [
                    "api",
                    f"repos/{repo}/commits/{sha}/pulls?per_page=100",
                ]
            )
        except CheckError:
            commit_prs = []
        if isinstance(commit_prs, list) and commit_prs:
            from_sha = _select_pr_from_entries(
                [item for item in commit_prs if isinstance(item, dict)],
                base_branch=base_branch,
                head_sha=sha,
            )
            if from_sha is not None:
                return from_sha

    if head_branch and head_branch != base_branch:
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
                head_branch,
                "--json",
                "number,url,headRefName,baseRefName,headRefOid",
            ]
        )
        if isinstance(prs, list) and prs:
            return _select_pr_from_entries(
                [item for item in prs if isinstance(item, dict)],
                base_branch=base_branch,
                head_sha=sha,
            )

    return None


def check_pr_eligibility(pr: dict[str, Any]) -> tuple[bool, str]:
    """Check whether a PR matches the automatic `workflow_run` merge filter."""
    author = pr.get("author")
    author_login = ""
    author_is_bot = False
    if isinstance(author, dict):
        author_login = str(author.get("login") or "").strip()
        author_is_bot = bool(author.get("is_bot"))
    elif isinstance(author, str):
        author_login = author.strip()

    normalized_author = author_login.lower()
    if normalized_author in ELIGIBLE_AUTHORS or (
        normalized_author == "google-labs-stitch" and author_is_bot
    ):
        return True, f"author '{author_login}'"

    head_ref = str(pr.get("headRefName") or "").strip()
    if head_ref.startswith(ELIGIBLE_BRANCH_PREFIX):
        return True, f"head branch '{head_ref}' starts with '{ELIGIBLE_BRANCH_PREFIX}'"

    labels = pr.get("labels") or []
    if isinstance(labels, list):
        for label in labels:
            if isinstance(label, dict):
                label_name = str(label.get("name") or "").strip()
            else:
                label_name = str(label or "").strip()
            if label_name.lower() == ELIGIBLE_LABEL:
                return True, f"label '{label_name}'"

    pr_number = int(pr.get("number") or 0)
    return (
        False,
        f"PR #{pr_number} is not eligible for automatic merge "
        f"(author='{author_login or 'unknown'}', headRefName='{head_ref}', "
        f"requires author in {sorted(ELIGIBLE_AUTHORS)}, branch prefix '{ELIGIBLE_BRANCH_PREFIX}', "
        f"or label '{ELIGIBLE_LABEL}').",
    )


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
    expected_head_sha: str = "",
    base_branch: str = DEFAULT_BASE_BRANCH,
    current_run_id: str | None = None,
    enforce_eligibility: bool = False,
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
    if expected_head_sha and head_sha and head_sha != expected_head_sha:
        errors.append(
            f"PR #{pr_number} head commit is '{head_sha}', which does not match triggering workflow_run head_sha '{expected_head_sha}'."
        )
    if state != "OPEN":
        errors.append(f"PR #{pr_number} is not OPEN (state={state or 'UNKNOWN'}).")
    if is_draft:
        errors.append(f"PR #{pr_number} is a draft pull request.")
    if actual_base != base_branch:
        errors.append(
            f"PR #{pr_number} targets '{actual_base}', expected '{base_branch}'."
        )
    if enforce_eligibility:
        eligible, eligibility_reason = check_pr_eligibility(pr)
        if not eligible:
            errors.append(eligibility_reason)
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


def format_summary_markdown(result: EvaluationResult, *, verdict_override: str = "") -> str:
    """Format a concise Markdown summary of the PR and CI health check."""
    verdict = verdict_override or ("PASS" if result.ok else "FAIL")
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
        heading = "#### Skip reasons" if verdict == "SKIP" else "#### Blocking issues"
        lines.extend(["", heading, ""])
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


def _sanitize_output_value(value: str) -> str:
    return value.replace("\r", " ").replace("\n", " ")


def write_github_outputs(
    path: Path,
    result: EvaluationResult,
    *,
    should_merge: bool = True,
    skip_reason: str = "",
) -> None:
    """Append step outputs to `$GITHUB_OUTPUT` safely."""
    pairs = [
        ("should_merge", "true" if should_merge else "false"),
        ("skip_reason", _sanitize_output_value(skip_reason)),
        ("pr_number", str(result.pr_number)),
        ("pr_url", result.pr_url),
        ("pr_title", _sanitize_output_value(result.pr_title)),
        ("head_ref", result.head_ref),
        ("head_sha", result.head_sha),
        ("check_runs_count", str(result.check_runs_total)),
        ("statuses_count", str(result.statuses_total)),
    ]
    with path.open("a", encoding="utf-8") as handle:
        for key, value in pairs:
            handle.write(f"{key}={value}\n")


def write_skip_github_outputs(path: Path, reason: str) -> None:
    """Append skip outputs to `$GITHUB_OUTPUT` when no PR was evaluated."""
    pairs = [
        ("should_merge", "false"),
        ("skip_reason", _sanitize_output_value(reason)),
    ]
    with path.open("a", encoding="utf-8") as handle:
        for key, value in pairs:
            handle.write(f"{key}={value}\n")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Validate PR mergeability and CI health.")
    parser.add_argument("--repo", required=True, help="Repository in owner/name format.")
    parser.add_argument(
        "--event-name",
        default="workflow_dispatch",
        choices=("workflow_dispatch", "workflow_run"),
        help="GitHub Actions event triggering this check (default: workflow_dispatch).",
    )
    parser.add_argument("--pr-number", default="", help="Optional PR number.")
    parser.add_argument("--branch", default="", help="Optional head branch name.")
    parser.add_argument("--head-sha", default="", help="Optional triggering workflow_run head commit SHA.")
    parser.add_argument(
        "--workflow-run-prs-json",
        default="",
        help="Optional JSON array from github.event.workflow_run.pull_requests.",
    )
    parser.add_argument("--base-branch", default=DEFAULT_BASE_BRANCH, help="Expected base branch (default: main).")
    parser.add_argument("--current-run-id", default="", help="Current GITHUB_RUN_ID to exclude self check run.")
    parser.add_argument("--github-output", default="", help="Path to $GITHUB_OUTPUT file.")
    parser.add_argument("--summary-file", default="", help="Path to $GITHUB_STEP_SUMMARY file.")
    args = parser.parse_args(argv)

    is_workflow_run = args.event_name == "workflow_run"

    try:
        if is_workflow_run:
            workflow_run_prs = parse_workflow_run_prs_json(args.workflow_run_prs_json)
            resolved_pr = resolve_pr_for_workflow_run(
                workflow_run_prs=workflow_run_prs,
                head_sha=args.head_sha,
                branch=args.branch,
                repo=args.repo,
                base_branch=args.base_branch,
            )
            if resolved_pr is None:
                skip_reason = (
                    f"No pull request targeting '{args.base_branch}' found for workflow_run "
                    f"(branch='{args.branch.strip()}', head_sha='{args.head_sha.strip()[:12]}'); skipping."
                )
                summary_md = f"### PR & CI Health Check: SKIP\n\n- {skip_reason}\n"
                print(summary_md)
                if args.summary_file:
                    with Path(args.summary_file).open("a", encoding="utf-8") as handle:
                        handle.write(summary_md + "\n")
                if args.github_output:
                    write_skip_github_outputs(Path(args.github_output), skip_reason)
                return 0
            pr_number = resolved_pr
        else:
            pr_number = resolve_pr_number(
                pr_number_raw=args.pr_number,
                branch_raw=args.branch,
                repo=args.repo,
                base_branch=args.base_branch,
            )

        pr = fetch_pr_details(repo=args.repo, pr_number=pr_number)
        pr_state = str(pr.get("state") or "").upper()
        if is_workflow_run and pr_state != "OPEN":
            skip_reason = f"PR #{pr_number} is already {pr_state or 'CLOSED'}; skipping."
            result = EvaluationResult(
                pr_number=pr_number,
                pr_url=str(pr.get("url") or ""),
                pr_title=str(pr.get("title") or ""),
                head_ref=str(pr.get("headRefName") or ""),
                head_sha=str(pr.get("headRefOid") or ""),
                base_ref=str(pr.get("baseRefName") or ""),
                mergeable=str(pr.get("mergeable") or "").upper(),
                merge_state_status=str(pr.get("mergeStateStatus") or "").upper(),
                check_runs_total=0,
                check_runs_excluded=0,
                statuses_total=0,
                errors=(skip_reason,),
                check_run_rows=(),
                status_rows=(),
            )
            summary_md = format_summary_markdown(result, verdict_override="SKIP")
            print(summary_md)
            if args.summary_file:
                with Path(args.summary_file).open("a", encoding="utf-8") as handle:
                    handle.write(summary_md + "\n")
            if args.github_output:
                write_github_outputs(
                    Path(args.github_output),
                    result,
                    should_merge=False,
                    skip_reason=skip_reason,
                )
            return 0

        head_sha = str(pr.get("headRefOid") or "")
        check_runs = fetch_check_runs(repo=args.repo, head_sha=head_sha) if head_sha else []
        statuses = fetch_commit_statuses(repo=args.repo, head_sha=head_sha) if head_sha else []
        result = evaluate_pr_health(
            pr=pr,
            check_runs=check_runs,
            statuses=statuses,
            expected_branch="" if is_workflow_run else args.branch.strip(),
            expected_head_sha=args.head_sha.strip() if is_workflow_run else "",
            base_branch=args.base_branch,
            current_run_id=args.current_run_id.strip() or os.environ.get("GITHUB_RUN_ID"),
            enforce_eligibility=is_workflow_run,
        )
    except CheckError as exc:
        print(f"::error::{exc}", file=sys.stderr)
        if args.summary_file:
            with Path(args.summary_file).open("a", encoding="utf-8") as handle:
                handle.write(f"### PR & CI Health Check: FAIL\n\n- {exc}\n\n")
        return 1

    verdict_override = "SKIP" if (is_workflow_run and not result.ok) else ""
    summary_md = format_summary_markdown(result, verdict_override=verdict_override)
    print(summary_md)
    if args.summary_file:
        with Path(args.summary_file).open("a", encoding="utf-8") as handle:
            handle.write(summary_md + "\n")

    if not result.ok:
        if is_workflow_run:
            skip_reason = "; ".join(result.errors)
            if args.github_output:
                write_github_outputs(
                    Path(args.github_output),
                    result,
                    should_merge=False,
                    skip_reason=skip_reason,
                )
            return 0
        for err in result.errors:
            print(f"::error::{err}", file=sys.stderr)
        return 1

    if args.github_output:
        write_github_outputs(
            Path(args.github_output),
            result,
            should_merge=True,
            skip_reason="",
        )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
