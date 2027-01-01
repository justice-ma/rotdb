package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.DamageResult;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.injectors.PerfectEquilibriumInjector;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.shared.combat.domain.model.enums.Perks;
import com.rotdb.shared.combat.domain.model.enums.Slots;
import com.rotdb.shared.combat.domain.model.enums.WeaponStyle;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Checks when the Bow of the Last Guardian fires its extra attack, Perfect Equilibrium, and how hard it hits.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings:
 * <a href="https://runescape.wiki/w/Bow_of_the_Last_Guardian">Bow of the Last Guardian</a> and
 * <a href="https://runescape.wiki/w/Balance_by_Force">Balance by Force</a>.
 */
class PerfectEquilibriumInjectorTests {
    private static final int ABILITY_DAMAGE = 1_000;

    /** 12%-16% ability damage and 33%-37% of the damage that set it off, here 900-1100. */
    @Test
    void dealsPartOfTheAbilityDamageAndOfTheHitThatSetItOff() {
        AbilityHitsContext proc = procs(contextFor(AbilityId.RANGEDAUTO, 7, false)).getFirst();

        assertEquals(417, proc.getCurrentMin());
        assertEquals(567, proc.getCurrentMax());
    }

    /** Flanking already raised the hit that set it off, so the proc's share of that hit has it once. */
    @Test
    void flankingDoesNotCountASecondTime() {
        CalculationContext context = contextFor(AbilityId.BINDINGSHOT, 7, false);
        context.getPerks().getPerk().put(Perks.FLANKING, 4);
        AbilityHitsContext proc = procs(context).getFirst();

        assertEquals(417, proc.getCurrentMin());
        assertEquals(567, proc.getCurrentMax());
    }

    /** Lists which hits set it off, counting from 1. */
    @ParameterizedTest(name = "{0}, {1} stacks, Balance by Force {2}: {3}")
    @CsvSource({
            "RANGEDAUTO, 6, false, ''", "RANGEDAUTO, 7, false, 1", "RAPIDFIRE, 0, false, 8", "RAPIDFIRE, 5, false, 3",
            "RANGEDAUTO, 2, true, ''", "RANGEDAUTO, 3, true, 1", "RAPIDFIRE, 0, true, 4 8", "RAPIDFIRE, 3, true, 1 5",
            "RANGEDAUTO, 5, true, 1"
    })
    void needsEightHitsOrFourWithBalanceByForce(AbilityId ability, int stacks, boolean balanceByForce, String triggers) {
        assertEquals(numbers(triggers), triggeringHits(contextFor(ability, stacks, balanceByForce)));
    }

    /** "If the player has 3 or more stacks", the special attack itself sets it off. */
    @ParameterizedTest(name = "{0} stacks: {1}")
    @CsvSource({"2, ''", "3, 1", "5, 1", "7, 1"})
    void balanceByForceCountsForItsOwnHit(int stacks, String triggers) {
        assertEquals(numbers(triggers), triggeringHits(contextFor(AbilityId.BALANCEBYFORCE, stacks, false)));
    }

    @Test
    void damageOverTimeGivesNoStacks() {
        assertEquals(List.of(), triggeringHits(contextFor(AbilityId.CORRUPTIONSHOT, 7, true)));
    }

    @ParameterizedTest(name = "{0} stacks: {1}")
    @CsvSource({"7, 1", "6, ''", "3, ''"})
    void onlyTheFirstArrowOfCrystalRainGivesAStack(int stacks, String triggers) {
        assertEquals(numbers(triggers), triggeringHits(contextFor(AbilityId.CRYSTALRAIN, stacks, false)));
    }

    @Test
    void otherBowsDoNotHaveIt() {
        CalculationContext context = contextFor(AbilityId.RANGEDAUTO, 7, false);
        context.getEquipment().getMainhand().setTitle("Seren godbow");

        assertEquals(List.of(), triggeringHits(context));
    }

    /**
     * The user's own examples with Balance by Force: 3/4 for Snipe, 2/4 for Snap Shot and 1/4 for Shadowfall.
     * From the wiki: 8 stacks are needed without it, 4 for the special itself, and Crystal Rain gives one stack.
     * Sanguine Volley has five equal hits, so only 3 stacks set off two procs.
     */
    @ParameterizedTest(name = "{0}, Balance by Force {1}: {2} stacks")
    @CsvSource({
            "SNIPE, true, 3", "SNAPSHOT, true, 2", "SHADOWFALL, true, 1", "SNIPE, false, 7",
            "BALANCEBYFORCE, false, 3", "CRYSTALRAIN, true, 3", "SANGUINE_VOLLEY, true, 3"
    })
    void optimalStacksSetOffTheBiggestHits(AbilityId ability, boolean balanceByForce, int stacks) {
        assertEquals(stacks, calculate(ability, balanceByForce, null).getOptimalStacks());
    }

    /**
     * Lists each hit's damage, and the hits that set off a proc. At 14% ability damage and 35% of the hit, two procs from
     * hits of 1000 deal 980. One proc from a hit of 2390 deals 976.5, and from 2410 it deals 983.5.
     * A hit of 0 gives a stack but sets off nothing.
     */
    @ParameterizedTest(name = "{0}: hits {2}")
    @CsvSource({
            "1000 1000 1000 1000 1000, 3, 1 5", "100 1000 1000 1000 5000, 3, 1 5", "1000 1000 1000 9000 1000, 0, 4",
            "1000 1000 1000 2390 1000, 3, 1 5", "1000 1000 1000 2410 1000, 0, 4", "1000 3000 3000 1000, 1, 3",
            "0 1000 1000 1300 1000, 0, 4"
    })
    void optimalStacksCountEveryProc(String hitDamage, int stacks, String triggers) {
        CalculationContext context = contextFor(AbilityId.RAPIDFIRE, 2, true);
        List<Integer> damage = numbers(hitDamage);
        List<AbilityHitsContext> hits = context.getAbility().getHits();
        hits.subList(damage.size(), hits.size()).clear();
        for (int i = 0; i < hits.size(); i++) hits.get(i).setPreBolgDamages(damage.get(i), damage.get(i), damage.get(i));
        context.getBuffs().getBuffSet().add(BuffId.OPTIMALPERFECTEQUILIBRIUM);

        assertEquals(numbers(triggers), triggeringHits(context));
        assertEquals(stacks, context.getOptimalStacks());
    }

    /** Rapid Fire's eight equal hits always set off two procs, and damage over time none. */
    @ParameterizedTest
    @CsvSource({"RAPIDFIRE", "CORRUPTIONSHOT"})
    void noStacksAreNamedWhenTheyMakeNoDifference(AbilityId ability) {
        DamageResult result = calculate(ability, true, null);

        assertNull(result.getOptimalStacks());
        assertEquals(calculate(ability, true, 0).getTotalAvgDamage(), result.getTotalAvgDamage());
    }

    /** Compared with every fixed count. The bolts stand for gemstone armour, which gives their effects to a bow. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("rangedAbilities")
    void optimalStacksDealTheMostDamage(AbilityId ability) {
        for (boolean balanceByForce : List.of(true, false)) {
            for (Effect[] bolts : new Effect[][]{{}, {Effect.ONYXE}, {Effect.DRAGONSTONEE}}) {
                int most = IntStream.rangeClosed(0, 7)
                        .map(stacks -> calculate(ability, balanceByForce, stacks, bolts).getTotalAvgDamage()).max().orElseThrow();

                assertEquals(most, calculate(ability, balanceByForce, null, bolts).getTotalAvgDamage());
            }
        }
    }

    /** The first hit gives no stack. Each count then sets off one of the other four equal hits, so none is named. */
    @Test
    void damageOverTimeDoesNotCountForOptimalStacks() {
        CalculationContext context = contextFor(AbilityId.RAPIDFIRE, 0, true);
        List<AbilityHitsContext> hits = context.getAbility().getHits();
        hits.subList(5, hits.size()).clear();
        hits.getFirst().setDot(true);
        context.getBuffs().getBuffSet().add(BuffId.OPTIMALPERFECTEQUILIBRIUM);

        assertEquals(List.of(5), triggeringHits(context));
        assertNull(context.getOptimalStacks());
    }

    /** The stacks sent along are ignored, also when they make no difference to the damage. */
    @Test
    void optimalStacksStartAtNoneWhenTheyMakeNoDifference() {
        CalculationContext context = contextFor(AbilityId.RAPIDFIRE, 2, true);
        context.getBuffs().getBuffSet().add(BuffId.OPTIMALPERFECTEQUILIBRIUM);

        assertEquals(List.of(4, 8), triggeringHits(context));
    }

    /** The step runs once per bolt effect, and mixing those needs the same procs in each. */
    @Test
    void optimalStacksAreChosenOnce() {
        CalculationContext context = contextFor(AbilityId.SNIPE, 0, true);
        context.getBuffs().getBuffSet().add(BuffId.OPTIMALPERFECTEQUILIBRIUM);
        context.setOptimalStacks(1);

        assertEquals(List.of(), triggeringHits(context));
        assertEquals(1, context.getOptimalStacks());
    }

    private static Stream<AbilityId> rangedAbilities() {
        return Arrays.stream(AbilityId.values()).filter(ability -> ability.getStyle() == CombatStyles.RANGED);
    }

    @Test
    void optimalStacksNeedTheBowAndTheSwitch() {
        CalculationContext context = contextFor(AbilityId.SNIPE, 7, false);
        context.getBuffs().getBuffSet().add(BuffId.OPTIMALPERFECTEQUILIBRIUM);
        context.getEquipment().getMainhand().setTitle("Seren godbow");

        assertEquals(List.of(), triggeringHits(context));
        assertNull(context.getOptimalStacks());
        assertNull(calculate(AbilityId.SNIPE, true, 3).getOptimalStacks());
    }

    /** Without stacks, asks for the optimal ones. */
    private static DamageResult calculate(AbilityId ability, boolean balanceByForce, Integer stacks, Effect... bolts) {
        CalculationContext state = contextFor(ability, stacks == null ? 0 : stacks, balanceByForce);
        if (stacks == null) state.getBuffs().getBuffSet().add(BuffId.OPTIMALPERFECTEQUILIBRIUM);
        state.getEquipment().getMainhand().setSlot(Slots.TWOHANDED);
        state.getEquipment().getMainhand().setStyle(WeaponStyle.BOLT);
        state.getEquipment().getAmmo().getEffect().addAll(List.of(bolts));
        state.getBuffs().getBuffStacks().put(BuffId.BOLTPROCCHANCE, 10);

        DamageRequest request = new DamageRequest();
        request.setAbilityId(ability);
        request.setBaseAbilityDamage(ABILITY_DAMAGE);
        request.setHitCapMode(HitCapMode.CAP_30000);
        request.setEquipment(state.getEquipment());
        request.setBuffs(state.getBuffs());
        request.setTarget(state.getTarget());
        request.setSkills(state.getSkills());
        request.setPerks(state.getPerks());
        request.setFamiliar(state.getFamiliar());
        request.setSelectedPrayers(state.getPrayer());
        request.setSpell(new SpellContext());
        return new CalculationEngine().calculateAbilityDamageFromBaseAbilityDamage(request);
    }

    private static List<Integer> numbers(String text) {
        return text.isEmpty() ? List.of() : Arrays.stream(text.split(" ")).map(Integer::valueOf).toList();
    }

    private static List<AbilityHitsContext> procs(CalculationContext context) {
        new PerfectEquilibriumInjector().apply(context);
        return context.getAbility().getHits().stream().filter(hit -> hit.getType() == HitType.PERFECTEQUILIBRIUM).toList();
    }

    private static List<Integer> triggeringHits(CalculationContext context) {
        List<AbilityHitsContext> abilityHits = List.copyOf(context.getAbility().getHits());
        new PerfectEquilibriumInjector().apply(context);
        List<AbilityHitsContext> hits = context.getAbility().getHits();
        return IntStream.range(1, hits.size())
                .filter(i -> hits.get(i).getType() == HitType.PERFECTEQUILIBRIUM)
                .mapToObj(i -> abilityHits.indexOf(hits.get(i - 1)) + 1)
                .toList();
    }

    private static CalculationContext contextFor(AbilityId ability, int stacks, boolean balanceByForce) {
        CalculationContext context = BaseCombatState.baseState();
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));
        context.getEquipment().getMainhand().setClazz(CombatStyles.RANGED);
        context.getEquipment().getMainhand().setTitle("Bow of the Last Guardian");
        context.getEquipment().setCombatStyle(CombatStyles.RANGED);
        context.getDamage().setBaseDamage(ABILITY_DAMAGE);
        context.getBuffs().getBuffStacks().put(BuffId.PERFECTEQUILIBRIUMSTACKS, stacks);
        if (balanceByForce) context.getBuffs().getBuffSet().add(BuffId.BALANCEBYFORCE);
        for (AbilityHitsContext hit : context.getAbility().getHits()) hit.setPreBolgDamages(1_000, 1_100, 900);
        return context;
    }
}
