package com.rotdb.calculation.domain.modifiers.abilityDamage;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.enums.AbilityTier;
import com.rotdb.shared.combat.domain.model.enums.Perks;
import com.rotdb.shared.combat.domain.model.equipment.PerkContext;
import com.rotdb.calculation.domain.resolvers.Debug;
import com.rotdb.calculation.domain.modifiers.Modifier;

public class PreciseModifier implements Modifier {
    public void apply(CalculationContext context) {
        PerkContext perk = context.getPerks();

        int hits = context.getAbility().getHits().size();
        Debug.stageHeader(context, "Precise Modifier");

        for (int i = 0; i < hits; i++) {
            AbilityHitsContext hit = context.getAbility().getHits().get(i);
            if (!hit.isDot() && hit.getTier() != AbilityTier.CONJURE) {
                if (perk.has(Perks.PRECISE)) {
                    double preciseMod = (perk.rank(Perks.PRECISE) * 0.015);
                    int min = (int) (hit.getCurrentMin() + hit.getCurrentMax() * preciseMod);
                    // In game, a minimum that would pass the maximum becomes one below it
                    hit.setCurrentMin(min > hit.getCurrentMax() ? hit.getCurrentMax() - 1 : min);
                }
            }
            Debug.stageRow(context, i, hit);
        }
        Debug.stageFooter(context);
    }
}
