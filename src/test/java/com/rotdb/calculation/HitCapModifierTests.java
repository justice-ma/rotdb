package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.DamageFigures;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.DamageResult;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.HitCapModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;
import com.rotdb.shared.combat.domain.model.enums.Slots;
import com.rotdb.shared.combat.domain.model.enums.WeaponStyle;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Checks the limit on the damage of a single hit.
 * <p>
 * The rules come from the RuneScape Wiki (read on 2026-12-31): <a href="https://runescape.wiki/w/Maximum_hit">Maximum
 * hit</a> and <a href="https://runescape.wiki/w/Damage_cap">Damage cap</a>. A hit deals up to 30,000, critical strike or
 * not, or 32,500 to the red health bar of Zamorak, Lord of Chaos. Leagues have no limit. The cap comes after every other
 * modifier and counts for each hit separately.
 * <p>
 * Damage is rolled evenly between the minimum and the maximum, and only a roll above the cap is lowered. So the averages
 * expected here are worked out from the rolls: capping the average instead would overlook the rolls that lose damage.
 */
class HitCapModifierTests {
    private static final Consumer<CalculationContext> NOTHING = state -> {};

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"CAP_30000, 30000", "CAP_32500, 32500", "UNCAPPED, 60000"})
    void limitsTheHighestHit(HitCapMode mode, int highest) {
        AbilityHitsContext hit = capped(mode, hit(36_000, 40_000, 0.1));

        assertEquals(highest, hit.getCritMax());
        assertEquals(Math.min(highest, 40_000), hit.getNonCritMax());
    }

    @Test
    void leavesSmallerHitsAlone() {
        AbilityHitsContext hit = capped(HitCapMode.CAP_30000, hit(10_000, 12_000, 0.1));

        assertEquals(List.of(10_000, 11_000, 12_000), List.of(hit.getNonCritMin(), hit.getNonCritDamage(), hit.getNonCritMax()));
        assertEquals(List.of(15_000, 16_500, 18_000), List.of(hit.getCritMin(), hit.getCritDamage(), hit.getCritMax()));
        assertEquals(11_550, hit.getCurrentDamage());
    }

    @Test
    void everyHitHasItsOwnCap() {
        CalculationContext context = contextWith(HitCapMode.CAP_30000, hit(40_000, 40_000, 0), hit(20_000, 20_000, 0));
        new HitCapModifier().apply(context);

        assertEquals(List.of(30_000, 20_000),
                context.getAbility().getHits().stream().map(AbilityHitsContext::getCurrentDamage).toList());
    }

    /** From 25,000 to 35,000, half the rolls average 27,500 and the other half are lowered to 30,000. */
    @ParameterizedTest(name = "{0} to {1}: {2}")
    @CsvSource({"25000, 35000, 28750", "28000, 32000, 29500", "20000, 40000, 27500", "31000, 35000, 30000"})
    void onlyRollsAboveTheCapAreLowered(int min, int max, int average) {
        AbilityHitsContext hit = capped(HitCapMode.CAP_30000, hit(min, max, 0));

        assertEquals(average, hit.getNonCritDamage(), 1);
        assertEquals(average, hit.getCurrentDamage(), 1);
    }

    /** Critical strikes go from 27,000 to 33,000, so half of them average 28,500 and the other half are lowered to 30,000. */
    @Test
    void onlyCriticalStrikesAboveTheCapAreLowered() {
        AbilityHitsContext hit = capped(HitCapMode.CAP_30000, hit(18_000, 22_000, 0.1));

        assertEquals(29_250, hit.getCritDamage(), 1);
    }

    /** Critical strikes are 50% stronger here. In the first three cases they all deal 30,000, and ordinary hits 27,000. */
    @ParameterizedTest(name = "{0} to {1}, {2} chance: {3}")
    @CsvSource({
            "26000, 28000, 0.1, 27300", "26000, 28000, 0.5, 28500", "26000, 28000, 1, 30000",
            "18000, 22000, 0.5, 24625", "10000, 12000, 0.5, 13750"
    })
    void theOverallAverageMixesCappedHits(int min, int max, double critChance, int average) {
        assertEquals(average, capped(HitCapMode.CAP_30000, hit(min, max, critChance)).getCurrentDamage(), 1);
    }

    /**
     * The FSOA rolls the critical strike bonus as well, here from 65% to 75%, so its hits are less evenly spread. The
     * average is compared with that of every combination of a damage roll and a bonus.
     */
    @ParameterizedTest(name = "{0} to {1}")
    @CsvSource({"18150, 20625", "17000, 18500", "14000, 20000", "16500, 17500"})
    void theFsoaRollsItsCriticalStrikeBonusToo(int min, int max) {
        AbilityHitsContext hit = new AbilityHitsContext();
        hit.setCurrentMin(min);
        hit.setCurrentMax(max);
        hit.setCurrentDamage((min + max) / 2);
        hit.setCritAndNonDamages(0.5, 0.65, 0.75, 0.7);
        double total = 0;
        int steps = 1000;
        for (int i = 0; i < steps; i++) {
            double roll = min + (max - min) * (i + 0.5) / steps;
            for (int j = 0; j < steps; j++) total += Math.min(30_000, roll * (1.65 + 0.1 * (j + 0.5) / steps));
        }

        capped(HitCapMode.CAP_30000, hit);

        assertEquals(total / steps / steps, hit.getCritDamage(), 2);
    }

    /** Shadow Tendrils always critically strikes, so its overall damage is that of a critical strike, whatever its chance. */
    @Test
    void hitsThatAlwaysCriticallyStrikeOnlyCountTheirCriticalStrikes() {
        AbilityHitsContext hit = hit(18_000, 22_000, 0.1);
        hit.setCurrentMin(hit.getCritMin());
        hit.setCurrentMax(hit.getCritMax());
        hit.setCurrentDamage(hit.getCritDamage());

        capped(HitCapMode.CAP_30000, hit);

        assertEquals(27_000, hit.getCurrentMin());
        assertEquals(29_250, hit.getCurrentDamage(), 1);
        assertEquals(30_000, hit.getCurrentMax());
    }

    /** Damage over time never critically strikes, so its critical strike values are the same as its ordinary ones. */
    @Test
    void damageOverTimeIsCappedWithoutCriticalStrikes() {
        AbilityHitsContext hit = hit(25_000, 35_000, 0.5);
        hit.setCurrentMin(25_000);
        hit.setCurrentMax(35_000);
        hit.setCurrentDamage(30_000);
        hit.setCritAndNonDamages(0, 0, 0, 0);

        capped(HitCapMode.CAP_30000, hit);

        assertEquals(28_750, hit.getCurrentDamage(), 1);
        assertEquals(List.of(25_000, 30_000), List.of(hit.getCurrentMin(), hit.getCurrentMax()));
    }

    /** The site's overall minimum and maximum also mix ordinary hits and critical strikes by their chance. */
    @Test
    void theOverallRangeMixesCappedHits() {
        AbilityHitsContext hit = capped(HitCapMode.CAP_30000, hit(26_000, 28_000, 0.1));

        assertEquals(26_400, hit.getCurrentMin(), 1);
        assertEquals(28_200, hit.getCurrentMax(), 1);
    }

    /** Overpower deals 520-570% ability damage in a single hit, so 52,000 to 57,000 here. */
    @ParameterizedTest(name = "{0}")
    @CsvSource({"CAP_30000, 30000", "CAP_32500, 32500"})
    void theDamageWithoutTheCapComesAlong(HitCapMode mode, int cap) {
        DamageResult result = calculate(AbilityId.OVERPOWER, 10_000, mode, NOTHING);

        assertEquals(List.of(cap, cap), List.of(result.getTotalMinNonCrit(), result.getTotalMaxNonCrit()));
        assertEquals(52_000, result.getUncapped().nonCritMin(), 1);
        assertEquals(54_500, result.getUncapped().nonCritAvg(), 1);
        assertEquals(57_000, result.getUncapped().nonCritMax(), 1);
    }

    /** At 5,000 ability damage, ordinary hits deal 26,000 to 28,500. Only critical strikes, 50% stronger, pass the cap. */
    @Test
    void onlyCriticalStrikesCanLoseDamage() {
        DamageResult result = calculate(AbilityId.OVERPOWER, 5_000, HitCapMode.CAP_30000, NOTHING);

        assertEquals(result.getTotalAvgNonCrit(), result.getUncapped().nonCritAvg());
        assertEquals(30_000, result.getTotalMinCrit());
        assertEquals(39_000, result.getUncapped().critMin(), 1);
        assertEquals(42_750, result.getUncapped().critMax(), 1);
    }

    /** Shadowfall's first two hits deal at most 105% ability damage, and its last one at least 255%. */
    @Test
    void onlyHitsAboveTheCapDiffer() {
        DamageResult result = calculate(AbilityId.SHADOWFALL, 15_000, HitCapMode.CAP_30000, NOTHING);

        assertThat(result.getUncappedHit().subList(0, 2)).usingRecursiveComparison().isEqualTo(result.getHit().subList(0, 2));
        assertEquals(30_000, result.getHit().get(2).getHitMinNonCrit());
        assertEquals(38_250, result.getUncappedHit().get(2).getHitMinNonCrit(), 1);
    }

    /** At 3,700 ability damage, the highest critical strike is 31,635, so only the lower cap takes something away. */
    @ParameterizedTest(name = "{0} at {1} ability damage: {2}")
    @CsvSource({"CAP_30000, 3700, true", "CAP_32500, 3700, false", "CAP_30000, 1000, false", "UNCAPPED, 10000, false"})
    void isEmptyWhenTheCapTakesNothingAway(HitCapMode mode, int abilityDamage, boolean losesDamage) {
        DamageResult result = calculate(AbilityId.OVERPOWER, abilityDamage, mode, NOTHING);

        if (losesDamage) assertNotNull(result.getUncapped());
        else assertNull(result.getUncapped());
        assertEquals(losesDamage, result.getUncappedHit() != null);
    }

    /** Some steps after the cap change the hits again, and they have to do the same without it. */
    @ParameterizedTest(name = "{0}")
    @MethodSource
    void equalsACalculationWithoutACap(String name, AbilityId ability, int abilityDamage, Consumer<CalculationContext> setup) {
        DamageResult capped = calculate(ability, abilityDamage, HitCapMode.CAP_30000, setup);
        DamageResult without = calculate(ability, abilityDamage, HitCapMode.UNCAPPED, setup);

        assertTrue(capped.getTotalAvgDamage() < without.getTotalAvgDamage());
        assertEquals(totals(without), capped.getUncapped());
        assertThat(capped.getUncappedHit()).usingRecursiveComparison().isEqualTo(without.getHit());
    }

    private static Stream<Arguments> equalsACalculationWithoutACap() {
        return Stream.of(
                arguments("Only a ruby bolt effect is above the cap", AbilityId.RANGEDAUTO, 10_000, bolts(Effect.RUBYE)),
                arguments("Dragonfire", AbilityId.RANGEDAUTO, 30_000, bolts(Effect.DRAGONSTONEE)),
                arguments("Arrows that can miss", AbilityId.CRYSTALRAIN, 25_000, (Consumer<CalculationContext>) state -> state.getTarget().setSize(3)),
                arguments("Instability", AbilityId.SMOKETENDRILS, 40_000, buff(BuffId.INSTABILITY)),
                arguments("Split Soul", AbilityId.SNIPE, 20_000, buff(BuffId.SPLITSOUL)),
                arguments("Splintering arrows", AbilityId.SNIPE, 20_000, (Consumer<CalculationContext>) state -> {
                    state.getEquipment().getMainhand().setStyle(WeaponStyle.ARROW);
                    state.getEquipment().getAmmo().getEffect().add(Effect.SPLINTERING);
                }));
    }

    private static Consumer<CalculationContext> buff(BuffId buff) {
        return state -> state.getBuffs().getBuffSet().add(buff);
    }

    /** Enchanted bolts with a chance of 10%. */
    private static Consumer<CalculationContext> bolts(Effect effect) {
        return state -> {
            state.getEquipment().getMainhand().setStyle(WeaponStyle.BOLT);
            state.getEquipment().getAmmo().getEffect().add(effect);
            state.getBuffs().getBuffStacks().put(BuffId.BOLTPROCCHANCE, 10);
        };
    }

    private static DamageFigures totals(DamageResult result) {
        return new DamageFigures(
                result.getTotalMinDamage(), result.getTotalMaxDamage(), result.getTotalAvgDamage(),
                result.getTotalMinCrit(), result.getTotalMaxCrit(), result.getTotalAvgCrit(),
                result.getTotalMinNonCrit(), result.getTotalMaxNonCrit(), result.getTotalAvgNonCrit());
    }

    private static DamageResult calculate(AbilityId ability, int abilityDamage, HitCapMode mode, Consumer<CalculationContext> setup) {
        CalculationContext state = BaseCombatState.baseState();
        state.getEquipment().getMainhand().setClazz(ability.getStyle());
        state.getEquipment().getMainhand().setSlot(Slots.TWOHANDED);
        setup.accept(state);

        DamageRequest request = new DamageRequest();
        request.setAbilityId(ability);
        request.setBaseAbilityDamage(abilityDamage);
        request.setHitCapMode(mode);
        request.setEquipment(state.getEquipment());
        request.setBuffs(state.getBuffs());
        request.setTarget(state.getTarget());
        request.setSkills(state.getSkills());
        request.setPerks(state.getPerks());
        request.setFamiliar(state.getFamiliar());
        request.setSelectedPrayers(state.getPrayer());
        request.setSpell(new SpellContext());
        return new CalculationEngine().calculateAbilityDamageFromBaseAbilityDamage(request);
    }

    private static AbilityHitsContext capped(HitCapMode mode, AbilityHitsContext hit) {
        new HitCapModifier().apply(contextWith(mode, hit));
        return hit;
    }

    private static CalculationContext contextWith(HitCapMode mode, AbilityHitsContext... hits) {
        CalculationContext context = BaseCombatState.baseState();
        context.setHitCapMode(mode);
        context.setAbility(AbilityProvider.get(AbilityId.OVERPOWER, context.getEquipment(), context.getBuffs())
                .copyWithHits(List.of(hits)));
        return context;
    }

    /** A hit as the critical strike step leaves it, with critical strikes that deal 50% more. */
    private static AbilityHitsContext hit(int min, int max, double critChance) {
        AbilityHitsContext hit = new AbilityHitsContext();
        hit.setCritChanceModifier(critChance);
        hit.setCurrentMin(min);
        hit.setCurrentMax(max);
        hit.setCurrentDamage((min + max) / 2);
        hit.setCritAndNonDamages(critChance, 0.5, 0.5, 0.5);
        return hit;
    }
}
