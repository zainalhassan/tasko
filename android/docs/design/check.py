"""Run with python3 android/docs/design/check.py. No Android SDK required."""
import re
import unittest
from pathlib import Path
from xml.etree import ElementTree

ANDROID = Path(__file__).resolve().parents[2]
MAIN = ANDROID / "app/src/main"
UI = MAIN / "java/app/tasko/ui"
THEME = (UI / "designsystem/Theme.kt").read_text()


def luminance(rgb):
    channels = [int(rgb[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    linear = [c / 12.92 if c <= .04045 else ((c + .055) / 1.055) ** 2.4 for c in channels]
    return sum(a * b for a, b in zip(linear, (.2126, .7152, .0722)))


def contrast(first, second):
    lo, hi = sorted(map(luminance, [first, second]))
    return (hi + .05) / (lo + .05)


def palette(name):
    body = THEME.split(f"val {name} = TaskoColors(", 1)[1].split("\n)", 1)[0]
    body = body.replace("Color.White", "Color(0xFFFFFFFF)")
    return dict(re.findall(r"(\w+) = Color\(0xFF([A-F0-9]{6})\)", body))


class DesignChecks(unittest.TestCase):
    def test_contrast(self):
        for name in ("LightColors", "TaskoTheme"):
            colors = palette(name)
            for surface in ("bg", "surface"):
                for role in ("ink", "muted", "accent", "habit", "complete", "danger"):
                    with self.subTest(theme=name, role=role, surface=surface):
                        self.assertGreaterEqual(contrast(colors[surface], colors[role]), 4.5)
            self.assertGreaterEqual(contrast(colors["accent"], colors["onAccent"]), 4.5)

    def test_widget_roles(self):
        for name, folder in (("LightColors", "values"), ("TaskoTheme", "values-night")):
            colors = palette(name)
            resources = ElementTree.parse(MAIN / "res" / folder / "colors.xml")
            for role in ("task", "habit", "accent", "ink", "muted"):
                widget = resources.find(f"color[@name='widget_{role}']")
                self.assertEqual(widget.text, "#" + colors[role])

    def test_reference_links(self):
        guides = [ANDROID / "DESIGN.md", *Path(__file__).parent.glob("*.md")]
        for guide in guides:
            for link in re.findall(r"\]\(([^)]+)\)", guide.read_text()):
                path = link.split("#", 1)[0]
                self.assertTrue((guide.parent / path).is_file(), (guide, link))

    def test_daily_motion(self):
        for screen in ("DayHome.kt", "BrowsePages.kt", "Progress.kt", "Gestures.kt"):
            with self.subTest(screen=screen):
                source = (UI / screen).read_text()
                self.assertNotRegex(source, r"\btween\((?:if \(\w+\) 0 else )?\d+")
                self.assertNotIn("mochy", source.lower())


if __name__ == "__main__":
    unittest.main()
