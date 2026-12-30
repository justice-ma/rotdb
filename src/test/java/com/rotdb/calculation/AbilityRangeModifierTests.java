package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.AbilityRangeModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.Perks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static com.rotdb.calculation.HitAssertions.assertPercent;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks bonuses that change an ability's damage range, such as Valour stacks for Command Phantom Guardian.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Greater_Barge">Greater Barge</a>,
 * <a href="https://runescape.wiki/w/Icy_Tempest">Icy Tempest</a>,
 * <a href="https://runescape.wiki/w/Command_Phantom_Guardian">Command Phantom Guardian</a>,
 * <a href="https://runescape.wiki/w/Conjure_Skeleton_Warrior">Conjure Skeleton Warrior</a>,
 * <a href="https://runescape.wiki/w/Spectral_Scythe">Spectral Scythe</a> and
 * <a href="https://runescape.wiki/w/Lunging">Lunging</a>.
 */
class AbilityRangeModifierTests {

    @ParameterizedTest(name = "{0} with {2} {1}: {3}%-{4}%")
    @CsvSource({
            "GREATERBARGE, TIMESINCELASTATTACK, 0, 75, 95",
            "GREATERBARGE, TIMESINCELASTATTACK, 10, 125, 165",
            "COMMANDPHANTOMGUARDIAN, VALOUR, 0, 45, 55",
            "COMMANDPHANTOMGUARDIAN, VALOUR, 1, 54, 66",
            "COMMANDPHANTOMGUARDIAN, VALOUR, 25, 270, 330",
            "CONJURESKELETONWARRIOR, RAGE, 0, 22, 28",
            "CONJURESKELETONWARRIOR, RAGE, 25, 38.5, 49"
    })
    void stacksRaiseTheRange(AbilityId ability, BuffId buff, int stacks, double minPercent, double maxPercent) {
        CalculationContext context = contextFor(ability);
        if (stacks > 0) context.getBuffs().getBuffStacks().put(buff, stacks);

        AbilityHitsContext hit = hitsAfterModifier(context).getFirst();

        assertEquals(minPercent, hit.getMin() * 100, 1e-9);
        assertEquals(maxPercent, hit.getMax() * 100, 1e-9);
    }

    /**
     * The game splits damage into a fixed and a variable part, as on
     * <a href="https://runescape.wiki/w/Ability_damage">Ability damage</a>, and rounds each down. Rapid Fire is 75%
     * fixed plus 10% variable. The first row was read in game, see {@link TrainingDummyReadingTests}.
     */
    @ParameterizedTest(name = "{0} ability damage: {1}-{2}")
    @CsvSource({"1266, 949, 1075", "1270, 952, 1079"})
    void theFixedAndVariablePartsAreRoundedSeparately(int abilityDamage, int min, int max) {
        CalculationContext context = contextFor(AbilityId.RAPIDFIRE);
        context.getDamage().setBaseDamage(abilityDamage);

        AbilityHitsContext hit = hitsAfterModifier(context).getFirst();

        assertEquals(min, hit.getCurrentMin());
        assertEquals(max, hit.getCurrentMax());
    }

    /** Each stack adds 18%-22% to each hit. {@link TrainingDummyReadingTests} checks the minimum against the game. */
    @Test
    void primordialIceRaisesBothIcyTempestHits() {
        CalculationContext context = contextFor(AbilityId.ICYTEMPEST);
        context.getBuffs().getBuffStacks().put(BuffId.PRIMORDIALICESTACKS, 10);

        List<AbilityHitsContext> hits = hitsAfterModifier(context);

        assertPercent(295, 355, hits.get(0));
        assertPercent(355, 425, hits.get(1));
    }

    /** The third Spectral Scythe cast deals up to twice as much, depending on the target's missing life points. */
    @ParameterizedTest(name = "target at {0}% life: {1}%-{2}%")
    @CsvSource({"100, 225, 275", "50, 337.5, 412.5", "0, 450, 550"})
    void spectralScytheGrowsWithMissingLife(int lifePercent, double minPercent, double maxPercent) {
        CalculationContext context = contextFor(AbilityId.SPECTRALMETEORSTRIKE);
        context.getTarget().setCurrentHp(context.getTarget().getMaxHp() * lifePercent / 100);

        AbilityHitsContext hit = hitsAfterModifier(context).getFirst();

        assertEquals(minPercent, hit.getMin() * 100, 1e-9);
        assertEquals(maxPercent, hit.getMax() * 100, 1e-9);
    }

    /** Lunging adds 10% plus 3% per rank, so 22% at rank 4. */
    @Test
    void lungingRaisesCombustAndDismember() {
        for (AbilityId ability : List.of(AbilityId.COMBUST, AbilityId.DISMEMBER)) {
            double base = contextFor(ability).getAbility().getHits().getFirst().getMin();
            CalculationContext context = contextFor(ability);
            context.getPerks().getPerk().put(Perks.LUNGING, 4);

            for (AbilityHitsContext hit : hitsAfterModifier(context)) assertEquals(base * 1.22, hit.getMin(), 1e-9);
        }
    }

    @Test
    void rangeBecomesDamage() {
        AbilityHitsContext hit = hitsAfterModifier(contextFor(AbilityId.GREATERBARGE)).getFirst();

        assertEquals(1500, hit.getCurrentMin());
        assertEquals(1900, hit.getCurrentMax());
    }

    private static CalculationContext contextFor(AbilityId ability) {
        CalculationContext context = BaseCombatState.baseState();
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        context.getDamage().setBaseDamage(2000);
        return context;
    }

    private static List<AbilityHitsContext> hitsAfterModifier(CalculationContext context) {
        new AbilityRangeModifier().apply(context);
        return context.getAbility().getHits();
    }
}
