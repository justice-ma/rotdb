package com.rotdb.calculation.domain.model.context;

import com.rotdb.calculation.domain.model.DamageModifier;
import com.rotdb.calculation.domain.model.DamageStage;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.AbilityTier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The hits as they were after each step, for every bolt outcome. Only kept when the breakdown is asked for. */
public final class RecordedSteps {
    /** A modifier in a stage, or the stage itself when it has none. */
    public record Step(DamageStage stage, DamageModifier modifier) {}

    private final List<Map<Step, List<AbilityHitsContext>>> outcomes = new ArrayList<>();
    private DamageStage stage;
    private boolean fromCoreOn;
    private boolean fromCriticalStrikesOn;

    /** Every outcome starts with what the ability itself deals. */
    public void startOutcome() {
        outcomes.add(new LinkedHashMap<>());
        fromCoreOn = false;
        fromCriticalStrikesOn = false;
        enter(DamageStage.BASE);
    }

    /** Everything recorded from here on belongs to this stage. */
    public void enter(DamageStage stage) {
        this.stage = stage;
        fromCoreOn |= stage == DamageStage.CORE;
        fromCriticalStrikesOn |= stage == DamageStage.CRITICAL_STRIKES;
    }

    public void add(DamageModifier modifier, List<AbilityHitsContext> hits) {
        List<AbilityHitsContext> copies = new ArrayList<>(hits.stream().map(AbilityHitsContext::copy).toList());
        // Until critical strikes are added, a hit deals the same with and without one
        if (!fromCriticalStrikesOn) {
            copies.forEach(hit -> {
                // Precise raises only the minimum; the average follows with the next boost. Conjures don't get that one
                if (!fromCoreOn && hit.getTier() != AbilityTier.CONJURE) hit.boostBeforeRoll(1);
                hit.setCritAndNonDamages(0, 0, 0, 0);
            });
        }
        outcomes.getLast().put(new Step(stage, modifier), copies);
    }

    /** In the order in which they were recorded, which is the same for every outcome. */
    public Set<Step> steps() {
        return outcomes.getFirst().keySet();
    }

    public List<AbilityHitsContext> hitsAfter(Step step, int outcome) {
        return outcomes.get(outcome).get(step);
    }
}
