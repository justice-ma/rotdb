package com.rotdb.calculation.domain.model.context;

import com.rotdb.calculation.domain.model.DamageFigures;
import com.rotdb.calculation.domain.model.DamageRow;
import com.rotdb.calculation.domain.model.DamageModifier;
import com.rotdb.calculation.domain.model.DerivedStatsResult;
import com.rotdb.calculation.domain.model.EffectiveStatsResult;
import com.rotdb.shared.combat.domain.model.context.AbilityContext;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.context.TargetContext;
import com.rotdb.shared.combat.domain.model.enums.Effect;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;
import com.rotdb.shared.combat.domain.model.enums.Prayer;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentSlot;
import com.rotdb.shared.combat.domain.model.equipment.FamiliarContext;
import com.rotdb.shared.combat.domain.model.equipment.PerkContext;
import com.rotdb.shared.combat.domain.model.player.BuffContext;
import com.rotdb.shared.combat.domain.model.player.PrayerContext;
import com.rotdb.shared.combat.domain.model.player.SkillsContext;
import com.rotdb.shared.combat.domain.model.player.SpellContext;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

public class CalculationContext {
    private DamageContext damage = new DamageContext();
    private EquipmentModel equipment;
    private EquipmentSlot equipmentSlot;
    private AbilityContext ability;
    private AbilityHitsContext abilityHits;
    private SkillsContext skills;
    private BuffContext buffs;
    private TargetContext target;
    private PerkContext perks;
    private FamiliarContext familiar;
    private PrayerContext prayer;
    private EnumSet<Prayer> selectedPrayers;
    private SpellContext spellContext;
    private boolean zealotsEquipped;
    private boolean perfectEquilibriumSecondPass;
    private double hitChance;
    /** The Perfect Equilibrium stacks that deal the most damage. Null when not asked for, or when every count deals the same. */
    private Integer optimalStacks;
    private HitCapMode hitCapMode;
    /** The damage and the hits if there were no hit cap. Null when the cap takes nothing away. */
    private DamageFigures uncapped;
    private List<AbilityHitsContext> uncappedHits;
    private boolean targetFacingAway = true;
    /** The bolt effect that has triggered, or empty for none. Null until then, when every effect counts for its chance. */
    private Map<Effect, Double> boltProcs;
    /** Null unless the breakdown is asked for. */
    private RecordedSteps recordedSteps;
    private List<DamageRow> rows;
    private EffectiveStatsResult effectiveStatsResult;
    private DerivedStatsResult derivedStatsResult;

    public boolean debug = false;
    public boolean finalPrint = false;

    public Map<Effect, Double> getBoltProcs() {
        return boltProcs;
    }

    public void setBoltProcs(Map<Effect, Double> boltProcs) {
        this.boltProcs = boltProcs;
    }

    public EquipmentSlot getEquipmentSlot() {
        return equipmentSlot;
    }

    public void setEquipmentSlot(EquipmentSlot equipmentSlot) {
        this.equipmentSlot = equipmentSlot;
    }

    public EquipmentModel getEquipment() {
        return equipment;
    }

    public void setEquipment(EquipmentModel equipment) {
        this.equipment = equipment;
    }

    public DamageContext getDamage() {
        return damage;
    }

    public void setDamage(DamageContext damage) {
        this.damage = damage;
    }

    public SkillsContext getSkills() {
        return skills;
    }

    public void setSkills(SkillsContext skills) {
        this.skills = skills;
    }

    public AbilityHitsContext getAbilityHits() {
        return abilityHits;
    }

    public void setAbilityHits(AbilityHitsContext abilityHits) {
        this.abilityHits = abilityHits;
    }

    public AbilityContext getAbility() {
        return ability;
    }

    public void setAbility(AbilityContext ability) {
        this.ability = ability;
    }

    public BuffContext getBuffs() {
        return buffs;
    }

    public void setBuffs(BuffContext buffs) {
        this.buffs = buffs;
    }

    public TargetContext getTarget() {
        return target;
    }

    public void setTarget(TargetContext target) {
        this.target = target;
    }

    public PerkContext getPerks() {
        return perks;
    }

    public void setPerks(PerkContext perks) {
        this.perks = perks;
    }

    public FamiliarContext getFamiliar() {
        return familiar;
    }

    public void setFamiliar(FamiliarContext familiar) {
        this.familiar = familiar;
    }

    public PrayerContext getPrayer() {
        return prayer;
    }

    public void setPrayer(PrayerContext prayer) {
        this.prayer = prayer;
    }

    public boolean isPerfectEquilibriumSecondPass() {
        return perfectEquilibriumSecondPass;
    }

    public void setPerfectEquilibriumSecondPass(boolean perfectEquilibriumSecondPass) {
        this.perfectEquilibriumSecondPass = perfectEquilibriumSecondPass;
    }

    public EnumSet<Prayer> getSelectedPrayers() {
        return selectedPrayers;
    }

    public void setSelectedPrayers(EnumSet<Prayer> selectedPrayers) {
        this.selectedPrayers = selectedPrayers;
    }

    public boolean isZealotsEquipped() {
        return zealotsEquipped;
    }

    public void setZealotsEquipped(boolean zealotsEquipped) {
        this.zealotsEquipped = zealotsEquipped;
    }

    public double getHitChance() {
        return hitChance;
    }

    public void setHitChance(double hitChance) {
        this.hitChance = hitChance;
    }

    public SpellContext getSpellContext() {
        return spellContext;
    }

    public void setSpellContext(SpellContext spellContext) {
        this.spellContext = spellContext;
    }

    public Integer getOptimalStacks() {
        return optimalStacks;
    }

    public void setOptimalStacks(Integer optimalStacks) {
        this.optimalStacks = optimalStacks;
    }

    public HitCapMode getHitCapMode() {
        return hitCapMode;
    }

    public void setHitCapMode(HitCapMode hitCapMode) {
        this.hitCapMode = hitCapMode;
    }

    public boolean isTargetFacingAway() {
        return targetFacingAway;
    }

    public void setTargetFacingAway(boolean targetFacingAway) {
        this.targetFacingAway = targetFacingAway;
    }

    public EffectiveStatsResult getEffectiveStatsResult() {
        return effectiveStatsResult;
    }

    public void setEffectiveStatsResult(EffectiveStatsResult effectiveStatsResult) {
        this.effectiveStatsResult = effectiveStatsResult;
    }

    public DerivedStatsResult getDerivedStatsResult() {
        return derivedStatsResult;
    }

    public void setDerivedStatsResult(DerivedStatsResult derivedStatsResult) {
        this.derivedStatsResult = derivedStatsResult;
    }

    public DamageFigures getUncapped() {
        return uncapped;
    }

    public void setUncapped(DamageFigures uncapped) {
        this.uncapped = uncapped;
    }

    public List<AbilityHitsContext> getUncappedHits() {
        return uncappedHits;
    }

    public void setUncappedHits(List<AbilityHitsContext> uncappedHits) {
        this.uncappedHits = uncappedHits;
    }

    public RecordedSteps getRecordedSteps() {
        return recordedSteps;
    }

    public void setRecordedSteps(RecordedSteps recordedSteps) {
        this.recordedSteps = recordedSteps;
    }

    public List<DamageRow> getRows() {
        return rows;
    }

    public void setRows(List<DamageRow> rows) {
        this.rows = rows;
    }

    /** Keeps the hits as they are now for the breakdown, if it is asked for. */
    public void record(DamageModifier modifier) {
        if (recordedSteps != null) recordedSteps.add(modifier, ability.getHits());
    }
}
