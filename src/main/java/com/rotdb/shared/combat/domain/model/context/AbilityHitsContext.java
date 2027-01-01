package com.rotdb.shared.combat.domain.model.context;

import com.rotdb.shared.combat.domain.model.enums.AbilityTier;
import com.rotdb.shared.combat.domain.model.enums.HitType;

public class AbilityHitsContext implements Cloneable {
    private int parentIndex, critMin, critMax, critDamage, nonCritMin, nonCritMax, nonCritDamage, currentDamage,
            currentMin, currentMax, preBolgMin, preBolgMax, preBolgDamage, dragonfireMin, dragonfireMax, hitTiming;
    private double min, max, critChanceModifier, critDamageModifier, minCritDamage, maxCritDamage, averageCritDamage, expectedOccurences;
    private boolean dot, needsRangeRecalc, rangeCalculated, forcedCrit;
    private AbilityTier tier;
    private HitType type;

    public AbilityHitsContext() {}

    public AbilityHitsContext(double min, double max, boolean dot, AbilityTier tier, int hitTiming) {
        this.min = min;
        this.max = max;
        this.dot = dot;
        this.tier = tier;
        this.hitTiming = hitTiming;
        this.type = HitType.BASE;
        this.parentIndex = -1;
        this.forcedCrit = false;
        this.expectedOccurences = 1;
    }

    public AbilityHitsContext(double min, double max, boolean dot, AbilityTier tier, int hitTiming, HitType type) {
        this.min = min;
        this.max = max;
        this.dot = dot;
        this.tier = tier;
        this.hitTiming = hitTiming;
        this.type = type;
        this.parentIndex = -1;
        this.forcedCrit = false;
        this.expectedOccurences = 1;
    }

    public AbilityHitsContext(double min, double max, boolean dot, AbilityTier tier, int hitTiming, HitType type, int parentIndex) {
        this.min = min;
        this.max = max;
        this.dot = dot;
        this.tier = tier;
        this.hitTiming = hitTiming;
        this.type = type;
        this.parentIndex = parentIndex;
        this.forcedCrit = false;
        this.expectedOccurences = 1;
    }

    public AbilityHitsContext copy() {
        try {
            return (AbilityHitsContext) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new IllegalStateException(e);
        }
    }

    public void calculateDamages (double mod) {
        setCurrentMin(roundDown(getCurrentMin() * mod));
        setCurrentMax(roundDown(getCurrentMax() * mod));
        setCurrentDamage(roundDown(getCurrentDamage() * mod));
        setCritMin(roundDown(getCritMin() * mod));
        setCritMax(roundDown(getCritMax() * mod));
        setCritDamage(roundDown(getCritDamage() * mod));
        setNonCritMin(roundDown(getNonCritMin() * mod));
        setNonCritMax(roundDown(getNonCritMax() * mod));
        setNonCritDamage(roundDown(getNonCritDamage() * mod));
    }

    /** Damage over time and conjured spirits don't set off on-hit effects, such as ammunition. */
    public boolean triggersOnHitEffects() {
        return !isDot() && getTier() != AbilityTier.CONJURE;
    }

    /**
     * Boosts damage that hasn't been rolled yet. Until then the game keeps the fixed part, the minimum, apart from the
     * variable part on top, and rounds each down. For boosts after the roll, use {@link #calculateDamages}.
     */
    public void boostBeforeRoll(double mod) {
        int fixed = roundDown(currentMin * mod);
        int variable = roundDown((currentMax - currentMin) * mod);
        setCurrentMin(fixed);
        setCurrentMax(fixed + variable);
        setCurrentDamage((getCurrentMin() + getCurrentMax()) / 2);
    }

    /** Rounds down like the game. The tiny addition stops 1800 x 1.025 from landing just below 1845. */
    private static int roundDown(double damage) {
        return (int) (damage + 1e-6);
    }

    public void setPreBolgDamages (int damage, int max, int min) {
        this.preBolgDamage = damage;
        this.preBolgMax = max;
        this.preBolgMin = min;
    }

    public void setDragonfireDamages(int min, int max) {
        this.dragonfireMin = min;
        this.dragonfireMax = max;
    }

    /** The game rolls the hit and its critical strike bonus separately, so their averages are multiplied. */
    public void setCritAndNonDamages (double critChance, double minCritDamage, double maxCritDamage, double averageCritDamage) {
        this.minCritDamage = minCritDamage;
        this.maxCritDamage = maxCritDamage;
        this.averageCritDamage = averageCritDamage;
        double averageHit = (getCurrentMin() + getCurrentMax()) / 2.0;
        this.critMax = roundDown(getCurrentMax() * (1 + maxCritDamage));
        this.critMin = roundDown(getCurrentMin() * (1 + minCritDamage));
        this.critDamage = roundDown(averageHit * (1 + averageCritDamage));
        this.nonCritMax = getCurrentMax();
        this.nonCritMin = getCurrentMin();
        this.nonCritDamage = getCurrentDamage();
        setCurrentMin(roundDown(getCurrentMin() + (getCurrentMin() * (critChance * minCritDamage))));
        setCurrentMax(roundDown(getCurrentMax() + (getCurrentMax() * (critChance * maxCritDamage))));
        setCurrentDamage(roundDown(averageHit * (1 + critChance * averageCritDamage)));
    }

    public void resetComputed() {
        this.critMin = 0;
        this.critMax = 0;
        this.critDamage = 0;

        this.nonCritMin = 0;
        this.nonCritMax = 0;
        this.nonCritDamage = 0;

        this.currentMin = 0;
        this.currentMax = 0;
        this.currentDamage = 0;

        this.preBolgMin = 0;
        this.preBolgMax = 0;
        this.preBolgDamage = 0;

        this.dragonfireMin = 0;
        this.dragonfireMax = 0;

        this.rangeCalculated = false;
        this.needsRangeRecalc = true;
    }

    public void setCritDamages(double minCritDamage, double maxCritDamage) {
        this.minCritDamage = minCritDamage;
        this.maxCritDamage = maxCritDamage;
        this.averageCritDamage = (minCritDamage + maxCritDamage) / 2;
    }

    public double getMin() {
        return min;
    }

    public void setMin(double min) {
        this.min = min;
    }

    public double getMax() {
        return max;
    }

    public void setMax(double max) {
        this.max = max;
    }

    public boolean isDot() {
        return dot;
    }

    public void setDot(boolean dot) {
        this.dot = dot;
    }

    public AbilityTier getTier() {
        return tier;
    }

    public void setTier(AbilityTier tier) {
        this.tier = tier;
    }

    public HitType getType() {
        return type;
    }

    public void setType(HitType type) {
        this.type = type;
    }

    public int getParentIndex() {
        return parentIndex;
    }

    public void setParentIndex(int parentIndex) {
        this.parentIndex = parentIndex;
    }

    public int getCritMin() {
        return critMin;
    }

    public void setCritMin(int critMin) {
        this.critMin = critMin;
    }

    public int getCritMax() {
        return critMax;
    }

    public void setCritMax(int critMax) {
        this.critMax = critMax;
    }

    public int getCritDamage() {
        return critDamage;
    }

    public void setCritDamage(int critDamage) {
        this.critDamage = critDamage;
    }

    public int getNonCritMin() {
        return nonCritMin;
    }

    public void setNonCritMin(int nonCritMin) {
        this.nonCritMin = nonCritMin;
    }

    public int getNonCritMax() {
        return nonCritMax;
    }

    public void setNonCritMax(int nonCritMax) {
        this.nonCritMax = nonCritMax;
    }

    public int getNonCritDamage() {
        return nonCritDamage;
    }

    public void setNonCritDamage(int nonCritDamage) {
        this.nonCritDamage = nonCritDamage;
    }

    public int getCurrentDamage() {
        return currentDamage;
    }

    public void setCurrentDamage(int currentDamage) {
        this.currentDamage = currentDamage;
    }

    public int getCurrentMin() {
        return currentMin;
    }

    public void setCurrentMin(int currentMin) {
        this.currentMin = currentMin;
    }

    public int getCurrentMax() {
        return currentMax;
    }

    public void setCurrentMax(int currentMax) {
        this.currentMax = currentMax;
    }

    public int getPreBolgMin() {
        return preBolgMin;
    }

    public void setPreBolgMin(int preBolgMin) {
        this.preBolgMin = preBolgMin;
    }

    public int getPreBolgMax() {
        return preBolgMax;
    }

    public void setPreBolgMax(int preBolgMax) {
        this.preBolgMax = preBolgMax;
    }

    public int getPreBolgDamage() {
        return preBolgDamage;
    }

    public void setPreBolgDamage(int preBolgDamage) {
        this.preBolgDamage = preBolgDamage;
    }

    public int getDragonfireMin() {
        return dragonfireMin;
    }

    public int getDragonfireMax() {
        return dragonfireMax;
    }

    public int getHitTiming() {
        return hitTiming;
    }

    public void setHitTiming(int hitTiming) {
        this.hitTiming = hitTiming;
    }

    public boolean isRangeCalculated() {
        return rangeCalculated;
    }

    public void setRangeCalculated(boolean rangeCalculated) {
        this.rangeCalculated = rangeCalculated;
    }

    public boolean isNeedsRangeRecalc() {
        return needsRangeRecalc;
    }

    public void setNeedsRangeRecalc(boolean needsRangeRecalc) {
        this.needsRangeRecalc = needsRangeRecalc;
    }

    public double getCritChanceModifier() {
        return critChanceModifier;
    }

    public void setCritChanceModifier(double critChanceModifier) {
        this.critChanceModifier = critChanceModifier;
    }

    public double getCritDamageModifier() {
        return critDamageModifier;
    }

    public void setCritDamageModifier(double critDamageModifier) {
        this.critDamageModifier = critDamageModifier;
    }

    public double getMinCritDamage() {
        return minCritDamage;
    }

    public void setMinCritDamage(double minCritDamage) {
        this.minCritDamage = minCritDamage;
    }

    public double getMaxCritDamage() {
        return maxCritDamage;
    }

    public void setMaxCritDamage(double maxCritDamage) {
        this.maxCritDamage = maxCritDamage;
    }

    public double getAverageCritDamage() {
        return averageCritDamage;
    }

    public void setAverageCritDamage(double averageCritDamage) {
        this.averageCritDamage = averageCritDamage;
    }

    public boolean isForcedCrit() {
        return forcedCrit;
    }

    public void setForcedCrit(boolean forcedCrit) {
        this.forcedCrit = forcedCrit;
    }

    public double getExpectedOccurences() {
        return expectedOccurences;
    }

    public void setExpectedOccurences(double expectedOccurences) {
        this.expectedOccurences = expectedOccurences;
    }
}
