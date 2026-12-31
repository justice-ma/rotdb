package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.AbilitySpecificModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks multipliers that only apply to certain abilities.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Flanking">Flanking</a>,
 * <a href="https://runescape.wiki/w/Corruption_Blast">Corruption Blast</a>,
 * <a href="https://runescape.wiki/w/Combust">Combust</a>,
 * <a href="https://runescape.wiki/w/Dragon_Breath">Dragon Breath</a>,
 * <a href="https://runescape.wiki/w/Kerapac%27s_wrist_wraps">Kerapac's wrist wraps</a>,
 * <a href="https://runescape.wiki/w/Roar_of_Awakening">Roar of Awakening</a>,
 * <a href="https://runescape.wiki/w/Punish">Punish</a> and
 * <a href="https://runescape.wiki/w/Greater_Flurry">Greater Flurry</a>.
 */
class AbilitySpecificModifierTests {

    /** Flanking adds 40% per rank against a target that isn't facing the player. */
    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {"IMPACT", "BINDINGSHOT", "BACKHAND", "SOULSTRIKE"})
    void flankingBoostsItsFourAbilities(AbilityId ability) {
        assertMultipliers(contextFor(ability), 1);

        CalculationContext rankOne = contextFor(ability);
        rankOne.getPerks().getPerk().put(Perks.FLANKING, 1);
        assertMultipliers(rankOne, 1.4);

        CalculationContext rankFour = contextFor(ability);
        rankFour.getPerks().getPerk().put(Perks.FLANKING, 4);
        assertMultipliers(rankFour, 2.6);
    }

    @Test
    void flankingNeedsATargetFacingAway() {
        CalculationContext context = contextFor(AbilityId.IMPACT);
        context.getPerks().getPerk().put(Perks.FLANKING, 4);
        context.setTargetFacingAway(false);

        assertMultipliers(context, 1);
    }

    /** Each hit loses 20% of the first hit's damage. */
    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {"CORRUPTIONBLAST", "CORRUPTIONSHOT"})
    void corruptionFadesWithEachHit(AbilityId ability) {
        assertMultipliers(contextFor(ability), 1, 0.8, 0.6, 0.4, 0.2);
    }

    /** Both weapons of the set are needed: Roar of Awakening and Ode to Deceit. */
    @Test
    void songOfDestructionBoostsMagicDamageOverTime() {
        assertMultipliers(withSongOfDestruction(contextFor(AbilityId.COMBUST)), tenHits(1.3));
        assertMultipliers(withSongOfDestruction(contextFor(AbilityId.CORRUPTIONBLAST)), 1.3, 1.04, 0.78, 0.52, 0.26);
        assertMultipliers(withSongOfDestruction(contextFor(AbilityId.DRAGONBREATH)), 1);

        CalculationContext mainhandOnly = contextFor(AbilityId.COMBUST);
        mainhandOnly.getEquipment().getMainhand().getEffect().add(Effect.SONGOFDESTRUCTION);
        assertMultipliers(mainhandOnly, tenHits(1));
    }

    @Test
    void conflagrateBoostsCombust() {
        assertMultipliers(withBuff(contextFor(AbilityId.COMBUST), BuffId.CONFLAGRATE), tenHits(1.4));
        assertMultipliers(withBuff(contextFor(AbilityId.DRAGONBREATH), BuffId.CONFLAGRATE), 1);
    }

    @Test
    void dragonBreathHitsCombustedTargetsHarder() {
        assertMultipliers(contextFor(AbilityId.DRAGONBREATH), 1);
        assertMultipliers(withBuff(contextFor(AbilityId.DRAGONBREATH), BuffId.COMBUSTED), 1.25);
    }

    /** 25%, or 40% when enhanced and with the Enchantment of flames, which the base state has. */
    @Test
    void wristWrapsBoostCombust() {
        assertMultipliers(withWristWraps(contextFor(AbilityId.COMBUST), false), tenHits(1.25));
        assertMultipliers(withWristWraps(contextFor(AbilityId.COMBUST), true), tenHits(1.4));
    }

    /** The wraps only boost Combust, so Dragon Breath just keeps its own 25% against a combusted target. */
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"DRAGONBREATH, 1.25", "IMPACT, 1"})
    void wristWrapsBoostNothingElse(AbilityId ability, double multiplier) {
        assertMultipliers(withWristWraps(contextFor(ability), true), multiplier);
    }

    /** The Combust page says its bonuses multiply together. */
    @Test
    void combustBonusesMultiply() {
        CalculationContext context = withWristWraps(withSongOfDestruction(contextFor(AbilityId.COMBUST)), true);

        assertMultipliers(withBuff(context, BuffId.CONFLAGRATE), tenHits(1.3 * 1.4 * 1.4));
    }

    /** A surge is its own cast, so it doesn't get multipliers that belong to the ability that set it off. */
    @Test
    void surgesDoNotGetTheirAbilitysMultipliers() {
        CalculationContext dragonBreath = withBuff(contextFor(AbilityId.DRAGONBREATH), BuffId.COMBUSTED);
        addSurge(dragonBreath);
        assertMultipliers(dragonBreath, 1.25, 1);

        CalculationContext impact = contextFor(AbilityId.IMPACT);
        impact.getPerks().getPerk().put(Perks.FLANKING, 4);
        addSurge(impact);
        assertMultipliers(impact, 2.6, 1);
    }

    @ParameterizedTest(name = "target at {0}% life: {1}")
    @CsvSource({"100, 1", "50, 1", "49, 2.5", "1, 2.5"})
    void punishHitsTargetsBelowHalfLifeHarder(int lifePercent, double multiplier) {
        assertMultipliers(atLife(contextFor(AbilityId.PUNISH), lifePercent), multiplier);
    }

    /** With Bloodlust, 1% more damage for each 1% of life the target is missing, up to 65%. */
    @ParameterizedTest(name = "{0}, target at {1}% life: {2}")
    @CsvSource({
            "GREATERFLURRY, 100, 1",
            "GREATERFLURRY, 60, 1.4",
            "GREATERFLURRY, 35, 1.65",
            "GREATERFLURRY, 10, 1.65",
            "FLURRY, 60, 1.4"
    })
    void bloodlustBoostsFlurryByMissingLife(AbilityId ability, int lifePercent, double multiplier) {
        CalculationContext context = atLife(withBuff(contextFor(ability), BuffId.BLOODLUST), lifePercent);
        for (double actual : multipliers(context)) assertEquals(multiplier, actual, 0.0002);

        for (double actual : multipliers(atLife(contextFor(ability), lifePercent))) assertEquals(1, actual, 0.0002);
    }

    private static CalculationContext contextFor(AbilityId ability) {
        CalculationContext context = BaseCombatState.baseState();
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        CombatStyles style = context.getAbility().getCombatStyle();
        context.getEquipment().getMainhand().setClazz(style);
        context.getEquipment().setCombatStyle(style);
        return context;
    }

    private static CalculationContext withBuff(CalculationContext context, BuffId buff) {
        context.getBuffs().getBuffSet().add(buff);
        return context;
    }

    private static CalculationContext withSongOfDestruction(CalculationContext context) {
        context.getEquipment().getMainhand().getEffect().add(Effect.SONGOFDESTRUCTION);
        context.getEquipment().getOffhand().getEffect().add(Effect.SONGOFDESTRUCTION);
        return context;
    }

    private static CalculationContext withWristWraps(CalculationContext context, boolean enhanced) {
        context.getEquipment().getGloves().getEffect().add(Effect.KERAPACSWRISTWRAPS);
        if (enhanced) context.getEquipment().getGloves().getEffect().add(Effect.ENHANCED);
        return withBuff(context, BuffId.COMBUSTED);
    }

    private static CalculationContext atLife(CalculationContext context, int percent) {
        context.getTarget().setCurrentHp(context.getTarget().getMaxHp() * percent / 100);
        return context;
    }

    private static void addSurge(CalculationContext context) {
        context.getAbility().getHits().add(new AbilityHitsContext(0.7, 0.9, false, AbilityTier.BASIC, 2, HitType.INSTABILITY, 0));
    }

    private static double[] tenHits(double multiplier) {
        double[] multipliers = new double[10];
        Arrays.fill(multipliers, multiplier);
        return multipliers;
    }

    private static void assertMultipliers(CalculationContext context, double... expected) {
        assertArrayEquals(expected, multipliers(context), 0.0002);
    }

    /** Gives every hit 10,000 damage and returns what the step multiplies it by. */
    private static double[] multipliers(CalculationContext context) {
        List<AbilityHitsContext> hits = context.getAbility().getHits();
        hits.forEach(hit -> hit.setCurrentMax(10_000));

        new AbilitySpecificModifier().apply(context);

        return hits.stream().mapToDouble(hit -> hit.getCurrentMax() / 10_000.0).toArray();
    }
}
