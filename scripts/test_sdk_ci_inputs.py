"""Check the SDK comparison does not hide a different build input."""
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory
import unittest

from sdk_ci_inputs import sdk_inputs_match


class SdkInputsTest(unittest.TestCase):
    def setUp(self):
        temp = TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.git("init", "-q")
        self.git("config", "user.name", "CI Test")
        self.git("config", "user.email", "ci-test@example.invalid")
        for path in ("island-sdk/src.kt", "island-sdk-compose/ui.kt", "gradle/libs.versions.toml"):
            self.write(path, "pinned")
        self.pin = self.commit()

    def git(self, *args):
        return subprocess.check_output(["git", "-C", str(self.root), *args], text=True).strip()

    def write(self, name, text):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text)

    def commit(self):
        self.git("add", "-A")
        self.git("commit", "-qm", "test fixture")
        return self.git("rev-parse", "HEAD")

    def test_unrelated_companion_app_changes_do_not_repeat_sdk_checks(self):
        self.write("app/src/Main.kt", "unrelated")
        self.commit()
        self.assertTrue(sdk_inputs_match(self.root, self.pin))

    def test_different_sdk_source_and_toolchain_run_compatibility(self):
        for path in ("island-sdk/src.kt", "island-sdk-compose/ui.kt",
                     "gradle/libs.versions.toml", "gradle.properties"):
            with self.subTest(path=path):
                self.git("reset", "--hard", self.pin)
                self.write(path, "changed")
                self.commit()
                self.assertFalse(sdk_inputs_match(self.root, self.pin))

    def test_missing_revision_or_module_cannot_skip_checks(self):
        self.assertFalse(sdk_inputs_match(self.root, "unknown"))
        (self.root / "island-sdk/src.kt").unlink()
        self.commit()
        self.assertFalse(sdk_inputs_match(self.root, self.pin))

    def test_symlink_cannot_hide_changes_outside_the_modules(self):
        (self.root / "island-sdk/link").symlink_to("../external.kt")
        ref = self.commit()
        self.assertFalse(sdk_inputs_match(self.root, ref))
