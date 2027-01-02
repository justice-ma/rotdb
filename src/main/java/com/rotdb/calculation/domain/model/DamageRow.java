package com.rotdb.calculation.domain.model;

/** What a stage of the calculation adds to an ability's damage. */
public record DamageRow(DamageStage stage, DamageFigures gain) {
}
