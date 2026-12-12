"""Generate a bounded list of first-parent changes for the signed APK."""
import os
import re
from subprocess import check_output


def git(*args):
    return check_output(["git", *args], text=True).strip()


def notes():
    head = git("rev-parse", "HEAD")
    print("## English\n")
    print("Build components in the app or Tasker with live validation and an approximate preview. "
          "Save reusable projects in the shared library, edit lists and exchange JSON files. "
          "Live tests ask for confirmation. Back up your Tasker profiles before updating.\n")
    print("## Polski\n")
    print("Twórz komponenty w aplikacji lub Taskerze z bieżącą walidacją i przybliżonym podglądem. "
          "Zapisuj projekty we wspólnej bibliotece, edytuj listy i wymieniaj pliki JSON. "
          "Test na wyspie wymaga potwierdzenia. Przed aktualizacją wykonaj kopię profili Taskera.\n")
    previous = git("describe", "--tags", "--first-parent", "--match", "v*-build.*",
                   "--abbrev=0", "--always", "HEAD^") if git("rev-list", "--parents", "-1", "HEAD") != head else ""
    if re.fullmatch(r"v[0-9][0-9A-Za-z.-]*-build[.]\d+", previous):
        span = f"{previous}..{head}"
        print(f"## Changes since / Zmiany od {previous}\n")
        repository = os.environ.get("GITHUB_REPOSITORY")
        if repository:
            print(f"[Full comparison / Pełne porównanie](https://github.com/{repository}/compare/{previous}...{head})\n")
    else:
        span = head
        print("## Recent changes / Ostatnie zmiany\n")
    for line in git("log", "--first-parent", "-12", "--format=%h %s", span).splitlines():
        # Keep commit subjects literal, including mentions and Markdown.
        print("- `" + line[:180].replace("`", "'") + "`")


if __name__ == "__main__":
    notes()
