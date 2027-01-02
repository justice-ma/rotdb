package com.rotdb.calculation.domain.model;

/**
 * The stages of a damage calculation, for the breakdown. {@link com.rotdb.calculation.domain.engine.PostCriticalPipeline}
 * decides their order and which modifiers belong to each.
 */
public enum DamageStage {
    /** The ability itself, from its share of the ability damage. */
    BASE,
    HIT_CHANCE,
    INVISIBLE,
    ABILITY_SPECIFIC,
    AMMUNITION,
    PRECISE,
    ADDITIVE,
    MULTIPLICATIVE,
    CORE,
    PERFECT_EQUILIBRIUM,
    /** The stages before it count the same with and without a critical strike. Bloat's bleeds are hits of their own after it. */
    CRITICAL_STRIKES,
    /** From Vulnerability up to Haunted and the flat damage added right after it. */
    TARGET_BOOSTS,
    SPLIT_SOUL,
    /** The necklace of Salamancy, Balance of Power, Telos's streams and the Slayer Lodge. */
    LATER_TARGET_BOOSTS,
    DRAGONFIRE,
    INSTABILITY,
    SPLINTERING,
    HIT_CAP
}
