import contextlib
import io
import itertools
import json
import tempfile
import unittest
from pathlib import Path
from unittest import mock

import item_list as script
from item_list import differences, item_list, named_by_items
from item_sets import fetch_sets, item_sets
from test_item_list import item

# Shortened from the wiki's own pages, read on 2027-01-01. Only the fields that say what belongs together are left.
TORVA = """{{Infobox Set
|name = Torva armour
|release = [[10 January]] [[2011]]
|head = Torva full helm
|body = Torva platebody
|legs = Torva platelegs
|hands = Torva gloves
|feet = Torva boots
}}
'''Torva armour''' is a set of [[Ancient Warriors' equipment|ancient armour]]."""
DHAROK = """{{Infobox Set
|name = Dharok's equipment
|head = Dharok's helm
|body = Dharok's platebody
|legs = Dharok's platelegs
|2hand = Dharok's greataxe
}}"""
AHRIM = """{{Infobox Set
|name = Ahrim's armour
|head = Ahrim's hood
|body = Ahrim's robe top
|legs = Ahrim's robe skirt
|2hand = Ahrim's staff
}}"""
TUSKA = "".join("""{{Infobox Set
|name = Warpriest of Tuska armour (%d)
|head = Warpriest of Tuska helm
|body = Warpriest of Tuska cuirass
}}""" % level for level in (25, 75))
NECROMANCER = """{{Infobox Set
|name = First Necromancer's equipment
|head = Crown of the First Necromancer
|body = Robe top of the First Necromancer
|legs = Robe bottom of the First Necromancer
|mhand = Omni guard
|ohand = Soulbound lantern
}}"""
BRONZE = """{{Infobox Set
|name = Bronze equipment
|head = Bronze full helm
|headalt = Bronze med helm
|body = Bronze platebody
|legs = Bronze platelegs
|legsalt = Bronze plateskirt
}}"""
LUNAR = "".join("""{{Infobox Set
|name = Lunar robes%s
|head = Lunar helm%s
|body = Lunar torso%s
}}""" % (colour, colour, colour) for colour in ("", " (blue)"))
ATHLETE = """{{Infobox Set
|name = Bronze athlete's outfit
|head = Bronze athlete's hat
|body = Bronze athlete's shirt
}}"""


numbers = itertools.count(1)


def armour(names, page=None, **fields):
    """{"Torva full helm": "HEAD"} -> items as the live site returns them."""
    return [live_item(name, slot, page, **fields) for name, slot in names.items()]


def live_item(name, slot, page=None, **fields):
    return item(next(numbers), name, title=page or name, slot=slot, **{"tier": 80, **fields})


def found(items, sets=None, weapons=None):
    """What the script makes of these live items and wiki pages."""
    return item_sets(item_list(items), items, sets or {}, weapons or {})


def outfits(items, text):
    sets, _ = found(items, {"A page": text})
    return [(row["name"], row["items"]) for row in sets]


def pairs(items, **pages):
    result, _ = found(items, weapons={name.replace("_", " "): text for name, text in pages.items()})
    return [row["items"] for row in result]


class SetsTest(unittest.TestCase):
    def test_pieces_come_from_the_wikis_box_in_the_order_they_are_worn(self):
        # wiki: Torva armour. The boots come first here, to show that the order isn't the site's.
        items = armour({"Torva boots": "BOOTS", "Torva gloves": "GLOVES", "Torva platelegs": "LEGS",
                        "Torva platebody": "BODY", "Torva full helm": "HEAD"})
        self.assertEqual(outfits(items, TORVA), [("Torva", [
            "Torva full helm", "Torva platebody", "Torva platelegs", "Torva gloves", "Torva boots"])])

    def test_pieces_may_have_different_tiers(self):
        # wiki: Dragon Rider armour. Its boots are a lower tier on the site, which the names alone had missed.
        items = [live_item("Dragon Rider body", "BODY", tier=70), live_item("Dragon Rider boots", "BOOTS", tier=60)]
        box = "{{Infobox Set|name=Dragon Rider armour|body=Dragon Rider body|feet=Dragon Rider boots}}"
        self.assertEqual(outfits(items, box), [("Dragon Rider", ["Dragon Rider body", "Dragon Rider boots"])])

    def test_dharoks_set_includes_the_weapon_its_effect_needs(self):
        # wiki: the set effect needs all four pieces, and so does hasFullBarrowsSet in the calculator
        items = armour({"Dharok's helm": "HEAD", "Dharok's platebody": "BODY", "Dharok's platelegs": "LEGS",
                        "Dharok's greataxe": "TWOHANDED"}, effectSet=["DHAROK"])
        self.assertEqual(outfits(items, DHAROK), [("Dharok's", [
            "Dharok's helm", "Dharok's platebody", "Dharok's platelegs", "Dharok's greataxe"])])

    def test_weapon_without_the_armours_effect_stays_out(self):
        # the calculator has no effect for Ahrim's set, so nothing needs the staff
        items = armour({"Ahrim's hood": "HEAD", "Ahrim's robe top": "BODY", "Ahrim's robe skirt": "LEGS",
                        "Ahrim's staff": "TWOHANDED"})
        self.assertEqual(outfits(items, AHRIM),
                         [("Ahrim's", ["Ahrim's hood", "Ahrim's robe top", "Ahrim's robe skirt"])])

    def test_pieces_have_the_version_that_the_sets_name_says(self):
        # wiki: one page per piece, with the versions (25), (50) and (75)
        items = [live_item(f"Warpriest of Tuska {piece} ({level})", slot, f"Warpriest of Tuska {piece}", tier=level)
                 for piece, slot in (("helm", "HEAD"), ("cuirass", "BODY")) for level in (25, 75)]
        self.assertEqual(outfits(items, TUSKA), [
            ("Warpriest of Tuska (25)", ["Warpriest of Tuska helm (25)", "Warpriest of Tuska cuirass (25)"]),
            ("Warpriest of Tuska (75)", ["Warpriest of Tuska helm (75)", "Warpriest of Tuska cuirass (75)"])])

    def test_piece_named_with_its_version_is_found_by_that_name(self):
        # wiki: Starfire magic equipment 1. The set's name ends in 1 and the pieces' names in (1).
        items = [live_item(f"Starfire {piece} ({level})", slot, f"Starfire {piece}", tier=tier)
                 for piece, slot in (("hood", "HEAD"), ("robe", "BODY")) for level, tier in ((1, 5), (40, 40))]
        box = "{{Infobox Set|name=Starfire magic equipment 1|head=Starfire hood (1)|body=Starfire robe (1)}}"
        self.assertEqual(outfits(items, box), [("Starfire magic 1", ["Starfire hood (1)", "Starfire robe (1)"])])

    def test_box_without_a_name_gets_the_pages_name(self):
        # wiki: Academy ranged equipment
        items = armour({"Academy cowl": "HEAD", "Academy body": "BODY"})
        sets, _ = found(items, {"Academy ranged equipment": "{{Infobox Set|head=Academy cowl|body=Academy body}}"})
        self.assertEqual(sets, [{"name": "Academy ranged", "items": ["Academy cowl", "Academy body"]}])

    def test_one_piece_is_no_set(self):
        # wiki: Raider equipment
        items = armour({"Raider chainbody": "BODY"})
        self.assertEqual(outfits(items, "{{Infobox Set|name=Raider equipment|body=Raider chainbody}}"), [])

    def test_sets_are_in_order_of_name(self):
        items = armour({"Academy cowl": "HEAD", "Academy body": "BODY",
                        "Abyssal hood": "HEAD", "Zuriel's robe": "BODY"})
        boxes = ("{{Infobox Set|name=Zuriel's armour|head=Abyssal hood|body=Zuriel's robe}}"
                 "{{Infobox Set|name=Academy armour|head=Academy cowl|body=Academy body}}")
        self.assertEqual([name for name, _ in outfits(items, boxes)], ["Academy", "Zuriel's"])

    def test_heads_the_box_leaves_out_give_sets_too(self):
        # wiki: the mask's own page says it gives "the same bonuses and set effect" as the crown, and that both together
        # make the visage
        items = armour({"Crown of the First Necromancer": "HEAD", "Visage of the First Necromancer": "HEAD",
                        "Misalionar's death mask": "HEAD",
                        "Robe top of the First Necromancer": "BODY", "Robe bottom of the First Necromancer": "LEGS"})
        robes = ["Robe top of the First Necromancer", "Robe bottom of the First Necromancer"]
        self.assertEqual(outfits(items, NECROMANCER), [
            ("First Necromancer's", ["Crown of the First Necromancer", *robes]),
            ("First Necromancer's", ["Misalionar's death mask", *robes]),
            ("First Necromancer's", ["Visage of the First Necromancer", *robes])])

    def test_second_choices_go_together(self):
        # wiki: Bronze equipment. The platebody has no second choice here, so both sets have it.
        items = armour({"Bronze full helm": "HEAD", "Bronze med helm": "HEAD", "Bronze platebody": "BODY",
                        "Bronze platelegs": "LEGS", "Bronze plateskirt": "LEGS"})
        self.assertEqual(outfits(items, BRONZE), [
            ("Bronze", ["Bronze full helm", "Bronze platebody", "Bronze platelegs"]),
            ("Bronze", ["Bronze med helm", "Bronze platebody", "Bronze plateskirt"])])

    def test_third_helm_goes_with_the_first_legs(self):
        # wiki: Obsidian equipment names two helms and two pieces for the legs. The ranger helm is only on its own page.
        items = armour({"Obsidian warrior helm": "HEAD", "Obsidian mage helm": "HEAD", "Obsidian ranger helm": "HEAD",
                        "Obsidian platelegs": "LEGS", "Obsidian plateskirt": "LEGS"})
        box = ("{{Infobox Set|name=Obsidian equipment|head=Obsidian warrior helm|headalt=Obsidian mage helm"
               "|legs=Obsidian platelegs|legsalt=Obsidian plateskirt}}")
        self.assertEqual(outfits(items, box), [
            ("Obsidian", ["Obsidian mage helm", "Obsidian plateskirt"]),
            ("Obsidian", ["Obsidian ranger helm", "Obsidian platelegs"]),
            ("Obsidian", ["Obsidian warrior helm", "Obsidian platelegs"])])

    def test_set_in_another_colour_is_left_to_the_plain_one(self):
        # the user's decision of 2026-12-31: a dyed item counts as the plain one
        items = armour({"Lunar helm": "HEAD", "Lunar torso": "BODY",
                        "Lunar helm (blue)": "HEAD", "Lunar torso (blue)": "BODY"})
        sets, problems = found(items, {"Lunar equipment": LUNAR})
        self.assertEqual(sets, [{"name": "Lunar", "items": ["Lunar helm", "Lunar torso"]}])
        self.assertEqual(problems, [])

    def test_golden_set_is_left_out_even_if_one_piece_has_no_plain_version(self):
        # wiki: Golden Linza the Disgraced's equipment. The list keeps the golden helmet, because there is no plain one.
        items = armour({"Golden Linza's helmet": "HEAD", "Golden Linza's cuirass": "BODY", "Linza's cuirass": "BODY"})
        box = ("{{Infobox Set|name=Golden Linza the Disgraced's equipment|head=Golden Linza's helmet"
               "|body=Golden Linza's cuirass}}")
        self.assertEqual(found(items, {"Linza the Disgraced's equipment": box}), ([], []))

    def test_colour_is_left_out_of_the_name_when_the_pieces_have_none(self):
        # wiki: First tower robes only exist in colours, one box each. The item list keeps one row for all of them.
        items = [live_item(f"First tower {piece} ({colour})", slot, tier=10)
                 for piece, slot in (("hat", "HEAD"), ("robe top", "BODY")) for colour in ("blue", "red")]
        boxes = "".join("{{Infobox Set|name=First tower robes (%s)|head=First tower hat (%s)"
                        "|body=First tower robe top (%s)}}" % (colour, colour, colour) for colour in ("blue", "red"))
        self.assertEqual(outfits(items, boxes), [("First tower", ["First tower hat", "First tower robe top"])])

    def test_clothes_that_change_no_damage_are_left_out_without_a_warning(self):
        self.assertEqual(found([], {"Bronze athlete's outfit": ATHLETE}), ([], []))

    def test_missing_piece_and_wrong_slot_are_reported_and_left_out(self):
        items = armour({"Torva full helm": "HEAD", "Torva platebody": "BODY", "Torva platelegs": "LEGS",
                        "Torva gloves": "BOOTS"})
        sets, problems = found(items, {"Torva armour": TORVA})
        self.assertEqual(sets, [{"name": "Torva",
                                 "items": ["Torva full helm", "Torva platebody", "Torva platelegs"]}])
        self.assertEqual(problems, ["Torva armour: Torva gloves is BOOTS, not GLOVES",
                                    "Torva armour: Torva boots doesn't match one item in the list"])

    def test_set_whose_pieces_have_versions_that_it_does_not_name_is_reported(self):
        # wiki: Skirmisher armour has one box, but the site has each piece at five levels
        items = [live_item(f"Skirmisher helm ({level})", "HEAD", "Skirmisher helm", tier=level) for level in (20, 30)]
        box = "{{Infobox Set|name=Skirmisher armour|head=Skirmisher helm}}"
        self.assertEqual(found(items, {"Skirmisher armour": box}),
                         ([], ["Skirmisher armour: Skirmisher helm doesn't match one item in the list"]))

    def test_no_guess_between_two_items_on_one_page(self):
        items = [live_item("Fine hood", "HEAD", "Hood"), live_item("Rough hood", "HEAD", "Hood")]
        self.assertEqual(found(items, {"Hoods": "{{Infobox Set|name=Hoods|head=Hood}}"}),
                         ([], ["Hoods: Hood doesn't match one item in the list"]))


class PairsTest(unittest.TestCase):
    def test_off_hand_with_a_name_of_its_own(self):
        items = [live_item("Roar of Awakening", "MAINHAND"), live_item("Ode to Deceit", "OFFHAND")]
        pages = {"Roar_of_Awakening": "{{Variant|offhand=Ode to Deceit|barrows|shadow}}"}
        self.assertEqual(pairs(items, **pages), [["Roar of Awakening", "Ode to Deceit"]])

    def test_link_from_the_off_hands_page(self):
        items = [live_item("Roar of Awakening", "MAINHAND"), live_item("Ode to Deceit", "OFFHAND")]
        pages = {"Ode_to_Deceit": "{{Variant|mainhand=Roar of Awakening|barrows|shadow}}"}
        self.assertEqual(pairs(items, **pages), [["Roar of Awakening", "Ode to Deceit"]])

    def test_link_between_two_hands_is_read_whatever_its_direction(self):
        # wiki: Chaotic guard and Chaotic lantern both call the other their off-hand
        items = [live_item("Chaotic guard", "MAINHAND"), live_item("Chaotic lantern", "OFFHAND")]
        pages = {"Chaotic_guard": "{{variant|off-hand=chaotic lantern|augmented}}",
                 "Chaotic_lantern": "{{variant|off-hand=chaotic guard|augmented}}"}
        self.assertEqual(pairs(items, **pages), [["Chaotic guard", "Chaotic lantern"]])

    def test_capitals_and_dashes_in_the_link_make_no_difference(self):
        # wiki: Chaotic longsword says Off-hand, other pages say off-hand or offhand
        items = [live_item("Chaotic longsword", "MAINHAND"), live_item("Off-hand chaotic longsword", "OFFHAND")]
        for link in ("Off-hand", "off-hand", "offhand"):
            with self.subTest(link=link):
                self.assertEqual(pairs(items, Chaotic_longsword="{{Variant|%s|Augmented}}" % link),
                                 [["Chaotic longsword", "Off-hand chaotic longsword"]])

    def test_link_without_a_name_finds_the_off_hand_of_the_same_level(self):
        # wiki: Serpentine rapier, whose page only says {{Variant|off-hand}}
        items = [live_item(f"{hand} ({level})", slot, hand, tier=level) for level in (20, 40)
                 for hand, slot in (("Serpentine rapier", "MAINHAND"), ("Off-hand serpentine rapier", "OFFHAND"))]
        self.assertEqual(pairs(items, Serpentine_rapier="{{Variant|off-hand}}"), [
            ["Serpentine rapier (20)", "Off-hand serpentine rapier (20)"],
            ["Serpentine rapier (40)", "Off-hand serpentine rapier (40)"]])

    def test_metal_weapon_that_only_says_both_hands_exist(self):
        # wiki: Adamant off hand longsword + 1
        items = [live_item("Adamant longsword + 1", "MAINHAND"),
                 live_item("Adamant off hand longsword + 1", "OFFHAND")]
        pages = {"Adamant longsword + 1": "{{Variant|msoh=true}}",
                 "Adamant off hand longsword + 1": "{{Variant|msoh=true}}"}
        self.assertEqual(pairs(items, **pages), [["Adamant longsword + 1", "Adamant off hand longsword + 1"]])

    def test_pair_named_in_a_set_box(self):
        items = [live_item("Omni guard", "MAINHAND"), live_item("Soulbound lantern", "OFFHAND")]
        sets, _ = found(items, {"First Necromancer's equipment": NECROMANCER})
        self.assertEqual(sets, [{"items": ["Omni guard", "Soulbound lantern"]}])

    def test_shield_is_no_pair(self):
        # wiki's guide for the box: ohand is an off-hand weapon, a shield has a field of its own
        items = [live_item("Granite mace", "MAINHAND"), live_item("Granite shield", "OFFHAND")]
        box = "{{Infobox Set|name=Granite equipment|shield=Granite shield|mhand=Granite mace}}"
        self.assertEqual(found(items, {"Granite equipment": box}), ([], []))


class FakeWiki:
    """Answers like the wiki, which gives a long list of titles in parts."""

    def __init__(self, sets, weapons):
        self.sets, self.pages = sets, {**sets, **weapons}

    def get(self, question):
        titles = sorted(self.sets)
        start = int(question.get("eicontinue", 0))
        more = {"continue": {"eicontinue": str(start + 1)}} if start + 1 < len(titles) else {}
        return {"query": {"embeddedin": [{"title": titles[start]}]}, **more}

    def wikitext(self, titles):
        return {title: (1, self.pages[title]) for title in titles if title in self.pages}


class FetchTest(unittest.TestCase):
    def setUp(self):
        self.items = armour({"Torva full helm": "HEAD", "Torva platebody": "BODY", "Lunar helm": "HEAD",
                             "Lunar torso": "BODY", "Roar of Awakening": "MAINHAND", "Ode to Deceit": "OFFHAND"})
        # 60 more weapons, because the script asks for 50 pages at a time
        self.items += [live_item(f"Blade {number}", "MAINHAND") for number in range(60)]
        self.sets = {"Torva armour": TORVA, "Lunar equipment": LUNAR}
        self.weapons = {f"Blade {number}": "" for number in range(60)} | {
            "Roar of Awakening": "", "Ode to Deceit": "{{Variant|mainhand=Roar of Awakening}}"}

    def test_every_page_is_read(self):
        sets, _ = fetch_sets(item_list(self.items), self.items, FakeWiki(self.sets, self.weapons))
        self.assertEqual([row["items"] for row in sets], [
            ["Lunar helm", "Lunar torso"], ["Torva full helm", "Torva platebody"],
            ["Roar of Awakening", "Ode to Deceit"]])

    def test_page_without_an_answer_stops_the_script(self):
        del self.weapons["Ode to Deceit"]
        with self.assertRaisesRegex(ValueError, "Ode to Deceit"):
            fetch_sets(item_list(self.items), self.items, FakeWiki(self.sets, self.weapons))

    def run_script(self, out):
        wiki = FakeWiki(self.sets, self.weapons)
        with (mock.patch.object(script, "fetch_items", lambda ask: self.items),
              mock.patch.object(script, "WikiClient", lambda *args, **more: wiki),
              mock.patch("sys.argv", ["item_list.py", "--out", str(out)]),
              contextlib.redirect_stdout(io.StringIO())):
            script.main()

    def test_sets_are_written_beside_the_items(self):
        with tempfile.TemporaryDirectory() as folder:
            self.run_script(Path(folder) / "items.json")
            sets = json.loads((Path(folder) / "item-sets.json").read_text("utf-8"))
        self.assertEqual([row.get("name") for row in sets], ["Lunar", "Torva", None])

    def test_nothing_is_written_when_over_50_sets_disappear(self):
        with tempfile.TemporaryDirectory() as folder:
            before = json.dumps([{"name": f"Set {number}", "items": [f"Helm {number}"]} for number in range(51)])
            old = Path(folder) / "item-sets.json"
            old.write_text(before, "utf-8")
            with self.assertRaisesRegex(SystemExit, "Nothing written"):
                self.run_script(Path(folder) / "items.json")
            self.assertEqual(old.read_text("utf-8"), before)
            self.assertFalse((Path(folder) / "items.json").exists())


class ChangesTest(unittest.TestCase):
    def test_new_name_for_the_same_pieces_is_a_change(self):
        pieces = ["Torva full helm", "Torva platebody"]
        old, new = [{"name": "Torva", "items": pieces}], [{"name": "Torva set", "items": pieces}]
        self.assertEqual(differences(named_by_items(old), named_by_items(new))["Changed"],
                         ["Torva full helm, Torva platebody"])

    def test_sets_with_the_same_name_are_told_apart(self):
        legs = {"name": "Bronze", "items": ["Bronze platebody", "Bronze platelegs"]}
        skirt = {"name": "Bronze", "items": ["Bronze platebody", "Bronze plateskirt"]}
        self.assertEqual(differences(named_by_items([legs, skirt]), named_by_items([legs])),
                         {"New": [], "Gone": ["Bronze platebody, Bronze plateskirt"], "Changed": []})


if __name__ == "__main__":
    unittest.main()
