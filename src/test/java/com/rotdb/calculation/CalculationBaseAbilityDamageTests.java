package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.StatPreparation;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.baseDamage.BaseAbilityDamageModifier;
import com.rotdb.shared.combat.domain.model.enums.*;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import com.rotdb.shared.combat.domain.model.player.PotionContext;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static com.rotdb.calculation.CalculationBaseAbilityDamageTests.AttackHandedness.*;
import static com.rotdb.shared.combat.domain.model.enums.CombatStyles.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Compares the calculator's base ability damage with the number the game displays.
 * <p>
 * Every expected value is an in-game observation, never calculator output. The account state behind them is
 * {@link BaseCombatState}: level 120 combat stats, 99 Defence, Reaper Crew and Shard of Genesis unlocked. Unless a row
 * says otherwise, no armour, jewellery or other bonus gear is worn and no potion is active.
 */
public class CalculationBaseAbilityDamageTests {
    /** Style bonus of worn gear that hasn't been recorded yet. NaN makes a half-filled row fail instead of passing. */
    private static final double BONUS_NOT_RECORDED = Double.NaN;

    private final BaseAbilityDamageModifier baseAbilityDamageModifier = new BaseAbilityDamageModifier();
    private final StatPreparation statPreparation = new StatPreparation();

    enum AttackHandedness {
        MAINHAND_ONLY,
        MAINHAND_AND_SHIELD,
        MAINHAND_AND_DEFENDER,
        TWO_HANDED,
        DUAL_WIELD
    }

    /**
     * @param observedOn   when the value was read in game, or null if it hasn't been read yet
     * @param tolerance    allowed difference in points, not percent. Base damage can be matched exactly, so this is 0
     * @param expected     the value the game displays, or null if it hasn't been read yet
     * @param armourBonus  total style bonus of all worn gear
     * @param mainHandTier weapon damage tier before Shard of Genesis
     * @param shardable    whether Shard of Genesis raises the main hand, and an off-hand of the same tier
     */
    private record BaseAbilityDamageFixture(
            String provenance,
            LocalDate observedOn,
            int tolerance,
            Integer expected,
            CombatStyles style,
            AttackHandedness attackHandedness,
            List<PotionContext> potionContext,
            double armourBonus,
            int mainHandTier,
            int offHandTier,
            int ammoTier,
            Spells spell,
            boolean shardable,
            int equilibriumRank,
            int eruptiveRank,
            WeaponStyle mainHandStyle,
            EquipmentType mainHandType
    ) {
        /** For weapons whose attack style and type don't affect base damage. */
        BaseAbilityDamageFixture(String provenance, LocalDate observedOn, int tolerance, Integer expected,
                                 CombatStyles style, AttackHandedness attackHandedness,
                                 List<PotionContext> potionContext, double armourBonus, int mainHandTier,
                                 int offHandTier, int ammoTier, Spells spell, boolean shardable, int equilibriumRank,
                                 int eruptiveRank) {
            this(provenance, observedOn, tolerance, expected, style, attackHandedness, potionContext, armourBonus,
                    mainHandTier, offHandTier, ammoTier, spell, shardable, equilibriumRank, eruptiveRank,
                    WeaponStyle.NONE, EquipmentType.NONE);
        }

        @Override
        public String toString() {
            return (observedOn == null ? "NEEDS READING" : "Observation Date: " + observedOn) + " | " + provenance;
        }
    }

    private static List<PotionContext> noPotions() {
        return new ArrayList<>();
    }

    private static List<PotionContext> elderOverload() {
        return PlayerBuffFactory.addElderOverload(new ArrayList<>());
    }

    private static Stream<BaseAbilityDamageFixture> fixtures() {
        return Stream.concat(observedFixtures(), fixturesAwaitingReading());
    }

    private static Stream<BaseAbilityDamageFixture> observedFixtures() {
        return Stream.of(
                // Melee
                new BaseAbilityDamageFixture(
                        "Dark Shard of Leng, Dark Sliver of Leng, Shard of Genesis",
                        LocalDate.of(2026, 9, 3), 0, 1924, MELEE, DUAL_WIELD,
                        noPotions(), 0, 95, 95, 0, null, true, 0, 0),
                new BaseAbilityDamageFixture(
                        "Dark Shard of Leng, Dark Sliver of Leng, Shard of Genesis, Eruptive 2",
                        LocalDate.of(2026, 9, 3), 0, 1942, MELEE, DUAL_WIELD,
                        noPotions(), 0, 95, 95, 0, null, true, 0, 2),
                new BaseAbilityDamageFixture(
                        "Dark Shard of Leng, Dark Sliver of Leng, Shard of Genesis, Elder Overload",
                        LocalDate.of(2026, 9, 5), 0, 2002, MELEE, DUAL_WIELD,
                        elderOverload(), 0, 95, 95, 0, null, true, 0, 0),
                new BaseAbilityDamageFixture(
                        "Dark Shard of Leng, No offhand, Shard of Genesis",
                        LocalDate.of(2026, 9, 5), 0, 1283, MELEE, MAINHAND_ONLY,
                        noPotions(), 0, 95, 0, 0, null, true, 0, 0),
                new BaseAbilityDamageFixture(
                        "Dark Shard of Leng, Dark Sliver of Leng, Shard of Genesis, Vestments Robe Set, "
                                + "Enhanced Gloves of Passage, Nodon's Spike Harness, Am-Hej, Igneous-Kal-Zuk, "
                                + "Reaver's Ring, Scripture of Ful",
                        LocalDate.of(2026, 9, 5), 0, 2359, MELEE, DUAL_WIELD,
                        noPotions(), 290.9, 95, 95, 0, null, true, 0, 0),
                new BaseAbilityDamageFixture(
                        "Ek-ZekKil, Shard of Genesis, Eruptive 2, Elder Overload",
                        LocalDate.of(2026, 9, 5), 0, 2022, MELEE, TWO_HANDED,
                        elderOverload(), 0, 95, 0, 0, null, true, 0, 2),
                new BaseAbilityDamageFixture(
                        "Ek-ZekKil, Shard of Genesis, Eruptive 2",
                        LocalDate.of(2026, 9, 5), 0, 1943, MELEE, TWO_HANDED,
                        noPotions(), 0, 95, 0, 0, null, true, 0, 2),
                new BaseAbilityDamageFixture(
                        "Masterwork 2h sword, Equilibrium 4",
                        LocalDate.of(2026, 9, 5), 0, 2193, MELEE, TWO_HANDED,
                        noPotions(), 0, 100, 0, 0, null, false, 4, 0),
                new BaseAbilityDamageFixture(
                        "Laniakea's Spear, Eruptive 4",
                        LocalDate.of(2026, 9, 5), 0, 1815, MELEE, TWO_HANDED,
                        noPotions(), 0, 90, 0, 0, null, false, 0, 4),
                new BaseAbilityDamageFixture(
                        "Ruinous Maul",
                        LocalDate.of(2026, 9, 24), 0, 1780, MELEE, TWO_HANDED,
                        noPotions(), 0, 90, 0, 0, null, false, 0, 0),
                new BaseAbilityDamageFixture(
                        "Ruinous Rapier, Off-hand Ruinous Rapier",
                        LocalDate.of(2026, 9, 24), 0, 1780, MELEE, DUAL_WIELD,
                        noPotions(), 0, 90, 90, 0, null, false, 0, 0),
                new BaseAbilityDamageFixture(
                        "Ruinous Rapier, Off-hand Ruinous Rapier, Eruptive 1",
                        LocalDate.of(2026, 9, 24), 0, 1788, MELEE, DUAL_WIELD,
                        noPotions(), 0, 90, 90, 0, null, false, 0, 1),
                new BaseAbilityDamageFixture(
                        "Ruinous Rapier, Off-hand Ruinous Rapier, Eruptive 2",
                        LocalDate.of(2026, 9, 24), 0, 1797, MELEE, DUAL_WIELD,
                        noPotions(), 0, 90, 90, 0, null, false, 0, 2),
                new BaseAbilityDamageFixture(
                        "Ruinous Rapier, Off-hand Ruinous Rapier, Eruptive 3",
                        LocalDate.of(2026, 9, 24), 0, 1806, MELEE, DUAL_WIELD,
                        noPotions(), 0, 90, 90, 0, null, false, 0, 3),
                new BaseAbilityDamageFixture(
                        "Ruinous Rapier, Off-hand Ruinous Rapier, Eruptive 4",
                        LocalDate.of(2026, 9, 24), 0, 1815, MELEE, DUAL_WIELD,
                        noPotions(), 0, 90, 90, 0, null, false, 0, 4),

                // Magic
                new BaseAbilityDamageFixture(
                        "Wand of the Praesul, Imperium Core, Incite Fear, Elder Overload",
                        LocalDate.of(2026, 9, 10), 0, 1887, MAGIC, DUAL_WIELD,
                        elderOverload(), 0, 92, 92, 0, Spells.INCITEFEAR, false, 0, 0),
                new BaseAbilityDamageFixture(
                        "Fractured Staff of Armadyl, Shard of Genesis, Eruptive 2, Incite Fear, Elder Overload",
                        LocalDate.of(2026, 9, 10), 0, 2022, MAGIC, TWO_HANDED,
                        elderOverload(), 0, 95, 0, 0, Spells.INCITEFEAR, true, 0, 2),
                new BaseAbilityDamageFixture(
                        "Fractured Staff of Armadyl, Shard of Genesis, Eruptive 2, Incite Fear",
                        LocalDate.of(2026, 9, 24), 0, 1943, MAGIC, TWO_HANDED,
                        noPotions(), 0, 95, 0, 0, Spells.INCITEFEAR, true, 0, 2),
                new BaseAbilityDamageFixture(
                        "Fractured Staff of Armadyl, Shard of Genesis, Eruptive 2, Ice Blitz",
                        LocalDate.of(2026, 9, 24), 0, 1898, MAGIC, TWO_HANDED,
                        noPotions(), 0, 95, 0, 0, Spells.ICEBLITZ, true, 0, 2),
                new BaseAbilityDamageFixture(
                        "Roar of Awakening, Ode to Deceit, Shard of Genesis, Eruptive 2, Ice Blitz, Elder Overload",
                        LocalDate.of(2026, 12, 28), 0, 1978, MAGIC, DUAL_WIELD,
                        elderOverload(), 0, 95, 95, 0, Spells.ICEBLITZ, true, 0, 2),
                // First read as 1898 on 2026-09-24; read again as 1899.
                new BaseAbilityDamageFixture(
                        "Roar of Awakening, Ode to Deceit, Shard of Genesis, Eruptive 2, Ice Blitz",
                        LocalDate.of(2026, 12, 30), 0, 1899, MAGIC, DUAL_WIELD,
                        noPotions(), 0, 95, 95, 0, Spells.ICEBLITZ, true, 0, 2),
                new BaseAbilityDamageFixture(
                        "Roar of Awakening, No offhand, Shard of Genesis, Ice Blitz",
                        LocalDate.of(2026, 9, 24), 0, 1254, MAGIC, MAINHAND_ONLY,
                        noPotions(), 0, 95, 0, 0, Spells.ICEBLITZ, true, 0, 0),

                // Ranged
                new BaseAbilityDamageFixture(
                        "Bow of the Last Guardian, Shard of Genesis, Eruptive 2, Ful Arrows",
                        LocalDate.of(2026, 9, 24), 0, 1943, RANGED, TWO_HANDED,
                        noPotions(), 0, 95, 0, 95, null, true, 0, 2),
                new BaseAbilityDamageFixture(
                        "Bow of the Last Guardian, Shard of Genesis, Eruptive 2, No Ammo",
                        LocalDate.of(2026, 9, 24), 0, 1022, RANGED, TWO_HANDED,
                        noPotions(), 0, 95, 0, 0, null, true, 0, 2),
                new BaseAbilityDamageFixture(
                        "Wyvern Crossbow, No Ammo",
                        LocalDate.of(2026, 9, 24), 0, 892, RANGED, TWO_HANDED,
                        noPotions(), 0, 85, 0, 0, null, false, 0, 0),
                new BaseAbilityDamageFixture(
                        "Zamorak Bow, No Ammo",
                        LocalDate.of(2026, 9, 24), 0, 748, RANGED, TWO_HANDED,
                        noPotions(), 0, 55, 0, 0, null, false, 0, 0),
                new BaseAbilityDamageFixture(
                        "Ruinous Crossbow, Off-hand Ruinous Crossbow, No Ammo",
                        LocalDate.of(2026, 9, 24), 0, 484, RANGED, DUAL_WIELD,
                        noPotions(), 0, 90, 90, 0, null, false, 0, 0),
                new BaseAbilityDamageFixture(
                        "Ruinous Crossbow, No offhand, No Ammo",
                        LocalDate.of(2026, 9, 24), 0, 323, RANGED, MAINHAND_ONLY,
                        noPotions(), 0, 90, 0, 0, null, false, 0, 0)
        );
    }

    /**
     * Setups with no in-game reading yet. They are reported as skipped. Once one is read, fill in its date and value
     * and move it to {@link #observedFixtures()}.
     */
    private static Stream<BaseAbilityDamageFixture> fixturesAwaitingReading() {
        return Stream.of(
                // Necromancy
                new BaseAbilityDamageFixture(
                        "Omni guard, Soulbound lantern, Shard of Genesis",
                        null, 0, null, NECROMANCY, DUAL_WIELD,
                        noPotions(), 0, 95, 95, 0, null, true, 0, 0),
                new BaseAbilityDamageFixture(
                        "Omni guard, No offhand, Shard of Genesis",
                        null, 0, null, NECROMANCY, MAINHAND_ONLY,
                        noPotions(), 0, 95, 0, 0, null, true, 0, 0),
                new BaseAbilityDamageFixture(
                        "Omni guard, Soulbound lantern, Shard of Genesis, Elder Overload",
                        null, 0, null, NECROMANCY, DUAL_WIELD,
                        elderOverload(), 0, 95, 95, 0, null, true, 0, 0),
                new BaseAbilityDamageFixture(
                        "Omni guard, Soulbound lantern, Shard of Genesis, full necromancy gear",
                        null, 0, null, NECROMANCY, DUAL_WIELD,
                        noPotions(), BONUS_NOT_RECORDED, 95, 95, 0, null, true, 0, 0),

                // Melee
                // Level 141: the only potion level here that tells rounding the level part to nearest from rounding up.
                new BaseAbilityDamageFixture(
                        "Dark Shard of Leng, Dark Sliver of Leng, Shard of Genesis, Overload (level 141)",
                        null, 0, null, MELEE, DUAL_WIELD,
                        PlayerBuffFactory.addOverload(new ArrayList<>()), 0, 95, 95, 0, null, true, 0, 0),
                new BaseAbilityDamageFixture(
                        "Dark Shard of Leng, Off-hand Ruinous Rapier, Shard of Genesis",
                        null, 0, null, MELEE, DUAL_WIELD,
                        noPotions(), 0, 95, 90, 0, null, true, 0, 0),
                new BaseAbilityDamageFixture(
                        "Dark Shard of Leng, any shield without a strength bonus, Shard of Genesis",
                        null, 0, null, MELEE, MAINHAND_AND_SHIELD,
                        noPotions(), 0, 95, 0, 0, null, true, 0, 0),
                new BaseAbilityDamageFixture(
                        "Dark Shard of Leng, Kalphite defender, Shard of Genesis",
                        null, 0, null, MELEE, MAINHAND_AND_DEFENDER,
                        noPotions(), 0, 95, 90, 0, null, true, 0, 0),
                new BaseAbilityDamageFixture(
                        "Ek-ZekKil, Shard of Genesis, Eruptive 2, Vestments Robe Set, Enhanced Gloves of Passage, "
                                + "Nodon's Spike Harness, Am-Hej, Igneous-Kal-Zuk, Reaver's Ring, Scripture of Ful",
                        null, 0, null, MELEE, TWO_HANDED,
                        noPotions(), 290.9, 95, 0, 0, null, true, 0, 2),
                new BaseAbilityDamageFixture(
                        "Masterwork 2h sword, Equilibrium 3",
                        null, 0, null, MELEE, TWO_HANDED,
                        noPotions(), 0, 100, 0, 0, null, false, 3, 0),

                // Magic
                new BaseAbilityDamageFixture(
                        "Roar of Awakening, Ode to Deceit, Shard of Genesis, Ice Blitz",
                        null, 0, null, MAGIC, DUAL_WIELD,
                        noPotions(), 0, 95, 95, 0, Spells.ICEBLITZ, true, 0, 0),
                new BaseAbilityDamageFixture(
                        "Wand of the Praesul, Imperium Core, Air Wave",
                        null, 0, null, MAGIC, DUAL_WIELD,
                        noPotions(), 0, 92, 92, 0, Spells.AIRWAVE, false, 0, 0),
                new BaseAbilityDamageFixture(
                        "Fractured Staff of Armadyl, Shard of Genesis, Eruptive 2, Incite Fear, full magic gear",
                        null, 0, null, MAGIC, TWO_HANDED,
                        noPotions(), BONUS_NOT_RECORDED, 95, 0, 0, Spells.INCITEFEAR, true, 0, 2),

                // Ranged
                new BaseAbilityDamageFixture(
                        "Ruinous Crossbow, Off-hand Ruinous Crossbow, Ascension bolts",
                        null, 0, null, RANGED, DUAL_WIELD,
                        noPotions(), 0, 90, 90, 90, null, false, 0, 0),
                new BaseAbilityDamageFixture(
                        "Bow of the Last Guardian, Shard of Genesis, Eruptive 2, Elder rune arrows",
                        null, 0, null, RANGED, TWO_HANDED,
                        noPotions(), 0, 95, 0, 90, null, true, 0, 2),
                new BaseAbilityDamageFixture(
                        "Bow of the Last Guardian, Shard of Genesis, Eruptive 2, Ful Arrows, full ranged gear",
                        null, 0, null, RANGED, TWO_HANDED,
                        noPotions(), BONUS_NOT_RECORDED, 95, 0, 95, null, true, 0, 2),
                new BaseAbilityDamageFixture(
                        "Malachi's tooth, Malachi's claw, Shard of Genesis, tier 95 bakriminel bolts (e)",
                        null, 0, null, RANGED, DUAL_WIELD,
                        noPotions(), 0, 95, 95, 95, null, true, 0, 0),
                new BaseAbilityDamageFixture(
                        "Promethium knife, Off-hand promethium knife",
                        null, 0, null, RANGED, DUAL_WIELD,
                        noPotions(), 0, 90, 90, 0, null, false, 0, 0,
                        WeaponStyle.THROWN, EquipmentType.NONE),
                new BaseAbilityDamageFixture(
                        "Seren godbow, No Ammo",
                        null, 0, null, RANGED, TWO_HANDED,
                        noPotions(), 0, 92, 0, 0, null, false, 0, 0,
                        WeaponStyle.ARROW, EquipmentType.CHARGEBOW)
        );
    }

    @ParameterizedTest
    @MethodSource("fixtures")
    void baseAbilityDamageTests(BaseAbilityDamageFixture fixture) {
        assumeTrue(fixture.expected != null, () -> "Needs an in-game reading: " + fixture.provenance);

        CalculationContext context = contextFor(fixture);
        statPreparation.run(context.getSkills(), context.getBuffs());
        baseAbilityDamageModifier.apply(context);

        assertEquals(fixture.expected, context.getDamage().getBaseDamage(), fixture.tolerance, fixture.provenance);
    }

    private static CalculationContext contextFor(BaseAbilityDamageFixture fixture) {
        CalculationContext context = BaseCombatState.baseState();

        EquipmentSlot mainhand = context.getEquipment().getMainhand();
        mainhand.setDamageTier(fixture.mainHandTier);
        mainhand.setClazz(fixture.style);
        mainhand.setStyle(fixture.mainHandStyle);
        mainhand.setType(fixture.mainHandType);
        mainhand.setSlot(fixture.attackHandedness == TWO_HANDED ? Slots.TWOHANDED : Slots.MAINHAND);
        if (fixture.shardable) mainhand.getEffect().add(Effect.SHARDABLE);

        EquipmentSlot offhand = context.getEquipment().getOffhand();
        switch (fixture.attackHandedness) {
            case DUAL_WIELD -> {
                equipOffhand(offhand, fixture, EquipmentType.NONE);
                // A tier 90 off-hand next to a sharded main hand isn't shardable itself.
                if (fixture.shardable && fixture.offHandTier == fixture.mainHandTier) {
                    offhand.getEffect().add(Effect.SHARDABLE);
                }
            }
            case MAINHAND_AND_SHIELD -> equipOffhand(offhand, fixture, EquipmentType.SHIELD);
            case MAINHAND_AND_DEFENDER -> equipOffhand(offhand, fixture, EquipmentType.DEFENDER);
            case MAINHAND_ONLY, TWO_HANDED -> { }
        }

        // The body slot carries the bonus of all worn gear: the calculator only uses the total.
        EquipmentSlot body = context.getEquipment().getBody();
        switch (fixture.style) {
            case MELEE -> body.setStrength(fixture.armourBonus);
            case RANGED -> body.setRanged(fixture.armourBonus);
            case MAGIC -> body.setMagic(fixture.armourBonus);
            case NECROMANCY -> body.setNecromancy(fixture.armourBonus);
            case ALL -> throw new IllegalArgumentException("A fixture needs one combat style");
        }

        context.getEquipment().getAmmo().setDamageTier(fixture.ammoTier);
        context.getBuffs().setPotionBuffs(fixture.potionContext);

        Map<Perks, Integer> perks = new HashMap<>();
        if (fixture.equilibriumRank > 0) perks.put(Perks.EQUILIBRIUM, fixture.equilibriumRank);
        if (fixture.eruptiveRank > 0) perks.put(Perks.ERUPTIVE, fixture.eruptiveRank);
        context.getPerks().setPerk(perks);

        if (fixture.spell != null) {
            SpellContext spellContext = new SpellContext();
            spellContext.setSpell(fixture.spell);
            context.setSpellContext(spellContext);
        }

        return context;
    }

    private static void equipOffhand(EquipmentSlot offhand, BaseAbilityDamageFixture fixture, EquipmentType type) {
        offhand.setId(1L);
        offhand.setType(type);
        offhand.setClazz(fixture.style);
        offhand.setDamageTier(fixture.offHandTier);
    }
}
