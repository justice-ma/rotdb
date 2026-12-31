UPDATE equipment SET effects = array_append(coalesce(effects, '{}'), v.effect)
FROM (VALUES
    ('Dark bow', 'DARKFANG'), ('Dark bow (blue)', 'DARKFANG'), ('Dark bow (green)', 'DARKFANG'),
    ('Dark bow (white)', 'DARKFANG'), ('Dark bow (yellow)', 'DARKFANG'), ('Gloomfire bow', 'DARKFANG'),
    ('Splintering arrows', 'SPLINTERING'),
    ('Misalionar''s death mask', 'THEFIRSTNECROMANCER'),
    ('Visage of the First Necromancer', 'VISAGEOFTHEFIRSTNECROMANCER'),
    ('Abyssalbane arrow', 'ABYSSALBANE'), ('Abyssalbane bolts', 'ABYSSALBANE'),
    ('Dragonbane arrow', 'DRAGONBANE'), ('Dragonbane bolts', 'DRAGONBANE'),
    ('Basiliskbane arrow', 'BASILISKBANE'), ('Basiliskbane bolts', 'BASILISKBANE'),
    ('Wallasalkibane arrow', 'WALLASALKIBANE'), ('Wallasalkibane bolts', 'WALLASALKIBANE'),
    ('Demon slayer circlet', 'DEMONSLAYEREQUIPMENT'), ('Demon slayer torso', 'DEMONSLAYEREQUIPMENT'),
    ('Demon slayer skirt', 'DEMONSLAYEREQUIPMENT'), ('Demon slayer gloves', 'DEMONSLAYEREQUIPMENT'),
    ('Demon slayer boots', 'DEMONSLAYEREQUIPMENT'), ('Demon slayer crossbow', 'DEMONSLAYEREQUIPMENT'),
    ('Off-hand demon slayer crossbow', 'DEMONSLAYEREQUIPMENT')
) AS v(title, effect)
WHERE equipment.title = v.title
  AND NOT v.effect = ANY (coalesce(equipment.effects, '{}'));

-- Tags are text like {BOSS,DRAGON}. The training dummy gets the tags for every bonus.
CREATE TEMPORARY TABLE new_tags AS
SELECT v.title, v.tag
FROM (VALUES
    -- https://runescape.wiki/w/Category:Susceptible_to_vampyre_slayer
    ('Angry juvinate', 'VAMPYRE'), ('Angry vampyre', 'VAMPYRE'), ('Blood Warden', 'VAMPYRE'),
    ('Count Draynor', 'VAMPYRE'), ('Dessous', 'VAMPYRE'), ('False wyrd', 'VAMPYRE'), ('Feral vampyre', 'VAMPYRE'),
    ('Feral vampyre (River of Blood)', 'VAMPYRE'), ('Juvinate', 'VAMPYRE'), ('Lowerniel Drakan', 'VAMPYRE'),
    ('Safalaan (wyrd, monster)', 'VAMPYRE'), ('Silverquill, the Sanguine Hedgehog', 'VAMPYRE'),
    ('Vampire (historical)', 'VAMPYRE'), ('Vampyre', 'VAMPYRE'), ('Vampyre Juvenile', 'VAMPYRE'),
    ('Vampyre Juvinate', 'VAMPYRE'), ('Vampyre Juvinate (angry)', 'VAMPYRE'), ('Vanstrom Klause', 'VAMPYRE'),
    ('Venator', 'VAMPYRE'), ('Vyrelady', 'VAMPYRE'), ('Vyrelord', 'VAMPYRE'), ('Vyrewatch', 'VAMPYRE'),
    ('Vyrewatch (Darkmeyer)', 'VAMPYRE'), ('Vyrewatch (River of Blood)', 'VAMPYRE'),
    ('Vyrewatch (Temple Trekking)', 'VAMPYRE'), ('Vyrewatch guard', 'VAMPYRE'),
    ('Basilisk', 'BASILISK'), ('Basilisk boss', 'BASILISK'), ('Wallasalki', 'WALLASALKI'),
    ('Training dummy', 'VAMPYRE'), ('Training dummy', 'BASILISK'), ('Training dummy', 'WALLASALKI')
) AS v(title, tag)
UNION ALL
-- https://runescape.wiki/w/Demon_slayer_equipment#Exceptions
SELECT title, 'DEMONSLAYEREQUIPMENT'
FROM targets
WHERE tags ~ '[{,]DEMON[,}]'
  AND title !~* '(tsutsaroth|ripper demon|slasher demon|kal.gerion|twin furies|avaryss|nymora|tormented demon|hellhound|blood reaver)';

UPDATE targets
SET tags = CASE
    WHEN coalesce(targets.tags, '{}') = '{}' THEN '{' || added.tags || '}'
    ELSE regexp_replace(targets.tags, '\}$', ',' || added.tags || '}')
END
FROM (SELECT title, string_agg(tag, ',' ORDER BY tag) AS tags FROM new_tags GROUP BY title) AS added
WHERE targets.title = added.title;

DROP TABLE new_tags;
