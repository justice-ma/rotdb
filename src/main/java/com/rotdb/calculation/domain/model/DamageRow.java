package com.rotdb.calculation.domain.model;

/** What a modifier adds to an ability's damage, and in which stage. Without a modifier, it is what the stage itself adds. */
public record DamageRow(DamageStage stage, DamageModifier modifier, DamageFigures gain) {
}
