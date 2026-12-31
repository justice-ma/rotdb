package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.DamageResult;
import com.rotdb.calculation.domain.model.HitResult;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.shared.combat.domain.model.enums.Slots;
import com.rotdb.shared.combat.domain.model.enums.WeaponStyle;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks how much damage the Seren godbow's special attack, Crystal Rain, deals to targets of different sizes.
 * <p>
 * The first arrow always lands. The other four land on different random squares of the 5x5 area around the target's
 * centre, and only hit if the target stands there. In the average, an arrow counts for its chance to land.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Crystal_Rain">Crystal Rain</a>. The tests run the whole calculation, because later
 * steps, such as Split Soul and the hit cap, must work with the damage of an arrow that lands.
 */
class CrystalRainArrowsModifierTests {
    private static final int ABILITY_DAMAGE = 10_000;
    /** Every arrow and every extra hit can round down once. */
    private static final int ROUNDING = 5;

    /** The wiki's expected ability damage: 140%, 210%, 326.7%, 490% and 700%. */
    @ParameterizedTest(name = "{0}x{0}: {1}")
    @CsvSource({"1, 14000", "2, 21000", "3, 32667", "4, 49000", "5, 70000", "6, 70000", "10, 70000"})
    void largerTargetsAreHitByMoreArrows(int size, int expected) {
        assertEquals(expected, averageDamage(calculate(crystalRain(size))), ROUNDING);
    }

    @Test
    void everyArrowHitsATargetOfFiveByFive() {
        List<HitResult> arrows = calculate(crystalRain(5)).getHit();

        assertEquals(5, arrows.size());
        for (HitResult arrow : arrows) {
            assertEquals(12_500, arrow.getHitMinNonCrit());
            assertEquals(15_500, arrow.getHitMaxNonCrit());
        }
    }

    @ParameterizedTest(name = "{0}x{0}")
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void theFirstArrowAlwaysLands(int size) {
        assertEquals(12_500, calculate(crystalRain(size)).getHit().getFirst().getHitMinNonCrit());
    }

    /** Split Soul turns less of a large hit into damage, so it must use a whole arrow, not one scaled by its chance. */
    @ParameterizedTest(name = "{0}x{0}")
    @ValueSource(ints = {2, 3, 4, 5})
    void splitSoulUsesArrowsThatLand(int size) {
        double oneArrow = averageDamage(calculate(withSplitSoul(crystalRain(1))));

        assertEquals(oneArrow * expectedArrows(size), averageDamage(calculate(withSplitSoul(crystalRain(size)))), ROUNDING);
    }

    /** Each arrow would deal at least 37,500, so each one that lands is capped. */
    @ParameterizedTest(name = "{0}x{0}: {1}")
    @CsvSource({"1, 30000", "2, 45000", "3, 70000", "4, 105000", "5, 150000"})
    void theHitCapAppliesToArrowsThatLand(int size, int expected) {
        DamageRequest request = crystalRain(size);
        request.setBaseAbilityDamage(30_000);
        request.setHitCapMode(HitCapMode.CAP_30000);

        assertEquals(expected, averageDamage(calculate(request)), ROUNDING);
    }

    /**
     * Dragonstone bolts add one dragonfire hit of twice the first arrow's 14,000, whatever the target's size. Provisional:
     * in game on 2026-12-30, the project owner saw about one proc in 12 casts, with a single dragonfire hit. The wiki says
     * that ammunition effects other than damage boosts only count for the first arrow, but doesn't name dragonfire.
     */
    @ParameterizedTest(name = "{0}x{0}: {1}")
    @CsvSource({"1, 42000", "2, 49000", "3, 60667", "4, 77000", "5, 98000"})
    void onlyTheFirstArrowTriggersDragonfire(int size, int expected) {
        DamageResult result = calculate(withBolts(crystalRain(size), Effect.DRAGONSTONEE, 100));

        assertEquals(expected, averageDamage(result), ROUNDING);
        assertEquals(1, result.getHit().stream().filter(hit -> hit.getHitType() == HitType.DRAGONFIRE).count());
    }

    /**
     * When ruby bolts trigger, they do so for every arrow (project owner). The wiki says the same of other damage boosts.
     * At full life each arrow gets 400% ability damage more. The average is the same as if every arrow had its own chance.
     */
    @ParameterizedTest(name = "{0}x{0}, {1}% chance: {2}")
    @CsvSource({"5, 100, 270000", "5, 5, 80000", "3, 100, 126000", "1, 100, 54000"})
    void rubyBoltsRaiseEveryArrowThatLands(int size, int chance, int expected) {
        assertEquals(expected, averageDamage(calculate(withBolts(crystalRain(size), Effect.RUBYE, chance))), ROUNDING);
    }

    /**
     * The first arrow sets off Perfect Equilibrium, so its hit always lands too. It deals 12% to 16% ability damage and 33%
     * to 37% of that arrow (RuneScape Wiki): 1200 + 33% of 12,500, up to 1600 + 37% of 15,500.
     */
    @ParameterizedTest(name = "{0}x{0}")
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void perfectEquilibriumKeepsItsFullDamage(int size) {
        List<HitResult> procs = calculate(withLastGuardian(crystalRain(size), 7)).getHit().stream()
                .filter(hit -> hit.getHitType() == HitType.PERFECTEQUILIBRIUM).toList();

        assertEquals(1, procs.size());
        assertEquals(5_325, procs.getFirst().getHitMinNonCrit());
        assertEquals(7_335, procs.getFirst().getHitMaxNonCrit());
    }

    /**
     * Diamond bolts work like ruby: one proc makes every arrow deal 125% more. On the wiki, a proc's damage boost applies to
     * arrow 1 and therefore to all arrows.
     */
    @ParameterizedTest(name = "{0}x{0}, {1}% chance: {2}")
    @CsvSource({"5, 100, 157500", "5, 5, 74375", "3, 100, 73500", "1, 100, 31500"})
    void diamondBoltsRaiseEveryArrowThatLands(int size, int chance, int expected) {
        DamageResult result = calculate(withBolts(crystalRain(size), Effect.DIAMONDE, chance));

        assertEquals(expected, averageDamage(result), ROUNDING);
        if (chance == 100 && size == 5) {
            for (HitResult arrow : result.getHit()) assertEquals(28_125, arrow.getHitMinNonCrit());
        }
    }

    /** Only the first arrow is certain to land on targets below 5x5. A 2x2 has room for three of the others. */
    @ParameterizedTest(name = "{0}x{0}: {1} to {2}")
    @CsvSource({"1, 12500, 15500", "2, 12500, 62000", "3, 12500, 77500", "4, 12500, 77500", "5, 62500, 77500"})
    void theTotalRangeGoesFromTheFewestToTheMostArrows(int size, int min, int max) {
        DamageResult result = calculate(crystalRain(size));

        assertEquals(min, result.getTotalMinNonCrit());
        assertEquals(max, result.getTotalMaxNonCrit());
        assertEquals(min * 100 / ABILITY_DAMAGE, result.getMinCoeff());
        assertEquals(max * 100 / ABILITY_DAMAGE, result.getMaxCoeff());
    }

    @Test
    void arrowsThatCanMissCountForTheirChanceToLand() {
        List<Integer> averages = calculate(crystalRain(3)).getHit().stream().map(HitResult::getHitAvgNonCrit).toList();

        assertEquals(List.of(14_000, 4_667, 4_667, 4_667, 4_667), averages);
    }

    @Test
    void targetSizeDoesNotChangeOtherAbilities() {
        DamageRequest small = crystalRain(1);
        DamageRequest large = crystalRain(5);
        small.setAbilityId(AbilityId.RAPIDFIRE);
        large.setAbilityId(AbilityId.RAPIDFIRE);

        assertEquals(averageDamage(calculate(small)), averageDamage(calculate(large)));
    }

    /** The wiki's formula: four arrows over the 24 squares that the first arrow leaves. */
    private static double expectedArrows(int size) {
        return 1 + 4 * (size * size - 1) / 24.0;
    }

    /** Without critical strikes, to compare with the wiki's percentages. */
    private static double averageDamage(DamageResult result) {
        return result.getTotalAvgNonCrit();
    }

    private static DamageResult calculate(DamageRequest request) {
        return new CalculationEngine().calculateAbilityDamageFromBaseAbilityDamage(request);
    }

    private static DamageRequest withSplitSoul(DamageRequest request) {
        request.getBuffs().getBuffSet().add(BuffId.SPLITSOUL);
        return request;
    }

    /** Bolts need a crossbow, so Crystal Rain comes from an Essence of Finality here. */
    private static DamageRequest withBolts(DamageRequest request, Effect bolts, int chance) {
        request.getEquipment().getMainhand().setTitle("Ascension crossbow");
        request.getEquipment().getMainhand().setStyle(WeaponStyle.BOLT);
        request.getEquipment().getMainhand().setSlot(Slots.MAINHAND);
        request.getEquipment().getNeck().setTitle("Essence of Finality amulet");
        request.getEquipment().getAmmo().getEffect().add(bolts);
        request.getBuffs().getBuffStacks().put(BuffId.BOLTPROCCHANCE, chance);
        return request;
    }

    /** Uses Crystal Rain from an Essence of Finality while holding the Bow of the Last Guardian. */
    private static DamageRequest withLastGuardian(DamageRequest request, int stacks) {
        request.getEquipment().getMainhand().setTitle("Bow of the Last Guardian");
        request.getEquipment().getNeck().setTitle("Essence of Finality amulet");
        request.getBuffs().getBuffStacks().put(BuffId.PERFECTEQUILIBRIUMSTACKS, stacks);
        return request;
    }

    private static DamageRequest crystalRain(int size) {
        CalculationContext state = BaseCombatState.baseState();
        state.getEquipment().getMainhand().setTitle("Seren godbow");
        state.getEquipment().getMainhand().setClazz(CombatStyles.RANGED);
        state.getEquipment().getMainhand().setSlot(Slots.TWOHANDED);
        state.getTarget().setSize(size);

        DamageRequest request = new DamageRequest();
        request.setAbilityId(AbilityId.CRYSTALRAIN);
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
