package com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.context.TargetContext;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;

public class RangedStyleEffects {
    public static void apply(CalculationContext context, AbilityHitsContext hit) {
        if (context.getEquipment().getCombatStyle() != CombatStyles.RANGED) return;

        EquipmentSlot quiver = context.getEquipment().getQuiver();
        TargetContext target = context.getTarget();

        BoltResolver.addAbilityDamage(context, hit);
        BoltResolver.setDragonfire(context, hit);

        if (quiver.getEffect().contains(Effect.PERNIXQUIVER) && (double) target.getCurrentHp() / target.getMaxHp() < 0.25) {
            hit.setCurrentMax((int) (hit.getCurrentMax() * 1.04));
            hit.setCurrentDamage((hit.getCurrentMin() + hit.getCurrentMax()) / 2);
        }
    }
}
