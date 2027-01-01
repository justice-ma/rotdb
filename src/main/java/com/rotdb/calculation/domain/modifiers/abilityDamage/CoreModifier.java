package com.rotdb.calculation.domain.modifiers.abilityDamage;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.resolvers.Debug;
import com.rotdb.calculation.domain.resolvers.abilityDamage.core.*;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.AbilityTier;
import com.rotdb.shared.combat.domain.model.enums.HitType;

public class CoreModifier implements Modifier {
    public void apply(CalculationContext context) {

        int hits = context.getAbility().getHits().size();
        Debug.stageHeader(context, "Core Modifier");

        int baseAdd = CoreFlatAddResolver.resolve(context) +
                CorePerkAddResolver.resolve(context) +
                CorePreviousAbilityAddResolver.resolve(context);
        // Berserker's Fury doesn't work together with Dharok's set
        double bf = DharokMultiplierResolver.isActive(context) ? 1 : BerserkersFuryMultiplierResolver.resolve(context);

        for (int i = 0; i < hits; i++) {
            AbilityHitsContext hit = context.getAbility().getHits().get(i);
            if (hit.isDot() || hit.getTier() == AbilityTier.CONJURE) continue;
            hit.setCurrentMin(hit.getCurrentMin() + baseAdd);
            hit.setCurrentMax(hit.getCurrentMax() + baseAdd);
            hit.setCurrentDamage((hit.getCurrentMin() + hit.getCurrentMax()) / 2);
            hit.calculateDamages(bf * DharokMultiplierResolver.resolve(context, hit));

            // The hit's own damage before any Perfect Equilibrium proc, which takes its 33-37% from this
            hit.setPreBolgDamages(hit.getCurrentDamage(), hit.getCurrentMax(), hit.getCurrentMin());
            Debug.stageRow(context, i, hit);
        }
        Debug.stageFooter(context);
    }
}
