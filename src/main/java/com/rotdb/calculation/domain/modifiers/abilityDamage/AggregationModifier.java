package com.rotdb.calculation.domain.modifiers.abilityDamage;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.calculation.domain.resolvers.Debug;
import com.rotdb.calculation.domain.modifiers.Modifier;

public class AggregationModifier implements Modifier {
    @Override
    public void apply(CalculationContext context) {

        int min = 0;
        int max = 0;
        int avg = 0;

        int critMin = 0;
        int critMax = 0;
        int critAvg = 0;

        int nonCritMin = 0;
        int nonCritMax = 0;
        int nonCritAvg = 0;

        double minCoeff = 0;
        double maxCoeff = 0;

        int hits = context.getAbility().getHits().size();
        boolean surgesGuaranteed = context.getAbility().getHits().stream().anyMatch(AbilityHitsContext::isForcedCrit);

        for (int i = 0; i < hits; i++) {
            AbilityHitsContext hit = context.getAbility().getHits().get(i);

            if (hit.getType() == HitType.INSTABILITY) weighSurge(hit, surgesGuaranteed);

            if (hit.getType() == HitType.BASE ||
                    hit.getType() == HitType.SPLITSOUL ||
                    hit.getType() == HitType.PERFECTEQUILIBRIUM ||
                    hit.getType() == HitType.DRAGONFIRE ||
                    hit.getType() == HitType.SPLINTERING ||
                    hit.getType() == HitType.INSTABILITY ||
                    hit.getType() == HitType.POISON) {
                min += hit.getCurrentMin();
                max += hit.getCurrentMax();
                avg += hit.getCurrentDamage();

                critMin += hit.getCritMin();
                critMax += hit.getCritMax();
                critAvg += hit.getCritDamage();

                nonCritMin += hit.getNonCritMin();
                nonCritMax += hit.getNonCritMax();
                nonCritAvg += hit.getNonCritDamage();

                if (hit.getType() == HitType.BASE || hit.getType() == HitType.POISON) {
                    minCoeff += hit.getMin() * 100 + 1E-9;
                    maxCoeff += hit.getMax() * 100 + 1E-9;
                }
            }
        }

        context.getDamage().setCurrentMin(min);
        context.getDamage().setCurrentMax(max);
        context.getDamage().setCurrentDamage(avg);

        context.getDamage().setCritMin(critMin);
        context.getDamage().setCritMax(critMax);
        context.getDamage().setCritDamage(critAvg);

        context.getDamage().setNonCritMin(nonCritMin);
        context.getDamage().setNonCritMax(nonCritMax);
        context.getDamage().setNonCritDamage(nonCritAvg);

        context.getDamage().setMinPercent(minCoeff);
        context.getDamage().setMaxPercent(maxCoeff);

        Debug.finalDamageReport(context);
    }

    /**
     * A surge only happens if the hit before it is a critical strike, but isn't always one itself. So when that hit is one,
     * the surge goes from its ordinary minimum to its critical maximum, and when it isn't, there is no surge.
     */
    private static void weighSurge(AbilityHitsContext surge, boolean guaranteed) {
        surge.setCritMin(surge.getNonCritMin());
        surge.setCritDamage(surge.getCurrentDamage());

        double chance = surge.getExpectedOccurences();
        surge.setCurrentMin((int) (surge.getCurrentMin() * chance));
        surge.setCurrentMax((int) (surge.getCurrentMax() * chance));
        surge.setCurrentDamage((int) (surge.getCurrentDamage() * chance));

        double nonCritChance = guaranteed ? chance : 0;
        surge.setNonCritMin((int) (surge.getNonCritMin() * nonCritChance));
        surge.setNonCritMax((int) (surge.getNonCritMax() * nonCritChance));
        surge.setNonCritDamage((int) (surge.getNonCritDamage() * nonCritChance));
    }
}
