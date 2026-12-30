package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.NpcModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks boosts that depend on the target. Only the gloves of passage are covered so far.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Enchantment_of_agony">Enchantment of agony</a> and
 * <a href="https://runescape.wiki/w/Rend">Rend</a>.
 */
class NpcModifierTests {

    /** After Rend, the target takes more damage from bleeds. The Enchantment of agony only improves the enhanced gloves. */
    @ParameterizedTest(name = "enhanced: {0}, agony: {1}: {2}")
    @CsvSource({"false, false, 1200", "true, false, 1200", "true, true, 1250", "false, true, 1200"})
    void glovesOfPassageBoostBleeds(boolean enhanced, boolean agony, int expected) {
        CalculationContext context = BaseCombatState.baseState();
        context.getEquipment().setCombatStyle(CombatStyles.MELEE);
        context.getBuffs().getBuffSet().add(BuffId.SMASH);
        context.getEquipment().getGloves().getEffect().add(Effect.GLOVESOFPASSAGE);
        if (enhanced) context.getEquipment().getGloves().getEffect().add(Effect.ENHANCED);
        if (!agony) context.getBuffs().getBuffSet().remove(BuffId.ENCHANTMENTOFAGONY);
        context.setAbility(AbilityProvider.get(AbilityId.DISMEMBER, context.getEquipment(), context.getBuffs()));
        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            hit.setNonCritMin(1_000);
            hit.setNonCritMax(1_000);
        }

        new NpcModifier().apply(context);

        for (AbilityHitsContext hit : context.getAbility().getHits()) assertEquals(expected, hit.getNonCritMin());
    }
}
