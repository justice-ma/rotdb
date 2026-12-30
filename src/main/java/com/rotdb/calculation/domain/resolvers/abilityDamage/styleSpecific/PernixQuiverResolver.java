package com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.context.TargetContext;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;

public class PernixQuiverResolver {
    /** The multiplier for the maximum hit. The minimum hit stays the same. */
    public static double resolve(CalculationContext context) {
        EquipmentSlot quiver = context.getEquipment().getQuiver();
        TargetContext target = context.getTarget();

        if (context.getEquipment().getCombatStyle() == CombatStyles.RANGED
                && quiver.getEffect().contains(Effect.PERNIXQUIVER)
                && (double) target.getCurrentHp() / target.getMaxHp() < 0.25) {
            return 1.04;
        }
        return 1;
    }
}
