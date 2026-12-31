package com.rotdb.calculation.domain.modifiers.abilityDamage;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;

/**
 * Lowers hits that are above the hit cap. The game rolls a hit's damage first and only lowers the rolls above the cap, so
 * ordinary hits and critical strikes are capped before they are mixed into the overall damage.
 */
public class HitCapModifier implements Modifier {
    @Override
    public void apply(CalculationContext context) {
        int hitCap = context.getHitCapMode() == HitCapMode.CAP_30000 ? 30_000 :
                context.getHitCapMode() == HitCapMode.CAP_32500 ? 32_500 : Integer.MAX_VALUE;

        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            if (hit.getCritMax() > hitCap || hit.getNonCritMax() > hitCap) cap(hit, hitCap);
        }
    }

    private static void cap(AbilityHitsContext hit, int hitCap) {
        double critShare = critShare(hit);

        hit.setCritDamage(cappedAverage(hit.getCritMin(), hit.getCritMax(), hit.getCritDamage(), hitCap));
        hit.setCritMin(Math.min(hitCap, hit.getCritMin()));
        hit.setCritMax(Math.min(hitCap, hit.getCritMax()));

        hit.setNonCritDamage(cappedAverage(hit.getNonCritMin(), hit.getNonCritMax(), hit.getNonCritDamage(), hitCap));
        hit.setNonCritMin(Math.min(hitCap, hit.getNonCritMin()));
        hit.setNonCritMax(Math.min(hitCap, hit.getNonCritMax()));

        hit.setCurrentDamage(mix(hit.getNonCritDamage(), hit.getCritDamage(), critShare));
        hit.setCurrentMin(mix(hit.getNonCritMin(), hit.getCritMin(), critShare));
        hit.setCurrentMax(mix(hit.getNonCritMax(), hit.getCritMax(), critShare));
    }

    /**
     * How much critical strikes count in the overall damage. Read from the hit itself, because its critical strike chance
     * isn't always what was used: Shadow Tendrils always critically strikes, and damage over time never does.
     */
    private static double critShare(AbilityHitsContext hit) {
        int critBonus = hit.getCritDamage() - hit.getNonCritDamage();
        return critBonus == 0 ? 0 : (hit.getCurrentDamage() - hit.getNonCritDamage()) / (double) critBonus;
    }

    /**
     * Every roll from min to max is equally likely. Takes off what the rolls above the cap lose, spread over all rolls.
     * The FSOA's critical strikes roll twice and are less spread out, so for them this is close, but could end below min.
     */
    private static int cappedAverage(int min, int max, int average, int hitCap) {
        if (max <= hitCap) return average;
        if (min >= hitCap) return hitCap;
        double aboveCap = max - hitCap;
        double lost = aboveCap * aboveCap / (2 * (max - min));
        return (int) Math.max(min, Math.round(average - lost));
    }

    private static int mix(int nonCrit, int crit, double critShare) {
        return (int) Math.round(nonCrit + (crit - nonCrit) * critShare);
    }
}
