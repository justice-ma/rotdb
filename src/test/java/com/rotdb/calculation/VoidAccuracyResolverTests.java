package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.resolvers.hitChance.accuracy.VoidAccuracyResolver;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Void Knight equipment gives 3% accuracy with a Void helmet of the right style and three of the other four pieces.
 * <p>
 * Expected values come from the <a href="https://runescape.wiki/w/Void_knight_equipment">RuneScape Wiki</a> (read on
 * 2026-12-30), not from in-game readings.
 */
class VoidAccuracyResolverTests {
    private final CalculationContext context = BaseCombatState.baseState();
    private final EquipmentModel gear = context.getEquipment();

    @Test
    void helmetAndThreePiecesGiveAccuracy() {
        wearVoid(CombatStyles.MELEE, gear.getHead(), gear.getBody(), gear.getLegs(), gear.getGloves());

        assertEquals(0.03, VoidAccuracyResolver.resolve(context));
    }

    @Test
    void helmetHasToMatchTheStyle() {
        wearVoid(CombatStyles.MAGIC, gear.getHead(), gear.getBody(), gear.getLegs(), gear.getGloves());

        assertEquals(0, VoidAccuracyResolver.resolve(context));
    }

    /** The other four pieces don't give the bonus when the helmet isn't a Void one. */
    @Test
    void helmetHasToBeVoid() {
        wearVoid(CombatStyles.MELEE, gear.getBody(), gear.getLegs(), gear.getGloves(), gear.getOffhand());

        assertEquals(0, VoidAccuracyResolver.resolve(context));
    }

    /** Uses melee, with any helmet of the given style. */
    private void wearVoid(CombatStyles helmetStyle, EquipmentSlot... pieces) {
        gear.setCombatStyle(CombatStyles.MELEE);
        gear.getHead().setClazz(helmetStyle);
        for (EquipmentSlot piece : pieces) piece.getEffect().add(Effect.VOID);
    }
}
