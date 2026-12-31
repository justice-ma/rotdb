-- Havensilver only deals more damage to sanguine creatures. The training dummy has the tags for every bonus.
UPDATE targets SET tags = regexp_replace(tags, '\}$', ',SANGUINE}')
WHERE (name ILIKE 'Silverquill%' OR name = 'Training dummy')
  AND tags LIKE '{_%}'
  AND tags NOT LIKE '%SANGUINE%';
