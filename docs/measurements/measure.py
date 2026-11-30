#!/usr/bin/env python3
"""Times AdocFoundry's own docs through the plugin, Antora and Antora Assembler (WP 7).

Run from anywhere: python3 measure.py <workspace> [--cold N] [--warm N] [--setup]

See README.md beside this file for the workspace.

Cold: no Gradle daemon, no build outputs, no cache derived from the content (AdocFoundry's
diagram cache). Downloads (the CLI, Node.js, npm packages, the UI bundle) are one-time setup,
already in place, and timed separately by --setup.
Warm: the daemon is up and the previous run's outputs are there, but the timed task is made to
run (the plugin's tasks with --rerun; Antora's task runs every time).
"""

import json
import os
import platform
import re
import shutil
import statistics
import subprocess
import sys
import time
from pathlib import Path

WS = Path(sys.argv[1]).resolve()
COLD = int(sys.argv[sys.argv.index("--cold") + 1]) if "--cold" in sys.argv else 3
WARM = int(sys.argv[sys.argv.index("--warm") + 1]) if "--warm" in sys.argv else 5
GRADLE = ["gradle25w", "--console=plain"]
ASSEMBLY = WS / "build/assembler/pdf/adocfoundry/_exports"


def run(cmd, stdin=None):
    start = time.perf_counter()
    proc = subprocess.run(cmd, cwd=WS, stdin=stdin, capture_output=True, text=True)
    elapsed = time.perf_counter() - start
    if proc.returncode != 0:
        sys.exit(f"{cmd} exited {proc.returncode}\n{proc.stdout[-3000:]}\n{proc.stderr[-3000:]}")
    return elapsed, proc.stdout + proc.stderr


def stop_daemon():
    subprocess.run(GRADLE + ["--stop"], cwd=WS, capture_output=True)


def remove(*paths):
    for p in paths:
        shutil.rmtree(WS / p, ignore_errors=True)


def executed(task):
    def check(out):
        if f"> Task :{task}\n" not in out and not re.search(rf"> Task :{task}$", out, re.M):
            sys.exit(f":{task} did not execute\n{out[-3000:]}")
    return check


def pdf_pages(expected):
    def check(out):
        m = re.search(r"\((\d+) pages\)", out)
        if not m or int(m.group(1)) != expected:
            sys.exit(f"expected {expected} pages\n{out[-3000:]}")
    return check


def fresh(path):
    def check(_out, started):
        p = WS / path
        if not p.exists() or p.stat().st_mtime < started:
            sys.exit(f"{path} was not written")
    return check


ROWS = {
    "plugin-check": dict(
        cmd=GRADLE + ["adocfoundryCheck"], warm=GRADLE + ["adocfoundryCheck", "--rerun"],
        clean=["build/reports", ".cache/adocfoundry"], check=executed("adocfoundryCheck"),
        output="build/reports/adocfoundry/check.json"),
    "plugin-check-up-to-date": dict(
        cmd=None, warm=GRADLE + ["adocfoundryCheck"], clean=[],
        check=lambda out: None if ":adocfoundryCheck UP-TO-DATE" in out else sys.exit("not up to date"),
        output=None),
    "antora-site": dict(
        cmd=GRADLE + ["antora"], warm=GRADLE + ["antora"], clean=["build/site"],
        check=executed("antora"), output="build/site/adocfoundry/index.html"),
    "plugin-pdf": dict(
        cmd=GRADLE + ["adocfoundryPdfDocs"], warm=GRADLE + ["adocfoundryPdfDocs", "--rerun"],
        clean=["build/adocfoundry", ".cache/adocfoundry"],
        check=lambda out: (executed("adocfoundryPdfDocs")(out), pdf_pages(588)(out)),
        output="build/adocfoundry/pdf/docs.pdf"),
    "plugin-pdf-up-to-date": dict(
        cmd=None, warm=GRADLE + ["adocfoundryPdfDocs"], clean=[],
        check=lambda out: None if ":adocfoundryPdfDocs UP-TO-DATE" in out else sys.exit("not up to date"),
        output=None),
    "antora-assembler-pdf": dict(
        cmd=GRADLE + ["antora", "-Pplaybook=antora-playbook-pdf.yml"],
        warm=GRADLE + ["antora", "-Pplaybook=antora-playbook-pdf.yml"],
        clean=["build/site", "build/assembler"], check=executed("antora"),
        output="build/assembler/pdf/adocfoundry/_exports/index.pdf"),
}


def asciidoctor_pdf_command():
    """The command Assembler ran, from its log at level debug, with ` -` added (stdin)."""
    return (WS.parent / "asciidoctor-pdf-command.txt").read_text().strip()


def time_row(name, spec, cold, warm):
    results = {"cold": [], "warm": []}
    for _ in range(cold if spec["cmd"] else 0):
        stop_daemon()
        remove(*spec["clean"])
        started = time.time()
        elapsed, out = run(spec["cmd"])
        spec["check"](out)
        if spec["output"]:
            fresh(spec["output"])(out, started)
        results["cold"].append(elapsed)
        print(f"{name} cold {elapsed:.2f}s", flush=True)
    if not results["cold"]:
        run(spec["warm"])  # prime the daemon and the outputs
    for _ in range(warm):
        started = time.time()
        elapsed, out = run(spec["warm"])
        spec["check"](out)
        if spec["output"]:
            fresh(spec["output"])(out, started)
        results["warm"].append(elapsed)
        print(f"{name} warm {elapsed:.2f}s", flush=True)
    return results


def time_asciidoctor_pdf(runs):
    source = ASSEMBLY / "index.adoc"
    command = asciidoctor_pdf_command()
    out = ASSEMBLY / "index.pdf"
    times = []
    for _ in range(runs):
        started = time.time()
        with open(source) as stdin:
            start = time.perf_counter()
            proc = subprocess.run(command, shell=True, cwd=WS, stdin=stdin, capture_output=True, text=True)
            elapsed = time.perf_counter() - start
        if proc.returncode != 0 or out.stat().st_mtime < started:
            sys.exit(f"asciidoctor-pdf failed\n{proc.stderr[-3000:]}")
        times.append(elapsed)
        print(f"asciidoctor-pdf alone {elapsed:.2f}s", flush=True)
    return {"cold": [], "warm": times}


def time_setup():
    """One run each of the one-time downloads, with the daemon already up."""
    results = {}
    cli_cache = Path.home() / ".gradle/caches/adocfoundry/0.17.0"
    shutil.rmtree(cli_cache, ignore_errors=True)
    remove("build/reports")
    elapsed, out = run(GRADLE + ["adocfoundryCheck"])
    if "Downloading adocfoundry-cli 0.17.0" not in out:
        sys.exit("the CLI was not downloaded")
    results["plugin-check-first-download"] = elapsed
    remove(".gradle/nodejs", ".gradle/npm", ".cache/antora", "build/site")
    elapsed, _ = run(GRADLE + ["antora"])
    results["antora-site-first-install"] = elapsed
    return results


def versions():
    def out(cmd):
        try:
            return subprocess.run(cmd, cwd=WS, capture_output=True, text=True, shell=isinstance(cmd, str)).stdout.strip()
        except OSError:
            return "?"
    return {
        "machine": out("sysctl -n machdep.cpu.brand_string") + ", " + str(int(out("sysctl -n hw.memsize")) // 2**30) + " GB",
        "os": f"macOS {platform.mac_ver()[0]}",
        "gradle": re.search(r"Gradle (\S+)", out(GRADLE + ["--version"])).group(1),
        "java": re.search(r"Launcher JVM:\s+(.+)", out(GRADLE + ["--version"])).group(1),
        "asciidoctor-pdf": out("asciidoctor-pdf --version").splitlines()[0],
        "ruby": out("ruby --version"),
        "node": out([str(next((WS / ".gradle/nodejs").glob("*/bin/node"))), "--version"]),
        "docs": out("git log --reverse --format=%s").splitlines()[0],
    }


def summary(times):
    if not times:
        return None
    return {"median": round(statistics.median(times), 2), "min": round(min(times), 2),
            "max": round(max(times), 2), "runs": len(times)}


def main():
    report = {"versions": versions(), "rows": {}}
    for name, spec in ROWS.items():
        r = time_row(name, spec, COLD, WARM)
        report["rows"][name] = {k: summary(v) for k, v in r.items()}
    r = time_asciidoctor_pdf(WARM)
    report["rows"]["asciidoctor-pdf-alone"] = {k: summary(v) for k, v in r.items()}
    if "--setup" in sys.argv:
        report["setup"] = {k: round(v, 2) for k, v in time_setup().items()}
    print(json.dumps(report, indent=2))
    (WS.parent / "results.json").write_text(json.dumps(report, indent=2))


main()
