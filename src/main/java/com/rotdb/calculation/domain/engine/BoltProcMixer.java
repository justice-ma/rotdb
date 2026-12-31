package com.rotdb.calculation.domain.engine;

import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.HitType;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.ToIntFunction;

/** Mixes an ability's hits with each bolt effect, and without any, into their average. */
final class BoltProcMixer {
    private static final AbilityHitsContext NO_HIT = new AbilityHitsContext();

    /** The hits when one effect triggers, or none, and how likely that is. */
    record Outcome(List<AbilityHitsContext> hits, double chance) {}

    private BoltProcMixer() {}

    /** Every outcome has the same hits, apart from dragonfire, which only dragonstone adds. */
    static List<AbilityHitsContext> mix(List<Outcome> outcomes) {
        if (outcomes.size() == 1) return outcomes.getFirst().hits();

        List<AbilityHitsContext> longest = outcomes.getFirst().hits();
        for (Outcome outcome : outcomes) if (outcome.hits().size() > longest.size()) longest = outcome.hits();

        List<Iterator<AbilityHitsContext>> remaining = outcomes.stream().map(outcome -> outcome.hits().iterator()).toList();
        List<AbilityHitsContext> mixed = new ArrayList<>();
        for (AbilityHitsContext hit : longest) {
            List<AbilityHitsContext> versions = new ArrayList<>();
            for (int i = 0; i < outcomes.size(); i++) {
                boolean hasIt = hit.getType() != HitType.DRAGONFIRE || outcomes.get(i).hits() == longest;
                versions.add(hasIt ? remaining.get(i).next() : NO_HIT);
            }
            mixed.add(mix(hit.copy(), versions, outcomes));
        }
        return mixed;
    }

    private static AbilityHitsContext mix(AbilityHitsContext result, List<AbilityHitsContext> versions,
                                          List<Outcome> outcomes) {
        average(result, versions, outcomes, AbilityHitsContext::getCurrentMin, AbilityHitsContext::setCurrentMin);
        average(result, versions, outcomes, AbilityHitsContext::getCurrentMax, AbilityHitsContext::setCurrentMax);
        average(result, versions, outcomes, AbilityHitsContext::getCurrentDamage, AbilityHitsContext::setCurrentDamage);
        average(result, versions, outcomes, AbilityHitsContext::getCritMin, AbilityHitsContext::setCritMin);
        average(result, versions, outcomes, AbilityHitsContext::getCritMax, AbilityHitsContext::setCritMax);
        average(result, versions, outcomes, AbilityHitsContext::getCritDamage, AbilityHitsContext::setCritDamage);
        average(result, versions, outcomes, AbilityHitsContext::getNonCritMin, AbilityHitsContext::setNonCritMin);
        average(result, versions, outcomes, AbilityHitsContext::getNonCritMax, AbilityHitsContext::setNonCritMax);
        average(result, versions, outcomes, AbilityHitsContext::getNonCritDamage, AbilityHitsContext::setNonCritDamage);
        return result;
    }

    private static void average(AbilityHitsContext result, List<AbilityHitsContext> versions, List<Outcome> outcomes,
                                ToIntFunction<AbilityHitsContext> value, BiConsumer<AbilityHitsContext, Integer> setter) {
        double total = 0;
        for (int i = 0; i < versions.size(); i++) total += value.applyAsInt(versions.get(i)) * outcomes.get(i).chance();
        setter.accept(result, (int) Math.round(total));
    }
}
