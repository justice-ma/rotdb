package com.rotdb.calculation;

import com.rotdb.calculation.domain.engine.CalculationEngine;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.calculation.domain.model.HitResult;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.Slots;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import com.rotdb.shared.combat.domain.model.player.SpellContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Runs the whole calculation, from weapon and level to final damage, and compares it with hits read in game from a
 * training dummy.
 * <p>
 * The dummy's min hit mode shows the lowest non-critical hit. Its max hit mode always critically strikes, so it shows
 * the highest critical hit. Readings must match exactly.
 */
class TrainingDummyReadingTests {

    /** Read on a developer world on 2026-12-30: Dark Shard of Leng only, Shard of Genesis, no perks or potions. */
    @ParameterizedTest(name = "Strength {0}, {1} Primordial Ice stacks: {2} and {3}")
    @CsvSource({
            "90, 0, 1376, 2094",
            "90, 1, 1592, 2310",
            "120, 10, 3784, 4554"
    })
    void icyTempestMinimumHits(int strength, int iceStacks, int firstHit, int secondHit) {
        CalculationContext state = BaseCombatState.baseState();
        state.getSkills().setBaseStrength(strength);
        if (iceStacks > 0) state.getBuffs().getBuffStacks().put(BuffId.PRIMORDIALICESTACKS, iceStacks);
        EquipmentSlot darkShard = state.getEquipment().getMainhand();
        darkShard.setClazz(CombatStyles.MELEE);
        darkShard.setSlot(Slots.MAINHAND);
        darkShard.setDamageTier(95);
        darkShard.getEffect().add(Effect.SHARDABLE);

        List<HitResult> hits = calculate(AbilityId.ICYTEMPEST, state);

        assertEquals(List.of(firstHit, secondHit), hits.stream().map(HitResult::getHitMinNonCrit).toList());
    }

    private static List<HitResult> calculate(AbilityId ability, CalculationContext state) {
        DamageRequest request = new DamageRequest();
        request.setAbilityId(ability);
        request.setEquipment(state.getEquipment());
        request.setBuffs(state.getBuffs());
        request.setTarget(state.getTarget());
        request.setSkills(state.getSkills());
        request.setPerks(state.getPerks());
        request.setFamiliar(state.getFamiliar());
        request.setSelectedPrayers(state.getPrayer());
        request.setSpell(new SpellContext());
        return new CalculationEngine().calculateAbilityDamageFromStart(request).getHit();
    }
}
