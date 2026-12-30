package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.injectors.MeleeBleedsInjector;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static com.rotdb.calculation.HitAssertions.assertPercent;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the extra bleed hits from the Masterwork Spear of Annihilation and the Strength cape.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Masterwork_Spear_of_Annihilation">Masterwork Spear of Annihilation</a>,
 * <a href="https://runescape.wiki/w/Dismember">Dismember</a>,
 * <a href="https://runescape.wiki/w/Slaughter">Slaughter</a> and
 * <a href="https://runescape.wiki/w/Massacre">Massacre</a>.
 */
class MeleeBleedsInjectorTests {

    @ParameterizedTest(name = "{0}, spear {1}, Strength cape {2}: {3} hits, {4} ticks apart")
    @CsvSource({
            "DISMEMBER, false, false, 8, 2",
            "DISMEMBER, true, false, 12, 2",
            "DISMEMBER, false, true, 11, 2",
            "DISMEMBER, true, true, 15, 2",
            "SLAUGHTER, false, false, 6, 3",
            "SLAUGHTER, true, false, 9, 3",
            "SLAUGHTER, false, true, 6, 3",
            "SLAUGHTER, true, true, 9, 3",
            "MASSACRE, false, false, 7, 4",
            "MASSACRE, true, false, 10, 4",
            "MASSACRE, false, true, 7, 4",
            "MASSACRE, true, true, 10, 4"
    })
    void bleedHitsAndTiming(AbilityId ability, boolean spear, boolean strengthCape, int hitCount, int ticksApart) {
        List<AbilityHitsContext> hits = hitsAfterInjector(ability, spear, strengthCape);

        assertEquals(hitCount, hits.size());
        for (int i = 1; i < hits.size(); i++) {
            assertEquals(ticksApart, hits.get(i).getHitTiming() - hits.get(i - 1).getHitTiming(), "before hit " + (i + 1));
        }
    }

    @Test
    void extraHitsAreBleedsThatDealTheSameDamageAsTheOthers() {
        for (AbilityHitsContext hit : hitsAfterInjector(AbilityId.DISMEMBER, true, true)) assertBleed(25, 35, hit);
        for (AbilityHitsContext hit : hitsAfterInjector(AbilityId.SLAUGHTER, true, true)) assertBleed(80, 100, hit);

        List<AbilityHitsContext> massacre = hitsAfterInjector(AbilityId.MASSACRE, true, true);
        assertPercent(110, 130, massacre.getFirst());
        for (AbilityHitsContext hit : massacre.subList(1, massacre.size())) assertBleed(100, 100, hit);
    }

    /** The perk can also be switched on as a buff, without wearing the cape. */
    @Test
    void strengthCapeBuffWorksLikeTheCape() {
        CalculationContext context = contextFor(AbilityId.DISMEMBER);
        context.getBuffs().getBuffSet().add(BuffId.STRENGTHCAPE);

        new MeleeBleedsInjector().apply(context);

        assertEquals(11, context.getAbility().getHits().size());
    }

    private static void assertBleed(int minPercent, int maxPercent, AbilityHitsContext hit) {
        assertTrue(hit.isDot());
        assertPercent(minPercent, maxPercent, hit);
    }

    private static List<AbilityHitsContext> hitsAfterInjector(AbilityId ability, boolean spear, boolean strengthCape) {
        CalculationContext context = contextFor(ability);
        if (spear) context.getEquipment().getMainhand().getEffect().add(Effect.MASTERWORKSPEAROFANNIHILATION);
        if (strengthCape) context.getEquipment().getCape().getEffect().add(Effect.STRENGTHCAPE);

        new MeleeBleedsInjector().apply(context);

        return context.getAbility().getHits();
    }

    private static CalculationContext contextFor(AbilityId ability) {
        CalculationContext context = BaseCombatState.baseState();
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        return context;
    }
}
