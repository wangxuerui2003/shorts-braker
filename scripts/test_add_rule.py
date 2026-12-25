import contextlib
import importlib.util
import io
import json
import tempfile
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location("add_rule", Path(__file__).with_name("add-rule.py"))
add_rule = importlib.util.module_from_spec(spec)
spec.loader.exec_module(add_rule)


def export(package="com.example.video", **changes):
    content = {
        "schema": 1,
        "rule": {"schema": 1, "package": package, "name": {"en": "示例"}},
        "evidence": {"package": package, "pages": [{"kind": "video"}]},
    }
    content.update(changes)
    return content


class AddRuleTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)

    def run_with(self, content, *flags):
        source = self.root / "export.json"
        source.write_text(json.dumps(content), "utf-8")
        errors = io.StringIO()
        with contextlib.redirect_stderr(errors), contextlib.redirect_stdout(io.StringIO()):
            code = add_rule.main([str(source), *flags], self.root)
        return code, errors.getvalue()

    def test_writes_rule_and_pages(self):
        self.assertEqual((0, ""), self.run_with(export()))
        rule = self.root / "app/src/main/assets/rules/com.example.video.json"
        pages = self.root / "app/src/test/resources/pages/com.example.video.json"
        self.assertEqual("示例", json.loads(rule.read_text("utf-8"))["name"]["en"])
        self.assertIn("示例", rule.read_text("utf-8"))
        self.assertEqual("video", json.loads(pages.read_text("utf-8"))["pages"][0]["kind"])

    def test_does_not_replace_without_force(self):
        self.run_with(export())
        code, error = self.run_with(export())
        self.assertEqual(1, code)
        self.assertIn("--force", error)
        self.assertEqual(0, self.run_with(export(), "--force")[0])

    def test_rejects_unusable_files(self):
        for content, reason in [
            ({"schema": 2}, "schema 1"),
            ([], "schema 1"),
            (export(rule=None), "no rule"),
            (export(evidence={}), "no recorded pages"),
            (export(package="../evil"), "bad package"),
            (export(evidence={"package": "com.other", "pages": [{}]}), "different apps"),
        ]:
            with self.subTest(reason):
                code, error = self.run_with(content)
                self.assertEqual(1, code)
                self.assertIn(reason, error)
        self.assertFalse((self.root / "app").exists())


if __name__ == "__main__":
    unittest.main()
