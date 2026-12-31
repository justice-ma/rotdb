package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.DamageResult;
import com.rotdb.calculation.domain.model.HitResult;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.injectors.BloatInjector;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;
import com.rotdb.shared.combat.domain.model.enums.Slots;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks Bloat, which deals 135% to 165% ability damage and then a quarter of that hit ten more times.
 * <p>
 * The quarter is taken after the critical strike and before anything that applies on the target, such as Vulnerability.
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Bloat">Bloat</a> and
 * <a href="https://runescape.wiki/w/Ability_damage">Ability damage</a>. The tests run the whole calculation, because
 * the later steps must treat the damage over time differently from the first hit.
 */
class BloatInjectorTests {
    private static final int ABILITY_DAMAGE = 10_000;

    /** The wiki's totals: 472.5% to 577.5% ability damage, 525% on average. */
    @Test
    void dealsTheFirstHitAndTenQuarters() {
        DamageResult result = calculate(bloat());

        assertEquals(11, result.getHit().size());
        assertHit(result.getHit().getFirst(), 13_500, 15_000, 16_500);
        for (HitResult hit : damageOverTime(result)) assertHit(hit, 3_375, 3_750, 4_125);
        assertEquals(47_250, result.getTotalMinNonCrit());
        assertEquals(52_500, result.getTotalAvgNonCrit());
        assertEquals(57_750, result.getTotalMaxNonCrit());
    }

    /** The damage over time can't be a critical strike itself, but it takes a quarter of a first hit that was one. */
    @Test
    void theDamageOverTimeFollowsACriticalFirstHit() {
        DamageResult result = calculate(bloat());

        assertEquals(20_250, result.getHit().getFirst().getHitMinCrit());
        assertEquals(24_750, result.getHit().getFirst().getHitMaxCrit());
        for (HitResult hit : damageOverTime(result)) {
            assertEquals(5_062, hit.getHitMinCrit());
            assertEquals(6_187, hit.getHitMaxCrit());
        }
    }

    /** If the quarter were taken after Vulnerability, the 10% would count twice: 4,083 instead of 3,712. */
    @Test
    void vulnerabilityBoostsEveryHitOnce() {
        DamageRequest request = bloat();
        request.getBuffs().getBuffSet().add(BuffId.VULNED);

        DamageResult result = calculate(request);

        assertEquals(14_850, result.getHit().getFirst().getHitMinNonCrit());
        for (HitResult hit : damageOverTime(result)) assertEquals(3_712, hit.getHitMinNonCrit());
    }

    /** "Every hit to that target deals up to 10% extra damage" (Haunted), up to 20% ability damage. */
    @Test
    void hauntedBoostsEveryHit() {
        DamageRequest request = bloat();
        request.getBuffs().getBuffSet().add(BuffId.HAUNTED);

        DamageResult result = calculate(request);

        assertEquals(14_850, result.getHit().getFirst().getHitMinNonCrit());
        for (HitResult hit : damageOverTime(result)) assertEquals(3_712, hit.getHitMinNonCrit());
    }

    /** Boosts that don't apply on the target only reach the damage over time through the first hit. */
    @Test
    void otherBoostsCountOnce() {
        DamageRequest request = bloat();
        request.getBuffs().getBuffSet().add(BuffId.BERSERKERSFURY);
        request.getSkills().setCurrentHp(request.getSkills().getMaxHp() * 85 / 100);

        DamageResult result = calculate(request);

        // 1% at this life
        assertEquals(13_635, result.getHit().getFirst().getHitMinNonCrit());
        for (HitResult hit : damageOverTime(result)) assertEquals(3_408, hit.getHitMinNonCrit());
    }

    /** Guardian's Triumph boosts the next basic ability by 20% per stack. Bloat is an enhanced ability. */
    @ParameterizedTest(name = "{0} stacks")
    @ValueSource(ints = {1, 6})
    void guardiansTriumphDoesNotBoostBloat(int stacks) {
        DamageRequest request = bloat();
        request.getBuffs().getBuffStacks().put(BuffId.GUARDIANSTRIUMPH, stacks);

        DamageResult result = calculate(request);

        assertEquals(13_500, result.getHit().getFirst().getHitMinNonCrit());
        for (HitResult hit : damageOverTime(result)) assertEquals(3_375, hit.getHitMinNonCrit());
    }

    /**
     * After Rend, gloves of passage make the target take more damage from bleeds. The wiki's list of
     * <a href="https://runescape.wiki/w/Abilities#Bleed_abilities">bleeds</a> has no necromancy abilities.
     */
    @Test
    void glovesOfPassageDoNotBoostBloat() {
        DamageRequest request = bloat();
        request.getBuffs().getBuffSet().add(BuffId.SMASH);
        request.getEquipment().getGloves().getEffect().add(Effect.GLOVESOFPASSAGE);

        for (HitResult hit : damageOverTime(calculate(request))) assertEquals(3_375, hit.getHitMinNonCrit());
    }

    /** Every 1.8 seconds after the first hit, which is 3 ticks. */
    @Test
    void theDamageOverTimeHitsEveryThreeTicks() {
        CalculationContext context = BaseCombatState.baseState();
        context.setAbility(AbilityProvider.get(AbilityId.BLOAT, context.getEquipment(), context.getBuffs()));

        new BloatInjector().apply(context);

        List<AbilityHitsContext> hits = context.getAbility().getHits();
        for (int i = 1; i < hits.size(); i++) {
            assertEquals(3, hits.get(i).getHitTiming() - hits.get(i - 1).getHitTiming());
        }
    }

    @ParameterizedTest
    @CsvSource({"SOULSAP, 1", "FINGEROFDEATH, 1"})
    void otherAbilitiesGetNoDamageOverTime(AbilityId ability, int hits) {
        DamageRequest request = bloat();
        request.setAbilityId(ability);

        assertEquals(hits, calculate(request).getHit().size());
    }

    private static void assertHit(HitResult hit, int min, int average, int max) {
        assertEquals(min, hit.getHitMinNonCrit());
        assertEquals(average, hit.getHitAvgNonCrit());
        assertEquals(max, hit.getHitMaxNonCrit());
    }

    private static List<HitResult> damageOverTime(DamageResult result) {
        return result.getHit().subList(1, 11);
    }

    private static DamageResult calculate(DamageRequest request) {
        return new CalculationEngine().calculateAbilityDamageFromBaseAbilityDamage(request);
    }

    private static DamageRequest bloat() {
        CalculationContext state = BaseCombatState.baseState();
        state.getEquipment().getMainhand().setClazz(CombatStyles.NECROMANCY);
        state.getEquipment().getMainhand().setSlot(Slots.MAINHAND);

        DamageRequest request = new DamageRequest();
        request.setAbilityId(AbilityId.BLOAT);
        request.setBaseAbilityDamage(ABILITY_DAMAGE);
        request.setHitCapMode(HitCapMode.UNCAPPED);
        request.setEquipment(state.getEquipment());
        request.setBuffs(state.getBuffs());
        request.setTarget(state.getTarget());
        request.setSkills(state.getSkills());
        request.setPerks(state.getPerks());
        request.setFamiliar(state.getFamiliar());
        request.setSelectedPrayers(state.getPrayer());
        request.setSpell(new SpellContext());
        return request;
    }
}
