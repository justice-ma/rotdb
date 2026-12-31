package com.rotdb.calculation.domain.resolvers.abilityDamage.abilitySpecific;

import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.context.AbilityContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.enums.Perks;
import com.rotdb.shared.combat.domain.model.equipment.PerkContext;

public class FlankingAbilityResolver {
    public static double resolve(CalculationContext context) {
        if (!context.isTargetFacingAway()) return 1;

        PerkContext perk = context.getPerks();
        AbilityContext ability = context.getAbility();
        if ((ability.getId() == AbilityId.IMPACT || ability.getId() == AbilityId.BINDINGSHOT ||
                ability.getId() == AbilityId.BACKHAND) || ability.getId() == AbilityId.SOULSTRIKE && perk.has(Perks.FLANKING)) {
            return (1 + (0.4 * perk.rank(Perks.FLANKING)));
        }
        return 1;
    }
}
