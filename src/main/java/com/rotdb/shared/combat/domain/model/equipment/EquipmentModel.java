package com.rotdb.shared.combat.domain.model.equipment;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.enums.WeaponStyle;
import com.rotdb.shared.combat.domain.model.player.BuffContext;
import com.rotdb.shared.combat.domain.model.player.SkillsContext;

import java.util.ArrayList;
import java.util.List;

public class EquipmentModel {
    private EquipmentSlot head, body, legs, boots, gloves, cape, pocket, neck, ring, ammo, mainhand, offhand, quiver;
    private CombatStyles combatStyle;
    private double flatArmourBonus, flatPrayerBonus;
    private int abilityDamage;
    private int tuskaPieces, sliskePieces, tectonicPieces, eliteTectonicPieces, dracolichPieces,
    eliteDracolichPieces, tumekensPieces;

    public EquipmentModel() {}

    public void fillMissingWithEmpty() {
        if (mainhand == null) setMainhand(EquipmentSlot.emptySlot());
        if (offhand == null) setOffhand(EquipmentSlot.emptySlot());
        if (head == null) setHead(EquipmentSlot.emptySlot());
        if (body == null) setBody(EquipmentSlot.emptySlot());
        if (legs == null) setLegs(EquipmentSlot.emptySlot());
        if (boots == null) setBoots(EquipmentSlot.emptySlot());
        if (gloves == null) setGloves(EquipmentSlot.emptySlot());
        if (cape == null) setCape(EquipmentSlot.emptySlot());
        if (neck == null) setNeck(EquipmentSlot.emptySlot());
        if (ring == null) setRing(EquipmentSlot.emptySlot());
        if (pocket == null) setPocket(EquipmentSlot.emptySlot());
        if (ammo == null) setAmmo(EquipmentSlot.emptySlot());
        if (quiver == null) setQuiver(EquipmentSlot.emptySlot());
    }

    // Getters and Setters
    public double getTotalStrength() {
        return getHead().getStrength()
                + getBody().getStrength()
                + getLegs().getStrength()
                + getBoots().getStrength()
                + getGloves().getStrength()
                + getCape().getStrength()
                + getPocket().getStrength()
                + getNeck().getStrength()
                + getRing().getStrength()
                + getAmmo().getStrength()
                + getMainhand().getStrength()
                + getQuiver().getStrength();
    }

    public double getTotalMagic() {
        return getHead().getMagic()
                + getBody().getMagic()
                + getLegs().getMagic()
                + getBoots().getMagic()
                + getGloves().getMagic()
                + getCape().getMagic()
                + getPocket().getMagic()
                + getNeck().getMagic()
                + getRing().getMagic()
                + getAmmo().getMagic()
                + getMainhand().getMagic()
                + getQuiver().getMagic();
    }

    public double getTotalRanged() {
        return getHead().getRanged()
                + getBody().getRanged()
                + getLegs().getRanged()
                + getBoots().getRanged()
                + getGloves().getRanged()
                + getCape().getRanged()
                + getPocket().getRanged()
                + getNeck().getRanged()
                + getRing().getRanged()
                + getAmmo().getRanged()
                + getMainhand().getRanged()
                + getQuiver().getRanged();
    }

    public double getTotalNecromancy() {
        return getHead().getNecromancy()
                + getBody().getNecromancy()
                + getLegs().getNecromancy()
                + getBoots().getNecromancy()
                + getGloves().getNecromancy()
                + getCape().getNecromancy()
                + getPocket().getNecromancy()
                + getNeck().getNecromancy()
                + getRing().getNecromancy()
                + getAmmo().getNecromancy()
                + getMainhand().getNecromancy()
                + getQuiver().getNecromancy();
    }

    public int getTotalVestmentsOfHavoc() {
        int pieces = 0;

        pieces += getHead().getEffect().contains(Effect.VESTMENTSOFHAVOC) ? 1 : 0;
        pieces += getBody().getEffect().contains(Effect.VESTMENTSOFHAVOC) ? 1 : 0;
        pieces += getLegs().getEffect().contains(Effect.VESTMENTSOFHAVOC) ? 1 : 0;
        pieces += getBoots().getEffect().contains(Effect.VESTMENTSOFHAVOC) ? 1 : 0;

        return pieces;
    }

    public int getTotalVestmentsOfHavoc(BuffContext buffs) {
        return countSetPieces(Effect.VESTMENTSOFHAVOC, buffs, getHead(), getBody(), getLegs(), getBoots());
    }

    public int getTotalDracolichPieces() {
        int pieces = 0;

        pieces += getHead().getEffect().contains(Effect.DRACOLICH) ? 1 : 0;
        pieces += getBody().getEffect().contains(Effect.DRACOLICH) ? 1 : 0;
        pieces += getLegs().getEffect().contains(Effect.DRACOLICH) ? 1 : 0;
        pieces += getGloves().getEffect().contains(Effect.DRACOLICH) ? 1 : 0;
        pieces += getBoots().getEffect().contains(Effect.DRACOLICH) ? 1 : 0;

        return pieces;
    }

    public int getTotalDracolichPieces(BuffContext buffs) {
        return countSetPieces(Effect.DRACOLICH, buffs, getHead(), getBody(), getLegs(), getGloves(), getBoots());
    }

    public int getTotalEliteDracolichPieces() {
        int pieces = 0;

        pieces += getHead().getEffect().contains(Effect.ELITEDRACOLICH) ? 1 : 0;
        pieces += getBody().getEffect().contains(Effect.ELITEDRACOLICH) ? 1 : 0;
        pieces += getLegs().getEffect().contains(Effect.ELITEDRACOLICH) ? 1 : 0;
        pieces += getGloves().getEffect().contains(Effect.ELITEDRACOLICH) ? 1 : 0;
        pieces += getBoots().getEffect().contains(Effect.ELITEDRACOLICH) ? 1 : 0;

        return pieces;
    }

    public int getTotalEliteDracolichPieces(BuffContext buffs) {
        return countSetPieces(Effect.ELITEDRACOLICH, buffs, getHead(), getBody(), getLegs(), getGloves(), getBoots());
    }

    public boolean hasFullBarrowsSet(Effect set, BuffContext buffs) {
        return countSetPieces(set, buffs, getHead(), getBody(), getLegs(), getMainhand()) == 4;
    }

    /** An amulet of the forsaken changes the effect of a Barrows set, but not of the golden version. */
    public boolean hasForsakenBarrowsEffect() {
        boolean golden = getHead().getEffect().contains(Effect.GOLDENBARROWS)
                || getBody().getEffect().contains(Effect.GOLDENBARROWS)
                || getLegs().getEffect().contains(Effect.GOLDENBARROWS)
                || getMainhand().getEffect().contains(Effect.GOLDENBARROWS);
        return getNeck().getEffect().contains(Effect.AMULETOFTHEFORSAKEN) && !golden;
    }

    public int countSetPieces(Effect effect, BuffContext buffs, EquipmentSlot... slots) {
        int pieces = 0;
        int pieceValue = 1;

        for (EquipmentSlot slot : slots) {
            if (slot.getEffect().contains(effect)) {
                pieces += pieceValue;
            }
        }

        return pieces;
    }

    public double getTotalArmour(SkillsContext skillsContext) {
        List<EquipmentSlot> equipmentSlots = new ArrayList<>(List.of(
                getOffhand(),
                getHead(),
                getCape(),
                getNeck(),
                getBody(),
                getLegs(),
                getGloves(),
                getBoots(),
                getRing(),
                getQuiver(),
                getPocket()));
        double armour = getFlatArmourBonus();
        armour += (0.0008 * Math.pow(skillsContext.getBoostedDefence(), 3) + 4 * 99 + 40);
        for (EquipmentSlot equipmentSlot : equipmentSlots) {
            armour += equipmentSlot.getArmour();
        }
        return armour;
    }

    public double getTotalLife() {
        List<EquipmentSlot> equipmentSlots = new ArrayList<>(List.of(
                getOffhand(),
                getHead(),
                getCape(),
                getNeck(),
                getBody(),
                getLegs(),
                getGloves(),
                getBoots(),
                getRing(),
                getQuiver(),
                getPocket()));
        double life = 0;
        for (EquipmentSlot equipmentSlot : equipmentSlots) {
            life += equipmentSlot.getLife();
        }
        return life;
    }

    public double getTotalPrayer() {
        List<EquipmentSlot> equipmentSlots = new ArrayList<>(List.of(
                getMainhand(),
                getOffhand(),
                getHead(),
                getCape(),
                getNeck(),
                getBody(),
                getLegs(),
                getGloves(),
                getBoots(),
                getRing(),
                getQuiver(),
                getPocket()));
        double prayer = getFlatPrayerBonus();
        for (EquipmentSlot equipmentSlot : equipmentSlots) {
            prayer += equipmentSlot.getPrayer();
        }
        return prayer;
    }

    public void applyTotalArmourModifier(double mod) {
        List<EquipmentSlot> equipmentSlots = new ArrayList<>(List.of(
                getOffhand(),
                getHead(),
                getCape(),
                getNeck(),
                getBody(),
                getLegs(),
                getGloves(),
                getBoots(),
                getRing(),
                getQuiver(),
                getPocket()));
        for (EquipmentSlot equipmentSlot : equipmentSlots) {
            equipmentSlot.setArmour(equipmentSlot.getArmour() * mod);
        }
    }

    public void applyTotalLifeModifier(double mod) {
        List<EquipmentSlot> equipmentSlots = new ArrayList<>(List.of(
                getOffhand(),
                getHead(),
                getCape(),
                getNeck(),
                getBody(),
                getLegs(),
                getGloves(),
                getBoots(),
                getRing(),
                getQuiver(),
                getPocket()));
        for (EquipmentSlot equipmentSlot : equipmentSlots) {
            equipmentSlot.setLife(equipmentSlot.getLife() * mod);
        }
    }

    public EquipmentSlot getOffhand() {
        return offhand == null ? EquipmentSlot.emptySlot() : offhand;
    }

    public void setOffhand(EquipmentSlot offhand) {
        this.offhand = offhand;
    }

    public EquipmentSlot getMainhand() {
        return mainhand == null ? EquipmentSlot.emptySlot() : mainhand;
    }

    public void setMainhand(EquipmentSlot mainhand) {
        this.mainhand = mainhand;
    }

    public EquipmentSlot getAmmo() {
        return ammo == null ? EquipmentSlot.emptySlot() : ammo;
    }

    public void setAmmo(EquipmentSlot ammo) {
        this.ammo = ammo;
    }

    public boolean hasCrossbow() {
        return getMainhand().getStyle() == WeaponStyle.BOLT;
    }

    /** Bolts only work with a crossbow in the main hand. */
    /** Some effects exist as arrows and as bolts. */
    public boolean hasAmmo(Effect ammo) {
        return hasBolts(ammo) || hasArrows(ammo);
    }

    public boolean hasBolts(Effect bolts) {
        return hasCrossbow() && getAmmo().getEffect().contains(bolts);
    }

    /** Arrows only work with a bow, chargebows included. */
    public boolean hasArrows(Effect arrows) {
        return getMainhand().getStyle() == WeaponStyle.ARROW && getAmmo().getEffect().contains(arrows);
    }

    public EquipmentSlot getRing() {
        return ring == null ? EquipmentSlot.emptySlot() : ring;
    }

    public void setRing(EquipmentSlot ring) {
        this.ring = ring;
    }

    public EquipmentSlot getNeck() {
        return neck == null ? EquipmentSlot.emptySlot() : neck;
    }

    public void setNeck(EquipmentSlot neck) {
        this.neck = neck;
    }

    public EquipmentSlot getPocket() {
        return pocket == null ? EquipmentSlot.emptySlot() : pocket;
    }

    public void setPocket(EquipmentSlot pocket) {
        this.pocket = pocket;
    }

    public EquipmentSlot getCape() {
        return cape == null ? EquipmentSlot.emptySlot() : cape;
    }

    public void setCape(EquipmentSlot cape) {
        this.cape = cape;
    }

    public EquipmentSlot getGloves() {
        return gloves == null ? EquipmentSlot.emptySlot() : gloves;
    }

    public void setGloves(EquipmentSlot gloves) {
        this.gloves = gloves;
    }

    public EquipmentSlot getBoots() {
        return boots == null ? EquipmentSlot.emptySlot() : boots;
    }

    public void setBoots(EquipmentSlot boots) {
        this.boots = boots;
    }

    public EquipmentSlot getLegs() {
        return legs == null ? EquipmentSlot.emptySlot() : legs;
    }

    public void setLegs(EquipmentSlot legs) {
        this.legs = legs;
    }

    public EquipmentSlot getBody() {
        return body == null ? EquipmentSlot.emptySlot() : body;
    }

    public void setBody(EquipmentSlot body) {
        this.body = body;
    }

    public EquipmentSlot getHead() {
        return head == null ? EquipmentSlot.emptySlot() : head;
    }

    public void setHead(EquipmentSlot head) {
        this.head = head;
    }

    public CombatStyles getCombatStyle() {
        return combatStyle;
    }

    public void setCombatStyle(CombatStyles combatStyle) {
        this.combatStyle = combatStyle;
    }

    public int getAbilityDamage() {
        return abilityDamage;
    }

    public void setAbilityDamage(int abilityDamage) {
        this.abilityDamage = abilityDamage;
    }

    public EquipmentSlot getQuiver() {
        return quiver;
    }

    public void setQuiver(EquipmentSlot quiver) {
        this.quiver = quiver;
    }

    public int getTuskaPieces() {
        return tuskaPieces;
    }

    public void setTuskaPieces(int tuskaPieces) {
        this.tuskaPieces = tuskaPieces;
    }

    public int getSliskePieces() {
        return sliskePieces;
    }

    public void setSliskePieces(int sliskePieces) {
        this.sliskePieces = sliskePieces;
    }

    public int getTectonicPieces() {
        return tectonicPieces;
    }

    public void setTectonicPieces(int tectonicPieces) {
        this.tectonicPieces = tectonicPieces;
    }

    public int getEliteTectonicPieces() {
        return eliteTectonicPieces;
    }

    public void setEliteTectonicPieces(int eliteTectonicPieces) {
        this.eliteTectonicPieces = eliteTectonicPieces;
    }

    public int getDracolichPieces() {
        return dracolichPieces;
    }

    public void setDracolichPieces(int dracolichPieces) {
        this.dracolichPieces = dracolichPieces;
    }

    public int getEliteDracolichPieces() {
        return eliteDracolichPieces;
    }

    public void setEliteDracolichPieces(int eliteDracolichPieces) {
        this.eliteDracolichPieces = eliteDracolichPieces;
    }

    public int getTumekensPieces() {
        return tumekensPieces;
    }

    public void setTumekensPieces(int tumekensPieces) {
        this.tumekensPieces = tumekensPieces;
    }

    public double getFlatArmourBonus() {
        return flatArmourBonus;
    }

    public void setFlatArmourBonus(double flatArmourBonus) {
        this.flatArmourBonus = flatArmourBonus;
    }

    public double getFlatPrayerBonus() {
        return flatPrayerBonus;
    }

    public void setFlatPrayerBonus(double flatPrayerBonus) {
        this.flatPrayerBonus = flatPrayerBonus;
    }
}
