package com.rotdb.calculation.domain.model;

import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.combat.domain.model.context.TargetContext;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;
import com.rotdb.shared.combat.domain.model.equipment.FamiliarContext;
import com.rotdb.shared.combat.domain.model.equipment.PerkContext;
import com.rotdb.shared.combat.domain.model.player.*;

import java.util.List;

public class DamageRequest {
    private EquipmentModel equipment;
    private AbilityId abilityId;
    private BuffContext buffs;
    private TargetContext target;
    private SkillsContext skills;
    private PerkContext perks;
    private FamiliarContext familiar;
    private PrayerContext selectedPrayers;
    private SpellContext spell;
    private HitCapMode hitCapMode = HitCapMode.CAP_30000;
    private Integer baseAbilityDamage = null;
    private boolean targetFacingAway = true;
    
    public DamageRequest() {};

    public DamageRequest(EquipmentModel equipment, AbilityId abilityId, BuffContext buffs, TargetContext target,
                         SkillsContext skills, PerkContext perks,
                         FamiliarContext familiar, PrayerContext selectedPrayers, SpellContext spell, HitCapMode hitCapMode, Integer baseAbilityDamage) {
        this.equipment = equipment;
        this.abilityId = abilityId;
        this.buffs = buffs;
        this.target = target;
        this.skills = skills;
        this.perks = perks;
        this.familiar = familiar;
        this.selectedPrayers = selectedPrayers;
        this.spell = spell;
        this.hitCapMode = hitCapMode;
        this.baseAbilityDamage = baseAbilityDamage;
    }

    public EquipmentModel getEquipment() {
        return equipment;
    }

    public AbilityId getAbilityId() {
        return abilityId;
    }

    public BuffContext getBuffs() {
        return buffs;
    }

    public TargetContext getTarget() {
        return target;
    }

    public SkillsContext getSkills() {
        return skills;
    }

    public PerkContext getPerks() {
        return perks;
    }

    public FamiliarContext getFamiliar() {
        return familiar;
    }

    public PrayerContext getSelectedPrayers() {
        return selectedPrayers;
    }

    public void setEquipment(EquipmentModel equipment) {
        this.equipment = equipment;
    }

    public void setAbilityId(AbilityId abilityId) {
        this.abilityId = abilityId;
    }

    public void setBuffs(BuffContext buffs) {
        this.buffs = buffs;
    }

    public void setTarget(TargetContext target) {
        this.target = target;
    }

    public void setSkills(SkillsContext skills) {
        this.skills = skills;
    }

    public void setPerks(PerkContext perks) {
        this.perks = perks;
    }

    public void setFamiliar(FamiliarContext familiar) {
        this.familiar = familiar;
    }

    public void setSelectedPrayers(PrayerContext selectedPrayers) {
        this.selectedPrayers = selectedPrayers;
    }

    public void setPotion(List<PotionContext> potionContext) {
        buffs.setPotionBuffs(potionContext);
    }

    public SpellContext getSpell() {
        return spell;
    }

    public void setSpell(SpellContext spell) {
        this.spell = spell;
    }

    public HitCapMode getHitCapMode() {
        return hitCapMode;
    }

    public void setHitCapMode(HitCapMode hitCapMode) {
        this.hitCapMode = hitCapMode;
    }

    public Integer getBaseAbilityDamage() {
        return baseAbilityDamage;
    }

    public void setBaseAbilityDamage(Integer baseAbilityDamage) {
        this.baseAbilityDamage = baseAbilityDamage;
    }

    public boolean isTargetFacingAway() {
        return targetFacingAway;
    }

    /**
     * Whether the target is facing away from the player, which some effects need. The calculator assumes it is.
     * The simulator should always set this from the rotation.
     */
    public void setTargetFacingAway(boolean targetFacingAway) {
        this.targetFacingAway = targetFacingAway;
    }
}
