package com.rotdb.calculation.application.mapper;

import com.rotdb.calculation.api.dto.DamageCalcRequestDto;
import com.rotdb.calculation.application.normalization.BuffRequestNormalizer;
import com.rotdb.shared.combat.domain.model.enums.BuffId;
import com.rotdb.shared.combat.domain.model.player.BuffContext;
import org.springframework.stereotype.Component;

@Component
public class BuffContextMapper {
    public BuffContext from(DamageCalcRequestDto.BuffIds buffs) {
        BuffContext buff = new BuffContext();
        buff.setBuffSet(buffs.enabledBuffs());
        buff.setBuffStacks(buffs.buffStacks());

        if (buff.getBuffSet() != null && buff.getBuffStacks() != null && !buff.getBuffStacks().containsKey(BuffId.BOOKUPTIME)) {
            buff.getBuffSet().add(BuffId.BOOKUPTIME);
            buff.getBuffStacks().put(BuffId.BOOKUPTIME, 66);
        }

        // Without a chance entered, the calculator uses the bolt's own. The normalizer would turn a missing one into 0%.
        boolean boltChanceEntered = buff.getBuffStacks() != null && buff.getBuffStacks().containsKey(BuffId.BOLTPROCCHANCE);
        if (buff.getBuffSet() != null && !boltChanceEntered) {
            buff.getBuffSet().remove(BuffId.BOLTPROCCHANCE);
        }

        return BuffRequestNormalizer.normalize(buff);
    }
}
