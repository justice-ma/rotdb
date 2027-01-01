"""
RuneScape Wiki -> which armour pieces make a full set, and which off-hand belongs to which main hand.

item_list.py uses this to write frontend/public/data/item-sets.json. The live site doesn't say what belongs together,
but the wiki does:
- Sets: a page such as "Torva armour" has an Infobox Set that names the piece for each slot. The link only goes that
  way: the page of a piece has no field for its set.
- Pairs: the Variant box on a weapon's page links its other hand. Some set boxes name both hands too.
"""

import re
from collections import defaultdict
from typing import Any, Iterator

from wiki_item_scraper import WIKITEXT_BATCH, WikiClient, chunks

SLOTS = {"head": "HEAD", "body": "BODY", "legs": "LEGS", "hands": "GLOVES", "feet": "BOOTS"}
CHOICES = ("", "alt")  # a box can name a second piece for a slot, such as legs and legsalt

# Head pieces that go with a set according to their own wiki page, but that the set's box leaves out.
MORE_HEADS = {
    "First Necromancer's equipment": ["Visage of the First Necromancer", "Misalionar's death mask"],
    "Hardened penance equipment": ["Hardened ranger hat", "Hardened healer hat"],
    "Obsidian equipment": ["Obsidian ranger helm"],
    "Penance equipment": ["Ranger hat", "Healer hat"],
    "Superior Void Knight equipment": ["Superior void knight mage helm"],
    "Void Knight equipment": ["Void knight mage helm"],
}

Row = dict[str, Any]
Box = dict[str, str]


class Items:
    """Finds the row in items.json for an item that the wiki names."""

    def __init__(self, rows: list[Row], live: list[Row]) -> None:
        row_of = {row["id"]: row for row in rows}
        copies = {number for row in rows for number in row.get("copies", [])}
        self.by_name = {row["name"].lower(): row for row in rows}
        self.copies = {item["name"].lower() for item in live if item["id"] in copies}
        self.by_page: dict[str, list[Row]] = defaultdict(list)
        for item in live:
            if item["id"] in row_of:
                self.by_page[item["title"].lower()].append(row_of[item["id"]])

    def find(self, name: str, like: str) -> Row | None:
        """A wiki page can hold several versions of an item. Then the one with the same version as `like` counts."""
        if name.lower() in self.by_name:
            return self.by_name[name.lower()]
        rows = self.by_page.get(name.lower(), [])
        if len(rows) > 1:
            rows = [row for row in rows if version(row["name"]) == version(like)]
        return rows[0] if len(rows) == 1 else None


def version(name: str) -> str:
    """Serpentine rapier (20) -> (20), Adamant longsword + 1 -> + 1"""
    found = re.search(r" (\([^)]*\)|\+ \d+|\d+)$", name)
    return found[1] if found else ""


def fetch_sets(rows: list[Row], live: list[Row], wiki: WikiClient) -> tuple[list[Row], list[str]]:
    weapons = {row["id"] for row in rows if row["slot"] in ("MAINHAND", "OFFHAND")}
    weapon_pages = sorted({item["title"] for item in live if item["id"] in weapons})
    return item_sets(rows, live, read_pages(wiki, set_pages(wiki)), read_pages(wiki, weapon_pages))


def set_pages(wiki: WikiClient) -> list[str]:
    """The title of every page with an Infobox Set."""
    question = {"action": "query", "list": "embeddedin", "eititle": "Template:Infobox Set", "einamespace": "0",
                "eilimit": "500", "formatversion": "2"}
    titles: list[str] = []
    more: dict[str, str] | None = {}
    while more is not None:
        answer = wiki.get({**question, **more})
        titles += [page["title"] for page in answer["query"]["embeddedin"]]
        more = answer.get("continue")
    return titles


def read_pages(wiki: WikiClient, titles: list[str]) -> dict[str, str]:
    pages: dict[str, str] = {}
    for batch in chunks(titles, WIKITEXT_BATCH):
        pages.update({title: text for title, (_, text) in wiki.wikitext(batch).items()})
    if missing := [title for title in titles if title not in pages]:
        raise ValueError(f"The wiki gave no text for {missing}")
    return pages


def read_boxes(text: str, kind: str) -> list[Box]:
    """Every box of this kind: {{Variant|off-hand=Ode to Deceit|ice}} -> {"offhand": "Ode to Deceit", "ice": ""}"""
    import mwparserfromhell

    def key(raw: Any) -> str:
        return re.sub(r"[-\s]", "", str(raw)).lower()

    def read(box: Any) -> Box:
        return dict((key(field.name), field.value.strip_code().strip()) if field.showkey else (key(field.value), "")
                    for field in box.params)

    boxes = mwparserfromhell.parse(text).filter_templates()
    return [read(box) for box in boxes if str(box.name).strip().lower() == kind]


def item_sets(rows: list[Row], live: list[Row], set_texts: dict[str, str],
              weapon_texts: dict[str, str]) -> tuple[list[Row], list[str]]:
    """The sets, then the pairs, and what to check by hand."""
    items = Items(rows, live)
    boxes = [{"name": page, **box} for page, text in set_texts.items() for box in read_boxes(text, "infobox set")]
    weapons = [(page, box) for page, text in weapon_texts.items() for box in read_boxes(text, "variant")]
    sets, problems = find_sets(boxes, items)
    return sets + find_pairs(weapons, boxes, items), problems


def find_sets(boxes: list[Box], items: Items) -> tuple[list[Row], list[str]]:
    sets: dict[tuple, Row] = {}
    problems: list[str] = []
    for box in boxes:
        choices = pieces_by_slot(box, items, problems)
        if len(choices) < 2:
            continue
        for n in range(max(len(rows) for rows in choices.values())):
            pieces = [rows[n] if n < len(rows) else rows[0] for rows in choices.values()]
            names = [row["name"] for row in pieces + needed_weapon(box, pieces, items)]
            sets.setdefault(tuple(names), {"name": set_name(box["name"], names), "items": names})
    return sorted(sets.values(), key=lambda found: (found["name"], found["items"])), problems


def pieces_by_slot(box: Box, items: Items, problems: list[str]) -> dict[str, list[Row]]:
    """The pieces a box names, in the order of SLOTS. Empty if it's a set of looks."""
    named = [(slot, box[part + choice]) for part, slot in SLOTS.items() for choice in CHOICES
             if box.get(part + choice)]
    named += [("HEAD", name) for name in MORE_HEADS.get(box["name"], [])]
    if any(name.lower() in items.copies for _, name in named):
        return {}  # a dyed, trimmed or golden set: the plain one has its own box
    found = [(slot, name, items.find(name, box["name"])) for slot, name in named]
    if not any(row or name.lower() in items.by_page for _, name, row in found):
        return {}  # clothes that change no damage
    pieces: dict[str, list[Row]] = defaultdict(list)
    for slot, name, row in found:
        if row and row["slot"] == slot:
            pieces[slot].append(row)
        else:
            why = f"is {row['slot']}, not {slot}" if row else "doesn't match one item in the list"
            problems.append(f"{box['name']}: {name} {why}")
    return pieces


def needed_weapon(box: Box, pieces: list[Row], items: Items) -> list[Row]:
    """Dharok's and Verac's effects only work with their own weapon. That weapon has the same effect as the armour."""
    weapon = items.find(box.get("2hand", ""), box["name"])
    shared = set.intersection(*(set(row.get("effects", [])) for row in pieces))
    return [weapon] if weapon and shared & set(weapon.get("effects", [])) else []


def set_name(name: str, pieces: list[str]) -> str:
    """Torva armour -> Torva, Deathwarden robes (tier 90) -> Deathwarden (tier 90)"""
    name = re.sub(r" (armour|equipment|robes|robe armour)(?= [(+\d]|$)", "", name)
    bracket = re.search(r" \([^)]*\)$", name)
    # The pieces share a row with versions in other colours, so the colour in the set's name says nothing either.
    if bracket and not any(bracket[0] in piece for piece in pieces):
        return name.removesuffix(bracket[0])
    return name


def find_pairs(weapons: list[tuple[str, Box]], boxes: list[Box], items: Items) -> list[Row]:
    pairs = set()
    for main_page, off_page in linked_hands(weapons, boxes):
        for off in items.by_page.get(off_page.lower(), []):
            main = items.find(main_page, off["name"])
            if main and main["slot"] == "MAINHAND" and off["slot"] == "OFFHAND":
                pairs.add((main["name"], off["name"]))
    return [{"items": list(pair)} for pair in sorted(pairs)]


def linked_hands(weapons: list[tuple[str, Box]], boxes: list[Box]) -> Iterator[tuple[str, str]]:
    """Each main hand and off-hand that the wiki puts together. A link without a name means "Off-hand ..."."""
    for box in boxes:
        if box.get("mhand") and box.get("ohand"):
            yield box["mhand"], box["ohand"]
    for page, box in weapons:
        if "offhand" in box:
            yield page, box["offhand"] or f"Off-hand {page}"
        if box.get("mainhand"):
            yield box["mainhand"], page
        main_page = re.sub(r"^Off-hand | off hand(?= )", "", page)
        if "msoh" in box and page != main_page:
            yield main_page, page  # metal weapons: the box only says that both hands exist
