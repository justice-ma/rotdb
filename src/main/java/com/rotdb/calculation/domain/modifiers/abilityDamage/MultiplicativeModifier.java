package com.rotdb.calculation.domain.modifiers.abilityDamage;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.resolvers.Debug;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.resolvers.abilityDamage.multiplicative.MagicMultiplicativeResolver;
import com.rotdb.calculation.domain.resolvers.abilityDamage.multiplicative.MultiplicativeResolver;
import com.rotdb.shared.combat.domain.model.enums.AbilityTier;

public class MultiplicativeModifier implements Modifier {
    public void apply(CalculationContext context) {
        Debug.stageHeader(context, "Multiplicative Modifier");
        int hits = context.getAbility().getHits().size();
        for (int i = 0; i < hits; i++) {
            AbilityHitsContext hit = context.getAbility().getHits().get(i);
            if (hit.isDot()) {
                // Blood Tithe boosts base damage, so unlike the others it also reaches Combust
                hit.boostBeforeRoll(MagicMultiplicativeResolver.resolveBloodTithe(context, hit));
            } else if (hit.getTier() != AbilityTier.CONJURE) {
                double mod = MultiplicativeResolver.resolve(context, hit);
                hit.boostBeforeRoll(mod);
            }
            Debug.stageRow(context, i, hit);
        }
        Debug.stageFooter(context);
    }
}
