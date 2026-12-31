package com.rotdb.calculation.domain.resolvers;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.shared.combat.domain.model.enums.Prayer;
import com.rotdb.shared.combat.domain.model.player.PrayerContext;

import java.util.EnumSet;
import java.util.List;

public class PrayerResolver {
    private static final EnumSet<Prayer> ZEALOTS = EnumSet.of(
            Prayer.BURSTOFSTRENGTH,
            Prayer.UNSTOPPABLEFORCE,
            Prayer.CHARGE,
            Prayer.DECAY,
            Prayer.SUPERHUMANSTRENGTH,
            Prayer.UNRELENTINGFORCE,
            Prayer.SUPERCHARGE,
            Prayer.HASTENEDDECAY,
            Prayer.ULTIMATESTRENGTH,
            Prayer.OVERPOWERINGFORCE,
            Prayer.OVERCHARGE,
            Prayer.ACCELERATEDDECAY,
            Prayer.LEECHMAGICSTRENGTH,
            Prayer.LEECHMELEESTRENGTH,
            Prayer.LEECHNECROMANCYSTRENGTH,
            Prayer.LEECHRANGEDSTRENGTH,
            Prayer.CLARITYOFTHOUGHT,
            Prayer.SHARPEYE,
            Prayer.MYSTICWILL,
            Prayer.HANDOFJUDGEMENT,
            Prayer.IMPROVEDREFLEXES,
            Prayer.HAWKEYE,
            Prayer.MYSTICLORE,
            Prayer.HANDOFFATE,
            Prayer.INCREDIBLEREFLEXES,
            Prayer.EAGLEEYE,
            Prayer.MYSTICMIGHT,
            Prayer.HANDOFDOOM,
            Prayer.LEECHMELEEATTACK,
            Prayer.LEECHRANGEDATTACK,
            Prayer.LEECHMAGICATTACK,
            Prayer.LEECHNECROMANCYATTACK
    );

    public static PrayerContext resolve(CalculationContext context) {
        PrayerContext out = new PrayerContext();

        var selected = context.getSelectedPrayers();
        if (selected == null || selected.isEmpty()) return out;

        boolean zealotsEquipped = context.isZealotsEquipped();
        var style = context.getEquipment().getMainhand().getClazz();

        List<Prayer> applicable = selected.stream()
                .filter(p -> p.appliesTo(style))
                .toList();

        if (applicable.isEmpty()) return out;

        boolean divineRage = applicable.contains(Prayer.DIVINERAGE);

        for (Prayer prayer : applicable) {
            if (!divineRage || prayer.isStackableWithDivineRage()) {
                out.addPrayerStrengthBonus(prayer.getPrayerStrengthBonus());
                out.addPrayerAccuracyBonus(prayer.getPrayerAccuracyBonus());
            }

            if (zealotsEquipped && ZEALOTS.contains(prayer)) {
                out.setPrayerStrengthBonus(prayer.getPrayerStrengthBonus() == 0 ? out.getPrayerStrengthBonus() :
                        out.getPrayerStrengthBonus() + 10);
                out.setPrayerAccuracyBonus((int) (out.getPrayerAccuracyBonus() == 0 ? out.getPrayerAccuracyBonus() :
                        out.getPrayerAccuracyBonus() * 1.1));
            }
        }

        return out;
    }
}
