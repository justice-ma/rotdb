package com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;
import com.rotdb.shared.combat.domain.model.player.BuffContext;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * How likely a hit is to trigger each bolt effect. A hit triggers one at most: the bolt rolls first, then Sirenic armour,
 * then Gemstone armour.
 * <p>
 * Sources, all on the RuneScape Wiki: <a href="https://runescape.wiki/w/Enchanted_bolts">Enchanted bolts</a>,
 * <a href="https://runescape.wiki/w/Sirenic_armour">Sirenic armour</a>,
 * <a href="https://runescape.wiki/w/Elite_sirenic_armour">Elite sirenic armour</a>,
 * <a href="https://runescape.wiki/w/Gemstone_armour">Gemstone armour</a> and, for the order,
 * <a href="https://runescape.wiki/w/Ability_damage">Ability damage</a>.
 */
public final class BoltProcResolver {
    private static final List<Effect> ENCHANTED_BOLTS = List.of(Effect.OPALE, Effect.PEARLE, Effect.JADEE, Effect.TOPAZE,
            Effect.SAPPHIREE, Effect.EMERALDE, Effect.RUBYE, Effect.DIAMONDE, Effect.DRAGONSTONEE, Effect.ONYXE,
            Effect.HYDRIXE);
    private static final List<Effect> FULL_SIRENIC_EFFECTS = List.of(Effect.DRAGONSTONEE, Effect.ONYXE, Effect.HYDRIXE);

    private BoltProcResolver() {}

    /** The chance of each effect, from 0 to 1. What's left is the chance that nothing triggers. */
    public static Map<Effect, Double> resolve(CalculationContext context) {
        return context.getBoltProcs() != null ? context.getBoltProcs() : resolveChances(context);
    }

    /** The chances of a hit's own roll, also while the hits are being worked out for one effect. */
    public static Map<Effect, Double> resolveChances(CalculationContext context) {
        Map<Effect, Double> procs = new EnumMap<>(Effect.class);
        if (context.getBuffs().has(BuffId.NOBOLTPROCS)) return procs;

        Effect bolts = equippedBolts(context);
        double nothingYet = 1;
        if (bolts != null) nothingYet = add(procs, List.of(bolts), boltChance(context, bolts), nothingYet);
        nothingYet = addSirenic(procs, context, nothingYet);
        if (bolts == null) addGemstone(procs, context, nothingYet);
        return procs;
    }

    /** The chance the user entered, or the bolt's own if they didn't enter one. */
    private static double boltChance(CalculationContext context, Effect bolts) {
        if (context.getBuffs().has(BuffId.BOLTPROCCHANCE)) {
            return context.getBuffs().stacks(BuffId.BOLTPROCCHANCE) / 100.0;
        }
        return boosted(context, baseChance(bolts));
    }

    /**
     * Two pieces trigger dragonstone and three pick between dragonstone, onyx and hydrix. The wiki doesn't say how often it
     * picks each, so they are taken as equally likely, see docs/KNOWN_UNKNOWNS.md.
     */
    private static double addSirenic(Map<Effect, Double> procs, CalculationContext context, double nothingYet) {
        if (!usesCrossbow(context)) return nothingYet;

        int elitePieces = armourPieces(context, Effect.ELITESIRENIC);
        int pieces = Math.max(elitePieces, armourPieces(context, Effect.SIRENIC));
        if (pieces < 2) return nothingYet;

        double chance = boosted(context, elitePieces >= 2 ? 12 : 6);
        return add(procs, pieces == 3 ? FULL_SIRENIC_EFFECTS : List.of(Effect.DRAGONSTONEE), chance, nothingYet);
    }

    /**
     * Works with every combat style, but not while a crossbow with enchanted bolts is equipped. The armour is attuned to one
     * effect. The Ranged cape and the Nightblood ring boost ammunition, which this isn't, so they are left out.
     */
    private static void addGemstone(Map<Effect, Double> procs, CalculationContext context, double nothingYet) {
        BuffContext buffs = context.getBuffs();
        Effect attuned = buffs.has(BuffId.GEMSTONEDRAGONSTONE) ? Effect.DRAGONSTONEE
                : buffs.has(BuffId.GEMSTONEONYX) ? Effect.ONYXE : null;
        double share = switch (armourPieces(context, Effect.GEMSTONE)) {
            case 3 -> 0.4;
            case 4 -> 0.7;
            case 5 -> 1;
            default -> 0;
        };
        if (attuned == null || share == 0) return;

        add(procs, List.of(attuned), share * (baseChance(attuned) + achievementBonus(context)) / 100, nothingYet);
    }

    /** Splits a chance evenly over some effects, and returns the chance that nothing has triggered after this roll. */
    private static double add(Map<Effect, Double> procs, List<Effect> effects, double chance, double nothingYet) {
        double capped = Math.min(1, chance);
        for (Effect effect : effects) {
            procs.merge(effect, nothingYet * capped / effects.size(), Double::sum);
        }
        return nothingYet * (1 - capped);
    }

    /** In percent, before any boost. */
    private static int baseChance(Effect bolts) {
        return switch (bolts) {
            case EMERALDE -> 25;
            case PEARLE, TOPAZE, ONYXE, HYDRIXE -> 10;
            default -> 5;
        };
    }

    /** The Ranged cape's 20% and the Nightblood ring's 50% are added together, after the achievements' 2 points. */
    private static double boosted(CalculationContext context, int baseChance) {
        EquipmentModel equipment = context.getEquipment();
        double boost = 1;
        if (context.getBuffs().has(BuffId.RANGEDCAPE) || equipment.getCape().getEffect().contains(Effect.RANGEDCAPE)) {
            boost += 0.2;
        }
        if (equipment.getRing().getEffect().contains(Effect.NIGHTBLOODRING)) boost += 0.5;
        return (baseChance + achievementBonus(context)) * boost / 100;
    }

    private static int achievementBonus(CalculationContext context) {
        return context.getBuffs().has(BuffId.ELITESEERSVILLAGE) ? 2 : 0;
    }

    private static Effect equippedBolts(CalculationContext context) {
        if (!usesCrossbow(context)) return null;
        return ENCHANTED_BOLTS.stream().filter(context.getEquipment()::hasBolts).findFirst().orElse(null);
    }

    private static boolean usesCrossbow(CalculationContext context) {
        return context.getEquipment().getCombatStyle() == CombatStyles.RANGED && context.getEquipment().hasCrossbow();
    }

    private static int armourPieces(CalculationContext context, Effect set) {
        EquipmentModel equipment = context.getEquipment();
        return equipment.countSetPieces(set, context.getBuffs(), equipment.getHead(), equipment.getBody(),
                equipment.getLegs(), equipment.getGloves(), equipment.getBoots());
    }
}
