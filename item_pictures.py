#!/usr/bin/env python3
"""
RuneScape Wiki -> frontend/public/data/pictures/<item number>.webp, the inventory picture of every item in items.json.

Run it after item_list.py. It only fetches pictures that aren't there yet, so to get a new version of one, delete its
file and run it again. The live site can't help here: it only knows pictures of items being worn.

Install:
  python3 -m venv .venv && .venv/bin/pip install -r requirements-wiki-scraper.txt

Run:
  .venv/bin/python item_pictures.py

Test:
  .venv/bin/python -m unittest test_item_pictures
"""

import io
import re
import time
from collections import defaultdict
from pathlib import Path
from typing import Any, Callable
from urllib.parse import quote

from PIL import Image

from item_list import OUT as ITEMS, Item, live_items, read
from wiki_item_scraper import API as WIKI, USER_AGENT, WIKITEXT_BATCH, WikiClient, chunks

PICTURES = ITEMS.with_name("pictures")
IMAGES = "https://runescape.wiki/images/"
SIZE = 40  # the wiki's pictures are at most 36 wide
PAUSE = 0.25  # seconds between two pictures
TOO_MANY_PROBLEMS = 20

# Pictures of a damaged or bound "(b)" item, or of one with less than its full charge of 100.
WORSE = re.compile(r"\((?:damaged|b)\)| (?:0|20|40|60|80)$", re.I)

Entry = dict[str, Any]  # one version of an item in the wiki's own item list


def best_pictures(items: list[Item], entries: list[Entry],
                  new_titles: dict[str, str]) -> tuple[dict[int, str], list[str]]:
    """The picture file of each item number, and the names of items that have none."""
    pages = defaultdict(list)
    for entry in entries:
        if entry.get("image"):
            pages[entry["page_name"].lower()].append(entry)
    found = {item["id"]: best_picture(item, entries_of(item["title"], pages, new_titles)) for item in items}
    return ({number: picture for number, picture in found.items() if picture},
            [item["name"] for item in items if not found[item["id"]]])


def entries_of(title: str, pages: dict[str, list[Entry]], new_titles: dict[str, str]) -> list[Entry]:
    """The page may have another name now, or be split in looks: Goliath gloves -> Goliath gloves (black)"""
    for page in (title, new_titles.get(title, "")):
        if page.lower() in pages:
            return pages[page.lower()]
    split = sorted(page for page in pages if page.startswith(f"{title.lower()} ("))
    return pages[split[0]] if split else []


def best_picture(item: Item, entries: list[Entry]) -> str | None:
    """The one named like the item. Otherwise the first one that isn't in a worse state."""
    name = item["name"].lower()

    def picture(entry: Entry) -> str:
        files = [re.sub("^file:", "", file, flags=re.I) for file in entry["image"]]
        return files[-1 if item["slot"] == "AMMO" else 0]  # ammo has a picture per stack size, the full one last

    def order(entry: Entry) -> tuple[bool, bool]:
        file_name = picture(entry).rsplit(".", 1)[0]
        return file_name.lower() != name, bool(WORSE.search(file_name))

    return picture(min(entries, key=order)) if entries else None


def address(picture: str) -> str:
    return IMAGES + quote(picture[0].upper() + picture[1:].replace(" ", "_"))


def on_a_square(data: bytes) -> Image.Image:
    """All pictures get the same size, so the page doesn't have to line them up. Nothing is stretched."""
    picture = Image.open(io.BytesIO(data)).convert("RGBA")
    square = Image.new("RGBA", (SIZE, SIZE))
    square.paste(picture, ((SIZE - picture.width) // 2, (SIZE - picture.height) // 2))
    return square


def download(pictures: dict[int, str], folder: Path, get: Callable[[str], bytes]) -> list[str]:
    """Saves the pictures that aren't there yet, and returns what went wrong."""
    missing = defaultdict(list)
    for number, picture in pictures.items():
        if not (folder / f"{number}.webp").exists():
            missing[picture].append(number)
    folder.mkdir(parents=True, exist_ok=True)
    problems = []
    for picture, numbers in missing.items():
        try:
            square = on_a_square(get(address(picture)))
        except OSError as error:  # no answer, a refusal, or something that isn't a picture
            problems.append(f"{picture}: {error}")
            if len(problems) == TOO_MANY_PROBLEMS:
                raise SystemExit("\n  ".join(["Stopped, the wiki refuses too much. Run it again later.", *problems]))
            continue
        for number in numbers:
            square.save(folder / f"{number}.webp", lossless=True)
    return problems


def main() -> None:
    listed = {row["id"] for row in read(ITEMS)}
    items = [item for item in live_items() if item["id"] in listed]
    wiki = WikiClient(WIKI, USER_AGENT, sleep_s=1)
    entries = wiki.bucket("infobox_item", ["page_name", "image", "page_name_sub"], "page_name_sub")
    pages = {entry["page_name"] for entry in entries}
    new_titles: dict[str, str] = {}
    for titles in chunks(sorted({item["title"] for item in items} - pages), WIKITEXT_BATCH):
        new_titles.update({old: new for old, new in wiki.redirect_targets(titles).items() if new})

    def get(url: str) -> bytes:
        time.sleep(PAUSE)
        answer = wiki.session.get(url, timeout=30)
        answer.raise_for_status()
        return answer.content

    pictures, without = best_pictures(items, entries, new_titles)
    print(f"Without a picture: {len(without)}", *without, sep="\n  ")
    problems = download(pictures, PICTURES, get)
    print(f"Not saved: {len(problems)}", *problems, sep="\n  ")
    print(f"{len(list(PICTURES.glob('*.webp')))} pictures in {PICTURES}")


if __name__ == "__main__":
    main()
