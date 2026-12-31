package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.EffectiveStatsRequest;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.CriticalStrikeModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.*;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Checks critical strike chance and damage.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Critical_strike">Critical strike</a> and
 * <a href="https://runescape.wiki/w/Concentrated_Blast">Concentrated Blast</a>.
 */
class CriticalStrikeModifierTests {

    /** Sonic Wave, Piercing Shot and so on have no critical strike bonus of their own. */
    @ParameterizedTest(name = "{0}: {3}% chance, {4}% damage")
    @MethodSource
    void bonusesFromGearPerksAndBuffs(String name, CombatStyles style, Consumer<CalculationContext> setup,
                                      double chance, double damage) {
        CalculationContext context = contextFor(style);
        setup.accept(context);

        AbilityHitsContext hit = hitsAfterModifier(context, plainAbility(style)).getFirst();

        assertCrit(chance, damage, hit);
    }

    static Stream<Arguments> bonusesFromGearPerksAndBuffs() {
        return Stream.of(
                crit("No bonuses", CombatStyles.MAGIC, c -> {}, 10, 50),
                crit("Biting 4 on level 20 gear", CombatStyles.MAGIC, c -> c.getPerks().getPerk().put(Perks.BITING, 4), 18.8, 50),
                crit("Biting 4 below level 20", CombatStyles.MAGIC, c -> {
                    c.getPerks().getPerk().put(Perks.BITING, 4);
                    c.getPerks().setEquipmentLevel20(false);
                }, 18, 50),
                crit("Warpriest of Tuska, 2 pieces", CombatStyles.MELEE, c -> wear(c, Effect.WARPRIESTOFTUSKA, 2), 10, 50),
                crit("Warpriest of Tuska, 3 pieces", CombatStyles.MELEE, c -> wear(c, Effect.WARPRIESTOFTUSKA, 3), 13, 50),
                crit("Warpriest of Tuska, 6 pieces", CombatStyles.MELEE, c -> wear(c, Effect.WARPRIESTOFTUSKA, 6), 16, 50),
                crit("Anima core of Sliske, 3 pieces", CombatStyles.MAGIC, c -> wear(c, Effect.ANIMACOREOFSLISKE, 3), 16, 50),
                crit("Tectonic, 3 pieces", CombatStyles.MAGIC, c -> wear(c, Effect.TECTONIC, 3), 13, 50),
                crit("Elite tectonic, 3 pieces", CombatStyles.MAGIC, c -> wear(c, Effect.ELITETECTONIC, 3), 16, 50),
                crit("Tumeken's, 5 pieces", CombatStyles.MAGIC, c -> wear(c, Effect.TUMEKENS, 5), 10, 50),
                crit("Tumeken's, 5 pieces in Sunshine", CombatStyles.MAGIC, c -> {
                    wear(c, Effect.TUMEKENS, 5);
                    buff(c, BuffId.SUNSHINE);
                }, 17.5, 50),
                crit("Dracolich, 3 pieces after Rapid Fire", CombatStyles.RANGED, c -> {
                    wear(c, Effect.DRACOLICH, 3);
                    buff(c, BuffId.RAPIDFIREBUFF);
                }, 30, 50),
                crit("Elite Dracolich, 3 pieces after Rapid Fire", CombatStyles.RANGED, c -> {
                    wear(c, Effect.ELITEDRACOLICH, 3);
                    buff(c, BuffId.RAPIDFIREBUFF);
                }, 50, 50),
                crit("Chaotic grimoire", CombatStyles.MAGIC, c -> pocket(c, Effect.CHAOTICGRIMOIRE), 17, 50),
                crit("Erethdor's grimoire", CombatStyles.MAGIC, c -> pocket(c, Effect.GRIMOIRE), 22, 50),
                crit("Reaver's ring", CombatStyles.MAGIC, c -> ring(c, Effect.REAVERSRING), 15, 50),
                crit("Champion's ring without its enchantment", CombatStyles.MELEE, c -> {
                    ring(c, Effect.CHAMPIONSRING);
                    stacks(c, BuffId.BLEEDS, 4);
                    c.getBuffs().getBuffSet().remove(BuffId.ENCHANTMENTOFHEROISM);
                }, 13, 50),
                crit("Champion's ring with its enchantment, 4 bleeds", CombatStyles.MELEE, c -> {
                    ring(c, Effect.CHAMPIONSRING);
                    stacks(c, BuffId.BLEEDS, 4);
                }, 14, 56),
                crit("Champion's ring, no bleeds", CombatStyles.MELEE, c -> ring(c, Effect.CHAMPIONSRING), 10, 50),
                crit("Stalker's ring without its enchantment", CombatStyles.RANGED, c -> {
                    ring(c, Effect.STALKERSRING);
                    c.getBuffs().getBuffSet().remove(BuffId.ENCHANTMENTOFSHADOWS);
                }, 13, 50),
                crit("Stalker's ring with its enchantment", CombatStyles.RANGED, c -> ring(c, Effect.STALKERSRING), 14, 53),
                crit("Stalker's ring with a crossbow", CombatStyles.RANGED, c -> {
                    ring(c, Effect.STALKERSRING);
                    c.getEquipment().getMainhand().setStyle(WeaponStyle.BOLT);
                }, 10, 50),
                // The update of 2 March 2026 removed their 3%
                crit("Deathspore arrows", CombatStyles.RANGED,
                        c -> c.getEquipment().getAmmo().getEffect().add(Effect.DEATHSPOREARROWS), 10, 50),
                crit("Kal'gerion demon", CombatStyles.MAGIC, c -> c.getFamiliar().setName(Familiars.KALGERIONDEMON), 11, 50),
                crit("Kal'gerion scroll", CombatStyles.MAGIC, c -> buff(c, BuffId.KALG), 15, 50),
                crit("Eclipsed Soul", CombatStyles.MAGIC, c -> buff(c, BuffId.ECLIPSEDSOUL), 14, 50),
                crit("After Concentrated Blast", CombatStyles.MAGIC, c -> buff(c, BuffId.CONCENTRATEDBLASTBUFF), 25, 50),
                crit("After Concentrated Blast with Runic Charge", CombatStyles.MAGIC, c -> {
                    buff(c, BuffId.CONCENTRATEDBLASTBUFF);
                    buff(c, BuffId.RUNICCHARGE);
                }, 55, 50),
                crit("After Greater Concentrated Blast", CombatStyles.MAGIC, c -> buff(c, BuffId.GREATERCONCENTRATEDBLASTBUFF), 31, 50),
                crit("After Greater Concentrated Blast with Runic Charge", CombatStyles.MAGIC, c -> {
                    buff(c, BuffId.GREATERCONCENTRATEDBLASTBUFF);
                    buff(c, BuffId.RUNICCHARGE);
                }, 61, 50),
                crit("Channelled Might", CombatStyles.MAGIC, c -> buff(c, BuffId.ASPHYXIATEBUFF), 10, 65),
                crit("Smoke Cloud with magic", CombatStyles.MAGIC, c -> buff(c, BuffId.SMOKECLOUDED), 10, 65),
                crit("Smoke Cloud with ranged", CombatStyles.RANGED, c -> buff(c, BuffId.SMOKECLOUDED), 10, 56)
        );
    }

    @Test
    void fracturedStaffAddsARangeOfCritDamage() {
        CalculationContext context = contextFor(CombatStyles.MAGIC);
        context.getEquipment().getMainhand().getEffect().add(Effect.FSOA);

        AbilityHitsContext hit = hitsAfterModifier(context, AbilityId.SONICWAVE).getFirst();

        assertEquals(65, hit.getMinCritDamage() * 100, 1e-9);
        assertEquals(75, hit.getMaxCritDamage() * 100, 1e-9);
    }

    /** Critical strike damage comes from the level of the style being used, and Strength for melee. */
    @ParameterizedTest(name = "level {0}: {1}%")
    @CsvSource({"1, 10", "19, 10", "20, 15", "30, 20", "40, 25", "50, 30", "60, 35", "70, 40", "80, 45", "89, 45", "90, 50", "120, 50"})
    void critDamageGrowsWithLevel(int level, double damage) {
        CalculationContext context = contextFor(CombatStyles.NECROMANCY);
        context.getSkills().setBaseNecromancy(level);

        assertCrit(10, damage, hitsAfterModifier(context, AbilityId.FINGEROFDEATH).getFirst());
    }

    @Test
    void critDamageUsesTheLevelOfTheStyleBeingUsed() {
        CalculationContext melee = contextFor(CombatStyles.MELEE);
        melee.getSkills().setBaseStrength(50);
        CalculationContext ranged = contextFor(CombatStyles.RANGED);
        ranged.getSkills().setBaseRanged(50);
        CalculationContext magic = contextFor(CombatStyles.MAGIC);
        magic.getSkills().setBaseMagic(50);

        assertAll(
                () -> assertCrit(10, 30, hitsAfterModifier(melee, plainAbility(CombatStyles.MELEE)).getFirst()),
                () -> assertCrit(10, 30, hitsAfterModifier(ranged, plainAbility(CombatStyles.RANGED)).getFirst()),
                () -> assertCrit(10, 30, hitsAfterModifier(magic, plainAbility(CombatStyles.MAGIC)).getFirst()));
    }

    /** Each hit raises the chance of the hits after it. Runic Charge adds another 10% for each hit. */
    @ParameterizedTest(name = "{0}, Runic Charge {1}")
    @CsvSource({
            "CONCENTRATEDBLAST, false, 10, 15, 20",
            "CONCENTRATEDBLAST, true, 10, 25, 40",
            "GREATERCONCENTRATEDBLAST, false, 10, 17, 24",
            "GREATERCONCENTRATEDBLAST, true, 10, 27, 44"
    })
    void concentratedBlastRaisesItsOwnCritChance(AbilityId ability, boolean runicCharge, double first, double second, double third) {
        CalculationContext context = contextFor(CombatStyles.MAGIC);
        if (runicCharge) buff(context, BuffId.RUNICCHARGE);

        assertChances(hitsAfterModifier(context, ability), first, second, third);
    }

    @Test
    void channellersRingGrowsWithEachChannelledHit() {
        CalculationContext context = contextFor(CombatStyles.MAGIC);
        ring(context, Effect.CHANNELLERSRING);

        List<AbilityHitsContext> hits = hitsAfterModifier(context, AbilityId.ASPHYXIATE);

        assertCrit(14, 52.5, hits.get(0));
        assertCrit(18, 55, hits.get(1));
        assertCrit(22, 57.5, hits.get(2));
        assertCrit(26, 60, hits.get(3));
    }

    @Test
    void abilitiesWithTheirOwnCritBonuses() {
        for (AbilityHitsContext hit : hitsAfterModifier(contextFor(CombatStyles.MAGIC), AbilityId.WILDMAGIC)) assertCrit(20, 70, hit);

        List<AbilityHitsContext> flurry = hitsAfterModifier(contextFor(CombatStyles.MELEE), AbilityId.THEFINALFLURRY);
        assertCrit(35, 75, flurry.get(0));
        assertCrit(35, 75, flurry.get(1));
        assertCrit(60, 100, flurry.get(2));

        CalculationContext noFear = contextFor(CombatStyles.MELEE);
        stacks(noFear, BuffId.NOFEAR, 2);
        assertCrit(50, 50, hitsAfterModifier(noFear, AbilityId.METEORSTRIKE).getFirst());
    }

    @Test
    void furyOnlyHelpsTheFirstHit() {
        CalculationContext fury = contextFor(CombatStyles.MELEE);
        buff(fury, BuffId.FURYBUFF);
        assertChances(hitsAfterModifier(fury, AbilityId.ASSAULT), 35, 10, 10, 10);

        CalculationContext greaterFury = contextFor(CombatStyles.MELEE);
        buff(greaterFury, BuffId.GREATERFURYBUFF);
        List<AbilityHitsContext> hits = hitsAfterModifier(greaterFury, AbilityId.ASSAULT);
        assertTrue(hits.getFirst().isForcedCrit());
        for (AbilityHitsContext hit : hits.subList(1, hits.size())) {
            assertFalse(hit.isForcedCrit());
            assertCrit(10, 50, hit);
        }
    }

    @Test
    void tendrilsAlwaysCrit() {
        for (AbilityHitsContext hit : hitsAfterModifier(contextFor(CombatStyles.MAGIC), AbilityId.SMOKETENDRILS)) assertTrue(hit.isForcedCrit());
        assertTrue(hitsAfterModifier(contextFor(CombatStyles.RANGED), AbilityId.SHADOWTENDRILS).getFirst().isForcedCrit());
    }

    @Test
    void equilibriumAndConjuresNeverCrit() {
        CalculationContext equilibrium = contextFor(CombatStyles.MAGIC);
        equilibrium.getPerks().getPerk().put(Perks.EQUILIBRIUM, 1);

        assertChances(hitsAfterModifier(equilibrium, AbilityId.WILDMAGIC), 0, 0);
        assertChances(hitsAfterModifier(contextFor(CombatStyles.NECROMANCY), AbilityId.CONJURESKELETONWARRIOR), 0);
    }

    private static List<AbilityHitsContext> hitsAfterModifier(CalculationContext context, AbilityId ability) {
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        context.setEffectiveStatsResult(new CalculationEngine().calculateEffectiveStats(new EffectiveStatsRequest(
                context.getBuffs(), context.getSkills(), context.getEquipment(), context.getFamiliar(), context.getPerks())));

        new CriticalStrikeModifier().apply(context);

        return context.getAbility().getHits();
    }

    private static CalculationContext contextFor(CombatStyles style) {
        CalculationContext context = BaseCombatState.baseState();
        context.getEquipment().getMainhand().setClazz(style);
        if (style == CombatStyles.RANGED) context.getEquipment().getMainhand().setStyle(WeaponStyle.ARROW);
        return context;
    }

    private static AbilityId plainAbility(CombatStyles style) {
        return switch (style) {
            case MELEE -> AbilityId.HURRICANE;
            case RANGED -> AbilityId.PIERCINGSHOT;
            case NECROMANCY -> AbilityId.FINGEROFDEATH;
            default -> AbilityId.SONICWAVE;
        };
    }

    private static void assertCrit(double chance, double damage, AbilityHitsContext hit) {
        assertEquals(chance, hit.getCritChanceModifier() * 100, 1e-9, "critical strike chance");
        assertEquals(damage, hit.getCritDamageModifier() * 100, 1e-9, "critical strike damage");
    }

    private static void assertChances(List<AbilityHitsContext> hits, double... chances) {
        assertArrayEquals(chances, hits.stream().mapToDouble(hit -> hit.getCritChanceModifier() * 100).toArray(), 1e-9);
    }

    private static Arguments crit(String name, CombatStyles style, Consumer<CalculationContext> setup, double chance, double damage) {
        return arguments(name, style, setup, chance, damage);
    }

    private static void buff(CalculationContext context, BuffId buff) {
        context.getBuffs().getBuffSet().add(buff);
    }

    private static void stacks(CalculationContext context, BuffId buff, int stacks) {
        context.getBuffs().getBuffStacks().put(buff, stacks);
    }

    private static void ring(CalculationContext context, Effect effect) {
        context.getEquipment().getRing().getEffect().add(effect);
    }

    private static void pocket(CalculationContext context, Effect effect) {
        context.getEquipment().getPocket().getEffect().add(effect);
    }

    private static void wear(CalculationContext context, Effect set, int pieces) {
        EquipmentModel equipment = context.getEquipment();
        List<EquipmentSlot> slots = List.of(equipment.getHead(), equipment.getBody(), equipment.getLegs(),
                equipment.getBoots(), equipment.getGloves(), equipment.getCape());
        slots.subList(0, pieces).forEach(slot -> slot.getEffect().add(set));
    }
}
