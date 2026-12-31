package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.injectors.PerfectEquilibriumInjector;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.shared.combat.domain.model.enums.Perks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
        for (AbilityHitsContext hit : context.getAbility().getHits()) hit.setBolgDamages(1_000, 1_100, 900);
        return context;
    }
}
