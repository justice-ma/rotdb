package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.injectors.NecrosisInjector;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static com.rotdb.calculation.HitAssertions.assertPercent;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks how Necrosis stacks strengthen the Death Grasp special attack.
 * <p>
 * Expected values come from the damage table on the RuneScape Wiki's
 * <a href="https://runescape.wiki/w/Death_Grasp">Death Grasp</a> page (as of 2026-06-21), not from in-game readings.
 */
class NecrosisInjectorTests {

    @ParameterizedTest(name = "{0} stacks: {1}%-{2}%")
    @CsvSource({
            "0, 405, 495",
            "1, 445, 535",
            "2, 485, 575",
            "3, 525, 615",
            "4, 565, 655",
            "5, 605, 695",
            "6, 645, 735",
            "7, 685, 775",
            "8, 725, 815",
            "9, 765, 855",
            "10, 805, 895",
            "11, 845, 935",
            "12, 885, 975"
    })
    void eachStackAddsFortyPercentToDeathGrasp(int stacks, int minPercent, int maxPercent) {
        List<AbilityHitsContext> hits = hitsAfterInjector(AbilityId.DEATHGRASP, stacks);

        assertEquals(1, hits.size());
        assertPercent(minPercent, maxPercent, hits.getFirst());
    }

    /** Necrosis makes Finger of Death cheaper, but doesn't change its damage. */
    @Test
    void stacksDoNotChangeFingerOfDeath() {
        List<AbilityHitsContext> withoutStacks = hitsAfterInjector(AbilityId.FINGEROFDEATH, 0);
        List<AbilityHitsContext> withStacks = hitsAfterInjector(AbilityId.FINGEROFDEATH, 6);

        assertEquals(withoutStacks.size(), withStacks.size());
        assertEquals(withoutStacks.getFirst().getMin(), withStacks.getFirst().getMin());
        assertEquals(withoutStacks.getFirst().getMax(), withStacks.getFirst().getMax());
    }

    private static List<AbilityHitsContext> hitsAfterInjector(AbilityId ability, int stacks) {
        CalculationContext context = BaseCombatState.baseState();
        if (stacks > 0) context.getBuffs().getBuffStacks().put(BuffId.NECROSIS, stacks);
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));

        new NecrosisInjector().apply(context);

        return context.getAbility().getHits();
    }
}
