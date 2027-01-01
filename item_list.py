#!/usr/bin/env python3
"""
Live site -> frontend/public/data/items.json, the list the new calculator page searches.
RuneScape Wiki -> item-sets.json beside it: which of those items are worn together. See item_sets.py.

It asks the live site, so the item numbers are the ones the live calculator knows. Local database copies have drifted:
the same number can be another item there. Run it again after items were added or changed on the live site, and read the
git diff before committing.

Rules:
- Only items that can change damage: a tier, a damage bonus or an effect.
- Versions that only look different (dyed, augmented, Lucky, golden, inverted) and helmets the game has replaced become
  copies of the plain item, even if their own data says less: the site is missing effects on some of them.
- Other versions, such as (or) or (charged), share a row only if they give the same damage.
- A row lists the numbers of its copies, so a preset saved with a copy still loads.

Install:
  python3 -m venv .venv && .venv/bin/pip install -r requirements-wiki-scraper.txt

Run:
  .venv/bin/python item_list.py

Test:
  .venv/bin/python -m unittest test_item_list test_item_sets
"""

import argparse
import json
import re
import time
from collections import Counter, defaultdict
from pathlib import Path
from typing import Any, Callable

import requests

from item_sets import fetch_sets
from wiki_item_scraper import API as WIKI, USER_AGENT as WIKI_USER_AGENT, WikiClient

API = "https://api.rotdb.com"
OUT = Path(__file__).parent / "frontend/public/data/items.json"
BLOCK = 500
EMPTY_BLOCKS = 4  # item numbers have gaps, so one empty block isn't the end
MANY = 50  # when more items or sets than this disappear, the answers were probably incomplete

SKILLS = ("attack", "strength", "defence", "ranged", "magic", "necromancy")
BONUSES = ("strength", "ranged", "magic", "necromancy")

# Wiki overview pages that the site lists as if they were items.
NOT_ITEMS = {"Capes of Accomplishment", "Master capes of Accomplishment", "Shieldbow"}

LOOK_BEFORE = re.compile(r"^(off-hand )?(?:augmented|lucky|golden|inverted) ", re.I)
LOOK_AFTER = re.compile(r"\s*\((?:aurora|barrows|blood|ice|shadow|soul|third age|dyed|frozen|warped|"
                        r"black|blue|green|grey|orange|pink|purple|red|white|yellow)\)$", re.I)
# Helmets that held Summoning scrolls became the plain ones on 4 June 2018. (f) has a ferocious ring built in.
OLD_HELMET = re.compile(r"(slayer helmet|^(?:archer|berserker|dragon|farseer|warrior) helm)"
                        r" \((?:c|cf|e|ef|f|charged)\)$", re.I)
VERSION = re.compile(r"(\s*\([^)]*\))+$")

Item = dict[str, Any]


def live_items(api: str = API) -> list[Item]:
    session = requests.Session()
    session.headers["User-Agent"] = "rotdb-item-list/1.0"

    def ask(numbers: list[int]) -> list[Item]:
        answer = session.post(f"{api}/equipment/by-ids", json=numbers, timeout=30)
        answer.raise_for_status()
        time.sleep(0.2)
        return answer.json()

    return fetch_items(ask)


def fetch_items(ask: Callable[[list[int]], list[Item]]) -> list[Item]:
    """Every item the site has, asked for in blocks of numbers."""
    items: list[Item] = []
    first, empty = 1, 0
    while empty < EMPTY_BLOCKS:
        block = ask(list(range(first, first + BLOCK)))
        if not isinstance(block, list):
            raise ValueError(f"The site should answer with a list, not with {block}")
        items += block
        empty = 0 if block else empty + 1
        first += BLOCK
    return items


def item_list(items: list[Item]) -> list[Item]:
    usable = [i for i in items if i["slot"] and i["name"] not in NOT_ITEMS and changes_damage(i)]
    groups = group_copies(usable)
    taken = {i["name"] for i in items}
    short = [short_name(group) for group in groups]
    uses = Counter(short)
    rows = [to_row(group, name if uses[name] == 1 and name not in taken else group[0]["name"])
            for group, name in zip(groups, short)]
    return sorted(rows, key=lambda row: row["id"])


def changes_damage(item: Item) -> bool:
    tier = max(item["tier"] or 0, item["damageTier"] or 0)
    return tier > 1 or any(item[bonus] for bonus in BONUSES) or bool(item["effectSet"])


def group_copies(items: list[Item]) -> list[list[Item]]:
    """Puts each item in one group with its copies, the plain item first."""
    by_name = {(i["name"].lower(), i["slot"]): i for i in items}
    groups: dict[tuple, list[Item]] = defaultdict(list)
    for item in items:
        plain = by_name.get((without_look(item["name"]).lower(), item["slot"]), item)
        # A copy can lack an effect on the site, but one with an effect of its own is no copy: golden Dharok's and
        # Verac's pieces don't work with the Amulet of the forsaken.
        if set(item["effectSet"]) - set(plain["effectSet"]):
            plain = item
        groups[without_version(plain), damage_data(plain)].append(item)
    for group in groups.values():
        group.sort(key=lambda i: (only_a_look(i), len(i["name"]), i["id"]))
    return list(groups.values())


def short_name(group: list[Item]) -> str:
    """Leaves out what makes no difference: a colour, or the bracket when several versions share the row."""
    name = group[0]["name"]
    versions = [i for i in group if not only_a_look(i)]
    return VERSION.sub("", name) if len(versions) > 1 else LOOK_AFTER.sub("", name)


def without_version(item: Item) -> str:
    return VERSION.sub("", without_look(item["name"])).lower()


def without_look(name: str) -> str:
    """Augmented Bow of the Last Guardian (ice) -> Bow of the Last Guardian"""
    before = None
    while name != before:
        before, name = name, OLD_HELMET.sub(r"\1", LOOK_AFTER.sub("", LOOK_BEFORE.sub(r"\1", name)))
    return name


def only_a_look(item: Item) -> bool:
    return item["name"] != without_look(item["name"])


def damage_data(item: Item) -> tuple:
    """Everything the calculator uses to work out damage."""
    fields = ("slot", "style", "clazz", "type", "tier", "damageTier", "accuracyTier", *BONUSES)
    return (*(item[field] or None for field in fields), *sorted(item["effectSet"]))


def levels_needed(requirements: str | None) -> dict[str, int]:
    """Reads the wiki's notation: {{sc|ranged|95}} -> {"ranged": 95}"""
    text = requirements or ""
    if everything := re.search(r"All \{\{Skill clickpic\|Skills\|(\d+)", text):
        return {skill: int(everything[1]) for skill in SKILLS}
    needs: dict[str, int] = {}
    for skill, level in re.findall(r"\{\{sc\|(\w+)\|(\d+)", text.lower()):
        if skill in SKILLS and int(level) > 1:
            needs[skill] = max(int(level), needs.get(skill, 0))
    return needs


def to_row(group: list[Item], name: str) -> Item:
    plain, *copies = group
    needs = levels_needed(plain["requirementsRaw"])
    # Battle-mage, Trickster and Vanguard armour is stored as tier 100. The level it needs says more.
    as_level = plain["clazz"] == "ALL" and plain["tier"] == 100 and needs
    tier = max(needs.values()) if as_level else plain["tier"]
    row = {
        "id": plain["id"], "name": name, "slot": plain["slot"], "style": plain["style"], "class": plain["clazz"],
        "type": plain["type"], "tier": tier, "needs": needs, "effects": sorted(plain["effectSet"]),
        "copies": sorted(copy["id"] for copy in copies),
    }
    return {key: value for key, value in row.items() if value and value != "NONE"}


def differences(before: list[Item], after: list[Item]) -> dict[str, list[str]]:
    old, new = ({row["name"]: row for row in rows} for rows in (before, after))
    return {"New": sorted(new.keys() - old.keys()), "Gone": sorted(old.keys() - new.keys()),
            "Changed": sorted(name for name in old.keys() & new.keys() if old[name] != new[name])}


def named_by_items(sets: list[Item]) -> list[Item]:
    """Two sets can share a name, such as the ones with platelegs and with a plateskirt."""
    return [{"name": ", ".join(found["items"]), "set": found.get("name")} for found in sets]


def looks_incomplete(changes: dict[str, list[str]]) -> bool:
    return len(changes["Gone"]) > MANY


def read(path: Path) -> list[Item]:
    return json.loads(path.read_text("utf-8")) if path.exists() else []


def write(rows: list[Item], out: Path) -> None:
    """One item or set per line, so a git diff shows which ones changed."""
    lines = ",\n".join(json.dumps(row, ensure_ascii=False, separators=(",", ":")) for row in rows)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(f"[\n{lines}\n]\n", encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--api", default=API)
    parser.add_argument("--out", type=Path, default=OUT)
    parser.add_argument("--force", action="store_true", help=f"write even if over {MANY} items or sets disappear")
    args = parser.parse_args()
    items = live_items(args.api)
    rows = item_list(items)
    sets, problems = fetch_sets(rows, items, WikiClient(WIKI, WIKI_USER_AGENT, sleep_s=1))
    sets_out = args.out.with_name("item-sets.json")
    changes = {"items": differences(read(args.out), rows),
               "sets and pairs": differences(named_by_items(read(sets_out)), named_by_items(sets))}
    print(f"Check on the wiki: {len(problems)}", *problems, sep="\n  ")
    for kind, change in changes.items():
        for what, names in change.items():
            print(f"{what} {kind}: {len(names)}", *names[:40], sep="\n  ")
    if any(looks_incomplete(change) for change in changes.values()) and not args.force:
        raise SystemExit("Nothing written: too much disappeared. Use --force if that's right.")
    write(rows, args.out)
    write(sets, sets_out)
    print(f"{len(rows)} items, {len(sets)} sets and pairs in {args.out.parent}")


if __name__ == "__main__":
    main()
