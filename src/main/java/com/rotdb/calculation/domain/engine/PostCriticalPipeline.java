package com.rotdb.calculation.domain.engine;
import com.rotdb.calculation.domain.modifiers.injectors.SplinteringInjector;
import com.rotdb.calculation.domain.model.DamageFigures;
import com.rotdb.calculation.domain.model.DamageRow;
import com.rotdb.calculation.domain.model.DamageStage;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.model.context.RecordedSteps;
import com.rotdb.calculation.domain.modifiers.abilityDamage.*;
import com.rotdb.calculation.domain.modifiers.hitChance.HitChanceModifier;
import com.rotdb.calculation.domain.modifiers.injectors.*;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific.BoltProcResolver;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public final class PostCriticalPipeline {
    private final List<Modifier> stepsBeforeBolts;
    private final List<Step> stepsFromBolts;
    private final Modifier bloat = new BloatInjector();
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
                new Step(new HitChanceModifier(), DamageStage.HIT_CHANCE),
                new Step(new InvisibleAbilityModifier(), DamageStage.INVISIBLE),
                new Step(new AbilitySpecificModifier(), DamageStage.ABILITY_SPECIFIC),
                new Step(new StyleSpecificModifier(), DamageStage.AMMUNITION),
                new Step(new PreciseModifier(), DamageStage.PRECISE),
                new Step(new AdditiveModifier(), DamageStage.ADDITIVE),
                new Step(new MultiplicativeModifier(), DamageStage.MULTIPLICATIVE),
                new Step(new CoreModifier(), DamageStage.CORE),
                new Step(new PerfectEquilibriumInjector(), DamageStage.PERFECT_EQUILIBRIUM),
                new Step(new CritDamageModifier(), DamageStage.CRITICAL_STRIKES),
                new Step(bloat, null),
                new Step(new NpcModifier(), DamageStage.TARGET_BOOSTS),
                new Step(new SplitSoulInjector(), DamageStage.SPLIT_SOUL),
                new Step(new PostHauntedModifier(), DamageStage.LATER_TARGET_BOOSTS),
                new Step(new DragonfireInjector(), DamageStage.DRAGONFIRE)
        );
    }

    /** A step and the stage it belongs to in the breakdown. Null for Bloat's bleeds, which are in every row. */
    private record Step(Modifier modifier, DamageStage stage) {}

    public void run(CalculationContext context) {
        for (Modifier step : stepsBeforeBolts) step.apply(context);
        List<BoltProcMixer.Outcome> outcomes = everyBoltOutcome(context);

        // The damage without the cap, if it lowers anything. Worked out first, so the context ends with the real damage
        if (outcomes.stream().anyMatch(outcome -> HitCapModifier.lowersAny(context, outcome.hits()))) {
            finish(context, outcomes, false, true);
            context.setUncapped(DamageFigures.of(context.getDamage()));
            context.setUncappedHits(context.getAbility().getHits());
        }
        if (context.getRecordedSteps() != null) context.setRows(rows(context, outcomes));
        finish(context, outcomes, true, true);
    }

    /** What every step adds: the difference between the finished damage after it and after the step before. */
    private List<DamageRow> rows(CalculationContext context, List<BoltProcMixer.Outcome> outcomes) {
        RecordedSteps recorded = context.getRecordedSteps();
        Map<RecordedSteps.Step, DamageFigures> damageAfter = new LinkedHashMap<>();
        boolean bleedsAdded = false;
        for (RecordedSteps.Step step : recorded.steps()) {
            List<BoltProcMixer.Outcome> then = new ArrayList<>();
            for (int i = 0; i < outcomes.size(); i++) {
                List<AbilityHitsContext> hits = recorded.hitsAfter(step, i);
                // Surges only happen after a critical strike, so they get a row of their own
                hits.removeIf(hit -> hit.getType() == HitType.INSTABILITY);
                context.getAbility().setHits(hits);
                // Bloat's bleeds are part of the ability, so every row counts for them too
                if (!bleedsAdded) bloat.apply(context);
                then.add(new BoltProcMixer.Outcome(hits, outcomes.get(i).chance()));
            }
            if (step.stage() == DamageStage.CRITICAL_STRIKES) bleedsAdded = true;
            damageAfter.put(step, finish(context, then, false, false));
        }
        damageAfter.put(new RecordedSteps.Step(DamageStage.INSTABILITY, null), finish(context, outcomes, false, false));
        damageAfter.put(new RecordedSteps.Step(DamageStage.SPLINTERING, null), finish(context, outcomes, false, true));
        damageAfter.put(new RecordedSteps.Step(DamageStage.HIT_CAP, null), finish(context, outcomes, true, true));

        DamageFigures before = DamageFigures.NONE;
        List<DamageRow> rows = new ArrayList<>();
        for (Map.Entry<RecordedSteps.Step, DamageFigures> entry : damageAfter.entrySet()) {
            DamageFigures gain = entry.getValue().minus(before);
            if (!gain.equals(DamageFigures.NONE)) rows.add(new DamageRow(entry.getKey().stage(), entry.getKey().modifier(), gain));
            before = entry.getValue();
        }
        return rows;
    }

    /**
     * The steps from the hit cap on, with the cap or without it, and with splinters or without them. The outcomes themselves
     * stay as they are.
     */
    private DamageFigures finish(CalculationContext context, List<BoltProcMixer.Outcome> outcomes, boolean capped,
                                 boolean splinters) {
        List<BoltProcMixer.Outcome> finished = new ArrayList<>();
        for (BoltProcMixer.Outcome outcome : outcomes) {
            context.getAbility().setHits(copy(outcome.hits()));
            if (capped) hitCap.apply(context);
            crystalRainArrows.apply(context);
            finished.add(new BoltProcMixer.Outcome(context.getAbility().getHits(), outcome.chance()));
        }
        context.getAbility().setHits(BoltProcMixer.mix(finished));
        if (splinters) splintering.apply(context);
        aggregation.apply(context);
        return DamageFigures.of(context.getDamage());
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
        RecordedSteps recorded = context.getRecordedSteps();
        if (recorded != null) {
            recorded.startOutcome();
            context.record(null);
        }
        for (Step step : stepsFromBolts) {
            if (recorded != null && step.stage() != null) recorded.enter(step.stage());
            step.modifier().apply(context);
            // What the stage adds after its last recorded modifier. One that forgets to record counts in the next row
            if (step.stage() != null) context.record(null);
        }
        return new BoltProcMixer.Outcome(context.getAbility().getHits(), chance);
    }

    private static List<AbilityHitsContext> copy(List<AbilityHitsContext> hits) {
        return new ArrayList<>(hits.stream().map(AbilityHitsContext::copy).toList());
    }
}
