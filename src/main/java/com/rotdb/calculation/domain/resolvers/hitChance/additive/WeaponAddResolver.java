package com.rotdb.calculation.domain.resolvers.hitChance.additive;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.TargetTags;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;

public class WeaponAddResolver {
    public static int resolve(CalculationContext context) {
        int add = 0;
        EquipmentSlot mainhand = context.getEquipment().getMainhand();
        EquipmentSlot neck = context.getEquipment().getNeck();
        if (mainhand.getEffect().contains(Effect.KERIS)) {
            if (neck.getEffect().contains(Effect.DESERTAMULET)) {
                add += 25;
            } else {
                add += 15;
            }
        }

        if (mainhand.getEffect().contains(Effect.DARKLIGHT) && context.getTarget().has(TargetTags.DEMON)) {
            add += 2;
        }

        if (mainhand.getEffect().contains(Effect.BALMUNG) &&
                context.getTarget().has(TargetTags.DAGANNOTH)) {
            if (!mainhand.getEffect().contains(Effect.ENHANCED)) {
                add += 45;
            } else {

                add += 3;
            }
        }

        if (mainhand.getEffect().contains(Effect.HEX) &&
                context.getTarget().isWeakToHexWeapon(context.getEquipment().getCombatStyle())) {
            add += 10;
        }
        return add;
    }
}
