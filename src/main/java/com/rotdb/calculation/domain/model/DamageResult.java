package com.rotdb.calculation.domain.model;

import java.util.List;

public class DamageResult {
    private final int totalMinDamage, totalMaxDamage, totalAvgDamage, totalMinCrit,
            totalMaxCrit, totalAvgCrit, totalMinNonCrit, totalMaxNonCrit, totalAvgNonCrit, minCoeff, maxCoeff;
    private final List<HitResult> hit;
    private final DerivedStatsResult derivedStats;
    private final EffectiveStatsResult effectiveStats;
    private final Integer optimalStacks;
    private final DamageFigures uncapped;
    private final List<HitResult> uncappedHit;
    public DamageResult(int totalMinDamage, int totalMaxDamage, int totalAvgDamage, int totalMinCrit, int totalMaxCrit,
                        int totalAvgCrit, int totalMinNonCrit, int totalMaxNonCrit, int totalAvgNonCrit, int minCoeff,
                        int maxCoeff, List<HitResult> hit, DerivedStatsResult derivedStats, EffectiveStatsResult effectiveStats,
                        Integer optimalStacks, DamageFigures uncapped, List<HitResult> uncappedHit) {
        this.totalMinDamage = totalMinDamage;
        this.totalMaxDamage = totalMaxDamage;
        this.totalAvgDamage = totalAvgDamage;
        this.totalMinCrit = totalMinCrit;
        this.totalMaxCrit = totalMaxCrit;
        this.totalAvgCrit = totalAvgCrit;
        this.totalMinNonCrit = totalMinNonCrit;
        this.totalMaxNonCrit = totalMaxNonCrit;
        this.totalAvgNonCrit = totalAvgNonCrit;
        this.minCoeff = minCoeff;
        this.maxCoeff = maxCoeff;
        this.hit = hit;
        this.derivedStats = derivedStats;
        this.effectiveStats = effectiveStats;
        this.optimalStacks = optimalStacks;
        this.uncapped = uncapped;
        this.uncappedHit = uncappedHit;
    }

    public int getTotalMinDamage() {
        return totalMinDamage;
    }

    public int getTotalMaxDamage() {
        return totalMaxDamage;
    }

    public int getTotalAvgDamage() {
        return totalAvgDamage;
    }

    public int getTotalMinCrit() {
        return totalMinCrit;
    }

    public int getTotalMaxCrit() {
        return totalMaxCrit;
    }

    public int getTotalAvgCrit() {
        return totalAvgCrit;
    }

    public int getTotalMinNonCrit() {
        return totalMinNonCrit;
    }

    public int getTotalMaxNonCrit() {
        return totalMaxNonCrit;
    }

    public int getTotalAvgNonCrit() {
        return totalAvgNonCrit;
    }

    public int getMinCoeff() {
        return minCoeff;
    }

    public int getMaxCoeff() {
        return maxCoeff;
    }

    public List<HitResult> getHit() {
        return hit;
    }

    public DerivedStatsResult getDerivedStats() {
        return derivedStats;
    }

    public EffectiveStatsResult getEffectiveStats() {
        return effectiveStats;
    }

    public Integer getOptimalStacks() {
        return optimalStacks;
    }

    /** The damage if there were no hit cap. Null when the cap takes nothing away. */
    public DamageFigures getUncapped() {
        return uncapped;
    }

    /** The same hits as getHit, in the same order, if there were no hit cap. */
    public List<HitResult> getUncappedHit() {
        return uncappedHit;
    }
}
