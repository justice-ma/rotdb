package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.DamageStage;
import com.rotdb.calculation.domain.model.DamageModifier;
import com.rotdb.calculation.domain.model.DamageRow;
import com.rotdb.calculation.domain.model.DamageResult;
import com.rotdb.calculation.domain.model.DamageFigures;
import com.rotdb.calculation.domain.model.DamageBreakdown;
import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.HitResult;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.Perks;
import com.rotdb.shared.combat.domain.model.enums.Prayer;
import com.rotdb.shared.combat.domain.model.enums.Slots;
import com.rotdb.shared.combat.domain.model.enums.Spells;
import com.rotdb.shared.combat.domain.model.enums.WeaponStyle;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Runs the whole calculation, from weapon and level to final damage, and compares it with hits read in game from a
 * training dummy.
 * <p>
 * The dummy's min hit mode shows the lowest non-critical hit. Its max hit mode always critically strikes, so it shows
 * the highest critical hit. Readings must match exactly.
 */
class TrainingDummyReadingTests {

    /** Read on a developer world on 2026-12-30: Dark Shard of Leng only, Shard of Genesis, no perks or potions. */
    @ParameterizedTest(name = "Strength {0}, {1} Primordial Ice stacks: {2} and {3}")
    @CsvSource({
            "90, 0, 1376, 2094",
            "90, 1, 1592, 2310",
            "120, 10, 3784, 4554"
    })
    void icyTempestMinimumHits(int strength, int iceStacks, int firstHit, int secondHit) {
        CalculationContext state = BaseCombatState.baseState();
        state.getSkills().setBaseStrength(strength);
        if (iceStacks > 0) state.getBuffs().getBuffStacks().put(BuffId.PRIMORDIALICESTACKS, iceStacks);
        EquipmentSlot darkShard = state.getEquipment().getMainhand();
        darkShard.setClazz(CombatStyles.MELEE);
        darkShard.setSlot(Slots.MAINHAND);
        darkShard.setDamageTier(95);
        darkShard.getEffect().add(Effect.SHARDABLE);

        List<HitResult> hits = calculate(AbilityId.ICYTEMPEST, state);

        assertEquals(List.of(firstHit, secondHit), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read on a developer world on 2026-12-30, standing behind the dummy: level 120, Flanking 4 on a tier 90 main hand,
     * no potions, prayers or other gear. Impact used Air Surge, Binding Shot used Ascension bolts, and the second Soul
     * Strike added a tier 90 lantern.
     */
    @ParameterizedTest(name = "{1}, off-hand tier {2}: {4}")
    @CsvSource({
            "MELEE, BACKHAND, 0, 0, 2930",
            "MAGIC, IMPACT, 0, 0, 2004",
            "RANGED, BINDINGSHOT, 0, 90, 2004",
            "NECROMANCY, SOULSTRIKE, 0, 0, 4165",
            "NECROMANCY, SOULSTRIKE, 90, 0, 6247"
    })
    void flankingMinimumHits(CombatStyles style, AbilityId ability, int offhandTier, int ammoTier, int hit) {
        CalculationContext state = BaseCombatState.baseState();
        state.getPerks().getPerk().put(Perks.FLANKING, 4);
        EquipmentSlot mainhand = state.getEquipment().getMainhand();
        mainhand.setClazz(style);
        mainhand.setSlot(Slots.MAINHAND);
        mainhand.setDamageTier(90);
        state.getEquipment().getAmmo().setDamageTier(ammoTier);
        if (offhandTier > 0) {
            EquipmentSlot offhand = state.getEquipment().getOffhand();
            offhand.setId(1L);
            offhand.setClazz(style);
            offhand.setDamageTier(offhandTier);
        }

        List<HitResult> hits = calculate(ability, state);

        assertEquals(List.of(hit), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read on a developer world on 2026-12-30: level 120, Precise 6 on a tier 90 main hand, no potions, prayers or other
     * gear. Precise would push Overpower's minimum past its maximum of 6765, so the game stops it one below.
     */
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"BACKHAND, 1239", "OVERPOWER, 6764"})
    void preciseMinimumHits(AbilityId ability, int hit) {
        CalculationContext state = BaseCombatState.baseState();
        state.getPerks().getPerk().put(Perks.PRECISE, 6);
        EquipmentSlot mainhand = state.getEquipment().getMainhand();
        mainhand.setClazz(CombatStyles.MELEE);
        mainhand.setSlot(Slots.MAINHAND);
        mainhand.setDamageTier(90);

        List<HitResult> hits = calculate(ability, state);

        assertEquals(List.of(hit), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read on a developer world on 2026-12-30: level 120, a Drygore mace, Am-hej and Scripture of Ful, no perks, potions or
     * prayers. The second hit was during Gladiator's Rage. It would be 1508 if Am-hej and Ful multiplied.
     */
    @ParameterizedTest(name = "{0}% uptime: {1}")
    @CsvSource({"0, 1257", "100, 1494"})
    void amHejAndScriptureOfFulAreAddedTogether(int fulUptime, int hit) {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot mace = state.getEquipment().getMainhand();
        mace.setClazz(CombatStyles.MELEE);
        mace.setSlot(Slots.MAINHAND);
        mace.setDamageTier(90);
        state.getEquipment().getNeck().setStrength(51.7);
        state.getEquipment().getNeck().getEffect().add(Effect.AMHEJ);
        state.getEquipment().getPocket().setStrength(10.9);
        state.getEquipment().getPocket().getEffect().add(Effect.FULBOOK);
        state.getBuffs().getBuffStacks().put(BuffId.BOOKUPTIME, fulUptime);

        List<HitResult> hits = calculate(AbilityId.BACKHAND, state);

        assertEquals(List.of(hit), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read on a developer world on 2026-12-30: level 120, a Drygore mace and Am-zi, no perks, potions or prayers. The two
     * readings are on either side of 51% life, where Berserker's Fury goes from 3% to 2.5%. They would be 1563 and 1557 if
     * Am-zi's 162 were added after Berserker's Fury.
     */
    @ParameterizedTest(name = "{0} of 12595 life points: {1}")
    @CsvSource({"6372, 1568", "6468, 1561"})
    void berserkersFuryBoostsAmZi(int life, int hit) {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot mace = state.getEquipment().getMainhand();
        mace.setClazz(CombatStyles.MELEE);
        mace.setSlot(Slots.MAINHAND);
        mace.setDamageTier(90);
        state.getEquipment().getNeck().setStrength(51.7);
        state.getEquipment().getNeck().getEffect().add(Effect.AMZI);
        state.getBuffs().getBuffSet().add(BuffId.BERSERKERSFURY);
        state.getSkills().setMaxHp(12_595);
        state.getSkills().setCurrentHp(life);

        List<HitResult> hits = calculate(AbilityId.MELEEAUTO, state);

        assertEquals(List.of(hit), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read on a developer world on 2026-12-30: level 120, a Drygore mace and Berserk, no perks, potions or prayers. Greater
     * Barge gains damage for every tick since the last attack, up to 10.
     */
    @ParameterizedTest(name = "{0} ticks: {1}")
    @CsvSource({"0, 1557", "10, 2595"})
    void greaterBargeWithBerserk(int ticksSinceLastAttack, int hit) {
        CalculationContext state = maceAndBerserkState();
        state.getBuffs().getBuffStacks().put(BuffId.TIMESINCELASTATTACK, ticksSinceLastAttack);

        List<HitResult> hits = calculate(AbilityId.GREATERBARGE, state);

        assertEquals(List.of(hit), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Same setup with Malevolence. The game multiplies the boosts together and rounds once: rounding after each boost would
     * give 2556, in either order.
     */
    @Test
    void basicAttackWithBerserkAndMalevolence() {
        CalculationContext state = maceAndBerserkState();
        state.getPrayer().getSelected().add(Prayer.MALEVOLENCE);

        List<HitResult> hits = calculate(AbilityId.MELEEAUTO, state);

        assertEquals(List.of(2557), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read on a developer world on 2026-12-31: level 120, a Masterwork 2h sword and Berserk, no other gear, perks, potions
     * or prayers, in max hit mode. The hit cap comes after Vulnerability, or the second hit would be 31,663.
     */
    @ParameterizedTest(name = "Vulnerability {0}: {1}")
    @CsvSource({"false, 28785", "true, 30000"})
    void theHitCapComesAfterVulnerability(boolean vulnerability, int hit) {
        CalculationContext state = maceAndBerserkState();
        state.getEquipment().getMainhand().setSlot(Slots.TWOHANDED);
        state.getEquipment().getMainhand().setDamageTier(100);
        if (vulnerability) state.getBuffs().getBuffSet().add(BuffId.VULNED);

        List<HitResult> hits = calculate(AbilityId.OVERPOWER, state);

        assertEquals(List.of(hit), hits.stream().map(HitResult::getHitMaxCrit).toList());
    }

    /**
     * Read in game on 2026-12-31: Malachi's tooth and claw with Shard of Genesis, Ruby bakriminel bolts (e), Nightblood
     * ring, Precise 6, Eruptive 2, no other gear, potions or prayers. The dummy started at full life. The proc was on the
     * fourth hit, so ruby reads the target's life when the ability is cast. Precise also counts ruby's damage: that would
     * push the minimum past the maximum of 10,493, so the game stops it one below.
     */
    @Test
    void preciseCountsRubysDamage() {
        List<HitResult> ordinary = calculate(AbilityId.DEADSHOT, malachiAndRubyState(0));
        List<HitResult> triggered = calculate(AbilityId.DEADSHOT, malachiAndRubyState(100));

        assertEquals(2322, ordinary.getFirst().getHitMinNonCrit());
        assertEquals(10_492, triggered.get(3).getHitMinNonCrit());
    }

    /**
     * Read on the live game on 2026-12-30, because the developer world didn't have the bolt update of 2026-12-14 yet.
     * Main-hand Blightbound crossbow, master ranged cape and Nightblood ring, no relevant perks. The game showed 1266
     * ability damage, or 1318 with an elder overload. The dummy was at full life for ruby, and weak to magic for pearl.
     */
    @ParameterizedTest(name = "{2} on {1}, {3}: {4} becomes {5}")
    @CsvSource({
            "1318, RAPIDFIRE, DRAGONSTONEE, , 988, 988 1976",
            "1266, RAPIDFIRE, DRAGONSTONEE, DEATHSWIFTNESS, 1423, 1423 1898",
            "1318, RANGEDAUTO, RUBYE, , 1186, 6458",
            "1266, RAPIDFIRE, DIAMONDE, , 949, 2135",
            "1266, RAPIDFIRE, DIAMONDE, DEATHSWIFTNESS, 1423, 3202",
            "1266, RAPIDFIRE, ONYXE, , 949, 1423",
            "1266, RAPIDFIRE, ONYXE, DEATHSWIFTNESS, 1423, 2134",
            "1266, RAPIDFIRE, SAPPHIREE, , 949, 1423",
            "1266, RAPIDFIRE, PEARLE, , 949, 2135",
            "1266, RAPIDFIRE, OPALE, , 949, 1518"
    })
    void enchantedBoltMinimumHits(int abilityDamage, AbilityId ability, Effect bolts, BuffId buff, int ordinaryHit,
                                  String triggeredHits) {
        List<HitResult> ordinary = calculate(ability, boltState(bolts, 0, buff), abilityDamage);
        List<HitResult> triggered = calculate(ability, boltState(bolts, 100, buff), abilityDamage);

        assertEquals(ordinaryHit, ordinary.getFirst().getHitMinNonCrit());
        List<Integer> expected = Arrays.stream(triggeredHits.split(" ")).map(Integer::valueOf).toList();
        assertEquals(expected, triggered.stream().limit(expected.size()).map(HitResult::getHitMinNonCrit).toList());
    }

    /** Same setup. Only the dragonfire hit was read. */
    @Test
    void vulnerabilityBoostsTheDragonfireHit() {
        List<HitResult> hits = calculate(AbilityId.RAPIDFIRE, boltState(Effect.DRAGONSTONEE, 100, BuffId.VULNED), 1266);

        assertEquals(2087, hits.get(1).getHitMinNonCrit());
    }

    /** Same setup, with a normal scrimshaw of cruelty. It boosts the shot but not the dragonfire hit. */
    @Test
    void crueltyScrimshawDoesNotBoostTheDragonfireHit() {
        CalculationContext state = boltState(Effect.DRAGONSTONEE, 100, null);
        state.getEquipment().getPocket().getEffect().add(Effect.CRUELTYSCRIM);

        List<HitResult> hits = calculate(AbilityId.RAPIDFIRE, state, 1266);

        assertEquals(996, hits.get(0).getHitMinNonCrit());
        assertEquals(1898, hits.get(1).getHitMinNonCrit());
    }

    /**
     * Same setup, in max hit mode. The dragonfire hit is twice the shot before its critical strike. Diamond was read
     * with Death's Swiftness, and shows that the fixed and variable parts of damage are boosted separately.
     */
    @Test
    void enchantedBoltMaximumHits() {
        List<HitResult> dragonstone = calculate(AbilityId.RAPIDFIRE, boltState(Effect.DRAGONSTONEE, 100, null), 1266);
        List<HitResult> opal = calculate(AbilityId.RAPIDFIRE, boltState(Effect.OPALE, 100, null), 1266);
        List<HitResult> diamond = calculate(
                AbilityId.RAPIDFIRE, boltState(Effect.DIAMONDE, 100, BuffId.DEATHSWIFTNESS), 1266);

        assertEquals(1612, dragonstone.get(0).getHitMaxCrit());
        assertEquals(2150, dragonstone.get(1).getHitMaxCrit());
        assertEquals(2655, opal.getFirst().getHitMaxCrit());
        assertEquals(5439, diamond.getFirst().getHitMaxCrit());
    }

    /**
     * Read on a developer world on 2026-12-30: level 120, a Fractured Staff of Armadyl with Shard of Genesis, Exsanguinate
     * and 12 Blood Tithe stacks, no other gear, perks, potions or prayers. Without the stacks they would be 519 and 1731.
     */
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"COMBUST, 581", "MAGICAUTO, 1938"})
    void bloodTitheMinimumHits(AbilityId ability, int hit) {
        List<HitResult> hits = calculate(ability, staffAndBloodTitheState());

        assertEquals(hit, hits.getFirst().getHitMinNonCrit());
    }

    /** Same setup, during Instability. With Blood Tithe the surge would be 1507. */
    @Test
    void bloodTitheDoesNotBoostLightningSurges() {
        CalculationContext state = staffAndBloodTitheState();
        state.getBuffs().getBuffSet().add(BuffId.INSTABILITY);

        List<HitResult> hits = calculate(AbilityId.MAGICAUTO, state);

        assertEquals(1938, hits.get(0).getHitMinNonCrit());
        // Only a critical strike sets off a surge, so the lowest surge is in the critical strike values
        assertEquals(1346, hits.get(1).getHitMinCrit());
    }

    /**
     * Same setup without Instability, at 7,000 of 12,595 life points for Berserker's Fury's 2.5%. In game an attack only
     * gets the stacks from before it, so the first one has none. Blood Tithe and Berserker's Fury each round down.
     */
    @ParameterizedTest(name = "{0} Blood Tithe stacks: {1}")
    @CsvSource({"0, 1774", "1, 1791", "2, 1809", "3, 1826", "4, 1845"})
    void berserkersFuryMinimumHits(int bloodTitheStacks, int hit) {
        CalculationContext state = staffAndBloodTitheState();
        state.getBuffs().getBuffStacks().put(BuffId.TITHESTACKS, bloodTitheStacks);
        state.getBuffs().getBuffSet().add(BuffId.BERSERKERSFURY);
        state.getSkills().setMaxHp(12_595);
        state.getSkills().setCurrentHp(7_000);

        List<HitResult> hits = calculate(AbilityId.MAGICAUTO, state);

        assertEquals(List.of(hit), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read on a developer world on 2026-12-30: level 120, a Seismic wand and Ice Barrage, no other gear, perks, potions or
     * prayers, 1187 ability damage, in max hit mode. Smoke Cloud's 15% is added to the usual 50%. If they multiplied, it
     * would be 2250.
     */
    @Test
    void smokeCloudIsAddedToCriticalStrikeDamage() {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot wand = state.getEquipment().getMainhand();
        wand.setClazz(CombatStyles.MAGIC);
        wand.setSlot(Slots.MAINHAND);
        wand.setDamageTier(90);
        state.getBuffs().getBuffSet().add(BuffId.SMOKECLOUDED);

        List<HitResult> hits = calculate(AbilityId.MAGICAUTO, state);

        assertEquals(List.of(2153), hits.stream().map(HitResult::getHitMaxCrit).toList());
    }

    /**
     * Read on a developer world on 2026-12-30: level 120, Ascension crossbow and bolts, Caroming 4 and Death's Swiftness, no
     * other gear, potions or prayers. Only the first hit was read. It would be 1618 if Death's Swiftness boosted Caroming.
     */
    @Test
    void deathsSwiftnessDoesNotBoostCaroming() {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot crossbow = state.getEquipment().getMainhand();
        crossbow.setClazz(CombatStyles.RANGED);
        crossbow.setSlot(Slots.MAINHAND);
        crossbow.setDamageTier(90);
        state.getEquipment().getAmmo().setDamageTier(90);
        state.getPerks().getPerk().put(Perks.CAROMING, 4);
        state.getBuffs().getBuffSet().add(BuffId.DEATHSWIFTNESS);

        List<HitResult> hits = calculate(AbilityId.GREATERRICOCHET, state);

        assertEquals(1524, hits.getFirst().getHitMinNonCrit());
    }

    /**
     * Read on a developer world on 2026-12-30: level 120, a Bow of the Last Guardian with Shard of Genesis, Elder rune
     * arrows, no other gear, perks, potions or prayers, 1852 ability damage. Each hit was cast at 7 stacks and set off
     * Perfect Equilibrium. Its 12% ability damage and 33% of the hit each round down: together the first would be 772.
     * Boosts apply to the hit and then to the proc again. The life points for Berserker's Fury weren't noted, but only its
     * 1% step, 81% to 91% life, gives these numbers.
     */
    @ParameterizedTest(name = "{0} with {1} at {2}% life: {3}")
    @CsvSource({
            "RANGEDAUTO, '', 100, 771",
            "RANGEDAUTO, BERSERKERSFURY, 85, 784",
            "RANGEDAUTO, DEATHSWIFTNESS GALES, 100, 2122",
            "RANGEDAUTO, DEATHSWIFTNESS GALES BERSERKERSFURY, 85, 2158",
            "SHADOWTENDRILS, '', 100, 1444"
    })
    void perfectEquilibriumMinimumHits(AbilityId ability, String buffs, int life, int hit) {
        CalculationContext state = lastGuardianState();
        for (String buff : buffs.split(" ")) if (!buff.isEmpty()) state.getBuffs().getBuffSet().add(BuffId.valueOf(buff));
        state.getSkills().setCurrentHp(state.getSkills().getMaxHp() * life / 100);

        HitResult proc = calculate(ability, state).get(1);

        assertEquals(hit, proc.getHitMinNonCrit());
    }

    /** Same setup. The basic attack's proc was also read as a critical strike, and Shadow Tendrils' proc without one. */
    @Test
    void perfectEquilibriumHasItsOwnCriticalStrike() {
        HitResult basicAttackProc = calculate(AbilityId.RANGEDAUTO, lastGuardianState()).get(1);
        HitResult shadowTendrilsProc = calculate(AbilityId.SHADOWTENDRILS, lastGuardianState()).get(1);

        assertEquals(1156, basicAttackProc.getHitMinCrit());
        assertNotEquals(shadowTendrilsProc.getHitMinCrit(), shadowTendrilsProc.getHitMinDamage());
    }

    /** Same setup, in max hit mode, where every hit that can be a critical strike is one. */
    @Test
    void perfectEquilibriumMaximumHit() {
        HitResult proc = calculate(AbilityId.RANGEDAUTO, lastGuardianState()).get(1);

        assertEquals(1572, proc.getHitMaxCrit());
    }

    /** Same setup, in min hit mode, without the special attack's buff. It was read at 3 stacks. */
    @Test
    void balanceByForceTriggersPerfectEquilibriumItself() {
        CalculationContext state = lastGuardianState();
        state.getBuffs().getBuffStacks().put(BuffId.PERFECTEQUILIBRIUMSTACKS, 3);

        HitResult proc = calculate(AbilityId.BALANCEBYFORCE, state).get(1);

        assertEquals(1658, proc.getHitMinNonCrit());
    }

    /**
     * Read in game on 2026-12-30: level 120, a Seren godbow with Precise 6 and Eruptive 4, Death's Swiftness, no other gear,
     * potions or prayers, in min and max hit mode. The ability damage of 1844 was read earlier with the same bow. Only the
     * first arrow hits a dummy, so this doesn't check how many arrows land.
     */
    @Test
    void crystalRainFirstArrow() {
        List<HitResult> hits = calculate(AbilityId.CRYSTALRAIN, serenGodbowState(), 1844);

        assertEquals(1, hits.size());
        assertEquals(3843, hits.getFirst().getHitMinNonCrit());
        assertEquals(6430, hits.getFirst().getHitMaxCrit());
    }

    /** Same setup, with Vulnerability from a vulnerability bomb. */
    @Test
    void crystalRainFirstArrowWithVulnerability() {
        CalculationContext state = serenGodbowState();
        state.getBuffs().getBuffSet().add(BuffId.VULNED);

        List<HitResult> hits = calculate(AbilityId.CRYSTALRAIN, state, 1844);

        assertEquals(4227, hits.getFirst().getHitMinNonCrit());
        assertEquals(7073, hits.getFirst().getHitMaxCrit());
    }

    private static CalculationContext serenGodbowState() {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot bow = state.getEquipment().getMainhand();
        bow.setTitle("Seren godbow");
        bow.setClazz(CombatStyles.RANGED);
        bow.setSlot(Slots.TWOHANDED);
        state.getPerks().getPerk().put(Perks.PRECISE, 6);
        state.getBuffs().getBuffSet().add(BuffId.DEATHSWIFTNESS);
        return state;
    }

    /**
     * Read in game on 2026-12-30: level 120, Omni guard and Soulbound lantern with Shard of Genesis, Precise 6 and
     * Eruptive 2, 1942 ability damage, on a dummy with Vulnerability. The damage over time is a quarter of the first hit
     * before Vulnerability, which then boosts each hit. If Vulnerability counted twice, they would be 878 and 1453.
     */
    @Test
    void bloatWithVulnerability() {
        CalculationContext state = BaseCombatState.baseState();
        state.getEquipment().getMainhand().setClazz(CombatStyles.NECROMANCY);
        state.getEquipment().getMainhand().setSlot(Slots.MAINHAND);
        state.getPerks().getPerk().put(Perks.PRECISE, 6);
        state.getBuffs().getBuffSet().add(BuffId.VULNED);

        List<HitResult> hits = calculate(AbilityId.BLOAT, state, 1942);

        assertEquals(11, hits.size());
        assertEquals(3199, hits.getFirst().getHitMinNonCrit());
        assertEquals(5284, hits.getFirst().getHitMaxCrit());
        for (HitResult hit : hits.subList(1, 11)) {
            assertEquals(799, hit.getHitMinNonCrit());
            assertEquals(1321, hit.getHitMaxCrit());
        }
    }

    /**
     * Read in game on 2026-12-31: same gear, a Haunted dummy without Vulnerability, and a Death Spark basic attack in max
     * hit mode. Death Spark doubles the attack's 90% to 110% before the fixed and variable parts are rounded down, and
     * Haunted's cap of 388 comes last. It would be 6792 if the critical strike were doubled, and 7044 if Haunted were too.
     */
    @Test
    void deathSparkDoublesTheAbilityBeforeHaunted() {
        CalculationContext state = hauntedState();
        state.getBuffs().getBuffStacks().put(BuffId.DEATHSPARK, 5);

        List<HitResult> hits = calculate(AbilityId.NECROMANCYAUTO, state, 1942);

        assertEquals(List.of(6794), hits.stream().map(HitResult::getHitMaxCrit).toList());
    }

    /**
     * Same setup in min hit mode, with Living Death instead of Death Spark. Its 50% works the same way. It would be 9116 if
     * the finished hit were raised by 50%, and 9310 if Haunted were too.
     */
    @Test
    void livingDeathRaisesFingerOfDeathBeforeHaunted() {
        CalculationContext state = hauntedState();
        state.getBuffs().getBuffSet().add(BuffId.LIVINGDEATH);

        List<HitResult> hits = calculate(AbilityId.FINGEROFDEATH, state, 1942);

        assertEquals(List.of(9118), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read in game on 2026-12-31: Bow of the Last Guardian with Elder rune arrows and a normal scrimshaw of cruelty, no
     * perks, on a dummy with Vulnerability, 1852 ability damage. The boosts on the target each round down: multiplied
     * together first, they would give 1924.
     */
    @Test
    void boostsOnTheTargetEachRoundDown() {
        CalculationContext state = lastGuardianState();
        state.getBuffs().getBuffStacks().put(BuffId.PERFECTEQUILIBRIUMSTACKS, 0);
        state.getEquipment().getPocket().getEffect().add(Effect.CRUELTYSCRIM);
        state.getBuffs().getBuffSet().add(BuffId.VULNED);

        List<HitResult> hits = calculate(AbilityId.RANGEDAUTO, state);

        assertEquals(List.of(1923), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * The same reading, one boost at a time. Without them the hit is 90% of 1852 ability damage, 1666. Vulnerability alone
     * makes that 1832, rounded down.
     */
    @Test
    void theBreakdownShowsEachBoostOnTheTarget() {
        CalculationContext state = bowState();
        state.getEquipment().getPocket().getEffect().add(Effect.CRUELTYSCRIM);
        state.getBuffs().getBuffSet().add(BuffId.VULNED);

        DamageBreakdown breakdown = breakdown(AbilityId.RANGEDAUTO, state);

        List<DamageRow> boosts = breakdown.rows().stream().filter(row -> row.stage() == DamageStage.TARGET_BOOSTS).toList();
        assertEquals(List.of(DamageModifier.VULNERABILITY_OR_CURSE, DamageModifier.SCRIMSHAW), boosts.stream().map(DamageRow::modifier).toList());
        assertEquals(1832 - 1666, boosts.getFirst().gain().nonCritMin());
        assertEquals(1923 - 1832, boosts.getLast().gain().nonCritMin());
        assertEquals(1923, breakdown.rows().stream().mapToInt(row -> row.gain().nonCritMin()).sum());
    }

    /**
     * One modifier per stage, where the wiki's <a href="https://runescape.wiki/w/Ability_damage">Ability damage</a> page lists
     * it. Split Soul and the dragonfire hit aren't listed: they are hits of their own, with their own stages. Each modifier adds
     * its percentage of the damage before it, in that stage only. The percentages are from the modifiers' own wiki pages.
     * Dragonstone bolts and the red stream were read in game: enchantedBoltMinimumHits, massacreInTelosStreams.
     */
    @ParameterizedTest(name = "{0}: {2}")
    @MethodSource("aModifierOfEachStage")
    void theBreakdownNamesTheStageOfEachModifier(CalculationContext state, AbilityId ability, DamageStage stage, double percent) {
        DamageBreakdown breakdown = breakdown(ability, state);

        assertEquals(Set.of(DamageStage.BASE, stage, DamageStage.CRITICAL_STRIKES), Set.copyOf(stages(breakdown)));
        List<DamageRow> rows = breakdown.rows();
        int before = rows.stream().takeWhile(row -> row.stage() != stage).mapToInt(row -> row.gain().nonCritMin()).sum();
        // Soul Split's healing rounds down before Split Soul deals four times as much
        assertEquals(before * percent / 100, gain(breakdown, stage).nonCritMin(), 4);
    }

    private static Stream<Arguments> aModifierOfEachStage() {
        CalculationContext scripture = bowState();
        scripture.getEquipment().getPocket().getEffect().add(Effect.AMASCUTBOOK);
        scripture.getBuffs().getBuffStacks().put(BuffId.BOOKUPTIME, 100);
        CalculationContext lowTarget = maceAndBerserkState();
        lowTarget.getBuffs().getBuffSet().remove(BuffId.BERSERK);
        lowTarget.getTarget().setCurrentHp(lowTarget.getTarget().getMaxHp() * 49 / 100);
        CalculationContext fulArrows = bowState();
        fulArrows.getEquipment().getMainhand().setStyle(WeaponStyle.ARROW);
        fulArrows.getEquipment().getAmmo().getEffect().add(Effect.FULARROWS);
        CalculationContext rubyAurora = bowState();
        rubyAurora.getBuffs().getBuffStacks().put(BuffId.RUBYAURORA, 3);
        CalculationContext deathsSwiftness = bowState();
        deathsSwiftness.getBuffs().getBuffSet().add(BuffId.DEATHSWIFTNESS);
        CalculationContext berserkersFury = bowState();
        berserkersFury.getBuffs().getBuffSet().add(BuffId.BERSERKERSFURY);
        berserkersFury.getSkills().setCurrentHp(1);
        CalculationContext splitSoul = splitSoulState();
        splitSoul.getPerks().getPerk().clear();
        CalculationContext redStream = bowState();
        redStream.getBuffs().getBuffSet().add(BuffId.TELOSREDSTREAM);

        return Stream.of(
                arguments(named("Scripture of Amascut", scripture), AbilityId.RANGEDAUTO, DamageStage.INVISIBLE, 10),
                arguments(named("Punish below half life", lowTarget), AbilityId.PUNISH, DamageStage.ABILITY_SPECIFIC, 150),
                arguments(named("Ful arrows", fulArrows), AbilityId.RANGEDAUTO, DamageStage.AMMUNITION, 15),
                arguments(named("Ruby Aurora", rubyAurora), AbilityId.RANGEDAUTO, DamageStage.ADDITIVE, 3),
                arguments(named("Death's Swiftness", deathsSwiftness), AbilityId.RANGEDAUTO, DamageStage.MULTIPLICATIVE, 50),
                arguments(named("Berserker's Fury", berserkersFury), AbilityId.RANGEDAUTO, DamageStage.CORE, 5.5),
                arguments(named("Split Soul", splitSoul), AbilityId.NECROMANCYAUTO, DamageStage.SPLIT_SOUL, 40),
                arguments(named("Telos's red stream", redStream), AbilityId.RANGEDAUTO, DamageStage.LATER_TARGET_BOOSTS, 30),
                arguments(named("Dragonstone bolts", boltState(Effect.DRAGONSTONEE, 100, null)), AbilityId.RANGEDAUTO,
                        DamageStage.DRAGONFIRE, 200));
    }

    /** The proc of 771 read in game, see perfectEquilibriumMinimumHits. */
    @Test
    void theBreakdownShowsPerfectEquilibrium() {
        DamageBreakdown breakdown = breakdown(AbilityId.RANGEDAUTO, lastGuardianState());

        assertEquals(771, gain(breakdown, DamageStage.PERFECT_EQUILIBRIUM).nonCritMin());
    }

    /** Half of 1% ability damage for each of Snapshot's two hits, as the wiki says, and only in its own row. */
    @Test
    void theBreakdownShowsSplinters() {
        CalculationContext state = bowState();
        state.getEquipment().getMainhand().setStyle(WeaponStyle.ARROW);
        state.getEquipment().getAmmo().getEffect().add(Effect.SPLINTERING);

        DamageBreakdown breakdown = breakdown(AbilityId.SNAPSHOT, state);

        assertEquals(List.of(DamageStage.BASE, DamageStage.CRITICAL_STRIKES, DamageStage.SPLINTERING), stages(breakdown));
        assertEquals(0.01 * breakdown.abilityDamage(), gain(breakdown, DamageStage.SPLINTERING).nonCritMin(), 1);
    }

    /** Ruby bolts that trigger one time in ten add a tenth of what they add when they always do. */
    @Test
    void theBreakdownCountsBoltsForTheirChance() {
        DamageBreakdown sometimes = breakdown(AbilityId.RANGEDAUTO, boltState(Effect.RUBYE, 10, null));
        DamageBreakdown always = breakdown(AbilityId.RANGEDAUTO, boltState(Effect.RUBYE, 100, null));

        assertEquals(0.1 * gain(always, DamageStage.AMMUNITION).nonCritAvg(),
                gain(sometimes, DamageStage.AMMUNITION).nonCritAvg(), 1);
    }

    /** The ability's own damage doesn't depend on the bolt, and Precise lifts the average by half of the minimum either way. */
    @Test
    void theBreakdownTreatsEveryBoltOutcomeTheSame() {
        CalculationContext state = boltState(Effect.RUBYE, 50, null);
        state.getPerks().setPerk(Map.of(Perks.PRECISE, 6));

        DamageBreakdown breakdown = breakdown(AbilityId.RANGEDAUTO, state);

        DamageBreakdown always = breakdown(AbilityId.RANGEDAUTO, boltState(Effect.RUBYE, 100, null));
        assertEquals(gain(always, DamageStage.BASE), gain(breakdown, DamageStage.BASE));
        DamageFigures precise = gain(breakdown, DamageStage.PRECISE);
        assertEquals(precise.nonCritMin() / 2.0, precise.nonCritAvg(), 1);
    }

    /** Critical strikes add nothing to the damage without them, also where averages round down more than once. */
    @Test
    void theBreakdownHasNoRoundingInTheCriticalStrikes() {
        CalculationContext state = bowState();
        state.getBuffs().getBuffSet().add(BuffId.BERSERKERSFURY);
        state.getSkills().setCurrentHp(state.getSkills().getMaxHp() * 31 / 100);

        assertEquals(0, gain(breakdown(AbilityId.RAPIDFIRE, state), DamageStage.CRITICAL_STRIKES).nonCritAvg());
    }

    /** Only the hit chance changes a conjure's damage here, so no later stage has a row, not even for rounding. */
    @Test
    void theBreakdownOfAConjureHasNoOtherRows() {
        CalculationContext state = hauntedState();
        state.getBuffs().getBuffSet().remove(BuffId.HAUNTED);
        state.getPerks().getPerk().clear();
        state.getTarget().setDefence(80);
        state.getTarget().setArmour(2000);
        state.getTarget().setAffinity(40);

        DamageBreakdown breakdown = breakdown(AbilityId.COMMANDSKELETONWARRIOR, state);

        assertEquals(List.of(DamageStage.BASE, DamageStage.HIT_CHANCE), stages(breakdown));
    }

    /** In the Death Spark reading above, Haunted adds its cap: 388 with 1942 ability damage, so 20% of it. */
    @Test
    void theBreakdownShowsHauntedsCap() {
        CalculationContext state = hauntedState();
        state.getBuffs().getBuffStacks().put(BuffId.DEATHSPARK, 5);

        DamageBreakdown breakdown = breakdown(AbilityId.NECROMANCYAUTO, state);

        assertEquals((int) (0.2 * breakdown.abilityDamage()), gain(breakdown, DamageStage.TARGET_BOOSTS).critMax());
    }

    /** Precise raises the minimum by 1.5% of the maximum per rank, as the wiki says, so the average rises by half of that. */
    @Test
    void theBreakdownShowsPrecise() {
        CalculationContext state = bowState();
        state.getPerks().setPerk(Map.of(Perks.PRECISE, 6));

        DamageBreakdown breakdown = breakdown(AbilityId.RANGEDAUTO, state);

        double added = 0.09 * gain(breakdown, DamageStage.BASE).nonCritMax();
        DamageFigures precise = gain(breakdown, DamageStage.PRECISE);
        assertEquals(added, precise.nonCritMin(), 1);
        assertEquals(0, precise.nonCritMax());
        assertEquals(added / 2, precise.nonCritAvg(), 1);
    }

    /** Bloat's bleeds are counted from the first row on, so Vulnerability adds its 10% to them too. Each hit rounds down. */
    @Test
    void theBreakdownCountsBloatsBleedsFromTheStart() {
        CalculationContext state = hauntedState();
        state.getBuffs().getBuffSet().remove(BuffId.HAUNTED);
        state.getBuffs().getBuffSet().add(BuffId.VULNED);

        DamageBreakdown breakdown = breakdown(AbilityId.BLOAT, state);

        int before = gain(breakdown, DamageStage.BASE).nonCritAvg() + gain(breakdown, DamageStage.PRECISE).nonCritAvg();
        assertEquals(0.1 * before, gain(breakdown, DamageStage.TARGET_BOOSTS).nonCritAvg(), 11);
    }

    /** Ruby bolts trigger on some hits only, and Split Soul and Haunted build on the damage before them. */
    @Test
    void theBreakdownAddsUpToTheDamage() {
        Map<AbilityId, Supplier<CalculationContext>> states = Map.of(
                AbilityId.RAPIDFIRE, () -> malachiAndRubyState(40),
                AbilityId.SNAPSHOT, TrainingDummyReadingTests::splitSoulState,
                AbilityId.FINGEROFDEATH, TrainingDummyReadingTests::hauntedState,
                AbilityId.OMNIPOWER, TrainingDummyReadingTests::staffAndBloodTitheState);

        states.forEach((ability, state) -> {
            DamageResult damage = new CalculationEngine().calculateAbilityDamageFromStart(requestFor(ability, state.get()));
            DamageBreakdown breakdown = breakdown(ability, state.get());

            DamageFigures left = DamageFigures.of(damage);
            for (DamageRow row : breakdown.rows()) left = left.minus(row.gain());
            assertEquals(DamageFigures.NONE, left, ability.name());
        });
    }

    /**
     * Same gear, without an amulet of souls or Essence of Finality. Vulnerability and Haunted each raise the hit that Split
     * Soul heals from, and then Split Soul too. It would be 824 if only the hit counted, and 849 if only Split Soul did.
     */
    @ParameterizedTest(name = "{0}: {1} and {2}")
    @CsvSource({", 1939, 772", "VULNED, 2132, 906", "HAUNTED, 2132, 906"})
    void vulnerabilityAndHauntedBoostSplitSoul(BuffId debuff, int hit, int splitSoul) {
        CalculationContext state = splitSoulState();
        if (debuff != null) state.getBuffs().getBuffSet().add(debuff);

        List<HitResult> hits = calculate(AbilityId.NECROMANCYAUTO, state, 1942);

        assertEquals(List.of(hit, splitSoul), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /** Same setup with both. Haunted's bonus isn't boosted by Vulnerability: Split Soul would be 1045 if it were. */
    @Test
    void vulnerabilityAndHauntedAreAddedTogetherOnSplitSoul() {
        CalculationContext state = splitSoulState();
        state.getBuffs().getBuffSet().add(BuffId.VULNED);
        state.getBuffs().getBuffSet().add(BuffId.HAUNTED);

        List<HitResult> hits = calculate(AbilityId.NECROMANCYAUTO, state, 1942);

        assertEquals(List.of(2325, 1036), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read in game on 2026-12-30: Bow of the Last Guardian with Elder rune arrows and a normal scrimshaw of cruelty, no
     * perks, amulet or Vulnerability. The scrimshaw raises the hit that Split Soul heals from, but not Split Soul itself,
     * which would be 730.
     */
    @Test
    void crueltyScrimshawDoesNotBoostSplitSoulItself() {
        CalculationContext state = lastGuardianState();
        state.getBuffs().getBuffStacks().put(BuffId.PERFECTEQUILIBRIUMSTACKS, 0);
        state.getEquipment().getPocket().getEffect().add(Effect.CRUELTYSCRIM);
        state.getBuffs().getBuffSet().add(BuffId.SPLITSOUL);

        List<HitResult> hits = calculate(AbilityId.RANGEDAUTO, state);

        assertEquals(List.of(1749, 696), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read on a developer world on 2026-12-30: level 120, Morrigan's javelin, no other gear, perks, potions or prayers.
     * Rend with gloves of passage boosts the bleed by 20%, even one that is already running. Only the bleed was read.
     */
    @ParameterizedTest(name = "after Rend: {0}: {1}")
    @CsvSource({"false, 321", "true, 385"})
    void glovesOfPassageBoostPhantomStrike(boolean afterRend, int bleed) {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot javelin = state.getEquipment().getMainhand();
        javelin.setClazz(CombatStyles.RANGED);
        javelin.setSlot(Slots.MAINHAND);
        javelin.setStyle(WeaponStyle.THROWN);
        javelin.setDamageTier(78);
        if (afterRend) {
            state.getBuffs().getBuffSet().add(BuffId.SMASH);
            state.getEquipment().getGloves().getEffect().add(Effect.GLOVESOFPASSAGE);
        }

        List<HitResult> hits = calculate(AbilityId.PHANTOMSTRIKE, state);

        assertEquals(6, hits.size());
        for (HitResult hit : hits.subList(1, 6)) assertEquals(bleed, hit.getHitMinNonCrit());
    }

    /**
     * Read on a developer world on 2026-12-31: level 120, Roar of Awakening and Ode to Deceit with Shard of Genesis, Air
     * Surge, no other gear, perks, potions or prayers, in min hit mode. One Combust from no stacks hit 674 nine times and
     * then 824. Each hit adds a stack before it deals damage, so the bonus starts at 10. It is 3 per stack plus the level.
     */
    @ParameterizedTest(name = "{0} stacks: {1}")
    @CsvSource({"1, 674", "9, 674", "10, 824"})
    void essenceCorruptionStartsAtTenStacks(int stacks, int hit) {
        List<HitResult> hits = calculate(AbilityId.COMBUST, essenceCorruptionState(stacks, true));

        assertEquals(hit, hits.getFirst().getHitMinNonCrit());
    }

    /**
     * Same setup, on a dummy with Vulnerability. The bonus isn't only for damage over time, or this would be 1904. It
     * comes after Vulnerability, or this would be 2069.
     */
    @Test
    void essenceCorruptionIsAddedAfterVulnerability() {
        CalculationContext state = essenceCorruptionState(10, true);
        state.getBuffs().getBuffSet().add(BuffId.VULNED);

        List<HitResult> hits = calculate(AbilityId.MAGICAUTO, state);

        assertEquals(List.of(2054), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /** Same setup, in max hit mode with 20 stacks. It would be about 3786 if the critical strike raised the bonus. */
    @Test
    void essenceCorruptionIsAddedAfterTheCriticalStrike() {
        CalculationContext state = essenceCorruptionState(20, true);
        state.getBuffs().getBuffSet().add(BuffId.VULNED);

        List<HitResult> hits = calculate(AbilityId.MAGICAUTO, state);

        assertEquals(List.of(3669), hits.stream().map(HitResult::getHitMaxCrit).toList());
    }

    /**
     * Same setup in min hit mode, without the Ode to Deceit or Vulnerability, after an elder overload. One weapon is
     * enough, or this would be 1201. The boosted level of 145 counts, or this would be 1351.
     */
    @Test
    void essenceCorruptionNeedsOneWeaponAndUsesTheBoostedLevel() {
        CalculationContext state = essenceCorruptionState(10, false);
        state.getBuffs().setPotionBuffs(PlayerBuffFactory.addElderOverload(new ArrayList<>()));

        List<HitResult> hits = calculate(AbilityId.MAGICAUTO, state);

        assertEquals(List.of(1376), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    private static CalculationContext essenceCorruptionState(int stacks, boolean withOde) {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot roar = state.getEquipment().getMainhand();
        roar.setTitle("Roar of Awakening");
        roar.setSlot(Slots.MAINHAND);
        EquipmentSlot ode = state.getEquipment().getOffhand();
        for (EquipmentSlot weapon : withOde ? List.of(roar, ode) : List.of(roar)) {
            weapon.setClazz(CombatStyles.MAGIC);
            weapon.setDamageTier(95);
            weapon.getEffect().add(Effect.SHARDABLE);
            weapon.getEffect().add(Effect.SONGOFDESTRUCTION);
        }
        if (withOde) {
            ode.setId(1L);
            ode.setTitle("Ode to Deceit");
        }
        state.getBuffs().getBuffStacks().put(BuffId.ESSENCECORRUPTIONSTACKS, stacks);
        return state;
    }

    private static CalculationContext hauntedState() {
        CalculationContext state = BaseCombatState.baseState();
        state.getEquipment().getMainhand().setClazz(CombatStyles.NECROMANCY);
        state.getEquipment().getMainhand().setSlot(Slots.MAINHAND);
        state.getPerks().getPerk().put(Perks.PRECISE, 6);
        state.getBuffs().getBuffSet().add(BuffId.HAUNTED);
        return state;
    }

    private static CalculationContext splitSoulState() {
        CalculationContext state = BaseCombatState.baseState();
        state.getEquipment().getMainhand().setClazz(CombatStyles.NECROMANCY);
        state.getEquipment().getMainhand().setSlot(Slots.MAINHAND);
        state.getPerks().getPerk().put(Perks.PRECISE, 6);
        state.getBuffs().getBuffSet().add(BuffId.SPLITSOUL);
        return state;
    }

    /**
     * Read on a developer world on 2026-12-31, on Telos instead of a dummy: level 120, a Masterwork 2h sword and Reaper Crew,
     * no other gear, perks, potions or prayers, 74% hit chance. These are the hits after Massacre's first one, which always
     * deal the same. Telos standing in the red stream didn't change them.
     */
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({", 1423", "TELOSREDSTREAM, 1849", "TELOSBLACKSTREAM, 996", "TELOSINBLACKSTREAM, 1138"})
    void massacreInTelosStreams(BuffId stream, int hit) {
        CalculationContext state = telosState();
        if (stream != null) state.getBuffs().getBuffSet().add(stream);

        List<HitResult> hits = calculate(AbilityId.MASSACRE, state);

        assertEquals(Collections.nCopies(6, hit), hits.stream().skip(1).map(HitResult::getHitMinNonCrit).toList());
        assertEquals(Collections.nCopies(6, hit), hits.stream().skip(1).map(HitResult::getHitMaxNonCrit).toList());
    }

    private static CalculationContext lastGuardianState() {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot bow = state.getEquipment().getMainhand();
        bow.setTitle("Bow of the Last Guardian");
        bow.setClazz(CombatStyles.RANGED);
        bow.setSlot(Slots.TWOHANDED);
        bow.setDamageTier(95);
        bow.getEffect().add(Effect.SHARDABLE);
        state.getEquipment().getAmmo().setDamageTier(90);
        state.getBuffs().getBuffStacks().put(BuffId.PERFECTEQUILIBRIUMSTACKS, 7);
        return state;
    }

    private static CalculationContext bowState() {
        CalculationContext state = lastGuardianState();
        state.getBuffs().getBuffStacks().put(BuffId.PERFECTEQUILIBRIUMSTACKS, 0);
        return state;
    }

    private static CalculationContext staffAndBloodTitheState() {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot staff = state.getEquipment().getMainhand();
        staff.setClazz(CombatStyles.MAGIC);
        staff.setSlot(Slots.TWOHANDED);
        staff.setDamageTier(95);
        staff.getEffect().add(Effect.SHARDABLE);
        staff.getEffect().add(Effect.FSOA);
        state.getBuffs().getBuffStacks().put(BuffId.TITHESTACKS, 12);
        return state;
    }

    private static CalculationContext maceAndBerserkState() {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot mace = state.getEquipment().getMainhand();
        mace.setClazz(CombatStyles.MELEE);
        mace.setSlot(Slots.MAINHAND);
        mace.setDamageTier(90);
        state.getBuffs().getBuffSet().add(BuffId.BERSERK);
        return state;
    }

    private static CalculationContext telosState() {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot sword = state.getEquipment().getMainhand();
        sword.setClazz(CombatStyles.MELEE);
        sword.setSlot(Slots.TWOHANDED);
        sword.setDamageTier(100);
        sword.setAccuracyTier(100);
        state.getBuffs().getBuffSet().add(BuffId.REAPERSCREW);
        state.getTarget().setDefence(80);
        state.getTarget().setArmour(1924);
        state.getTarget().setAffinity(40);
        return state;
    }

    private static CalculationContext malachiAndRubyState(int triggerChance) {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot tooth = state.getEquipment().getMainhand();
        tooth.setClazz(CombatStyles.RANGED);
        tooth.setStyle(WeaponStyle.BOLT);
        tooth.setSlot(Slots.MAINHAND);
        tooth.setDamageTier(95);
        tooth.getEffect().add(Effect.SHARDABLE);
        EquipmentSlot claw = state.getEquipment().getOffhand();
        claw.setId(1L);
        claw.setClazz(CombatStyles.RANGED);
        claw.setDamageTier(95);
        claw.getEffect().add(Effect.SHARDABLE);
        state.getEquipment().getRing().setRanged(37.5);
        state.getEquipment().getAmmo().setDamageTier(100);
        state.getEquipment().getAmmo().getEffect().add(Effect.RUBYE);
        state.getPerks().getPerk().put(Perks.PRECISE, 6);
        state.getPerks().getPerk().put(Perks.ERUPTIVE, 2);
        state.getBuffs().getBuffStacks().put(BuffId.BOLTPROCCHANCE, triggerChance);
        return state;
    }

    private static CalculationContext boltState(Effect bolts, int triggerChance, BuffId buff) {
        CalculationContext state = BaseCombatState.baseState();
        state.getEquipment().getMainhand().setClazz(CombatStyles.RANGED);
        state.getEquipment().getMainhand().setSlot(Slots.MAINHAND);
        state.getEquipment().getMainhand().setStyle(WeaponStyle.BOLT);
        state.getEquipment().getAmmo().getEffect().add(bolts);
        state.getBuffs().getBuffStacks().put(BuffId.BOLTPROCCHANCE, triggerChance);
        if (buff != null) state.getBuffs().getBuffSet().add(buff);
        if (bolts == Effect.PEARLE) state.getTarget().setWeakness(CombatStyles.MAGIC);
        return state;
    }

    private static List<HitResult> calculate(AbilityId ability, CalculationContext state) {
        return new CalculationEngine().calculateAbilityDamageFromStart(requestFor(ability, state)).getHit();
    }

    static DamageBreakdown breakdown(AbilityId ability, CalculationContext state) {
        return new CalculationEngine().calculateBreakdown(requestFor(ability, state));
    }

    private static DamageFigures gain(DamageBreakdown breakdown, DamageStage stage) {
        return breakdown.rows().stream().filter(row -> row.stage() == stage).findFirst().orElseThrow().gain();
    }

    private static List<DamageStage> stages(DamageBreakdown breakdown) {
        return breakdown.rows().stream().map(DamageRow::stage).toList();
    }

    /** Starts from the ability damage shown in game instead of working it out from the equipment. */
    private static List<HitResult> calculate(AbilityId ability, CalculationContext state, int abilityDamage) {
        DamageRequest request = requestFor(ability, state);
        request.setBaseAbilityDamage(abilityDamage);
        return new CalculationEngine().calculateAbilityDamageFromBaseAbilityDamage(request).getHit();
    }

    private static DamageRequest requestFor(AbilityId ability, CalculationContext state) {
        DamageRequest request = new DamageRequest();
        request.setAbilityId(ability);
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
        return request;
    }
}
