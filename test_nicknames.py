import contextlib
import io
import json
import tempfile
import unittest
from pathlib import Path
from unittest import mock

import nicknames as script
from nicknames import other_names, own_nicknames, search_names, with_own
from test_item_list import item

# Some of the names that lead to these pages on the wiki, read on 2027-01-01.
WIKI = {
    "Bow of the Last Guardian": ["Blg", "Bolg", "T95 bow", "Bow of the Last Guardian (broken)", "Last guardian"],
    "Seren godbow": ["Sgb", "SGB", "Seren-Götterbogen", "Sgb spec", "Godbow"],
    "Essence of Finality amulet": ["Eof", "Eofa", "Eof rs3"],
    "Abyssal whip": ["Abby whip", "How to clean whip", "Dyed whip", "Coloured whip", "Whip\\"],
    "Third age platebody": ["3rd age platebody", "3a pl8"],
    "Karil's top": ["Karils top 50", "Karil top"],
    "Virtus mask": ["Virtus mask (broken)", "Virtus hood"],
    "Virtus wand": ["Virtus wand (used)", "V wand", "Vwand"],
    "Amulet of glory": ["Recharge glory", "Uncharged glory", "Ammy of glory"],
    "Amulet of souls": ["Repair amulet of souls"],
    "Darklight": ["Upgraded darklight"],
    "Black mask": ["Black mask drop"],
    "Battle-mage boots": ["Battle-mage boots (cosmetic)"],
    "Fungal visor": ["Fungal visor (degraded)"],
    "Yew longbow": ["Yew shieldbow", "Yl", "Yes longbow"],
    "Bronze dagger": ["Noob dagger", "Br'ze dag"],
    "Warpriest of Bandos helm": ["Warpriest of Bandos helm (25)", "Warpriests of Bandos helm"],
}


def found(names, tiers=None, pages=None):
    """The nicknames of these names, each on the wiki page with its own name unless told otherwise."""
    rows = search_names({name: (pages or {}).get(name, name) for name in names}, WIKI, tiers or {})
    return {row["name"]: row["nicknames"] for row in rows}


class WikiNamesTest(unittest.TestCase):
    def test_what_players_call_it(self):
        self.assertEqual(found(["Bow of the Last Guardian", "Seren godbow", "Essence of Finality amulet"]),
                         {"Bow of the Last Guardian": ["blg", "bolg", "t95 bow"], "Seren godbow": ["sgb", "sgb spec"],
                          "Essence of Finality amulet": ["eof", "eofa"]})

    def test_notes_are_left_out(self):
        self.assertEqual(found(["Abyssal whip", "Virtus mask", "Virtus wand", "Amulet of glory"]),
                         {"Abyssal whip": ["abby whip"], "Virtus mask": ["virtus hood"], "Virtus wand": ["vwand"],
                          "Amulet of glory": ["ammy of glory"]})
        self.assertEqual(found(["Amulet of souls", "Darklight", "Black mask", "Battle-mage boots", "Fungal visor"]), {})

    def test_numbers_only_count_when_they_are_not_a_charge(self):
        self.assertEqual(found(["Third age platebody"]), {"Third age platebody": ["3rd age platebody", "3a pl8"]})
        self.assertEqual(found(["Karil's top"]), {})

    def test_name_of_another_item_is_left_out(self):
        names = [f"Warpriest of Bandos helm ({level})" for level in (25, 75)]
        pages = dict.fromkeys(names, "Warpriest of Bandos helm")
        self.assertEqual(found(names, pages=pages), dict.fromkeys(names, ["warpriests of bandos helm"]))
        self.assertEqual(found(["Yew longbow", "Yew shieldbow"]), {"Yew longbow": ["yes longbow"]})

    def test_low_tier_items_only_keep_short_ones(self):
        self.assertEqual(found(["Bronze dagger"], {"Bronze dagger": 1}), {"Bronze dagger": ["brze dag"]})
        self.assertEqual(found(["Bronze dagger"]), {"Bronze dagger": ["noob dagger", "brze dag"]})


class OwnNamesTest(unittest.TestCase):
    NAMES = ["Bow of the Last Guardian", "Seren godbow", "Ek-ZekKil"]

    def test_lines_of_your_list(self):
        own = own_nicknames("# a note\n\nbow of the last guardian: BOLG, Last Bow,\nEk ZekKil: zuk's sword\n",
                            self.NAMES)
        self.assertEqual(own, {"Bow of the Last Guardian": ["bolg", "last bow"], "Ek-ZekKil": ["zuks sword"]})

    def test_two_lines_for_one_name_and_a_name_with_a_colon(self):
        arrav = "Shield of Arrav (Dimension of Disaster: Curse of Arrav)"
        own = own_nicknames(f"Seren godbow: crystal\n{arrav}: arrav\nseren godbow: rain bow", [arrav, *self.NAMES])
        self.assertEqual(own, {"Seren godbow": ["crystal", "rain bow"], arrav: ["arrav"]})

    def test_a_line_that_leads_nowhere_stops_the_script(self):
        for line in ("Bow of the Lost Guardian: bolg", "Seren godbow sgb", "Seren godbow:"):
            with self.subTest(line), self.assertRaisesRegex(SystemExit, line):
                own_nicknames(f"Ek-ZekKil: ezk\n{line}", self.NAMES)

    def test_yours_wins_from_the_wiki(self):
        rows = [{"name": "Bow of the Last Guardian", "nicknames": ["bolg", "last bow"]},
                {"name": "Seren godbow", "nicknames": ["sgb"]}]
        self.assertEqual(with_own(rows, {"Ek-ZekKil": ["last bow"], "Bow of the Last Guardian": ["blg", "bolg"],
                                         "Abyssal whip": ["sgb"]}),
                         [{"name": "Abyssal whip", "nicknames": ["sgb"]},
                          {"name": "Bow of the Last Guardian", "nicknames": ["blg", "bolg"]},
                          {"name": "Ek-ZekKil", "nicknames": ["last bow"]}])


class FakeWiki:
    """Gives the names of a page one at a time, like the wiki does with long lists. Magic shieldbow was renamed."""

    PAGES = {"Magic longbow": ["Magic long", "Mage long"], "Seren godbow": ["Sgb"]}

    def get(self, question):
        titles = question["titles"].split("|")
        moved = {"Magic shieldbow": "Magic longbow"} if "redirects" in question else {}
        part = int(question.get("rdcontinue", 0))
        pages = [{"title": title, "redirects": [{"title": name} for name in self.PAGES[title][part:part + 1]]}
                 if title in self.PAGES else {"title": title, "missing": True}
                 for title in (moved.get(title, title) for title in titles)]
        more = {"continue": {"rdcontinue": str(part + 1)}} if part == 0 else {}
        return {"query": {"redirects": [{"from": old, "to": new} for old, new in moved.items() if old in titles],
                          "pages": pages}, **more}


class AskTest(unittest.TestCase):
    def test_which_page_each_name_has(self):
        live = [item(1, "Exquisite 2h sword (40)", title="Exquisite 2h sword"), item(2, "Not in the list"),
                item(3, "Blessed dragonhide body (Zaros)", title="Blessed dragonhide body")]
        rows = [{"id": 1, "name": "Exquisite 2h sword (40)", "tier": 36}, {"id": 3, "name": "Blessed dragonhide body"}]
        things = {"abilities?style=RANGED": ["Ranged", "Snipe"], "abilities?style=MELEE": ["Attack", "Weaken"],
                  "abilities?style=MAGIC": ["Magic"], "abilities?style=NECROMANCY": ["Necromancy"],
                  "prayers": ["Piety"], "spells": ["Fire Surge"], "perks": ["Demon Slayer", "Dragon Slayer"]}

        def site(address, timeout):
            names = things[address.removeprefix(f"{script.API}/")]
            return mock.Mock(**{"json.return_value": [{"name": name} for name in names]})

        with (mock.patch.object(script, "live_items", lambda: live),
              mock.patch.object(script, "read", lambda path: rows), mock.patch("requests.get", site)):
            pages, tiers = script.live_pages()
        self.assertEqual(pages, {"Exquisite 2h sword (40)": "Exquisite 2h sword",
                                 "Blessed dragonhide body": "Blessed dragonhide body",
                                 "Ranged": "Ranged (ability)", "Snipe": "Snipe", "Attack": "Attack (ability)",
                                 "Weaken": "Weaken (special attack)", "Magic": "Magic (ability)",
                                 "Necromancy": "Necromancy (ability)", "Piety": "Piety", "Fire Surge": "Fire Surge",
                                 "Demon Slayer": "Demon Slayer (perk)", "Dragon Slayer": "Dragon Slayer (perk)"})
        self.assertEqual(tiers, {"Exquisite 2h sword (40)": 36})

    def test_items_without_a_tier_or_with_an_effect_are_not_low_ones(self):
        rows = [{"id": 1, "name": "Ring of death"},
                {"id": 2, "name": "Void ranger helm", "tier": 42, "effects": ["VOID"]}]
        with (mock.patch.object(script, "live_items", lambda: []), mock.patch.object(script, "read", lambda path: rows),
              mock.patch("requests.get", return_value=mock.Mock(**{"json.return_value": []}))):
            self.assertEqual(script.live_pages()[1], {})

    def test_long_answers_and_renamed_pages(self):
        self.assertEqual(other_names(FakeWiki(), ["Magic shieldbow", "Made up bow", "Seren godbow"]),
                         {"Magic shieldbow": ["Magic long", "Mage long"], "Made up bow": [], "Seren godbow": ["Sgb"]})

    def test_nothing_is_written_when_too_much_disappears(self):
        with tempfile.TemporaryDirectory() as folder:
            out = Path(folder, "nicknames.json")
            own = Path(folder, "nicknames.txt")
            own.write_text("Seren godbow: crystal rain bow")
            before = json.dumps([{"name": f"Item {number}", "nicknames": ["x"]} for number in range(51)])
            out.write_text(before)
            with (mock.patch.multiple(script, OUT=out, OWN=own), mock.patch.object(script, "WikiClient"),
                  mock.patch.object(script, "live_pages", lambda: ({"Seren godbow": "Seren godbow"}, {})),
                  mock.patch.object(script, "other_names", lambda wiki, pages: WIKI),
                  contextlib.redirect_stdout(io.StringIO())):
                with self.assertRaises(SystemExit):
                    script.main()
                self.assertEqual(out.read_text(), before)
                out.write_text("[]")
                script.main()
                self.assertEqual(json.loads(out.read_text()),
                                 [{"name": "Seren godbow", "nicknames": ["crystal rain bow", "sgb", "sgb spec"]}])


if __name__ == "__main__":
    unittest.main()
