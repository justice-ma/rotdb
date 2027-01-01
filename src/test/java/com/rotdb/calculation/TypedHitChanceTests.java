package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.hitChance.HitChanceModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that a typed hit chance replaces the calculated one. Each test hits for 1,000 a target that is hard to hit.
 * <p>
 * Expected values come from the RuneScape Wiki's <a href="https://runescape.wiki/w/Hit_chance">Hit chance</a> page
 * (read on 2027-01-01), not from in-game readings.
 */
class TypedHitChanceTests {
    /** 50% is the page's own example, 64% comes from its Sunspear example, and under 1% every hit misses. */
    @ParameterizedTest(name = "{0} of full damage: {1}")
    @CsvSource({"1, 1000", "0.64, 640", "0.5, 500", "0, 0"})
    void aTypedHitChanceScalesDamage(double typed, int expected) {
        CalculationContext context = hitFor1000();
        context.getTarget().setTypedHitChance(typed);

        assertEquals(expected, damage(context));
    }

    @Test
    void withoutOneTheTargetStillCounts() {
        int damage = damage(hitFor1000());

        assertTrue(damage > 0 && damage < 1000, "was " + damage);
    }

    /** Our own choice: a typed chance is used as it is, also for Snipe with nightmare gauntlets. */
    @Test
    void accuracyBonusesAreNotAddedToIt() {
        assertTrue(damage(withGauntlets()) > damage(hitFor1000()), "the gauntlets should raise the calculated chance");

        CalculationContext context = withGauntlets();
        context.getTarget().setTypedHitChance(0.5);

        assertEquals(500, damage(context));
    }

    /** Diamond bolts are certain to hit when they trigger. */
    @Test
    void diamondBoltsStillAlwaysHit() {
        CalculationContext context = hitFor1000();
        context.setBoltProcs(Map.of(Effect.DIAMONDE, 1.0));
        context.getTarget().setTypedHitChance(0.5);

        assertEquals(1000, damage(context));
    }

    private static int damage(CalculationContext context) {
        new HitChanceModifier().apply(context);
        return context.getAbility().getHits().getFirst().getCurrentDamage();
    }

    private static CalculationContext withGauntlets() {
        CalculationContext context = hitFor1000();
        context.getEquipment().getGloves().getEffect().add(Effect.NIGHTMAREGAUNTLETS);
        return context;
    }

    private static CalculationContext hitFor1000() {
        CalculationContext context = BaseCombatState.baseState();
        context.getEquipment().getMainhand().setClazz(CombatStyles.RANGED);
        context.getEquipment().getMainhand().setTier(92);
        context.getEquipment().setCombatStyle(CombatStyles.RANGED);
        context.getSkills().setBoostedRanged(120);
        context.getTarget().setArmour(10000);
        context.setAbility(AbilityProvider.get(AbilityId.SNIPE, context.getEquipment(), context.getBuffs()));
        context.getAbility().getHits().getFirst().setCurrentDamage(1000);
        return context;
    }
}
