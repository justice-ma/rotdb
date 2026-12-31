package com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.context.TargetContext;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.TargetTags;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;

public class ArrowResolver {
    public static double resolve(CalculationContext context) {
        EquipmentModel equipment = context.getEquipment();
        TargetContext target = context.getTarget();

        double mod = 1;
        if (equipment.getCombatStyle() == CombatStyles.RANGED) {
            if (hasBaneAmmo(context)) mod *= 1.4;

            if (equipment.hasArrows(Effect.JASDRAGONBANE) && target.has(TargetTags.DRAGON) ||
                    equipment.hasArrows(Effect.JASDEMONBANE) && target.has(TargetTags.DEMON)) {
                mod *= 1.3;
            }

            if (equipment.hasArrows(Effect.FULARROWS)) {
                mod *= 1.15;
            }
        }

        return mod;
    }

    /** Tier 80 bane arrows or bolts, against the creatures they are made for. */
    public static boolean hasBaneAmmo(CalculationContext context) {
        EquipmentModel equipment = context.getEquipment();
        TargetContext target = context.getTarget();
        return equipment.hasAmmo(Effect.ABYSSALBANE) && target.has(TargetTags.ABYSSALDEMON)
                || equipment.hasAmmo(Effect.DRAGONBANE) && target.has(TargetTags.DRAGON)
                || equipment.hasAmmo(Effect.BASILISKBANE) && target.has(TargetTags.BASILISK)
                || equipment.hasAmmo(Effect.WALLASALKIBANE) && target.has(TargetTags.WALLASALKI);
    }
}
