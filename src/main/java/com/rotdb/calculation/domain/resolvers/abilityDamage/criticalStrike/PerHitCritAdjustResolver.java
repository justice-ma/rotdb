package com.rotdb.calculation.domain.resolvers.abilityDamage.criticalStrike;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.context.AbilityContext;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import com.rotdb.shared.combat.domain.model.player.BuffContext;

import static com.rotdb.shared.ability.AbilityId.*;
import static com.rotdb.shared.combat.domain.model.enums.CombatStyles.MAGIC;
import static com.rotdb.shared.combat.domain.model.enums.CombatStyles.MELEE;

public class PerHitCritAdjustResolver {
    public static CritBonus resolve(CalculationContext context, AbilityHitsContext hit, int hitIndex) {
        AbilityContext ability = context.getAbility();
        EquipmentSlot ring = context.getEquipment().getRing();
        BuffContext buff = context.getBuffs();
        double criticalStrikeChance = 0;
        double criticalStrikeDamage = 0;

        double runicCharge = buff.has(BuffId.RUNICCHARGE) ? 0.1 : 0;

        if (ability.getId() == CONCENTRATEDBLAST && hit.getType() == HitType.BASE) {
            criticalStrikeChance += (0.05 + runicCharge) * hitIndex;
        } else if (ability.getId() == GREATERCONCENTRATEDBLAST && hit.getType() == HitType.BASE) {
            criticalStrikeChance += (0.07 + runicCharge) * hitIndex;
        } else if (ability.getId() == THEFINALFLURRY) {
            if (hitIndex < 2) {
                criticalStrikeChance += 0.25;
                criticalStrikeDamage += 0.25;
            } else {
                criticalStrikeChance += 0.5;
                criticalStrikeDamage += 0.5;
            }
        }

        if (ability.getId() == WILDMAGIC) {
            criticalStrikeChance += 0.1;
            criticalStrikeDamage += 0.2;
        }

        if (ability.getCombatStyle() == MAGIC && ability.isChannel() &&
                ring.getEffect().contains(Effect.CHANNELLERSRING) && hit.getType() == HitType.BASE) {
            criticalStrikeChance += 0.04 * (hitIndex + 1);
            if (buff.has(BuffId.ENCHANTMENTOFMETAPHYSICS)) {
                criticalStrikeDamage += 0.025 * (hitIndex + 1);
            }
        }

        if (ability.getCombatStyle() == MELEE && buff.has(BuffId.GREATERFURYBUFF) && hitIndex > 0) {
            criticalStrikeChance -= 1;
        } else if (ability.getCombatStyle() == MELEE && buff.has(BuffId.FURYBUFF) && hitIndex > 0) {
            criticalStrikeChance -= 0.25;
        }

        if (buff.has(BuffId.NOFEAR) && buff.stacks(BuffId.NOFEAR) > 0 && ability.getId() == METEORSTRIKE) {
            criticalStrikeChance += 0.2 * buff.stacks(BuffId.NOFEAR);
        }

        return new CritBonus(criticalStrikeChance, criticalStrikeDamage);
    }
}
