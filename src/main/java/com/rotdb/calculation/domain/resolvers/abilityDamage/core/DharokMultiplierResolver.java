package com.rotdb.calculation.domain.resolvers.abilityDamage.core;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;

/** Dharok's full set: a 25% chance of more damage the less life the player has. Hits get the average boost. */
public class DharokMultiplierResolver {
    /** The set only looks at life points from the Constitution level, which stop at 9,900. */
    private static final int HIGHEST_BASE_LIFE = 9_900;

    public static boolean isActive(CalculationContext context) {
        EquipmentModel equipment = context.getEquipment();
        return equipment.getCombatStyle() == CombatStyles.MELEE
                && equipment.hasFullBarrowsSet(Effect.DHAROK, context.getBuffs());
    }

    public static double resolve(CalculationContext context, AbilityHitsContext hit) {
        if (!isActive(context) || hit.getTier() == null) return 1;

        double baseLife = Math.min(context.getSkills().getMaxHp(), HIGHEST_BASE_LIFE);
        double life = Math.min(1, context.getSkills().getCurrentHp() / baseLife);
        // From half life down to nothing, or from full life with an amulet of the forsaken
        double strength = context.getEquipment().hasForsakenBarrowsEffect() ? 1 - life : Math.max(0, 1 - 2 * life);
        double highestBonus = switch (hit.getTier()) {
            case BASIC -> 1;
            case ENHANCED -> 0.4;
            // The wiki only gives a range of 10% to 20%
            case ULTIMATE -> 0.15;
            default -> 0;
        };
        return 1 + 0.25 * highestBonus * strength;
    }
}
