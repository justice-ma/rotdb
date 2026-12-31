-- Adds the effects of older equipment with a chance to boost a hit.
WITH new_effects (title, effect) AS (VALUES
    -- https://runescape.wiki/w/Dharok_the_Wretched's_equipment and Verac's. Lucky items are now called forsaken.
    ('Dharok''s greataxe', 'DHAROK'), ('Dharok''s helm', 'DHAROK'), ('Dharok''s platebody', 'DHAROK'),
    ('Dharok''s platelegs', 'DHAROK'), ('Verac''s flail', 'VERAC'), ('Verac''s helm', 'VERAC'),
    ('Verac''s brassard', 'VERAC'), ('Verac''s plateskirt', 'VERAC'), ('Golden Dharok''s greataxe', 'DHAROK'),
    ('Golden Dharok''s greataxe', 'GOLDENBARROWS'), ('Golden Dharok''s helm', 'DHAROK'),
    ('Golden Dharok''s helm', 'GOLDENBARROWS'), ('Golden Dharok''s platebody', 'DHAROK'),
    ('Golden Dharok''s platebody', 'GOLDENBARROWS'), ('Golden Dharok''s platelegs', 'DHAROK'),
    ('Golden Dharok''s platelegs', 'GOLDENBARROWS'), ('Golden Verac''s flail', 'VERAC'),
    ('Golden Verac''s flail', 'GOLDENBARROWS'), ('Golden Verac''s helm', 'VERAC'),
    ('Golden Verac''s helm', 'GOLDENBARROWS'), ('Golden Verac''s brassard', 'VERAC'),
    ('Golden Verac''s brassard', 'GOLDENBARROWS'), ('Golden Verac''s plateskirt', 'VERAC'),
    ('Golden Verac''s plateskirt', 'GOLDENBARROWS'), ('Lucky Dharok''s greataxe', 'DHAROK'),
    ('Lucky Dharok''s helm', 'DHAROK'), ('Lucky Dharok''s platebody', 'DHAROK'),
    ('Lucky Dharok''s platelegs', 'DHAROK'), ('Lucky Verac''s flail', 'VERAC'), ('Lucky Verac''s helm', 'VERAC'),
    ('Lucky Verac''s brassard', 'VERAC'), ('Lucky Verac''s plateskirt', 'VERAC'),
    -- https://runescape.wiki/w/Amulet_of_the_forsaken, https://runescape.wiki/w/Goliath_gloves and Spellcaster gloves
    ('Amulet of the forsaken', 'AMULETOFTHEFORSAKEN'), ('Goliath gloves', 'GOLIATHGLOVES'),
    ('Goliath gloves (black)', 'GOLIATHGLOVES'), ('Goliath gloves (red)', 'GOLIATHGLOVES'),
    ('Goliath gloves (white)', 'GOLIATHGLOVES'), ('Goliath gloves (yellow)', 'GOLIATHGLOVES'),
    ('Spellcaster gloves', 'SPELLCASTERGLOVES'), ('Spellcaster gloves (black)', 'SPELLCASTERGLOVES'),
    ('Spellcaster gloves (red)', 'SPELLCASTERGLOVES'), ('Spellcaster gloves (white)', 'SPELLCASTERGLOVES'),
    ('Spellcaster gloves (yellow)', 'SPELLCASTERGLOVES'),
    -- https://runescape.wiki/w/Crystal_equipment
    ('Attuned crystal body', 'ATTUNEDCRYSTAL'), ('Attuned crystal boots', 'ATTUNEDCRYSTAL'),
    ('Attuned crystal gloves', 'ATTUNEDCRYSTAL'), ('Attuned crystal helm', 'ATTUNEDCRYSTAL'),
    ('Attuned crystal legs', 'ATTUNEDCRYSTAL'), ('Attuned crystal bow', 'ATTUNEDCRYSTAL'),
    ('Attuned crystal chakram', 'ATTUNEDCRYSTAL'), ('Attuned crystal dagger', 'ATTUNEDCRYSTAL'),
    ('Attuned crystal deflector', 'ATTUNEDCRYSTAL'), ('Attuned crystal halberd', 'ATTUNEDCRYSTAL'),
    ('Attuned crystal orb', 'ATTUNEDCRYSTAL'), ('Attuned crystal shield', 'ATTUNEDCRYSTAL'),
    ('Attuned crystal staff', 'ATTUNEDCRYSTAL'), ('Attuned crystal wand', 'ATTUNEDCRYSTAL'),
    ('Attuned crystal ward', 'ATTUNEDCRYSTAL'), ('Off-hand attuned crystal chakram', 'ATTUNEDCRYSTAL'),
    ('Off-hand attuned crystal dagger', 'ATTUNEDCRYSTAL'), ('Crystal body', 'CRYSTALARMOUR'),
    ('Crystal boots', 'CRYSTALARMOUR'), ('Crystal gloves', 'CRYSTALARMOUR'), ('Crystal helm', 'CRYSTALARMOUR'),
    ('Crystal legs', 'CRYSTALARMOUR')
), added AS (
    SELECT title, array_agg(effect ORDER BY effect) AS effects FROM new_effects GROUP BY title
)
UPDATE equipment
SET effects = array(SELECT DISTINCT unnest(coalesce(equipment.effects, '{}') || added.effects::text[]) ORDER BY 1)
FROM added
WHERE equipment.title = added.title;
