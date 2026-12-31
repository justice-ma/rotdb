package com.rotdb.calculation.domain.modifiers.injectors;

import com.rotdb.calculation.calculator.SoulSplitCalculator;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.modifiers.abilityDamage.NpcModifier;
import com.rotdb.calculation.domain.resolvers.Debug;
import com.rotdb.calculation.domain.resolvers.abilityDamage.npc.HauntedBonus;
import com.rotdb.calculation.domain.resolvers.abilityDamage.npc.HauntedBonusResolver;
import com.rotdb.calculation.domain.resolvers.abilityDamage.npc.PerkMultiplierResolver;
import com.rotdb.calculation.domain.resolvers.abilityDamage.npc.SigilMultiplierResolver;
import com.rotdb.calculation.domain.resolvers.abilityDamage.npc.TargetStatusMultiplierResolver;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.AbilityTier;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;

import java.util.List;

import static com.rotdb.shared.combat.domain.model.enums.CombatStyles.NECROMANCY;
import static com.rotdb.shared.combat.domain.model.enums.CombatStyles.RANGED;
import static com.rotdb.shared.combat.domain.model.enums.HitType.SPLITSOUL;

/**
 * Adds Split Soul's hits, which deal four times what Soul Split would heal from the hit before them. Boosts on the target
 * count twice: in the hit that heals, and again for Split Soul. In-game readings confirm this for Vulnerability, Haunted,
 * Havensilver and Ghost hunter equipment. The RuneScape Wiki's calculator does the same for the other debuffs, the slayer
 * perks and the slayer abilities. In game, the scrimshaw of cruelty only raised the hit. Salamancy and the Slayer Lodge
 * counted for neither, so {@link com.rotdb.calculation.domain.modifiers.abilityDamage.PostHauntedModifier} applies them
 * afterwards.
 */
public class SplitSoulInjector implements Modifier {
    @Override
    public void apply(CalculationContext context) {
        if (!context.getBuffs().has(BuffId.SPLITSOUL)) return;

        CombatStyles style = context.getAbility().getCombatStyle();
        if (style != RANGED && style != NECROMANCY) return;

        String neck = (context.getEquipment().getNeck() == null)
                ? ""
                : context.getEquipment().getNeck().getTitle().toLowerCase();

        boolean amuletOfSouls = neck.contains("amulet of souls") || neck.contains("essence of finality");

        // A 50% chance to heal 25% to 50% more
        double highestBonus = amuletOfSouls ? 0.5 : 0;
        double averageBonus = amuletOfSouls ? 0.1875 : 0;

        double[] targetBoosts = {
                TargetStatusMultiplierResolver.resolveDebuff(context),
                TargetStatusMultiplierResolver.resolveCroesusSpores(context),
                PerkMultiplierResolver.resolve(context),
                SigilMultiplierResolver.resolve(context),
                TargetStatusMultiplierResolver.resolveHavensilver(context),
                TargetStatusMultiplierResolver.resolveNopeNopeNope(context),
                TargetStatusMultiplierResolver.resolveGhostHunter(context)
        };

        List<AbilityHitsContext> hits = context.getAbility().getHits();
        int baseCount = hits.size();

        for (int i = 0; i < baseCount; i++) {
            if (hits.get(i).getTier() == AbilityTier.CONJURE) {
                return;
            }

            AbilityHitsContext parent = hits.get(i);

            AbilityHitsContext proc = new AbilityHitsContext();
            proc.setParentIndex(i);
            proc.setType(SPLITSOUL);
            proc.setHitTiming(parent.getHitTiming() + 1);

            int critMin = parent.getCritMin(), critMax = parent.getCritMax();
            proc.setCritMin(splitSoul(critMin, 0));
            proc.setCritMax(splitSoul(critMax, highestBonus));
            proc.setCritDamage((splitSoul(critMin, averageBonus) + splitSoul(critMax, averageBonus)) / 2);

            int nonCritMin = parent.getNonCritMin(), nonCritMax = parent.getNonCritMax();
            proc.setNonCritMin(splitSoul(nonCritMin, 0));
            proc.setNonCritMax(splitSoul(nonCritMax, highestBonus));
            proc.setNonCritDamage((splitSoul(nonCritMin, averageBonus) + splitSoul(nonCritMax, averageBonus)) / 2);

            // Counts the amulet's lowest and highest bonus for the half of the hits that get one
            proc.setCurrentMin(splitSoul(parent.getCurrentMin(), amuletOfSouls ? 0.125 : 0));
            proc.setCurrentMax(splitSoul(parent.getCurrentMax(), amuletOfSouls ? 0.25 : 0));
            proc.setCurrentDamage((proc.getCurrentMin() + proc.getCurrentMax()) / 2);

            // Like for other hits, Haunted's bonus comes from the damage before the boosts and is added after them
            HauntedBonus hauntedBonus = HauntedBonusResolver.resolve(context, proc);
            for (double boost : targetBoosts) proc.calculateDamages(boost);
            proc.calculateDamages(TargetStatusMultiplierResolver.resolveDemonSlayerEquipment(context, proc));
            NpcModifier.applyHauntedBonus(proc, hauntedBonus);

            hits.add(i + 1, proc);

            baseCount++;
            i++;

            if (context.debug) {
                Debug.stageHeader(context, "Split Soul Proc (inject)");
                Debug.stageRow(context, i, parent);
                Debug.stageRow(context, i + 1, proc);
                Debug.stageFooter(context);
            }
        }
    }

    private static int splitSoul(int hit, double amuletBonus) {
        return SoulSplitCalculator.soulSplit(hit, amuletBonus, 1) * 4;
    }
}
