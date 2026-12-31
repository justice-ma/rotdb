package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.DamageResult;
import com.rotdb.calculation.domain.model.HitResult;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.resolvers.hitChance.additive.AmmoAddResolver;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.shared.combat.domain.model.enums.Slots;
import com.rotdb.shared.combat.domain.model.enums.Spells;
import com.rotdb.shared.combat.domain.model.enums.TargetTags;
import com.rotdb.shared.combat.domain.model.enums.WeaponStyle;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks equipment and target effects that change a whole ability, at 10,000 ability damage.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-31), not from in-game readings. Each test links its page.
 */
class GearAndTargetEffectsTests {
    private static final int ABILITY_DAMAGE = 10_000;

    /** <a href="https://runescape.wiki/w/Vampyre_Slayer">Vampyre Slayer</a>: 15% more damage to vampyres. */
    @ParameterizedTest(name = "against {0}: {1}")
    @CsvSource({"VAMPYRE, 10350", "UNDEAD, 9000"})
    void vampyreSlayerAbility(TargetTags target, int expected) {
        CalculationContext state = state(CombatStyles.RANGED);
        state.getTarget().getTags().add(target);
        state.getBuffs().getBuffSet().add(BuffId.VAMPYRESLAYERSIGIL);

        assertEquals(expected, lowestHit(AbilityId.RANGEDAUTO, state));
    }

    /** <a href="https://runescape.wiki/w/Demon_slayer_equipment">Demon slayer equipment</a>: 4% for each piece. */
    @ParameterizedTest(name = "{0} pieces against {1}: {2}")
    @CsvSource({"1, DEMONSLAYEREQUIPMENT, 9360", "5, DEMONSLAYEREQUIPMENT, 10800", "7, DEMONSLAYEREQUIPMENT, 11520",
            "7, DEMON, 9000"})
    void demonSlayerEquipment(int pieces, TargetTags target, int expected) {
        CalculationContext state = state(CombatStyles.RANGED);
        state.getTarget().getTags().add(target);
        EquipmentModel equipment = state.getEquipment();
        List<EquipmentSlot> slots = List.of(equipment.getHead(), equipment.getBody(), equipment.getLegs(),
                equipment.getGloves(), equipment.getBoots(), equipment.getMainhand(), equipment.getOffhand());
        for (EquipmentSlot slot : slots.subList(0, pieces)) slot.getEffect().add(Effect.DEMONSLAYEREQUIPMENT);

        assertEquals(expected, lowestHit(AbilityId.RANGEDAUTO, state));
    }

    /** The wiki lists it among the boosts that <a href="https://runescape.wiki/w/Massacre">bleeds</a> don't get. */
    @Test
    void demonSlayerEquipmentDoesNotBoostDamageOverTime() {
        CalculationContext state = state(CombatStyles.MELEE);
        state.getTarget().getTags().add(TargetTags.DEMONSLAYEREQUIPMENT);
        state.getEquipment().getHead().getEffect().add(Effect.DEMONSLAYEREQUIPMENT);

        List<HitResult> hits = calculate(AbilityId.MASSACRE, state).getHit();

        assertEquals(11_440, hits.getFirst().getHitMinNonCrit());
        assertEquals(10_000, hits.get(1).getHitMinNonCrit());
    }

    /** <a href="https://runescape.wiki/w/Telos,_the_Warden">Telos</a>: 30% more damage in the red stream, 30% less in the black. */
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"TELOSREDSTREAM, 11700", "TELOSBLACKSTREAM, 6300"})
    void telosStreams(BuffId stream, int expected) {
        CalculationContext state = state(CombatStyles.RANGED);
        state.getBuffs().getBuffSet().add(stream);

        assertEquals(expected, lowestHit(AbilityId.RANGEDAUTO, state));
    }

    /**
     * <a href="https://runescape.wiki/w/Bane_ammunition">Bane ammunition</a>: 40% more damage and 30 points more hit chance
     * against the creatures it is made for.
     */
    @ParameterizedTest(name = "{0} from {1} against {2}: {3}, {4} hit chance")
    @CsvSource({
            "ABYSSALBANE, ARROW, ABYSSALDEMON, 12600, 30", "DRAGONBANE, BOLT, DRAGON, 12600, 30",
            "BASILISKBANE, ARROW, BASILISK, 12600, 30", "WALLASALKIBANE, BOLT, WALLASALKI, 12600, 30",
            "DRAGONBANE, ARROW, BASILISK, 9000, 0", "DRAGONBANE, THROWN, DRAGON, 9000, 0"
    })
    void baneAmmunition(Effect ammo, WeaponStyle weapon, TargetTags target, int expected, double hitChance) {
        CalculationContext state = state(CombatStyles.RANGED);
        state.getTarget().getTags().add(target);
        state.getEquipment().getMainhand().setStyle(weapon);
        state.getEquipment().getAmmo().getEffect().add(ammo);

        assertEquals(expected, lowestHit(AbilityId.RANGEDAUTO, state));
        assertEquals(hitChance, AmmoAddResolver.resolve(state));
    }

    /** <a href="https://runescape.wiki/w/Blast_Infused">Blast Infused</a>: 8% more on magic basics, damage over time too. */
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"MAGICAUTO, 9720", "COMBUST, 2916", "ASPHYXIATE, 9000"})
    void blastInfusedRaisesMagicBasics(AbilityId ability, int expected) {
        CalculationContext state = state(CombatStyles.MAGIC);
        int before = lowestHit(ability, state);
        state.getBuffs().getBuffSet().add(BuffId.BLASTINFUSED);

        assertEquals(ability == AbilityId.ASPHYXIATE ? before : expected, lowestHit(ability, state));
    }

    /** <a href="https://runescape.wiki/w/Dark_bow">Darkfang</a>: the basic attack becomes two hits of 45% to 55%. */
    @Test
    void darkfangSplitsTheBasicAttack() {
        CalculationContext state = state(CombatStyles.RANGED);
        state.getEquipment().getMainhand().getEffect().add(Effect.DARKFANG);

        List<HitResult> hits = calculate(AbilityId.RANGEDAUTO, state).getHit();

        assertEquals(List.of(4_500, 4_500), hits.stream().map(HitResult::getHitMinNonCrit).toList());
        assertEquals(List.of(5_500, 5_500), hits.stream().map(HitResult::getHitMaxNonCrit).toList());
    }

    /**
     * <a href="https://runescape.wiki/w/Robes_of_the_First_Necromancer">Robes of the First Necromancer</a>: 7% more for each
     * piece on conjures' basic attacks, from two pieces up to five. The visage counts as two.
     */
    @ParameterizedTest(name = "{0} pieces, visage {1}: {2}%")
    @CsvSource({"0, false, 0", "1, false, 0", "2, false, 14", "5, false, 35", "1, true, 14", "5, true, 35"})
    void firstNecromancerRobesRaiseConjures(int pieces, boolean visage, int percent) {
        int plain = lowestHit(AbilityId.CONJUREVENGEFULGHOST, state(CombatStyles.NECROMANCY));
        CalculationContext state = state(CombatStyles.NECROMANCY);
        EquipmentModel equipment = state.getEquipment();
        List<EquipmentSlot> slots = List.of(equipment.getHead(), equipment.getBody(), equipment.getLegs(),
                equipment.getGloves(), equipment.getBoots());
        for (EquipmentSlot slot : slots.subList(0, pieces)) slot.getEffect().add(Effect.THEFIRSTNECROMANCER);
        if (visage) equipment.getHead().getEffect().add(Effect.VISAGEOFTHEFIRSTNECROMANCER);

        assertEquals(plain * (100 + percent) / 100.0, lowestHit(AbilityId.CONJUREVENGEFULGHOST, state), 1);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"FINGEROFDEATH", "NECROMANCYAUTO"})
    void firstNecromancerRobesDoNotRaiseOtherAttacks(AbilityId ability) {
        int plain = lowestHit(ability, state(CombatStyles.NECROMANCY));
        CalculationContext state = state(CombatStyles.NECROMANCY);
        for (EquipmentSlot slot : List.of(state.getEquipment().getHead(), state.getEquipment().getBody())) {
            slot.getEffect().add(Effect.THEFIRSTNECROMANCER);
        }

        assertEquals(plain, lowestHit(ability, state));
    }

    /**
     * <a href="https://runescape.wiki/w/Splintering_arrows">Splintering arrows</a>: each hit adds a stack of 1% ability
     * damage, up to 250. After the ability, half of all stacks is dealt.
     */
    @ParameterizedTest(name = "{0} from {1} stacks with {2}: {3}")
    @CsvSource({"RANGEDAUTO, 0, ARROW, 50", "RAPIDFIRE, 0, ARROW, 400", "RAPIDFIRE, 100, ARROW, 5400",
            "RAPIDFIRE, 249, ARROW, 12500", "CORRUPTIONSHOT, 100, ARROW, 0", "RAPIDFIRE, 100, BOLT, 0"})
    void splinteringArrowsReleaseHalfTheirStacks(AbilityId ability, int stacks, WeaponStyle weapon, int expected) {
        CalculationContext state = state(CombatStyles.RANGED);
        state.getEquipment().getMainhand().setStyle(weapon);
        state.getEquipment().getAmmo().getEffect().add(Effect.SPLINTERING);
        state.getBuffs().getBuffStacks().put(BuffId.PUNCTURED, stacks);

        DamageResult result = calculate(ability, state);
        List<HitResult> hits = result.getHit();
        List<HitResult> splinters = hits.stream().filter(hit -> hit.getHitType() == HitType.SPLINTERING).toList();

        assertEquals(expected, splinters.stream().mapToInt(HitResult::getHitMinNonCrit).sum());
        assertTrue(splinters.isEmpty() || hits.getLast() == splinters.getFirst());
        assertEquals(result.getTotalMinNonCrit(), hits.stream().mapToInt(HitResult::getHitMinNonCrit).sum());
    }

    /**
     * <a href="https://runescape.wiki/w/Dharok_the_Wretched%27s_equipment">Dharok's set</a>: a 25% chance of up to double
     * damage on basic abilities, or 40% more on enhanced ones. Without it, these hits start at 110% and 130%. The boost
     * grows from half of the 9,900 base life points down to nothing, or from all of them with an amulet of the forsaken,
     * which doesn't work with the golden version.
     */
    @ParameterizedTest(name = "{0} at {1} life, amulet {2}, golden {3}: {4}")
    @CsvSource({"MELEEAUTO, 4950, false, false, 11000", "MELEEAUTO, 2475, false, false, 12375",
            "MELEEAUTO, 12000, true, false, 11000", "MELEEAUTO, 4950, true, false, 12375",
            "MELEEAUTO, 2475, true, false, 13062", "MELEEAUTO, 4950, true, true, 11000",
            "ASSAULT, 2475, false, false, 13650"})
    void dharoksSet(AbilityId ability, int life, boolean amulet, boolean golden, int expected) {
        CalculationContext state = barrowsState(Effect.DHAROK, amulet);
        state.getSkills().setMaxHp(12_000);
        state.getSkills().setCurrentHp(life);
        if (golden) state.getEquipment().getMainhand().getEffect().add(Effect.GOLDENBARROWS);

        assertEquals(expected, lowestHit(ability, state));
    }

    /** Dharok's set doesn't stack with Berserker's Fury, which would otherwise add 3% here. */
    @Test
    void dharoksSetTurnsOffBerserkersFury() {
        CalculationContext state = barrowsState(Effect.DHAROK, false);
        state.getSkills().setMaxHp(12_000);
        state.getSkills().setCurrentHp(5_000);
        state.getBuffs().getBuffSet().add(BuffId.BERSERKERSFURY);
        assertEquals(11_000, lowestHit(AbilityId.MELEEAUTO, state));

        state.getEquipment().getHead().getEffect().remove(Effect.DHAROK);
        assertEquals(11_330, lowestHit(AbilityId.MELEEAUTO, state));
    }

    /**
     * <a href="https://runescape.wiki/w/Verac_the_Defiled%27s_equipment">Verac's set</a>: a 20% chance of about 14% more
     * damage, which an amulet of the forsaken takes away.
     */
    @ParameterizedTest(name = "amulet {0}: {1}")
    @CsvSource({"false, 11308", "true, 11000"})
    void veracsSet(boolean amulet, int expected) {
        assertEquals(expected, lowestHit(AbilityId.MELEEAUTO, barrowsState(Effect.VERAC, amulet)));
    }

    /**
     * <a href="https://runescape.wiki/w/Goliath_gloves">Goliath</a> and Spellcaster gloves: a 5% chance of 25% more damage
     * on basic abilities of their own style.
     */
    @ParameterizedTest(name = "{0}, {1}, {2}: {3}")
    @CsvSource({"GOLIATHGLOVES, MELEE, MELEEAUTO, 11137", "GOLIATHGLOVES, MELEE, ASSAULT, 13000",
            "GOLIATHGLOVES, MAGIC, MAGICAUTO, 9000", "SPELLCASTERGLOVES, MAGIC, MAGICAUTO, 9112"})
    void dominionTowerGloves(Effect gloves, CombatStyles style, AbilityId ability, int expected) {
        CalculationContext state = state(style);
        state.getEquipment().getGloves().getEffect().add(gloves);

        assertEquals(expected, lowestHit(ability, state));
    }

    /**
     * <a href="https://runescape.wiki/w/Crystal_equipment">Attuned crystal weapons</a> in both hands: a 12% chance of 25%
     * more damage at level 99 Agility. Two pieces of crystal armour make it 15%, or 18% if they are attuned.
     */
    @ParameterizedTest(name = "main hand {0}, off-hand {1}, armour {2} and {3}: {4}")
    @CsvSource({"MAINHAND, false, , , 9000", "MAINHAND, true, , , 9270", "TWOHANDED, false, , , 9270",
            "TWOHANDED, false, CRYSTALARMOUR, , 9270", "TWOHANDED, false, CRYSTALARMOUR, CRYSTALARMOUR, 9337",
            "TWOHANDED, false, CRYSTALARMOUR, ATTUNEDCRYSTAL, 9337",
            "TWOHANDED, false, ATTUNEDCRYSTAL, ATTUNEDCRYSTAL, 9405"})
    void attunedCrystalWeapons(Slots mainhand, boolean offhand, Effect head, Effect body, int expected) {
        CalculationContext state = state(CombatStyles.RANGED);
        EquipmentModel equipment = state.getEquipment();
        equipment.getMainhand().setSlot(mainhand);
        equipment.getMainhand().getEffect().add(Effect.ATTUNEDCRYSTAL);
        if (offhand) equipment.getOffhand().getEffect().add(Effect.ATTUNEDCRYSTAL);
        if (head != null) equipment.getHead().getEffect().add(head);
        if (body != null) equipment.getBody().getEffect().add(body);

        assertEquals(expected, lowestHit(AbilityId.RANGEDAUTO, state));
    }

    private static CalculationContext barrowsState(Effect set, boolean amulet) {
        CalculationContext state = state(CombatStyles.MELEE);
        EquipmentModel equipment = state.getEquipment();
        equipment.getMainhand().setSlot(Slots.TWOHANDED);
        for (EquipmentSlot slot : List.of(equipment.getHead(), equipment.getBody(), equipment.getLegs(),
                equipment.getMainhand())) slot.getEffect().add(set);
        if (amulet) equipment.getNeck().getEffect().add(Effect.AMULETOFTHEFORSAKEN);
        return state;
    }

    private static int lowestHit(AbilityId ability, CalculationContext state) {
        return calculate(ability, state).getHit().getFirst().getHitMinNonCrit();
    }

    private static CalculationContext state(CombatStyles style) {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot mainhand = state.getEquipment().getMainhand();
        mainhand.setClazz(style);
        mainhand.setSlot(Slots.MAINHAND);
        mainhand.setDamageTier(90);
        state.getEquipment().setCombatStyle(style);
        return state;
    }

    private static DamageResult calculate(AbilityId ability, CalculationContext state) {
        DamageRequest request = new DamageRequest();
        request.setAbilityId(ability);
        request.setBaseAbilityDamage(ABILITY_DAMAGE);
        request.setHitCapMode(HitCapMode.UNCAPPED);
        request.setEquipment(state.getEquipment());
        request.setBuffs(state.getBuffs());
        request.setTarget(state.getTarget());
        request.setSkills(state.getSkills());
        request.setPerks(state.getPerks());
        request.setFamiliar(state.getFamiliar());
        request.setSelectedPrayers(state.getPrayer());
        SpellContext spell = new SpellContext();
        spell.setSpell(Spells.AIRSURGE);
        request.setSpell(spell);
        return new CalculationEngine().calculateAbilityDamageFromBaseAbilityDamage(request);
    }
}
