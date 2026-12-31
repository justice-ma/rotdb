package com.rotdb.calculation;

import com.rotdb.calculation.api.dto.DamageCalcRequestDto;
import com.rotdb.calculation.application.mapper.BuffContextMapper;
import com.rotdb.calculation.application.mapper.TargetContextMapper;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.AggregationModifier;
import com.rotdb.calculation.domain.modifiers.abilityDamage.StyleSpecificModifier;
import com.rotdb.calculation.domain.modifiers.injectors.DragonfireInjector;
import com.rotdb.calculation.persistence.entity.TargetEntity;
import com.rotdb.calculation.persistence.repository.TargetRepository;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Checks bonuses from ammo and Pernix's quiver. They only apply to ranged hits, and never to damage over time.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Ability_damage">Ability damage</a>,
 * <a href="https://runescape.wiki/w/Ful_arrow">Ful arrow</a>,
 * <a href="https://runescape.wiki/w/Jas_dragonbane_arrow">Jas dragonbane arrow</a>,
 * <a href="https://runescape.wiki/w/Jas_demonbane_arrow">Jas demonbane arrow</a>,
 * <a href="https://runescape.wiki/w/Pernix%27s_quiver">Pernix's quiver</a> and
 * <a href="https://runescape.wiki/w/Enchanted_bolts">Enchanted bolts</a>. The bolts were rebalanced on 2026-12-14, in
 * <a href="https://runescape.wiki/w/Update:Enchanted_Bolts_Rebalance_%26_Cosmetic_Gifting">this update</a>.
 * {@link TrainingDummyReadingTests} checks most of the bolts against the game.
 * <p>
 * Bolts only trigger on some hits, so their effect is averaged over the chance: 5% gives every hit a twentieth of it,
 * and 100% makes every hit trigger.
 */
class StyleSpecificModifierTests {
    private static final int BASE_DAMAGE = 10_000;
    private static final int HIT_MIN = 8_000;
    private static final int HIT_MAX = 10_000;

    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {"SNIPE", "PIERCINGSHOT", "RAPIDFIRE"})
    void fulArrowsBoostEveryHit(AbilityId ability) {
        CalculationContext context = withAmmo(contextFor(ability), Effect.FULARROWS);

        assertEveryHit(context, 1.15, 1.15);
    }

    @ParameterizedTest(name = "{0} against {1}: x{2}")
    @CsvSource({
            "JASDRAGONBANE, DRAGON, 1.3",
            "JASDRAGONBANE, DEMON, 1",
            "JASDEMONBANE, DEMON, 1.3",
            "JASDEMONBANE, DRAGON, 1"
    })
    void jasArrowsBoostDamageAgainstTheirTarget(Effect arrows, TargetTags target, double multiplier) {
        CalculationContext context = withAmmo(contextFor(AbilityId.RAPIDFIRE), arrows);
        context.getTarget().getTags().add(target);

        assertEveryHit(context, multiplier, multiplier);
    }

    /** The quiver raises the maximum hit by 4% against targets under 25% life. The minimum hit stays the same. */
    @ParameterizedTest(name = "target at {0}% life: x{1}")
    @CsvSource({"100, 1", "25, 1", "24, 1.04", "1, 1.04"})
    void pernixsQuiverRaisesTheMaximumHitOnWeakenedTargets(int lifePercent, double multiplier) {
        CalculationContext context = atLife(withQuiver(contextFor(AbilityId.SNIPE)), lifePercent);

        assertEveryHit(context, 1, multiplier);
    }

    @ParameterizedTest
    @EnumSource(value = Effect.class, names = {
            "FULARROWS", "JASDRAGONBANE", "OPALE", "PEARLE", "SAPPHIREE", "RUBYE", "DIAMONDE", "DRAGONSTONEE", "ONYXE"})
    void ammoDoesNotBoostDamageOverTime(Effect ammo) {
        CalculationContext context = withBolts(contextFor(AbilityId.CORRUPTIONSHOT), ammo, 100);
        context.getTarget().setWeakness(CombatStyles.MAGIC);
        if (ammo == Effect.JASDRAGONBANE) context.getTarget().getTags().add(TargetTags.DRAGON);

        assertTotal(context, 1, 0, 0);
    }

    @Test
    void pernixsQuiverDoesNotBoostDamageOverTime() {
        assertEveryHit(atLife(withQuiver(contextFor(AbilityId.CORRUPTIONSHOT)), 10), 1, 1);
    }

    /** Bolts only work with a crossbow and arrows only with a bow (project owner, 2026-12-31). */
    @ParameterizedTest
    @EnumSource(value = Effect.class, names = {"FULARROWS", "JASDRAGONBANE", "JASDEMONBANE", "OPALE", "PEARLE", "SAPPHIREE",
            "RUBYE", "DIAMONDE", "DRAGONSTONEE", "ONYXE"})
    void ammoOnlyWorksWithItsOwnKindOfWeapon(Effect ammo) {
        WeaponStyle wrongWeapon = weaponFor(ammo) == WeaponStyle.BOLT ? WeaponStyle.ARROW : WeaponStyle.BOLT;
        for (WeaponStyle weapon : List.of(wrongWeapon, WeaponStyle.THROWN)) {
            CalculationContext context = withBolts(contextFor(AbilityId.SNIPE), ammo, 100);
            context.getEquipment().getMainhand().setStyle(weapon);
            context.getTarget().setWeakness(CombatStyles.MAGIC);
            context.getTarget().getTags().addAll(List.of(TargetTags.DRAGON, TargetTags.DEMON));

            assertTotal(context, 1, 0, 0);
        }
    }

    /**
     * Spirits keep fighting after a switch to a ranged weapon. The wiki's Ability damage page says that on-hit effects, which
     * ammunition and the quiver are, don't affect them.
     */
    @ParameterizedTest
    @EnumSource(value = Effect.class, names = {
            "FULARROWS", "JASDRAGONBANE", "OPALE", "PEARLE", "SAPPHIREE", "RUBYE", "DIAMONDE", "DRAGONSTONEE", "ONYXE"})
    void ammoAndTheQuiverDoNotBoostConjures(Effect ammo) {
        for (AbilityId spirit : List.of(AbilityId.CONJURESKELETONWARRIOR, AbilityId.CONJUREPUTRIDZOMBIE)) {
            CalculationContext context = contextFor(spirit);
            context.getEquipment().getMainhand().setClazz(CombatStyles.RANGED);
            context.getEquipment().setCombatStyle(CombatStyles.RANGED);
            context.getTarget().setWeakness(CombatStyles.MAGIC);
            context.getTarget().getTags().add(TargetTags.DRAGON);

            assertTotal(atLife(withQuiver(withBolts(context, ammo, 100)), 10), 1, 0, 0);
        }
    }

    /** Ammo can stay equipped next to a melee, magic or necromancy weapon, which doesn't fire it. */
    @ParameterizedTest
    @EnumSource(value = Effect.class, names = {
            "FULARROWS", "JASDRAGONBANE", "OPALE", "PEARLE", "SAPPHIREE", "RUBYE", "DIAMONDE", "DRAGONSTONEE", "ONYXE"})
    void ammoOnlyBoostsRanged(Effect ammo) {
        for (AbilityId ability : List.of(AbilityId.METEORSTRIKE, AbilityId.SONICWAVE, AbilityId.SOULSTRIKE)) {
            CalculationContext context = withBolts(contextFor(ability), ammo, 100);
            context.getTarget().setWeakness(CombatStyles.MAGIC);
            if (ammo == Effect.JASDRAGONBANE) context.getTarget().getTags().add(TargetTags.DRAGON);

            assertTotal(context, 1, 0, 0);
        }
    }

    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {"METEORSTRIKE", "SONICWAVE", "SOULSTRIKE"})
    void pernixsQuiverOnlyBoostsRanged(AbilityId ability) {
        assertEveryHit(atLife(withQuiver(contextFor(ability)), 10), 1, 1);
    }

    /** What a hit deals in total when its bolt triggers, including dragonstone's second hit. */
    @ParameterizedTest(name = "{0}: x{1}")
    @CsvSource({"DIAMONDE, 2.25", "ONYXE, 1.5", "SAPPHIREE, 1.5", "DRAGONSTONEE, 3"})
    void triggeredBoltsMultiplyTheHit(Effect bolts, double multiplier) {
        assertTotal(withBolts(contextFor(AbilityId.SNIPE), bolts, 100), multiplier, 0, 0);
    }

    /** Without a chance entered, onyx and pearl bolts trigger on 10% of hits and the others on 5%. */
    @ParameterizedTest(name = "{0}: x{1}, +{2}% to +{3}% ability damage")
    @CsvSource({
            "DIAMONDE, 1.0625, 0, 0",
            "PEARLE, 1.125, 0, 0",
            "ONYXE, 1.05, 0, 0",
            "SAPPHIREE, 1.025, 0, 0",
            "DRAGONSTONEE, 1.1, 0, 0",
            "OPALE, 1, 2.25, 2.75",
            "RUBYE, 1, 20, 20"
    })
    void boltsUseTheirOwnChanceByDefault(Effect bolts, double multiplier, double minAdded, double maxAdded) {
        CalculationContext context = withAmmo(contextFor(AbilityId.SNIPE), bolts);
        context.getTarget().setWeakness(CombatStyles.MAGIC);

        assertTotal(context, multiplier, minAdded, maxAdded);
    }

    @ParameterizedTest(name = "{0}% chance: x{1}")
    @CsvSource({"0, 1", "20, 1.25", "50, 1.625", "100, 2.25"})
    void theChanceCanBeEntered(int chance, double multiplier) {
        assertTotal(withBolts(contextFor(AbilityId.RAPIDFIRE), Effect.DIAMONDE, chance), multiplier, 0, 0);
    }

    /** Requests go through the mapper: a chance is kept between 0 and 100, and a missing one means the bolt's own. */
    @ParameterizedTest(name = "entered {0}: x{1}")
    @CsvSource({"100, 2.25", "250, 2.25", "-5, 1", ", 1.0625"})
    void theChanceIsReadFromTheRequest(Integer entered, double multiplier) {
        Set<BuffId> enabled = new HashSet<>(Set.of(BuffId.BOLTPROCCHANCE));
        Map<BuffId, Integer> stacks = new HashMap<>();
        if (entered != null) stacks.put(BuffId.BOLTPROCCHANCE, entered);
        CalculationContext context = withAmmo(contextFor(AbilityId.SNIPE), Effect.DIAMONDE);
        context.setBuffs(new BuffContextMapper().from(new DamageCalcRequestDto.BuffIds(enabled, stacks)));

        assertTotal(context, multiplier, 0, 0);
    }

    @Test
    void dragonsAreImmuneToDragonstoneBolts() {
        CalculationContext context = withBolts(contextFor(AbilityId.SNIPE), Effect.DRAGONSTONEE, 100);
        context.getTarget().getTags().add(TargetTags.DRAGON);

        assertTotal(context, 1, 0, 0);
    }

    /**
     * The dragonfire hit gets 5% from <a href="https://runescape.wiki/w/Curse">Curse</a>, or 10% from Vulnerability, which
     * overrides it. {@link TrainingDummyReadingTests} checks Vulnerability against the game. Curse is based on the game
     * applying both in the same place. This runs without the step that boosts the shot itself.
     */
    @ParameterizedTest(name = "{0}: dragonfire x{1}")
    @CsvSource({"CURSED, 2.1", "VULNED, 2.2", "CURSED VULNED, 2.2"})
    void curseAndVulnerabilityBoostTheDragonfireHit(String debuffs, double multiplier) {
        CalculationContext context = withBolts(contextFor(AbilityId.SNIPE), Effect.DRAGONSTONEE, 100);
        for (String debuff : debuffs.split(" ")) context.getBuffs().getBuffSet().add(BuffId.valueOf(debuff));

        assertTotal(context, 1 + multiplier, 0, 0);
    }

    /**
     * The default target and the "Training dummy" have every kind of monster's tag so that all bonuses apply. They
     * aren't immune like dragons, and count as weak to magic.
     */
    @ParameterizedTest(name = "{0} on target \"{1}\": x{2}")
    @CsvSource({
            "DRAGONSTONEE, , 3",
            "PEARLE, , 2.25",
            "DRAGONSTONEE, Training dummy, 3",
            "PEARLE, Training dummy, 2.25",
            "DRAGONSTONEE, King Black Dragon, 1"
    })
    void allBoltsWorkOnTrainingDummies(Effect bolts, String title, double multiplier) {
        TargetEntity entity = new TargetEntity();
        entity.setArmour1(1);
        entity.setDefence1(1);
        entity.setTags(EnumSet.of(TargetTags.DRAGON));
        TargetRepository targets = mock(TargetRepository.class);
        when(targets.findByTitle(title)).thenReturn(Optional.of(entity));

        CalculationContext context = withBolts(contextFor(AbilityId.SNIPE), bolts, 100);
        context.setTarget(new TargetContextMapper(targets).from(title, null, null, null, context.getEquipment()));

        assertTotal(context, multiplier, 0, 0);
    }

    /**
     * A target is weak to the style it has the highest affinity to, as on
     * <a href="https://runescape.wiki/w/Weakness">Weakness</a>. The first three rows are the affinities listed there.
     */
    @ParameterizedTest(name = "melee {0}, ranged {1}, magic {2}: x{3}")
    @CsvSource({"55, 45, 65, 2.25", "65, 55, 45, 1", "45, 65, 55, 1", "55, 55, 55, 1", ", , , 1"})
    void pearlBoltsNeedATargetWeakToMagic(Integer melee, Integer ranged, Integer magic, double multiplier) {
        TargetEntity entity = new TargetEntity();
        entity.setArmour1(1);
        entity.setDefence1(1);
        entity.setAffMelee(melee);
        entity.setAffRanged(ranged);
        entity.setAffMagic(magic);
        TargetRepository targets = mock(TargetRepository.class);
        when(targets.findByTitle("target")).thenReturn(Optional.of(entity));

        CalculationContext context = withBolts(contextFor(AbilityId.SNIPE), Effect.PEARLE, 100);
        context.setTarget(new TargetContextMapper(targets).from("target", null, null, null, context.getEquipment()));

        assertTotal(context, multiplier, 0, 0);
    }

    /** Opal bolts add 45%-55% ability damage, whatever the ability deals. */
    @Test
    void opalBoltsAddAbilityDamage() {
        assertTotal(withBolts(contextFor(AbilityId.SNIPE), Effect.OPALE, 100), 1, 45, 55);
    }

    /**
     * Ruby bolts add from 400% ability damage at full life down to 1%, in Jagex's patch notes. The wiki's formula stops
     * at 399%, but {@link TrainingDummyReadingTests} confirms 400%. The values in between haven't been read in game.
     */
    @ParameterizedTest(name = "target at {0}% life: +{1}% ability damage")
    @CsvSource({"100, 400", "50, 200.5", "40, 160.6", "0, 1"})
    void rubyBoltsAddAbilityDamageByRemainingLife(int lifePercent, double added) {
        assertTotal(atLife(withBolts(contextFor(AbilityId.SNIPE), Effect.RUBYE, 100), lifePercent), 1, added, added);
    }

    private static CalculationContext contextFor(AbilityId ability) {
        CalculationContext context = BaseCombatState.baseState();
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        CombatStyles style = context.getAbility().getCombatStyle();
        context.getEquipment().getMainhand().setClazz(style);
        context.getEquipment().setCombatStyle(style);
        context.getDamage().setBaseDamage(BASE_DAMAGE);
        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            hit.setCurrentMin(HIT_MIN);
            hit.setCurrentMax(HIT_MAX);
        }
        return context;
    }

    private static CalculationContext withAmmo(CalculationContext context, Effect ammo) {
        context.getEquipment().getAmmo().getEffect().add(ammo);
        if (context.getEquipment().getCombatStyle() == CombatStyles.RANGED) {
            context.getEquipment().getMainhand().setStyle(weaponFor(ammo));
        }
        return context;
    }

    private static WeaponStyle weaponFor(Effect ammo) {
        return switch (ammo) {
            case FULARROWS, JASDRAGONBANE, JASDEMONBANE -> WeaponStyle.ARROW;
            default -> WeaponStyle.BOLT;
        };
    }

    private static CalculationContext withBolts(CalculationContext context, Effect bolts, int chance) {
        context.getBuffs().getBuffStacks().put(BuffId.BOLTPROCCHANCE, chance);
        return withAmmo(context, bolts);
    }

    private static CalculationContext withQuiver(CalculationContext context) {
        context.getEquipment().getQuiver().getEffect().add(Effect.PERNIXQUIVER);
        return context;
    }

    private static CalculationContext atLife(CalculationContext context, int percent) {
        context.getTarget().setCurrentHp(context.getTarget().getMaxHp() * percent / 100);
        return context;
    }

    private static void assertEveryHit(CalculationContext context, double minMultiplier, double maxMultiplier) {
        List<AbilityHitsContext> hits = context.getAbility().getHits();
        int hitCount = hits.size();

        new StyleSpecificModifier().apply(context);

        assertEquals(hitCount, hits.size(), "number of hits");
        for (AbilityHitsContext hit : hits) {
            assertEquals(HIT_MIN * minMultiplier, hit.getCurrentMin(), 1, "minimum");
            assertEquals(HIT_MAX * maxMultiplier, hit.getCurrentMax(), 1, "maximum");
        }
    }

    /** Checks the ability's total damage: a multiplier on every hit, plus a percentage of ability damage per hit. */
    private static void assertTotal(CalculationContext context, double multiplier, double minAdded, double maxAdded) {
        int hits = context.getAbility().getHits().size();

        new StyleSpecificModifier().apply(context);
        new DragonfireInjector().apply(context);
        new AggregationModifier().apply(context);

        double min = hits * (HIT_MIN * multiplier + BASE_DAMAGE * minAdded / 100);
        double max = hits * (HIT_MAX * multiplier + BASE_DAMAGE * maxAdded / 100);
        assertEquals(min, context.getDamage().getCurrentMin(), hits, "minimum");
        assertEquals(max, context.getDamage().getCurrentMax(), hits, "maximum");
    }
}
