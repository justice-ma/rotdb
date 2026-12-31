package com.rotdb.calculation.domain.resolvers.abilityDamage.npc;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.TargetTags;
import com.rotdb.shared.combat.domain.model.player.BuffContext;
import com.rotdb.shared.combat.domain.model.player.SkillsContext;

public class PostHauntedMultiplierResolver {
    public static double resolveSalamancy(CalculationContext context) {
        boolean salamancy = context.getEquipment().getNeck().getEffect().contains(Effect.SALAMANCY);
        return salamancy && context.getTarget().has(TargetTags.DINOSAUR) ? 1.15 : 1;
    }

    public static double resolveBalanceOfPower(CalculationContext context) {
        BuffContext buff = context.getBuffs();
        SkillsContext skills = context.getSkills();
        if (buff.has(BuffId.BALANCEOFPOWER) && buff.stacks(BuffId.BALANCEOFPOWER) > 0 && (double) skills.getCurrentHp() / skills.getMaxHp() < 0.6) {
            return 1 + (0.06 * buff.stacks(BuffId.BALANCEOFPOWER));
        }
        return 1;
    }

    /** Standing in one of Telos's streams: the red one gives 30% more damage and the black one 30% less. */
    public static double resolveTelosStreams(CalculationContext context) {
        BuffContext buff = context.getBuffs();
        return (buff.has(BuffId.TELOSREDSTREAM) ? 1.3 : 1) * (buff.has(BuffId.TELOSBLACKSTREAM) ? 0.7 : 1);
    }

    /** Telos takes 20% less damage while he stands in the black stream. The red one doesn't change what he takes. */
    public static double resolveTelosInBlackStream(CalculationContext context) {
        return context.getBuffs().has(BuffId.TELOSINBLACKSTREAM) ? 0.8 : 1;
    }

    public static double resolveSlayerLodge(CalculationContext context) {
        BuffContext buff = context.getBuffs();
        if (buff.has(BuffId.SLAYERLODGE) && buff.stacks(BuffId.SLAYERLODGE) > 0) {
            return buff.stacks(BuffId.SLAYERLODGE) == 1 ? 1.01 : buff.stacks(BuffId.SLAYERLODGE) == 2 ? 1.03 : 1.06;
        }
        return 1;
    }
}
