package com.rotdb.calculation.domain.modifiers.hitChance;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.resolvers.hitChance.HitChanceResolver;

/** Diamond bolts are certain to hit when they trigger. The wiki's Hit chance page says that damage scales with hit chance. */
public class HitChanceModifier implements Modifier {
    public void apply(CalculationContext context) {
        double hitChance = HitChanceResolver.resolve(context);
        context.setHitChance(hitChance);
        boolean diamondProc = context.getBoltProcs() != null && context.getBoltProcs().containsKey(Effect.DIAMONDE);
        int hits = context.getAbility().getHits().size();
        for (int i = 0; i < hits; i++) {
            AbilityHitsContext hit = context.getAbility().getHits().get(i);
            hit.calculateDamages(diamondProc && hit.triggersOnHitEffects() ? 1 : hitChance);
        }
    }
}
