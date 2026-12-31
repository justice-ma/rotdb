package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.AdditiveModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.TargetTags;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks the damage boosts that are added together before they multiply the hit. They never apply to damage over time or
 * conjured spirits.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Ability_damage">Ability damage</a> for the list and the order,
 * <a href="https://runescape.wiki/w/Conjuration">Conjuration</a>, and the page of each boost.
 */
class AdditiveModifierTests {
    private static final int HIT_MIN = 8_000;
    private static final int HIT_MAX = 10_000;

    @ParameterizedTest(name = "{0}%: x{1}")
    @CsvSource({"0, 1", "3, 1.03", "4, 1.04", "5, 1.05", "6, 1.06"})
    void stoneOfJasBoostsBy3To6Percent(int stacks, double multiplier) {
        assertEveryHit(withStacks(contextFor(AbilityId.SNIPE), BuffId.STONEOFJAS, stacks), multiplier);
    }

    @ParameterizedTest(name = "{0} stacks: x{1}")
    @CsvSource({"0, 1", "1, 1.01", "2, 1.02", "3, 1.03"})
    void rubyAuroraAddsOnePercentPerStack(int stacks, double multiplier) {
        assertEveryHit(withStacks(contextFor(AbilityId.SNIPE), BuffId.RUBYAURORA, stacks), multiplier);
    }

    @ParameterizedTest(name = "{0} with {1} stacks: x{2}")
    @CsvSource({"BACKHAND, 1, 1.01", "BACKHAND, 20, 1.2", "SNIPE, 20, 1"})
    void gravitateOnlyBoostsMelee(AbilityId ability, int stacks, double multiplier) {
        assertEveryHit(withStacks(contextFor(ability), BuffId.GRAVITATE, stacks), multiplier);
    }

    @Test
    void draconicFruitOnlyWorksOnJadinkos() {
        CalculationContext jadinko = withBuff(contextFor(AbilityId.SNIPE), BuffId.DRACONICFRUIT);
        jadinko.getTarget().getTags().add(TargetTags.JADINKO);

        assertEveryHit(jadinko, 1.02);
        assertEveryHit(withBuff(contextFor(AbilityId.SNIPE), BuffId.DRACONICFRUIT), 1);
    }

    /** With the uptime at 100% Gladiator's Rage is always active. Lower uptimes average its 20%. */
    @ParameterizedTest(name = "{0} at {1}% uptime: x{2}")
    @CsvSource({
            "BACKHAND, 100, 1.2", "SNIPE, 100, 1.2", "IMPACT, 100, 1.2", "TOUCHOFDEATH, 100, 1.2",
            "SNIPE, 50, 1.1", "SNIPE, 0, 1"
    })
    void scriptureOfFulBoostsEveryStyle(AbilityId ability, int uptime, double multiplier) {
        assertEveryHit(withFul(contextFor(ability), uptime), multiplier);
    }

    @ParameterizedTest(name = "{0}, superior: {1}")
    @CsvSource({
            "BACKHAND, false, 1.05", "SNIPE, false, 1.05", "IMPACT, false, 1.05",
            "BACKHAND, true, 1.07", "SNIPE, true, 1.07", "IMPACT, true, 1.07"
    })
    void voidSetBoostsTheStyleOfItsHelmet(AbilityId ability, boolean superior, double multiplier) {
        CalculationContext context = contextFor(ability);
        EquipmentModel gear = context.getEquipment();
        addVoid(superior, gear.getHead(), gear.getBody(), gear.getLegs(), gear.getGloves());

        assertEveryHit(context, multiplier);
    }

    @Test
    void voidDeflectorCanReplaceAnotherPiece() {
        CalculationContext context = contextFor(AbilityId.BACKHAND);
        EquipmentModel gear = context.getEquipment();
        addVoid(false, gear.getHead(), gear.getLegs(), gear.getGloves(), gear.getOffhand());

        assertEveryHit(context, 1.05);
    }

    @Test
    void voidSetNeedsAHelmetOfTheRightStyle() {
        CalculationContext context = contextFor(AbilityId.BACKHAND);
        EquipmentModel gear = context.getEquipment();
        addVoid(false, gear.getHead(), gear.getBody(), gear.getLegs(), gear.getGloves());
        gear.getHead().setClazz(CombatStyles.MAGIC);

        assertEveryHit(context, 1);
    }

    /** The other four pieces don't give the bonus when the helmet isn't a Void one. */
    @Test
    void voidSetNeedsAVoidHelmet() {
        CalculationContext context = contextFor(AbilityId.BACKHAND);
        EquipmentModel gear = context.getEquipment();
        addVoid(false, gear.getBody(), gear.getLegs(), gear.getGloves(), gear.getOffhand());

        assertEveryHit(context, 1);
    }

    @Test
    void voidSetNeedsThreePiecesBesidesTheHelmet() {
        CalculationContext context = contextFor(AbilityId.BACKHAND);
        EquipmentModel gear = context.getEquipment();
        addVoid(false, gear.getHead(), gear.getBody(), gear.getLegs());

        assertEveryHit(context, 1);
    }

    /** A mix of regular and superior pieces keeps the regular bonus, also when only the helmet is regular. */
    @Test
    void voidSetWithMixedPiecesGivesTheRegularBonus() {
        CalculationContext regularGloves = contextFor(AbilityId.BACKHAND);
        EquipmentModel gear = regularGloves.getEquipment();
        addVoid(true, gear.getHead(), gear.getBody(), gear.getLegs());
        addVoid(false, gear.getGloves());
        assertEveryHit(regularGloves, 1.05);

        CalculationContext regularHelmet = contextFor(AbilityId.BACKHAND);
        gear = regularHelmet.getEquipment();
        addVoid(false, gear.getHead());
        addVoid(true, gear.getBody(), gear.getLegs(), gear.getGloves(), gear.getOffhand());
        assertEveryHit(regularHelmet, 1.05);
    }

    @Test
    void berserkerNecklaceNeedsAnObsidianWeapon() {
        CalculationContext obsidian = contextFor(AbilityId.BACKHAND);
        obsidian.getEquipment().getNeck().getEffect().add(Effect.BERSERKERNECKLACE);
        obsidian.getEquipment().getMainhand().getEffect().add(Effect.OBSIDIANWEAPON);
        CalculationContext other = contextFor(AbilityId.BACKHAND);
        other.getEquipment().getNeck().getEffect().add(Effect.BERSERKERNECKLACE);

        assertEveryHit(obsidian, 1.05);
        assertEveryHit(other, 1);
    }

    @Test
    void flameboundRivalNeedsEkZekKil() {
        CalculationContext ekZekKil = withBuff(contextFor(AbilityId.BACKHAND), BuffId.FLAMEBOUNDRIVAL);
        ekZekKil.getEquipment().getMainhand().getEffect().add(Effect.EKZEKKIL);

        assertEveryHit(ekZekKil, 1.12);
        assertEveryHit(withBuff(contextFor(AbilityId.BACKHAND), BuffId.FLAMEBOUNDRIVAL), 1);
    }

    /** 5% of the strength level, rounded down to a whole percent. */
    @ParameterizedTest(name = "{0} at {1} strength: x{2}")
    @CsvSource({"BACKHAND, 99, 1.04", "BACKHAND, 120, 1.06", "BACKHAND, 139, 1.06", "BACKHAND, 140, 1.07", "SNIPE, 140, 1"})
    void amHejBoostsMeleeByStrengthLevel(AbilityId ability, int strength, double multiplier) {
        CalculationContext context = contextFor(ability);
        context.getSkills().setBoostedStrength(strength);
        context.getEquipment().getNeck().getEffect().add(Effect.AMHEJ);

        assertEveryHit(context, multiplier);
    }

    /** Rend makes the next attack stronger. The Enchantment of agony only improves the enhanced gloves. */
    @ParameterizedTest(name = "enhanced: {0}, agony: {1}: x{2}")
    @CsvSource({"false, false, 1.1", "true, false, 1.1", "true, true, 1.16", "false, true, 1.1"})
    void glovesOfPassageBoostTheNextAttack(boolean enhanced, boolean agony, double multiplier) {
        CalculationContext context = withBuff(contextFor(AbilityId.BACKHAND), BuffId.SMASH);
        context.getEquipment().getGloves().getEffect().add(Effect.GLOVESOFPASSAGE);
        if (enhanced) context.getEquipment().getGloves().getEffect().add(Effect.ENHANCED);
        if (!agony) context.getBuffs().getBuffSet().remove(BuffId.ENCHANTMENTOFAGONY);

        assertEveryHit(context, multiplier);
    }

    /** 20% from Ful, 6% from the Stone of Jas and 5% from Void make 31%, instead of multiplying to 33.6%. */
    @Test
    void boostsAreAddedTogether() {
        CalculationContext context = withStacks(withFul(contextFor(AbilityId.SNIPE), 100), BuffId.STONEOFJAS, 6);
        EquipmentModel gear = context.getEquipment();
        addVoid(false, gear.getHead(), gear.getBody(), gear.getLegs(), gear.getGloves());

        assertEveryHit(context, 1.31);
    }

    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {"DISMEMBER", "COMBUST", "CORRUPTIONSHOT", "CORRUPTIONBLAST"})
    void damageOverTimeGetsNoBoost(AbilityId ability) {
        assertEveryHit(withStacks(withFul(contextFor(ability), 100), BuffId.STONEOFJAS, 6), 1);
    }

    /** The wiki names Stone of Jas and Scripture of Ful, and says on-hit effects such as these never affect conjures. */
    @ParameterizedTest
    @EnumSource(value = AbilityId.class, names = {
            "CONJURESKELETONWARRIOR", "COMMANDSKELETONWARRIOR", "CONJUREPUTRIDZOMBIE", "COMMANDPUTRIDZOMBIE",
            "CONJUREVENGEFULGHOST", "COMMANDPHANTOMGUARDIAN"
    })
    void conjuredSpiritsGetNoBoost(AbilityId ability) {
        CalculationContext context = withStacks(withFul(contextFor(ability), 100), BuffId.STONEOFJAS, 6);
        withBuff(withStacks(context, BuffId.RUBYAURORA, 3), BuffId.DRACONICFRUIT);
        context.getTarget().getTags().add(TargetTags.JADINKO);

        assertEveryHit(context, 1);
    }

    private static void assertEveryHit(CalculationContext context, double multiplier) {
        new AdditiveModifier().apply(context);

        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            assertEquals(Math.round(HIT_MIN * multiplier), hit.getCurrentMin(), "minimum");
            assertEquals(Math.round(HIT_MAX * multiplier), hit.getCurrentMax(), "maximum");
        }
    }

    private static CalculationContext withStacks(CalculationContext context, BuffId buff, int stacks) {
        context.getBuffs().getBuffStacks().put(buff, stacks);
        return context;
    }

    private static CalculationContext withBuff(CalculationContext context, BuffId buff) {
        context.getBuffs().getBuffSet().add(buff);
        return context;
    }

    private static CalculationContext withFul(CalculationContext context, int uptime) {
        context.getEquipment().getPocket().getEffect().add(Effect.FULBOOK);
        return withStacks(context, BuffId.BOOKUPTIME, uptime);
    }

    private static void addVoid(boolean superior, EquipmentSlot... pieces) {
        for (EquipmentSlot piece : pieces) {
            piece.getEffect().add(Effect.VOID);
            if (superior) piece.getEffect().add(Effect.SUPERIOR);
        }
    }

    private static CalculationContext contextFor(AbilityId ability) {
        CalculationContext context = BaseCombatState.baseState();
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        CombatStyles style = context.getAbility().getCombatStyle();
        context.getEquipment().getMainhand().setClazz(style);
        context.getEquipment().getHead().setClazz(style);
        context.getEquipment().setCombatStyle(style);
        for (AbilityHitsContext hit : context.getAbility().getHits()) {
            hit.setCurrentMin(HIT_MIN);
            hit.setCurrentMax(HIT_MAX);
        }
        return context;
    }
}
