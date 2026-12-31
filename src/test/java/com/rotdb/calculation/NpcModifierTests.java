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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Checks boosts that depend on the target. Only the gloves of passage are covered so far.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Enchantment_of_agony">Enchantment of agony</a> and
 * <a href="https://runescape.wiki/w/Rend">Rend</a>. Which abilities are bleeds comes from its list of
 * <a href="https://runescape.wiki/w/Template:Bleed_abilities">bleed abilities</a>.
 */
class NpcModifierTests {

    /** After Rend, the target takes more damage from bleeds. The Enchantment of agony only improves the enhanced gloves. */
    @ParameterizedTest(name = "enhanced: {0}, agony: {1}: {2}")
    @CsvSource({"false, false, 1200", "true, false, 1200", "true, true, 1250", "false, true, 1200"})
    void glovesOfPassageBoostBleeds(boolean enhanced, boolean agony, int expected) {
        CalculationContext context = afterRend(CombatStyles.MELEE);
        if (enhanced) context.getEquipment().getGloves().getEffect().add(Effect.ENHANCED);
        if (!agony) context.getBuffs().getBuffSet().remove(BuffId.ENCHANTMENTOFAGONY);

        for (AbilityHitsContext hit : damageOverTime(context, AbilityId.DISMEMBER)) assertEquals(expected, hit.getNonCritMin());
    }

    /** Other damage over time isn't a bleed. BloatInjectorTests checks Bloat. */
    @ParameterizedTest(name = "{1}: {2}")
    @CsvSource({
            "MELEE, DISMEMBER, 1200", "MELEE, SLAUGHTER, 1200", "MELEE, MASSACRE, 1200", "RANGED, PHANTOMSTRIKE, 1200",
            "MAGIC, COMBUST, 1000", "MAGIC, CORRUPTIONBLAST, 1000", "RANGED, CORRUPTIONSHOT, 1000"
    })
    void glovesOfPassageOnlyBoostBleeds(CombatStyles style, AbilityId ability, int expected) {
        CalculationContext context = afterRend(style);
        context.getBuffs().getBuffSet().remove(BuffId.ENCHANTMENTOFAGONY);

        List<AbilityHitsContext> hits = damageOverTime(context, ability);

        assertFalse(hits.isEmpty());
        for (AbilityHitsContext hit : hits) assertEquals(expected, hit.getNonCritMin());
    }

    private static CalculationContext afterRend(CombatStyles style) {
        CalculationContext context = BaseCombatState.baseState();
        context.getEquipment().setCombatStyle(style);
        context.getEquipment().getMainhand().setClazz(style);
        context.getSkills().setBoostedMagic(120);
        context.getBuffs().getBuffSet().add(BuffId.SMASH);
        context.getEquipment().getGloves().getEffect().add(Effect.GLOVESOFPASSAGE);
        return context;
    }

    /** Gives every hit 1,000 damage before the step runs. */
    private static List<AbilityHitsContext> damageOverTime(CalculationContext context, AbilityId ability) {
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            hit.setNonCritMin(1_000);
            hit.setNonCritMax(1_000);
        }

        new NpcModifier().apply(context);

        return context.getAbility().getHits().stream().filter(AbilityHitsContext::isDot).toList();
    }
}
