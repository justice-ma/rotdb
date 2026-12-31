package com.rotdb.calculation.domain.resolvers.abilityDamage.npc;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.AbilityTier;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.TargetTags;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;
import com.rotdb.shared.combat.domain.model.player.BuffContext;

public class TargetStatusMultiplierResolver {
    /** Vulnerability overrides Curse. */
    public static double resolveDebuff(CalculationContext context) {
        BuffContext buff = context.getBuffs();
        return buff.has(BuffId.VULNED) ? 1.1 : buff.has(BuffId.CURSED) ? 1.05 : 1;
    }

    public static double resolveCroesusSpores(CalculationContext context) {
        return context.getBuffs().has(BuffId.CROESUSSPORED) ? 1.1 : 1;
    }

    /** Havensilver weapons and bolts only deal more damage to sanguine creatures. Conjures don't use the player's bolts. */
    public static double resolveHavensilver(CalculationContext context) {
        EquipmentModel equipment = context.getEquipment();
        boolean conjure = context.getAbility().getId().getTier() == AbilityTier.CONJURE;
        boolean havensilver = equipment.getMainhand().getEffect().contains(Effect.HAVENSILVER)
                || !conjure && equipment.hasBolts(Effect.HAVENSILVER);
        return havensilver && context.getTarget().has(TargetTags.SANGUINE) ? 1.5 : 1;
    }

    public static double resolveNopeNopeNope(CalculationContext context) {
        BuffContext buff = context.getBuffs();
        if (buff.has(BuffId.NOPENOPENOPE) && buff.stacks(BuffId.NOPENOPENOPE) > 0 && context.getTarget().has(TargetTags.SPIDER)) {
            return 1.01 + (Math.min(2, buff.stacks(BuffId.NOPENOPENOPE)) / 100.0);
        }
        return 1;
    }

    /** 4% for each piece, crossbows included, but not on damage over time. */
    public static double resolveDemonSlayerEquipment(CalculationContext context, AbilityHitsContext hit) {
        if (hit.isDot() || !context.getTarget().has(TargetTags.DEMONSLAYEREQUIPMENT)) return 1;

        EquipmentModel equipment = context.getEquipment();
        int pieces = equipment.countSetPieces(Effect.DEMONSLAYEREQUIPMENT, context.getBuffs(), equipment.getHead(),
                equipment.getBody(), equipment.getLegs(), equipment.getGloves(), equipment.getBoots(),
                equipment.getMainhand(), equipment.getOffhand());
        return 1 + 0.04 * pieces;
    }

    public static double resolveGhostHunter(CalculationContext context) {
        if (!context.getTarget().has(TargetTags.GHOSTHUNTER)) return 1;

        EquipmentModel equipment = context.getEquipment();
        int pieces = equipment.countSetPieces(Effect.GHOSTHUNTER, context.getBuffs(),
                equipment.getHead(), equipment.getBody(), equipment.getLegs(), equipment.getCape());
        return pieces > 2 ? 1.1 : pieces == 2 ? 1.06 : pieces == 1 ? 1.03 : 1;
    }
}
