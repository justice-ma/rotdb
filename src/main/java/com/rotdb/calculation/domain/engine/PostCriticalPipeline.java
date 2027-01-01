package com.rotdb.calculation.domain.engine;
import com.rotdb.calculation.domain.modifiers.injectors.SplinteringInjector;
import com.rotdb.calculation.domain.model.DamageFigures;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.*;
import com.rotdb.calculation.domain.modifiers.hitChance.HitChanceModifier;
import com.rotdb.calculation.domain.modifiers.injectors.*;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific.BoltProcResolver;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public final class PostCriticalPipeline {
    private final List<Modifier> stepsBeforeBolts;
    private final List<Modifier> stepsFromBolts;
    private final Modifier hitCap = new HitCapModifier();
    private final Modifier crystalRainArrows = new CrystalRainArrowsModifier();
    private final Modifier splintering = new SplinteringInjector();
    private final Modifier aggregation = new AggregationModifier();

    public PostCriticalPipeline() {
        stepsBeforeBolts = List.of(
                new CriticalStrikeModifier(),
                new InstabilityInjector(),
                new AbilityRangeModifier()
        );
        stepsFromBolts = List.of(
                new HitChanceModifier(),
                new InvisibleAbilityModifier(),
                new AbilitySpecificModifier(),
                new StyleSpecificModifier(),
                new PreciseModifier(),
                new AdditiveModifier(),
                new MultiplicativeModifier(),
                new CoreModifier(),
                new PerfectEquilibriumInjector(),
                new CritDamageModifier(),
                new BloatInjector(),
                new NpcModifier(),
                new SplitSoulInjector(),
                new PostHauntedModifier(),
                new DragonfireInjector()
        );
    }

    public void run(CalculationContext context) {
        for (Modifier step : stepsBeforeBolts) step.apply(context);
        List<BoltProcMixer.Outcome> outcomes = everyBoltOutcome(context);

        // The damage without the cap, if it lowers anything. Worked out first, so the context ends with the real damage
        if (outcomes.stream().anyMatch(outcome -> HitCapModifier.lowersAny(context, outcome.hits()))) {
            finish(context, outcomes, false);
            context.setUncapped(DamageFigures.of(context.getDamage()));
            context.setUncappedHits(context.getAbility().getHits());
        }
        finish(context, outcomes, true);
    }

    /** The steps from the hit cap on, with the cap or without it. The outcomes themselves stay as they are. */
    private void finish(CalculationContext context, List<BoltProcMixer.Outcome> outcomes, boolean capped) {
        List<BoltProcMixer.Outcome> finished = new ArrayList<>();
        for (BoltProcMixer.Outcome outcome : outcomes) {
            context.getAbility().setHits(copy(outcome.hits()));
            if (capped) hitCap.apply(context);
            crystalRainArrows.apply(context);
            finished.add(new BoltProcMixer.Outcome(context.getAbility().getHits(), outcome.chance()));
        }
        context.getAbility().setHits(BoltProcMixer.mix(finished));
        splintering.apply(context);
        aggregation.apply(context);
    }

    /**
     * A hit triggers one bolt effect or none. Later steps, such as the hit cap and Split Soul, treat a large hit
     * differently, so each outcome goes through them before they are mixed by their chances.
     */
    private List<BoltProcMixer.Outcome> everyBoltOutcome(CalculationContext context) {
        List<AbilityHitsContext> hits = context.getAbility().getHits();
        List<BoltProcMixer.Outcome> outcomes = new ArrayList<>();
        double nothing = 1;
        for (Map.Entry<Effect, Double> proc : BoltProcResolver.resolve(context).entrySet()) {
            nothing -= proc.getValue();
            if (proc.getValue() > 0) {
                outcomes.add(applyOutcome(context, hits, Map.of(proc.getKey(), 1.0), proc.getValue()));
            }
        }
        // What rounding leaves of a certain proc isn't an outcome
        if (nothing > 1e-9) outcomes.add(applyOutcome(context, hits, Map.of(), nothing));

        context.setBoltProcs(null);
        return outcomes;
    }

    private BoltProcMixer.Outcome applyOutcome(CalculationContext context, List<AbilityHitsContext> hits,
                                               Map<Effect, Double> procs, double chance) {
        context.getAbility().setHits(copy(hits));
        context.setBoltProcs(procs);
        for (Modifier step : stepsFromBolts) step.apply(context);
        return new BoltProcMixer.Outcome(context.getAbility().getHits(), chance);
    }

    private static List<AbilityHitsContext> copy(List<AbilityHitsContext> hits) {
        return new ArrayList<>(hits.stream().map(AbilityHitsContext::copy).toList());
    }
}
