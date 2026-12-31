// Enchanted bolts the calculator supports, by the effect stored on the item.
// The default chances match BoltResolver in the back end.
const ENCHANTED_BOLTS = {
  OPALE: { name: "Opal", defaultChance: 5 },
  PEARLE: { name: "Pearl", defaultChance: 10 },
  SAPPHIREE: { name: "Sapphire", defaultChance: 5 },
  RUBYE: { name: "Ruby", defaultChance: 5 },
  DIAMONDE: { name: "Diamond", defaultChance: 5 },
  DRAGONSTONEE: { name: "Dragonstone", defaultChance: 5 },
  ONYXE: { name: "Onyx", defaultChance: 10 },
};

/** The equipped enchanted bolts, or null. Bolts only work with a crossbow. */
export function getEnchantedBolts(mainhand, ammo) {
  if (mainhand?.style !== "BOLT") return null;

  const effect = (ammo?.effects ?? []).find((id) => ENCHANTED_BOLTS[id]);
  return effect ? ENCHANTED_BOLTS[effect] : null;
}

/** The same request with bolts that never proc. Comparing the two shows what the proc adds to each hit. */
export function withoutBoltProcs(payload) {
  return {
    ...payload,
    buffs: {
      ...payload.buffs,
      enabledBuffs: [
        ...(payload.buffs?.enabledBuffs ?? []),
        "BOLTPROCCHANCE",
      ],
      buffStacks: { ...payload.buffs?.buffStacks, BOLTPROCCHANCE: 0 },
    },
  };
}
