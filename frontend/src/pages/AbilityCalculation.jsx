import { useEffect, useMemo, useState } from "react";

import Abilities from "../components/Abilities";
import AbilityStatistics from "../components/AbilityStatistics";
import CombatSettings from "../components/CombatSettings";

import {
  fetchAbilities,
  fetchBatchCalculation,
  fetchDerivedStats,
  fetchDetailedAbilityCalculation,
  fetchBuffs,
  fetchEquipmentByIds,
  fetchSpells,
  fetchFamiliars,
  fetchTargetByTitle,
  fetchEffectiveStats,
} from "../api/api";

import { getBoltEffectName, withoutBoltProcs } from "../enchantedBolts";

import "../style/abilityPage.css";

const STORAGE_KEY = "rs3-presets";
const DELETED_DEFAULT_PRESET_IDS_KEY = "rs3-deleted-default-preset-ids";

// Leagues blessings were removed from the UI. Saved presets can still carry their
// buff ids, and the backend applies any blessing id it receives, so strip them on
// load to stop invisible damage buffs leaking into calculations.
const LEAGUES_BUFF_IDS = new Set([
  "ADRENALINE_JUNKIE",
  "BIG_BONED",
  "TERAGARDS_AEGIS",
  "ABYSSAL_CINDERS",
  "BARKSCALES",
  "STRIKING_LIGHT",
  "AVERNIC_RAMPAGE",
  "ETERNAL_SUSTENANCE",
  "STEADFAST_WILL",
  "DEMONS_MARK",
  "SPLASH_ZONE",
  "SACRED_FERVOR",
  "HAVOC_BORN",
  "TRUE_EQUILIBRIUM",
  "HIGHER_POWER",
  "UNHOLY_CRITUAL",
  "TEARING_THORNS",
  "LORD_OF_LIGHT",
  "PERFIDIOUS",
  "ENVENOMED",
  "TEMPERED_HEART",
  "CHAOTIC_INSIGHT",
  "POWER_ARCHIVE",
  "GENESIS_ESSENCE",
  "ICYENIC_FAITH",
  "NARAGI_EFFECT",
  "INFERNAL_FIRE",
]);

function stripLeaguesBuffs(preset) {
  const buffs = preset?.payload?.buffs;
  if (!buffs) return preset;

  const enabled = Array.isArray(buffs.enabledBuffs) ? buffs.enabledBuffs : [];
  const stacks = buffs.buffStacks ?? {};

  const nextEnabled = enabled.filter((id) => !LEAGUES_BUFF_IDS.has(id));
  const nextStacks = Object.fromEntries(
    Object.entries(stacks).filter(([id]) => !LEAGUES_BUFF_IDS.has(id)),
  );

  if (
    nextEnabled.length === enabled.length &&
    Object.keys(nextStacks).length === Object.keys(stacks).length
  ) {
    return preset;
  }

  return {
    ...preset,
    payload: {
      ...preset.payload,
      buffs: {
        ...buffs,
        enabledBuffs: nextEnabled,
        buffStacks: nextStacks,
      },
    },
  };
}

const DEFAULT_SKILLS = {
  necromancy: 120,
  constitution: 99,
  strength: 120,
  ranged: 120,
  magic: 120,
  attack: 120,
  defence: 99,
  summoning: 99,
  herblore: 120,
  maxHp: 10100,
  currentHp: 10100,
};

const DEFAULT_PRESETS = [
  {
    id: "default-ranged-bis",
    version: 1,
    name: "Default Ranged",
    created: "2026-03-13",
    edited: "2026-03-13",
    payload: {
      style: "RANGED",
      skills: {
        necromancy: 120,
        constitution: 99,
        strength: 120,
        ranged: 120,
        magic: 120,
        attack: 120,
        defence: 99,
        summoning: 99,
        herblore: 120,
        maxHp: 10100,
        currentHp: 10100,
      },
      equipment: {
        mainhandId: 1785,
        offhandId: null,
        headId: 3263,
        bodyId: 3264,
        legsId: 3262,
        bootsId: 3261,
        glovesId: 3265,
        neckId: 3399,
        ringId: 7949,
        capeId: 4552,
        pocketId: 7429,
        ammoId: 3737,
        quiverId: 6266,
      },
      buffs: {
        enabledBuffs: [
          "DEATHSWIFTNESS",
          "SPLITSOUL",
          "BALANCEBYFORCE",
          "REAPERSCREW",
          "ENCHANTMENTOFDISPELLING",
          "ENCHANTMENTOFSHADOWS",
          "SHARDOFGENESIS",
          "ENCHANTMENTOFDREAD",
          "VULNED",
          "SMOKECLOUDED",
          "KALG",
        ],
        buffStacks: {},
      },
      selectedPrayers: ["DESOLATION"],
      potions: [
        {
          pot: "ELDER",
          stat: "ALL",
        },
      ],
      perks: {
        selectedPerks: {
          PRECISE: 6,
          ERUPTIVE: 2,
          ULTIMATUMS: 4,
          BITING: 4,
        },
        itemLevel20: true,
      },
      targetTitle: null,
      targetCurrentHp: null,
      targetMaxHp: null,
      spell: null,
      selectedFamiliar: "KALGERIONDEMON",
    },
  },
  {
    id: "default-melee-bis",
    version: 1,
    name: "Default Melee",
    created: "2026-03-13",
    edited: "2026-03-13",
    payload: {
      style: "MELEE",
      skills: {
        necromancy: 120,
        constitution: 99,
        strength: 120,
        ranged: 120,
        magic: 120,
        attack: 120,
        defence: 99,
        summoning: 99,
        herblore: 120,
        maxHp: 10100,
        currentHp: 10100,
      },
      equipment: {
        mainhandId: 3119,
        offhandId: null,
        headId: 8769,
        bodyId: 8771,
        legsId: 8770,
        bootsId: 8768,
        glovesId: 3376,
        neckId: 291,
        ringId: 6682,
        capeId: 4552,
        pocketId: 7429,
        ammoId: null,
        quiverId: 5737,
      },
      buffs: {
        enabledBuffs: [
          "ECLIPSEDSOUL",
          "BERSERK",
          "DBA",
          "REAPERSCREW",
          "ENCHANTMENTOFSAVAGERY",
          "ENCHANTMENTOFHEROISM",
          "SHARDOFGENESIS",
          "ENCHANTMENTOFAGONY",
          "FLAMEBOUNDRIVAL",
          "VULNED",
          "SMOKECLOUDED",
          "KALG",
        ],
        buffStacks: {},
      },
      selectedPrayers: ["DIVINERAGE", "PIETY"],
      potions: [
        {
          pot: "ELDER",
          stat: "ALL",
        },
      ],
      perks: {
        selectedPerks: {
          PRECISE: 6,
          ERUPTIVE: 2,
          ULTIMATUMS: 4,
          BITING: 4,
        },
        itemLevel20: true,
      },
      targetTitle: null,
      targetCurrentHp: null,
      targetMaxHp: null,
      spell: null,
      selectedFamiliar: "KALGERIONDEMON",
    },
  },
  {
    id: "default-magic-bis",
    version: 1,
    name: "Default Magic",
    created: "2026-03-13",
    edited: "2026-03-13",
    payload: {
      style: "MAGIC",
      skills: {
        necromancy: 120,
        constitution: 99,
        strength: 120,
        ranged: 120,
        magic: 120,
        attack: 120,
        defence: 99,
        summoning: 99,
        herblore: 120,
        maxHp: 10100,
        currentHp: 10100,
      },
      equipment: {
        mainhandId: 3682,
        offhandId: null,
        headId: 5266,
        bodyId: 6884,
        legsId: 6858,
        bootsId: 1758,
        glovesId: 3938,
        neckId: 319,
        ringId: 2040,
        capeId: 4552,
        pocketId: 3394,
        ammoId: null,
        quiverId: null,
      },
      buffs: {
        enabledBuffs: [
          "ECLIPSEDSOUL",
          "SUNSHINE",
          "INSTABILITY",
          "REAPERSCREW",
          "TITHESTACKS",
          "ENCHANTMENTOFAFFLICTION",
          "ENCHANTMENTOFMETAPHYSICS",
          "SHARDOFGENESIS",
          "ENCHANTMENTOFFLAMES",
          "HAUNTED",
          "VULNED",
          "SMOKECLOUDED",
          "KALG",
        ],
        buffStacks: {
          TITHESTACKS: 12,
        },
      },
      selectedPrayers: ["MYSTICMIGHT", "OVERCHARGE"],
      potions: [
        {
          pot: "ELDER",
          stat: "ALL",
        },
      ],
      perks: {
        selectedPerks: {
          PRECISE: 6,
          ERUPTIVE: 2,
          ULTIMATUMS: 4,
          BITING: 4,
        },
        itemLevel20: true,
      },
      targetTitle: null,
      targetCurrentHp: null,
      targetMaxHp: null,
      spell: "INCITEFEAR",
      selectedFamiliar: "KALGERIONDEMON",
    },
  },
  {
    id: "default-necromancy-bis",
    version: 1,
    name: "Default Necromancy",
    created: "2026-03-13",
    edited: "2026-03-13",
    payload: {
      style: "NECROMANCY",
      skills: {
        necromancy: 120,
        constitution: 99,
        strength: 120,
        ranged: 120,
        magic: 120,
        attack: 120,
        defence: 99,
        summoning: 99,
        herblore: 120,
        maxHp: 10100,
        currentHp: 10100,
      },
      equipment: {
        mainhandId: 6098,
        offhandId: 7818,
        headId: 8809,
        bodyId: 6885,
        legsId: 6859,
        bootsId: 3648,
        glovesId: 2654,
        neckId: 7302,
        ringId: 9251,
        capeId: 4552,
        pocketId: 7429,
        ammoId: null,
        quiverId: 8470,
      },
      buffs: {
        enabledBuffs: [
          "SPLITSOUL",
          "REAPERSCREW",
          "UNDEADSLAYERSIGIL",
          "SHARDOFGENESIS",
          "HAUNTED",
          "VULNED",
        ],
        buffStacks: {},
      },
      selectedPrayers: ["RUINATION"],
      potions: [
        {
          pot: "ELDER",
          stat: "ALL",
        },
      ],
      perks: {
        selectedPerks: {
          PRECISE: 6,
          ERUPTIVE: 4,
          EQUILIBRIUM: 4,
          ULTIMATUMS: 4,
          UNDEADSLAYER: 1,
        },
        itemLevel20: true,
      },
      targetTitle: "Rasial, the First Necromancer",
      targetCurrentHp: 800000,
      targetMaxHp: 800000,
      spell: null,
      selectedFamiliar: "RIPPERDEMON",
    },
  },
];

export default function AbilityCalculation({ clientId, sessionId }) {
  const [settingsOpen, setSettingsOpen] = useState(false);

  const [abilities, setAbilities] = useState([]);
  const [results, setResults] = useState({});
  const [detailedResults, setDetailedResults] = useState({});
  const [derivedStats, setDerivedStats] = useState(null);
  const [error, setError] = useState("");

  const [mainhand, setMainhand] = useState(null);
  const [style, setStyle] = useState("RANGED");
  const [selectedAbility, setSelectedAbility] = useState(null);

  const [equipmentIds, setEquipmentIds] = useState({});
  const [selectedEquipmentBySlot, setSelectedEquipmentBySlot] = useState({});

  const [spell, setSpell] = useState(null);

  const [buffs, setBuffs] = useState({});
  const [allBuffs, setAllBuffs] = useState([]);

  const [skills, setSkills] = useState(DEFAULT_SKILLS);

  const [selectedPrayers, setSelectedPrayers] = useState([]);
  const [selectedPerks, setSelectedPerks] = useState({});
  const [genocidalRank, setGenocidalRank] = useState(null);

  const [target, setTarget] = useState(null);
  const [targetCurrentHp, setTargetCurrentHp] = useState("");
  const [targetMaxHp, setTargetMaxHp] = useState("");
  const [targetSize, setTargetSize] = useState("");

  const [familiar, setFamiliar] = useState(null);

  const [presets, setPresets] = useState([]);
  const [selectedPresetId, setSelectedPresetId] = useState("");

  const [effectiveStats, setEffectiveStats] = useState(null);

  const [itemLevel20, setItemLevel20] = useState(false);
  const [selectedPotions, setSelectedPotions] = useState([
    { pot: "NONE", stat: "ALL" },
  ]);

  const [hitCapMode, setHitCapMode] = useState("CAP_30000");

  useEffect(() => {
    (async () => {
      try {
        const data = await fetchBuffs();
        setAllBuffs(data);
      } catch (e) {
        console.error(e);
      }
    })();
  }, []);

  useEffect(() => {
    try {
      const rawPresets = localStorage.getItem(STORAGE_KEY);
      const rawDeletedDefaultIds = localStorage.getItem(
        DELETED_DEFAULT_PRESET_IDS_KEY,
      );

      const storedPresets = rawPresets ? JSON.parse(rawPresets) : [];
      const safeStoredPresets = (
        Array.isArray(storedPresets) ? storedPresets : []
      ).map(stripLeaguesBuffs);

      const deletedDefaultIds = rawDeletedDefaultIds
        ? JSON.parse(rawDeletedDefaultIds)
        : [];
      const safeDeletedDefaultIds = Array.isArray(deletedDefaultIds)
        ? deletedDefaultIds
        : [];

      const deletedSet = new Set(safeDeletedDefaultIds);
      const existingIds = new Set(safeStoredPresets.map((p) => p.id));

      const defaultsToSeed = DEFAULT_PRESETS.filter(
        (preset) => !deletedSet.has(preset.id) && !existingIds.has(preset.id),
      );

      const merged = [...safeStoredPresets, ...defaultsToSeed];

      localStorage.setItem(STORAGE_KEY, JSON.stringify(merged));
      localStorage.setItem(
        DELETED_DEFAULT_PRESET_IDS_KEY,
        JSON.stringify(safeDeletedDefaultIds),
      );

      setPresets(merged);
    } catch (e) {
      console.error("Failed to load presets", e);
      localStorage.setItem(STORAGE_KEY, JSON.stringify(DEFAULT_PRESETS));
      localStorage.setItem(DELETED_DEFAULT_PRESET_IDS_KEY, JSON.stringify([]));
      setPresets(DEFAULT_PRESETS);
    }
  }, []);

  useEffect(() => {
    if (!mainhand?.clazz) return;

    setStyle((prev) => (prev === mainhand.clazz ? prev : mainhand.clazz));
    setSelectedAbility(null);
    setDetailedResults({});
  }, [mainhand]);

  const base = useMemo(() => {
    const mainhandId = equipmentIds.MAINHAND ?? null;

    if (!mainhandId) return null;

    return {
      style,
      skills,
      equipment: {
        mainhandId,
        offhandId: equipmentIds.OFFHAND ?? null,
        headId: equipmentIds.HEAD ?? null,
        bodyId: equipmentIds.BODY ?? null,
        legsId: equipmentIds.LEGS ?? null,
        bootsId: equipmentIds.BOOTS ?? null,
        glovesId: equipmentIds.GLOVES ?? null,
        neckId: equipmentIds.NECK ?? null,
        ringId: equipmentIds.RING ?? null,
        capeId: equipmentIds.CAPE ?? null,
        pocketId: equipmentIds.POCKET ?? null,
        ammoId: equipmentIds.AMMO ?? null,
        quiverId: equipmentIds.QUIVER ?? null,
      },
      buffs,
      selectedPrayers,
      potions: selectedPotions,
      perks: {
        selectedPerks,
        itemLevel20,
        genocidalRank,
      },
      targetTitle: target?.title ?? null,
      targetCurrentHp: targetCurrentHp === "" ? null : Number(targetCurrentHp),
      targetMaxHp: targetMaxHp === "" ? null : Number(targetMaxHp),
      targetSize: target ? null : targetSize === "" ? null : Number(targetSize),
      spell: spell?.id ?? null,
      selectedFamiliar: familiar?.id ?? null,
      hitCapMode,
    };
  }, [
    style,
    equipmentIds,
    buffs,
    skills,
    spell,
    selectedPrayers,
    selectedPerks,
    genocidalRank,
    target,
    targetCurrentHp,
    targetMaxHp,
    familiar,
    selectedPotions,
    itemLevel20,
    targetSize,
    hitCapMode,
  ]);

  const derivedStatsPayload = useMemo(() => {
    return {
      skills,
      equipment: {
        mainhandId: equipmentIds.MAINHAND ?? null,
        offhandId: equipmentIds.OFFHAND ?? null,
        headId: equipmentIds.HEAD ?? null,
        bodyId: equipmentIds.BODY ?? null,
        legsId: equipmentIds.LEGS ?? null,
        bootsId: equipmentIds.BOOTS ?? null,
        glovesId: equipmentIds.GLOVES ?? null,
        neckId: equipmentIds.NECK ?? null,
        ringId: equipmentIds.RING ?? null,
        capeId: equipmentIds.CAPE ?? null,
        pocketId: equipmentIds.POCKET ?? null,
        ammoId: equipmentIds.AMMO ?? null,
        quiverId: equipmentIds.QUIVER ?? null,
      },
      buffs,
      potions: selectedPotions,
      selectedPrayers,
      perks: {
        selectedPerks,
        itemLevel20,
        genocidalRank,
      },
      spell: spell?.id ?? null,
      selectedFamiliar: familiar?.id ?? null,
      hitCapMode,
    };
  }, [
    skills,
    equipmentIds,
    buffs,
    selectedPotions,
    selectedPrayers,
    selectedPerks,
    itemLevel20,
    genocidalRank,
    spell,
    familiar,
    hitCapMode,
  ]);

  const effectiveStatsPayload = useMemo(() => {
    return {
      skills,
      buffs,
      equipmentIds: {
        mainhandId: equipmentIds.MAINHAND ?? null,
        offhandId: equipmentIds.OFFHAND ?? null,
        headId: equipmentIds.HEAD ?? null,
        bodyId: equipmentIds.BODY ?? null,
        legsId: equipmentIds.LEGS ?? null,
        bootsId: equipmentIds.BOOTS ?? null,
        glovesId: equipmentIds.GLOVES ?? null,
        neckId: equipmentIds.NECK ?? null,
        ringId: equipmentIds.RING ?? null,
        capeId: equipmentIds.CAPE ?? null,
        pocketId: equipmentIds.POCKET ?? null,
        ammoId: equipmentIds.AMMO ?? null,
        quiverId: equipmentIds.QUIVER ?? null,
      },
      familiar: familiar?.id ?? null,
      perks: {
        selectedPerks,
        itemLevel20,
        genocidalRank,
      },
    };
  }, [
    skills,
    equipmentIds,
    buffs,
    selectedPrayers,
    familiar,
    selectedPerks,
    itemLevel20,
    genocidalRank,
  ]);

  const needsMainhand = !equipmentIds.MAINHAND;

  const boltEffectName = getBoltEffectName(
    mainhand,
    selectedEquipmentBySlot,
    buffs,
  );

  useEffect(() => {
    if (!selectedAbility) return;

    const stillVisible = abilities.some(
      (ability) => ability.ability === selectedAbility.ability,
    );

    if (!stillVisible) {
      setSelectedAbility(null);
      setDetailedResults({});
    }
  }, [selectedAbility, abilities]);

  function persistPresets(updatedPresets) {
    setPresets(updatedPresets);
    localStorage.setItem(STORAGE_KEY, JSON.stringify(updatedPresets));
  }

  function handleSavePreset(name) {
    if (!base) return;

    console.log("Preset payload:");
    console.log(JSON.stringify(base, null, 2));

    const trimmedName = name.trim();
    if (!trimmedName) return;

    const now = new Date().toISOString();

    const newPreset = {
      id: crypto.randomUUID(),
      version: 1,
      name: trimmedName,
      created: now,
      edited: now,
      payload: base,
      uiState: {
        mainhand,
        spell,
        target,
        familiar,
        selectedEquipmentBySlot,
        selectedPotions,
      },
    };

    const updated = [...presets, newPreset];
    persistPresets(updated);
    setSelectedPresetId(newPreset.id);
  }

  function applyPresetPayload(payload) {
    if (!payload) return;

    setStyle(payload.style ?? "RANGED");
    setSkills(payload.skills ?? DEFAULT_SKILLS);

    setEquipmentIds({
      MAINHAND: payload.equipment?.mainhandId ?? null,
      OFFHAND: payload.equipment?.offhandId ?? null,
      HEAD: payload.equipment?.headId ?? null,
      BODY: payload.equipment?.bodyId ?? null,
      LEGS: payload.equipment?.legsId ?? null,
      BOOTS: payload.equipment?.bootsId ?? null,
      GLOVES: payload.equipment?.glovesId ?? null,
      NECK: payload.equipment?.neckId ?? null,
      RING: payload.equipment?.ringId ?? null,
      CAPE: payload.equipment?.capeId ?? null,
      POCKET: payload.equipment?.pocketId ?? null,
      AMMO: payload.equipment?.ammoId ?? null,
      QUIVER: payload.equipment?.quiverId ?? null,
    });

    setSelectedEquipmentBySlot({});
    setMainhand(null);
    setSpell(null);
    setFamiliar(null);
    setTarget(null);

    setBuffs(payload.buffs ?? {});
    setSelectedPrayers(payload.selectedPrayers ?? []);
    setSelectedPerks(payload.perks?.selectedPerks ?? {});
    setGenocidalRank(
      payload.perks?.genocidalRank ??
        (payload.perks?.selectedPerks?.GENOCIDAL != null ? 0 : null),
    );
    setItemLevel20(payload.perks?.itemLevel20 ?? false);
    setSelectedPotions(payload.potions ?? [{ pot: "NONE", stat: "ALL" }]);

    setTargetCurrentHp(
      payload.targetCurrentHp == null ? "" : String(payload.targetCurrentHp),
    );
    setTargetMaxHp(
      payload.targetMaxHp == null ? "" : String(payload.targetMaxHp),
    );
    setTargetSize(payload.targetSize == null ? "" : String(payload.targetSize));

    setSelectedAbility(null);
    setDetailedResults({});
    setResults({});
  }

  async function hydratePresetUiFromPayload(payload) {
    const equipment = payload?.equipment ?? {};

    const slotToId = {
      MAINHAND: equipment.mainhandId,
      OFFHAND: equipment.offhandId,
      HEAD: equipment.headId,
      BODY: equipment.bodyId,
      LEGS: equipment.legsId,
      BOOTS: equipment.bootsId,
      GLOVES: equipment.glovesId,
      NECK: equipment.neckId,
      RING: equipment.ringId,
      CAPE: equipment.capeId,
      POCKET: equipment.pocketId,
      AMMO: equipment.ammoId,
      QUIVER: equipment.quiverId,
    };

    const equipmentIds = Object.values(slotToId).filter(Boolean);

    const [equipmentItems, allSpells, allFamiliars] = await Promise.all([
      equipmentIds.length
        ? fetchEquipmentByIds(equipmentIds)
        : Promise.resolve([]),
      payload.spell ? fetchSpells("") : Promise.resolve([]),
      payload.selectedFamiliar ? fetchFamiliars() : Promise.resolve([]),
    ]);

    const byId = new Map(
      equipmentItems.map((item) => [
        item.id,
        {
          ...item,
          name: item.name ?? item.title ?? "",
        },
      ]),
    );

    const hydratedBySlot = {};

    for (const [slot, id] of Object.entries(slotToId)) {
      if (!id) continue;
      const item = byId.get(id);
      if (item) hydratedBySlot[slot] = item;
    }

    const hydratedSpell =
      allSpells.find((spell) => spell.id === payload.spell) ?? null;

    const hydratedFamiliar =
      allFamiliars.find(
        (familiar) => familiar.id === payload.selectedFamiliar,
      ) ?? null;

    const targetItem = payload.targetTitle
      ? await fetchTargetByTitle(payload.targetTitle)
      : null;

    setTarget(targetItem);

    if (targetItem) {
      setTargetSize("");
    }

    setSelectedEquipmentBySlot(hydratedBySlot);
    setMainhand(hydratedBySlot.MAINHAND ?? null);
    setSpell(hydratedSpell);
    setFamiliar(hydratedFamiliar);
  }

  async function handleLoadPreset() {
    const preset = presets.find((p) => p.id === selectedPresetId);
    if (!preset) return;

    applyPresetPayload(preset.payload);
    await hydratePresetUiFromPayload(preset.payload);

    setSettingsOpen(false);
  }

  function handleDeletePreset() {
    if (!selectedPresetId) return;

    const presetToDelete = presets.find((p) => p.id === selectedPresetId);
    const isDefaultPreset = DEFAULT_PRESETS.some(
      (p) => p.id === selectedPresetId,
    );

    const updated = presets.filter((p) => p.id !== selectedPresetId);
    persistPresets(updated);

    if (isDefaultPreset && presetToDelete) {
      try {
        const rawDeleted = localStorage.getItem(DELETED_DEFAULT_PRESET_IDS_KEY);
        const deletedIds = rawDeleted ? JSON.parse(rawDeleted) : [];
        const safeDeletedIds = Array.isArray(deletedIds) ? deletedIds : [];

        if (!safeDeletedIds.includes(selectedPresetId)) {
          localStorage.setItem(
            DELETED_DEFAULT_PRESET_IDS_KEY,
            JSON.stringify([...safeDeletedIds, selectedPresetId]),
          );
        }
      } catch (e) {
        console.error("Failed to store deleted default preset id", e);
      }
    }

    setSelectedPresetId("");
  }

  useEffect(() => {
    if (!base) {
      setAbilities([]);
      setResults({});
      setSelectedAbility(null);
      setDetailedResults({});
      return;
    }

    (async () => {
      try {
        const abilityData = await fetchAbilities(style);
        setAbilities(abilityData);
        setError("");
      } catch (e) {
        setError(e?.message ?? "Failed to load abilities");
      }
    })();
  }, [style, base]);

  useEffect(() => {
    if (!base) return;
    if (!abilities.length) return;

    (async () => {
      try {
        const batchPayload = {
          base,
          abilityIds: abilities.map((a) => a.ability),
        };
        const batchResults = await fetchBatchCalculation(
          batchPayload,
          clientId,
          sessionId,
        );
        setResults(batchResults);
        setError("");
      } catch (e) {
        setError(e?.message ?? "Batch calculation failed");
      }
    })();
  }, [base, abilities, clientId, sessionId]);

  useEffect(() => {
    let ignore = false;

    (async () => {
      try {
        const stats = await fetchDerivedStats(derivedStatsPayload);
        if (!ignore) setDerivedStats(stats);
      } catch (e) {
        console.error("Derived stats calculation failed", e);
        if (!ignore) setDerivedStats(null);
      }
    })();

    return () => {
      ignore = true;
    };
  }, [derivedStatsPayload]);

  useEffect(() => {
    let ignore = false;

    (async () => {
      try {
        const stats = await fetchEffectiveStats(effectiveStatsPayload);
        if (!ignore) setEffectiveStats(stats);
      } catch (e) {
        console.error("Effective stats calculation failed", e);
        if (!ignore) setEffectiveStats(null);
      }
    })();

    return () => {
      ignore = true;
    };
  }, [effectiveStatsPayload]);

  useEffect(() => {
    if (!base) return;
    if (!selectedAbility) return;

    let ignore = false;

    (async () => {
      try {
        const detailedPayload = {
          ...base,
          abilityId: selectedAbility.ability,
        };
        const [res, noProcs] = await Promise.all([
          fetchDetailedAbilityCalculation(detailedPayload, clientId, sessionId),
          boltEffectName
            ? fetchDetailedAbilityCalculation(withoutBoltProcs(detailedPayload))
            : null,
        ]);
        if (ignore) return;

        setDetailedResults({
          ...res,
          boltName: boltEffectName,
          hitsWithoutBoltProcs: noProcs?.hit,
        });
        setError("");
      } catch (e) {
        if (!ignore) setError(e?.message ?? "Detailed calculation failed");
      }
    })();

    return () => {
      ignore = true;
    };
  }, [base, selectedAbility, boltEffectName, clientId, sessionId]);

  return (
    <div className="ability-page">
      <button
        type="button"
        className="mobile-settings-button"
        onClick={() => setSettingsOpen(true)}
      >
        ☰ Settings
      </button>

      {settingsOpen ? (
        <div
          className="mobile-settings-overlay"
          onClick={() => setSettingsOpen(false)}
        />
      ) : null}

      <div className={`combat-settings-panel ${settingsOpen ? "open" : ""}`}>
        <div className="mobile-settings-topbar">
          <h3>Settings</h3>
          <button
            type="button"
            className="mobile-close-button"
            onClick={() => setSettingsOpen(false)}
          >
            ✕
          </button>
        </div>

        <CombatSettings
          mainhand={mainhand}
          setMainhand={setMainhand}
          setEquipmentIds={setEquipmentIds}
          selectedEquipmentBySlot={selectedEquipmentBySlot}
          setSelectedEquipmentBySlot={setSelectedEquipmentBySlot}
          spell={spell}
          setSpell={setSpell}
          style={style}
          buffs={buffs}
          setBuffs={setBuffs}
          allBuffs={allBuffs}
          skills={skills}
          setSkills={setSkills}
          derivedStats={derivedStats}
          selectedPrayers={selectedPrayers}
          setSelectedPrayers={setSelectedPrayers}
          selectedPerks={selectedPerks}
          setSelectedPerks={setSelectedPerks}
          genocidalRank={genocidalRank}
          setGenocidalRank={setGenocidalRank}
          target={target}
          setTarget={setTarget}
          targetCurrentHp={targetCurrentHp}
          setTargetCurrentHp={setTargetCurrentHp}
          targetMaxHp={targetMaxHp}
          setTargetMaxHp={setTargetMaxHp}
          familiar={familiar}
          setFamiliar={setFamiliar}
          presets={presets}
          selectedPresetId={selectedPresetId}
          setSelectedPresetId={setSelectedPresetId}
          onLoadPreset={handleLoadPreset}
          onSavePreset={handleSavePreset}
          onDeletePreset={handleDeletePreset}
          itemLevel20={itemLevel20}
          setItemLevel20={setItemLevel20}
          selectedPotions={selectedPotions}
          setSelectedPotions={setSelectedPotions}
          targetSize={targetSize}
          setTargetSize={setTargetSize}
          effectiveStats={effectiveStats}
        />
      </div>

      <div className="ability-browser">
        {needsMainhand ? (
          <div className="start-container">
            <div className="start-card">
              <h3 className="start-title">
                Welcome to the Ability Damage Calculator
              </h3>
              <p className="start-text">
                This tool lets you build a full combat setup, compare ability
                damage, and inspect detailed hit-by-hit calculation results. It
                models most major RuneScape 3 combat mechanics including
                equipment bonuses, perks, prayers, buffs, targets, and
                conditional effects.
              </p>
              <h4 className="start-subtitle">Getting started</h4>
              <ol className="start-steps">
                <li>
                  Select a <b>Mainhand</b> weapon in the <b>Equipment</b>{" "}
                  section on the left.
                </li>
                <li>
                  The selected weapon determines your combat style and reveals
                  the matching ability list.
                </li>
                <li>
                  Add the rest of your setup including armour, offhand, perks,
                  prayers, potions, buffs, familiar, and target.
                </li>
                <li>
                  Browse the ability list in the middle panel to compare
                  calculated damage values.
                </li>
                <li>
                  Click any ability to open a detailed breakdown in the right
                  panel, including hit contributions and conditional effects.
                </li>
              </ol>
              <h4 className="start-subtitle">What each section does</h4>
              <ul className="start-list">
                <li>
                  <b>Presets</b> — Save and load full presets for quick testing
                  and comparisons.
                </li>
                <li>
                  <b>Equipment</b> — Select weapons, armour, jewellery, ammo,
                  and other relevant gear.
                </li>
                <li>
                  <b>Stats</b> — Configure combat levels used in calculations.
                </li>
                <li>
                  <b>Prayer</b> — Activate combat prayers for the selected
                  style.
                </li>
                <li>
                  <b>Potions</b> — Apply potion stat boosts.
                </li>
                <li>
                  <b>Buffs</b> — Toggle conditional buffs, set effects, and
                  temporary combat bonuses.
                </li>
                <li>
                  <b>Perks</b> — Configure Invention perks and adjust rank.
                </li>
                <li>
                  <b>Target</b> — Select the enemy being attacked, including
                  current lifepoint.
                </li>
                <li>
                  <b>Familiar</b> — Choose an active familiar if relevant to the
                  setup.
                </li>
              </ul>
              <h4 className="start-subtitle">Calculation coverage</h4>
              <ul className="start-list">
                <li>
                  Damage values are expected to be accurate within roughly{" "}
                  <b>0.1%</b> of in-game results for most setups.
                </li>
                <li>
                  The calculator currently models the vast majority of buffs,
                  equipment effects, perks, and ability interactions used in
                  modern combat.
                </li>
                <li>
                  Complex hit structures and proc effects are displayed in the
                  detailed ability breakdown.
                </li>
              </ul>
              <h4 className="start-subtitle">Notes</h4>
              <ul className="start-list">
                <li>
                  A <b>Mainhand</b> weapon must be selected before ability
                  calculations can begin.
                </li>
                <li>
                  Some niche mechanics or very recent game updates may not yet
                  be fully modeled.
                </li>
                <li>Saved presets are stored locally in your browser.</li>
              </ul>
              <div className="start-hint">
                Tip: default best-in-slot presets are available, select one and
                adjust to your needs.
              </div>
            </div>
          </div>
        ) : (
          <Abilities
            abilities={abilities}
            results={results}
            error={error}
            selectedAbility={selectedAbility}
            onSelectedAbility={setSelectedAbility}
            weaponStyle={mainhand?.clazz}
            hitCapMode={hitCapMode}
            setHitCapMode={setHitCapMode}
          />
        )}
      </div>

      <div className="detailed-ability-panel">
        {!needsMainhand && (
          <AbilityStatistics
            calculationResults={detailedResults}
            selectedAbility={selectedAbility}
          />
        )}
      </div>
    </div>
  );
}
