"""Print one version's section of CHANGELOG.md, without its heading."""
import re
import sys
from pathlib import Path


def notes(changelog: str, version: str) -> str:
    section = re.search(
        rf"^## \[{re.escape(version)}\][^\n]*\n(.*?)(?=^## \[|\Z)",
        changelog, re.MULTILINE | re.DOTALL)
    return section.group(1).strip() if section else ""


if __name__ == "__main__":
    text = notes(Path("CHANGELOG.md").read_text(encoding="utf-8"), sys.argv[1])
    if not text:
        sys.exit(f"CHANGELOG.md has no notes for {sys.argv[1]}")
    print(text)
