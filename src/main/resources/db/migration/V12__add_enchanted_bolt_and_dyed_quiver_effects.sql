-- Enchanted bolts, both the normal and the bakriminel versions
UPDATE equipment SET effects = array_append(effects, 'OPALE') WHERE title IN ('Opal bolts (e)', 'Opal bakriminel bolts (e)');
UPDATE equipment SET effects = array_append(effects, 'PEARLE') WHERE title IN ('Pearl bolts (e)', 'Pearl bakriminel bolts (e)');
UPDATE equipment SET effects = array_append(effects, 'SAPPHIREE') WHERE title IN ('Sapphire bolts (e)', 'Sapphire bakriminel bolts (e)');
UPDATE equipment SET effects = array_append(effects, 'RUBYE') WHERE title IN ('Ruby bolts (e)', 'Ruby bakriminel bolts (e)');
UPDATE equipment SET effects = array_append(effects, 'DIAMONDE') WHERE title IN ('Diamond bolts (e)', 'Diamond bakriminel bolts (e)');
UPDATE equipment SET effects = array_append(effects, 'DRAGONSTONEE') WHERE title IN ('Dragon bolts (e)', 'Dragonstone bakriminel bolts (e)');
UPDATE equipment SET effects = array_append(effects, 'ONYXE') WHERE title IN ('Onyx bolts (e)', 'Onyx bakriminel bolts (e)');

-- Dyed versions of Pernix's quiver, which already has the effect
UPDATE equipment SET effects = array_append(effects, 'PERNIXQUIVER') WHERE title LIKE 'Pernix''s quiver (%)';
