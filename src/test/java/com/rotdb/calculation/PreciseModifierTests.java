package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.AdditiveModifier;
import com.rotdb.calculation.domain.modifiers.abilityDamage.CritDamageModifier;
import com.rotdb.calculation.domain.modifiers.abilityDamage.MultiplicativeModifier;
import com.rotdb.calculation.domain.modifiers.abilityDamage.PreciseModifier;
import com.rotdb.calculation.domain.modifiers.injectors.BloatInjector;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Perks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks the Precise perk, which raises the minimum hit by 1.5% of the maximum hit per rank.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), unless a test says otherwise:
 * <a href="https://runescape.wiki/w/Precise">Precise</a>,
 * <a href="https://runescape.wiki/w/Conjuration">Conjuration</a> and
 * <a href="https://runescape.wiki/w/Ability_damage">Ability damage</a>.
 * {@link TrainingDummyReadingTests} checks Precise 6 against the game.
 */
class PreciseModifierTests {
    private static final int HIT_MIN = 8_000;
    private static final int HIT_MAX = 10_000;

    @ParameterizedTest(name = "Precise {0}: minimum {1}")
    @CsvSource({"1, 8150", "2, 8300", "3, 8450", "4, 8600", "5, 8750", "6, 8900"})
    void eachRankAddsAShareOfTheMaximumToTheMinimum(int rank, int minimum) {
        assertEveryHit(withPrecise(contextFor(AbilityId.SNIPE, HIT_MIN, HIT_MAX), rank), minimum, HIT_MAX);
    }

    /** The wiki's example: with Precise 6, a hit of 110%-130% becomes 121.7%-130%. */
    @Test
    void matchesTheWikisExample() {
        assertEveryHit(withPrecise(contextFor(AbilityId.PIERCINGSHOT, 11_000, 13_000), 6), 12_170, 13_000);
    }

    @Test
    void boostsEveryHitOfAnAbility() {
        assertEveryHit(withPrecise(contextFor(AbilityId.RAPIDFIRE, HIT_MIN, HIT_MAX), 6), 8_900, HIT_MAX);
    }

    /**
     * Precise 6 would raise 9,500-10,000 to 10,400. The game stops the minimum one below the maximum, as read with
     * Overpower on 2026-12-30. Later boosts must not move the maximum either.
     */
    @Test
    void theMinimumStopsOneBelowTheMaximum() {
        CalculationContext context = withPrecise(contextFor(AbilityId.OVERPOWER, 9_500, 10_000), 6);

        assertEveryHit(context, 9_999, 10_000);

        new AdditiveModifier().apply(context);
        new MultiplicativeModifier().apply(context);
        AbilityHitsContext hit = context.getAbility().getHits().getFirst();
        assertEquals(9_999, hit.getCurrentMin());
        assertEquals(10_000, hit.getCurrentMax());
    }

    @Test
    void changesNothingWithoutThePerk() {
        assertEveryHit(contextFor(AbilityId.SNIPE, HIT_MIN, HIT_MAX), HIT_MIN, HIT_MAX);
    }

    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {"DISMEMBER", "COMBUST", "CORRUPTIONSHOT", "CORRUPTIONBLAST"})
    void doesNotBoostDamageOverTime(AbilityId ability) {
        assertEveryHit(withPrecise(contextFor(ability, HIT_MIN, HIT_MAX), 6), HIT_MIN, HIT_MAX);
    }

    /** Bloat is the exception. Its damage over time is a quarter of the first hit, which does get Precise. */
    @Test
    void boostsBloatsDamageOverTime() {
        CalculationContext context = withPrecise(contextFor(AbilityId.BLOAT, HIT_MIN, HIT_MAX), 6);

        new PreciseModifier().apply(context);
        new CritDamageModifier().apply(context);
        new BloatInjector().apply(context);

        List<AbilityHitsContext> hits = context.getAbility().getHits();
        assertEquals(8_900, hits.get(0).getNonCritMin());
        assertEquals(2_225, hits.get(1).getNonCritMin());
        assertEquals(2_500, hits.get(1).getNonCritMax());
    }

    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {
            "CONJURESKELETONWARRIOR", "COMMANDSKELETONWARRIOR", "CONJUREPUTRIDZOMBIE", "COMMANDPUTRIDZOMBIE",
            "CONJUREVENGEFULGHOST", "COMMANDPHANTOMGUARDIAN"
    })
    void doesNotBoostConjuredSpirits(AbilityId ability) {
        assertEveryHit(withPrecise(contextFor(ability, HIT_MIN, HIT_MAX), 6), HIT_MIN, HIT_MAX);
    }

    private static void assertEveryHit(CalculationContext context, int minimum, int maximum) {
        new PreciseModifier().apply(context);

        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            assertEquals(minimum, hit.getCurrentMin(), "minimum");
            assertEquals(maximum, hit.getCurrentMax(), "maximum");
        }
    }

    private static CalculationContext withPrecise(CalculationContext context, int rank) {
        context.getPerks().getPerk().put(Perks.PRECISE, rank);
        return context;
    }

    private static CalculationContext contextFor(AbilityId ability, int min, int max) {
        CalculationContext context = BaseCombatState.baseState();
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        CombatStyles style = context.getAbility().getCombatStyle();
        context.getEquipment().getMainhand().setClazz(style);
        context.getEquipment().setCombatStyle(style);
        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            hit.setCurrentMin(min);
            hit.setCurrentMax(max);
        }
        return context;
    }
}
