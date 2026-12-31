package com.rotdb.calculation.domain.modifiers.abilityDamage;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.resolvers.Debug;
import com.rotdb.calculation.domain.resolvers.abilityDamage.npc.*;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;

import java.util.List;

/**
 * Applies the boosts that depend on the target, in the order of the RuneScape Wiki's Ability damage page. The game rounds
 * down after each one: in game, a hit of 1666 with Vulnerability and the scrimshaw of cruelty became 1923, not 1924.
 */
public class NpcModifier implements Modifier {
    public void apply(CalculationContext context) {

        int hits = context.getAbility().getHits().size();
        Debug.stageHeader(context, "On NPC Modifier");

        for (int i = 0; i < hits; i++) {
            AbilityHitsContext hit = context.getAbility().getHits().get(i);

            HauntedBonus hauntedBonus = HauntedBonusResolver.resolve(context, hit);
            double[] boosts = {
                    TargetStatusMultiplierResolver.resolveDebuff(context),
                    BuffMultiplierResolver.resolveGlovesOfPassage(context, hit),
                    BuffMultiplierResolver.resolvePuzzleBox(context),
                    TargetStatusMultiplierResolver.resolveCroesusSpores(context),
                    BuffMultiplierResolver.resolveGuardiansTriumph(context, hit),
                    PerkMultiplierResolver.resolve(context),
                    SigilMultiplierResolver.resolve(context),
                    TargetStatusMultiplierResolver.resolveHavensilver(context),
                    TargetStatusMultiplierResolver.resolveNopeNopeNope(context),
                    TargetStatusMultiplierResolver.resolveGhostHunter(context),
                    TargetStatusMultiplierResolver.resolveDemonSlayerEquipment(context, hit),
                    ScrimshawMultiplierResolver.resolve(context)
            };
            for (double boost : boosts) hit.calculateDamages(boost);

            if (!hauntedBonus.isZero()) applyHauntedBonus(hit, hauntedBonus);

            int flatAdd = FlatAddResolver.resolve(context, hit);
            if (flatAdd != 0) applyFlatAdd(hit, flatAdd);

            List<Integer> minMax = FlatRangeAddResolver.resolve(context, hit);
            applyFlatRangeAdd(hit, minMax.getFirst(), minMax.get(1));

            Debug.stageRow(context, i, hit);
        }
        Debug.stageFooter(context);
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
