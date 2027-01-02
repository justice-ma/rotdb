package com.rotdb.calculation.domain.modifiers.abilityDamage;

import com.rotdb.calculation.domain.model.DamageModifier;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.resolvers.Debug;
import com.rotdb.calculation.domain.resolvers.abilityDamage.npc.*;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;

import java.util.List;
import java.util.function.ToDoubleFunction;

import static com.rotdb.calculation.domain.model.DamageModifier.*;

/**
 * Applies the boosts that depend on the target, in the order of the RuneScape Wiki's Ability damage page. The game rounds
 * down after each one: in game, a hit of 1666 with Vulnerability and the scrimshaw of cruelty became 1923, not 1924.
 */
public class NpcModifier implements Modifier {
    public void apply(CalculationContext context) {
        List<AbilityHitsContext> hits = context.getAbility().getHits();
        // Haunted's bonus comes from the damage before these boosts and is added after them
        List<HauntedBonus> hauntedBonuses = hits.stream().map(hit -> HauntedBonusResolver.resolve(context, hit)).toList();

        boost(context, VULNERABILITY_OR_CURSE, hit -> TargetStatusMultiplierResolver.resolveDebuff(context));
        boost(context, GLOVES_OF_PASSAGE, hit -> BuffMultiplierResolver.resolveGlovesOfPassage(context, hit));
        boost(context, PUZZLE_BOX, hit -> BuffMultiplierResolver.resolvePuzzleBox(context));
        boost(context, CROESUS_SPORES, hit -> TargetStatusMultiplierResolver.resolveCroesusSpores(context));
        boost(context, GUARDIANS_TRIUMPH, hit -> BuffMultiplierResolver.resolveGuardiansTriumph(context, hit));
        boost(context, SLAYER_PERKS, hit -> PerkMultiplierResolver.resolve(context));
        boost(context, SLAYER_SIGILS, hit -> SigilMultiplierResolver.resolve(context));
        boost(context, HAVENSILVER, hit -> TargetStatusMultiplierResolver.resolveHavensilver(context));
        boost(context, NOPE_NOPE_NOPE, hit -> TargetStatusMultiplierResolver.resolveNopeNopeNope(context));
        boost(context, GHOST_HUNTER, hit -> TargetStatusMultiplierResolver.resolveGhostHunter(context));
        boost(context, DEMON_SLAYER, hit -> TargetStatusMultiplierResolver.resolveDemonSlayerEquipment(context, hit));
        boost(context, SCRIMSHAW, hit -> ScrimshawMultiplierResolver.resolve(context));

        for (int i = 0; i < hits.size(); i++) {
            if (!hauntedBonuses.get(i).isZero()) applyHauntedBonus(hits.get(i), hauntedBonuses.get(i));
        }
        context.record(HAUNTED);

        Debug.stageHeader(context, "On NPC Modifier");
        for (int i = 0; i < hits.size(); i++) {
            AbilityHitsContext hit = hits.get(i);
            int flatAdd = FlatAddResolver.resolve(context, hit);
            if (flatAdd != 0) applyFlatAdd(hit, flatAdd);

            List<Integer> minMax = FlatRangeAddResolver.resolve(context, hit);
            applyFlatRangeAdd(hit, minMax.getFirst(), minMax.get(1));
            Debug.stageRow(context, i, hit);
        }
        Debug.stageFooter(context);
        context.record(FLAT_ADD);
    }

    /** Boosts every hit and records it as a row of the breakdown. PostHauntedModifier uses this too. */
    static void boost(CalculationContext context, DamageModifier modifier, ToDoubleFunction<AbilityHitsContext> multiplier) {
        for (AbilityHitsContext hit : context.getAbility().getHits()) hit.calculateDamages(multiplier.applyAsDouble(hit));
        context.record(modifier);
    }

    /** Split Soul uses this too. */
    public static void applyHauntedBonus(AbilityHitsContext hit, HauntedBonus b) {
        hit.setCritMin(hit.getCritMin() + b.getMinCrit());
        hit.setCritMax(hit.getCritMax() + b.getMaxCrit());
        hit.setCritDamage(hit.getCritDamage() + (b.getMinCrit() + b.getMaxCrit()) / 2);

        hit.setNonCritMin(hit.getNonCritMin() + b.getMinNonCrit());
        hit.setNonCritMax(hit.getNonCritMax() + b.getMaxNonCrit());
        hit.setNonCritDamage(hit.getNonCritDamage() + (b.getMinNonCrit() + b.getMaxNonCrit()) / 2);

        hit.setCurrentMin(hit.getCurrentMin() + b.getMinAvg());
        hit.setCurrentMax(hit.getCurrentMax() + b.getMaxAvg());
        hit.setCurrentDamage(hit.getCurrentDamage() + (b.getMinAvg() + b.getMaxAvg()) / 2);
    }

    private void applyFlatAdd(AbilityHitsContext hit, int add) {
        hit.setCurrentMin(hit.getCurrentMin() + add);
        hit.setCurrentMax(hit.getCurrentMax() + add);
        hit.setCurrentDamage(hit.getCurrentDamage() + add);

        hit.setCritMin(hit.getCritMin() + add);
        hit.setCritMax(hit.getCritMax() + add);
        hit.setCritDamage(hit.getCritDamage() + add);

        hit.setNonCritMin(hit.getNonCritMin() + add);
        hit.setNonCritMax(hit.getNonCritMax() + add);
        hit.setNonCritDamage(hit.getNonCritDamage() + add);
    }

    private void applyFlatRangeAdd(AbilityHitsContext hit, int minAdd, int maxAdd) {
        hit.setCurrentMin(hit.getCurrentMin() + minAdd);
        hit.setCurrentMax(hit.getCurrentMax() + maxAdd);
        hit.setCurrentDamage(hit.getCurrentDamage() + (minAdd + maxAdd) / 2);

        hit.setCritMin(hit.getCritMin() + minAdd);
        hit.setCritMax(hit.getCritMax() + maxAdd);
        hit.setCritDamage(hit.getCritDamage() + (minAdd + maxAdd) / 2);

        hit.setNonCritMin(hit.getNonCritMin() + minAdd);
        hit.setNonCritMax(hit.getNonCritMax() + maxAdd);
        hit.setNonCritDamage(hit.getNonCritDamage() + (minAdd + maxAdd) / 2);
    }
}
