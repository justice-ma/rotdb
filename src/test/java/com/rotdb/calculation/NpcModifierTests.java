package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.HitResult;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.NpcModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;
import com.rotdb.shared.combat.domain.model.enums.Perks;
import com.rotdb.shared.combat.domain.model.enums.Slots;
import com.rotdb.shared.combat.domain.model.enums.TargetTags;
import com.rotdb.shared.combat.domain.model.enums.WeaponStyle;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Checks boosts that depend on the target, or that apply when the hit lands.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30 and 2026-12-31), not from in-game readings. The order
 * comes from its <a href="https://runescape.wiki/w/Ability_damage#On-NPC">Ability damage</a> page, and each value from the
 * page of the boost itself. Which abilities are bleeds comes from its list of
 * <a href="https://runescape.wiki/w/Template:Bleed_abilities">bleed abilities</a>. {@link TrainingDummyReadingTests} has
 * the in-game readings, for Vulnerability, Haunted, the gloves of passage and the scrimshaw of cruelty.
 */
class NpcModifierTests {

    /** After Rend, the target takes more damage from bleeds. The Enchantment of agony only improves the enhanced gloves. */
    @ParameterizedTest(name = "enhanced: {0}, agony: {1}: {2}")
    @CsvSource({"false, false, 1200", "true, false, 1200", "true, true, 1250", "false, true, 1200"})
    void glovesOfPassageBoostBleeds(boolean enhanced, boolean agony, int expected) {
        CalculationContext context = afterRend(CombatStyles.MELEE);
        if (enhanced) context.getEquipment().getGloves().getEffect().add(Effect.ENHANCED);
        if (!agony) context.getBuffs().getBuffSet().remove(BuffId.ENCHANTMENTOFAGONY);

        for (AbilityHitsContext hit : damageOverTime(context, AbilityId.DISMEMBER)) assertEquals(expected, hit.getNonCritMin());
    }

    /** Other damage over time isn't a bleed. BloatInjectorTests checks Bloat. */
    @ParameterizedTest(name = "{1}: {2}")
    @CsvSource({
            "MELEE, DISMEMBER, 1200", "MELEE, SLAUGHTER, 1200", "MELEE, MASSACRE, 1200", "RANGED, PHANTOMSTRIKE, 1200",
            "MAGIC, COMBUST, 1000", "MAGIC, CORRUPTIONBLAST, 1000", "RANGED, CORRUPTIONSHOT, 1000"
    })
    void glovesOfPassageOnlyBoostBleeds(CombatStyles style, AbilityId ability, int expected) {
        CalculationContext context = afterRend(style);
        context.getBuffs().getBuffSet().remove(BuffId.ENCHANTMENTOFAGONY);

        List<AbilityHitsContext> hits = damageOverTime(context, ability);

        assertFalse(hits.isEmpty());
        for (AbilityHitsContext hit : hits) assertEquals(expected, hit.getNonCritMin());
    }

    /** Curse doesn't stack with Vulnerability. */
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"'', 10000", "VULNED, 11000", "CURSED, 10500", "VULNED CURSED, 11000", "CROESUSSPORED, 11000"})
    void debuffsOnTheTarget(String debuffs, int expected) {
        CalculationContext context = fighting(CombatStyles.MELEE);
        for (String debuff : debuffs.split(" ")) if (!debuff.isEmpty()) context.getBuffs().getBuffSet().add(BuffId.valueOf(debuff));

        assertEquals(expected, hitOf10000(context, AbilityId.MELEEAUTO));
    }

    /** The box only helps in the Wilderness, from its second tier. */
    @ParameterizedTest(name = "tier {0}: {1}")
    @CsvSource({"0, 10000", "1, 10000", "2, 10500", "3, 10600", "4, 10700", "5, 10800", "6, 10900"})
    void infernalPuzzleBox(int tier, int expected) {
        CalculationContext context = fighting(CombatStyles.MELEE);
        context.getBuffs().getBuffStacks().put(BuffId.PUZZLEBOX, tier);

        assertEquals(expected, hitOf10000(context, AbilityId.MELEEAUTO));
    }

    @ParameterizedTest(name = "rank {0} on {1}: {2}")
    @CsvSource({"1, SPIDER, 10200", "2, SPIDER, 10300", "2, DRAGON, 10000"})
    void nopeNopeNopeOnlyWorksOnSpiders(int rank, TargetTags target, int expected) {
        CalculationContext context = fighting(CombatStyles.MELEE);
        context.getTarget().getTags().add(target);
        context.getBuffs().getBuffStacks().put(BuffId.NOPENOPENOPE, rank);

        assertEquals(expected, hitOf10000(context, AbilityId.MELEEAUTO));
    }

    @ParameterizedTest(name = "{0} stacks, {1}: {2}")
    @CsvSource({"1, MELEEAUTO, 12000", "6, MELEEAUTO, 22000", "6, OVERPOWER, 10000"})
    void guardiansTriumphOnlyBoostsBasicAbilities(int stacks, AbilityId ability, int expected) {
        CalculationContext context = fighting(CombatStyles.MELEE);
        context.getBuffs().getBuffStacks().put(BuffId.GUARDIANSTRIUMPH, stacks);

        assertEquals(expected, hitOf10000(context, ability));
    }

    /** The perk gives 7% and the ability 15%. They are separate steps, so they multiply. */
    @ParameterizedTest(name = "{0} and {1} on {2}: {3}")
    @CsvSource({
            "UNDEADSLAYER, , UNDEAD, 10700", "DRAGONSLAYER, , DRAGON, 10700", "DEMONSLAYER, , DEMON, 10700",
            "UNDEADSLAYER, , DRAGON, 10000", "DRAGONSLAYER, , DEMON, 10000", "DEMONSLAYER, , UNDEAD, 10000",
            ", UNDEADSLAYERSIGIL, UNDEAD, 11500", ", DRAGONSLAYERSIGIL, DRAGON, 11500", ", DEMONSLAYERSIGIL, DEMON, 11500",
            ", UNDEADSLAYERSIGIL, DRAGON, 10000", "UNDEADSLAYER, UNDEADSLAYERSIGIL, UNDEAD, 12305"
    })
    void slayerPerksAndAbilities(Perks perk, BuffId slayerAbility, TargetTags target, int expected) {
        CalculationContext context = fighting(CombatStyles.MELEE);
        context.getTarget().getTags().add(target);
        if (perk != null) context.getPerks().getPerk().put(perk, 1);
        if (slayerAbility != null) context.getBuffs().getBuffSet().add(slayerAbility);

        assertEquals(expected, hitOf10000(context, AbilityId.MELEEAUTO));
    }

    @ParameterizedTest(name = "{0} with {1}, superior: {2}: {3}")
    @CsvSource({
            "RANGED, CRUELTYSCRIM, false, 10500", "RANGED, CRUELTYSCRIM, true, 10666", "MAGIC, ELEMENTSSCRIM, false, 10500",
            "MAGIC, ELEMENTSSCRIM, true, 10666", "MAGIC, CRUELTYSCRIM, true, 10000", "RANGED, ELEMENTSSCRIM, true, 10000"
    })
    void scrimshawsBoostOneCombatStyle(CombatStyles style, Effect scrimshaw, boolean superior, int expected) {
        CalculationContext context = fighting(style);
        context.getEquipment().getPocket().getEffect().add(scrimshaw);
        if (superior) context.getEquipment().getPocket().getEffect().add(Effect.SUPERIOR);

        assertEquals(expected, hitOf10000(context, style == CombatStyles.MAGIC ? AbilityId.MAGICAUTO : AbilityId.RANGEDAUTO));
    }

    /** Only sanguine creatures take 50% more. SplitSoulInjectorTests has an in-game reading on one. */
    @ParameterizedTest(name = "on {0}: {1}")
    @CsvSource({"SANGUINE, 15000", "UNDEAD, 10000"})
    void havensilverOnlyBoostsHitsOnSanguineCreatures(TargetTags target, int expected) {
        assertEquals(expected, hitOf10000(withHavensilverBolts(WeaponStyle.BOLT, target), AbilityId.RANGEDAUTO));
    }

    /** Bolts need a crossbow, and spirits don't fire them (project owner, 2026-12-31). */
    @Test
    void havensilverBoltsOnlyBoostTheCrossbowsOwnHits() {
        assertEquals(10_000, hitOf10000(withHavensilverBolts(WeaponStyle.ARROW, TargetTags.SANGUINE), AbilityId.RANGEDAUTO));
        assertEquals(10_000,
                hitOf10000(withHavensilverBolts(WeaponStyle.BOLT, TargetTags.SANGUINE), AbilityId.CONJURESKELETONWARRIOR));
    }

    private static CalculationContext withHavensilverBolts(WeaponStyle weapon, TargetTags target) {
        CalculationContext context = fighting(CombatStyles.RANGED);
        context.getTarget().getTags().add(target);
        context.getEquipment().getMainhand().setStyle(weapon);
        context.getEquipment().getAmmo().getEffect().add(Effect.HAVENSILVER);
        return context;
    }

    /**
     * From 10 stacks, magic hits gain 3 damage per stack and the player's Magic level, here 120. The Roar of Awakening or
     * the Ode to Deceit is enough: it is the set's bonus for one item.
     */
    @ParameterizedTest(name = "{0} stacks, main hand: {1}, off-hand: {2}: {3}")
    @CsvSource({
            "0, true, true, 10000", "9, true, true, 10000", "10, true, true, 10150", "100, true, true, 10420",
            "10, true, false, 10150", "10, false, true, 10150", "100, false, false, 10000"
    })
    void essenceCorruptionNeedsTenStacksAndOneWeapon(int stacks, boolean mainhand, boolean offhand, int expected) {
        CalculationContext context = fighting(CombatStyles.MAGIC);
        if (mainhand) context.getEquipment().getMainhand().getEffect().add(Effect.SONGOFDESTRUCTION);
        if (offhand) context.getEquipment().getOffhand().getEffect().add(Effect.SONGOFDESTRUCTION);
        context.getBuffs().getBuffStacks().put(BuffId.ESSENCECORRUPTIONSTACKS, stacks);

        assertEquals(expected, hitOf10000(context, AbilityId.MAGICAUTO));
    }

    /** 10% more, up to 20% of ability damage, or 15% and 30% with the Devourer's nexus. */
    @ParameterizedTest(name = "{0} ability damage, nexus: {1}: {2}")
    @CsvSource({"10000, false, 11000", "2000, false, 10400", "10000, true, 11500", "2000, true, 10600"})
    void hauntedHasACap(int abilityDamage, boolean nexus, int expected) {
        CalculationContext context = fighting(CombatStyles.NECROMANCY);
        context.getDamage().setBaseDamage(abilityDamage);
        context.getBuffs().getBuffSet().add(BuffId.HAUNTED);
        if (nexus) context.getEquipment().getQuiver().getEffect().add(Effect.DEVOURERSNEXUS);

        assertEquals(expected, hitOf10000(context, AbilityId.NECROMANCYAUTO));
    }

    /**
     * Death Spark's double damage and Living Death's 50% on Finger of Death come long before Haunted in the wiki's order,
     * so Haunted's cap of 20% ability damage counts for the whole hit. At 10,000 ability damage the highest critical
     * strikes are 2 x 11,000 x 1.5 and 33,000 x 1.5 x 1.5, plus 2,000.
     */
    @ParameterizedTest(name = "{0}: {2}")
    @CsvSource({"NECROMANCYAUTO, DEATHSPARK, 35000", "FINGEROFDEATH, LIVINGDEATH, 76250"})
    void hauntedCapCountsForTheWholeHit(AbilityId ability, BuffId boost, int expected) {
        CalculationContext state = fighting(CombatStyles.NECROMANCY);
        state.getEquipment().getMainhand().setSlot(Slots.MAINHAND);
        state.getBuffs().getBuffSet().add(BuffId.HAUNTED);
        if (boost == BuffId.DEATHSPARK) state.getBuffs().getBuffStacks().put(boost, 5);
        else state.getBuffs().getBuffSet().add(boost);

        DamageRequest request = new DamageRequest();
        request.setAbilityId(ability);
        request.setBaseAbilityDamage(10_000);
        request.setHitCapMode(HitCapMode.UNCAPPED);
        request.setEquipment(state.getEquipment());
        request.setBuffs(state.getBuffs());
        request.setTarget(state.getTarget());
        request.setSkills(state.getSkills());
        request.setPerks(state.getPerks());
        request.setFamiliar(state.getFamiliar());
        request.setSelectedPrayers(state.getPrayer());
        request.setSpell(new SpellContext());
        HitResult hit = new CalculationEngine().calculateAbilityDamageFromBaseAbilityDamage(request).getHit().getFirst();

        assertEquals(expected, hit.getHitMaxCrit());
    }

    private static CalculationContext fighting(CombatStyles style) {
        CalculationContext context = BaseCombatState.baseState();
        context.getEquipment().setCombatStyle(style);
        context.getEquipment().getMainhand().setClazz(style);
        context.getSkills().setBoostedMagic(120);
        return context;
    }

    /** Runs only this step, on a first hit of 10,000 damage. */
    private static int hitOf10000(CalculationContext context, AbilityId ability) {
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        AbilityHitsContext hit = context.getAbility().getHits().getFirst();
        hit.setNonCritMin(10_000);
        hit.setNonCritMax(10_000);

        new NpcModifier().apply(context);

        return hit.getNonCritMin();
    }

    private static CalculationContext afterRend(CombatStyles style) {
        CalculationContext context = BaseCombatState.baseState();
        context.getEquipment().setCombatStyle(style);
        context.getEquipment().getMainhand().setClazz(style);
        context.getSkills().setBoostedMagic(120);
        context.getBuffs().getBuffSet().add(BuffId.SMASH);
        context.getEquipment().getGloves().getEffect().add(Effect.GLOVESOFPASSAGE);
        return context;
    }

    /** Gives every hit 1,000 damage before the step runs. */
    private static List<AbilityHitsContext> damageOverTime(CalculationContext context, AbilityId ability) {
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            hit.setNonCritMin(1_000);
            hit.setNonCritMax(1_000);
        }

        new NpcModifier().apply(context);

        return context.getAbility().getHits().stream().filter(AbilityHitsContext::isDot).toList();
    }
}
