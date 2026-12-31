package com.rotdb.calculation.domain.engine;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.HitType;

import java.util.Iterator;
import java.util.List;

/** Mixes the hits of an ability with and without an enchanted bolt's proc into their average. */
final class BoltProcMixer {
    private static final AbilityHitsContext NO_HIT = new AbilityHitsContext();

    private BoltProcMixer() {}

    /** Puts the result in {@code withProc}. Both lists have the same hits, apart from dragonfire, which needs a proc. */
    static void mix(List<AbilityHitsContext> withProc, List<AbilityHitsContext> withoutProc, double chance) {
        Iterator<AbilityHitsContext> others = withoutProc.iterator();
        for (AbilityHitsContext hit : withProc) {
            mix(hit, hit.getType() == HitType.DRAGONFIRE ? NO_HIT : others.next(), chance);
        }
    }

    private static void mix(AbilityHitsContext hit, AbilityHitsContext other, double chance) {
        hit.setCurrentMin(mix(hit.getCurrentMin(), other.getCurrentMin(), chance));
        hit.setCurrentMax(mix(hit.getCurrentMax(), other.getCurrentMax(), chance));
        hit.setCurrentDamage(mix(hit.getCurrentDamage(), other.getCurrentDamage(), chance));
        hit.setCritMin(mix(hit.getCritMin(), other.getCritMin(), chance));
        hit.setCritMax(mix(hit.getCritMax(), other.getCritMax(), chance));
        hit.setCritDamage(mix(hit.getCritDamage(), other.getCritDamage(), chance));
        hit.setNonCritMin(mix(hit.getNonCritMin(), other.getNonCritMin(), chance));
        hit.setNonCritMax(mix(hit.getNonCritMax(), other.getNonCritMax(), chance));
        hit.setNonCritDamage(mix(hit.getNonCritDamage(), other.getNonCritDamage(), chance));
    }

    private static int mix(int withProc, int withoutProc, double chance) {
        return (int) Math.round(withoutProc + (withProc - withoutProc) * chance);
    }
}
