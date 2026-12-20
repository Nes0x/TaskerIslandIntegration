"""Plan the Android version and select only a matching, tested merge artifact."""
import json
import os
from pathlib import Path
import re
import subprocess


def api(path):
    endpoint = f"repos/{os.environ['GITHUB_REPOSITORY']}/{path}"
    return json.loads(subprocess.check_output(["gh", "api", endpoint]))


def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()


def version_inputs(source, tasker, configured):
    version = re.search(r'^\s*versionName = "([0-9][0-9A-Za-z.-]*)"', source, re.M)[1]
    field = "val releaseCode" if tasker else "versionCode"
    floor = int(re.search(rf"^\s*{field} = (\d+)\s*$", source, re.M)[1])
    code = max(floor, int(configured or 1)) if tasker else floor
    if not 0 < code <= 2100000000:
        raise ValueError("Invalid Android version code.")
    return version, code


def numeric(version):
    if not re.fullmatch(r"\d+(?:\.\d+)*", version):
        raise ValueError("Stable releases require a numeric version name.")
    parts = list(map(int, version.split(".")))
    while parts and not parts[-1]:
        parts.pop()
    return parts


def check_version(tasker, mode, version, code, tags):
    if mode == "stable":
        current = numeric(version)
        if tasker and any(current <= numeric(tag[1:]) for tag in tags
                          if re.fullmatch(r"v\d+(?:\.\d+)*", tag)):
            raise ValueError("Increase the Tasker version before publishing a stable update.")
    pattern = r"v[0-9.]+(?:-build\.\d+)?" if tasker else r"fork-v[0-9][0-9A-Za-z.-]*-build\.\d+"
    for tag in tags:
        if not re.fullmatch(pattern, tag):
            continue
        source = git("show", f"refs/tags/{tag}:app/build.gradle.kts")
        previous = re.search(r"^\s*(?:val releaseCode|versionCode) = (\d+)\s*$", source, re.M)
        if not previous:
            raise ValueError(f"Cannot verify the Android version code at {tag}.")
        minimum = int(previous[1])
        if tasker and mode == "stable" and "-build." not in tag:
            minimum += 1
        if code < minimum:
            raise ValueError(f"Android version code must be at least {minimum} after {tag}.")


def verified_artifact(run, tree, code, required, request):
    base = f"actions/runs/{run['id']}"
    jobs = request(base + "/jobs")["jobs"]
    passed = {job["name"] for job in jobs if job["conclusion"] == "success"}
    if not required <= passed:
        return None
    name = f"verified-apk-{tree}-{code}"
    artifacts = request(base + "/artifacts")["artifacts"]
    matches = [a for a in artifacts if a["name"] == name and not a["expired"]]
    if len(matches) != 1:
        return None
    artifact = matches[0]
    digest = artifact.get("digest") or ""
    if not re.fullmatch(r"sha256:[a-f0-9]{64}", digest):
        return None
    return run["run_number"], artifact["id"], digest[7:]


def eligible(run, repo, event, head, minimum):
    return (run["event"] == event and run["head_sha"] == head
            and (run.get("head_repository") or {}).get("full_name") == repo
            and run["conclusion"] == "success" and run["run_number"] > minimum)


def candidate(repo, parents, tree, code, minimum, request=api):
    if len(parents) != 2:
        return None
    tasker = repo == "Nes0x/TaskerIslandIntegration"
    workflow = "android-release.yml" if tasker else "fork-release.yml"
    head = parents[1]
    runs = request(f"actions/workflows/{workflow}/runs?event=pull_request&head_sha={head}")["workflow_runs"]
    if not runs:
        return None
    run = max(runs, key=lambda r: r["run_number"])
    if not eligible(run, repo, "pull_request", head, minimum):
        return None
    required = {"release", "debug", "emulator"}
    if tasker:
        required.add("PR CI gate")
    return verified_artifact(run, tree, code, required, request)


def main_candidate(repo, head, tree, code, minimum, request=api):
    # A previous Build on the exact trusted main commit may have done the full
    # fallback build. It is not reusable if it only repackaged another run.
    endpoint = "actions/workflows/android-release.yml/runs"
    runs = request(f"{endpoint}?branch=main&event=workflow_dispatch&status=success&head_sha={head}")["workflow_runs"]
    for run in sorted(runs, key=lambda item: item["run_number"], reverse=True):
        if (eligible(run, repo, "workflow_dispatch", head, minimum)
                and run.get("head_branch") == "main"
                and (run.get("display_title") or "").startswith("Android · build · ")):
            result = verified_artifact(run, tree, code, {"plan", "release", "debug", "emulator"}, request)
            if result:
                return result
    return None


def main():
    repo = os.environ["GITHUB_REPOSITORY"]
    tasker = repo == "Nes0x/TaskerIslandIntegration"
    mode = os.environ["MODE"]
    version, code = version_inputs(Path("app/build.gradle.kts").read_text(), tasker,
                                   os.environ.get("VERSION_CODE"))
    outputs = dict(version=version, code=code, number=int(os.environ["GITHUB_RUN_NUMBER"]))
    if os.environ["GITHUB_EVENT_NAME"] == "workflow_dispatch":
        tags = git("tag", "--list", "v*" if tasker else "fork-v*").splitlines()
        check_version(tasker, mode, version, code, tags)
        minimum = max((int(m[1]) for tag in tags if (m := re.search(r"-build\.(\d+)$", tag))), default=0)
        if outputs["number"] <= minimum:
            raise ValueError("Use a new workflow run to advance the build number.")
        parents = git("show", "-s", "--format=%P", "HEAD").split()
        tree = git("rev-parse", "HEAD^{tree}")
        result = candidate(repo, parents, tree, code, minimum)
        source = "PR"
        if not result and tasker:
            result = main_candidate(repo, os.environ["GITHUB_SHA"], tree, code, minimum)
            source = "main"
        if result:
            outputs.update(zip(("number", "artifact", "digest"), result))
            print(f"Reusing tested {source} build {result[0]}.")
        else:
            print("No matching verified APK. Build and test main.")
    with open(os.environ["GITHUB_OUTPUT"], "a") as out:
        for key, value in outputs.items():
            print(f"{key}={value}", file=out)
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as out:
        print(f"Version {version} · Android code {code} · APK build {outputs['number']}", file=out)


if __name__ == "__main__":
    main()
