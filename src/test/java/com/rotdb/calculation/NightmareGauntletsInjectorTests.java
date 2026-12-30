package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.model.context.ContextBuilder;
import com.rotdb.calculation.domain.modifiers.injectors.NightmareGauntletsInjector;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.rotdb.calculation.HitAssertions.assertPercent;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks the second Snipe shot from Enhanced nightmare gauntlets with the Enchantment of dread.
 * <p>
 * Expected values come from the RuneScape Wiki, not from in-game readings:
 * <a href="https://runescape.wiki/w/Snipe">Snipe</a> (as of 2026-11-21) and
 * <a href="https://runescape.wiki/w/Enhanced_nightmare_gauntlets">Enhanced nightmare gauntlets</a> (as of 2026-11-13).
 * The second shot only fires at a target that isn't facing the player. The calculator assumes that unless told otherwise.
 */
class NightmareGauntletsInjectorTests {
    private static final Set<Effect> ENHANCED_GAUNTLETS = Set.of(Effect.NIGHTMAREGAUNTLETS, Effect.ENHANCED);
    private static final Set<Effect> REGULAR_GAUNTLETS = Set.of(Effect.NIGHTMAREGAUNTLETS);

    @Test
    void enchantedGauntletsAddASecondSnipeShotAtHalfDamage() {
        List<AbilityHitsContext> hits = hitsAfterInjector(AbilityId.SNIPE, ENHANCED_GAUNTLETS, true);

        assertEquals(2, hits.size());
        assertPercent(300, 360, hits.get(0));
        assertPercent(150, 180, hits.get(1));
    }

    @Test
    void theSecondShotNeedsTheEnchantment() {
        List<AbilityHitsContext> hits = hitsAfterInjector(AbilityId.SNIPE, ENHANCED_GAUNTLETS, false);

        assertEquals(1, hits.size());
        assertPercent(300, 360, hits.getFirst());
    }

    @Test
    void theSecondShotNeedsTheEnhancedGauntlets() {
        assertEquals(1, hitsAfterInjector(AbilityId.SNIPE, REGULAR_GAUNTLETS, true).size());
        assertEquals(1, hitsAfterInjector(AbilityId.SNIPE, Set.of(), true).size());
    }

    @Test
    void theSecondShotNeedsATargetThatIsFacingAway() {
        DamageRequest request = snipeRequest();

        request.setTargetFacingAway(false);
        assertEquals(1, hitsAfterInjector(request).size());

        request.setTargetFacingAway(true);
        assertEquals(2, hitsAfterInjector(request).size());
    }

    /** Requests from the calculator don't say which way the target is facing. */
    @Test
    void theTargetIsFacingAwayUnlessTheRequestSaysOtherwise() {
        assertEquals(2, hitsAfterInjector(snipeRequest()).size());
    }

    @Test
    void otherAbilitiesDoNotGainAShot() {
        int without = hitsAfterInjector(AbilityId.SNAPSHOT, Set.of(), true).size();
        int with = hitsAfterInjector(AbilityId.SNAPSHOT, ENHANCED_GAUNTLETS, true).size();

        assertEquals(without, with);
    }

    private static List<AbilityHitsContext> hitsAfterInjector(AbilityId ability, Set<Effect> gloves,
                                                              boolean enchantmentOfDread) {
        CalculationContext context = BaseCombatState.baseState();
        context.getEquipment().getMainhand().setClazz(CombatStyles.RANGED);
        context.getEquipment().getGloves().getEffect().addAll(gloves);
        if (!enchantmentOfDread) context.getBuffs().getBuffSet().remove(BuffId.ENCHANTMENTOFDREAD);
        context.setAbility(AbilityProvider.get(ability, context.getEquipment(), context.getBuffs()));

        new NightmareGauntletsInjector().apply(context);

        return context.getAbility().getHits();
    }

    private static List<AbilityHitsContext> hitsAfterInjector(DamageRequest request) {
        CalculationContext context = ContextBuilder.build(request);

        new NightmareGauntletsInjector().apply(context);

        return context.getAbility().getHits();
    }

    private static DamageRequest snipeRequest() {
        CalculationContext state = BaseCombatState.baseState();
        state.getEquipment().getMainhand().setClazz(CombatStyles.RANGED);
        state.getEquipment().getGloves().getEffect().addAll(ENHANCED_GAUNTLETS);

        DamageRequest request = new DamageRequest();
        request.setAbilityId(AbilityId.SNIPE);
        request.setEquipment(state.getEquipment());
        request.setBuffs(state.getBuffs());
        request.setTarget(state.getTarget());
        request.setSkills(state.getSkills());
        request.setPerks(state.getPerks());
        request.setFamiliar(state.getFamiliar());
        request.setSelectedPrayers(state.getPrayer());
        return request;
    }
}
