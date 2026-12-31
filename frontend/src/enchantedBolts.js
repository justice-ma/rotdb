// Bolt effects by the name stored on the item. The chances match BoltProcResolver in the back end.
const ENCHANTED_BOLTS = {
  OPALE: { name: "Opal", chance: 5 },
  PEARLE: { name: "Pearl", chance: 10 },
  JADEE: { name: "Jade", chance: 5 },
  TOPAZE: { name: "Topaz", chance: 10 },
  SAPPHIREE: { name: "Sapphire", chance: 5 },
  EMERALDE: { name: "Emerald", chance: 25 },
  RUBYE: { name: "Ruby", chance: 5 },
  DIAMONDE: { name: "Diamond", chance: 5 },
  DRAGONSTONEE: { name: "Dragonstone", chance: 5 },
  ONYXE: { name: "Onyx", chance: 10 },
  HYDRIXE: { name: "Hydrix", chance: 10 },
};

const GEMSTONE_ATTUNEMENTS = {
  GEMSTONEDRAGONSTONE: "Dragonstone",
  GEMSTONEONYX: "Onyx",
};

const ARMOUR_SLOTS = ["HEAD", "BODY", "LEGS", "GLOVES", "BOOTS"];

const hasEffect = (item, effect) => (item?.effects ?? []).includes(effect);

const countPieces = (equipment, effect) =>
  ARMOUR_SLOTS.filter((slot) => hasEffect(equipment?.[slot], effect)).length;

/** The equipped enchanted bolts, or null. Bolts only work with a crossbow. */
export function getEnchantedBolts(mainhand, ammo) {
  if (mainhand?.style !== "BOLT") return null;

  const effect = (ammo?.effects ?? []).find((id) => ENCHANTED_BOLTS[id]);
  return effect ? ENCHANTED_BOLTS[effect] : null;
}

/** The bolts' chance in percent, with the cape, the ring and the elite Seers' Village achievements. */
export function getDefaultProcChance(bolts, equipment, buffs) {
  const enabled = buffs?.enabledBuffs ?? [];
  const cape =
    enabled.includes("RANGEDCAPE") || hasEffect(equipment?.CAPE, "RANGEDCAPE");
  const ring = hasEffect(equipment?.RING, "NIGHTBLOODRING");
  const base = bolts.chance + (enabled.includes("ELITESEERSVILLAGE") ? 2 : 0);
  return Number((base * (1 + (cape ? 0.2 : 0) + (ring ? 0.5 : 0))).toFixed(1));
}

/** Whether enough Gemstone armour is worn for its effect. */
export function hasGemstoneSet(equipment) {
  return countPieces(equipment, "GEMSTONE") >= 3;
}

/** What to call the bolt effects that can trigger, from bolts or armour, or null if there are none. */
export function getBoltEffectName(mainhand, equipment, buffs) {
  const bolts = getEnchantedBolts(mainhand, equipment?.AMMO);
  const names = bolts ? [bolts.name] : [];

  if (
    mainhand?.style === "BOLT" &&
    (countPieces(equipment, "SIRENIC") >= 2 ||
      countPieces(equipment, "ELITESIRENIC") >= 2)
  ) {
    names.push("Sirenic");
  }

  const attuned = Object.keys(GEMSTONE_ATTUNEMENTS).some((id) =>
    (buffs?.enabledBuffs ?? []).includes(id),
  );
  if (!bolts && attuned && hasGemstoneSet(equipment)) names.push("Gemstone");

  return names.length > 0 ? names.join(" + ") : null;
}

export { GEMSTONE_ATTUNEMENTS };

/** The same request without any bolt effect. Comparing the two shows what the effects add to each hit. */
export function withoutBoltProcs(payload) {
  return {
    ...payload,
    buffs: {
      ...payload.buffs,
      enabledBuffs: [...(payload.buffs?.enabledBuffs ?? []), "NOBOLTPROCS"],
    },
  };
}
