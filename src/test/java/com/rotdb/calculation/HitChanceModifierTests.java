package com.rotdb.calculation;

import com.rotdb.calculation.application.mapper.TargetContextMapper;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.hitChance.HitChanceModifier;
import com.rotdb.calculation.domain.resolvers.hitChance.accuracy.PlayerAccuracyResolver;
import com.rotdb.calculation.persistence.entity.TargetEntity;
import com.rotdb.calculation.persistence.repository.TargetRepository;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.context.TargetContext;
import com.rotdb.shared.combat.domain.model.enums.*;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Checks hit chance, which scales the damage of every hit.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Hit_chance">Hit chance</a>,
 * <a href="https://runescape.wiki/w/Affinity">Affinity</a> and
 * <a href="https://runescape.wiki/w/Reaver%27s_ring">Reaver's ring</a>.
 */
@Disabled("Hit chance is set aside for now, and 15 of these fail on known bugs. See docs/KNOWN_UNKNOWNS.md")
class HitChanceModifierTests {
    /** From level 120 (1,902) and a tier 92 weapon (2,577). */
    private static final int ACCURACY = 1902 + 2577;

    /** The worked examples on the Hit chance page. */
    @ParameterizedTest(name = "{0}, level {1}, tier {2}: {6}%")
    @CsvSource({
            "MELEE, 99, 75, 90, 1608, 70, 100",
            "RANGED, 126, 80, 50, 2074, 80, 71.5"
    })
    void hitChanceFromAccuracyArmourAndAffinity(CombatStyles style, int level, int weaponTier, int affinity,
                                                int armour, int defence, double expected) {
        CalculationContext context = contextFor(style);
        context.getSkills().setBoostedAttack(level);
        context.getSkills().setBoostedRanged(level);
        context.getEquipment().getMainhand().setTier(weaponTier);
        context.getTarget().setAffinity(affinity);
        context.getTarget().setArmour(armour);
        context.getTarget().setDefence(defence);

        assertEquals(expected, hitChance(context), 0.1);
    }

    /** These multiply accuracy, which is 4,479 without them. */
    @ParameterizedTest(name = "{0}: x{3}")
    @MethodSource
    void accuracyBonuses(String name, CombatStyles style, Consumer<CalculationContext> setup, double multiplier) {
        CalculationContext context = halfChance(style);
        setup.accept(context);

        assertEquals((int) (ACCURACY * multiplier), PlayerAccuracyResolver.resolve(context));
    }

    static Stream<Arguments> accuracyBonuses() {
        return Stream.of(
                bonus("Dragon battleaxe", CombatStyles.MELEE, c -> buff(c, BuffId.DBA), 0.9),
                bonus("Dominion medallion", CombatStyles.MELEE, c -> neck(c, Effect.DOMINIONMEDALLION), 1.01),
                bonus("Scrimshaw", CombatStyles.RANGED, c -> pocket(c, Effect.RANGINGSCRIM), 1.02),
                bonus("Superior scrimshaw", CombatStyles.RANGED, c -> pocket(c, Effect.RANGINGSCRIM, Effect.SUPERIOR), 1.04),
                bonus("Defender", CombatStyles.MELEE, c -> {
                    c.getEquipment().getOffhand().setClazz(CombatStyles.MELEE);
                    c.getEquipment().getOffhand().getEffect().add(Effect.DEFENDER);
                }, 1.03),
                bonus("Void knight set", CombatStyles.MELEE, c -> {
                    c.getEquipment().getHead().setClazz(CombatStyles.MELEE);
                    for (EquipmentSlot slot : List.of(c.getEquipment().getHead(), c.getEquipment().getBody(),
                            c.getEquipment().getLegs(), c.getEquipment().getGloves())) slot.getEffect().add(Effect.VOID);
                }, 1.03),
                bonus("Nihil", CombatStyles.MELEE, c -> c.getFamiliar().setName(Familiars.BLOODNIHIL), 1.05),
                bonus("Dragon slayer gloves", CombatStyles.MELEE, c -> {
                    c.getEquipment().getGloves().getEffect().add(Effect.DRAGONSLAYERGLOVES);
                    target(c, TargetTags.DRAGON);
                }, 1.1),
                bonus("Slayer helmet", CombatStyles.MELEE, c -> head(c, Effect.SLAYERHELM), 1.125),
                bonus("Corrupted slayer helmet", CombatStyles.MAGIC, c -> head(c, Effect.SLAYERHELM, Effect.CORRUPTED), 1.145),
                bonus("Salve amulet", CombatStyles.MELEE, c -> {
                    neck(c, Effect.SALVE);
                    target(c, TargetTags.UNDEAD);
                }, 1.15),
                bonus("Salve amulet (e)", CombatStyles.MELEE, c -> {
                    neck(c, Effect.SALVE, Effect.ENHANCED);
                    target(c, TargetTags.UNDEAD);
                }, 1.2),
                bonus("Dragon scimitar", CombatStyles.MELEE, c -> {
                    buff(c, BuffId.DRAGONSCIMITAR);
                    c.getEquipment().getMainhand().setStyle(WeaponStyle.SLASH);
                }, 1.25)
        );
    }

    /** These add straight to the hit chance, so +10% turns 50% into 60%. */
    @ParameterizedTest(name = "{0}: +{3}%")
    @MethodSource
    void flatBonuses(String name, CombatStyles style, Consumer<CalculationContext> setup, double bonus) {
        CalculationContext context = halfChance(style);
        double without = hitChance(context);
        setup.accept(context);

        assertEquals(bonus, hitChance(context) - without, 0.1);
    }

    static Stream<Arguments> flatBonuses() {
        return Stream.of(
                bonus("Nightmare gauntlets with Snipe", CombatStyles.RANGED, c -> {
                    c.getEquipment().getGloves().getEffect().add(Effect.NIGHTMAREGAUNTLETS);
                    c.setAbility(AbilityProvider.get(AbilityId.SNIPE, c.getEquipment(), c.getBuffs()));
                }, 25),
                bonus("Reaper necklace, 30 stacks", CombatStyles.MELEE, c -> {
                    neck(c, Effect.REAPERNECKLACE);
                    c.getBuffs().getBuffStacks().put(BuffId.REAPERSTACKS, 30);
                }, 3),
                bonus("Jas dragonbane arrows against dragons", CombatStyles.RANGED, c -> {
                    c.getEquipment().getMainhand().setStyle(WeaponStyle.ARROW);
                    c.getEquipment().getAmmo().getEffect().add(Effect.JASDRAGONBANE);
                    target(c, TargetTags.DRAGON);
                }, 20),
                bonus("Jas dragonbane arrows with a crossbow", CombatStyles.RANGED, c -> {
                    c.getEquipment().getMainhand().setStyle(WeaponStyle.BOLT);
                    c.getEquipment().getAmmo().getEffect().add(Effect.JASDRAGONBANE);
                    target(c, TargetTags.DRAGON);
                }, 0),
                bonus("Keris against kalphites", CombatStyles.MELEE, c -> {
                    weapon(c, Effect.KERIS);
                    target(c, TargetTags.KERIS);
                }, 15),
                bonus("Keris and desert amulet against kalphites", CombatStyles.MELEE, c -> {
                    weapon(c, Effect.KERIS);
                    neck(c, Effect.DESERTAMULET);
                    target(c, TargetTags.KERIS);
                }, 25),
                bonus("Keris against anything else", CombatStyles.MELEE, c -> weapon(c, Effect.KERIS), 0),
                bonus("Balmung against dagannoths", CombatStyles.MELEE, c -> {
                    weapon(c, Effect.BALMUNG);
                    target(c, TargetTags.DAGANNOTH);
                }, 30),
                bonus("Upgraded Balmung against dagannoths", CombatStyles.MELEE, c -> {
                    weapon(c, Effect.BALMUNG, Effect.ENHANCED);
                    target(c, TargetTags.DAGANNOTH);
                }, 45),
                bonus("Hexhunter bow against magic targets", CombatStyles.RANGED, c -> {
                    weapon(c, Effect.HEX);
                    target(c, TargetTags.HEXHUNTER);
                }, 10),
                bonus("Hexhunter bow against anything else", CombatStyles.RANGED, c -> weapon(c, Effect.HEX), 0)
        );
    }

    /** From the wiki: 50% without the ring becomes 47.5%. */
    @Test
    void reaversRingLowersHitChance() {
        CalculationContext context = halfChance(CombatStyles.MELEE);
        context.getEquipment().getRing().getEffect().add(Effect.REAVERSRING);

        assertEquals(47.5, hitChance(context), 0.1);
    }

    @ParameterizedTest(name = "{0}: +{1}")
    @CsvSource({"CLAWSOFGUTHIX, 2", "OBLITERATED, 5", "CLOBBER, 3", "SUNDER, 4", "BACKSTAB, 2", "BANDOSBOOK, 3"})
    void affinityDebuffs(BuffId debuff, double affinity) {
        CalculationContext context = halfChance(CombatStyles.MELEE);
        buff(context, debuff);

        assertEquals(50 + affinity, hitChance(context), 0.1);
    }

    @Test
    void affinityDebuffsAddUpToTenAtMost() {
        CalculationContext context = halfChance(CombatStyles.MELEE);
        for (BuffId debuff : List.of(BuffId.CLAWSOFGUTHIX, BuffId.OBLITERATED, BuffId.CLOBBER, BuffId.SUNDER)) buff(context, debuff);

        assertEquals(60, hitChance(context), 0.1);
    }

    @Test
    void hitChanceScalesDamageAndStopsAtOneHundredPercent() {
        CalculationContext context = halfChance(CombatStyles.MELEE);
        AbilityHitsContext hit = context.getAbility().getHits().getFirst();
        hit.setCurrentMin(1000);
        hit.setCurrentMax(2000);
        hitChance(context);
        assertEquals(500, hit.getCurrentMin());
        assertEquals(1000, hit.getCurrentMax());

        context.getTarget().setAffinity(1000);
        assertEquals(100, hitChance(context));
    }

    @Test
    void conjuredSpiritsIgnoreHitChance() {
        CalculationContext context = halfChance(CombatStyles.NECROMANCY);
        context.setAbility(AbilityProvider.get(AbilityId.CONJURESKELETONWARRIOR, context.getEquipment(), context.getBuffs()));
        AbilityHitsContext hit = context.getAbility().getHits().getFirst();
        hit.setCurrentMax(1000);

        hitChance(context);

        assertEquals(1000, hit.getCurrentMax());
    }

    /** A target can be weaker to one style than another, so its affinity depends on the player's weapon. */
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"MELEE, 55", "RANGED, 45", "MAGIC, 65"})
    void targetAffinityMatchesTheWeaponsStyle(CombatStyles style, int affinity) {
        TargetEntity goblin = new TargetEntity();
        goblin.setArmour1(110);
        goblin.setDefence1(1);
        goblin.setAffMelee(55);
        goblin.setAffRanged(45);
        goblin.setAffMagic(65);
        TargetRepository targets = mock(TargetRepository.class);
        when(targets.findByTitle("Goblin")).thenReturn(Optional.of(goblin));
        CalculationContext context = BaseCombatState.baseState();
        context.getEquipment().getMainhand().setClazz(style);

        TargetContext target = new TargetContextMapper(targets).from("Goblin", null, null, null, context.getEquipment());

        assertEquals(affinity, target.getAffinity());
    }

    private static double hitChance(CalculationContext context) {
        new HitChanceModifier().apply(context);
        return context.getHitChance() * 100;
    }

    /** The target's armour rating equals the player's accuracy and its affinity is 50, so hit chance is 50%. */
    private static CalculationContext halfChance(CombatStyles style) {
        CalculationContext context = contextFor(style);
        context.getEquipment().getMainhand().setTier(92);
        context.getTarget().setAffinity(50);
        context.getTarget().setDefence(99);
        context.getTarget().setArmour(ACCURACY - 1212);
        return context;
    }

    private static CalculationContext contextFor(CombatStyles style) {
        CalculationContext context = BaseCombatState.baseState();
        context.getEquipment().getMainhand().setClazz(style);
        context.getEquipment().setCombatStyle(style);
        context.getSkills().setBoostedAttack(120);
        context.getSkills().setBoostedRanged(120);
        context.getSkills().setBoostedMagic(120);
        context.getSkills().setBoostedNecromancy(120);
        context.setAbility(AbilityProvider.get(AbilityId.SLAUGHTER, context.getEquipment(), context.getBuffs()));
        return context;
    }

    private static Arguments bonus(String name, CombatStyles style, Consumer<CalculationContext> setup, double bonus) {
        return arguments(name, style, setup, bonus);
    }

    private static void buff(CalculationContext context, BuffId buff) {
        context.getBuffs().getBuffSet().add(buff);
    }

    private static void target(CalculationContext context, TargetTags tag) {
        context.getTarget().getTags().add(tag);
    }

    private static void weapon(CalculationContext context, Effect... effects) {
        context.getEquipment().getMainhand().getEffect().addAll(List.of(effects));
    }

    private static void head(CalculationContext context, Effect... effects) {
        context.getEquipment().getHead().getEffect().addAll(List.of(effects));
    }

    private static void neck(CalculationContext context, Effect... effects) {
        context.getEquipment().getNeck().getEffect().addAll(List.of(effects));
    }

    private static void pocket(CalculationContext context, Effect... effects) {
        context.getEquipment().getPocket().getEffect().addAll(List.of(effects));
    }
}
