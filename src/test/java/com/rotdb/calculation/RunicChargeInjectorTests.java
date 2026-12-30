package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.injectors.RunicChargeInjector;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.rotdb.calculation.HitAssertions.assertPercent;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks how Runic Charge strengthens Dragon Breath.
 * <p>
 * Expected values come from the RuneScape Wiki, not from in-game readings:
 * <a href="https://runescape.wiki/w/Runic_Charge">Runic Charge</a> (as of 2026-11-17) and
 * <a href="https://runescape.wiki/w/Dragon_Breath">Dragon Breath</a> (as of 2026-11-01). Its critical strike bonus for
 * Concentrated Blast isn't part of this step.
 */
class RunicChargeInjectorTests {

    @Test
    void dragonBreathWithoutRunicCharge() {
        List<AbilityHitsContext> hits = hitsAfterInjector(AbilityId.DRAGONBREATH, false);

        assertEquals(1, hits.size());
        assertPercent(110, 130, hits.getFirst());
    }

    @Test
    void dragonBreathWithRunicCharge() {
        List<AbilityHitsContext> hits = hitsAfterInjector(AbilityId.DRAGONBREATH, true);

        assertEquals(1, hits.size());
        assertPercent(260, 310, hits.getFirst());
    }

    /** Runic Charge only affects Sonic Wave's adrenaline saving. */
    @Test
    void sonicWaveDamageDoesNotChange() {
        List<AbilityHitsContext> without = hitsAfterInjector(AbilityId.SONICWAVE, false);
        List<AbilityHitsContext> with = hitsAfterInjector(AbilityId.SONICWAVE, true);

        assertEquals(without.size(), with.size());
        assertEquals(without.getFirst().getMin(), with.getFirst().getMin());
        assertEquals(without.getFirst().getMax(), with.getFirst().getMax());
    }

    private static List<AbilityHitsContext> hitsAfterInjector(AbilityId ability, boolean runicCharge) {
        CalculationContext context = BaseCombatState.baseState();
        if (runicCharge) context.getBuffs().getBuffSet().add(BuffId.RUNICCHARGE);
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));

        new RunicChargeInjector().apply(context);

        return context.getAbility().getHits();
    }
}
