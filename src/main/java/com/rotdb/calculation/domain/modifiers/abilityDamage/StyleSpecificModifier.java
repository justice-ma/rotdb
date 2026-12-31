package com.rotdb.calculation.domain.modifiers.abilityDamage;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.resolvers.Debug;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific.ArrowResolver;
import com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific.BoltResolver;
import com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific.FlatAdd;
import com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific.PernixQuiverResolver;
import com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific.StyleSpecificAggregator;
import com.rotdb.shared.combat.domain.model.enums.HitType;


public class StyleSpecificModifier implements Modifier {
    public void apply(CalculationContext context) {
        int hits = context.getAbility().getHits().size();
        double mod = StyleSpecificAggregator.resolve(context);
        FlatAdd boltAdd = BoltResolver.resolveFlatAdd(context);
        double dragonfire = BoltResolver.resolveDragonfire(context);
        double quiver = PernixQuiverResolver.resolve(context);

        Debug.stageHeader(context, "Style Specific Modifier");

        for (int i = 0; i < hits; i++) {
            AbilityHitsContext hit = context.getAbility().getHits().get(i);
            if (hit.getType() == HitType.PERFECTEQUILIBRIUM) {
                // It can trigger Gemstone armour itself, as assumed in docs/KNOWN_UNKNOWNS.md
                hit.boostBeforeRoll(ArrowResolver.resolve(context) * BoltResolver.resolveOwnRoll(context));
                hit.setDragonfireDamages((int) (hit.getCurrentMin() * dragonfire), (int) (hit.getCurrentMax() * dragonfire));
                hit.setCurrentMax((int) (hit.getCurrentMax() * quiver));
                hit.setCurrentDamage((hit.getCurrentMin() + hit.getCurrentMax()) / 2);
            } else if (hit.triggersOnHitEffects()) {
                hit.boostBeforeRoll(mod);
                hit.setCurrentMin(hit.getCurrentMin() + boltAdd.min());
                hit.setCurrentMax(hit.getCurrentMax() + boltAdd.max());

                // Stored here and added as its own hit near the end, so Death's Swiftness and crits don't raise it
                hit.setDragonfireDamages((int) (hit.getCurrentMin() * dragonfire), (int) (hit.getCurrentMax() * dragonfire));

                hit.setCurrentMax((int) (hit.getCurrentMax() * quiver));
                hit.setCurrentDamage((hit.getCurrentMin() + hit.getCurrentMax()) / 2);
                Debug.stageRow(context, i, hit);
            }
        }
        Debug.stageFooter(context);
    }
}
