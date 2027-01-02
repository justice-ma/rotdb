package com.rotdb.calculation.domain.engine;

import com.rotdb.calculation.application.mapper.*;
import com.rotdb.calculation.application.normalization.DamageRequestNormalizer;
import com.rotdb.calculation.application.validation.DamageRequestValidator;
import com.rotdb.calculation.application.validation.PrayerRequestValidator;
import com.rotdb.calculation.domain.model.*;
import com.rotdb.calculation.domain.resolvers.abilityDamage.criticalStrike.*;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.model.context.ContextBuilder;
import com.rotdb.calculation.domain.model.context.DamageContext;
import com.rotdb.calculation.domain.model.context.RecordedSteps;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.equipment.EquipmentModel;
import com.rotdb.shared.combat.domain.model.equipment.FamiliarContext;
import com.rotdb.shared.combat.domain.model.equipment.PerkContext;
import com.rotdb.shared.combat.domain.model.player.BuffContext;
import com.rotdb.shared.combat.domain.model.player.SkillsContext;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.IntStream;

@Service
public final class CalculationEngine {
    private final PostCriticalPipeline postCriticalPipeline = new PostCriticalPipeline();
    private final PreCriticalPipeline preCriticalPipeline = new PreCriticalPipeline();
    private final StatPreparation statPreparation = new StatPreparation();
    private final DamageRequestNormalizer normalizer = new DamageRequestNormalizer();
    private final DamageRequestValidator validator = new DamageRequestValidator();
    private final PrayerRequestValidator prayerValidator = new PrayerRequestValidator();


    public DamageResult calculateAbilityDamageFromStart(DamageRequest request) {
        return calculateAbilityDamage(request, false);
    }

    public DamageResult calculateAbilityDamageFromBaseAbilityDamage(DamageRequest request) {
        if (request.getBaseAbilityDamage() == null || request.getBaseAbilityDamage() == 0) {
            return calculateAbilityDamage(request, false);
        }
        return calculateAbilityDamage(request, true);
    }

    /** What each stage adds to the same damage as {@link #calculateAbilityDamageFromStart}. */
    public DamageBreakdown calculateBreakdown(DamageRequest request) {
        CalculationContext context = calculate(request, false, new RecordedSteps());
        return new DamageBreakdown(context.getDamage().getBaseDamage(), context.getRows());
    }

    private DamageResult calculateAbilityDamage(DamageRequest request, boolean baseAbilityDamageProvided) {
        return mapToResult(calculate(request, baseAbilityDamageProvided, null));
    }

    private CalculationContext calculate(DamageRequest request, boolean baseAbilityDamageProvided, RecordedSteps recordedSteps) {
        validator.validate(request);
        request = normalizer.normalize(request);

        CalculationContext context = ContextBuilder.build(request);
        context.setRecordedSteps(recordedSteps);

        context.setEffectiveStatsResult(calculateEffectiveStats(context.getSkills(), context.getEquipment(), context.getBuffs(), context.getFamiliar(), context.getPerks()));
        context.setDerivedStatsResult(calculateDerivedStats(request));

        prayerValidator.validatePrayers(context.getSelectedPrayers());
        preCriticalPipeline.run(context, baseAbilityDamageProvided);

        if (baseAbilityDamageProvided) {
            context.getDamage().setBaseDamage(request.getBaseAbilityDamage());
            if (context.getEquipment().getMainhand().getClazz() != CombatStyles.ALL) {
                context.getEquipment().setCombatStyle(context.getEquipment().getMainhand().getClazz());
            } else {
                context.getEquipment().setCombatStyle(CombatStyles.MELEE);
            }
        }

        postCriticalPipeline.run(context);
        return context;
    }

    public DerivedStatsResult calculateDerivedStats(DamageRequest request) {
        request = normalizer.normalize(request);
        return mapDerivedStats(request.getSkills(), request.getEquipment(), request.getBuffs());
    }

    private EffectiveStatsResult calculateEffectiveStats(SkillsContext skills, EquipmentModel equipment, BuffContext buffs,
                                                         FamiliarContext familiar, PerkContext perks) {
        statPreparation.run(skills, buffs);
        double baseChance = 0.1;
        double baseDamage = BaseCritResolver.resolve(skills, equipment);
        CritBonus globalBonus = GlobalCritResolver.resolve(buffs, familiar, equipment, perks);
        double globalChance = baseChance + globalBonus.getChanceDelta();
        double globalDamage = baseDamage + globalBonus.getDamageDelta();

        return mapEffectiveStats(equipment, buffs, globalChance, globalDamage, skills);
    }

    public EffectiveStatsResult calculateEffectiveStats(EffectiveStatsRequest request) {
        return calculateEffectiveStats(request.getSkillsContext(), request.getEquipmentModel(),
                request.getBuffContext(), request.getFamiliarContext(), request.getPerkContext());
    }

    public DamageResult mapToResult(CalculationContext context) {
        DamageContext damage = context.getDamage();

        return new DamageResult(
                damage.getCurrentMin(),
                damage.getCurrentMax(),
                damage.getCurrentDamage(),
                damage.getCritMin(),
                damage.getCritMax(),
                damage.getCritDamage(),
                damage.getNonCritMin(),
                damage.getNonCritMax(),
                damage.getNonCritDamage(),
                (int) (damage.getMinPercent()),
                (int) (damage.getMaxPercent()),
                mapHits(context.getAbility().getHits()),
                mapDerivedStats(context.getSkills(), context.getEquipment(), context.getBuffs()),
                context.getEffectiveStatsResult(),
                context.getOptimalStacks(),
                context.getUncapped(),
                context.getUncappedHits() == null ? null : mapHits(context.getUncappedHits()));
    }

    private static List<HitResult> mapHits(List<AbilityHitsContext> abilityHits) {
        return IntStream.range(0, abilityHits.size())
                .mapToObj(i -> {
                    var h = abilityHits.get(i);
                    return new HitResult(
                            h.getCurrentMin(),
                            h.getCurrentMax(),
                            h.getCurrentDamage(),
                            h.getCritMin(),
                            h.getCritMax(),
                            h.getCritDamage(),
                            h.getNonCritMin(),
                            h.getNonCritMax(),
                            h.getNonCritDamage(),
                            i,
                            h.getType()
                    );
                })
                .toList();
    }

    private DerivedStatsResult mapDerivedStats(SkillsContext skills, EquipmentModel equipment, BuffContext buffs) {
        int baseMaxHp = skills.getMaxHp();
        int equipmentLifeBonus = (int) equipment.getTotalLife();
        int effectiveMaxHp = baseMaxHp + equipmentLifeBonus;

        return new DerivedStatsResult(
                baseMaxHp,
                equipmentLifeBonus,
                effectiveMaxHp
        );
    }

    private EffectiveStatsResult mapEffectiveStats(EquipmentModel equipment, BuffContext buffs, double critChance, double critDamage, SkillsContext skillsContext) {
        double prayer = equipment.getTotalPrayer();
        double armour = equipment.getTotalArmour(skillsContext);

        return new EffectiveStatsResult(critChance, critDamage, armour, prayer);
    }
}
