package com.rotdb.calculation.domain.resolvers.abilityDamage.abilityRange;

import com.rotdb.shared.combat.domain.model.enums.AbilityTier;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.enums.BuffId;

public class AbilityMultiplierResolver {
    public static double resolve(CalculationContext context) {
        AbilityId ability = context.getAbility().getId();
        double mod = 1;
        if (context.getBuffs().has(BuffId.LIVINGDEATH) && ability == AbilityId.FINGEROFDEATH) {
            mod *= 1.5;
        }
        if (context.getBuffs().has(BuffId.DEATHSPARK) && context.getBuffs().stacks(BuffId.DEATHSPARK) >= 5
                && ability == AbilityId.NECROMANCYAUTO) {
            mod *= 2;
        }
        if (context.getBuffs().has(BuffId.BLASTINFUSED) && ability.getStyle() == CombatStyles.MAGIC
                && ability.getTier() == AbilityTier.BASIC) {
            mod *= 1.08;
        }
        return mod;
    }
}
