#!/usr/bin/env python3
"""
RuneScape Wiki + nicknames.txt -> frontend/public/data/nicknames.json, so the search finds "bolg" and "sgb".

The wiki has other names that lead to a page. This asks for those of every item in items.json and of every ability,
prayer, spell and perk on the live site, and adds your own list. Run it after item_list.py or after changing your list.

Install:
  python3 -m venv .venv && .venv/bin/pip install -r requirements-wiki-scraper.txt

Run:
  .venv/bin/python nicknames.py

Test:
  .venv/bin/python -m unittest test_nicknames
"""

import re
from collections import defaultdict
from pathlib import Path

import requests

from item_list import API, OUT as ITEMS, Item, differences, live_items, looks_incomplete, read, write
from wiki_item_scraper import API as WIKI, USER_AGENT, WIKITEXT_BATCH, WikiClient, chunks

OWN = Path(__file__).with_name("nicknames.txt")
OUT = ITEMS.with_name("nicknames.json")
THINGS = ("abilities?style=RANGED", "abilities?style=MELEE", "abilities?style=MAGIC", "abilities?style=NECROMANCY",
          "prayers", "spells", "perks")

# The wiki's page with just this name is about a skill, a quest or an old spell.
PAGES = {**{name: f"{name} (ability)" for name in ("Attack", "Ranged", "Magic", "Necromancy")},
         **{name: f"{name} (perk)" for name in ("Demon Slayer", "Dragon Slayer")},
         "Weaken": "Weaken (special attack)"}

# Names on the wiki that aren't nicknames: "(broken)", "how to clean whip", or a charge such as "50" at the end.
NOTE = re.compile(r"\b(broken|used|(un|re)?charg\w*|repair\w*|dyed?|how|upgrad\w*|(re)?colou?r\w*|cosmetic|drops?"
                  r"|rs3|degraded?)\b| \d+$")
LONGEST = 28
LOW_TIER, LONGEST_LOW_TIER = 60, 10  # few players look for bronze, and it'd make the file half as big again


def plain(text: str) -> str:
    """Ek-ZekKil -> ek zekkil, Ahrim's hood -> ahrims hood"""
    return " ".join(re.sub(r"[-/(),:_–]", " ", re.sub(r"['’.]", "", text.lower())).split())


def search_names(pages: dict[str, str], wiki_names: dict[str, list[str]], tiers: dict[str, int]) -> list[Item]:
    """One row per name that has nicknames. pages says which wiki page each name has."""
    taken = {plain(name) for name in pages}
    rows = []
    for name, page in pages.items():
        longest = LONGEST_LOW_TIER if tiers.get(name, LOW_TIER) < LOW_TIER else LONGEST
        nicknames = [nickname for nickname in dict.fromkeys(map(plain, wiki_names.get(page, [])))
                     if nickname not in taken and is_useful(nickname, plain(name), longest)]
        if nicknames:
            rows.append({"name": name, "nicknames": nicknames})
    return rows


def is_useful(nickname: str, name: str, longest: int) -> bool:
    already_found = all(word in name for word in nickname.split())
    return (3 <= len(nickname) <= longest and re.fullmatch("[a-z0-9 +&]+", nickname) is not None
            and not already_found and not NOTE.search(nickname))


def own_nicknames(text: str, names: list[str]) -> dict[str, list[str]]:
    """Your list: one "Name: nickname, nickname" per line. Stops at a line that doesn't lead anywhere."""
    known = {plain(name): name for name in names}
    own = {}
    for line in text.splitlines():
        if line.strip() and not line.startswith("#"):
            name, _, nicknames = line.rpartition(":")
            given = [plain(nickname) for nickname in nicknames.split(",") if plain(nickname)]
            if plain(name) not in known or not given:
                raise SystemExit(f"nicknames.txt: no such name, or no nickname after a colon: {line}")
            own.setdefault(known[plain(name)], []).extend(given)
    return own


def with_own(rows: list[Item], own: dict[str, list[str]]) -> list[Item]:
    """Yours come first, and a nickname of yours no longer leads to what the wiki uses it for."""
    yours = {nickname for nicknames in own.values() for nickname in nicknames}
    merged = defaultdict(list, {name: list(nicknames) for name, nicknames in own.items()})
    for row in rows:
        merged[row["name"]] += [nickname for nickname in row["nicknames"] if nickname not in yours]
    return [{"name": name, "nicknames": nicknames} for name, nicknames in sorted(merged.items()) if nicknames]


def other_names(wiki: WikiClient, pages: list[str]) -> dict[str, list[str]]:
    """The names that lead to each page. A renamed page is followed, so its old name still works."""
    found = {page: [] for page in pages}
    for batch in chunks(pages, WIKITEXT_BATCH):
        question = {"action": "query", "prop": "redirects", "rdlimit": "max", "rdnamespace": "0", "redirects": "1",
                    "titles": "|".join(batch), "formatversion": "2"}
        more = {}
        while more is not None:
            answer = wiki.get({**question, **more})
            moved = {step["from"]: step["to"] for step in answer["query"].get("redirects", [])}
            names = {page["title"]: page.get("redirects", []) for page in answer["query"]["pages"]}
            for page in batch:
                found[page] += [name["title"] for name in names.get(moved.get(page, page), [])]
            more = answer.get("continue")
    return found


def live_pages() -> tuple[dict[str, str], dict[str, int]]:
    """The wiki page of every name the search can find, and the tier of the items without an effect."""
    rows = {row["id"]: row for row in read(ITEMS)}
    pages = {rows[item["id"]]["name"]: item["title"] for item in live_items() if item["id"] in rows}
    for path in THINGS:
        answer = requests.get(f"{API}/{path}", timeout=30)
        answer.raise_for_status()
        pages.update({thing["name"]: PAGES.get(thing["name"], thing["name"]) for thing in answer.json()})
    return pages, {row["name"]: row["tier"] for row in rows.values()
                   if row.get("tier") and not row.get("effects")}


def main() -> None:
    pages, tiers = live_pages()
    own = own_nicknames(OWN.read_text("utf-8"), list(pages))
    wiki_names = other_names(WikiClient(WIKI, USER_AGENT, sleep_s=1), sorted(set(pages.values())))
    rows = with_own(search_names(pages, wiki_names, tiers), own)
    changes = differences(read(OUT), rows)
    for what, names in changes.items():
        print(f"{what}: {len(names)}", *names[:40], sep="\n  ")
    if looks_incomplete(changes):
        raise SystemExit("Nothing written: too much disappeared. If that's right, delete nicknames.json and run again.")
    write(rows, OUT)
    print(f"{len(rows)} names with {sum(len(row['nicknames']) for row in rows)} nicknames in {OUT}")


if __name__ == "__main__":
    main()
