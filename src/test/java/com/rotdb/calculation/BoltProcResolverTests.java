package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.DamageResult;
import com.rotdb.calculation.domain.model.HitResult;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.resolvers.abilityDamage.styleSpecific.BoltProcResolver;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.shared.combat.domain.model.enums.Slots;
import com.rotdb.shared.combat.domain.model.enums.Spells;
import com.rotdb.shared.combat.domain.model.enums.WeaponStyle;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks how often bolt effects trigger, from bolts, Sirenic armour and Gemstone armour.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-31), not from in-game readings:
 * <a href="https://runescape.wiki/w/Enchanted_bolts">Enchanted bolts</a>,
 * <a href="https://runescape.wiki/w/Sirenic_armour">Sirenic armour</a>,
 * <a href="https://runescape.wiki/w/Elite_sirenic_armour">Elite sirenic armour</a> and
 * <a href="https://runescape.wiki/w/Gemstone_armour">Gemstone armour</a>.
 */
class BoltProcResolverTests {
    private static final double EXACT = 1e-9;

    /** The wiki's table of trigger chances, for bolts with a base chance of 5% and 10%. */
    @ParameterizedTest(name = "Seers {0}, cape {1}, ring {2}: {3}% and {4}%")
    @CsvSource({
            "false, false, false, 5, 10", "true, false, false, 7, 12", "false, true, false, 6, 12",
            "false, false, true, 7.5, 15", "true, true, false, 8.4, 14.4", "true, false, true, 10.5, 18",
            "false, true, true, 8.5, 17", "true, true, true, 11.9, 20.4"
    })
    void capeRingAndAchievementsRaiseTheChance(boolean seers, boolean cape, boolean ring, double ruby, double onyx) {
        assertEquals(Map.of(Effect.RUBYE, ruby), percentages(boosted(crossbow(Effect.RUBYE), seers, cape, ring)));
        assertEquals(Map.of(Effect.ONYXE, onyx), percentages(boosted(crossbow(Effect.ONYXE), seers, cape, ring)));
    }

    /** An entered chance is the final one. */
    @Test
    void anEnteredChanceIsNotBoosted() {
        CalculationContext state = boosted(crossbow(Effect.RUBYE), true, true, true);
        state.getBuffs().getBuffStacks().put(BuffId.BOLTPROCCHANCE, 12);

        assertEquals(Map.of(Effect.RUBYE, 12.0), percentages(state));
    }

    /** Without enchanted bolts in the way. Two pieces give 6%, or 12% for elite. */
    @ParameterizedTest(name = "{0}, {1} pieces: {2}%")
    @CsvSource({"SIRENIC, 1, 0", "SIRENIC, 2, 6", "ELITESIRENIC, 1, 0", "ELITESIRENIC, 2, 12"})
    void twoSirenicPiecesTriggerDragonstone(Effect set, int pieces, double chance) {
        CalculationContext state = wearing(crossbow(null), set, pieces);

        assertEquals(chance == 0 ? Map.of() : Map.of(Effect.DRAGONSTONEE, chance), percentages(state));
    }

    /** The wiki doesn't say how often each is picked, so they're taken as equally likely. */
    @ParameterizedTest(name = "{0}: {1}% each")
    @CsvSource({"SIRENIC, 2", "ELITESIRENIC, 4"})
    void threeSirenicPiecesPickOneOfThreeEffects(Effect set, double each) {
        assertEquals(Map.of(Effect.DRAGONSTONEE, each, Effect.ONYXE, each, Effect.HYDRIXE, each),
                percentages(wearing(crossbow(null), set, 3)));
    }

    /** The wiki's table for elite sirenic: 14%, 14.4%, 18%, 16.8%, 21%, 20.4% and 23.8%. */
    @ParameterizedTest(name = "Seers {0}, cape {1}, ring {2}: {3}%")
    @CsvSource({
            "true, false, false, 14", "false, true, false, 14.4", "false, false, true, 18", "true, true, false, 16.8",
            "true, false, true, 21", "false, true, true, 20.4", "true, true, true, 23.8"
    })
    void capeRingAndAchievementsRaiseSirenicToo(boolean seers, boolean cape, boolean ring, double chance) {
        CalculationContext state = boosted(wearing(crossbow(null), Effect.ELITESIRENIC, 2), seers, cape, ring);

        assertEquals(Map.of(Effect.DRAGONSTONEE, chance), percentages(state));
    }

    /** Sirenic only rolls when the bolt didn't trigger: 12% of the other 95%. */
    @Test
    void sirenicOnlyRollsWhenTheBoltDidNotTrigger() {
        assertEquals(Map.of(Effect.RUBYE, 5.0, Effect.DRAGONSTONEE, 11.4),
                percentages(wearing(crossbow(Effect.RUBYE), Effect.ELITESIRENIC, 2)));
    }

    @Test
    void sirenicNeedsACrossbow() {
        CalculationContext state = wearing(crossbow(null), Effect.ELITESIRENIC, 3);
        state.getEquipment().getMainhand().setStyle(WeaponStyle.ARROW);

        assertEquals(Map.of(), percentages(state));
    }

    /** 40%, 70% or all of the chance of the bolt that the armour is attuned to. */
    @ParameterizedTest(name = "{0}, {1} pieces, Seers {2}: {3}%")
    @CsvSource({
            "GEMSTONEDRAGONSTONE, 2, false, 0", "GEMSTONEDRAGONSTONE, 3, false, 2", "GEMSTONEDRAGONSTONE, 4, false, 3.5",
            "GEMSTONEDRAGONSTONE, 5, false, 5", "GEMSTONEDRAGONSTONE, 5, true, 7", "GEMSTONEDRAGONSTONE, 3, true, 2.8",
            "GEMSTONEONYX, 3, false, 4", "GEMSTONEONYX, 5, false, 10", "GEMSTONEONYX, 5, true, 12"
    })
    void gemstoneArmourUsesPartOfTheBoltsChance(BuffId attuned, int pieces, boolean seers, double chance) {
        CalculationContext state = boosted(gemstone(CombatStyles.MAGIC, attuned, pieces), seers, false, false);

        Effect effect = attuned == BuffId.GEMSTONEONYX ? Effect.ONYXE : Effect.DRAGONSTONEE;
        assertEquals(chance == 0 ? Map.of() : Map.of(effect, chance), percentages(state));
    }

    @ParameterizedTest
    @EnumSource(value = Effect.class, names = {"RUBYE", "EMERALDE", "TOPAZE", "JADEE", "HYDRIXE"})
    void gemstoneArmourIsDisabledByEnchantedBolts(Effect bolts) {
        CalculationContext state = gemstone(CombatStyles.RANGED, BuffId.GEMSTONEONYX, 5);
        state.getEquipment().getMainhand().setStyle(WeaponStyle.BOLT);
        state.getEquipment().getAmmo().getEffect().add(bolts);

        assertEquals(List.of(bolts), List.copyOf(BoltProcResolver.resolve(state).keySet()));
    }

    /** The onyx effect is 50% more damage on 10% of hits, and dragonstone's 200% on 5%, so 5% and 10% on average. */
    @ParameterizedTest(name = "{0}, {1}")
    @CsvSource({
            "MELEE, MELEEAUTO, 10000", "RANGED, RANGEDAUTO, 10000", "MAGIC, MAGICAUTO, 10000"
    })
    void gemstoneArmourWorksWithEveryCombatStyle(CombatStyles style, AbilityId ability, int abilityDamage) {
        double plain = averageHits(ability, gemstone(style, BuffId.GEMSTONEONYX, 0), abilityDamage);

        assertEquals(plain * 1.05, averageHits(ability, gemstone(style, BuffId.GEMSTONEONYX, 5), abilityDamage), 3);
        assertEquals(plain * 1.1, averageHits(ability, gemstone(style, BuffId.GEMSTONEDRAGONSTONE, 5), abilityDamage), 3);
    }

    @ParameterizedTest
    @CsvSource({"MELEE, DISMEMBER", "MAGIC, COMBUST", "NECROMANCY, CONJURESKELETONWARRIOR"})
    void gemstoneArmourDoesNotBoostDamageOverTimeOrConjures(CombatStyles style, AbilityId ability) {
        assertEquals(averageHits(ability, gemstone(style, BuffId.GEMSTONEONYX, 0), 10_000),
                averageHits(ability, gemstone(style, BuffId.GEMSTONEONYX, 5), 10_000), 1);
    }

    /** Elite sirenic's three effects: 4% dragonfire of 200%, 4% onyx of 50% and 4% hydrix, which only gives adrenaline. */
    @Test
    void sirenicEffectsAreMixedByTheirChances() {
        DamageResult result = calculate(AbilityId.RANGEDAUTO, wearing(crossbow(null), Effect.ELITESIRENIC, 3), 10_000);

        assertEquals(List.of(HitType.BASE, HitType.DRAGONFIRE), result.getHit().stream().map(HitResult::getHitType).toList());
        assertEquals(10_200, result.getHit().get(0).getHitAvgNonCrit(), 2);
        assertEquals(800, result.getHit().get(1).getHitAvgNonCrit(), 2);
    }

    @Test
    void bothCanHappenOnTheSameAbility() {
        DamageResult result = calculate(
                AbilityId.RANGEDAUTO, wearing(crossbow(Effect.DIAMONDE), Effect.ELITESIRENIC, 2), 10_000);

        // Diamond's 125% on 5% of hits, and dragonstone's 200% on 11.4%
        assertEquals(10_625, result.getHit().get(0).getHitAvgNonCrit(), 2);
        assertEquals(2_280, result.getHit().get(1).getHitAvgNonCrit(), 2);
    }

    /** What the site compares with to show how much the effects add. */
    @Test
    void allEffectsCanBeTurnedOff() {
        CalculationContext state = wearing(crossbow(Effect.DIAMONDE), Effect.ELITESIRENIC, 3);
        state.getBuffs().getBuffSet().add(BuffId.NOBOLTPROCS);

        assertEquals(Map.of(), percentages(state));
    }

    /**
     * Diamond bolts also give 100% hit chance, and damage scales with hit chance. The wiki's patch notes for the bolts give
     * both parts of the effect. The proc deals 22,500 whatever the hit chance is.
     */
    @Test
    void diamondBoltsAlwaysHitWhenTheyTrigger() {
        CalculationContext state = crossbow(Effect.DIAMONDE);
        state.getTarget().setArmour(1_000_000);
        CalculationContext neverTriggers = crossbow(Effect.DIAMONDE);
        neverTriggers.getTarget().setArmour(1_000_000);
        state.getBuffs().getBuffStacks().put(BuffId.BOLTPROCCHANCE, 100);
        neverTriggers.getBuffs().getBuffStacks().put(BuffId.BOLTPROCCHANCE, 0);

        assertEquals(true, averageHits(AbilityId.RANGEDAUTO, neverTriggers, 10_000) < 5_000);
        assertEquals(22_500, averageHits(AbilityId.RANGEDAUTO, state, 10_000), 2);
    }

    /**
     * Assumed, not on the wiki: Perfect Equilibrium's hit rolls for Gemstone armour like any other hit. With dragonstone, its
     * dragonfire is twice its own damage, times the 5% chance with five pieces.
     */
    @Test
    void perfectEquilibriumCanTriggerGemstoneArmour() {
        CalculationContext state = gemstone(CombatStyles.RANGED, BuffId.GEMSTONEDRAGONSTONE, 5);
        state.getEquipment().getMainhand().setTitle("Bow of the Last Guardian");
        state.getEquipment().getMainhand().setStyle(WeaponStyle.ARROW);
        state.getBuffs().getBuffStacks().put(BuffId.PERFECTEQUILIBRIUMSTACKS, 7);

        List<HitResult> hits = calculate(AbilityId.RANGEDAUTO, state, 10_000).getHit();

        assertEquals(List.of(HitType.BASE, HitType.DRAGONFIRE, HitType.PERFECTEQUILIBRIUM, HitType.DRAGONFIRE),
                hits.stream().map(HitResult::getHitType).toList());
        assertEquals(hits.get(2).getHitAvgNonCrit() * 2 * 0.05, hits.get(3).getHitAvgNonCrit(), 2);
    }

    private static CalculationContext crossbow(Effect bolts) {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot mainhand = state.getEquipment().getMainhand();
        mainhand.setClazz(CombatStyles.RANGED);
        mainhand.setStyle(WeaponStyle.BOLT);
        mainhand.setSlot(Slots.MAINHAND);
        state.getEquipment().setCombatStyle(CombatStyles.RANGED);
        if (bolts != null) state.getEquipment().getAmmo().getEffect().add(bolts);
        return state;
    }

    private static CalculationContext gemstone(CombatStyles style, BuffId attuned, int pieces) {
        CalculationContext state = BaseCombatState.baseState();
        state.getEquipment().getMainhand().setClazz(style);
        state.getEquipment().getMainhand().setSlot(Slots.MAINHAND);
        state.getEquipment().setCombatStyle(style);
        state.getBuffs().getBuffSet().add(attuned);
        return wearing(state, Effect.GEMSTONE, pieces);
    }

    private static CalculationContext wearing(CalculationContext state, Effect set, int pieces) {
        EquipmentModel equipment = state.getEquipment();
        List<EquipmentSlot> slots = List.of(equipment.getHead(), equipment.getBody(), equipment.getLegs(),
                equipment.getGloves(), equipment.getBoots());
        for (EquipmentSlot slot : slots.subList(0, pieces)) slot.getEffect().add(set);
        return state;
    }

    private static CalculationContext boosted(CalculationContext state, boolean seers, boolean cape, boolean ring) {
        if (seers) state.getBuffs().getBuffSet().add(BuffId.ELITESEERSVILLAGE);
        if (cape) state.getEquipment().getCape().getEffect().add(Effect.RANGEDCAPE);
        if (ring) state.getEquipment().getRing().getEffect().add(Effect.NIGHTBLOODRING);
        return state;
    }

    /** In percent, rounded to what the wiki shows. */
    private static Map<Effect, Double> percentages(CalculationContext state) {
        Map<Effect, Double> chances = new java.util.HashMap<>();
        BoltProcResolver.resolve(state).forEach((effect, chance) -> {
            double percentage = Math.round(chance * 100_000) / 1000.0;
            assertEquals(percentage, chance * 100, EXACT);
            chances.put(effect, percentage);
        });
        return chances;
    }

    private static double averageHits(AbilityId ability, CalculationContext state, int abilityDamage) {
        return calculate(ability, state, abilityDamage).getTotalAvgNonCrit();
    }

    private static DamageResult calculate(AbilityId ability, CalculationContext state, int abilityDamage) {
        DamageRequest request = new DamageRequest();
        request.setAbilityId(ability);
        request.setBaseAbilityDamage(abilityDamage);
        request.setHitCapMode(HitCapMode.UNCAPPED);
        request.setEquipment(state.getEquipment());
        request.setBuffs(state.getBuffs());
        request.setTarget(state.getTarget());
        request.setSkills(state.getSkills());
        request.setPerks(state.getPerks());
        request.setFamiliar(state.getFamiliar());
        request.setSelectedPrayers(state.getPrayer());
        SpellContext spell = new SpellContext();
        if (state.getEquipment().getMainhand().getClazz() == CombatStyles.MAGIC) spell.setSpell(Spells.AIRSURGE);
        request.setSpell(spell);
        return new CalculationEngine().calculateAbilityDamageFromBaseAbilityDamage(request);
    }
}
