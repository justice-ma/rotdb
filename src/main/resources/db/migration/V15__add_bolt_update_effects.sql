-- Every enchanted bolt needs its effect, also those that add no damage, because any of them turns off Gemstone armour.
UPDATE equipment SET effects = array_append(coalesce(effects, '{}'), v.effect)
FROM (VALUES
    ('Emerald bakriminel bolts (e)', 'EMERALDE'), ('Emerald bolts (e)', 'EMERALDE'),
    ('Red topaz bakriminel bolts (e)', 'TOPAZE'), ('Topaz bolts (e)', 'TOPAZE'),
    ('Jade bakriminel bolts (e)', 'JADEE'), ('Jade bolts (e)', 'JADEE'),
    ('Hydrix bakriminel bolts (e)', 'HYDRIXE'), ('Ascendri bolts (e)', 'HYDRIXE'),
    ('Sirenic mask', 'SIRENIC'), ('Sirenic hauberk', 'SIRENIC'), ('Sirenic chaps', 'SIRENIC'),
    ('Elite sirenic mask', 'ELITESIRENIC'), ('Elite sirenic hauberk', 'ELITESIRENIC'),
    ('Elite sirenic chaps', 'ELITESIRENIC'),
    ('Gemstone helm', 'GEMSTONE'), ('Gemstone hauberk', 'GEMSTONE'), ('Gemstone greaves', 'GEMSTONE'),
    ('Gemstone gauntlets', 'GEMSTONE'), ('Gemstone boots', 'GEMSTONE'),
    ('Ranged cape', 'RANGEDCAPE'), ('Ranged master cape', 'RANGEDCAPE'),
    ('Nightblood ring', 'NIGHTBLOODRING')
) AS v(title, effect)
WHERE equipment.title = v.title
  AND NOT v.effect = ANY (coalesce(equipment.effects, '{}'));

-- The update of 14 December 2026 raised enchanted bakriminel bolts from tier 95 to 100, and lowered their level to 95.
UPDATE equipment SET tier = 100, damage = 960, requirements = '{{sc|ranged|95}}', requirements_raw = '{{sc|ranged|95}}'
WHERE title LIKE '%bakriminel bolts (e)' AND tier = 95;
