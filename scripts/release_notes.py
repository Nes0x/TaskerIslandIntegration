"""Validate and render the current version's curated, user-facing release notes."""
import argparse
import os
from pathlib import Path
import re
import subprocess

ROOT = Path(__file__).resolve().parents[1]
SECTIONS = (
    "New Features",
    "Improvements",
    "Bug Fixes",
    "Performance",
    "Breaking Changes",
)
RELEASE_TAG = re.compile(r"v[0-9][0-9A-Za-z.-]*")


def git(*args):
    return subprocess.check_output(
        ["git", *args], cwd=ROOT, text=True, stderr=subprocess.DEVNULL
    ).strip()


def current_version():
    gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
    match = re.search(r'^\s*versionName = "([^"]+)"', gradle, re.M)
    if not match:
        raise ValueError("Could not read versionName from app/build.gradle.kts")
    return match.group(1)


def extract_notes(changelog, version):
    lines = changelog.splitlines()
    start = next((index for index, line in enumerate(lines)
                  if line == f"## {version}"), None)
    if start is None:
        raise ValueError(f"CHANGELOG.md must contain a '## {version}' entry")

    end = next((index for index in range(start + 1, len(lines))
                if lines[index].startswith("## ")), len(lines))
    sections = []
    current_title = None
    current_bullets = []
    seen_bullets = set()

    def finish_section():
        if current_title is None:
            return
        if not current_bullets:
            raise ValueError(f"Empty release-note section: {current_title}")
        sections.append((current_title, list(current_bullets)))

    for line in lines[start + 1:end]:
        if not line.strip():
            continue
        if line.startswith("### "):
            finish_section()
            current_title = line[4:]
            if current_title not in SECTIONS:
                raise ValueError(f"Unsupported release-note section: {current_title}")
            if any(title == current_title for title, _ in sections):
                raise ValueError(f"Duplicate release-note section: {current_title}")
            current_bullets = []
            continue
        if current_title is None or not line.startswith("- "):
            raise ValueError("Release notes must use non-empty bullets under supported sections")
        bullet = line[2:].strip()
        normalized = " ".join(bullet.casefold().split())
        if not bullet:
            raise ValueError("Release-note bullets must not be empty")
        if normalized in seen_bullets:
            raise ValueError(f"Duplicate release-note bullet: {bullet}")
        seen_bullets.add(normalized)
        current_bullets.append("- " + bullet)
    finish_section()
    if not sections:
        raise ValueError(f"CHANGELOG.md has no release notes for {version}")
    order = [SECTIONS.index(title) for title, _ in sections]
    if order != sorted(order):
        raise ValueError("Release-note sections must follow the documented order")

    return "\n\n".join(
        f"## {title}\n\n" + "\n".join(bullets)
        for title, bullets in sections
    )


def render_notes(changelog, version, mode, head, previous_beta=None):
    if mode != "build" and previous_beta and previous_beta[1] == head:
        if mode == "stable":
            return (f"No additional user-facing changes since beta release "
                    f"`{previous_beta[0]}`.")
        return f"No user-facing changes since beta release `{previous_beta[0]}`."
    return extract_notes(changelog, version)


def find_tag(pattern, head):
    try:
        tag = git("describe", "--tags", "--first-parent", "--match", pattern,
                  "--abbrev=0", head)
    except subprocess.CalledProcessError:
        return None
    if not RELEASE_TAG.fullmatch(tag):
        return None
    return tag


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mode", choices=("build", "draft", "prerelease", "stable"),
                        default=os.environ.get("RELEASE_MODE", "build"))
    args = parser.parse_args()

    version = current_version()
    head = git("rev-parse", "HEAD")
    previous_beta_tag = find_tag(f"v{version}-build.*", head)
    previous_beta = None
    if previous_beta_tag:
        previous_beta = (previous_beta_tag,
                         git("rev-parse", f"{previous_beta_tag}^{{commit}}"))

    changelog = (ROOT / "CHANGELOG.md").read_text(encoding="utf-8")
    body = render_notes(changelog, version, args.mode, head, previous_beta)
    print(body)

    previous_release = find_tag("v*", head)
    if previous_release and not (previous_beta and previous_beta[1] == head):
        repository = os.environ.get(
            "GITHUB_REPOSITORY", "Nes0x/TaskerIslandIntegration"
        )
        print(f"\n\n[Full comparison](https://github.com/{repository}/compare/"
              f"{previous_release}...{head})")


if __name__ == "__main__":
    main()
