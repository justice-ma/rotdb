package com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.context.TargetContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;

import java.util.EnumSet;
import java.util.Set;

/**
 * Enchanted bolts, which only trigger on some hits. {@link com.rotdb.calculation.domain.engine.PostCriticalPipeline} works
 * out every hit with and without a proc, and mixes the two by the chance.
 * <p>
 * Values are from the update of 2026-12-14:
 * <a href="https://runescape.wiki/w/Update:Enchanted_Bolts_Rebalance_%26_Cosmetic_Gifting">Enchanted Bolts Rebalance</a>.
 * The in-game readings in {@code TrainingDummyReadingTests} confirm the damage, except for ruby below full life.
 */
public class BoltResolver {
    private static final Set<Effect> ENCHANTED_BOLTS = EnumSet.of(Effect.OPALE, Effect.PEARLE, Effect.SAPPHIREE,
            Effect.RUBYE, Effect.DIAMONDE, Effect.DRAGONSTONEE, Effect.ONYXE);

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
    public static FlatAdd resolveFlatAdd(CalculationContext context) {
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
        return new FlatAdd((int) (min * chance), (int) (max * chance));
    }

    /** How much of the hit dragonstone bolts deal again as dragonfire: 200%, or nothing against dragons. */
    public static double resolveDragonfire(CalculationContext context) {
        if (!hasBolts(context, Effect.DRAGONSTONEE) || context.getTarget().isImmuneToDragonfire()) return 0;

        return 2 * triggerChance(context);
    }

    /** The chance the user entered, or the bolt's own chance if they didn't enter one. 0 without enchanted bolts. */
    public static double triggerChance(CalculationContext context) {
        if (ENCHANTED_BOLTS.stream().noneMatch(bolts -> hasBolts(context, bolts))) return 0;
        if (context.getBoltTriggered() != null) return context.getBoltTriggered() ? 1 : 0;
        if (context.getBuffs().has(BuffId.BOLTPROCCHANCE)) {
            return context.getBuffs().stacks(BuffId.BOLTPROCCHANCE) / 100.0;
        }
        return hasBolts(context, Effect.ONYXE) || hasBolts(context, Effect.PEARLE) ? 0.1 : 0.05;
    }

    private static boolean hasBolts(CalculationContext context, Effect bolts) {
        return context.getEquipment().getCombatStyle() == CombatStyles.RANGED
                && context.getEquipment().hasBolts(bolts);
    }
}
