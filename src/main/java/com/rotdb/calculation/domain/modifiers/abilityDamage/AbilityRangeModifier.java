package com.rotdb.calculation.domain.modifiers.abilityDamage;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.resolvers.Debug;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.resolvers.abilityDamage.abilityRange.AbilityMultiplierResolver;
import com.rotdb.calculation.domain.resolvers.abilityDamage.abilityRange.AbilityRangeBonus;
import com.rotdb.calculation.domain.resolvers.abilityDamage.abilityRange.AbilityRangeBonusResolver;

public class AbilityRangeModifier implements Modifier {
    public void apply(CalculationContext context) {
        if (context.debug) Debug.stageHeader(context, "Ability Range Modifier");
        AbilityRangeBonus bonus = AbilityRangeBonusResolver.resolve(context);
        // Death Spark and Living Death raise the ability itself: in game, before its two parts are rounded down
        double multiplier = AbilityMultiplierResolver.resolve(context);
        var hits = context.getAbility().getHits();

        for (int i = 0; i < hits.size(); i++) {
            AbilityHitsContext hit = hits.get(i);

            if (bonus.getMinDelta() != 0 || bonus.getMaxDelta() != 0 || multiplier != 1) {
                hit.setMin((hit.getMin() + bonus.getMinDelta()) * multiplier);
                hit.setMax((hit.getMax() + bonus.getMaxDelta()) * multiplier);
                hit.setNeedsRangeRecalc(true);
            }

            if (!hit.isRangeCalculated() || hit.isNeedsRangeRecalc()) {
                // The game splits damage into a fixed part, the minimum, and a variable part on top, and rounds each down.
                // The tiny addition stops 85% - 75% from landing just below 10%.
                int abilityDamage = context.getDamage().getBaseDamage();
                int fixed = (int) (abilityDamage * hit.getMin());
                int variable = (int) (abilityDamage * (hit.getMax() - hit.getMin()) + 1e-6);
                hit.setCurrentMin(fixed);
                hit.setCurrentMax(fixed + variable);
                hit.setCurrentDamage((hit.getCurrentMin() + hit.getCurrentMax()) / 2);

                hit.setRangeCalculated(true);
                hit.setNeedsRangeRecalc(false);
            }

            if (context.debug) Debug.stageRow(context, i, hit);
        }
        if (context.debug) Debug.stageFooter(context);
    }
}
