package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.InvisibleAbilityModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.*;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Checks bonuses that multiply base damage without showing on the ability's tooltip.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Chaos_Roar">Chaos Roar</a>,
 * <a href="https://runescape.wiki/w/Ultimatums">Ultimatums</a>,
 * <a href="https://runescape.wiki/w/Wen_arrow">Wen arrow</a>,
 * <a href="https://runescape.wiki/w/Crumble_Undead">Crumble Undead</a>,
 * <a href="https://runescape.wiki/w/Scripture_of_Amascut">Scripture of Amascut</a>,
 * <a href="https://runescape.wiki/w/Consecrated_keris">Consecrated keris</a>,
 * <a href="https://runescape.wiki/w/Hexhunter_bow">Hexhunter bow</a>,
 * <a href="https://runescape.wiki/w/Inquisitor_staff">Inquisitor staff</a> and
 * <a href="https://runescape.wiki/w/Terrasaur_maul">Terrasaur maul</a>.
 */
class InvisibleAbilityModifierTests {

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void damageMultipliers(String name, CombatStyles style, AbilityId ability, Consumer<CalculationContext> setup, double[] multipliers) {
        CalculationContext context = BaseCombatState.baseState();
        context.setSpellContext(new SpellContext());
        context.getEquipment().getMainhand().setClazz(style);
        context.getEquipment().setCombatStyle(style);
        setup.accept(context);
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        List<AbilityHitsContext> hits = context.getAbility().getHits();
        hits.forEach(hit -> hit.setCurrentMax(10_000));

        new InvisibleAbilityModifier().apply(context);

        assertArrayEquals(multipliers, hits.stream().mapToDouble(hit -> hit.getCurrentMax() / 10_000.0).toArray(), 0.0002);
    }

    static Stream<Arguments> damageMultipliers() {
        double[] chaosRoarOnEveryBleedHit = new double[8];
        Arrays.fill(chaosRoarOnEveryBleedHit, 1.75);
        return Stream.of(
                multiplier("Chaos Roar boosts every hit of Hurricane", CombatStyles.MELEE, AbilityId.HURRICANE, c -> buff(c, BuffId.CHAOSROAR), 1.75, 1.75),
                multiplier("Chaos Roar boosts the first hit of Assault", CombatStyles.MELEE, AbilityId.ASSAULT, c -> buff(c, BuffId.CHAOSROAR), 1.75, 1, 1, 1),
                multiplier("Chaos Roar boosts every hit of a bleed", CombatStyles.MELEE, AbilityId.DISMEMBER, c -> buff(c, BuffId.CHAOSROAR), chaosRoarOnEveryBleedHit),
                multiplier("Chaos Roar doesn't boost magic", CombatStyles.MAGIC, AbilityId.SONICWAVE, c -> buff(c, BuffId.CHAOSROAR), 1),

                multiplier("Ultimatums 1 on an ultimate", CombatStyles.MELEE, AbilityId.METEORSTRIKE, c -> c.getPerks().getPerk().put(Perks.ULTIMATUMS, 1), 1.04),
                multiplier("Ultimatums 4 on an ultimate", CombatStyles.MELEE, AbilityId.METEORSTRIKE, c -> c.getPerks().getPerk().put(Perks.ULTIMATUMS, 4), 1.07),
                multiplier("Ultimatums 4 on a basic", CombatStyles.MAGIC, AbilityId.SONICWAVE, c -> c.getPerks().getPerk().put(Perks.ULTIMATUMS, 4), 1),

                multiplier("Wen arrows on an enhanced ability, 10 stacks", CombatStyles.RANGED, AbilityId.SNIPE, c -> wen(c, 10), 1.3),
                multiplier("Wen arrows on an enhanced ability, 9 stacks", CombatStyles.RANGED, AbilityId.SNIPE, c -> wen(c, 9), 1),
                multiplier("Wen arrows with a crossbow, 10 stacks", CombatStyles.RANGED, AbilityId.SNIPE, c -> {
                    wen(c, 10);
                    c.getEquipment().getMainhand().setStyle(WeaponStyle.BOLT);
                }, 1),
                multiplier("Wen arrows on a basic, 10 stacks", CombatStyles.RANGED, AbilityId.PIERCINGSHOT, c -> wen(c, 10), 1, 1),

                multiplier("Crumble Undead against undead", CombatStyles.MAGIC, AbilityId.SONICWAVE, c -> {
                    c.getSpellContext().setSpell(Spells.CRUMBLEUNDEAD);
                    target(c, TargetTags.UNDEAD);
                }, 1.3),
                multiplier("Crumble Undead against anything else", CombatStyles.MAGIC, AbilityId.SONICWAVE, c -> c.getSpellContext().setSpell(Spells.CRUMBLEUNDEAD), 1),

                multiplier("Scripture of Amascut, always active", CombatStyles.MAGIC, AbilityId.SONICWAVE, c -> amascut(c, 100), 1.1),
                multiplier("Scripture of Amascut, active half the time", CombatStyles.MAGIC, AbilityId.SONICWAVE, c -> amascut(c, 50), 1.05),

                multiplier("Keris against kalphites", CombatStyles.MELEE, AbilityId.METEORSTRIKE, c -> weapon(c, TargetTags.KERIS, Effect.KERIS), 1.333),
                multiplier("Keris against followers of Amascut", CombatStyles.MELEE, AbilityId.METEORSTRIKE, c -> weapon(c, TargetTags.CONSECRATEDKERIS, Effect.KERIS), 1),
                multiplier("Consecrated keris against followers of Amascut", CombatStyles.MELEE, AbilityId.METEORSTRIKE,
                        c -> weapon(c, TargetTags.CONSECRATEDKERIS, Effect.KERIS, Effect.KERISPLUS), 1.333),

                multiplier("Hexhunter bow against magic targets", CombatStyles.RANGED, AbilityId.SNIPE, c -> weapon(c, TargetTags.HEXHUNTER, Effect.HEX), 1.175),
                multiplier("Hexhunter bow without its enchantment", CombatStyles.RANGED, AbilityId.SNIPE, c -> {
                    weapon(c, TargetTags.HEXHUNTER, Effect.HEX);
                    c.getBuffs().getBuffSet().remove(BuffId.ENCHANTMENTOFDISPELLING);
                }, 1.125),
                multiplier("Hexhunter bow against melee targets", CombatStyles.RANGED, AbilityId.SNIPE, c -> weapon(c, TargetTags.INQUISITOR, Effect.HEX), 1),
                multiplier("Inquisitor staff against melee targets", CombatStyles.MAGIC, AbilityId.SONICWAVE, c -> weapon(c, TargetTags.INQUISITOR, Effect.HEX), 1.175),
                multiplier("Inquisitor staff against ranged targets", CombatStyles.MAGIC, AbilityId.SONICWAVE, c -> weapon(c, TargetTags.TERRASAUR, Effect.HEX), 1),
                multiplier("Terrasaur maul against ranged targets", CombatStyles.MELEE, AbilityId.METEORSTRIKE, c -> weapon(c, TargetTags.TERRASAUR, Effect.HEX), 1.175),
                multiplier("Terrasaur maul against magic targets", CombatStyles.MELEE, AbilityId.METEORSTRIKE, c -> weapon(c, TargetTags.HEXHUNTER, Effect.HEX), 1)
        );
    }

    private static Arguments multiplier(String name, CombatStyles style, AbilityId ability, Consumer<CalculationContext> setup, double... multipliers) {
        return arguments(name, style, ability, setup, multipliers);
    }

    private static void buff(CalculationContext context, BuffId buff) {
        context.getBuffs().getBuffSet().add(buff);
    }

    private static void target(CalculationContext context, TargetTags tag) {
        context.getTarget().getTags().add(tag);
    }

    private static void weapon(CalculationContext context, TargetTags target, Effect... effects) {
        context.getEquipment().getMainhand().getEffect().addAll(List.of(effects));
        target(context, target);
    }

    private static void wen(CalculationContext context, int stacks) {
        context.getEquipment().getMainhand().setStyle(WeaponStyle.ARROW);
        context.getEquipment().getAmmo().getEffect().add(Effect.WENARROWS);
        context.getBuffs().getBuffStacks().put(BuffId.WENSTACKS, stacks);
    }

    private static void amascut(CalculationContext context, int uptime) {
        context.getEquipment().getPocket().getEffect().add(Effect.AMASCUTBOOK);
        context.getBuffs().getBuffStacks().put(BuffId.BOOKUPTIME, uptime);
    }
}
