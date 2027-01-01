# Known Unknowns

This document tracks unresolved, decision-relevant uncertainty.

Keep entries precise. Archive or update resolved entries so the list remains useful.

## Entry Template

```md
## <question>

Why it matters:
- <implementation, calculation, tick order, state behavior, tests, API behavior, or UX risk>

Evidence checked:
- <repository investigation, external research, user confirmation, or in-game testing>

Conflicting evidence:
- <if any>

Would resolve with:
- <external research, repository investigation, in-game testing, or user confirmation>

Status:
- unresolved
```

## Active Questions

### Exact same-tick lifecycle ordering between user actions and system events

Why it matters:
- This affects ordered action processing, releases, hit landings, expiries, state snapshots, and regression tests.

Evidence checked:
- Captured in `docs/PROJECT_STATE.md` as a known open question.

Conflicting evidence:
- None recorded yet.

Would resolve with:
- RuneScape mechanics research, repository investigation, and user domain confirmation.

Status:
- unresolved

### Frontend-visible representation of multiple ordered actions on one tick

Why it matters:
- This affects the tick inspection UI, typed rotation entry, and how warnings are attributed to user-authored actions.

Evidence checked:
- Captured in `docs/PROJECT_STATE.md` as a known open question.

Conflicting evidence:
- None recorded yet.

Would resolve with:
- Design analysis and user UX preference.

Status:
- unresolved

### Where the Arisen Flesh flat add sits in the damage formula

Why it matters:
- The add currently lives in the on-NPC `FlatAddResolver`: after the on-NPC multipliers (including Vulnerability via
  `TargetStatusMultiplierResolver`) and stored Haunted damage, before `PostHauntedMultiplierResolver` and
  `AbilityMultiplierResolver`. If the game applies it earlier, the on-NPC multipliers should scale it and ROTDB
  under-reports Putrid Zombie damage under Arisen Flesh.

Evidence checked:
- External research (2026-10-18): no source places Arisen Flesh in the damage order, and the RS Wiki ability damage
  order page does not list it. Released 12 Oct 2026; no published testing yet.
- The wiki places comparable "bonus damage is added" effects (Frostblades, Am-zi, Searing Winds, Crimson Salvo) at the
  end of the PvM-only multiplier section, before Core and On-NPC. ROTDB models Crimson Salvo in `CoreFlatAddResolver`.

Conflicting evidence:
- The current on-NPC placement is a placeholder chosen without evidence; the wiki analogy points to the core stage.

Would resolve with:
- In-game testing: if the add appears as its own hitsplat, compare it against a target with and without Vulnerability.

Status:
- unresolved

### Hit chance: known bugs to fix, and whether conjures ignore it

Why it matters:
- Hit chance scales every hit once a target is selected. With no target it is normally 100%, so these were set aside on
  2026-12-30 until hit chance becomes relevant.
- A damage request can hold a typed hit chance since 2027-01-01, which replaces the calculated one. Most bugs below don't
  matter then. Before the new page gets its hit chance box, these do:
  - Conjures still lose damage. At 50%, Skeleton Warrior goes from 1,110 to 554 in the mockup's necromancy preset.
  - Snipe gets nothing extra from nightmare gauntlets. That is right only if the game's target panel already counts them.
  - Under 1%, some damage remains. The wiki says that every attack misses there. From 1% up, bonus damage such as Frostblades
    and enchanted bolts rightly keeps its full value, because the wiki's Ability damage page also adds it after hit chance.

Known bugs, with what the RuneScape Wiki says (read 2026-12-30):
- Every selected target gets 60 affinity. `TargetContextMapper` reads the combat style before it is set. It should use
  the target's own affinity for the weapon's style.
- Flat bonuses count for a tenth of their value in `HitChanceResolver`. Nightmare gauntlets give Snipe 2.5%, not 25%.
- Balmung gives 45, or 3 when upgraded. It should give 30, or 45 when upgraded (`WeaponAddResolver`).
- Keris gives its bonus against every target. It should need the `KERIS` target tag, or `CONSECRATEDKERIS` for the
  consecrated version (`WeaponAddResolver`).
- Reaver's ring has no penalty. It should lower hit chance by 5% of its value, so 50% becomes 47.5%.
- Affinity debuffs add up without a limit. The total should stop at +10 (`AffinityResolver`).
- Conjures lose damage to hit chance. The wiki's Hit chance page says they ignore it (`HitChanceModifier`).

Evidence checked:
- `HitChanceModifierTests` has 38 cases from the wiki. 15 fail, all because of the bugs above, so the class is disabled.
  Remove its `@Disabled` line when starting on hit chance.
- Target data: in a sample of 150 targets, about 60% of affinity values were 5 lower than the wiki's. On the live site,
  Kree'arra, General Graardor and Commander Zilyana have no affinities.

Conflicting evidence:
- Darklight and Silverlight: wiki pages give anywhere from 20% to 35% against demons. The calculator uses 2.

Would resolve with:
- Conjures, in game: at Necromancy 50 with a tier 50 death guard and lantern, attack a target where the target panel shows
  under 75% hit chance. Conjure a Skeleton Warrior and compare its first hit with ability damage. 22%-28% means conjures
  ignore hit chance; clearly less means they don't. Training dummies are too easy to hit for this.
- Nightmare gauntlets, in game: on a target where the panel shows under 75%, compare the number with and without the
  gauntlets, before and during Snipe. The wiki doesn't say whether the panel counts their 25%.
- Darklight or Silverlight, in game: compare the hit chance shown on a demon with and without the weapon's bonus.
- A refresh of target affinities from the wiki, done together with the affinity fix.

Status:
- unresolved

### Perfect Equilibrium: whether hit chance lowers all of it

Why it matters:
- Its damage has two parts: 12-16% of ability damage, and 33-37% of the hit that sets it off. In the calculator, hit chance
  only lowers the second part. If it lowers both in the game, Perfect Equilibrium is too high below 100% hit chance.

Evidence checked:
- The RuneScape Wiki's pages on hit chance and the Bow of the Last Guardian (read 2027-01-01) don't say.

Conflicting evidence:
- None.

Would resolve with:
- In game, on a target where the target panel shows well under 100% hit chance: Perfect Equilibrium's hit next to the hit
  that set it off.

Status:
- unresolved

### Dragonstone bolts: which boosts raise the dragonfire hit

Why it matters:
- `DragonfireInjector` adds the dragonfire hit after every other boost and only applies Vulnerability and
  Curse to it. If other boosts on the target count too, dragonstone bolts show too little damage.

Evidence checked:
- In game on 2026-12-30, at 1266 ability damage in min hit mode: the hit is 1898, twice the shot it came from.
  Vulnerability raises it to 2087. Death's Swiftness doesn't change it. It didn't crit in about 25 procs. A normal
  scrimshaw of cruelty doesn't change it either, though it raised the Rapid Fire hit from 949 to 996.
- Curse counts too, for 5% (1992). The game applies it at the same time and place as Vulnerability, which the project owner
  checked earlier and the wiki's Ability damage page agrees with. The dragonfire hit itself wasn't read with Curse.
- The RuneScape Wiki's Dragonstone bolts (e) page (read 2026-12-30): Metamorphosis and the scrimshaw of the elements don't
  raise it, and it doesn't trigger Soul Split. The page doesn't mention Vulnerability or other boosts on the target.

Conflicting evidence:
- None.

Would resolve with:
- In game, with the same setup, one boost at a time. An unchanged 1898 means the boost doesn't count.
  - Haunted, the Infernal Puzzle Box, Cryptbloom's Croesus Deathspores, Guardian's Triumph and the slayer perks and
    sigils (dragon slayer can't matter, because dragons are immune).

Status:
- unresolved

### Crystal Rain with dragonstone bolts: which arrows get dragonfire

Why it matters:
- The calculator assumes that only the first arrow can trigger dragonfire, for one dragonfire hit per cast. If every arrow can,
  or one proc counts for all of them as with ruby, Crystal Rain shows too little damage on targets of 2x2 and larger.

Evidence checked:
- In game on 2026-12-30, by the project owner: about one proc in 12 casts, with the Ranged cape perk, the Nightblood ring and
  the elite Seers' Village achievements (11.9% per roll). One roll per cast predicts one in 8. One roll per arrow predicts
  about one cast in two on a 5x5 target. The proc dealt a single dragonfire hit. The target's size wasn't recorded.
- The RuneScape Wiki's Crystal Rain page (read 2026-12-30): a damage boost from a bolt is decided on arrow 1 and applies to
  all arrows, while other ammunition effects only count for arrow 1. It doesn't name dragonfire.
- The project owner says that one ruby proc counts for all five arrows, and that a cast only gives one Perfect Equilibrium stack.

Conflicting evidence:
- The wiki's description of Dragon's Breath says abilities that hit several times, such as Rapid Fire, can trigger it on each
  hit separately. It doesn't mention Crystal Rain.

Would resolve with:
- In game, on a 5x5 target: about 20 casts, counting the casts with a proc and the dragonfire hits in each. Any cast with more
  than one dragonfire hit means the calculator is wrong.

Status:
- provisional: the project owner accepted this rule on 2026-12-30, as their testing and the wiki's rule for arrow 1 agree

### Split Soul: whether Balance of Power counts for it

Why it matters:
- In the calculator, Balance of Power raises neither the hit that Split Soul heals from nor Split Soul's own hit. If it counts
  for Split Soul in the game, Split Soul is too low with it.

Evidence checked:
- In game on 2026-12-30, by the project owner: Vulnerability and Haunted each count for both, 772 becoming 906. The
  scrimshaw of cruelty only counts for the hit: 1749 with a Split Soul of 696, not 730. Vulnerability and Haunted together
  give a Split Soul of 1036, as calculated.
- In game on 2026-12-30, on a ravenous strigoi, one hit: Havensilver counts for both. A hit of 1972 came with a Split Soul of
  1182, which is 1.5 times the 788 it heals enough for.
- In game on 2026-12-30, on Ahrim, one hit: three pieces of Ghost hunter equipment count for both. A hit of 2225 came with a
  Split Soul of 928, which is 1.1 times the 844 it heals enough for.
- In game on 2026-12-30, on a Rex Matriarch, one hit: Salamancy counts for neither. A hit of 3218 came with a Split Soul of
  956, which fits the 2799 from before Salamancy's 15%. The whole 3218 would give 1040.
- In game on 2026-12-30, on Anachronia, one hit: a tier 3 Slayer Lodge counts for neither. A hit of 2157 came with a Split Soul
  of 804, which fits the 2035 from before the Lodge's 6%. The whole 2157 would give 828.
- The wiki's Ability damage page lists Balance of Power right after Salamancy, so the calculator treats them the same.
- The RuneScape Wiki's Split Soul calculator (read 2026-12-30) also counts Croesus spores, NopeNopeNope, the slayer perks and
  the slayer abilities for both. It leaves out Balance of Power, but also Haunted, so that doesn't settle it.

Would resolve with:
- In game, during the Zamorak fight: a hit and its Split Soul with Balance of Power active below 60% life, and no amulet of
  souls or Essence of Finality.

Status:
- unresolved

### Slayer perks and abilities: whether two of them count on Vorkath

Why it matters:
- Vorkath is undead and a dragon. The calculator gives 7% once, even with both the Undead Slayer and Dragon Slayer perks. If
  both count, its hits are 7% too low. The same goes for the 15% slayer abilities. No other target has two of these types.

Evidence checked, on the RuneScape Wiki (read 2026-12-31):
- The Dragon Slayer page says that Vorkath is also affected by Undead Slayer. The Ability damage page lists the perks as
  separate steps. Neither says that both count at once.

Conflicting evidence:
- None found.

Would resolve with:
- In game, on Vorkath: the same hit with one of the perks and with both.

Status:
- unresolved

### Sirenic and Gemstone armour: which effect triggers, and what else can trigger them

Why it matters:
- With three pieces, the calculator picks dragonstone, onyx or hydrix equally often. Hydrix adds no damage, so completing
  the set lowers the average damage compared with two pieces, which always trigger dragonstone.
- The Ranged cape perk and the Nightblood ring don't raise Gemstone's chance in the calculator. If they do, it is too low.
- Lightning Surges and Perfect Equilibrium's own hit can trigger Gemstone in the calculator.

Evidence checked, on the RuneScape Wiki (read 2026-12-31):
- Sirenic with three pieces triggers dragonstone, onyx or hydrix. It doesn't say how it picks.
- Its table for Sirenic includes the cape and the ring. Its table for Gemstone only includes the elite Seers' Village
  achievements.
- It doesn't say whether Lightning Surges or Perfect Equilibrium can trigger either set. The project owner chose on 2026-12-31
  to assume for now that Perfect Equilibrium can.

Conflicting evidence:
- none

Would resolve with:
- In game, three Sirenic pieces, a crossbow and bolts that aren't enchanted: count how often each effect triggers.
- In game, five Gemstone pieces attuned to dragonstone: the share of hits with dragonfire, with and without the ring.

Status:
- unresolved

### Splintering arrows, demon slayer equipment and the Telos streams: how they mix with other boosts

Why it matters:
- Splintering arrows: the calculator only lets Vulnerability or Curse raise the burst, and never lets it critically strike.
  The four smaller hits after the burst depend on the rotation and aren't counted.
- Demon slayer equipment counts for Split Soul's own hit in the calculator, like slayer perks. The Telos streams don't, like
  Salamancy.

Evidence checked, on the RuneScape Wiki (read 2026-12-31):
- It gives the size of each effect, but doesn't say what boosts the burst or how the other two mix with Split Soul.
- In game on 2026-12-31, by the project owner: the size of the streams' effect on Massacre, with the player or Telos in them,
  but not with Split Soul (`massacreInTelosStreams`). The two can't stand in the same stream at once.

Conflicting evidence:
- none

Would resolve with:
- In game: the burst after a known number of stacks, with and without Vulnerability, and Split Soul next to a boosted hit.

Status:
- unresolved

### Barrows sets, Goliath and Spellcaster gloves, attuned crystal: how they mix with other boosts

Why it matters:
- These effects trigger by chance. The calculator raises each hit by the average boost, so the average is right but no single
  hit shows a proc. Any mistake in their place in the damage order changes results by rounding only, except where a boost is
  added instead of multiplied.

Evidence checked, on the RuneScape Wiki (read 2026-12-31):
- Dharok's set: 25% chance; up to 100% more on basic abilities, 40% on enhanced ones and 10-20% on ultimates. It uses base
  life points only, and doesn't stack with Berserker's Fury.
- Verac's set: 20% chance of about 14% more damage. Its place in the damage order is listed as unknown.
- Goliath and Spellcaster gloves: 5% chance of 25% more on basic abilities.
- Attuned crystal weapons: 25% more damage, at a chance that depends on Agility: 12% at level 99.

Assumed:
- Level 99 Agility, because the calculator has no Agility setting.
- 15% for Dharok's on ultimates, and nothing on special attacks.
- Crystal and attuned crystal armour worn together count as crystal armour.
- Verac's boost is multiplied with the other multiplicative boosts.

Would resolve with:
- In game: Verac's and Dharok's procs in min hit mode on a dummy, with and without one other boost.

Status:
- unresolved
