#!/usr/bin/env python3
"""Turn a file exported from Shorts Braker into a built-in rule and its test pages."""
import argparse
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACKAGE = re.compile(r"[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+")


def split(export):
    """Return (package, rule, evidence), or raise ValueError with the reason."""
    if not isinstance(export, dict) or export.get("schema") != 1:
        raise ValueError("not a Shorts Braker export with schema 1")
    rule, evidence = export.get("rule"), export.get("evidence")
    if not rule:
        raise ValueError("no rule in this file, the lesson did not succeed; write one by hand, see docs/rules.md")
    if not evidence or not evidence.get("pages"):
        raise ValueError("no recorded pages in this file, teach the app on the phone and export it again")
    package = rule.get("package")
    if not isinstance(package, str) or not PACKAGE.fullmatch(package):
        raise ValueError(f"bad package name: {package!r}")
    if evidence.get("package") != package:
        raise ValueError("the rule and the recorded pages are for different apps")
    return package, rule, evidence


def main(argv=None, root=ROOT):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("export", type=Path, help="JSON file exported from the app")
    parser.add_argument("--force", action="store_true", help="replace an existing rule")
    args = parser.parse_args(argv)
    try:
        package, rule, evidence = split(json.loads(args.export.read_text("utf-8")))
    except (OSError, ValueError) as error:
        print(f"{args.export}: {error}", file=sys.stderr)
        return 1
    targets = {
        root / "app/src/main/assets/rules" / f"{package}.json": rule,
        root / "app/src/test/resources/pages" / f"{package}.json": evidence,
    }
    if not args.force and any(path.exists() for path in targets):
        print(f"{package} already has a rule, use --force to replace it", file=sys.stderr)
        return 1
    for path, content in targets.items():
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(content, ensure_ascii=False, indent=2) + "\n", "utf-8")
        print(path.relative_to(root))
    print("Next: check the en name and scope in the rule, then run ./gradlew :app:testDebugUnitTest")
    return 0


if __name__ == "__main__":
    sys.exit(main())
