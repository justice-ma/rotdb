package com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.context.TargetContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;

/**
 * Enchanted bolts, which only trigger on some hits. Like book uptime, the effect is averaged: at a 5% chance every hit
 * gets 5% of it, and at 100% every hit triggers.
 * <p>
 * Values are from the update of 2026-12-14:
 * <a href="https://runescape.wiki/w/Update:Enchanted_Bolts_Rebalance_%26_Cosmetic_Gifting">Enchanted Bolts Rebalance</a>.
 * The in-game readings in {@code TrainingDummyReadingTests} confirm the damage, except for ruby below full life.
 */
public class BoltResolver {
    // TODO: Emerald and topaz bolts, diamond's 100% hit chance, and the Sirenic and Gemstone effects that can happen
    //  when no bolt triggers
    public static double resolve(CalculationContext context) {
        double bonus = 0;
        if (hasBolts(context, Effect.DIAMONDE)) {
            bonus = 1.25;
        } else if (hasBolts(context, Effect.PEARLE) && context.getTarget().isWeakToMagic()) {
            bonus = 1.25;
        } else if (hasBolts(context, Effect.ONYXE) || hasBolts(context, Effect.SAPPHIREE)) {
            bonus = 0.5;
        }
        return 1 + bonus * triggerChance(context);
    }

    /** Opal and ruby bolts add a share of ability damage, however little the hit deals. */
    public static void addAbilityDamage(CalculationContext context, AbilityHitsContext hit) {
        int abilityDamage = context.getDamage().getBaseDamage();
        int min = 0;
        int max = 0;
        if (hasBolts(context, Effect.OPALE)) {
            // 45%-55%. The game rounds the minimum and the 10% above it separately.
            min = (int) (0.45 * abilityDamage);
            max = min + (int) (0.1 * abilityDamage);
        } else if (hasBolts(context, Effect.RUBYE)) {
            // 400% at full life, down to 1%
            TargetContext target = context.getTarget();
            min = (int) ((0.01 + 3.99 * target.getCurrentHp() / target.getMaxHp()) * abilityDamage);
            max = min;
        }

        double chance = triggerChance(context);
        hit.setCurrentMin(hit.getCurrentMin() + (int) (min * chance));
        hit.setCurrentMax(hit.getCurrentMax() + (int) (max * chance));
        hit.setCurrentDamage((hit.getCurrentMin() + hit.getCurrentMax()) / 2);
    }

    /**
     * Dragonstone bolts hit a second time for 200% of the attack. The amount is set here and the hit is added near the
     * end, so later bonuses such as Death's Swiftness don't raise it.
     */
    public static void setDragonfire(CalculationContext context, AbilityHitsContext hit) {
        if (!hasBolts(context, Effect.DRAGONSTONEE) || context.getTarget().isImmuneToDragonfire()) return;

        double share = 2 * triggerChance(context);
        hit.setDragonfireDamages((int) (hit.getCurrentMin() * share), (int) (hit.getCurrentMax() * share));
    }

    /** The chance the user entered, or the bolt's own chance if they didn't enter one. */
    private static double triggerChance(CalculationContext context) {
        if (context.getBuffs().has(BuffId.BOLTPROCCHANCE)) {
            return context.getBuffs().stacks(BuffId.BOLTPROCCHANCE) / 100.0;
        }
        return hasBolts(context, Effect.ONYXE) || hasBolts(context, Effect.PEARLE) ? 0.1 : 0.05;
    }

    private static boolean hasBolts(CalculationContext context, Effect bolts) {
        return context.getEquipment().getCombatStyle() == CombatStyles.RANGED
                && context.getEquipment().getAmmo().getEffect().contains(bolts);
    }
}
