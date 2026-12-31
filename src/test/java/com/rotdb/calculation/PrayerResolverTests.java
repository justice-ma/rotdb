package com.rotdb.calculation;

import com.rotdb.calculation.domain.model.context.CalculationContext;
import com.rotdb.calculation.domain.resolvers.PrayerResolver;
import com.rotdb.shared.combat.domain.model.enums.CombatStyles;
import com.rotdb.shared.combat.domain.model.enums.Prayer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks how much damage the selected prayers add, in percent.
 * <p>
 * Expected values come from the RuneScape Wiki (read on 2026-12-30), not from in-game readings: the page of each prayer,
 * <a href="https://runescape.wiki/w/Divine_Rage">Divine Rage</a> and
 * <a href="https://runescape.wiki/w/Amulet_of_zealots">Amulet of zealots</a>.
 */
class PrayerResolverTests {

    /** Leech Melee Strength starts at 2% and grows to 8%, which is what the calculator shows. */
    @ParameterizedTest(name = "{0}: +{1}%")
    @CsvSource({
            "BURSTOFSTRENGTH, 2", "SUPERHUMANSTRENGTH, 4", "ULTIMATESTRENGTH, 6", "CHIVALRY, 7", "PIETY, 8",
            "DIVINERAGE, 5", "LEECHMELEESTRENGTH, 8", "TURMOIL, 10", "MALEVOLENCE, 12"
    })
    void meleePrayersBoostDamage(Prayer prayer, int expected) {
        assertEquals(expected, damageBonus(false, prayer));
    }

    @Test
    void prayersForAnotherStyleDoNothing() {
        assertEquals(0, damageBonus(false, Prayer.DESOLATION));
    }

    @Test
    void divineRageAddsToAnotherDamagePrayer() {
        assertEquals(13, damageBonus(false, Prayer.PIETY, Prayer.DIVINERAGE));
        assertEquals(11, damageBonus(false, Prayer.ULTIMATESTRENGTH, Prayer.DIVINERAGE));
    }

    /** Adds a flat 10% to prayers that boost a single stat, up to 18% with a leech curse or 21% with Divine Rage. */
    @Test
    void amuletOfZealotsBoostsSingleStatPrayers() {
        assertEquals(16, damageBonus(true, Prayer.ULTIMATESTRENGTH));
        assertEquals(18, damageBonus(true, Prayer.LEECHMELEESTRENGTH));
        assertEquals(21, damageBonus(true, Prayer.ULTIMATESTRENGTH, Prayer.DIVINERAGE));
        assertEquals(8, damageBonus(true, Prayer.PIETY));
    }

    /** One boosts damage and the other accuracy, so they can be active together. */
    @Test
    void leechCursesForDamageAndAccuracyWorkTogether() {
        assertEquals(8, damageBonus(false, Prayer.LEECHMELEESTRENGTH, Prayer.LEECHMELEEATTACK));
        assertEquals(18, damageBonus(true, Prayer.LEECHMELEESTRENGTH, Prayer.LEECHMELEEATTACK));
    }

    private static int damageBonus(boolean amuletOfZealots, Prayer first, Prayer... others) {
        CalculationContext context = BaseCombatState.baseState();
        context.getEquipment().getMainhand().setClazz(CombatStyles.MELEE);
        context.setSelectedPrayers(EnumSet.of(first, others));
        context.setZealotsEquipped(amuletOfZealots);
        return PrayerResolver.resolve(context).getPrayerStrengthBonus();
    }
}
