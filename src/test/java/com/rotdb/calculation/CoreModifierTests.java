package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.CoreModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.Perks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks the flat bonus damage that each hit gets, and Berserker's Fury, which boosts the hit after it.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Ability_damage">Ability damage</a> for the order,
 * <a href="https://runescape.wiki/w/Conjuration">Conjuration</a>, and the page of each bonus.
 */
class CoreModifierTests {
    private static final int ABILITY_DAMAGE = 1_000;
    private static final int HIT_MIN = 132_000;
    private static final int HIT_MAX = 264_000;

    /** Steps from the wiki's Berserker's Fury calculator. Each one includes its lower bound. */
    @ParameterizedTest(name = "{0}% life: x{1}")
    @CsvSource({
            "110, 1", "100, 1", "99.99, 1.005", "91, 1.005", "90.99, 1.01", "81, 1.01", "80.99, 1.015", "71, 1.015",
            "70.99, 1.02", "61, 1.02", "60.99, 1.025", "51, 1.025", "50.99, 1.03", "41, 1.03", "40.99, 1.035", "31, 1.035",
            "30.99, 1.04", "21, 1.04", "20.99, 1.045", "11, 1.045", "10.99, 1.05", "1, 1.05", "0.99, 1.055"
    })
    void berserkersFuryGrowsAsLifeDrops(double life, double multiplier) {
        assertEveryHit(withBerserkersFury(contextFor(AbilityId.SNIPE), life), 0, multiplier);
    }

    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {"BACKHAND", "SNIPE", "IMPACT", "TOUCHOFDEATH"})
    void berserkersFuryWorksWithEveryStyle(AbilityId ability) {
        assertEveryHit(withBerserkersFury(contextFor(ability), 50), 0, 1.03);
        assertEveryHit(contextFor(ability), 0, 1);
    }

    /** 1.5% of 200 is exactly 3, so nothing is rounded away. */
    @Test
    void berserkersFuryKeepsWholeNumbers() {
        CalculationContext context = withBerserkersFury(contextFor(AbilityId.SNIPE), 75);
        AbilityHitsContext hit = context.getAbility().getHits().getFirst();
        hit.setCurrentMin(200);
        hit.setCurrentMax(400);

        new CoreModifier().apply(context);

        assertEquals(203, hit.getCurrentMin());
        assertEquals(406, hit.getCurrentMax());
    }

    /** 135% of the Attack level, potions included, rounded down. The wiki gives 162 at level 120 and 195 at 145. */
    @ParameterizedTest(name = "Attack {0}: +{1}")
    @CsvSource({"120, 162", "145, 195", "99, 133"})
    void amZiAddsDamageFromTheAttackLevel(int attack, int bonus) {
        assertEveryHit(withAmZi(contextFor(AbilityId.BACKHAND), attack), bonus, 1);
        assertEveryHit(withAmZi(contextFor(AbilityId.SNIPE), attack), 0, 1);
    }

    @Test
    void frostbladesNeedTheOffHandThatGivesThem() {
        assertEveryHit(withFrostblades(contextFor(AbilityId.HURRICANE)), 240, 1);
        assertEveryHit(withBuff(contextFor(AbilityId.HURRICANE), BuffId.FROSTBLADES), 0, 1);
    }

    @Test
    void searingWindsBoostEveryRangedHit() {
        assertEveryHit(withBuff(contextFor(AbilityId.GREATERRICOCHET), BuffId.GALES), 200, 1);
        assertEveryHit(withBuff(contextFor(AbilityId.BACKHAND), BuffId.GALES), 0, 1);
    }

    @Test
    void crimsonSalvoNeedsBothMalachiCrossbows() {
        assertEveryHit(withCrimsonSalvo(contextFor(AbilityId.GREATERRICOCHET)), 200, 1);

        CalculationContext mainhandOnly = withCrimsonSalvo(contextFor(AbilityId.GREATERRICOCHET));
        mainhandOnly.getEquipment().getOffhand().getEffect().clear();
        assertEveryHit(mainhandOnly, 0, 1);
    }

    @ParameterizedTest(name = "{0} with Caroming {1}: +{2}")
    @CsvSource({"RICOCHET, 1, 40", "RICOCHET, 4, 160", "GREATERRICOCHET, 4, 160", "SNIPE, 4, 0"})
    void caromingBoostsEveryHitOfRicochet(AbilityId ability, int rank, int bonus) {
        assertEveryHit(withPerk(contextFor(ability), Perks.CAROMING, rank), bonus, 1);
    }

    /** The wiki's Greater Ricochet page: 16% Caroming, 20% Searing Winds and 20% Crimson Salvo add up. */
    @Test
    void rangedBonusesAddUp() {
        CalculationContext context = withPerk(contextFor(AbilityId.GREATERRICOCHET), Perks.CAROMING, 4);

        assertEveryHit(withCrimsonSalvo(withBuff(context, BuffId.GALES)), 560, 1);
    }

    /** The bonus is added first, so Berserker's Fury boosts it too. */
    @Test
    void berserkersFuryBoostsTheBonusDamage() {
        CalculationContext context = withAmZi(contextFor(AbilityId.BACKHAND), 120);
        AbilityHitsContext hit = context.getAbility().getHits().getFirst();
        hit.setCurrentMin(838);
        hit.setCurrentMax(1_838);

        new CoreModifier().apply(withBerserkersFury(context, 5));

        assertEquals(1_050, hit.getCurrentMin());
        assertEquals(2_100, hit.getCurrentMax());
    }

    /** The Bow of the Last Guardian uses the damage from after Berserker's Fury and before critical strikes. */
    @Test
    void storesDamageForTheLastGuardian() {
        CalculationContext context = withBerserkersFury(contextFor(AbilityId.SNIPE), 50);

        new CoreModifier().apply(context);

        AbilityHitsContext hit = context.getAbility().getHits().getFirst();
        assertEquals(135_960, hit.getPreBolgMin());
        assertEquals(271_920, hit.getPreBolgMax());
    }

    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {"DISMEMBER", "COMBUST", "CORRUPTIONSHOT", "CORRUPTIONBLAST"})
    void damageOverTimeGetsNothing(AbilityId ability) {
        assertEveryHit(withEverything(contextFor(ability)), 0, 1);
    }

    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {
            "CONJURESKELETONWARRIOR", "COMMANDSKELETONWARRIOR", "CONJUREPUTRIDZOMBIE", "COMMANDPUTRIDZOMBIE",
            "CONJUREVENGEFULGHOST", "COMMANDPHANTOMGUARDIAN"
    })
    void conjuredSpiritsGetNothing(AbilityId ability) {
        assertEveryHit(withEverything(contextFor(ability)), 0, 1);
    }

    private static CalculationContext withEverything(CalculationContext context) {
        withBerserkersFury(withAmZi(context, 120), 50);
        if (context.getAbility().getCombatStyle() == CombatStyles.MELEE) withFrostblades(context);
        return withBuff(context, BuffId.GALES);
    }

    private static void assertEveryHit(CalculationContext context, int bonus, double multiplier) {
        new CoreModifier().apply(context);

        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            assertEquals(Math.round((HIT_MIN + bonus) * multiplier), hit.getCurrentMin(), "minimum");
            assertEquals(Math.round((HIT_MAX + bonus) * multiplier), hit.getCurrentMax(), "maximum");
        }
    }

    private static CalculationContext withBerserkersFury(CalculationContext context, double lifePercent) {
        context.getSkills().setMaxHp(10_000);
        context.getSkills().setCurrentHp((int) Math.round(lifePercent * 100));
        return withBuff(context, BuffId.BERSERKERSFURY);
    }

    private static CalculationContext withAmZi(CalculationContext context, int attack) {
        context.getSkills().setBoostedAttack(attack);
        context.getEquipment().getNeck().getEffect().add(Effect.AMZI);
        return context;
    }

    private static CalculationContext withFrostblades(CalculationContext context) {
        context.getEquipment().getOffhand().getEffect().add(Effect.OFFHANDLENG);
        return withBuff(context, BuffId.FROSTBLADES);
    }

    private static CalculationContext withCrimsonSalvo(CalculationContext context) {
        context.getEquipment().getMainhand().getEffect().add(Effect.MALACHI);
        context.getEquipment().getOffhand().getEffect().add(Effect.MALACHI);
        return withBuff(context, BuffId.CRIMSON_SALVO);
    }

    private static CalculationContext withPerk(CalculationContext context, Perks perk, int rank) {
        context.getPerks().getPerk().put(perk, rank);
        return context;
    }

    private static CalculationContext withBuff(CalculationContext context, BuffId buff) {
        context.getBuffs().getBuffSet().add(buff);
        return context;
    }

    private static CalculationContext contextFor(AbilityId ability) {
        CalculationContext context = BaseCombatState.baseState();
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        CombatStyles style = context.getAbility().getCombatStyle();
        context.getEquipment().getMainhand().setClazz(style);
        context.getEquipment().setCombatStyle(style);
        context.getDamage().setBaseDamage(ABILITY_DAMAGE);
        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            hit.setCurrentMin(HIT_MIN);
            hit.setCurrentMax(HIT_MAX);
        }
        return context;
    }
}
