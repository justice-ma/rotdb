package com.rotdb.calculation;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class HitAssertions {
    private HitAssertions() {}

    /** Compares a hit's damage range with percentages as the game and the RuneScape Wiki write them, such as 135-165. */
    static void assertPercent(int minPercent, int maxPercent, AbilityHitsContext hit) {
        assertEquals(minPercent, hit.getMin() * 100, 1e-9);
        assertEquals(maxPercent, hit.getMax() * 100, 1e-9);
    }
}
