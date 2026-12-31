package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.modifiers.abilityDamage.HitCapModifier;
import com.rotdb.shared.ability.AbilityId;
import com.rotdb.shared.ability.AbilityProvider;
import com.rotdb.shared.combat.domain.model.context.AbilityHitsContext;
import com.rotdb.shared.combat.domain.model.enums.HitCapMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks the limit on the damage of a single hit.
 * <p>
 * The rules come from the RuneScape Wiki (read on 2026-12-31): <a href="https://runescape.wiki/w/Maximum_hit">Maximum
 * hit</a> and <a href="https://runescape.wiki/w/Damage_cap">Damage cap</a>. A hit deals up to 30,000, critical strike or
 * not, or 32,500 to the red health bar of Zamorak, Lord of Chaos. Leagues have no limit. The cap comes after every other
 * modifier and counts for each hit separately.
 * <p>
 * Damage is rolled evenly between the minimum and the maximum, and only a roll above the cap is lowered. So the averages
 * expected here are worked out from the rolls: capping the average instead would overlook the rolls that lose damage.
 */
class HitCapModifierTests {

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"CAP_30000, 30000", "CAP_32500, 32500", "UNCAPPED, 60000"})
    void limitsTheHighestHit(HitCapMode mode, int highest) {
        AbilityHitsContext hit = capped(mode, hit(36_000, 40_000, 0.1));

        assertEquals(highest, hit.getCritMax());
        assertEquals(Math.min(highest, 40_000), hit.getNonCritMax());
    }

    @Test
    void leavesSmallerHitsAlone() {
        AbilityHitsContext hit = capped(HitCapMode.CAP_30000, hit(10_000, 12_000, 0.1));

        assertEquals(List.of(10_000, 11_000, 12_000), List.of(hit.getNonCritMin(), hit.getNonCritDamage(), hit.getNonCritMax()));
        assertEquals(List.of(15_000, 16_500, 18_000), List.of(hit.getCritMin(), hit.getCritDamage(), hit.getCritMax()));
        assertEquals(11_550, hit.getCurrentDamage());
    }

    @Test
    void everyHitHasItsOwnCap() {
        CalculationContext context = contextWith(HitCapMode.CAP_30000, hit(40_000, 40_000, 0), hit(20_000, 20_000, 0));
        new HitCapModifier().apply(context);

        assertEquals(List.of(30_000, 20_000),
                context.getAbility().getHits().stream().map(AbilityHitsContext::getCurrentDamage).toList());
    }

    /** From 25,000 to 35,000, half the rolls average 27,500 and the other half are lowered to 30,000. */
    @ParameterizedTest(name = "{0} to {1}: {2}")
    @CsvSource({"25000, 35000, 28750", "28000, 32000, 29500", "20000, 40000, 27500", "31000, 35000, 30000"})
    void onlyRollsAboveTheCapAreLowered(int min, int max, int average) {
        AbilityHitsContext hit = capped(HitCapMode.CAP_30000, hit(min, max, 0));

        assertEquals(average, hit.getNonCritDamage(), 1);
        assertEquals(average, hit.getCurrentDamage(), 1);
    }

    /** Critical strikes go from 27,000 to 33,000, so half of them average 28,500 and the other half are lowered to 30,000. */
    @Test
    void onlyCriticalStrikesAboveTheCapAreLowered() {
        AbilityHitsContext hit = capped(HitCapMode.CAP_30000, hit(18_000, 22_000, 0.1));

        assertEquals(29_250, hit.getCritDamage(), 1);
    }

    /** Critical strikes are 50% stronger here. In the first three cases they all deal 30,000, and ordinary hits 27,000. */
    @ParameterizedTest(name = "{0} to {1}, {2} chance: {3}")
    @CsvSource({
            "26000, 28000, 0.1, 27300", "26000, 28000, 0.5, 28500", "26000, 28000, 1, 30000",
            "18000, 22000, 0.5, 24625", "10000, 12000, 0.5, 13750"
    })
    void theOverallAverageMixesCappedHits(int min, int max, double critChance, int average) {
        assertEquals(average, capped(HitCapMode.CAP_30000, hit(min, max, critChance)).getCurrentDamage(), 1);
    }

    /**
     * The FSOA rolls the critical strike bonus as well, here from 65% to 75%, so its hits are less evenly spread. The
     * average is compared with that of every combination of a damage roll and a bonus.
     */
    @ParameterizedTest(name = "{0} to {1}")
    @CsvSource({"18150, 20625", "17000, 18500", "14000, 20000", "16500, 17500"})
    void theFsoaRollsItsCriticalStrikeBonusToo(int min, int max) {
        AbilityHitsContext hit = new AbilityHitsContext();
        hit.setCurrentMin(min);
        hit.setCurrentMax(max);
        hit.setCurrentDamage((min + max) / 2);
        hit.setCritAndNonDamages(0.5, 0.65, 0.75, 0.7);
        double total = 0;
        int steps = 1000;
        for (int i = 0; i < steps; i++) {
            double roll = min + (max - min) * (i + 0.5) / steps;
            for (int j = 0; j < steps; j++) total += Math.min(30_000, roll * (1.65 + 0.1 * (j + 0.5) / steps));
        }

        capped(HitCapMode.CAP_30000, hit);

        assertEquals(total / steps / steps, hit.getCritDamage(), 2);
    }

    /** Shadow Tendrils always critically strikes, so its overall damage is that of a critical strike, whatever its chance. */
    @Test
    void hitsThatAlwaysCriticallyStrikeOnlyCountTheirCriticalStrikes() {
        AbilityHitsContext hit = hit(18_000, 22_000, 0.1);
        hit.setCurrentMin(hit.getCritMin());
        hit.setCurrentMax(hit.getCritMax());
        hit.setCurrentDamage(hit.getCritDamage());

        capped(HitCapMode.CAP_30000, hit);

        assertEquals(27_000, hit.getCurrentMin());
        assertEquals(29_250, hit.getCurrentDamage(), 1);
        assertEquals(30_000, hit.getCurrentMax());
    }

    /** Damage over time never critically strikes, so its critical strike values are the same as its ordinary ones. */
    @Test
    void damageOverTimeIsCappedWithoutCriticalStrikes() {
        AbilityHitsContext hit = hit(25_000, 35_000, 0.5);
        hit.setCurrentMin(25_000);
        hit.setCurrentMax(35_000);
        hit.setCurrentDamage(30_000);
        hit.setCritAndNonDamages(0, 0, 0, 0);

        capped(HitCapMode.CAP_30000, hit);

        assertEquals(28_750, hit.getCurrentDamage(), 1);
        assertEquals(List.of(25_000, 30_000), List.of(hit.getCurrentMin(), hit.getCurrentMax()));
    }

    /** The site's overall minimum and maximum also mix ordinary hits and critical strikes by their chance. */
    @Test
    void theOverallRangeMixesCappedHits() {
        AbilityHitsContext hit = capped(HitCapMode.CAP_30000, hit(26_000, 28_000, 0.1));

        assertEquals(26_400, hit.getCurrentMin(), 1);
        assertEquals(28_200, hit.getCurrentMax(), 1);
    }

    private static AbilityHitsContext capped(HitCapMode mode, AbilityHitsContext hit) {
        new HitCapModifier().apply(contextWith(mode, hit));
        return hit;
    }

    private static CalculationContext contextWith(HitCapMode mode, AbilityHitsContext... hits) {
        CalculationContext context = BaseCombatState.baseState();
        context.setHitCapMode(mode);
        context.setAbility(AbilityProvider.get(AbilityId.OVERPOWER, context.getEquipment(), context.getBuffs())
                .copyWithHits(List.of(hits)));
        return context;
    }

    /** A hit as the critical strike step leaves it, with critical strikes that deal 50% more. */
    private static AbilityHitsContext hit(int min, int max, double critChance) {
        AbilityHitsContext hit = new AbilityHitsContext();
        hit.setCritChanceModifier(critChance);
        hit.setCurrentMin(min);
        hit.setCurrentMax(max);
        hit.setCurrentDamage((min + max) / 2);
        hit.setCritAndNonDamages(critChance, 0.5, 0.5, 0.5);
        return hit;
    }
}
