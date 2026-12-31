package com.rotdb.calculation.domain.resolvers.hitChance.additive;

import com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific.ArrowResolver;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.context.TargetContext;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.TargetTags;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;

public class AmmoAddResolver {
    public static int resolve(CalculationContext context) {
        EquipmentModel equipment = context.getEquipment();
        TargetContext target = context.getTarget();
        int add = 0;
        if ((equipment.hasArrows(Effect.JASDRAGONBANE) && target.has(TargetTags.DRAGON)) ||
                (equipment.hasArrows(Effect.JASDEMONBANE) && target.has(TargetTags.DEMON))) {
            add += 20;
        }
        if (ArrowResolver.hasBaneAmmo(context)) add += 30;
        return add;
    }
}
