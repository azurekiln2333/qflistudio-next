#!/usr/bin/env python3
"""Capture the exact launched simulator process if VM discovery stalls.

Optional diagnostics only. The calling shell preserves flutter test's status.
No attachment, signal, launch, or retry is sent to the application process.
"""

import argparse
import os
from pathlib import Path
import re
import signal
import subprocess
import time


def capture(output, command, timeout=10):
    with output.open("a", encoding="utf-8") as stream:
        stream.write(f"\n== {command!r} ==\n")
        stream.flush()
        process = None
        previous_handler = signal.getsignal(signal.SIGTERM)
        def terminate(signum, frame):
            raise SystemExit(0)
        signal.signal(signal.SIGTERM, terminate)
        try:
            process = subprocess.Popen(
                command, stdout=stream, stderr=subprocess.STDOUT,
                start_new_session=True,
            )
            process.wait(timeout=timeout)
        except (OSError, subprocess.TimeoutExpired) as error:
            stream.write(f"diagnostic unavailable: {error}\n")
        finally:
            if process is not None and process.poll() is None:
                try:
                    os.killpg(process.pid, signal.SIGKILL)
                except ProcessLookupError:
                    pass
                process.wait()
            signal.signal(signal.SIGTERM, previous_handler)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("log", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    if (os.environ.get("GITHUB_ACTIONS") != "true"
            or os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted"):
        raise SystemExit("Diagnostics require a GitHub-hosted runner")
    deadline = time.monotonic() + 18 * 60
    waiting_since = None
    pid = None
    offset = 0
    carry = ""
    while time.monotonic() < deadline:
        if args.log.exists():
            with args.log.open("r", encoding="utf-8", errors="replace") as stream:
                stream.seek(offset)
                chunk = stream.read(256 * 1024)
                offset = stream.tell()
            lines = (carry + chunk).split("\n")
            carry = lines.pop()[-8192:]
            for line in lines:
                match = re.search(r"com\.example\.qfliGitExample: (\d+)\s*$", line)
                if match:
                    pid = match[1]
                if "VM Service URL on device:" in line or "[qfli-git-flow]" in line:
                    return
                if "Waiting for VM Service port to be available" in line:
                    waiting_since = waiting_since or time.monotonic()
        if pid and waiting_since and time.monotonic() - waiting_since >= 60:
            capture(args.output, ["ps", "-p", pid, "-ww", "-o", "pid=,comm=,args="])
            capture(args.output, ["lsof", "-nP", "-a", "-p", pid, "-iTCP", "-sTCP:LISTEN"])
            capture(args.output, ["sample", pid, "3", "1"])
            return
        time.sleep(1)


if __name__ == "__main__":
    main()
