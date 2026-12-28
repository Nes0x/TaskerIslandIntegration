import tempfile
import unittest
from pathlib import Path

from emulator_ui_label import screen_label


class EmulatorUiLabelTest(unittest.TestCase):
    def test_application_label_wins_and_shared_label_is_resolved(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp) / "app"
            kit = Path(temp) / "kit"
            app_values = root / "app/src/main/res/values"
            kit_values = kit / "island-cards-ui/src/main/res/values"
            app_values.mkdir(parents=True)
            kit_values.mkdir(parents=True)
            (app_values / "labels.xml").write_text(
                '<resources><string name="a">App label</string>'
                '<plurals name="saved_items_count"><item quantity="one">%1$d element</item></plurals>'
                '</resources>', encoding="utf-8"
            )
            (kit_values / "strings.xml").write_text(
                '<resources><string name="a">Shared label</string>'
                '<string name="b">Event type</string></resources>', encoding="utf-8"
            )
            self.assertEqual('text="App label"', screen_label("a", root, kit))
            self.assertEqual('text="Event type"', screen_label("b", root, kit))
            self.assertEqual('text="1 element"', screen_label("saved_items_count", root, kit))
            with self.assertRaisesRegex(ValueError, "Missing absent"):
                screen_label("absent", root, kit)


if __name__ == "__main__":
    unittest.main()
