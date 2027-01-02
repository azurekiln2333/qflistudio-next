"""Unit tests for tool/ci/auto_merge_check.py."""
from __future__ import annotations

from pathlib import Path
import sys
import tempfile
import unittest
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parent))

import auto_merge_check as amc  # noqa: E402

HEAD_SHA = "0123456789abcdef0123456789abcdef01234567"


def make_pr(**overrides):
    base = {
        "number": 42,
        "url": "https://github.com/azurekiln2333/qflistudio-next/pull/42",
        "title": "feat: example change",
        "state": "OPEN",
        "isDraft": False,
        "baseRefName": "main",
        "headRefName": "feat/example",
        "headRefOid": HEAD_SHA,
        "mergeable": "MERGEABLE",
        "mergeStateStatus": "CLEAN",
    }
    base.update(overrides)
    return base


def make_check_run(
    name: str = "Verify app with OHOS Flutter",
    *,
    run_id: int = 100,
    status: str = "completed",
    conclusion: str | None = "success",
    app_id: int = 15368,
    details_url: str = "https://github.com/azurekiln2333/qflistudio-next/actions/runs/9001/job/1",
):
    return {
        "id": run_id,
        "name": name,
        "status": status,
        "conclusion": conclusion,
        "app": {"id": app_id},
        "details_url": details_url,
        "html_url": details_url,
    }


class ResolvePrTests(unittest.TestCase):
    def test_requires_pr_number_or_branch(self) -> None:
        with self.assertRaises(amc.CheckError) as raised:
            amc.resolve_pr_number(
                pr_number_raw="",
                branch_raw="   ",
                repo="azurekiln2333/qflistudio-next",
            )
        self.assertIn("At least one", str(raised.exception))

    def test_rejects_non_numeric_pr_number(self) -> None:
        with self.assertRaises(amc.CheckError):
            amc.parse_pr_number("abc")
        with self.assertRaises(amc.CheckError):
            amc.parse_pr_number("0")

    def test_parses_pr_number_with_optional_hash(self) -> None:
        self.assertEqual(amc.parse_pr_number(" 123 "), 123)
        self.assertEqual(amc.parse_pr_number("#45"), 45)

    def test_resolves_by_pr_number_without_listing(self) -> None:
        called = False

        def fake_gh(_args):
            nonlocal called
            called = True
            return []

        num = amc.resolve_pr_number(
            pr_number_raw="42",
            branch_raw="",
            repo="azurekiln2333/qflistudio-next",
            gh_json=fake_gh,
        )
        self.assertEqual(num, 42)
        self.assertFalse(called)

    def test_resolves_by_branch_single_open_pr(self) -> None:
        def fake_gh(args):
            self.assertIn("--head", args)
            self.assertIn("feat/example", args)
            return [{"number": 77, "url": "https://example/77"}]

        num = amc.resolve_pr_number(
            pr_number_raw="",
            branch_raw="feat/example",
            repo="azurekiln2333/qflistudio-next",
            gh_json=fake_gh,
        )
        self.assertEqual(num, 77)

    def test_resolves_by_branch_fails_when_none_or_multiple(self) -> None:
        with self.assertRaises(amc.CheckError) as none_err:
            amc.resolve_pr_number(
                pr_number_raw="",
                branch_raw="feat/missing",
                repo="azurekiln2333/qflistudio-next",
                gh_json=lambda _args: [],
            )
        self.assertIn("No open pull request", str(none_err.exception))

        with self.assertRaises(amc.CheckError) as multi_err:
            amc.resolve_pr_number(
                pr_number_raw="",
                branch_raw="feat/dup",
                repo="azurekiln2333/qflistudio-next",
                gh_json=lambda _args: [{"number": 1}, {"number": 2}],
            )
        self.assertIn("Multiple open pull requests", str(multi_err.exception))


class FetchPrDetailsTests(unittest.TestCase):
    def test_retries_while_mergeable_is_unknown(self) -> None:
        responses = [
            make_pr(mergeable="UNKNOWN", mergeStateStatus="UNKNOWN"),
            make_pr(mergeable="MERGEABLE", mergeStateStatus="CLEAN"),
        ]
        sleeps: list[float] = []

        data = amc.fetch_pr_details(
            repo="azurekiln2333/qflistudio-next",
            pr_number=42,
            gh_json=lambda _args: responses.pop(0),
            max_attempts=3,
            retry_delay_seconds=1.5,
            sleep_fn=sleeps.append,
        )
        self.assertEqual(data["mergeable"], "MERGEABLE")
        self.assertEqual(sleeps, [1.5])


class EvaluatePrHealthTests(unittest.TestCase):
    def test_clean_pr_with_passing_checks_and_empty_statuses_passes(self) -> None:
        result = amc.evaluate_pr_health(
            pr=make_pr(),
            check_runs=[
                make_check_run("Build A", conclusion="success"),
                make_check_run("Build B", run_id=101, conclusion="skipped"),
                make_check_run("Build C", run_id=102, conclusion="neutral"),
            ],
            statuses=[],
            expected_branch="feat/example",
        )
        self.assertTrue(result.ok)
        self.assertEqual(result.check_runs_total, 3)
        self.assertEqual(result.statuses_total, 0)

    def test_rejects_closed_draft_wrong_base_and_branch_mismatch(self) -> None:
        result = amc.evaluate_pr_health(
            pr=make_pr(state="MERGED", isDraft=True, baseRefName="develop", headRefName="other"),
            check_runs=[make_check_run()],
            statuses=[],
            expected_branch="feat/example",
        )
        self.assertFalse(result.ok)
        joined = "\n".join(result.errors)
        self.assertIn("not OPEN", joined)
        self.assertIn("draft", joined)
        self.assertIn("targets 'develop'", joined)
        self.assertIn("does not match requested branch", joined)

    def test_rejects_conflicting_dirty_blocked_and_behind_states(self) -> None:
        for bad_state in ("DIRTY", "BLOCKED", "BEHIND", "DRAFT", "UNKNOWN"):
            result = amc.evaluate_pr_health(
                pr=make_pr(mergeStateStatus=bad_state),
                check_runs=[make_check_run()],
                statuses=[],
            )
            self.assertFalse(result.ok, f"Expected {bad_state} to fail")

        conflicting = amc.evaluate_pr_health(
            pr=make_pr(mergeable="CONFLICTING", mergeStateStatus="DIRTY"),
            check_runs=[make_check_run()],
            statuses=[],
        )
        self.assertFalse(conflicting.ok)
        self.assertIn("not mergeable", "\n".join(conflicting.errors))

    def test_allows_has_hooks_and_unstable_when_all_checks_pass(self) -> None:
        for state in ("CLEAN", "HAS_HOOKS", "UNSTABLE"):
            result = amc.evaluate_pr_health(
                pr=make_pr(mergeStateStatus=state),
                check_runs=[make_check_run()],
                statuses=[{"context": "ci/external", "state": "success"}],
            )
            self.assertTrue(result.ok, f"Expected {state} with green checks to pass")

    def test_fails_when_no_completed_check_runs(self) -> None:
        result = amc.evaluate_pr_health(
            pr=make_pr(),
            check_runs=[],
            statuses=[],
        )
        self.assertFalse(result.ok)
        self.assertIn("No completed check runs", "\n".join(result.errors))

    def test_excludes_own_workflow_run_and_still_requires_other_completed_run(self) -> None:
        own_run = make_check_run(
            "Auto-merge and package",
            run_id=500,
            status="in_progress",
            conclusion=None,
            details_url="https://github.com/azurekiln2333/qflistudio-next/actions/runs/77777/job/99",
        )
        other_run = make_check_run("Verify app", run_id=400, status="completed", conclusion="success")

        passing = amc.evaluate_pr_health(
            pr=make_pr(),
            check_runs=[own_run, other_run],
            statuses=[],
            current_run_id="77777",
        )
        self.assertTrue(passing.ok)
        self.assertEqual(passing.check_runs_excluded, 1)
        self.assertEqual(passing.check_runs_total, 1)

        only_self = amc.evaluate_pr_health(
            pr=make_pr(),
            check_runs=[own_run],
            statuses=[],
            current_run_id="77777",
        )
        self.assertFalse(only_self.ok)
        self.assertIn("No completed check runs", "\n".join(only_self.errors))

    def test_fails_on_in_progress_or_failed_check_runs(self) -> None:
        result = amc.evaluate_pr_health(
            pr=make_pr(),
            check_runs=[
                make_check_run("Queued job", run_id=1, status="queued", conclusion=None),
                make_check_run("Running job", run_id=2, status="in_progress", conclusion=None),
                make_check_run("Failed job", run_id=3, status="completed", conclusion="failure"),
                make_check_run("Cancelled job", run_id=4, status="completed", conclusion="cancelled"),
            ],
            statuses=[],
        )
        self.assertFalse(result.ok)
        joined = "\n".join(result.errors)
        self.assertIn("Queued job", joined)
        self.assertIn("Running job", joined)
        self.assertIn("Failed job", joined)
        self.assertIn("Cancelled job", joined)

    def test_deduplicates_retried_check_runs_by_highest_id(self) -> None:
        old_failed = make_check_run("Verify app", run_id=10, conclusion="failure")
        new_passed = make_check_run("Verify app", run_id=20, conclusion="success")
        result = amc.evaluate_pr_health(
            pr=make_pr(),
            check_runs=[old_failed, new_passed],
            statuses=[],
        )
        self.assertTrue(result.ok)
        self.assertEqual(result.check_runs_total, 1)

    def test_fails_on_non_success_legacy_commit_status(self) -> None:
        for bad_state in ("pending", "failure", "error"):
            result = amc.evaluate_pr_health(
                pr=make_pr(),
                check_runs=[make_check_run()],
                statuses=[{"context": "legacy/ci", "state": bad_state}],
            )
            self.assertFalse(result.ok)
            self.assertIn(bad_state, "\n".join(result.errors))


class PaginationAndCliTests(unittest.TestCase):
    def test_fetch_check_runs_paginates(self) -> None:
        page1 = [make_check_run(f"job-{i}", run_id=i) for i in range(100)]
        page2 = [make_check_run("job-100", run_id=100)]

        def fake_gh(args):
            if args[1].endswith("&page=1"):
                return {"total_count": 101, "check_runs": page1}
            if args[1].endswith("&page=2"):
                return {"total_count": 101, "check_runs": page2}
            raise AssertionError(f"Unexpected page request: {args}")

        runs = amc.fetch_check_runs(repo="owner/repo", head_sha=HEAD_SHA, gh_json=fake_gh)
        self.assertEqual(len(runs), 101)

    def test_cli_writes_outputs_and_summary_on_success(self) -> None:
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            out_file = root / "github_output.txt"
            summary_file = root / "summary.md"

            with mock.patch.object(amc, "resolve_pr_number", return_value=42), mock.patch.object(
                amc, "fetch_pr_details", return_value=make_pr()
            ), mock.patch.object(
                amc, "fetch_check_runs", return_value=[make_check_run()]
            ), mock.patch.object(
                amc, "fetch_commit_statuses", return_value=[]
            ):
                rc = amc.main(
                    [
                        "--repo",
                        "azurekiln2333/qflistudio-next",
                        "--pr-number",
                        "42",
                        "--github-output",
                        str(out_file),
                        "--summary-file",
                        str(summary_file),
                    ]
                )

            self.assertEqual(rc, 0)
            out_text = out_file.read_text(encoding="utf-8")
            self.assertIn("pr_number=42\n", out_text)
            self.assertIn(f"head_sha={HEAD_SHA}\n", out_text)
            summary_text = summary_file.read_text(encoding="utf-8")
            self.assertIn("PR & CI Health Check: PASS", summary_text)

    def test_cli_exits_nonzero_and_writes_summary_on_failure(self) -> None:
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            out_file = root / "github_output.txt"
            summary_file = root / "summary.md"

            with mock.patch.object(amc, "resolve_pr_number", return_value=42), mock.patch.object(
                amc, "fetch_pr_details", return_value=make_pr(isDraft=True)
            ), mock.patch.object(
                amc, "fetch_check_runs", return_value=[make_check_run()]
            ), mock.patch.object(
                amc, "fetch_commit_statuses", return_value=[]
            ):
                rc = amc.main(
                    [
                        "--repo",
                        "azurekiln2333/qflistudio-next",
                        "--pr-number",
                        "42",
                        "--github-output",
                        str(out_file),
                        "--summary-file",
                        str(summary_file),
                    ]
                )

            self.assertEqual(rc, 1)
            self.assertFalse(out_file.exists())
            summary_text = summary_file.read_text(encoding="utf-8")
            self.assertIn("PR & CI Health Check: FAIL", summary_text)
            self.assertIn("draft", summary_text)


class WorkflowRunResolutionTests(unittest.TestCase):
    def test_parses_workflow_run_prs_json_variants(self) -> None:
        self.assertEqual(amc.parse_workflow_run_prs_json(""), [])
        self.assertEqual(amc.parse_workflow_run_prs_json("null"), [])
        self.assertEqual(amc.parse_workflow_run_prs_json("[]"), [])
        parsed = amc.parse_workflow_run_prs_json('[{"number": 12}]')
        self.assertEqual(parsed, [{"number": 12}])

    def test_resolves_from_workflow_run_pull_requests_payload(self) -> None:
        called = False

        def fake_gh(_args):
            nonlocal called
            called = True
            return []

        pr_num = amc.resolve_pr_for_workflow_run(
            workflow_run_prs=[
                {"number": 10, "base": {"ref": "develop"}, "head": {"sha": HEAD_SHA}},
                {"number": 42, "base": {"ref": "main"}, "head": {"sha": HEAD_SHA}},
            ],
            head_sha=HEAD_SHA,
            branch="stitch/feature",
            repo="azurekiln2333/qflistudio-next",
            gh_json=fake_gh,
        )
        self.assertEqual(pr_num, 42)
        self.assertFalse(called)

    def test_falls_back_to_commits_pulls_api_when_event_prs_empty(self) -> None:
        def fake_gh(args):
            self.assertEqual(args[0], "api")
            self.assertIn(f"commits/{HEAD_SHA}/pulls", args[1])
            return [
                {
                    "number": 55,
                    "state": "open",
                    "base": {"ref": "main"},
                    "head": {"sha": HEAD_SHA},
                }
            ]

        pr_num = amc.resolve_pr_for_workflow_run(
            workflow_run_prs=[],
            head_sha=HEAD_SHA,
            branch="stitch/feature",
            repo="azurekiln2333/qflistudio-next",
            gh_json=fake_gh,
        )
        self.assertEqual(pr_num, 55)

    def test_falls_back_to_branch_listing_when_commit_lookup_fails_or_empty(self) -> None:
        calls: list[list[str]] = []

        def fake_gh(args):
            calls.append(args)
            if args[0] == "api":
                raise amc.CheckError("404 not found")
            self.assertEqual(args[:2], ["pr", "list"])
            return [
                {
                    "number": 88,
                    "baseRefName": "main",
                    "headRefName": "stitch/fallback",
                    "headRefOid": HEAD_SHA,
                }
            ]

        pr_num = amc.resolve_pr_for_workflow_run(
            workflow_run_prs=[],
            head_sha=HEAD_SHA,
            branch="stitch/fallback",
            repo="azurekiln2333/qflistudio-next",
            gh_json=fake_gh,
        )
        self.assertEqual(pr_num, 88)
        self.assertEqual(len(calls), 2)

    def test_returns_none_when_no_pr_found_or_branch_is_main(self) -> None:
        def fake_gh(args):
            if args[0] == "api":
                return []
            raise AssertionError("Should not query pr list when branch == main")

        pr_num = amc.resolve_pr_for_workflow_run(
            workflow_run_prs=[],
            head_sha=HEAD_SHA,
            branch="main",
            repo="azurekiln2333/qflistudio-next",
            gh_json=fake_gh,
        )
        self.assertIsNone(pr_num)


class EligibilityFilterTests(unittest.TestCase):
    def test_accepts_stitch_bot_authors(self) -> None:
        for author in (
            {"login": "google-labs-stitch[bot]"},
            {"login": "app/google-labs-stitch"},
            {"login": "google-labs-stitch", "is_bot": True},
        ):
            ok, _reason = amc.check_pr_eligibility(
                make_pr(author=author, headRefName="feat/other", labels=[])
            )
            self.assertTrue(ok, f"Expected author {author} to be eligible")

    def test_accepts_stitch_branch_prefix_or_auto_merge_label(self) -> None:
        ok_branch, _ = amc.check_pr_eligibility(
            make_pr(author={"login": "someone"}, headRefName="stitch/fix-1", labels=[])
        )
        self.assertTrue(ok_branch)

        ok_label, _ = amc.check_pr_eligibility(
            make_pr(
                author={"login": "someone"},
                headRefName="feat/manual",
                labels=[{"name": "auto-merge"}],
            )
        )
        self.assertTrue(ok_label)

    def test_rejects_ineligible_pr(self) -> None:
        ok, reason = amc.check_pr_eligibility(
            make_pr(
                author={"login": "human-dev"},
                headRefName="feat/manual",
                labels=[{"name": "enhancement"}],
            )
        )
        self.assertFalse(ok)
        self.assertIn("not eligible", reason)


class WorkflowRunCliTests(unittest.TestCase):
    def test_workflow_run_passes_for_eligible_green_pr(self) -> None:
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            out_file = root / "github_output.txt"
            summary_file = root / "summary.md"

            eligible_pr = make_pr(
                headRefName="stitch/auto-ci",
                author={"login": "google-labs-stitch[bot]"},
                labels=[],
            )
            with mock.patch.object(
                amc, "resolve_pr_for_workflow_run", return_value=42
            ), mock.patch.object(
                amc, "fetch_pr_details", return_value=eligible_pr
            ), mock.patch.object(
                amc, "fetch_check_runs", return_value=[make_check_run()]
            ), mock.patch.object(
                amc, "fetch_commit_statuses", return_value=[]
            ):
                rc = amc.main(
                    [
                        "--repo",
                        "azurekiln2333/qflistudio-next",
                        "--event-name",
                        "workflow_run",
                        "--head-sha",
                        HEAD_SHA,
                        "--branch",
                        "stitch/auto-ci",
                        "--workflow-run-prs-json",
                        "[]",
                        "--github-output",
                        str(out_file),
                        "--summary-file",
                        str(summary_file),
                    ]
                )

            self.assertEqual(rc, 0)
            out_text = out_file.read_text(encoding="utf-8")
            self.assertIn("should_merge=true\n", out_text)
            self.assertIn("pr_number=42\n", out_text)
            self.assertIn("PR & CI Health Check: PASS", summary_file.read_text(encoding="utf-8"))

    def test_workflow_run_skips_cleanly_on_ineligible_pr(self) -> None:
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            out_file = root / "github_output.txt"
            summary_file = root / "summary.md"

            ineligible_pr = make_pr(
                headRefName="feat/human-work",
                author={"login": "human-dev"},
                labels=[],
            )
            with mock.patch.object(
                amc, "resolve_pr_for_workflow_run", return_value=42
            ), mock.patch.object(
                amc, "fetch_pr_details", return_value=ineligible_pr
            ), mock.patch.object(
                amc, "fetch_check_runs", return_value=[make_check_run()]
            ), mock.patch.object(
                amc, "fetch_commit_statuses", return_value=[]
            ):
                rc = amc.main(
                    [
                        "--repo",
                        "azurekiln2333/qflistudio-next",
                        "--event-name",
                        "workflow_run",
                        "--head-sha",
                        HEAD_SHA,
                        "--github-output",
                        str(out_file),
                        "--summary-file",
                        str(summary_file),
                    ]
                )

            self.assertEqual(rc, 0)
            out_text = out_file.read_text(encoding="utf-8")
            self.assertIn("should_merge=false\n", out_text)
            self.assertIn("not eligible", out_text)
            self.assertIn("PR & CI Health Check: SKIP", summary_file.read_text(encoding="utf-8"))

    def test_workflow_run_skips_cleanly_when_other_checks_are_pending(self) -> None:
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            out_file = root / "github_output.txt"
            summary_file = root / "summary.md"

            eligible_pr = make_pr(headRefName="stitch/multi-ci")
            with mock.patch.object(
                amc, "resolve_pr_for_workflow_run", return_value=42
            ), mock.patch.object(
                amc, "fetch_pr_details", return_value=eligible_pr
            ), mock.patch.object(
                amc,
                "fetch_check_runs",
                return_value=[
                    make_check_run("Agent conversation UI", run_id=10, status="completed", conclusion="success"),
                    make_check_run("App installers", run_id=11, status="in_progress", conclusion=None),
                ],
            ), mock.patch.object(
                amc, "fetch_commit_statuses", return_value=[]
            ):
                rc = amc.main(
                    [
                        "--repo",
                        "azurekiln2333/qflistudio-next",
                        "--event-name",
                        "workflow_run",
                        "--head-sha",
                        HEAD_SHA,
                        "--github-output",
                        str(out_file),
                        "--summary-file",
                        str(summary_file),
                    ]
                )

            self.assertEqual(rc, 0)
            out_text = out_file.read_text(encoding="utf-8")
            self.assertIn("should_merge=false\n", out_text)
            self.assertIn("not completed", out_text)
            self.assertIn("PR & CI Health Check: SKIP", summary_file.read_text(encoding="utf-8"))

    def test_workflow_run_skips_idempotently_when_pr_already_merged(self) -> None:
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            out_file = root / "github_output.txt"
            summary_file = root / "summary.md"

            merged_pr = make_pr(state="MERGED", headRefName="stitch/already-done")
            with mock.patch.object(
                amc, "resolve_pr_for_workflow_run", return_value=42
            ), mock.patch.object(
                amc, "fetch_pr_details", return_value=merged_pr
            ), mock.patch.object(
                amc, "fetch_check_runs"
            ) as mock_checks:
                rc = amc.main(
                    [
                        "--repo",
                        "azurekiln2333/qflistudio-next",
                        "--event-name",
                        "workflow_run",
                        "--head-sha",
                        HEAD_SHA,
                        "--github-output",
                        str(out_file),
                        "--summary-file",
                        str(summary_file),
                    ]
                )

            self.assertEqual(rc, 0)
            mock_checks.assert_not_called()
            out_text = out_file.read_text(encoding="utf-8")
            self.assertIn("should_merge=false\n", out_text)
            self.assertIn("already MERGED", out_text)
            self.assertIn("PR & CI Health Check: SKIP", summary_file.read_text(encoding="utf-8"))

    def test_workflow_run_skips_cleanly_on_stale_head_sha_or_missing_pr(self) -> None:
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            out_file = root / "github_output.txt"
            summary_file = root / "summary.md"

            with mock.patch.object(amc, "resolve_pr_for_workflow_run", return_value=None):
                rc = amc.main(
                    [
                        "--repo",
                        "azurekiln2333/qflistudio-next",
                        "--event-name",
                        "workflow_run",
                        "--head-sha",
                        HEAD_SHA,
                        "--branch",
                        "stitch/unknown",
                        "--github-output",
                        str(out_file),
                        "--summary-file",
                        str(summary_file),
                    ]
                )
            self.assertEqual(rc, 0)
            self.assertIn("should_merge=false\n", out_file.read_text(encoding="utf-8"))

            out_file2 = root / "github_output2.txt"
            stale_pr = make_pr(headRefName="stitch/updated", headRefOid="f" * 40)
            with mock.patch.object(
                amc, "resolve_pr_for_workflow_run", return_value=42
            ), mock.patch.object(
                amc, "fetch_pr_details", return_value=stale_pr
            ), mock.patch.object(
                amc, "fetch_check_runs", return_value=[make_check_run()]
            ), mock.patch.object(
                amc, "fetch_commit_statuses", return_value=[]
            ):
                rc2 = amc.main(
                    [
                        "--repo",
                        "azurekiln2333/qflistudio-next",
                        "--event-name",
                        "workflow_run",
                        "--head-sha",
                        HEAD_SHA,
                        "--github-output",
                        str(out_file2),
                    ]
                )
            self.assertEqual(rc2, 0)
            out2_text = out_file2.read_text(encoding="utf-8")
            self.assertIn("should_merge=false\n", out2_text)
            self.assertIn("does not match triggering workflow_run head_sha", out2_text)


if __name__ == "__main__":
    unittest.main()
