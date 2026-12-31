package com.rotdb.calculation.domain.modifiers.abilityDamage;

import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.calculation.domain.modifiers.Modifier;

import java.util.Iterator;

/**
 * Works out how many of Crystal Rain's arrows hit the target. The first always does. The other four land on different
 * random squares of the 5x5 area around the target's centre, so larger targets are hit by more of them.
 * <p>
 * Runs after the hit cap, because everything before it, such as Split Soul, needs the full damage of an arrow that lands.
 * An arrow that can miss then counts for nothing in the minimum, fully in the maximum, and for its chance in the average.
 * <p>
 * Source: <a href="https://runescape.wiki/w/Crystal_Rain">Crystal Rain</a> on the RuneScape Wiki.
 */
public class CrystalRainArrowsModifier implements Modifier {
    private static final int RANDOM_ARROWS = 4;
    /** The 5x5 area without the centre, which the first arrow takes. */
    private static final int RANDOM_SQUARES = 24;

    @Override
    public void apply(CalculationContext context) {
        if (context.getAbility().getId() != AbilityId.CRYSTALRAIN) return;

        int size = Math.clamp(context.getTarget().getSize(), 1, 5);
        int squaresOnTarget = size * size - 1;
        double expectedArrows = RANDOM_ARROWS * squaresOnTarget / (double) RANDOM_SQUARES;
        // Only one arrow lands on each square, so a 2x2 target has room for three of the four
        int mostArrows = Math.min(RANDOM_ARROWS, squaresOnTarget);

        int arrow = 0;
        Iterator<AbilityHitsContext> hits = context.getAbility().getHits().iterator();
        while (hits.hasNext()) {
            AbilityHitsContext hit = hits.next();
            // Extra hits, such as Split Soul, come right after their arrow and only happen if it lands
            if (hit.getType() == HitType.BASE) arrow++;
            // Dragonstone bolts seem to trigger on the first arrow only, see docs/KNOWN_UNKNOWNS.md
            boolean extraDragonfire = arrow > 1 && hit.getType() == HitType.DRAGONFIRE;

            if (arrow > 1 + mostArrows || extraDragonfire) {
                hits.remove();
            } else if (arrow > 1 && expectedArrows < mostArrows) {
                applyChanceToLand(hit, expectedArrows / mostArrows);
            }
        }
    }

    private static void applyChanceToLand(AbilityHitsContext hit, double chance) {
        hit.setMin(0);
        hit.setCurrentMin(0);
        hit.setCritMin(0);
        hit.setNonCritMin(0);

        hit.setCurrentDamage((int) Math.round(hit.getCurrentDamage() * chance));
        hit.setCritDamage((int) Math.round(hit.getCritDamage() * chance));
        hit.setNonCritDamage((int) Math.round(hit.getNonCritDamage() * chance));
    }
}
