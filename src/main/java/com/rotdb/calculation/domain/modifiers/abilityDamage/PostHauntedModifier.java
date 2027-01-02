package com.rotdb.calculation.domain.modifiers.abilityDamage;

import com.rotdb.calculation.domain.model.DamageModifier;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.resolvers.abilityDamage.npc.PostHauntedMultiplierResolver;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.HitType;

import static com.rotdb.calculation.domain.model.DamageModifier.*;

/**
 * Applies the necklace of Salamancy, Balance of Power, Telos's streams and the Slayer Lodge. They change a hit after Split
 * Soul has healed from it, and don't change Split Soul itself. In game, a hit of 3218 with Salamancy came with a Split Soul
 * of 956, which fits the 2799 from before Salamancy, and a hit of 2157 with a tier 3 Slayer Lodge came with 804, which fits
 * the 2035 from before the Lodge. The RuneScape Wiki lists Balance of Power and the streams after Salamancy, but neither
 * was read in game together with Split Soul.
 */
public class PostHauntedModifier implements Modifier {
    @Override
    public void apply(CalculationContext context) {
        boostHits(context, SALAMANCY, PostHauntedMultiplierResolver.resolveSalamancy(context));
        boostHits(context, BALANCE_OF_POWER, PostHauntedMultiplierResolver.resolveBalanceOfPower(context));
        boostHits(context, TELOS_STREAMS, PostHauntedMultiplierResolver.resolveTelosStreams(context));
        boostHits(context, TELOS_IN_BLACK_STREAM, PostHauntedMultiplierResolver.resolveTelosInBlackStream(context));
        boostHits(context, SLAYER_LODGE, PostHauntedMultiplierResolver.resolveSlayerLodge(context));
    }

    private static void boostHits(CalculationContext context, DamageModifier modifier, double boost) {
        NpcModifier.boost(context, modifier, hit -> hit.getType() == HitType.SPLITSOUL ? 1 : boost);
    }
}
