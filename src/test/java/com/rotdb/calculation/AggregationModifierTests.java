package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.DamageResult;
import com.rotdb.calculation.domain.model.HitResult;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.model.context.DamageContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.AggregationModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.AbilityTier;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks how the hits of an ability are added up into its totals.
 * <p>
 * Lightning Surges only happen when the hit before them is a critical strike. The expected values follow the formula on
 * the RuneScape Wiki's <a href="https://runescape.wiki/w/Instability">Instability</a> page (read on 2026-12-31):
 * (1 - p) x hit + p x (critical hit + surge). At 2000 ability damage, with a 10% chance of 50% more damage, a surge deals
 * 1400 to 1800, or 2100 to 2700 as a critical strike, and 1680 on average.
 * <a href="https://runescape.wiki/w/Wild_Magic">Wild Magic</a>'s own hits have a 20% chance of 70% more damage.
 */
class AggregationModifierTests {
    /** Every hit can round down once. */
    private static final int ROUNDING = 8;

    /** Each kind of hit gets its own power of ten, so a missing or repeated one shows in the total. */
    @Test
    void everyKindOfHitIsAddedOnce() {
        List<HitType> types = List.of(HitType.BASE, HitType.SPLITSOUL, HitType.PERFECTEQUILIBRIUM, HitType.DRAGONFIRE, HitType.POISON);
        List<AbilityHitsContext> hits = new ArrayList<>();
        int unit = 1;
        for (HitType type : types) {
            hits.add(hit(type, unit));
            unit *= 10;
        }

        DamageContext total = totalOf(hits);

        assertEquals(11111, total.getCurrentMin());
        assertEquals(22222, total.getCurrentDamage());
        assertEquals(33333, total.getCurrentMax());
        assertEquals(44444, total.getNonCritMin());
        assertEquals(55555, total.getNonCritDamage());
        assertEquals(66666, total.getNonCritMax());
        assertEquals(77777, total.getCritMin());
        assertEquals(88888, total.getCritDamage());
        assertEquals(99999, total.getCritMax());
    }

    /** The ability card shows the ability's own percentages, without extra hits. Poison is a conjure's own hit. */
    @Test
    void onlyTheAbilitysOwnHitsCountForItsPercentages() {
        List<AbilityHitsContext> hits = new ArrayList<>();
        for (HitType type : HitType.values()) hits.add(hit(type, 1));

        DamageContext total = totalOf(hits);

        assertEquals(180, total.getMinPercent(), 1e-6);
        assertEquals(220, total.getMaxPercent(), 1e-6);
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
            "MAGICAUTO, 2268",  // 90% x 2000 + 10% x (3000 + 1680)
            "WILDMAGIC, 7056"   // Two hits of 80% x 2800 + 20% x (4760 + 1680)
    })
    void theAverageCountsSurgesByTheirChance(AbilityId ability, int expected) {
        assertEquals(expected, calculate(ability).getTotalAvgDamage(), ROUNDING);
    }

    /** When every hit is a critical strike, each one sets off a surge, which seldom is one itself. */
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
            "MAGICAUTO, 4680",      // 3000 + 1680
            "WILDMAGIC, 12880",     // Two hits of 4760 + 1680
            "SMOKETENDRILS, 16170"  // 315% x 1.5, and four surges
    })
    void theCriticalAverageUsesTheAverageSurge(AbilityId ability, int expected) {
        assertEquals(expected, calculate(ability).getTotalAvgCrit(), ROUNDING);
    }

    /** A surge can be an ordinary hit or a critical strike, so it goes from 1400 to 2700. */
    @Test
    void theCriticalRangeGoesFromTheLowestToTheHighestSurge() {
        DamageResult result = calculate(AbilityId.MAGICAUTO);

        assertEquals(2700 + 1400, result.getTotalMinCrit());
        assertEquals(3300 + 2700, result.getTotalMaxCrit());
    }

    @Test
    void ordinaryHitsSetOffNoSurges() {
        DamageResult result = calculate(AbilityId.MAGICAUTO);

        assertEquals(1800, result.getTotalMinNonCrit());
        assertEquals(2000, result.getTotalAvgNonCrit());
        assertEquals(2200, result.getTotalMaxNonCrit());
    }

    /**
     * The site shows these as "Average Min" and "Average Max", weighted by the critical strike chance. A surge depends on
     * that chance, so it's weighted too: 1470 to 1890 on average, times the chance that it happens.
     */
    @ParameterizedTest(name = "{0}: {1} to {2}")
    @CsvSource({
            "MAGICAUTO, 2037, 2499",       // 1890 + 147, 2310 + 189
            "WILDMAGIC, 6288, 7824",       // Two hits of 2850 + 294, 3534 + 378
            "SMOKETENDRILS, 14280, 18060"  // 8400 + 4 x 1470, 10500 + 4 x 1890
    })
    void theWeightedRangeCountsSurgesByTheirChance(AbilityId ability, int min, int max) {
        DamageResult result = calculate(ability);

        assertEquals(min, result.getTotalMinDamage(), ROUNDING);
        assertEquals(max, result.getTotalMaxDamage(), ROUNDING);
    }

    /** The site's graph draws a bar for every hit in each of these views, so the bars have to match the totals. */
    @ParameterizedTest(name = "{0}")
    @EnumSource(value = AbilityId.class, names = {"MAGICAUTO", "WILDMAGIC", "ASPHYXIATE", "SMOKETENDRILS"})
    void theHitsAddUpToEveryTotal(AbilityId ability) {
        DamageResult result = calculate(ability);

        assertEquals(result.getTotalMinDamage(), sum(result, HitResult::getHitMinDamage));
        assertEquals(result.getTotalAvgDamage(), sum(result, HitResult::getHitAvgDamage));
        assertEquals(result.getTotalMaxDamage(), sum(result, HitResult::getHitMaxDamage));
        assertEquals(result.getTotalMinNonCrit(), sum(result, HitResult::getHitMinNonCrit));
        assertEquals(result.getTotalAvgNonCrit(), sum(result, HitResult::getHitAvgNonCrit));
        assertEquals(result.getTotalMaxNonCrit(), sum(result, HitResult::getHitMaxNonCrit));
        assertEquals(result.getTotalMinCrit(), sum(result, HitResult::getHitMinCrit));
        assertEquals(result.getTotalAvgCrit(), sum(result, HitResult::getHitAvgCrit));
        assertEquals(result.getTotalMaxCrit(), sum(result, HitResult::getHitMaxCrit));
    }

    private static int sum(DamageResult result, ToIntFunction<HitResult> value) {
        return result.getHit().stream().mapToInt(value).sum();
    }

    /** Its value is the unit times 1 to 9, in the order in which the totals are checked. */
    private static AbilityHitsContext hit(HitType type, int unit) {
        AbilityHitsContext hit = new AbilityHitsContext(0.9, 1.1, false, AbilityTier.BASIC, 0, type, 0);
        hit.setCurrentMin(unit);
        hit.setCurrentDamage(2 * unit);
        hit.setCurrentMax(3 * unit);
        hit.setNonCritMin(4 * unit);
        hit.setNonCritDamage(5 * unit);
        hit.setNonCritMax(6 * unit);
        hit.setCritMin(7 * unit);
        hit.setCritDamage(8 * unit);
        hit.setCritMax(9 * unit);
        return hit;
    }

    private static DamageContext totalOf(List<AbilityHitsContext> hits) {
        CalculationContext context = BaseCombatState.baseState();
        context.setAbility(AbilityProvider.get(AbilityId.MAGICAUTO, context.getEquipment(), context.getBuffs()));
        context.getAbility().setHits(hits);
        new AggregationModifier().apply(context);
        return context.getDamage();
    }

    private static DamageResult calculate(AbilityId ability) {
        CalculationContext state = BaseCombatState.baseState();
        state.getEquipment().getMainhand().setClazz(CombatStyles.MAGIC);
        state.getBuffs().getBuffSet().add(BuffId.INSTABILITY);

        DamageRequest request = new DamageRequest();
        request.setAbilityId(ability);
        request.setBaseAbilityDamage(2000);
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
}
