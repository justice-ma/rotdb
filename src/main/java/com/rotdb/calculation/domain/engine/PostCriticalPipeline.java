package com.rotdb.calculation.domain.engine;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.*;
import com.rotdb.calculation.domain.modifiers.hitChance.HitChanceModifier;
import com.rotdb.calculation.domain.modifiers.injectors.*;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific.BoltResolver;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public final class PostCriticalPipeline {
    private final List<Modifier> stepsBeforeBolts;
    private final List<Modifier> stepsFromBolts;
    private final Modifier aggregation = new AggregationModifier();

    public PostCriticalPipeline() {
        stepsBeforeBolts = List.of(
                new CriticalStrikeModifier(),
                new InstabilityInjector(),
                new AbilityRangeModifier(),
                new HitChanceModifier(),
                new InvisibleAbilityModifier(),
                new AbilitySpecificModifier()
        );
        stepsFromBolts = List.of(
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
                new DragonfireInjector(),
                new HitCapModifier(),
                new CrystalRainArrowsModifier()
        );
    }

    public void run(CalculationContext context) {
        for (Modifier step : stepsBeforeBolts) step.apply(context);

        double chance = BoltResolver.triggerChance(context);
        if (chance > 0 && chance < 1) {
            applyWithAndWithoutProc(context, chance);
        } else {
            for (Modifier step : stepsFromBolts) step.apply(context);
        }

        aggregation.apply(context);
    }

    /**
     * An enchanted bolt either triggers or it doesn't. Later steps, such as the hit cap and Split Soul, treat a large hit
     * differently, so both cases go through them before they are mixed by the chance.
     */
    private void applyWithAndWithoutProc(CalculationContext context, double chance) {
        List<AbilityHitsContext> withProc = context.getAbility().getHits();
        List<AbilityHitsContext> withoutProc = new ArrayList<>(withProc.stream().map(AbilityHitsContext::copy).toList());

        applyFromBolts(context, withoutProc, false);
        applyFromBolts(context, withProc, true);
        context.setBoltTriggered(null);

        BoltProcMixer.mix(withProc, withoutProc, chance);
    }

    private void applyFromBolts(CalculationContext context, List<AbilityHitsContext> hits, boolean boltTriggered) {
        context.getAbility().setHits(hits);
        context.setBoltTriggered(boltTriggered);
        for (Modifier step : stepsFromBolts) step.apply(context);
    }
}
