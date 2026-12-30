package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.DamageResult;
import com.rotdb.calculation.domain.model.EffectiveStatsRequest;
import com.rotdb.calculation.domain.model.HitResult;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.CriticalStrikeModifier;
import com.rotdb.calculation.domain.modifiers.injectors.InstabilityInjector;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.shared.combat.domain.model.enums.Perks;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.List;

import static com.rotdb.calculation.HitAssertions.assertPercent;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks the Lightning Surges that magic critical strikes set off during Instability.
 * <p>
 * A surge counts as its own cast: it has the player's global critical strike chance, without bonuses that belong to the
 * ability that set it off. Sources:
 * <ul>
 * <li>RuneScape Wiki (read on 2026-12-30): <a href="https://runescape.wiki/w/Instability">Instability</a> and
 * <a href="https://runescape.wiki/w/Channeller%27s_ring">Channeller's ring</a>, whose bonuses don't affect surges.</li>
 * <li>Developer world, 2026-12-30: Smoke Tendrils' surges aren't always critical strikes. In two casts after Greater
 * Concentrated Blast with Runic Charge, 1 of 8 surges was. With the 51% bonus, about 5 would be.</li>
 * </ul>
 */
class InstabilityInjectorTests {

    @Test
    void everyHitCanSetOffASurgeOneTickLater() {
        List<AbilityHitsContext> hits = hitsAfterInjector(AbilityId.WILDMAGIC, CombatStyles.MAGIC, true);

        assertEquals(List.of(HitType.BASE, HitType.INSTABILITY, HitType.BASE, HitType.INSTABILITY),
                hits.stream().map(AbilityHitsContext::getType).toList());
        for (int i = 1; i < hits.size(); i += 2) {
            assertPercent(70, 90, hits.get(i));
            assertEquals(hits.get(i - 1).getHitTiming() + 1, hits.get(i).getHitTiming());
        }
    }

    /** A surge is only as likely as the critical strike that sets it off. Wild Magic has a 20% chance. */
    @Test
    void surgesAreAsLikelyAsTheirCrit() {
        assertEquals(0.2, hitsAfterInjector(AbilityId.WILDMAGIC, CombatStyles.MAGIC, true).get(1).getExpectedOccurences(), 1e-9);
        assertEquals(1, hitsAfterInjector(AbilityId.SMOKETENDRILS, CombatStyles.MAGIC, true).get(1).getExpectedOccurences(), 1e-9);
    }

    @Test
    void surgesNeedInstabilityAndAMagicHitThatCanCrit() {
        assertEquals(2, hitsAfterInjector(AbilityId.WILDMAGIC, CombatStyles.MAGIC, false).size());
        assertEquals(2, hitsAfterInjector(AbilityId.PIERCINGSHOT, CombatStyles.RANGED, true).size());
        assertEquals(10, hitsAfterInjector(AbilityId.COMBUST, CombatStyles.MAGIC, true).size());
    }

    /** A hit's own bonuses make its surge more likely, but the surge keeps the player's normal 10% chance and 50% damage. */
    @ParameterizedTest(name = "{0}, Channeller''s ring {1}, Runic Charge {2}")
    @CsvSource({
            "ASPHYXIATE, false, false, 10 10 10 10",
            "ASPHYXIATE, true, false, 14 18 22 26",
            "GREATERCONCENTRATEDBLAST, false, false, 10 17 24",
            "GREATERCONCENTRATEDBLAST, false, true, 10 27 44",
            "GREATERCONCENTRATEDBLAST, true, true, 14 35 56",
            "WILDMAGIC, false, false, 20 20",
            "SMOKETENDRILS, false, false, 100 100 100 100"
    })
    void surgesDoNotShareTheCritBonusesOfTheirHit(AbilityId ability, boolean channellersRing, boolean runicCharge, String surgeChances) {
        CalculationContext context = magicContext();
        if (channellersRing) context.getEquipment().getRing().getEffect().add(Effect.CHANNELLERSRING);
        if (runicCharge) context.getBuffs().getBuffSet().add(BuffId.RUNICCHARGE);

        List<AbilityHitsContext> surges = surges(hitsAfterInjector(context, ability));

        assertArrayEquals(Arrays.stream(surgeChances.split(" ")).mapToDouble(Double::parseDouble).toArray(),
                surges.stream().mapToDouble(surge -> surge.getExpectedOccurences() * 100).toArray(), 1e-9);
        for (AbilityHitsContext surge : surges) {
            assertEquals(10, surge.getCritChanceModifier() * 100, 1e-9);
            assertEquals(50, surge.getMinCritDamage() * 100, 1e-9);
            assertEquals(50, surge.getMaxCritDamage() * 100, 1e-9);
        }
    }

    /** The next ability uses up Concentrated Blast's bonus, so its surges are more likely but don't get the bonus themselves. */
    @ParameterizedTest(name = "{0}, Runic Charge {1}: {2}%")
    @CsvSource({
            "CONCENTRATEDBLASTBUFF, false, 25",
            "CONCENTRATEDBLASTBUFF, true, 55",
            "GREATERCONCENTRATEDBLASTBUFF, false, 31",
            "GREATERCONCENTRATEDBLASTBUFF, true, 61"
    })
    void surgesDoNotGetTheConcentratedBlastBonus(BuffId concentratedBlast, boolean runicCharge, double surgeChance) {
        CalculationContext context = magicContext();
        context.getBuffs().getBuffSet().add(concentratedBlast);
        if (runicCharge) context.getBuffs().getBuffSet().add(BuffId.RUNICCHARGE);

        for (AbilityHitsContext surge : surges(hitsAfterInjector(context, AbilityId.ASPHYXIATE))) {
            assertEquals(surgeChance, surge.getExpectedOccurences() * 100, 1e-9);
            assertEquals(10, surge.getCritChanceModifier() * 100, 1e-9);
        }
    }

    /** Equilibrium stops critical strikes, even guaranteed ones, so nothing sets off a surge. */
    @Test
    void equilibriumStopsSmokeTendrilsSurges() {
        CalculationContext context = magicContext();
        context.getPerks().getPerk().put(Perks.EQUILIBRIUM, 4);

        assertEquals(List.of(), surges(hitsAfterInjector(context, AbilityId.SMOKETENDRILS)));
    }

    /** Biting applies to everything the player does, so surges get it too. */
    @Test
    void surgesGetBonusesThatApplyToEverything() {
        CalculationContext context = magicContext();
        context.getPerks().getPerk().put(Perks.BITING, 4);

        assertEquals(18.8, surges(hitsAfterInjector(context, AbilityId.ASPHYXIATE)).getFirst().getCritChanceModifier() * 100, 1e-9);
    }

    /** The same rule on the final result: the ring makes a surge happen more often, but no surge hits harder. */
    @Test
    void channellersRingDoesNotMakeSurgesHitHarder() {
        List<HitResult> without = surges(resultFor(AbilityId.ASPHYXIATE, false));
        List<HitResult> with = surges(resultFor(AbilityId.ASPHYXIATE, true));
        double[] timesAsLikely = {1.4, 1.8, 2.2, 2.6};

        assertEquals(4, with.size());
        for (int i = 0; i < 4; i++) {
            assertEquals(without.get(i).getHitMaxCrit(), with.get(i).getHitMaxCrit());
            assertEquals(without.get(i).getHitAvgDamage() * timesAsLikely[i], with.get(i).getHitAvgDamage(), 3);
        }
    }

    /** At 2000 ability damage a surge averages 1600, or 2400 as a critical strike, which happens 10% of the time. */
    @Test
    void smokeTendrilsAlwaysSetsOffSurgesThatSeldomCrit() {
        DamageResult result = resultFor(AbilityId.SMOKETENDRILS, false);

        assertEquals(4, surges(result).size());
        for (HitResult surge : surges(result)) {
            assertEquals(1400, surge.getHitMinNonCrit());
            assertEquals(1800, surge.getHitMaxNonCrit());
            assertEquals(2700, surge.getHitMaxCrit());
            assertEquals(1680, surge.getHitAvgDamage(), 1);
        }
        // Four guaranteed critical strikes (280% x 1.5) and four surges (70%).
        assertEquals(14000, result.getTotalMinNonCrit(), 4);
    }

    private static DamageResult resultFor(AbilityId ability, boolean channellersRing) {
        CalculationContext state = magicContext();
        if (channellersRing) state.getEquipment().getRing().getEffect().add(Effect.CHANNELLERSRING);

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

    private static List<HitResult> surges(DamageResult result) {
        return result.getHit().stream().filter(hit -> hit.getHitType() == HitType.INSTABILITY).toList();
    }

    private static List<AbilityHitsContext> surges(List<AbilityHitsContext> hits) {
        return hits.stream().filter(hit -> hit.getType() == HitType.INSTABILITY).toList();
    }

    private static CalculationContext magicContext() {
        CalculationContext context = BaseCombatState.baseState();
        context.getEquipment().getMainhand().setClazz(CombatStyles.MAGIC);
        context.getBuffs().getBuffSet().add(BuffId.INSTABILITY);
        return context;
    }

    private static List<AbilityHitsContext> hitsAfterInjector(AbilityId ability, CombatStyles style, boolean instability) {
        CalculationContext context = magicContext();
        context.getEquipment().getMainhand().setClazz(style);
        if (!instability) context.getBuffs().getBuffSet().remove(BuffId.INSTABILITY);
        return hitsAfterInjector(context, ability);
    }

    private static List<AbilityHitsContext> hitsAfterInjector(CalculationContext context, AbilityId ability) {
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        context.setEffectiveStatsResult(new CalculationEngine().calculateEffectiveStats(new EffectiveStatsRequest(
                context.getBuffs(), context.getSkills(), context.getEquipment(), context.getFamiliar(), context.getPerks())));
        new CriticalStrikeModifier().apply(context);

        new InstabilityInjector().apply(context);

        return context.getAbility().getHits();
    }
}
