package com.rotdb.calculation.domain.modifiers.baseDamage;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.resolvers.baseAbilityDamage.*;
import com.rotdb.shared.combat.domain.model.enums.*;
import com.rotdb.calculation.domain.modifiers.Modifier;

public final class BaseAbilityDamageModifier implements Modifier{
    @Override
    public void apply(CalculationContext context) {
        var equipment = context.getEquipment();
        if (equipment.getMainhand() == null) {
            throw new IllegalStateException("Mainhand is required for ability damage");
        }

        var skills = context.getSkills();
        var perks  = context.getPerks();
        var buffs  = context.getBuffs();

        CombatStyles style = equipment.getMainhand().getClazz();
        boolean dw = (equipment.getOffhand().getId() != null && equipment.getOffhand().getType() != EquipmentType.SHIELD);
        boolean twoHanded = equipment.getMainhand().getSlot() == Slots.TWOHANDED;

        int s = switch (style) {
            case MELEE -> skills.getBoostedStrength();
            case RANGED -> skills.getBoostedRanged();
            case MAGIC -> skills.getBoostedMagic();
            case NECROMANCY -> skills.getBoostedNecromancy();
            case ALL -> throw new IllegalStateException("Combat style ALL is not valid for base damage");
        };

        double bonus = switch (style) {
            case MELEE -> equipment.getTotalStrength();
            case RANGED -> equipment.getTotalRanged();
            case MAGIC -> equipment.getTotalMagic();
            case NECROMANCY -> equipment.getTotalNecromancy();
            case ALL -> throw new IllegalStateException("Combat style ALL is not valid for base damage");
        };

        if (buffs.has(BuffId.REAPERSCREW)) bonus += 12;

        int er = perks.has(Perks.ERUPTIVE) ? perks.rank(Perks.ERUPTIVE) : 0;
        int eq = perks.has(Perks.EQUILIBRIUM) ? perks.rank(Perks.EQUILIBRIUM) : 0;
        int mhWeaponTier = equipment.getMainhand().getDamageTier();
        int ohWeaponTier = dw ? offhandDamageTier(equipment.getOffhand().getType(), equipment.getOffhand().getDamageTier()) : 0;
        double ammoTier = style == CombatStyles.MAGIC ? context.getSpellContext().getSpell().getDamageTier() :
                context.getEquipment().getAmmo().getDamageTier();
        ammoTier = effectiveAmmoTier(style, equipment.getMainhand().getStyle(), equipment.getMainhand().getType(),
                twoHanded, mhWeaponTier, ohWeaponTier, ammoTier);

        boolean melee = style == CombatStyles.MELEE;
        double mhTier = melee ? MeleeBaseDamageResolver.effectiveTier(mhWeaponTier, s, twoHanded) : mhWeaponTier;
        double ohTier = melee ? MeleeBaseDamageResolver.effectiveTier(ohWeaponTier, s, false) : ohWeaponTier;

        if (equipment.getMainhand().getEffect().contains(Effect.SHARDABLE) && buffs.getBuffSet().contains(BuffId.SHARDOFGENESIS)) {
            mhTier += 5;
            ammoTier += 5;
        }
        if (equipment.getOffhand().getEffect().contains(Effect.SHARDABLE) && buffs.getBuffSet().contains(BuffId.SHARDOFGENESIS)) {
            ohTier += 5;
        }

        int base = resolveBase(style, dw, twoHanded, s, bonus, mhTier, ohTier, er, ammoTier, eq);

        context.getDamage().setBaseDamage(base);
        context.getEquipment().setCombatStyle(style);
    }

    private int resolveBase(CombatStyles style, boolean dw, boolean twoHanded,
                            int s, double bonus, double mhTier, double ohTier,
                            int er, double ammoTier, int eq) {
        return switch (style) {
            case MELEE -> dw
                    ? MeleeBaseDamageResolver.dualWield(s, bonus, mhTier, ohTier, er, eq)
                    : twoHanded ? MeleeBaseDamageResolver.twoHand(s, bonus, mhTier, er, eq)
                    : MeleeBaseDamageResolver.mainhandOnly(s, bonus, mhTier, er, eq);

            case MAGIC -> dw
                    ? MagicBaseDamageResolver.dualWield(s, bonus, mhTier, ohTier, er, ammoTier, eq)
                    : twoHanded ? MagicBaseDamageResolver.twoHand(s, bonus, mhTier, er, ammoTier, eq)
                    : MagicBaseDamageResolver.mainhandOnly(s, bonus, mhTier, er, ammoTier, eq);

            case RANGED -> dw
                    ? RangedBaseDamageResolver.dualWield(s, bonus, mhTier, ohTier, er, ammoTier, eq)
                    : twoHanded ? RangedBaseDamageResolver.twoHand(s, bonus, mhTier, er, ammoTier, eq)
                    : RangedBaseDamageResolver.mainhandOnly(s, bonus, mhTier, er, ammoTier, eq);

            case NECROMANCY ->
                    dw ? NecromancyBaseDamageResolver.dualWield(s, bonus, mhTier, ohTier, er, eq) :
                    NecromancyBaseDamageResolver.mainhandOnly(s, bonus, mhTier, er, eq);

            case ALL ->
                    throw new IllegalStateException("Combat style ALL is not valid for base damage");
        };
    }

    /** Defenders, rebounders and reprisers hit like an off-hand weapon of half their tier. */
    private int offhandDamageTier(EquipmentType type, int tier) {
        return switch (type) {
            case DEFENDER, REBOUNDER, REPRISER -> tier / 2;
            case null, default -> tier;
        };
    }

    /** Uses the weapon tiers before Shard of Genesis; its +5 is added to the result afterwards. */
    private double effectiveAmmoTier(CombatStyles style, WeaponStyle weaponStyle, EquipmentType weaponType,
                                     boolean twoHanded, int mhTier, int ohTier, double ammoTier) {
        if (style != CombatStyles.RANGED || ammoTier > 0) {
            return ammoTier;
        }

        if (weaponStyle == WeaponStyle.THROWN || weaponType == EquipmentType.CHARGEBOW) {
            return Math.max(mhTier, ohTier);
        }

        // Without ammo, a two-handed ranged weapon counts as having ammo a third of its own tier. One-handed ranged
        // weapons get nothing.
        return twoHanded ? mhTier / 3.0 : ammoTier;
    }
}
