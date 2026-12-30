package com.rotdb.calculation;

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
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

    private static CalculationContext maceAndBerserkState() {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot mace = state.getEquipment().getMainhand();
        mace.setClazz(CombatStyles.MELEE);
        mace.setSlot(Slots.MAINHAND);
        mace.setDamageTier(90);
        state.getBuffs().getBuffSet().add(BuffId.BERSERK);
        return state;
    }

    private static CalculationContext boltState(Effect bolts, int triggerChance, BuffId buff) {
        CalculationContext state = BaseCombatState.baseState();
        state.getEquipment().getMainhand().setClazz(CombatStyles.RANGED);
        state.getEquipment().getMainhand().setSlot(Slots.MAINHAND);
        state.getEquipment().getAmmo().getEffect().add(bolts);
        state.getBuffs().getBuffStacks().put(BuffId.BOLTPROCCHANCE, triggerChance);
        if (buff != null) state.getBuffs().getBuffSet().add(buff);
        if (bolts == Effect.PEARLE) state.getTarget().setWeakness(CombatStyles.MAGIC);
        return state;
    }

    private static List<HitResult> calculate(AbilityId ability, CalculationContext state) {
        return new CalculationEngine().calculateAbilityDamageFromStart(requestFor(ability, state)).getHit();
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
