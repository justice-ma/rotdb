package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.injectors.SoulInjector;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks the hits of the two abilities that spend every Residual Soul at once.
 * <p>
 * Expected values come from the RuneScape Wiki (pages as of 2026-06-21), not from in-game readings:
 * <a href="https://runescape.wiki/w/Volley_of_Souls">Volley of Souls</a>,
 * <a href="https://runescape.wiki/w/Soul_Crush">Soul Crush</a> and, for the cap of 3 souls or 5 with a Soulbound
 * lantern, <a href="https://runescape.wiki/w/Residual_Soul">Residual Soul</a> (as of 2026-12-01).
 */
class SoulInjectorTests {
    private static final Set<Effect> SOULBOUND_LANTERN = Set.of(Effect.NECROMANCY_CONDUIT, Effect.SOULBOUNDLANTERN);
    /** Any other necromancy off-hand, such as a Skull lantern. */
    private static final Set<Effect> OTHER_CONDUIT = Set.of(Effect.NECROMANCY_CONDUIT);

    /** The game needs at least 2 souls to cast it. */
    @ParameterizedTest(name = "{0} souls")
    @ValueSource(ints = {2, 3, 4, 5})
    void volleyOfSoulsHitsOncePerSoul(int souls) {
        List<AbilityHitsContext> hits = hitsAfterInjector(AbilityId.VOLLEYOFSOULS, souls, SOULBOUND_LANTERN);

        assertEquals(souls, hits.size());
        for (AbilityHitsContext hit : hits) assertPercent(135, 165, hit);
    }

    @ParameterizedTest(name = "{0} souls: {1}%-{2}%")
    @CsvSource({
            "0, 135, 165",
            "1, 270, 330",
            "2, 405, 495",
            "3, 540, 660",
            "4, 675, 825",
            "5, 810, 990"
    })
    void soulCrushIsOneHitThatGrowsWithEachSoul(int souls, int minPercent, int maxPercent) {
        List<AbilityHitsContext> hits = hitsAfterInjector(AbilityId.SOULCRUSH, souls, SOULBOUND_LANTERN);

        assertEquals(1, hits.size());
        assertPercent(minPercent, maxPercent, hits.getFirst());
    }

    @ParameterizedTest(name = "{0} souls count as {1}")
    @CsvSource({"2, 2", "3, 3", "4, 3", "5, 3"})
    void withoutASoulboundLanternAtMostThreeSoulsCount(int souls, int counted) {
        List<AbilityHitsContext> volley = hitsAfterInjector(AbilityId.VOLLEYOFSOULS, souls, OTHER_CONDUIT);
        List<AbilityHitsContext> soulCrush = hitsAfterInjector(AbilityId.SOULCRUSH, souls, OTHER_CONDUIT);

        assertEquals(counted, volley.size());
        assertPercent(135 * (counted + 1), 165 * (counted + 1), soulCrush.getFirst());
    }

    @Test
    void withASoulboundLanternAtMostFiveSoulsCount() {
        List<AbilityHitsContext> volley = hitsAfterInjector(AbilityId.VOLLEYOFSOULS, 6, SOULBOUND_LANTERN);
        List<AbilityHitsContext> soulCrush = hitsAfterInjector(AbilityId.SOULCRUSH, 6, SOULBOUND_LANTERN);

        assertEquals(5, volley.size());
        assertPercent(810, 990, soulCrush.getFirst());
    }

    /** <a href="https://runescape.wiki/w/Soul_Sap">Soul Sap</a> generates souls but doesn't spend them. */
    @Test
    void soulsDoNotChangeAnAbilityThatDoesNotSpendThem() {
        List<AbilityHitsContext> hits = hitsAfterInjector(AbilityId.SOULSAP, 5, SOULBOUND_LANTERN);

        assertEquals(1, hits.size());
        assertPercent(90, 110, hits.getFirst());
    }

    private static List<AbilityHitsContext> hitsAfterInjector(AbilityId ability, int souls, Set<Effect> offHandEffects) {
        CalculationContext context = BaseCombatState.baseState();
        context.getEquipment().getOffhand().getEffect().addAll(offHandEffects);
        if (souls > 0) context.getBuffs().getBuffStacks().put(BuffId.SOULSTACKS, souls);
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));

        new SoulInjector().apply(context);

        return context.getAbility().getHits();
    }

    private static void assertPercent(int minPercent, int maxPercent, AbilityHitsContext hit) {
        assertEquals(minPercent, hit.getMin() * 100, 1e-9);
        assertEquals(maxPercent, hit.getMax() * 100, 1e-9);
    }
}
