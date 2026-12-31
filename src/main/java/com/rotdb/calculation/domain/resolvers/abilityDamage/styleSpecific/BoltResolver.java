package com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific;

import java.util.Map;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.context.TargetContext;
import com.rotdb.shared.combat.domain.model.enums.Effect;

/**
 * What each bolt effect does to a hit. {@link BoltProcResolver} says how likely they are, and
 * {@link com.rotdb.calculation.domain.engine.PostCriticalPipeline} works every hit out for each of them.
 * <p>
 * Values are from the update of 2026-12-14:
 * <a href="https://runescape.wiki/w/Update:Enchanted_Bolts_Rebalance_%26_Cosmetic_Gifting">Enchanted Bolts Rebalance</a>.
 * The in-game readings in {@code TrainingDummyReadingTests} confirm the damage, except for ruby below full life.
 */
public class BoltResolver {
    // TODO: Emerald's poison hit needs the poison modifiers, and topaz raises the next attack's critical strike chance
    public static double resolve(CalculationContext context) {
        return resolve(context, BoltProcResolver.resolve(context));
    }

    /**
     * Perfect Equilibrium's hit rolls for itself, while the hit that set it off passes on its own effect. So it gets the
     * average of its own roll, whichever effect the hits are being worked out for.
     */
    public static double resolveOwnRoll(CalculationContext context) {
        return resolve(context, BoltProcResolver.resolveChances(context));
    }

    private static double resolve(CalculationContext context, Map<Effect, Double> chances) {
        double bonus = 1.25 * chances.getOrDefault(Effect.DIAMONDE, 0.0)
                + 0.5 * chances.getOrDefault(Effect.ONYXE, 0.0)
                + 0.5 * chances.getOrDefault(Effect.SAPPHIREE, 0.0);
        if (context.getTarget().isWeakToMagic()) bonus += 1.25 * chances.getOrDefault(Effect.PEARLE, 0.0);
        return 1 + bonus;
    }

    /** Opal and ruby bolts add a share of ability damage, however little the hit deals. */
    public static FlatAdd resolveFlatAdd(CalculationContext context) {
        int abilityDamage = context.getDamage().getBaseDamage();
        double opal = chanceOf(Effect.OPALE, context);
        double ruby = chanceOf(Effect.RUBYE, context);
        if (opal > 0) {
            // 45%-55%. The game rounds the minimum and the 10% above it separately.
            int min = (int) (0.45 * abilityDamage);
            int max = min + (int) (0.1 * abilityDamage);
            return new FlatAdd((int) (min * opal), (int) (max * opal));
        }
        if (ruby > 0) {
            // 400% at full life, down to 1%. Life counts when the ability is cast: every hit of Deadshot gets the same.
            TargetContext target = context.getTarget();
            int added = (int) ((0.01 + 3.99 * target.getCurrentHp() / target.getMaxHp()) * abilityDamage);
            return new FlatAdd((int) (added * ruby), (int) (added * ruby));
        }
        return new FlatAdd(0, 0);
    }

    /** How much of the hit dragonstone bolts deal again as dragonfire: 200%, or nothing against dragons. */
    public static double resolveDragonfire(CalculationContext context) {
        return context.getTarget().isImmuneToDragonfire() ? 0 : 2 * chanceOf(Effect.DRAGONSTONEE, context);
    }

    private static double chanceOf(Effect effect, CalculationContext context) {
        return BoltProcResolver.resolve(context).getOrDefault(effect, 0.0);
    }
}
