package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.HitResult;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.shared.combat.domain.model.enums.Perks;
import com.rotdb.shared.combat.domain.model.enums.Slots;
import com.rotdb.shared.combat.domain.model.enums.TargetTags;
import com.rotdb.shared.combat.domain.model.enums.WeaponStyle;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks the damage of Split Soul, which deals four times what Soul Split would have healed.
 * <p>
 * Soul Split heals 10% of the first 2000 damage of a hit, 5% of the next 2000 and 1.25% of the rest.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30). {@link TrainingDummyReadingTests} has the in-game
 * readings, which confirm how Vulnerability counts:
 * <a href="https://runescape.wiki/w/Split_Soul">Split Soul</a>, <a href="https://runescape.wiki/w/Soul_Split">Soul
 * Split</a> and <a href="https://runescape.wiki/w/Calculator:Combat/Split_Soul">its calculator</a>.
 */
class SplitSoulInjectorTests {
    /** Healing rounds down before it is multiplied by four. */
    private static final int ROUNDING = 4;

    /** The wiki's example for Soul Split is a hit of 6000, which heals 325. */
    @ParameterizedTest(name = "a hit of {0}: {1}")
    @CsvSource({"1000, 400", "2000, 800", "3000, 1000", "4000, 1200", "6000, 1300", "20000, 2000"})
    void dealsFourTimesTheHealing(int hit, int expected) {
        List<HitResult> hits = calculate(basicAttack(hit));

        assertEquals(List.of(hit, expected), hits.stream().map(HitResult::getHitMinNonCrit).toList());
        assertEquals(HitType.SPLITSOUL, hits.get(1).getHitType());
    }

    /** The amulets have a 50% chance to heal 25% to 50% more, which is 18.75% on average. */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"Amulet of souls", "Essence of Finality amulet"})
    void amuletsRaiseTheHealing(String amulet) {
        HitResult plain = calculate(basicAttack(1000)).get(1);
        DamageRequest request = basicAttack(1000);
        request.getEquipment().getNeck().setTitle(amulet);
        HitResult boosted = calculate(request).get(1);

        assertEquals(plain.getHitMinNonCrit(), boosted.getHitMinNonCrit());
        assertEquals(plain.getHitMaxNonCrit() * 1.5, boosted.getHitMaxNonCrit(), ROUNDING);
        assertEquals(plain.getHitAvgNonCrit() * 1.1875, boosted.getHitAvgNonCrit(), ROUNDING);
        assertEquals(plain.getHitAvgCrit() * 1.1875, boosted.getHitAvgCrit(), ROUNDING);
        assertEquals(plain.getHitAvgDamage() * 1.1875, boosted.getHitAvgDamage(), ROUNDING);
    }

    /**
     * The wiki's example: a hit of 1000 deals 400 more. With Vulnerability the hit is 1100, and Split Soul heals from that
     * and is then raised by 10% itself, to 484. Its calculator treats the other boosts on the target the same way.
     */
    @ParameterizedTest(name = "{0}: {1} and {2}")
    @CsvSource({
            "VULNED, 1100, 484", "CROESUSSPORED, 1100, 484", "UNDEADSLAYERSIGIL, 1150, 529", "UNDEADSLAYER, 1070, 457",
            "NOPENOPENOPE, 1030, 424"
    })
    void boostsOnTheTargetCountForTheHitAndForSplitSoul(String boost, int hit, int splitSoul) {
        DamageRequest request = basicAttack(1000);
        request.getTarget().setTags(EnumSet.of(TargetTags.UNDEAD, TargetTags.SPIDER));
        if (boost.equals("UNDEADSLAYER")) request.getPerks().getPerk().put(Perks.UNDEADSLAYER, 1);
        else if (boost.equals("NOPENOPENOPE")) request.getBuffs().getBuffStacks().put(BuffId.NOPENOPENOPE, 2);
        else request.getBuffs().getBuffSet().add(BuffId.valueOf(boost));

        List<HitResult> hits = calculate(request);

        assertEquals(List.of(hit, splitSoul), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read in game on 2026-12-30 on a Rex Matriarch, one hit: 3218 and 956. Salamancy's 15% turns 2799 into 3218, and Split
     * Soul's damage fits the 2799. From the whole 3218 it would be 1040.
     */
    @Test
    void salamancyDoesNotCountForSplitSoul() {
        DamageRequest request = basicAttack(2799);
        request.getTarget().setTags(EnumSet.of(TargetTags.DINOSAUR));
        request.getEquipment().getNeck().getEffect().add(Effect.SALAMANCY);

        assertEquals(List.of(3218, 956), calculate(request).stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read in game on 2026-12-30 on a ravenous strigoi, one hit with Havensilver bolts +2 and the Eldritch crossbow's special
     * attack: 1972 and 1182. A hit of 1972 heals enough for 788, and Havensilver's 50% makes that 1182.
     */
    @Test
    void havensilverCountsForTheHitAndForSplitSoul() {
        DamageRequest request = basicAttack(1315);
        request.getTarget().setTags(EnumSet.of(TargetTags.SANGUINE));
        request.getEquipment().getMainhand().setStyle(WeaponStyle.BOLT);
        request.getEquipment().getAmmo().getEffect().add(Effect.HAVENSILVER);

        assertEquals(List.of(1972, 1182), calculate(request).stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read in game on 2026-12-30 on Ahrim the Blighted, one hit with three pieces of Ghost hunter equipment: 2225 and 928. A
     * hit of 2225 heals enough for 844, and Ghost hunter's 10% makes that 928.
     */
    @Test
    void ghostHunterCountsForTheHitAndForSplitSoul() {
        DamageRequest request = basicAttack(2023);
        request.getTarget().setTags(EnumSet.of(TargetTags.GHOSTHUNTER));
        request.getEquipment().getHead().getEffect().add(Effect.GHOSTHUNTER);
        request.getEquipment().getBody().getEffect().add(Effect.GHOSTHUNTER);
        request.getEquipment().getLegs().getEffect().add(Effect.GHOSTHUNTER);

        assertEquals(List.of(2225, 928), calculate(request).stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /**
     * Read in game on 2026-12-30 on Anachronia, one hit with a tier 3 Slayer Lodge: 2157 and 804. That is what the 2035 from
     * before the Lodge's 6% heals enough for. The whole 2157 would give 828.
     */
    @Test
    void theSlayerLodgeDoesNotCountForSplitSoul() {
        DamageRequest request = basicAttack(2035);
        request.getBuffs().getBuffStacks().put(BuffId.SLAYERLODGE, 3);

        assertEquals(List.of(2157, 804), calculate(request).stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /** Not read in game. The wiki lists Balance of Power, 6% per stack below 60% life, as applying after Salamancy. */
    @Test
    void balanceOfPowerDoesNotCountForSplitSoul() {
        DamageRequest request = basicAttack(1000);
        request.getBuffs().getBuffStacks().put(BuffId.BALANCEOFPOWER, 3);
        request.getSkills().setCurrentHp(request.getSkills().getMaxHp() / 2);

        assertEquals(List.of(1180, 400), calculate(request).stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /** Only the hit itself is limited to 30,000. Split Soul heals from the whole 40,000. */
    @Test
    void theHitCapDoesNotLowerSplitSoul() {
        DamageRequest request = basicAttack(40_000);
        request.setHitCapMode(HitCapMode.CAP_30000);

        assertEquals(List.of(30_000, 3000), calculate(request).stream().map(HitResult::getHitMinNonCrit).toList());
    }

    /** Bloat hits once and then ten times over time. Soul Split heals from each of them. */
    @Test
    void damageOverTimeCounts() {
        DamageRequest request = basicAttack(1000);
        request.setAbilityId(AbilityId.BLOAT);

        List<HitType> types = calculate(request).stream().map(HitResult::getHitType).toList();

        assertEquals(22, types.size());
        assertEquals(11, types.stream().filter(type -> type == HitType.SPLITSOUL).count());
    }

    /** Dragonstone bolts' extra hit doesn't trigger Soul Split. */
    @Test
    void dragonfireDoesNotCount() {
        DamageRequest request = basicAttack(1000);
        request.setAbilityId(AbilityId.RANGEDAUTO);
        request.getEquipment().getMainhand().setTitle("Ascension crossbow");
        request.getEquipment().getMainhand().setClazz(CombatStyles.RANGED);
        request.getEquipment().getMainhand().setStyle(WeaponStyle.BOLT);
        request.getEquipment().getAmmo().getEffect().add(Effect.DRAGONSTONEE);
        request.getBuffs().getBuffStacks().put(BuffId.BOLTPROCCHANCE, 100);

        List<HitType> types = calculate(request).stream().map(HitResult::getHitType).sorted().toList();

        assertEquals(EnumSet.of(HitType.BASE, HitType.DRAGONFIRE, HitType.SPLITSOUL), EnumSet.copyOf(types));
        assertEquals(3, types.size());
    }

    @Test
    void needsTheBuff() {
        DamageRequest request = basicAttack(1000);
        request.getBuffs().getBuffSet().remove(BuffId.SPLITSOUL);

        assertEquals(1, calculate(request).size());
    }

    private static List<HitResult> calculate(DamageRequest request) {
        return new CalculationEngine().calculateAbilityDamageFromBaseAbilityDamage(request).getHit();
    }

    /** A Necromancy basic attack with Split Soul active, whose lowest hit is the given number. It deals 90% to 110%. */
    private static DamageRequest basicAttack(int lowestHit) {
        CalculationContext state = BaseCombatState.baseState();
        state.getEquipment().getMainhand().setTitle("Omni guard");
        state.getEquipment().getMainhand().setClazz(CombatStyles.NECROMANCY);
        state.getEquipment().getMainhand().setSlot(Slots.MAINHAND);
        state.getBuffs().getBuffSet().add(BuffId.SPLITSOUL);

        DamageRequest request = new DamageRequest();
        request.setAbilityId(AbilityId.NECROMANCYAUTO);
        request.setBaseAbilityDamage((int) Math.ceil(lowestHit / 0.9));
        request.setHitCapMode(HitCapMode.UNCAPPED);
        request.setEquipment(state.getEquipment());
        request.setBuffs(state.getBuffs());
        request.setTarget(state.getTarget());
        request.setSkills(state.getSkills());
        request.setPerks(state.getPerks());
        request.setFamiliar(state.getFamiliar());
        request.setSelectedPrayers(state.getPrayer());
        request.setSpell(new SpellContext());
        return request;
    }
}
