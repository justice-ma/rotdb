package com.rotdb.calculation.domain.resolvers.abilityDamage.abilityRange;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;

/**
 * How much the <a href="https://runescape.wiki/w/Robes_of_the_First_Necromancer">robes of the First Necromancer</a> raise
 * the basic attacks of conjured spirits: 7% for each piece, from two up to five. The bonus is taken from the attack without
 * its Rage stacks, which the robes don't raise.
 */
public class FirstNecromancerResolver {
    public static double resolve(CalculationContext context) {
        boolean conjureAttack = switch (context.getAbility().getId()) {
            // The command makes the warrior use its basic attack faster
            case CONJURESKELETONWARRIOR, COMMANDSKELETONWARRIOR, CONJUREPUTRIDZOMBIE, CONJUREVENGEFULGHOST -> true;
            default -> false;
        };
        if (!conjureAttack) return 0;

        EquipmentModel equipment = context.getEquipment();
        int pieces = equipment.countSetPieces(Effect.THEFIRSTNECROMANCER, context.getBuffs(), equipment.getHead(),
                equipment.getBody(), equipment.getLegs(), equipment.getGloves(), equipment.getBoots());
        if (equipment.getHead().getEffect().contains(Effect.VISAGEOFTHEFIRSTNECROMANCER)) pieces++;
        return pieces < 2 ? 0 : 0.07 * Math.min(5, pieces);
    }
}
