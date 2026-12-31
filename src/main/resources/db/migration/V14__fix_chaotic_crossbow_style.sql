-- These four were marked as bows, so bolts didn't work with them.
UPDATE equipment SET style = 'BOLT'
WHERE title IN ('Chaotic crossbow (frozen)', 'Chaotic crossbow (warped)',
                'Off-hand chaotic crossbow (frozen)', 'Off-hand chaotic crossbow (warped)');
