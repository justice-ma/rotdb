import contextlib
import io
import tempfile
import unittest
from pathlib import Path
from unittest import mock

from PIL import Image

import item_pictures as script
from item_pictures import address, best_pictures, download, on_a_square
from test_item_list import item


def entry(page, *pictures):
    """An entry of the wiki's own item list. The ones below were read there on 2027-01-01."""
    return {"page_name": page, "image": [f"File:{picture}.png" for picture in pictures]}


def png(width, height):
    data = io.BytesIO()
    Image.new("RGBA", (width, height), (200, 30, 30, 255)).save(data, "PNG")
    return data.getvalue()


def chosen(name, *entries, title=None, slot="HEAD", new_titles=()):
    """The picture that the script takes for one item, or None."""
    found, _ = best_pictures([item(1, name, title=title or name, slot=slot)], list(entries), dict(new_titles))
    return found.get(1)


class ChoiceTest(unittest.TestCase):
    def test_new_picture_wins_from_broken_and_used(self):
        self.assertEqual(chosen("Torva full helm",
                                entry("Torva full helm", "Torva full helm (broken)"),
                                entry("Torva full helm", "Torva full helm (used)"),
                                entry("Torva full helm", "Torva full helm")), "Torva full helm.png")

    def test_each_level_has_its_own_picture(self):
        entries = [entry("Serpentine rapier", f"Serpentine rapier ({level})") for level in (1, 20, 40)]
        self.assertEqual(chosen("Serpentine rapier (20)", *entries, title="Serpentine rapier"),
                         "Serpentine rapier (20).png")

    def test_full_charge_wins_when_no_picture_has_the_name(self):
        entries = [entry("Battle hood", f"Battle hood {charge}") for charge in (0, 20, 40, 60, 80, 100)]
        self.assertEqual(chosen("Battle hood", *entries), "Battle hood 100.png")

    def test_undamaged_wins_when_no_picture_has_the_name(self):
        name = "Nasty rogue gloves (Crucible)"
        gloves = [entry(name, f"Nasty rogue gloves{state}") for state in (" (damaged)", "")]
        self.assertEqual(chosen(name, *gloves), "Nasty rogue gloves.png")

    def test_ammo_shows_a_full_stack(self):
        arrows = entry("Ful arrow", "Ful arrow 1", "Ful arrow 2", "Ful arrow 5")
        self.assertEqual(chosen("Ful arrow", arrows, slot="AMMO"), "Ful arrow 5.png")

    def test_ordinary_ammo_wins_from_the_bound_version(self):
        arrows = [entry("Zephyrium arrows", *(f"Zephyrium arrows{bound} {n}" for n in (1, 5)))
                  for bound in (" (b)", "")]
        self.assertEqual(chosen("Zephyrium arrows", *arrows, slot="AMMO"), "Zephyrium arrows 5.png")

    def test_renamed_page_is_followed(self):
        longbow = entry("Elder longbow", "Elder longbow")
        self.assertEqual(chosen("Elder shieldbow", longbow, new_titles={"Elder shieldbow": "Elder longbow"}),
                         "Elder longbow.png")

    def test_item_without_a_page_takes_the_first_of_its_looks(self):
        looks = [entry(f"Goliath gloves ({colour})", f"Goliath gloves ({colour})") for colour in ("red", "black")]
        self.assertEqual(chosen("Goliath gloves", *looks), "Goliath gloves (black).png")

    def test_capitals_on_the_wiki_do_not_matter(self):
        self.assertEqual(chosen("Off-hand Imcando axe", entry("Off-hand imcando axe", "Off-hand imcando axe")),
                         "Off-hand imcando axe.png")
        khopesh = {"page_name": "Khopesh of the Kharidian", "image": ["file:Khopesh of the Kharidian.png"]}
        self.assertEqual(chosen("Khopesh of the Kharidian", khopesh), "Khopesh of the Kharidian.png")

    def test_item_without_a_picture_is_named(self):
        torva = entry("Torva full helm", "Torva full helm")
        items = [item(1, "Torva full helm", title="Torva full helm"), item(2, "Made up helm", title="Made up helm")]
        self.assertEqual(best_pictures(items, [torva, {"page_name": "Made up helm"}], {}),
                         ({1: "Torva full helm.png"}, ["Made up helm"]))

    def test_address_on_the_wiki(self):
        self.assertEqual(address("Death guard (tier 20).png"),
                         "https://runescape.wiki/images/Death_guard_%28tier_20%29.png")
        self.assertEqual(address("iron Kayle's bow.png"), "https://runescape.wiki/images/Iron_Kayle%27s_bow.png")


class PictureTest(unittest.TestCase):
    def test_picture_keeps_its_size_in_the_middle_of_a_square(self):
        square = on_a_square(png(28, 20))
        self.assertEqual((square.size, square.getbbox()), ((40, 40), (6, 10, 34, 30)))


class DownloadTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder, self.asked = Path(folder.name), []

    def fetch(self, answers):
        def get(url):
            self.asked.append(url.rsplit("/", 1)[1])
            answer = answers[self.asked[-1]]
            if isinstance(answer, Exception):
                raise answer
            return answer
        return get

    def saved(self):
        return sorted(path.name for path in self.folder.iterdir())

    def test_only_missing_pictures_are_fetched(self):
        (self.folder / "1.webp").write_bytes(b"already here")
        problems = download({1: "A.png", 2: "B.png"}, self.folder, self.fetch({"B.png": png(30, 30)}))
        self.assertEqual((self.asked, self.saved(), problems), (["B.png"], ["1.webp", "2.webp"], []))
        self.assertEqual((self.folder / "1.webp").read_bytes(), b"already here")

    def test_items_with_the_same_picture_need_one_download(self):
        download({1: "A.png", 2: "A.png"}, self.folder, self.fetch({"A.png": png(30, 30)}))
        self.assertEqual((self.asked, self.saved()), (["A.png"], ["1.webp", "2.webp"]))

    def test_one_bad_answer_does_not_stop_the_others(self):
        problems = download({1: "A.png", 2: "B.png", 3: "C.png"}, self.folder,
                            self.fetch({"A.png": b"<html>Not found</html>", "B.png": OSError("503"),
                                        "C.png": png(9, 9)}))
        self.assertEqual(self.saved(), ["3.webp"])
        self.assertEqual([problem.split(":")[0] for problem in problems], ["A.png", "B.png"])

    def test_colours_are_saved_exactly(self):
        picture = Image.effect_noise((30, 30), 90).convert("RGB")
        data = io.BytesIO()
        picture.save(data, "PNG")
        download({1: "A.png"}, self.folder, self.fetch({"A.png": data.getvalue()}))
        saved = Image.open(self.folder / "1.webp").convert("RGB").crop((5, 5, 35, 35))
        self.assertEqual(saved.tobytes(), picture.tobytes())

    def test_it_stops_when_the_wiki_keeps_refusing(self):
        files = {number: f"{number}.png" for number in range(1, 100)}
        with self.assertRaises(SystemExit):
            download(files, self.folder, self.fetch({name: OSError("429") for name in files.values()}))
        self.assertEqual(len(self.asked), script.TOO_MANY_PROBLEMS)


class WholeRunTest(unittest.TestCase):
    def test_from_the_item_list_to_the_files(self):
        """One item with its own page, one on a renamed page, one that isn't in the list, and a refused picture."""
        names = {1: "Torva full helm", 2: "Elder shieldbow", 3: "Not in the list", 4: "Ful arrow", 5: "Made up bow"}
        answers = {name: mock.Mock(content=png(30, 30)) for name in ("Torva_full_helm.png", "Elder_longbow.png")}
        answers["Ful_arrow.png"] = mock.Mock(content=png(30, 30),
                                             **{"raise_for_status.side_effect": OSError("429 Too many requests")})
        wiki = mock.Mock()
        wiki.bucket.return_value = [entry(name, name) for name in ("Torva full helm", "Elder longbow", "Ful arrow",
                                                                   "Not in the list")]
        wiki.redirect_targets.side_effect = lambda titles: {
            title: {"Elder shieldbow": "Elder longbow"}.get(title) for title in titles}
        wiki.session.get.side_effect = lambda url, timeout: answers[url.rsplit("/", 1)[1]]
        with tempfile.TemporaryDirectory() as folder:
            pictures, said = Path(folder, "data", "pictures"), io.StringIO()
            with (mock.patch.multiple(script, WikiClient=lambda *_, **__: wiki, PICTURES=pictures, PAUSE=0,
                                      live_items=lambda: [item(n, name, title=name) for n, name in names.items()],
                                      read=lambda path: [{"id": n} for n in names if n != 3]),
                  contextlib.redirect_stdout(said)):
                script.main()
            self.assertEqual(sorted(path.name for path in pictures.iterdir()), ["1.webp", "2.webp"])
        self.assertEqual(said.getvalue().splitlines()[:4],
                         ["Without a picture: 1", "  Made up bow", "Not saved: 1",
                          "  Ful arrow.png: 429 Too many requests"])


if __name__ == "__main__":
    unittest.main()
