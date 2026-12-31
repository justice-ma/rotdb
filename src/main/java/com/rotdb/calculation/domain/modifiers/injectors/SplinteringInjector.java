package com.rotdb.calculation.domain.modifiers.injectors;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.Modifier;
import com.rotdb.calculation.domain.resolvers.abilityDamage.npc.TargetStatusMultiplierResolver;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitType;

import java.util.List;

/**
 * <a href="https://runescape.wiki/w/Splintering_arrows">Splintering arrows</a>: every ranged hit adds a stack of Punctured,
 * up to 250, that stores 1% ability damage. One tick after the ability, half of what is stored hits the target.
 * <p>
 * Four smaller hits follow if no other ranged hit lands in the meantime. That depends on the rotation, so they aren't
 * added here. Whether the hit can be boosted isn't known, see docs/KNOWN_UNKNOWNS.md. It is treated like dragonfire: no
 * critical strikes, and only raised by Vulnerability or Curse.
 */
public class SplinteringInjector implements Modifier {
    private static final int MAX_STACKS = 250;

    @Override
    public void apply(CalculationContext context) {
        if (context.getAbility().getCombatStyle() != CombatStyles.RANGED) return;
        if (!context.getEquipment().hasArrows(Effect.SPLINTERING)) return;

        List<AbilityHitsContext> hits = context.getAbility().getHits();
        long added = hits.stream().filter(hit -> hit.getType() == HitType.BASE && !hit.isDot()).count();
        // Only its first arrow applies ammunition effects
        if (context.getAbility().getId() == AbilityId.CRYSTALRAIN) added = Math.min(1, added);
        if (added == 0) return;

        int before = context.getBuffs().has(BuffId.PUNCTURED) ? context.getBuffs().stacks(BuffId.PUNCTURED) : 0;
        long stacks = Math.min(MAX_STACKS, before + added);
        int damage = (int) (0.5 * 0.01 * stacks * context.getDamage().getBaseDamage());
        damage = (int) (damage * TargetStatusMultiplierResolver.resolveDebuff(context));

        AbilityHitsContext splinters = new AbilityHitsContext();
        splinters.setType(HitType.SPLINTERING);
        splinters.setParentIndex(hits.size() - 1);
        splinters.setTier(hits.getLast().getTier());
        splinters.setHitTiming(hits.getLast().getHitTiming() + 1);
        splinters.setCurrentMin(damage);
        splinters.setCurrentMax(damage);
        splinters.setCurrentDamage(damage);
        splinters.setNonCritMin(damage);
        splinters.setNonCritMax(damage);
        splinters.setNonCritDamage(damage);
        splinters.setCritMin(damage);
        splinters.setCritMax(damage);
        splinters.setCritDamage(damage);
        hits.add(splinters);
    }
}
