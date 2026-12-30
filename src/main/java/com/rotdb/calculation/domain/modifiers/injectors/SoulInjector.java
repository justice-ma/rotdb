package com.rotdb.calculation.domain.modifiers.injectors;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.enums.AbilityTier;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.shared.ability.AbilityId;

import java.util.List;

public class SoulInjector implements Modifier {
    private static final int MAX_SOULS = 3;
    private static final int MAX_SOULS_WITH_SOULBOUND_LANTERN = 5;

    public void apply(CalculationContext context) {
        int souls = souls(context);

        if (context.getAbility().getId() == AbilityId.VOLLEYOFSOULS) {
            List<AbilityHitsContext> hits = context.getAbility().getHits();
            for (int stack = 2; stack < souls; stack++) {
                hits.add(new AbilityHitsContext(
                    1.35, 1.65, false, AbilityTier.ENHANCED, 2)
                );
            }
        }

        if (context.getAbility().getId() == AbilityId.SOULCRUSH) {
            double min = 1.35 + souls * 1.35;
            double max = 1.65 + souls * 1.65;
            List<AbilityHitsContext> hits = context.getAbility().getHits();
            hits.getFirst().setMin(min);
            hits.getFirst().setMax(max);
        }
    }

    /** The player's Residual Souls, up to the most their off-hand lets them hold. */
    private static int souls(CalculationContext context) {
        boolean soulboundLantern = context.getEquipment().getOffhand().getEffect().contains(Effect.SOULBOUNDLANTERN);
        int max = soulboundLantern ? MAX_SOULS_WITH_SOULBOUND_LANTERN : MAX_SOULS;

        return Math.min(context.getBuffs().stacks(BuffId.SOULSTACKS), max);
    }
}
