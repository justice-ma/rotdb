package com.rotdb.calculation.api.mapper;

import com.rotdb.calculation.api.dto.DamageCalcRequestDto;
import com.rotdb.calculation.application.mapper.*;
import com.rotdb.calculation.domain.model.DamageRequest;
import com.rotdb.shared.combat.domain.model.context.TargetContext;
import com.rotdb.shared.combat.domain.model.enums.EquipmentIdSource;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;
import com.rotdb.shared.combat.domain.model.equipment.FamiliarContext;
import com.rotdb.shared.combat.domain.model.equipment.PerkContext;
import com.rotdb.shared.combat.domain.model.player.*;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public final class DamageRequestMapper {
    private final EquipmentContextMapper equipmentContextMapper;
    private final SkillsContextMapper skillsContextMapper;
    private final BuffContextMapper buffContextMapper;
    private final TargetContextMapper targetContextMapper;
    private final PotionContextMapper potionContextMapper;
    private final SpellContextMapper spellContextMapper;
    private final PrayerContextMapper prayerContextMapper;
    private final FamiliarContextMapper familiarContextMapper;
    private final PerkContextMapper perkContextMapper;
    private final HitCapModeMapper hitCapModeMapper;

    public DamageRequestMapper(EquipmentContextMapper equipmentContextMapper, SkillsContextMapper skillsContextMapper,
                               BuffContextMapper buffContextMapper, TargetContextMapper targetContextMapper,
                               PotionContextMapper potionContextMapper, SpellContextMapper spellContextMapper,
                               PrayerContextMapper prayerContextMapper, FamiliarContextMapper familiarContextMapper,
                               PerkContextMapper perkContextMapper, HitCapModeMapper hitCapModeMapper) {
        this.equipmentContextMapper = equipmentContextMapper;
        this.skillsContextMapper = skillsContextMapper;
        this.buffContextMapper = buffContextMapper;
        this.targetContextMapper = targetContextMapper;
        this.potionContextMapper = potionContextMapper;
        this.spellContextMapper = spellContextMapper;
        this.prayerContextMapper = prayerContextMapper;
        this.familiarContextMapper = familiarContextMapper;
        this.perkContextMapper = perkContextMapper;
        this.hitCapModeMapper = hitCapModeMapper;
    }

    public DamageRequest fromOfficialEquipmentIds(DamageCalcRequestDto request) {
        return from(request, EquipmentIdSource.OFFICIAL);
    }

    public DamageRequest fromInternalEquipmentIds(DamageCalcRequestDto request) {
        return from(request, EquipmentIdSource.INTERNAL);
    }

    public DamageRequest from(DamageCalcRequestDto request, EquipmentIdSource equipmentIdSource) {
        return from(request, equipmentContextMapper.from(request.equipment(), equipmentIdSource));
    }

    /**
     * The same request once for every whole percent of the target's life, from 100 down to 1. Each gets its own buffs, because a
     * calculation uses up Greater Fury. The equipment is shared, so that it's read from the database only once. Finish this list
     * before calculating: a calculation stores the combat style on the equipment, and a named target's affinity depends on it.
     */
    public List<DamageRequest> atEveryTargetLife(DamageCalcRequestDto request) {
        EquipmentModel equipment = equipmentContextMapper.from(request.equipment(), EquipmentIdSource.INTERNAL);
        List<DamageRequest> requests = new ArrayList<>();
        for (int percent = 100; percent >= 1; percent--) {
            DamageRequest atPercent = from(request, equipment);
            atPercent.getTarget().setMaxHp(100);
            atPercent.getTarget().setCurrentHp(percent);
            requests.add(atPercent);
        }
        return requests;
    }

    private DamageRequest from(DamageCalcRequestDto request, EquipmentModel equipment) {
        BuffContext buffs = buffContextMapper.from(request.buffs());
        SkillsContext skills = skillsContextMapper.from(request.skills(), buffs);
        List<PotionContext> potion = potionContextMapper.from(request.potions());
        SpellContext spell = spellContextMapper.from(request.spell());
        PrayerContext prayer = prayerContextMapper.from(request.selectedPrayers());
        FamiliarContext familiar = familiarContextMapper.from(request.selectedFamiliar());
        PerkContext perks = perkContextMapper.from(request.perks(), buffs);
        HitCapMode hitCapMode = hitCapModeMapper.from(request.hitCapMode());

        DamageRequest dr = new DamageRequest();
        dr.setEquipment(equipment);
        dr.setAbilityId(request.abilityId());
        dr.setSkills(skills);
        dr.setBuffs(buffs);
        dr.setPotion(potion);
        dr.setHitCapMode(hitCapMode);

        TargetContext target = targetContextMapper.from(
                request.targetTitle(),
                request.targetCurrentHp(),
                request.targetMaxHp(),
                request.targetSize(),
                equipment);
        if (request.hitChance() != null) target.setTypedHitChance(Math.clamp(request.hitChance(), 0, 100) / 100);
        dr.setTarget(target);
        dr.setSpell(spell);
        dr.setSelectedPrayers(prayer);
        dr.setFamiliar(familiar);
        dr.setPerks(perks);
        dr.setBaseAbilityDamage(request.baseAbilityDamage());

        return dr;
    }
}
