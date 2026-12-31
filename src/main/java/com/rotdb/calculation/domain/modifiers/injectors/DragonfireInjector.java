package com.rotdb.calculation.domain.modifiers.injectors;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.HitType;

import java.util.List;

/**
 * Adds the second hit of dragonstone bolts after every damage bonus. In game it didn't crit in about 25 tries, and
 * Vulnerability raised it but Death's Swiftness and the scrimshaw of cruelty didn't. Curse is applied together with
 * Vulnerability, so it counts too. Other bonuses that apply to the target haven't been tested, so they are left out.
 */
public class DragonfireInjector implements Modifier {
    @Override
    public void apply(CalculationContext context) {
        List<AbilityHitsContext> hits = context.getAbility().getHits();
        // Vulnerability overrides Curse
        double debuff = context.getBuffs().has(BuffId.VULNED) ? 1.1 : context.getBuffs().has(BuffId.CURSED) ? 1.05 : 1;

        for (int i = 0; i < hits.size(); i++) {
            AbilityHitsContext parent = hits.get(i);
            if (parent.getDragonfireMax() == 0) continue;

            int min = (int) (parent.getDragonfireMin() * debuff);
            int max = (int) (parent.getDragonfireMax() * debuff);
            int average = (min + max) / 2;

            AbilityHitsContext dragonfire = new AbilityHitsContext();
            dragonfire.setType(HitType.DRAGONFIRE);
            dragonfire.setParentIndex(i);
            dragonfire.setTier(parent.getTier());
            dragonfire.setHitTiming(parent.getHitTiming());

            dragonfire.setCurrentMin(min);
            dragonfire.setCurrentMax(max);
            dragonfire.setCurrentDamage(average);
            dragonfire.setNonCritMin(min);
            dragonfire.setNonCritMax(max);
            dragonfire.setNonCritDamage(average);
            dragonfire.setCritMin(min);
            dragonfire.setCritMax(max);
            dragonfire.setCritDamage(average);

            hits.add(i + 1, dragonfire);
            i++;
        }
    }
}
