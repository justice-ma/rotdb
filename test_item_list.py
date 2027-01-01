import json
import tempfile
import unittest
from pathlib import Path
from unittest import mock

from item_list import differences, fetch_items, item_list, levels_needed, live_items, looks_incomplete, write


def item(number, name, **fields):
    """An item as the live site returns it. The field values below were read there on 2027-01-01."""
    blank = dict(slot="TWOHANDED", style="NONE", clazz="ALL", type="NONE", tier=None, damageTier=None,
                 accuracyTier=None, strength=None, ranged=None, magic=None, necromancy=None, effectSet=[],
                 requirementsRaw="None")
    return {**blank, "id": number, "name": name, **fields}


def essence(number, name, bonus, effects=("REAPERNECKLACE", "AMULETOFSOULS")):
    return item(number, name, slot="NECK", effectSet=list(effects),
                strength=bonus, ranged=bonus, magic=bonus, necromancy=bonus)


def bolg(number, name):
    return item(number, name, style="ARROW", clazz="RANGED", tier=95, damageTier=95, effectSet=["SHARDABLE"],
                requirementsRaw="{{sc|ranged|95}}")


def helm(number, name, tier):
    return item(number, name, slot="HEAD", tier=tier, requirementsRaw="{{sc|defence|%d}}" % tier)


def shield(number, colour, clazz):
    return item(number, f"Broodoo shield ({colour})", slot="OFFHAND", clazz=clazz, type="SHIELD", tier=25)


def names_and_copies(items):
    return {row["name"]: row.get("copies", []) for row in item_list(items)}


class CopiesTest(unittest.TestCase):
    # The user's decision of 2026-12-31: dyed, Lucky, golden and inverted items count as the plain item, and a version
    # with other bonuses keeps its own row. Augmented items joined the copies with the plan of 2027-01-01.

    def test_dyed_item_is_a_copy_even_when_the_site_forgot_its_effects(self):
        plain = essence(3395, "Essence of Finality amulet", 55.7)
        blue = essence(9465, "Essence of Finality amulet (blue)", 55.7, effects=())
        self.assertEqual(names_and_copies([blue, plain]), {"Essence of Finality amulet": [9465]})

    def test_version_with_higher_bonuses_keeps_its_own_row(self):
        items = [essence(3395, "Essence of Finality amulet", 55.7),
                 essence(3399, "Essence of Finality amulet (or)", 58.6)]
        self.assertEqual(names_and_copies(items),
                         {"Essence of Finality amulet": [], "Essence of Finality amulet (or)": []})

    def test_augmented_and_dyed_bow_is_a_copy_of_the_bow(self):
        items = [bolg(1785, "Bow of the Last Guardian"), bolg(9764, "Augmented Bow of the Last Guardian"),
                 bolg(9768, "Augmented Bow of the Last Guardian (Third Age)"),
                 bolg(10470, "Bow of the Last Guardian (Barrows)")]
        self.assertEqual(names_and_copies(items), {"Bow of the Last Guardian": [9764, 9768, 10470]})

    def test_golden_item_joins_the_plain_one_of_its_own_tier(self):
        items = [helm(4101, "Golden warpriest of Bandos helm", 75), helm(8891, "Warpriest of Bandos helm (25)", 25),
                 helm(11176, "Warpriest of Bandos helm (75)", 75)]
        self.assertEqual(names_and_copies(items),
                         {"Warpriest of Bandos helm (25)": [], "Warpriest of Bandos helm (75)": [4101]})

    def test_golden_item_without_a_plain_one_keeps_its_name(self):
        cane = item(4022, "Golden cane", style="CRUSH", clazz="MELEE", tier=5)
        self.assertEqual(names_and_copies([cane]), {"Golden cane": []})

    def test_colours_stay_when_they_tell_items_apart(self):
        # wiki: each Broodoo shield serves another combat style
        items = [shield(1896, "blue", "MELEE"), shield(1897, "green", "MAGIC"), shield(1898, "orange", "RANGED")]
        self.assertEqual(names_and_copies(items),
                         {"Broodoo shield (blue)": [], "Broodoo shield (green)": [], "Broodoo shield (orange)": []})

    def test_cosmetic_dyes_and_removed_helmets_are_copies(self):
        # wiki: (frozen) is "purely cosmetic"; helmets that held scrolls were replaced by the plain ones on 4 June 2018
        rapier = dict(slot="MAINHAND", clazz="MELEE", tier=80)
        helmet = dict(slot="HEAD", clazz="ALL", tier=85)
        items = [item(2060, "Chaotic rapier", style="STAB", **rapier), item(2061, "Chaotic rapier (frozen)", **rapier),
                 item(2304, "Corrupted slayer helmet", effectSet=["SLAYERHELM", "CORRUPTED"], **helmet),
                 item(9541, "Corrupted slayer helmet (c) (blue)", **helmet),
                 item(9555, "Corrupted slayer helmet (ef)", **helmet)]
        self.assertEqual(names_and_copies(items), {"Chaotic rapier": [2061], "Corrupted slayer helmet": [9541, 9555]})

    def test_versions_with_the_same_damage_share_one_row(self):
        # wiki: heraldic helmets "have exactly the same stats"
        items = [helm(7047, "Rune heraldic helm ('horse')", 50), helm(7053, "Rune heraldic helm (Jogre)", 50)]
        self.assertEqual(names_and_copies(items), {"Rune heraldic helm": [7047]})

    def test_version_keeps_its_bracket_when_the_plain_item_is_something_else(self):
        plain, imbued = item(6120, "Onyx ring", slot="RING"), item(6121, "Onyx ring (i)", slot="RING", ranged=26.2)
        self.assertEqual(names_and_copies([plain, imbued]), {"Onyx ring (i)": []})

    def test_sighted_bow_keeps_its_own_row(self):
        # wiki: tier 80 damage for both, but tier 85 accuracy with the sight
        bow = dict(style="ARROW", clazz="RANGED", tier=90, damageTier=80)
        items = [item(9460, "Elder longbow", accuracyTier=80, **bow),
                 item(9461, "Elder longbow (sighted)", accuracyTier=85, **bow)]
        self.assertEqual(names_and_copies(items), {"Elder longbow": [], "Elder longbow (sighted)": []})

    def test_golden_barrows_piece_keeps_its_own_row(self):
        # wiki, Amulet of the forsaken: "The effect does not work with golden Barrows equipment."
        helmet = dict(slot="HEAD", clazz="MELEE", type="TANK", tier=70)
        items = [item(2809, "Dharok's helm", effectSet=["DHAROK"], **helmet),
                 item(4018, "Golden Dharok's helm", effectSet=["DHAROK", "GOLDENBARROWS"], **helmet)]
        self.assertEqual(names_and_copies(items), {"Dharok's helm": [], "Golden Dharok's helm": []})

    def test_inverted_cape_is_a_copy(self):
        cape = dict(slot="CAPE", type="POWER_HYBRID", tier=75, strength=22.5, ranged=22.5)
        items = [item(4690, "Inverted Ranged master cape", **cape),
                 item(6666, "Ranged master cape", effectSet=["RANGEDCAPE"], **cape)]
        self.assertEqual(names_and_copies(items), {"Ranged master cape": [4690]})

    def test_shared_row_keeps_a_bracket_when_the_short_name_is_another_item(self):
        # the plain ring is live but changes no damage, so its name would promise the wrong ring; (charged) is made up
        bonus = dict(slot="RING", ranged=26.2)
        items = [item(6120, "Onyx ring", slot="RING"), item(6121, "Onyx ring (i)", **bonus),
                 item(6122, "Onyx ring (charged)", **bonus)]
        self.assertEqual(names_and_copies(items), {"Onyx ring (i)": [6122]})


class RowsTest(unittest.TestCase):
    def test_levels_are_read_from_the_wikis_notation(self):
        self.assertEqual(levels_needed("{{sc|ranged|95}}"), {"ranged": 95})
        self.assertEqual(levels_needed("{{sc|defence|75}}, {{sc|prayer|80}}"), {"defence": 75})
        self.assertEqual(levels_needed(None), {})

    def test_hybrid_armour_shows_the_level_it_needs(self):
        # stored as tier 100; the robe needs 85
        needs = "{{sc|magic|85}}, {{sc|strength|85}}, {{sc|defence|85}}"
        robe = item(1424, "Battle-mage robe", slot="BODY", tier=100, requirementsRaw=needs)
        self.assertEqual(item_list([robe])[0]["tier"], 85)

    def test_helmet_with_a_tier_above_its_level_keeps_the_tier(self):
        # wiki: "a tier 85 slayer helmet requiring level 70 Defence"
        helmet = item(2304, "Corrupted slayer helmet", slot="HEAD", tier=85, requirementsRaw="{{sc|defence|70}}")
        self.assertEqual(item_list([helmet])[0]["tier"], 85)

    def test_item_that_changes_no_damage_is_left_out(self):
        self.assertEqual(item_list([item(6120, "Onyx ring", slot="RING", clazz=None)]), [])

    def test_item_with_only_an_effect_is_listed(self):
        # live: no tier and no bonus, but the calculator gives it extra damage
        amulet = item(319, "Amulet of zealots", slot="NECK", effectSet=["ZEALOTS"])
        self.assertEqual(names_and_copies([amulet]), {"Amulet of zealots": []})

    def test_wiki_overview_page_is_left_out(self):
        self.assertEqual(item_list([item(7556, "Shieldbow", tier=5)]), [])

    def test_row_leaves_empty_fields_out(self):
        whip = item(56, "Abyssal whip", slot="MAINHAND", style="SLASH", clazz="MELEE", tier=70,
                    requirementsRaw="{{sc|attack|70}}")
        self.assertEqual(item_list([whip]), [{"id": 56, "name": "Abyssal whip", "slot": "MAINHAND", "style": "SLASH",
                                              "class": "MELEE", "tier": 70, "needs": {"attack": 70}}])

    def test_row_holds_type_effects_and_copies(self):
        helmet = dict(slot="HEAD", clazz="MELEE", tier=70, effectSet=["DHAROK"],
                      requirementsRaw="{{sc|defence|70}}")
        items = [item(2809, "Dharok's helm", type="TANK", **helmet), item(5040, "Lucky Dharok's helm", **helmet)]
        self.assertEqual(item_list(items), [{
            "id": 2809, "name": "Dharok's helm", "slot": "HEAD", "class": "MELEE", "type": "TANK", "tier": 70,
            "needs": {"defence": 70}, "effects": ["DHAROK"], "copies": [5040]}])

    def test_tier_1_item_without_a_bonus_is_left_out(self):
        self.assertEqual(item_list([item(346, "Anger battleaxe", style="SLASH", clazz="MELEE", tier=1)]), [])


class FetchTest(unittest.TestCase):
    def test_an_answer_that_is_no_list_stops_the_script(self):
        with self.assertRaises(ValueError):
            fetch_items(lambda numbers: {"message": "Too many requests"})

    def test_items_after_a_gap_of_a_thousand_numbers_are_found(self):
        live = {3: "Dark bow", 1900: "Abyssal whip"}
        found = fetch_items(lambda numbers: [{"id": n, "name": live[n]} for n in numbers if n in live])
        self.assertEqual([i["id"] for i in found], [3, 1900])

    def test_items_are_asked_from_the_site(self):
        site = mock.Mock(headers={})
        site.post.side_effect = lambda url, json, timeout: mock.Mock(
            **{"json.return_value": [item(n, "Adamant longsword + 1") for n in json if n == 166]})
        with mock.patch("requests.Session", return_value=site), mock.patch("time.sleep"):
            self.assertEqual([found["id"] for found in live_items("https://site")], [166])
        self.assertEqual(site.post.call_args.args, ("https://site/equipment/by-ids",))


class FileTest(unittest.TestCase):
    def test_file_has_one_item_per_line(self):
        rows = [{"id": 1, "name": "Dark bow"}, {"id": 2, "name": "Nature's reprise"}]
        with tempfile.TemporaryDirectory() as folder:
            out = Path(folder) / "data" / "items.json"
            write(rows, out)
            self.assertEqual(json.loads(out.read_text("utf-8")), rows)
            self.assertEqual(len(out.read_text("utf-8").splitlines()), 4)

    def test_differences_name_what_is_new_gone_and_changed(self):
        same = {"id": 3, "name": "Zaryte bow"}
        before = [{"id": 1, "name": "Dark bow", "tier": 70}, {"id": 2, "name": "Seercull"}, same]
        after = [{"id": 1, "name": "Dark bow", "tier": 75}, {"id": 4, "name": "Eldritch crossbow"}, same]
        self.assertEqual(differences(before, after),
                         {"New": ["Eldritch crossbow"], "Gone": ["Seercull"], "Changed": ["Dark bow"]})

    def test_list_that_loses_many_items_looks_incomplete(self):
        rows = [{"id": n, "name": f"Item {n}"} for n in range(4000)]
        self.assertTrue(looks_incomplete(differences(rows, rows[:3500])))
        self.assertFalse(looks_incomplete(differences(rows, rows[:3990])))


if __name__ == "__main__":
    unittest.main()
