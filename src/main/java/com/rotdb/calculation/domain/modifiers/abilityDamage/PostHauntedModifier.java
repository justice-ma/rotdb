package com.rotdb.calculation.domain.modifiers.abilityDamage;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.resolvers.abilityDamage.npc.PostHauntedMultiplierResolver;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.HitType;

/**
 * Applies the necklace of Salamancy, the Slayer Lodge and Balance of Power. They raise a hit after Split Soul has healed
 * from it, and don't raise Split Soul itself. In game, a hit of 3218 with Salamancy came with a Split Soul of 956, which
 * fits the 2799 from before Salamancy, and a hit of 2157 with a tier 3 Slayer Lodge came with 804, which fits the 2035
 * from before the Lodge. Balance of Power is only known to come after Salamancy, from the RuneScape Wiki.
 */
public class PostHauntedModifier implements Modifier {
    @Override
    public void apply(CalculationContext context) {
        double[] boosts = {
                PostHauntedMultiplierResolver.resolveSalamancy(context),
                PostHauntedMultiplierResolver.resolveBalanceOfPower(context),
                PostHauntedMultiplierResolver.resolveSlayerLodge(context)
        };
        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            if (hit.getType() == HitType.SPLITSOUL) continue;
            for (double boost : boosts) hit.calculateDamages(boost);
        }
    }
}
