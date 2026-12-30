package com.rotdb.calculation.domain.resolvers.abilityDamage.multiplicative;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.shared.combat.domain.model.player.BuffContext;

import static com.rotdb.shared.combat.domain.model.enums.AbilityTier.BASIC;
import static com.rotdb.shared.combat.domain.model.enums.CombatStyles.MAGIC;

public class MagicMultiplicativeResolver {
    public static double resolve(CalculationContext context, AbilityHitsContext hit) {
        CombatStyles style = context.getEquipment().getCombatStyle();
        BuffContext buff = context.getBuffs();
        double mod = 1;

        if (style == MAGIC) {
            if (buff.has(BuffId.SUNSHINE)) {
                mod *= 1.5;
            }
        }
        return mod * resolveBloodTithe(context, hit);
    }

    public static double resolveBloodTithe(CalculationContext context, AbilityHitsContext hit) {
        BuffContext buff = context.getBuffs();
        if (context.getEquipment().getCombatStyle() == MAGIC && buff.has(BuffId.TITHESTACKS)
                && buff.stacks(BuffId.TITHESTACKS) > 0 && hit.getTier() == BASIC && hit.getType() != HitType.INSTABILITY) {
            return 1 + buff.stacks(BuffId.TITHESTACKS) / 100.0;
        }
        return 1;
    }
}
