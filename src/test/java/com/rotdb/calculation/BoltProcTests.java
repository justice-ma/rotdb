package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.DamageResult;
import com.rotdb.calculation.domain.model.HitResult;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.shared.combat.domain.model.enums.Slots;
import com.rotdb.shared.combat.domain.model.enums.WeaponStyle;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks the average damage when enchanted bolts only trigger on some hits. A hit either gets the whole effect or none of
 * it, which matters for steps that treat large hits differently: the hit cap and Split Soul. So each average is worked out
 * for a hit with a proc and one without, and then mixed by the chance.
 * <p>
 * The ranged basic attack deals 90%-110% ability damage. The bolts' effects are from the
 * <a href="https://runescape.wiki/w/Enchanted_bolts">RuneScape Wiki</a> and were confirmed in game, see
 * {@link TrainingDummyReadingTests}: ruby adds 400% ability damage at full life, and diamond 125% of the hit.
 */
class BoltProcTests {
    private static final int ROUNDING = 2;

    /** At 20,000 ability damage a ruby or diamond proc always goes over the cap, so it deals 30,000 instead of 20,000. */
    @ParameterizedTest(name = "{0} at {1}%: {2}")
    @CsvSource({
            "RUBYE, 0, 20000", "RUBYE, 5, 20500", "RUBYE, 12, 21200", "RUBYE, 100, 30000",
            "DIAMONDE, 5, 20500", "DIAMONDE, 12, 21200"
    })
    void procsAreCappedOnTheirOwn(Effect bolts, int chance, int average) {
        assertEquals(average, basicAttack(20_000, bolts, chance).getTotalAvgNonCrit(), ROUNDING);
    }

    /**
     * At 13,000 ability damage a diamond proc deals 26,325 to 32,175. The rolls above 30,000 are lowered, which takes 404
     * off the average of 29,250.
     */
    @Test
    void onlyTheProcsAboveTheCapAreLowered() {
        assertEquals(0.9 * 13_000 + 0.1 * 28_846,
                basicAttack(13_000, Effect.DIAMONDE, 10).getTotalAvgNonCrit(), ROUNDING);
    }

    /**
     * Without a proc, ordinary hits average 20,000. Critical strikes, 10% of hits, go from 27,000 to 33,000 and average
     * 29,250 after the cap.
     */
    @Test
    void theOverallAverageAlsoMixesCriticalStrikes() {
        double withoutProc = 0.9 * 20_000 + 0.1 * 29_250;

        assertEquals(0.95 * withoutProc + 0.05 * 30_000,
                basicAttack(20_000, Effect.RUBYE, 5).getTotalAvgDamage(), ROUNDING);
    }

    /** Without a cap in the way, the chance simply scales the effect. */
    @ParameterizedTest(name = "{0} at {1}%: {2}")
    @CsvSource({
            "RUBYE, 5, 1200", "RUBYE, 50, 3000", "DIAMONDE, 20, 1250", "ONYXE, 10, 1050", "SAPPHIREE, 10, 1050",
            "OPALE, 10, 1050"
    })
    void smallerProcsScaleWithTheChance(Effect bolts, int chance, int average) {
        assertEquals(average, basicAttack(1000, bolts, chance).getTotalAvgNonCrit(), ROUNDING);
    }

    /** Dragonfire is a hit of its own, which only exists when the bolt triggers. */
    @Test
    void dragonfireCountsForItsChance() {
        List<HitResult> hits = basicAttack(1000, Effect.DRAGONSTONEE, 10).getHit();

        assertEquals(List.of(HitType.BASE, HitType.DRAGONFIRE), hits.stream().map(HitResult::getHitType).toList());
        assertEquals(1000, hits.get(0).getHitAvgNonCrit(), ROUNDING);
        assertEquals(200, hits.get(1).getHitAvgNonCrit(), ROUNDING);
    }

    /** A dragonfire hit of 2 x 18,000 to 22,000 is above the cap as well. */
    @Test
    void dragonfireIsCappedBeforeItsChanceCounts() {
        assertEquals(3_000, basicAttack(20_000, Effect.DRAGONSTONEE, 10).getHit().get(1).getHitAvgNonCrit(), ROUNDING);
    }

    /**
     * Split Soul deals 40% of the first 2000 damage, 20% of the next 2000 and 5% of the rest. At 1000 ability damage that is
     * 400, or 1250 for a ruby proc of 5000. Healing from an average hit of 1200 would give 480.
     */
    @Test
    void splitSoulHealsFromProcsSeparately() {
        HitResult splitSoul = basicAttack(1000, Effect.RUBYE, 5, BuffId.SPLITSOUL).getHit().get(1);

        assertEquals(HitType.SPLITSOUL, splitSoul.getHitType());
        assertEquals(0.95 * 400 + 0.05 * 1250, splitSoul.getHitAvgNonCrit(), ROUNDING);
    }

    private static DamageResult basicAttack(int abilityDamage, Effect bolts, int chance, BuffId... buffs) {
        CalculationContext state = BaseCombatState.baseState();
        state.getEquipment().getMainhand().setClazz(CombatStyles.RANGED);
        state.getEquipment().getMainhand().setStyle(WeaponStyle.BOLT);
        state.getEquipment().getMainhand().setSlot(Slots.MAINHAND);
        state.getEquipment().getAmmo().getEffect().add(bolts);
        state.getBuffs().getBuffStacks().put(BuffId.BOLTPROCCHANCE, chance);
        state.getBuffs().getBuffSet().addAll(List.of(buffs));

        DamageRequest request = new DamageRequest();
        request.setAbilityId(AbilityId.RANGEDAUTO);
        request.setBaseAbilityDamage(abilityDamage);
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
}
