package com.rotdb.calculation.domain.modifiers.abilityDamage;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;

import java.util.List;

/**
 * Lowers hits that are above the hit cap. The game rolls a hit's damage first and only lowers the rolls above the cap, so
 * ordinary hits and critical strikes are capped before they are mixed into the overall damage.
 */
public class HitCapModifier implements Modifier {
    /** Enough to be within 1 damage of the exact average for the FSOA's range of 10% */
    private static final int CRIT_BONUS_STEPS = 10;

    @Override
    public void apply(CalculationContext context) {
        int hitCap = hitCap(context);
        for (AbilityHitsContext hit : context.getAbility().getHits()) if (isAbove(hit, hitCap)) cap(hit, hitCap);
    }

    /** Whether the cap lowers any of these hits. */
    public static boolean lowersAny(CalculationContext context, List<AbilityHitsContext> hits) {
        return hits.stream().anyMatch(hit -> isAbove(hit, hitCap(context)));
    }

    private static int hitCap(CalculationContext context) {
        return context.getHitCapMode() == HitCapMode.CAP_30000 ? 30_000 :
                context.getHitCapMode() == HitCapMode.CAP_32500 ? 32_500 : Integer.MAX_VALUE;
    }

    private static boolean isAbove(AbilityHitsContext hit, int hitCap) {
        return hit.getCritMax() > hitCap || hit.getNonCritMax() > hitCap;
    }

    private static void cap(AbilityHitsContext hit, int hitCap) {
        double critShare = critShare(hit);

        hit.setCritDamage(cappedAverage(hit.getCritMin(), hit.getCritDamage(), lostByCrits(hit, hitCap), hitCap));
        hit.setCritMin(Math.min(hitCap, hit.getCritMin()));
        hit.setCritMax(Math.min(hitCap, hit.getCritMax()));

        double lost = lostByRolls(hit.getNonCritMin(), hit.getNonCritMax(), hitCap);
        hit.setNonCritDamage(cappedAverage(hit.getNonCritMin(), hit.getNonCritDamage(), lost, hitCap));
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
     * What the cap takes off the average critical strike. The FSOA rolls the critical strike bonus as well, apart from the
     * damage, so this goes through its range in even steps. For other weapons every step has the same bonus.
     */
    private static double lostByCrits(AbilityHitsContext hit, int hitCap) {
        double lowestBonus = 1 + hit.getMinCritDamage();
        double highestBonus = 1 + hit.getMaxCritDamage();
        double lowestRoll = hit.getCritMin() / lowestBonus;
        double highestRoll = hit.getCritMax() / highestBonus;

        double lost = 0;
        for (int step = 0; step < CRIT_BONUS_STEPS; step++) {
            double bonus = lowestBonus + (highestBonus - lowestBonus) * (step + 0.5) / CRIT_BONUS_STEPS;
            lost += lostByRolls(lowestRoll * bonus, highestRoll * bonus, hitCap);
        }
        return lost / CRIT_BONUS_STEPS;
    }

    /** What the cap takes off the average when every roll from min to max is equally likely. */
    private static double lostByRolls(double min, double max, int hitCap) {
        if (max <= hitCap) return 0;
        if (min >= hitCap) return (min + max) / 2 - hitCap;
        return (max - hitCap) * (max - hitCap) / (2 * (max - min));
    }

    private static int cappedAverage(int min, int average, double lost, int hitCap) {
        return (int) Math.clamp(Math.round(average - lost), Math.min(min, hitCap), hitCap);
    }

    private static int mix(int nonCrit, int crit, double critShare) {
        return (int) Math.round(nonCrit + (crit - nonCrit) * critShare);
    }
}
