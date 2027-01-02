package com.rotdb.api;

import com.jayway.jsonpath.JsonPath;
import com.rotdb.TestFiles;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks that damage requests reach the calculator with their equipment, prayers, potions and hit chance. The damage itself is
 * checked in the calculation tests. The items are added for each test and rolled back, so the tests also work on an empty database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DamageControllerTest {
    private static final int OFFICIAL_STAFF_ID = 2_000_000_001;
    private static final int OFFICIAL_SCRIMSHAW_ID = 2_000_000_002;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate database;

    private long staff;
    private long hat;

    @BeforeEach
    void addItems() {
        staff = addItem("Test staff", "TWOHANDED", 0, "{}");
        hat = addItem("Test hat", "HEAD", 50, "{}");
        long scrimshaw = addItem("Test scrimshaw", "POCKET", 0, "{ELEMENTSSCRIM}");
        addOfficialId(OFFICIAL_STAFF_ID, staff);
        addOfficialId(OFFICIAL_SCRIMSHAW_ID, scrimshaw);
    }

    @Test
    void aWeaponAloneDealsDamage() throws Exception {
        assertTrue(averageDamage("/damage/calculate", request("baseline")) > 0);
    }

    @Test
    void prayersPotionsAndEquipmentRaiseDamage() throws Exception {
        int baseline = averageDamage("/damage/calculate", request("baseline"));

        assertTrue(averageDamage("/damage/calculate", request("prayer_only")) > baseline);
        assertTrue(averageDamage("/damage/calculate", request("potion_only")) > baseline);
        assertTrue(averageDamage("/damage/calculate", request("equipment_only")) > baseline);
    }

    /** Hits can each be a point off, because they are rounded down. */
    @Test
    void aTypedHitChanceScalesDamage() throws Exception {
        int full = averageDamage("/damage/calculate", requestWithHitChance("null"));

        assertEquals(full / 2.0, averageDamage("/damage/calculate", requestWithHitChance("50")), 5);
        assertEquals(full, averageDamage("/damage/calculate", requestWithHitChance("150")));
        assertEquals(0, averageDamage("/damage/calculate", requestWithHitChance("-5")));
    }

    /** Each ability in a batch gets its own copy of the request. */
    @Test
    void aBatchKeepsTheTypedHitChance() throws Exception {
        assertEquals(batchDamage(requestWithHitChance("null")) / 2, batchDamage(requestWithHitChance("50")), 5);
    }

    /** Snap Shot's second hit sets off the extra attack, so two stacks are optimal. The one sent with it is ignored. */
    @Test
    void optimalStacksAreUsedAndNamed() throws Exception {
        long bow = addItem("Test Bow of the Last Guardian", "TWOHANDED", 0, "{}");
        database.update("UPDATE equipment SET class = 'RANGED', style = 'ARROW' WHERE id = ?", bow);
        String withStacks = bowRequest(bow, "\"BALANCEBYFORCE\"", 2);
        String optimal = bowRequest(bow, "\"BALANCEBYFORCE\", \"OPTIMALPERFECTEQUILIBRIUM\"", 1);

        String single = send("/damage/calculate", optimal);
        String batch = send("/damage/calculate/batch", "{\"base\": %s, \"abilityIds\": [\"SNAPSHOT\"]}".formatted(optimal));

        int best = averageDamage("/damage/calculate", withStacks);
        assertTrue(best > averageDamage("/damage/calculate", bowRequest(bow, "\"BALANCEBYFORCE\"", 1)));
        assertEquals(best, JsonPath.<Integer>read(single, "$.totalAvgDamage"));
        assertEquals(2, JsonPath.<Integer>read(single, "$.optimalStacks"));
        assertEquals(best, JsonPath.<Double>read(batch, "$.SNAPSHOT.avg"));
        assertEquals(2, JsonPath.<Integer>read(batch, "$.SNAPSHOT.optimalStacks"));
    }

    private static String bowRequest(long bow, String buffs, int stacks) {
        return """
                {"abilityId": "SNAPSHOT", "skills": {"ranged": 120}, "equipment": {"mainhandId": %d}, "spell": "INCITEFEAR",
                 "buffs": {"enabledBuffs": [%s], "buffStacks": {"PERFECTEQUILIBRIUMSTACKS": %d}}, "potions": [],
                 "selectedPrayers": [], "perks": {"selectedPerks": {}}}""".formatted(bow, buffs, stacks);
    }

    /** The hat is far stronger than any real one, so that the basic attack passes the hit cap. */
    @Test
    void theDamageWithoutTheHitCapIsSent() throws Exception {
        long strongHat = addItem("Test strong hat", "HEAD", 50_000, "{}");
        String capped = request("equipment_only").replace("\"headId\": " + hat, "\"headId\": " + strongHat)
                .replace("GREATERCONCENTRATEDBLAST", "MAGICAUTO");
        int expected = averageDamage("/damage/calculate", capped.replaceFirst("\\{", "{\"hitCapMode\": \"UNCAPPED\","));

        String single = send("/damage/calculate", capped);
        String batch = send("/damage/calculate/batch", "{\"base\": %s, \"abilityIds\": [\"MAGICAUTO\"]}".formatted(capped));

        assertTrue(JsonPath.<Integer>read(single, "$.totalAvgDamage") < expected);
        assertEquals(expected, JsonPath.<Integer>read(single, "$.uncapped.avg"));
        assertEquals(expected, JsonPath.<Integer>read(single, "$.uncappedHit[0].hitAvgDamage"));
        assertEquals(JsonPath.<Object>read(single, "$.uncapped"), JsonPath.<Object>read(batch, "$.MAGICAUTO.uncapped"));
    }

    /** From full life down to 1%. A Ripper Demon adds 5% of the life the target is missing, as the wiki says. */
    @Test
    void everyPercentOfTheTargetsLifeIsSent() throws Exception {
        String points = send("/damage/calculate/by-target-life", withFamiliar("\"RIPPERDEMON\""));
        int full = averageDamage("/damage/calculate", withFamiliar("null"));

        assertEquals(100, JsonPath.<Integer>read(points, "$.length()"));
        assertEquals(full, JsonPath.<Integer>read(points, "$[0].avg"));
        assertEquals(full * 1.025, JsonPath.<Integer>read(points, "$[50].avg"), 5);
        assertEquals(full * 1.0495, JsonPath.<Integer>read(points, "$[99].avg"), 5);
    }

    /**
     * One calculation must not change the next: it uses up Greater Fury, and it stores the combat style, which a named target's
     * affinity depends on. The target is hard to hit, so that another affinity changes the damage.
     */
    @ParameterizedTest
    @ValueSource(strings = {"GREATERCONCENTRATEDBLAST", "MELEEAUTO"})
    void everyPercentEqualsAnOrdinaryRequest(String ability) throws Exception {
        database.update("""
                INSERT INTO targets (title, name, armour1, defence1, aff_melee, aff_magic)
                VALUES ('Test boss', 'Test boss', 3000, 99, 10, 10)""");
        String request = withFamiliar("\"RIPPERDEMON\", \"targetTitle\": \"Test boss\"")
                .replace("GREATERCONCENTRATEDBLAST", ability)
                .replace("\"REAPERSCREW\"", "\"REAPERSCREW\", \"GREATERFURYBUFF\"");
        List<Map<String, Integer>> points = JsonPath.read(send("/damage/calculate/by-target-life", request), "$");

        for (int percent = 100; percent >= 1; percent--) {
            String atPercent = request.replaceFirst("\\{", "{\"targetMaxHp\": 100, \"targetCurrentHp\": " + percent + ",");
            Map<String, Integer> ordinary = JsonPath.read(send("/damage/calculate", atPercent), "$");
            Map<String, Integer> expected = Map.of(
                    "min", ordinary.get("totalMinDamage"), "max", ordinary.get("totalMaxDamage"), "avg", ordinary.get("totalAvgDamage"),
                    "critMin", ordinary.get("totalMinCrit"), "critMax", ordinary.get("totalMaxCrit"), "critAvg", ordinary.get("totalAvgCrit"),
                    "nonCritMin", ordinary.get("totalMinNonCrit"), "nonCritMax", ordinary.get("totalMaxNonCrit"),
                    "nonCritAvg", ordinary.get("totalAvgNonCrit"));
            assertEquals(expected, points.get(100 - percent), percent + "%");
        }
    }

    /** Read in game with a Fractured Staff of Armadyl, Shard of Genesis, Eruptive 2 and Incite Fear: 1943, and 2022 with an Elder overload. */
    @Test
    void theBreakdownStartsFromTheAbilityDamage() throws Exception {
        database.update("UPDATE equipment SET effects = '{SHARDABLE}' WHERE id = ?", staff);
        String request = request("baseline").replace("\"selectedPerks\": {}", "\"selectedPerks\": {\"ERUPTIVE\": 2}");
        String overload = request.replace("\"potions\": []", "\"potions\": [{\"pot\": \"ELDER\", \"stat\": \"ALL\"}]");

        assertEquals(1943, JsonPath.<Integer>read(send("/damage/calculate/breakdown", request), "$.abilityDamage"));
        assertEquals(2022, JsonPath.<Integer>read(send("/damage/calculate/breakdown", overload), "$.abilityDamage"));
    }

    /** The hat is far stronger than any real one, so that the basic attack passes the hit cap. What adds nothing has no row. */
    @Test
    void theBreakdownEndsWithTheHitCap() throws Exception {
        long strongHat = addItem("Test strong hat", "HEAD", 50_000, "{}");
        String request = requestWithHitChance("80").replace("\"headId\": null", "\"headId\": " + strongHat)
                .replace("GREATERCONCENTRATEDBLAST", "MAGICAUTO").replace("\"REAPERSCREW\"", "\"REAPERSCREW\", \"INSTABILITY\"");
        String damage = send("/damage/calculate", request);

        String breakdown = send("/damage/calculate/breakdown", request);
        List<Integer> gains = JsonPath.read(breakdown, "$.rows[*].gain.avg");

        assertEquals(List.of("BASE", "HIT_CHANCE", "CRITICAL_STRIKES", "INSTABILITY", "HIT_CAP"), JsonPath.read(breakdown, "$.rows[*].stage"));
        int shown = JsonPath.read(damage, "$.totalAvgDamage");
        assertEquals(shown, gains.stream().mapToInt(Integer::intValue).sum());
        assertEquals(shown - JsonPath.<Integer>read(damage, "$.uncapped.avg"), gains.getLast());
    }

    /** The plugin sends the game's own item IDs and the ability damage it reads in game. */
    @Test
    void officialItemIdsAreFound() throws Exception {
        String url = "/damage/calculate/base-damage-present";
        String staffOnly = pluginRequest("null");
        String withScrimshaw = pluginRequest(String.valueOf(OFFICIAL_SCRIMSHAW_ID));

        int damage = averageDamage(url, staffOnly);

        assertEquals(damage * 1.05, averageDamage(url, withScrimshaw), 5);
    }

    private static String pluginRequest(String pocketId) {
        return """
                {"abilityId": "MAGICAUTO", "baseAbilityDamage": 2000, "skills": {"magic": 120}, "spell": "INCITEFEAR",
                 "buffs": {"enabledBuffs": [], "buffStacks": {}}, "potions": [], "selectedPrayers": [],
                 "perks": {"selectedPerks": {}}, "equipment": {"mainhandId": %d, "pocketId": %s}}""".formatted(OFFICIAL_STAFF_ID, pocketId);
    }

    /** The files hold item IDs of the real database, which are replaced with the test's own items. */
    private String request(String file) {
        return TestFiles.readResource("/golden/" + file + ".json")
                .replace("\"mainhandId\": 3682", "\"mainhandId\": " + staff)
                .replace("\"headId\": 5266", "\"headId\": " + hat);
    }

    /** Without a target, every hit lands unless a hit chance is typed. */
    private String requestWithHitChance(String percent) {
        return request("baseline").replace("\"targetTitle\": \"Arch-Glacor\"", "\"hitChance\": " + percent);
    }

    private String withFamiliar(String familiar) {
        return request("baseline").replace("\"targetTitle\": \"Arch-Glacor\"", "\"selectedFamiliar\": " + familiar);
    }

    private int averageDamage(String url, String request) throws Exception {
        return JsonPath.read(send(url, request), "$.totalAvgDamage");
    }

    private double batchDamage(String request) throws Exception {
        String batch = "{\"base\": %s, \"abilityIds\": [\"MAGICAUTO\"]}".formatted(request);
        return JsonPath.read(send("/damage/calculate/batch", batch), "$.MAGICAUTO.avg");
    }

    private String send(String url, String request) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private long addItem(String title, String slot, double magicBonus, String effects) {
        return database.queryForObject("""
                INSERT INTO equipment (title, name, class, slot, style, type, tier, damagetier, accuracytier, magic, effects)
                VALUES (?, ?, 'MAGIC', ?, 'SPELL', 'NONE', 95, 95, 95, ?, ?::text[]) RETURNING id""",
                Long.class, title, title, slot, magicBonus, effects);
    }

    private void addOfficialId(int officialId, long equipmentId) {
        database.update("INSERT INTO equipment_item_id (item_id, equipment_id, source) VALUES (?, ?, 'manual')",
                officialId, equipmentId);
    }
}
