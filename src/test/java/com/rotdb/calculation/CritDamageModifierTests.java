package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.CritDamageModifier;
import com.rotdb.calculation.domain.modifiers.abilityDamage.NpcModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks how a critical strike changes a hit, and the average over critical and ordinary hits. The chance and the bonus
 * themselves are checked in {@link CriticalStrikeModifierTests}.
 * <p>
 * Expected values come from the RuneScape Wiki's <a href="https://runescape.wiki/w/Critical_strike">Critical strike</a> page
 * (read on 2026-12-30), except where a test says otherwise.
 */
class CritDamageModifierTests {
    private static final int HIT_MIN = 1_000;
    private static final int HIT_MAX = 2_000;

    /** The wiki's example: 2,000 becomes 3,000 at level 90. */
    @ParameterizedTest(name = "{0}% bonus: {1} to {2}")
    @CsvSource({"50, 1500, 3000", "56, 1560, 3120", "65, 1650, 3300", "10, 1100, 2200"})
    void criticalStrikesAddTheirBonus(int bonus, int min, int max) {
        AbilityHitsContext hit = apply(AbilityId.SNIPE, 0.1, bonus / 100.0, bonus / 100.0).getFirst();

        assertEquals(min, hit.getCritMin());
        assertEquals(max, hit.getCritMax());
        assertEquals(HIT_MIN, hit.getNonCritMin());
        assertEquals(HIT_MAX, hit.getNonCritMax());
    }

    /** 40% of 45 is exactly 18, so nothing is rounded away. */
    @Test
    void criticalStrikesKeepWholeNumbers() {
        CalculationContext context = contextFor(AbilityId.SNIPE, 0.1, 0.4, 0.4);
        AbilityHitsContext hit = context.getAbility().getHits().getFirst();
        hit.setCurrentMin(45);
        hit.setCurrentMax(90);

        new CritDamageModifier().apply(context);

        assertEquals(63, hit.getCritMin());
        assertEquals(126, hit.getCritMax());
    }

    /** A 10% chance of 50% more damage is 5% more on average, and a 100% chance is 50%. */
    @ParameterizedTest(name = "{0}% chance: {1}")
    @CsvSource({"0, 1500", "10, 1575", "40, 1800", "100, 2250"})
    void averageFollowsTheChance(int chance, int average) {
        assertEquals(average, apply(AbilityId.SNIPE, chance / 100.0, 0.5, 0.5).getFirst().getCurrentDamage());
    }

    /**
     * The Fractured Staff of Armadyl adds 15% to 25%. Read in game on 2026-12-30: a minimum hit of 1826 was a critical
     * strike of 3188, 74.6% more, so the bonus doesn't depend on how high the hit is. The average is then 1500 with 70%
     * more.
     */
    @Test
    void aRangeOfBonusesIsRolledApartFromTheHit() {
        AbilityHitsContext hit = apply(AbilityId.SONICWAVE, 0.1, 0.65, 0.75).getFirst();

        assertEquals(1_650, hit.getCritMin());
        assertEquals(3_500, hit.getCritMax());
        assertEquals(2_550, hit.getCritDamage());
    }

    /** Vulnerability adds 10% to every hit, so also to the average of 2550, not to the middle of the lowest and highest. */
    @Test
    void targetEffectsKeepTheAverageOfARangeOfBonuses() {
        CalculationContext context = contextFor(AbilityId.SONICWAVE, 0.1, 0.65, 0.75);
        context.getBuffs().getBuffSet().add(BuffId.VULNED);

        new CritDamageModifier().apply(context);
        new NpcModifier().apply(context);

        assertEquals(2_805, context.getAbility().getHits().getFirst().getCritDamage());
    }

    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {"SMOKETENDRILS", "SHADOWTENDRILS"})
    void tendrilsOnlyDealCriticalStrikes(AbilityId ability) {
        for (AbilityHitsContext hit : apply(ability, 0.1, 0.5, 0.5)) assertAlwaysCrits(hit);
    }

    @Test
    void greaterFuryOnlyGuaranteesTheHitItWasGivenTo() {
        CalculationContext context = contextFor(AbilityId.ASSAULT, 0.1, 0.5, 0.5);
        List<AbilityHitsContext> hits = context.getAbility().getHits();
        hits.getFirst().setForcedCrit(true);

        new CritDamageModifier().apply(context);

        assertAlwaysCrits(hits.getFirst());
        assertEquals(1_575, hits.get(1).getCurrentDamage());
        assertEquals(HIT_MIN, hits.get(1).getNonCritMin());
    }

    /** Magma Tempest isn't damage over time, but its page says it can't critically strike either. */
    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {
            "DISMEMBER", "COMBUST", "CORRUPTIONSHOT", "CORRUPTIONBLAST", "MAGMATEMPEST"
    })
    void someAbilitiesNeverCrit(AbilityId ability) {
        for (AbilityHitsContext hit : apply(ability, 1, 0.5, 0.5)) {
            assertEquals(HIT_MIN, hit.getCritMin());
            assertEquals(HIT_MAX, hit.getCritMax());
            assertEquals((HIT_MIN + HIT_MAX) / 2, hit.getCurrentDamage());
        }
    }

    private static void assertAlwaysCrits(AbilityHitsContext hit) {
        assertEquals(1_500, hit.getCurrentMin());
        assertEquals(3_000, hit.getCurrentMax());
        assertEquals(2_250, hit.getCurrentDamage());
    }

    private static List<AbilityHitsContext> apply(AbilityId ability, double chance, double minBonus, double maxBonus) {
        CalculationContext context = contextFor(ability, chance, minBonus, maxBonus);
        new CritDamageModifier().apply(context);
        return context.getAbility().getHits();
    }

    private static CalculationContext contextFor(AbilityId ability, double chance, double minBonus, double maxBonus) {
        CalculationContext context = BaseCombatState.baseState();
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            hit.setCurrentMin(HIT_MIN);
            hit.setCurrentMax(HIT_MAX);
            hit.setCurrentDamage((HIT_MIN + HIT_MAX) / 2);
            hit.setCritChanceModifier(chance);
            hit.setCritDamages(minBonus, maxBonus);
        }
        return context;
    }
}
