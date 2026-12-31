package com.rotdb.calculation.domain.resolvers.abilityDamage.npc;

import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import com.rotdb.shared.combat.domain.model.player.BuffContext;

import java.util.Set;

import static com.rotdb.shared.combat.domain.model.enums.AbilityTier.BASIC;

public class BuffMultiplierResolver {
    /** Other damage over time, such as Combust and Bloat, isn't a bleed. */
    private static final Set<AbilityId> BLEEDS =
            Set.of(AbilityId.DISMEMBER, AbilityId.SLAUGHTER, AbilityId.MASSACRE, AbilityId.PHANTOMSTRIKE);

    public static double resolveGlovesOfPassage(CalculationContext context, AbilityHitsContext hit) {
        BuffContext buff = context.getBuffs();
        EquipmentSlot gloves = context.getEquipment().getGloves();
        boolean bleed = hit.isDot() && BLEEDS.contains(context.getAbility().getId());
        if (buff.has(BuffId.SMASH) && gloves.getEffect().contains(Effect.GLOVESOFPASSAGE) && bleed) {
            // The enchantment only improves the enhanced gloves
            return buff.has(BuffId.ENCHANTMENTOFAGONY) && gloves.getEffect().contains(Effect.ENHANCED) ? 1.25 : 1.2;
        }
        return 1;
    }

    public static double resolvePuzzleBox(CalculationContext context) {
        BuffContext buff = context.getBuffs();
        if (buff.has(BuffId.PUZZLEBOX) && buff.stacks(BuffId.PUZZLEBOX) > 1) {
            return 1.03 + (Math.min(6, buff.stacks(BuffId.PUZZLEBOX)) / 100.0);
        }
        return 1;
    }

    public static double resolveGuardiansTriumph(CalculationContext context, AbilityHitsContext hit) {
        BuffContext buff = context.getBuffs();
        if (buff.has(BuffId.GUARDIANSTRIUMPH) && buff.stacks(BuffId.GUARDIANSTRIUMPH) > 0 && hit.getTier() == BASIC) {
            return 1 + (0.2 * buff.stacks(BuffId.GUARDIANSTRIUMPH));
        }
        return 1;
    }
}
