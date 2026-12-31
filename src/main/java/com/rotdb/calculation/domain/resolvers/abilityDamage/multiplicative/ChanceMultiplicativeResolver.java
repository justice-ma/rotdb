package com.rotdb.calculation.domain.resolvers.abilityDamage.multiplicative;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.AbilityTier;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitType;
import com.rotdb.shared.combat.domain.model.enums.Slots;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;

/** Older equipment with a chance to boost a hit. Hits get the average boost: the chance times the bonus. */
public class ChanceMultiplicativeResolver {
    public static double resolve(CalculationContext context, AbilityHitsContext hit) {
        return resolveAttunedCrystal(context) * resolveDominionGloves(context, hit) * resolveVerac(context);
    }

    /**
     * 25% more damage with attuned crystal in both hands. The chance is 12% at level 99 Agility, which is assumed here. Two
     * pieces of crystal armour add 3 points to it, or 6 if they are attuned.
     */
    private static double resolveAttunedCrystal(CalculationContext context) {
        EquipmentModel equipment = context.getEquipment();
        boolean bothHands = equipment.getMainhand().getEffect().contains(Effect.ATTUNEDCRYSTAL)
                && (equipment.getMainhand().getSlot() == Slots.TWOHANDED
                || equipment.getOffhand().getEffect().contains(Effect.ATTUNEDCRYSTAL));
        if (!bothHands) return 1;

        int attuned = countArmour(context, Effect.ATTUNEDCRYSTAL);
        int crystal = countArmour(context, Effect.CRYSTALARMOUR);
        double chance = 0.12;
        if (attuned >= 2) chance += 0.06;
        else if (attuned + crystal >= 2) chance += 0.03;
        return 1 + chance * 0.25;
    }

    private static int countArmour(CalculationContext context, Effect effect) {
        EquipmentModel equipment = context.getEquipment();
        return equipment.countSetPieces(effect, context.getBuffs(), equipment.getHead(), equipment.getBody(),
                equipment.getLegs(), equipment.getGloves(), equipment.getBoots());
    }

    /** Goliath gloves for melee and Spellcaster gloves for magic: a 5% chance of 25% more damage on basic abilities. */
    private static double resolveDominionGloves(CalculationContext context, AbilityHitsContext hit) {
        if (hit.getTier() != AbilityTier.BASIC || hit.getType() == HitType.INSTABILITY) return 1;
        CombatStyles style = context.getEquipment().getCombatStyle();
        Effect gloves = style == CombatStyles.MELEE ? Effect.GOLIATHGLOVES
                : style == CombatStyles.MAGIC ? Effect.SPELLCASTERGLOVES : null;
        return gloves != null && context.getEquipment().getGloves().getEffect().contains(gloves) ? 1 + 0.05 * 0.25 : 1;
    }

    /** Verac's full set: a 20% chance of about 14% more damage. An amulet of the forsaken replaces it with another effect. */
    private static double resolveVerac(CalculationContext context) {
        EquipmentModel equipment = context.getEquipment();
        boolean active = equipment.getCombatStyle() == CombatStyles.MELEE
                && equipment.hasFullBarrowsSet(Effect.VERAC, context.getBuffs())
                && !equipment.hasForsakenBarrowsEffect();
        return active ? 1 + 0.2 * 0.14 : 1;
    }
}
