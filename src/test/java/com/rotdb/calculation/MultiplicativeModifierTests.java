package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.MultiplicativeModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.EquipmentType;
import com.rotdb.shared.combat.domain.model.enums.Familiars;
import com.rotdb.shared.combat.domain.model.enums.Perks;
import com.rotdb.shared.combat.domain.model.enums.TargetTags;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks the damage boosts that multiply each other. They are on-hit effects, so they never apply to damage over time or
 * conjured spirits.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Ability_damage">Ability damage</a> for the list and the order,
 * <a href="https://runescape.wiki/w/Conjuration">Conjuration</a>, and the page of each boost.
 */
class MultiplicativeModifierTests {
    /** Large enough for the smallest boost, 0.01%, to come out as a whole number. */
    private static final int HIT_MIN = 800_000;
    private static final int HIT_MAX = 1_000_000;

    @ParameterizedTest(name = "{0} with {1}: x{2}")
    @CsvSource({
            "BACKHAND, BERSERK, 1.75", "BACKHAND, ZGS, 1.25", "BACKHAND, DBA, 1.2",
            "IMPACT, SUNSHINE, 1.5", "SNIPE, DEATHSWIFTNESS, 1.5",
            "SNIPE, BERSERK, 1", "IMPACT, DEATHSWIFTNESS, 1", "TOUCHOFDEATH, SUNSHINE, 1"
    })
    void ultimatesAndSpecialAttacksBoostTheirOwnStyle(AbilityId ability, BuffId buff, double multiplier) {
        assertEveryHit(withBuffs(contextFor(ability), buff), multiplier);
    }

    /** Berserk replaces the Zaros godsword's boost. The dragon battleaxe multiplies with either. */
    @Test
    void meleeBoostsCombine() {
        assertEveryHit(withBuffs(contextFor(AbilityId.BACKHAND), BuffId.BERSERK, BuffId.ZGS), 1.75);
        assertEveryHit(withBuffs(contextFor(AbilityId.BACKHAND), BuffId.BERSERK, BuffId.DBA), 2.1);
        assertEveryHit(withBuffs(contextFor(AbilityId.BACKHAND), BuffId.ZGS, BuffId.DBA), 1.5);
    }

    @ParameterizedTest(name = "{0} with {1} stacks: x{2}")
    @CsvSource({"SONICWAVE, 0, 1", "SONICWAVE, 1, 1.01", "SONICWAVE, 12, 1.12", "WILDMAGIC, 12, 1", "SNIPE, 12, 1"})
    void bloodTitheBoostsBasicMagicAbilities(AbilityId ability, int stacks, double multiplier) {
        assertEveryHit(withStacks(contextFor(ability), BuffId.TITHESTACKS, stacks), multiplier);
    }

    /** Since the update of 2 March 2026 it boosts base damage, which Jagex says includes Combust. */
    @Test
    void bloodTitheBoostsCombust() {
        assertEveryHit(withStacks(contextFor(AbilityId.COMBUST), BuffId.TITHESTACKS, 12), 1.12);
    }

    @ParameterizedTest(name = "{0}%: x{1}")
    @CsvSource({"0, 1", "8, 1.08", "12, 1.12", "21, 1.21"})
    void prayersBoostDamage(int bonus, double multiplier) {
        CalculationContext context = contextFor(AbilityId.SNIPE);
        context.getPrayer().setPrayerStrengthBonus(bonus);

        assertEveryHit(context, multiplier);
    }

    /** 5% per stack up to 10 stacks, or half of that with a defender. */
    @ParameterizedTest(name = "{0}, {1} stacks: x{2}")
    @CsvSource({"SHIELD, 1, 1.05", "SHIELD, 10, 1.5", "SHIELD, 20, 1.5", "DEFENDER, 10, 1.25", "NONE, 10, 1"})
    void revengeNeedsAShieldOrDefender(EquipmentType offhand, int stacks, double multiplier) {
        CalculationContext context = withStacks(contextFor(AbilityId.BACKHAND), BuffId.REVENGESTACKS, stacks);
        context.getEquipment().getOffhand().setType(offhand);
        if (offhand == EquipmentType.DEFENDER) context.getEquipment().getOffhand().getEffect().add(Effect.DEFENDER);

        assertEveryHit(context, multiplier);
    }

    /** A strykebow counts as a shield. */
    @Test
    void revengeWorksWithAShieldbow() {
        CalculationContext context = withStacks(contextFor(AbilityId.SNIPE), BuffId.REVENGESTACKS, 10);
        context.getEquipment().getMainhand().setType(EquipmentType.SHIELDBOW);

        assertEveryHit(context, 1.5);
    }

    /** The chance and the extra damage are both 1% per rank, so this is the average over many hits. */
    @ParameterizedTest(name = "rank {0}: x{1}")
    @CsvSource({"1, 1.0001", "5, 1.0025", "6, 1.0036"})
    void spendthriftAddsItsAverage(int rank, double multiplier) {
        assertEveryHit(withPerk(contextFor(AbilityId.SNIPE), Perks.SPENDTHRIFT, rank), multiplier);
    }

    @ParameterizedTest(name = "rank {0}, {1} stacks: x{2}")
    @CsvSource({"1, 1, 1.005", "2, 3, 1.03", "3, 5, 1.075", "3, 0, 1"})
    void ruthlessGrowsWithRankAndStacks(int rank, int stacks, double multiplier) {
        CalculationContext context = withPerk(contextFor(AbilityId.SNIPE), Perks.RUTHLESS, rank);

        assertEveryHit(withStacks(context, BuffId.RUTHLESSSTACKS, stacks), multiplier);
    }

    @ParameterizedTest(name = "{0}%: x{1}")
    @CsvSource({"0, 1", "2.5, 1.025", "4.9, 1.049"})
    void genocidalFollowsTheSlayerTask(double bonus, double multiplier) {
        CalculationContext context = withPerk(contextFor(AbilityId.SNIPE), Perks.GENOCIDAL, 1);
        context.getPerks().setGenocidalRank(bonus);

        assertEveryHit(context, multiplier);
    }

    /** The basic helmet only has the black mask's melee bonus. */
    @ParameterizedTest(name = "{1} helmet with {0}: x{2}")
    @CsvSource({
            "BACKHAND, , 1.075", "SNIPE, , 1", "IMPACT, , 1", "TOUCHOFDEATH, , 1",
            "SNIPE, FULL, 1.075", "TOUCHOFDEATH, FULL, 1.075", "SNIPE, REINFORCED, 1.08", "SNIPE, STRONG, 1.085",
            "SNIPE, MIGHTY, 1.09", "SNIPE, CORRUPTED, 1.095"
    })
    void slayerHelmets(AbilityId ability, Effect upgrade, double multiplier) {
        CalculationContext context = contextFor(ability);
        context.getEquipment().getHead().getEffect().add(Effect.SLAYERHELM);
        if (upgrade != null) context.getEquipment().getHead().getEffect().add(upgrade);

        assertEveryHit(context, multiplier);
    }

    /** The Slayer helmet stand on Anachronia gives the same bonus without wearing the helmet. */
    @ParameterizedTest(name = "tier {1} with {0}: x{2}")
    @CsvSource({
            "BACKHAND, 1, 1.075", "SNIPE, 1, 1", "SNIPE, 2, 1.075", "SNIPE, 3, 1.08", "SNIPE, 4, 1.085", "SNIPE, 5, 1.09",
            "SNIPE, 6, 1.095"
    })
    void slayerHelmetStand(AbilityId ability, int tier, double multiplier) {
        CalculationContext context = withBuffs(contextFor(ability), BuffId.SLAYERHELM);

        assertEveryHit(withStacks(context, BuffId.SLAYERHELM, tier), multiplier);
    }

    @ParameterizedTest(name = "{0} with {1}: x{2}")
    @CsvSource({
            "BLACKMASK, BACKHAND, 1.075", "FOCUSSIGHT, SNIPE, 1.075", "HEXCREST, IMPACT, 1.075",
            "SPECTRALLENS, TOUCHOFDEATH, 1.075", "BLACKMASK, SNIPE, 1", "FOCUSSIGHT, IMPACT, 1",
            "HEXCREST, TOUCHOFDEATH, 1", "SPECTRALLENS, BACKHAND, 1"
    })
    void slayerHeadgearBoostsOneStyle(Effect headgear, AbilityId ability, double multiplier) {
        CalculationContext context = contextFor(ability);
        context.getEquipment().getHead().getEffect().add(headgear);

        assertEveryHit(context, multiplier);
    }

    /** 1%, or 2% against undead. Tier 3 adds 10% against targets below a quarter of their life, except bosses. */
    @ParameterizedTest(name = "tier {0}, {1}, {2}% life: x{3}")
    @CsvSource({
            "1, , 100, 1.01", "1, UNDEAD, 100, 1.02", "2, , 10, 1.01", "3, , 25, 1.01", "3, , 24, 1.111",
            "3, UNDEAD, 24, 1.122", "3, BOSS, 24, 1.01"
    })
    void guardhouse(int tier, TargetTags tag, int life, double multiplier) {
        CalculationContext context = withLife(contextFor(AbilityId.SNIPE), life);
        if (tag != null) context.getTarget().getTags().add(tag);

        assertEveryHit(withStacks(context, BuffId.GUARDHOUSE, tier), multiplier);
    }

    @ParameterizedTest(name = "enhanced: {0}, against {1}: x{2}")
    @CsvSource({"false, UNDEAD, 1.15", "true, UNDEAD, 1.2", "true, DRAGON, 1"})
    void salveAmuletOnlyWorksOnUndead(boolean enhanced, TargetTags tag, double multiplier) {
        CalculationContext context = contextFor(AbilityId.SNIPE);
        context.getEquipment().getNeck().getEffect().add(Effect.SALVE);
        if (enhanced) context.getEquipment().getNeck().getEffect().add(Effect.ENHANCED);
        context.getTarget().getTags().add(tag);

        assertEveryHit(context, multiplier);
    }

    @ParameterizedTest(name = "{0} against {1}: x{2}")
    @CsvSource({
            "ABYSSALBANE, ABYSSALDEMON, 1.25", "DRAGONBANE, DRAGON, 1.25", "REVENANTBANE, REVENANT, 1.25",
            "DRAGONBANE, ABYSSALDEMON, 1"
    })
    void tunedBaneWeapons(Effect weapon, TargetTags tag, double multiplier) {
        CalculationContext context = contextFor(AbilityId.BACKHAND);
        context.getEquipment().getMainhand().getEffect().add(weapon);
        context.getTarget().getTags().add(tag);

        assertEveryHit(context, multiplier);
    }

    /** The wiki's table also has 1.2% at 30% life and 3.6% at 10%, which don't fit a straight line like these three. */
    @ParameterizedTest(name = "{0}% life: x{1}")
    @CsvSource({"100, 1", "50, 1", "25, 1.025", "1, 1.049"})
    void ripperClawsHitHarderBelowHalfLife(int life, double multiplier) {
        CalculationContext context = withLife(contextFor(AbilityId.BACKHAND), life);
        context.getEquipment().getMainhand().getEffect().add(Effect.RIPPERCLAWS);
        context.getEquipment().getOffhand().getEffect().add(Effect.RIPPERCLAWS);

        assertEveryHit(context, multiplier);
    }

    @ParameterizedTest(name = "{0}% life: x{1}")
    @CsvSource({"100, 1", "50, 1.025", "20, 1.04"})
    void ripperDemonFamiliarFollowsTheTargetsLife(int life, double multiplier) {
        CalculationContext context = withLife(contextFor(AbilityId.SNIPE), life);
        context.getFamiliar().setName(Familiars.RIPPERDEMON);

        assertEveryHit(context, multiplier);
    }

    /** 12% prayer, 50% Death's Swiftness and 9.5% helmet make 83.96%, instead of adding up to 71.5%. */
    @Test
    void boostsMultiplyEachOther() {
        CalculationContext context = withBuffs(contextFor(AbilityId.SNIPE), BuffId.DEATHSWIFTNESS);
        context.getPrayer().setPrayerStrengthBonus(12);
        context.getEquipment().getHead().getEffect().add(Effect.SLAYERHELM);
        context.getEquipment().getHead().getEffect().add(Effect.CORRUPTED);

        assertEveryHit(context, 1.8396);
    }

    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {"DISMEMBER", "COMBUST", "CORRUPTIONSHOT", "CORRUPTIONBLAST"})
    void damageOverTimeGetsNoBoost(AbilityId ability) {
        assertEveryHit(withEveryGeneralBoost(contextFor(ability)), 1);
    }

    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {
            "CONJURESKELETONWARRIOR", "COMMANDSKELETONWARRIOR", "CONJUREPUTRIDZOMBIE", "COMMANDPUTRIDZOMBIE",
            "CONJUREVENGEFULGHOST", "COMMANDPHANTOMGUARDIAN"
    })
    void conjuredSpiritsGetNoBoost(AbilityId ability) {
        assertEveryHit(withEveryGeneralBoost(contextFor(ability)), 1);
    }

    /** The boosts that work with every style. */
    private static CalculationContext withEveryGeneralBoost(CalculationContext context) {
        withBuffs(context, BuffId.BERSERK, BuffId.SUNSHINE, BuffId.DEATHSWIFTNESS);
        context.getPrayer().setPrayerStrengthBonus(12);
        context.getEquipment().getHead().getEffect().add(Effect.SLAYERHELM);
        context.getEquipment().getHead().getEffect().add(Effect.CORRUPTED);
        context.getEquipment().getNeck().getEffect().add(Effect.SALVE);
        context.getTarget().getTags().add(TargetTags.UNDEAD);
        withStacks(withPerk(context, Perks.RUTHLESS, 3), BuffId.RUTHLESSSTACKS, 5);
        return withStacks(context, BuffId.GUARDHOUSE, 1);
    }

    private static void assertEveryHit(CalculationContext context, double multiplier) {
        new MultiplicativeModifier().apply(context);

        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            assertEquals(Math.round(HIT_MIN * multiplier), hit.getCurrentMin(), "minimum");
            assertEquals(Math.round(HIT_MAX * multiplier), hit.getCurrentMax(), "maximum");
        }
    }

    private static CalculationContext withBuffs(CalculationContext context, BuffId... buffs) {
        for (BuffId buff : buffs) context.getBuffs().getBuffSet().add(buff);
        return context;
    }

    private static CalculationContext withStacks(CalculationContext context, BuffId buff, int stacks) {
        context.getBuffs().getBuffStacks().put(buff, stacks);
        return context;
    }

    private static CalculationContext withPerk(CalculationContext context, Perks perk, int rank) {
        context.getPerks().getPerk().put(perk, rank);
        return context;
    }

    private static CalculationContext withLife(CalculationContext context, int percent) {
        context.getTarget().setCurrentHp(context.getTarget().getMaxHp() / 100 * percent);
        return context;
    }

    private static CalculationContext contextFor(AbilityId ability) {
        CalculationContext context = BaseCombatState.baseState();
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        CombatStyles style = context.getAbility().getCombatStyle();
        EquipmentSlot mainhand = context.getEquipment().getMainhand();
        mainhand.setClazz(style);
        context.getEquipment().setCombatStyle(style);
        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            hit.setCurrentMin(HIT_MIN);
            hit.setCurrentMax(HIT_MAX);
        }
        return context;
    }
}
