package com.rotdb.calculation.domain.resolvers.hitChance;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.resolvers.hitChance.accuracy.PlayerAccuracyResolver;
import com.rotdb.calculation.domain.resolvers.hitChance.additive.AdditiveHitchanceModifiersResolver;

public class HitChanceResolver {
    /** A typed hit chance is used as it is: no defences or accuracy bonuses are added to it. */
    public static double resolve(CalculationContext context) {
        Double typed = context.getTarget().getTypedHitChance();
        if (typed != null) return typed;

        int accuracy = PlayerAccuracyResolver.resolve(context);
        int armour = TargetDefenceResolver.resolve(context);
        int affinity = AffinityResolver.resolve(context);
        double add = AdditiveHitchanceModifiersResolver.resolve(context);
        return Math.min(100,
                (Math.floor(10 * Math.floor(100 * (double) accuracy / armour) / 100.0 * affinity + add) / 10.0)) / 100.0;
    }
}
