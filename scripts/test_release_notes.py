import unittest

from release_notes import extract_notes, render_notes


class ReleaseNotesTest(unittest.TestCase):
    def setUp(self):
        self.changelog = """# Changelog

## 1.3.0

### New Features
- Add a user-facing action.

### Improvements
- Keep existing profiles working.

## 1.2.0
- Older release details.
"""

    def test_extracts_only_current_version_and_supported_sections(self):
        notes = extract_notes(self.changelog, "1.3.0")
        self.assertIn("## New Features\n\n- Add a user-facing action.", notes)
        self.assertIn("## Improvements\n\n- Keep existing profiles working.", notes)
        self.assertNotIn("Older release details", notes)
        self.assertNotIn("Bug Fixes", notes)

    def test_rejects_missing_version_or_unsectioned_notes(self):
        with self.assertRaisesRegex(ValueError, "must contain"):
            extract_notes(self.changelog, "2.0.0")
        with self.assertRaisesRegex(ValueError, "under supported sections"):
            extract_notes("# Changelog\n\n## 1.3.0\n\nRaw commit title", "1.3.0")

    def test_rejects_empty_sections_and_duplicate_bullets(self):
        with self.assertRaisesRegex(ValueError, "Empty release-note section"):
            extract_notes("## 1.3.0\n\n### New Features\n\n### Improvements\n- Fix a bug.", "1.3.0")
        with self.assertRaisesRegex(ValueError, "Duplicate release-note bullet"):
            extract_notes(
                "## 1.3.0\n\n### Improvements\n- Improve navigation.\n\n"
                "### Bug Fixes\n-  IMPROVE   NAVIGATION. ",
                "1.3.0",
            )

    def test_rejects_unsupported_sections(self):
        with self.assertRaisesRegex(ValueError, "Unsupported release-note section"):
            extract_notes("## 1.3.0\n\n### Maintenance\n- Update CI.", "1.3.0")

    def test_requires_documented_section_order(self):
        changelog = (
            "## 1.3.0\n\n### Improvements\n- Improve navigation.\n\n"
            "### New Features\n- Add an action."
        )
        with self.assertRaisesRegex(ValueError, "documented order"):
            extract_notes(changelog, "1.3.0")

    def test_beta_promotion_does_not_repeat_notes(self):
        previous_beta = ("v1.3.0-build.12", "same-commit")
        stable = render_notes(self.changelog, "1.3.0", "stable",
                              "same-commit", previous_beta)
        self.assertEqual(
            stable,
            "No additional user-facing changes since beta release `v1.3.0-build.12`.",
        )

    def test_changed_release_uses_curated_notes(self):
        previous_beta = ("v1.3.0-build.12", "older-commit")
        notes = render_notes(self.changelog, "1.3.0", "prerelease",
                             "new-commit", previous_beta)
        self.assertIn("Add a user-facing action.", notes)
        self.assertNotIn("v1.3.0-build.12", notes)

    def test_build_preview_never_suppresses_notes(self):
        previous_beta = ("v1.3.0-build.12", "same-commit")
        notes = render_notes(self.changelog, "1.3.0", "build",
                             "same-commit", previous_beta)
        self.assertIn("Add a user-facing action.", notes)


if __name__ == "__main__":
    unittest.main()
