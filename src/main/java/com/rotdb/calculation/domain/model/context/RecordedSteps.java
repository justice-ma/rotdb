package com.rotdb.calculation.domain.model.context;

import com.rotdb.calculation.domain.model.DamageStage;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.AbilityTier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The hits as they were after each stage, for every bolt outcome. Only kept when the breakdown is asked for. */
public final class RecordedSteps {
    private final List<Map<DamageStage, List<AbilityHitsContext>>> outcomes = new ArrayList<>();

    public void startOutcome() {
        outcomes.add(new LinkedHashMap<>());
    }

    public void add(DamageStage stage, List<AbilityHitsContext> hits) {
        Map<DamageStage, List<AbilityHitsContext>> outcome = outcomes.getLast();
        List<AbilityHitsContext> copies = new ArrayList<>(hits.stream().map(AbilityHitsContext::copy).toList());
        // Until critical strikes are added, a hit deals the same with and without one
        if (stage != DamageStage.CRITICAL_STRIKES && !outcome.containsKey(DamageStage.CRITICAL_STRIKES)) {
            boolean rolled = stage == DamageStage.CORE || outcome.containsKey(DamageStage.CORE);
            copies.forEach(hit -> {
                // Precise raises only the minimum; the average follows with the next boost. Conjures don't get that one
                if (!rolled && hit.getTier() != AbilityTier.CONJURE) hit.boostBeforeRoll(1);
                hit.setCritAndNonDamages(0, 0, 0, 0);
            });
        }
        outcome.put(stage, copies);
    }

    /** In the order in which they were recorded, which is the same for every outcome. */
    public Set<DamageStage> stages() {
        return outcomes.getFirst().keySet();
    }

    public List<AbilityHitsContext> hitsAfter(DamageStage stage, int outcome) {
        return outcomes.get(outcome).get(stage);
    }
}
