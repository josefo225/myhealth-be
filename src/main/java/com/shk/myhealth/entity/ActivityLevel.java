package com.shk.myhealth.entity;

import java.math.BigDecimal;

/**
 * How much a user moves in daily life, <strong>without exercise</strong> (recorded apart), as a
 * factor of the resting calories. Adapted from the FAO's examples (see CLAUDE.md).
 */
public enum ActivityLevel {
	/** Desk work, little walking. */
	MOSTLY_SITTING("1.4"),
	/** Desk work, housework and some walking. */
	LIGHT_MOVEMENT("1.5"),
	/** For example a waiter or a shop assistant. */
	ON_YOUR_FEET("1.6"),
	/** For example farm work or construction. */
	PHYSICAL_WORK("2.0");

	private final BigDecimal factor;

	ActivityLevel(String factor) {
		this.factor = new BigDecimal(factor);
	}

	public BigDecimal getFactor() {
		return factor;
	}
}
