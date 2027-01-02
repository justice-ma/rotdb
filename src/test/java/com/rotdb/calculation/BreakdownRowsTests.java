package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.DamageModifier;
import com.rotdb.calculation.domain.model.DamageRow;
import com.rotdb.calculation.domain.model.DamageStage;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.Perks;
import com.rotdb.shared.combat.domain.model.enums.Slots;
import com.rotdb.shared.combat.domain.model.enums.TargetTags;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.FieldSource;

import java.util.List;
import java.util.function.Consumer;

import static com.rotdb.calculation.domain.model.DamageModifier.*;
import static com.rotdb.calculation.domain.model.DamageStage.LATER_TARGET_BOOSTS;
import static com.rotdb.calculation.domain.model.DamageStage.TARGET_BOOSTS;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Every modifier has a row of its own in the breakdown, with its own name and in its own stage. */
class BreakdownRowsTests {
    private record Boost(DamageModifier modifier, DamageStage stage, double percent, Consumer<CalculationContext> turnOn) {
        @Override
        public String toString() {
            return modifier.name();
        }
    }

    /**
     * In the order of the wiki's <a href="https://runescape.wiki/w/Ability_damage">Ability damage</a> page, as read on
     * 2027-01-01. It says that the place of demon slayer equipment and the Slayer Lodge is unknown. Those from Salamancy on
     * come after Split Soul, see PostHauntedModifier. NpcModifierTests, GearAndTargetEffectsTests and SplitSoulInjectorTests
     * have the sources of the percentages.
     */
    private static final List<Boost> BOOSTS = List.of(
            new Boost(VULNERABILITY_OR_CURSE, TARGET_BOOSTS, 10, state -> state.getBuffs().getBuffSet().add(BuffId.VULNED)),
            new Boost(GLOVES_OF_PASSAGE, TARGET_BOOSTS, 20, state -> {
                state.getBuffs().getBuffSet().add(BuffId.SMASH);
                state.getEquipment().getGloves().getEffect().add(Effect.GLOVESOFPASSAGE);
            }),
            new Boost(PUZZLE_BOX, TARGET_BOOSTS, 9, state -> state.getBuffs().getBuffStacks().put(BuffId.PUZZLEBOX, 6)),
            new Boost(CROESUS_SPORES, TARGET_BOOSTS, 10, state -> state.getBuffs().getBuffSet().add(BuffId.CROESUSSPORED)),
            new Boost(GUARDIANS_TRIUMPH, TARGET_BOOSTS, 40, state -> state.getBuffs().getBuffStacks().put(BuffId.GUARDIANSTRIUMPH, 2)),
            new Boost(SLAYER_PERKS, TARGET_BOOSTS, 7, state -> {
                state.getTarget().getTags().add(TargetTags.UNDEAD);
                state.getPerks().getPerk().put(Perks.UNDEADSLAYER, 1);
            }),
            new Boost(SLAYER_SIGILS, TARGET_BOOSTS, 15, state -> {
                state.getTarget().getTags().add(TargetTags.UNDEAD);
                state.getBuffs().getBuffSet().add(BuffId.UNDEADSLAYERSIGIL);
            }),
            new Boost(HAVENSILVER, TARGET_BOOSTS, 50, state -> {
                state.getTarget().getTags().add(TargetTags.SANGUINE);
                state.getEquipment().getMainhand().getEffect().add(Effect.HAVENSILVER);
            }),
            new Boost(NOPE_NOPE_NOPE, TARGET_BOOSTS, 3, state -> {
                state.getTarget().getTags().add(TargetTags.SPIDER);
                state.getBuffs().getBuffStacks().put(BuffId.NOPENOPENOPE, 2);
            }),
            new Boost(GHOST_HUNTER, TARGET_BOOSTS, 6, state -> {
                state.getTarget().getTags().add(TargetTags.GHOSTHUNTER);
                state.getEquipment().getHead().getEffect().add(Effect.GHOSTHUNTER);
                state.getEquipment().getBody().getEffect().add(Effect.GHOSTHUNTER);
            }),
            new Boost(DEMON_SLAYER, TARGET_BOOSTS, 4, state -> {
                state.getTarget().getTags().add(TargetTags.DEMONSLAYEREQUIPMENT);
                state.getEquipment().getLegs().getEffect().add(Effect.DEMONSLAYEREQUIPMENT);
            }),
            new Boost(SCRIMSHAW, TARGET_BOOSTS, 5, state -> state.getEquipment().getPocket().getEffect().add(Effect.CRUELTYSCRIM)),
            new Boost(HAUNTED, TARGET_BOOSTS, 10, state -> state.getBuffs().getBuffSet().add(BuffId.HAUNTED)),
            new Boost(SALAMANCY, LATER_TARGET_BOOSTS, 15, state -> {
                state.getTarget().getTags().add(TargetTags.DINOSAUR);
                state.getEquipment().getNeck().getEffect().add(Effect.SALAMANCY);
            }),
            new Boost(BALANCE_OF_POWER, LATER_TARGET_BOOSTS, 18, state -> {
                state.getSkills().setCurrentHp(1);
                state.getBuffs().getBuffStacks().put(BuffId.BALANCEOFPOWER, 3);
            }),
            new Boost(TELOS_STREAMS, LATER_TARGET_BOOSTS, 30, state -> state.getBuffs().getBuffSet().add(BuffId.TELOSREDSTREAM)),
            new Boost(TELOS_IN_BLACK_STREAM, LATER_TARGET_BOOSTS, -20,
                    state -> state.getBuffs().getBuffSet().add(BuffId.TELOSINBLACKSTREAM)),
            new Boost(SLAYER_LODGE, LATER_TARGET_BOOSTS, 6, state -> state.getBuffs().getBuffStacks().put(BuffId.SLAYERLODGE, 3)));

    @ParameterizedTest(name = "{0}")
    @FieldSource("BOOSTS")
    void aBoostOnTheTargetHasItsOwnRow(Boost boost) {
        // The gloves only work on bleeds
        boolean bleed = boost.modifier() == GLOVES_OF_PASSAGE;
        List<DamageRow> rows = rows(bleed ? CombatStyles.MELEE : CombatStyles.RANGED,
                bleed ? AbilityId.DISMEMBER : AbilityId.RANGEDAUTO, List.of(boost));

        assertEquals(List.of(boost.modifier()), boostsIn(rows));
        DamageRow row = rows.stream().filter(one -> one.modifier() != null).findFirst().orElseThrow();
        assertEquals(boost.stage(), row.stage());
        int before = rows.stream().takeWhile(one -> one != row).mapToInt(one -> one.gain().nonCritMin()).sum();
        // Every hit of Dismember rounds down by itself
        assertEquals(before * boost.percent() / 100, row.gain().nonCritMin(), 8);
    }

    @Test
    void theBoostsOnTheTargetKeepTheWikisOrder() {
        List<Boost> onAnyHit = BOOSTS.stream().filter(boost -> boost.modifier() != GLOVES_OF_PASSAGE).toList();
        assertEquals(onAnyHit.stream().map(Boost::modifier).toList(),
                boostsIn(rows(CombatStyles.RANGED, AbilityId.RANGEDAUTO, onAnyHit)));
        assertEquals(List.of(VULNERABILITY_OR_CURSE, GLOVES_OF_PASSAGE, PUZZLE_BOX),
                boostsIn(rows(CombatStyles.MELEE, AbilityId.DISMEMBER, BOOSTS.subList(0, 3))));
    }

    /**
     * From 10 stacks of Essence Corruption, each adds 3 damage and the Magic level is added once. The
     * <a href="https://runescape.wiki/w/Essence_Corruption">wiki</a> gives that for Magic damage, so every hit gets it.
     */
    @ParameterizedTest
    @CsvSource({"MAGICAUTO, 1", "ASPHYXIATE, 4"})
    void essenceCorruptionComesBetweenHauntedAndSalamancy(AbilityId ability, int hits) {
        Boost corruption = new Boost(FLAT_ADD, TARGET_BOOSTS, 0, state -> {
            state.getEquipment().getMainhand().getEffect().add(Effect.SONGOFDESTRUCTION);
            state.getBuffs().getBuffStacks().put(BuffId.ESSENCECORRUPTIONSTACKS, 25);
        });
        List<Boost> around = BOOSTS.stream().filter(boost -> List.of(HAUNTED, SALAMANCY).contains(boost.modifier())).toList();

        List<DamageRow> rows = rows(CombatStyles.MAGIC, ability, List.of(around.getFirst(), corruption, around.getLast()));

        assertEquals(List.of(HAUNTED, FLAT_ADD, SALAMANCY), boostsIn(rows));
        DamageRow row = rows.stream().filter(one -> one.modifier() == FLAT_ADD).findFirst().orElseThrow();
        assertEquals(hits * (3 * 25 + 120), row.gain().nonCritMin());
    }

    /** A boost without a name would show up here as null. */
    private static List<DamageModifier> boostsIn(List<DamageRow> rows) {
        return rows.stream().filter(row -> row.stage() == TARGET_BOOSTS || row.stage() == LATER_TARGET_BOOSTS)
                .map(DamageRow::modifier).toList();
    }

    private static List<DamageRow> rows(CombatStyles style, AbilityId ability, List<Boost> boosts) {
        CalculationContext state = BaseCombatState.baseState();
        EquipmentSlot weapon = state.getEquipment().getMainhand();
        weapon.setClazz(style);
        weapon.setSlot(Slots.TWOHANDED);
        weapon.setDamageTier(95);
        boosts.forEach(boost -> boost.turnOn().accept(state));
        return TrainingDummyReadingTests.breakdown(ability, state).rows();
    }
}
