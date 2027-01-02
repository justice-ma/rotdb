package com.rotdb.calculation.domain.model;

import java.util.List;

/**
 * How an ability's damage is built up, in the order the calculator works. Together the rows are the damage itself. Stages that
 * change nothing are left out.
 */
public record DamageBreakdown(int abilityDamage, List<DamageRow> rows) {
}
