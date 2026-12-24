"""Rebuilds shared/.../files/iem_index.txt from the AutoEq project (MIT).

The index holds only names. The app downloads one curve from AutoEq when the user picks it.
Usage: python tools/build_iem_index.py [commit]
"""

import json
import pathlib
import re
import sys
import urllib.parse
import urllib.request

REPO = "jaakkopasanen/AutoEq"
# Proprietary data the project does not use, see AGENTS.md.
EXCLUDED = {"crinacle"}
OUT = pathlib.Path(__file__).parents[1] / "shared/src/commonMain/composeResources/files/iem_index.txt"


def get(url: str) -> str:
    with urllib.request.urlopen(url, timeout=60) as response:
        return response.read().decode("utf-8")


def main() -> None:
    commit = sys.argv[1] if len(sys.argv) > 1 else json.loads(
        get(f"https://api.github.com/repos/{REPO}/commits/master"))["sha"]
    index = get(f"https://raw.githubusercontent.com/{REPO}/{commit}/results/INDEX.md")
    groups: dict[tuple[str, str], list[str]] = {}
    seen = set()
    for line in index.splitlines():
        match = re.match(r"- \[(.*)\]\(\./(.*)\) by (.*)$", line)
        if not match:
            continue
        name, path, credit = match[1], urllib.parse.unquote(match[2]), match[3]
        folder, leaf = path.rsplit("/", 1)
        in_ear = folder.endswith("in-ear") or folder.endswith("earbud")
        if folder.split("/")[0] in EXCLUDED or not in_ear or (name, credit) in seen:
            continue
        assert leaf == name, path
        seen.add((name, credit))
        groups.setdefault((folder, credit), []).append(name)
    lines = [commit]
    for (folder, credit), names in sorted(groups.items()):
        lines.append(f"#{folder}\t{credit}")
        lines += sorted(names, key=str.casefold)
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(f"{len(seen)} measurements of {len({n for n, _ in seen})} earphones at {commit}")


if __name__ == "__main__":
    main()
