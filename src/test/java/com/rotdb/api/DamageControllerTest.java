package com.rotdb.api;

import com.jayway.jsonpath.JsonPath;
import com.rotdb.TestFiles;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks that damage requests reach the calculator with their equipment, prayers and potions. The damage itself is checked in
 * the calculation tests. The items are added for each test and rolled back, so the tests also work on an empty database.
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

    private int averageDamage(String url, String request) throws Exception {
        String result = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(result, "$.totalAvgDamage");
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
